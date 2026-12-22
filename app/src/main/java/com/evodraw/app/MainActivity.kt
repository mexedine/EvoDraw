package com.evodraw.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.evodraw.app.ui.DrawingScreen
import com.evodraw.app.ui.theme.EvoDrawTheme
import com.evodraw.app.viewmodel.DrawingViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: DrawingViewModel = viewModel()
            val state by viewModel.uiState.collectAsState()

            EvoDrawTheme(customization = state.uiCustomization) {
                DrawingScreen(viewModel = viewModel)
            }
        }
    }
}
