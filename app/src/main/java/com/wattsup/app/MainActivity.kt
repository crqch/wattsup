package com.wattsup.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wattsup.app.ui.ArchitectureGate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as WattsApplication
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModelFactory(app.container),
            )
            ArchitectureGate(viewModel)
        }
    }
}
