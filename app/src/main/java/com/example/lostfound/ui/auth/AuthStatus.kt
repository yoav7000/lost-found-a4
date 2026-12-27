package com.example.lostfound.ui.auth

import com.example.lostfound.data.AuthError

/** Where a login or sign up is. The cases exclude each other. */
sealed interface AuthStatus {
    /** The user is typing. */
    data object Idle : AuthStatus

    /** The request is running: fields and buttons are disabled and the button shows a progress indicator. */
    data object Working : AuthStatus

    /** The request failed; the message shows under the button until the user types again. */
    data class Failed(val error: AuthError) : AuthStatus

    /** Signed in: the screen leaves for the list. */
    data object SignedIn : AuthStatus
}
