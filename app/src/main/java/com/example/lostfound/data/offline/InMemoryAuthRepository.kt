package com.example.lostfound.data.offline

import com.example.lostfound.data.AuthError
import com.example.lostfound.data.AuthRepository
import com.example.lostfound.data.AuthResult
import com.example.lostfound.data.MIN_PASSWORD_LENGTH
import com.example.lostfound.data.User
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * The stand-in for Firebase Authentication in offline mode and in tests. Accounts live in memory, so after
 * a restart you sign up again. The uid comes from the email, so signing up again with the same email gives
 * the same user and brings back that user's items from Room. [delayMillis] imitates a network round trip,
 * so the progress indicator can be seen.
 */
class InMemoryAuthRepository(private val delayMillis: Long = 400) : AuthRepository {

    private val passwords = mutableMapOf<String, String>()
    private val user = MutableStateFlow<User?>(null)
    override val currentUser: StateFlow<User?> = user.asStateFlow()

    override val offlineMode: Boolean = true

    override suspend fun signIn(email: String, password: String): AuthResult {
        delay(delayMillis)
        val key = email.trim().lowercase()
        if (passwords[key] != password) return AuthResult.Failure(AuthError.WrongCredentials)
        user.value = userFor(key)
        return AuthResult.Success
    }

    override suspend fun signUp(email: String, password: String): AuthResult {
        delay(delayMillis)
        val key = email.trim().lowercase()
        return when {
            key in passwords -> AuthResult.Failure(AuthError.EmailInUse)
            password.length < MIN_PASSWORD_LENGTH -> AuthResult.Failure(AuthError.WeakPassword)
            else -> {
                passwords[key] = password
                user.value = userFor(key)
                AuthResult.Success
            }
        }
    }

    override suspend fun signOut() {
        user.value = null
    }

    private fun userFor(email: String) = User(uid = uidFor(email), email = email)

    companion object {
        /** The same email always gives the same uid. */
        fun uidFor(email: String): String =
            "local-" + UUID.nameUUIDFromBytes(email.trim().lowercase().toByteArray()).toString()
    }
}
