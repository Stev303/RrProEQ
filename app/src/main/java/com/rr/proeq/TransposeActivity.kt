package com.rr.proeq

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.main.MainScreen
import com.example.ui.theme.TransposeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class TransposeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TransposeTheme {
                MainScreen()
            }
        }
    }
}
