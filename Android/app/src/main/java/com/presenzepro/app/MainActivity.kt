package com.presenzepro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.presenzepro.app.app.PresenzeViewModel
import com.presenzepro.app.ui.theme.PresenzeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PresenzeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PresenzeTheme {
                PresenzeApp(viewModel)
            }
        }
    }
}
