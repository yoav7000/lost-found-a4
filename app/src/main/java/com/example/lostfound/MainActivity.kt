package com.example.lostfound

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.lostfound.ui.navigation.LostFoundNavHost
import com.example.lostfound.ui.theme.LostFoundTheme

/** The app's only Activity. Every screen is a destination in [LostFoundNavHost]. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LostFoundTheme {
                LostFoundNavHost()
            }
        }
    }
}
