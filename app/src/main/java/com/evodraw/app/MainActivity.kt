package com.evodraw.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModelProvider
import com.evodraw.app.ui.DrawingScreen
import com.evodraw.app.ui.ProjectsScreen
import com.evodraw.app.ui.theme.EvoTheme
import com.evodraw.app.viewmodel.DrawingViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: DrawingViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[DrawingViewModel::class.java]
        setContent {
            val state by viewModel.uiState.collectAsState()

            val ui = state.uiCustomization
            EvoTheme(
                preset = ui.themePreset,
                accent = if (ui.useCustomAccent) androidx.compose.ui.graphics.Color(ui.customAccentArgb.toInt()) else com.evodraw.app.ui.theme.presetDefaultAccent(ui.themePreset),
                fontOption = ui.fontOption,
                textScale = ui.textScale
            ) {
                val projects by viewModel.libraryProjects.collectAsState()
                if (state.homeVisible) {
                    ProjectsScreen(
                        projects = projects,
                        hasCurrentDrawing = state.hasAnyContent || state.backgroundBitmap != null,
                        initialCanvasSize = state.documentSize,
                        onContinue = { viewModel.hideHome() },
                        onNewDrawing = { size -> viewModel.newDrawingFromHome(size) },
                        onOpenProject = { viewModel.openLibraryProject(it) },
                        onSaveCurrent = { name -> viewModel.saveCurrentToLibrary(name) },
                        onRename = { meta, name -> viewModel.renameLibraryProject(meta, name) },
                        onDelete = { viewModel.deleteLibraryProject(it) }
                    )
                } else {
                    DrawingScreen(viewModel = viewModel)
                }
            }
        }
        // Cold start with a shared image or an .evodraw file
        viewModel.handleExternalIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // App already running: handle the new file/image directly
        if (::viewModel.isInitialized) {
            viewModel.handleExternalIntent(intent)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // RUNNING_LOW and worse: flush the autosave and let the canvas drop its render cache
        if (::viewModel.isInitialized && level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            viewModel.onMemoryPressure()
        }
    }

    override fun onPause() {
        // Best-effort: shrinks the window where the process can die with edits unsaved, but the
        // write is async and is not guaranteed to finish before process death. Pausing fires for
        // every way of leaving the foreground (home, recents, another activity, split screen),
        // while onStop is skipped when the activity stays visible.
        if (::viewModel.isInitialized) {
            viewModel.flushAutoSave()
        }
        super.onPause()
    }
}
