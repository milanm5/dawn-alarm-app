package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AlarmViewModel
import com.example.ui.DawnAppRoot
import com.example.ui.theme.DawnTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DawnTheme {
                val vm: AlarmViewModel = viewModel()
                DawnAppRoot(viewModel = vm)
            }
        }
    }
}
