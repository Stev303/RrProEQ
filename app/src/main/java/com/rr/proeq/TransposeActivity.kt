package com.rr.proeq

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.example.main.MainScreen
import com.example.ui.theme.TransposeTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class TransposeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val firebaseReady = runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(
                    this,
                    FirebaseOptions.Builder()
                        .setApplicationId("1:000000000000:android:0000000000000000")
                        .setApiKey("rrproeq-local-transpose-no-remote-config-key")
                        .setProjectId("rrproeq-transpose-test")
                        .build()
                )
            }
        }.isSuccess

        setContent {
            TransposeTheme {
                TransposeScreen(firebaseReady = firebaseReady, onBack = ::finish)
            }
        }
    }
}

@Composable
private fun TransposeScreen(firebaseReady: Boolean, onBack: () -> Unit) {
    val failed = remember { mutableStateOf(!firebaseReady) }
    if (failed.value) {
        TransposeUnavailableScreen(onBack)
        return
    }

    try {
        MainScreen()
    } catch (_: Exception) {
        failed.value = true
        TransposeUnavailableScreen(onBack)
    }
}

@Composable
private fun TransposeUnavailableScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Transpose belum bisa dibuka. Aplikasi EQ tetap aman.",
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp
        )
        Button(onClick = onBack) {
            Text("Kembali ke Rr Pro EQ")
        }
    }
}
