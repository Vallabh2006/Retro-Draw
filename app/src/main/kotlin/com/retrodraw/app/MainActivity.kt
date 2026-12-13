package com.retrodraw.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.retrodraw.app.ui.StudioScreen
import com.retrodraw.app.ui.StudioViewModel
import com.retrodraw.app.ui.theme.RetroDrawTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: StudioViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            RetroDrawTheme(darkTheme = state.darkTheme) {
                StudioScreen(viewModel = vm)
            }
        }
    }
}
