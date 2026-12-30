package com.evodraw.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.evodraw.app.ui.DrawingScreen
import com.evodraw.app.ui.theme.EvoDrawTheme
import com.evodraw.app.viewmodel.DrawingViewModel

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: DrawingViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[DrawingViewModel::class.java]
        setContent {
            val state by viewModel.uiState.collectAsState()

            EvoDrawTheme(customization = state.uiCustomization) {
                DrawingScreen(viewModel = viewModel)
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

    override fun onStop() {
        super.onStop()
        // Flush the debounced autosave before the process can be killed in the background
        if (::viewModel.isInitialized) {
            viewModel.flushAutoSave()
        }
    }
}
