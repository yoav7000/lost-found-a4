package com.example.lostfound

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lostfound.ui.navigation.LostFoundNavHost
import com.example.lostfound.ui.theme.LostFoundTheme

/** The app's only Activity. Every screen is a destination in [LostFoundNavHost]. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val auth = (application as LostFoundApplication).container.authRepository
        setContent {
            LostFoundTheme {
                // The start destination comes from the auth state when the Activity first starts.
                val signedIn = rememberSaveable { auth.currentUser.value != null }
                val user by auth.currentUser.collectAsStateWithLifecycle()
                LostFoundNavHost(signedIn = signedIn, hasUser = user != null)
            }
        }
    }
}
