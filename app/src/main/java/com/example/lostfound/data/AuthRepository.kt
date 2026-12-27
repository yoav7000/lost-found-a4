package com.example.lostfound.data

import kotlinx.coroutines.flow.StateFlow

/** The signed-in user. [uid] owns the user's items, in Room and online. */
data class User(val uid: String, val email: String)

/**
 * Email and password accounts. With Firebase set up this is Firebase Authentication; in offline mode an
 * in-memory stand-in ([com.example.lostfound.data.offline.InMemoryAuthRepository]).
 */
interface AuthRepository {
    /** The signed-in user, or null. Firebase keeps the session across app restarts. */
    val currentUser: StateFlow<User?>

    /** True when accounts and items stay on this phone because Firebase is not set up. */
    val offlineMode: Boolean

    suspend fun signIn(email: String, password: String): AuthResult

    suspend fun signUp(email: String, password: String): AuthResult

    suspend fun signOut()
}

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val error: AuthError) : AuthResult
}

/** Why a login or sign up failed. The screens show a message for each. */
enum class AuthError { WrongCredentials, EmailInUse, WeakPassword, InvalidEmail, Network, Unknown }
