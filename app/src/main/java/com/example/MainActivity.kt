package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.configureAppCheck
import com.example.ui.TriKataApp
import com.example.ui.theme.TriKataTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase AI operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            TriKataTheme {
                TriKataApp()
            }
        }
    }
}
