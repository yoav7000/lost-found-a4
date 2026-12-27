package com.example.lostfound.data.firebase

import com.example.lostfound.data.AuthError
import com.example.lostfound.data.AuthRepository
import com.example.lostfound.data.AuthResult
import com.example.lostfound.data.User
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/** Email and password accounts with Firebase Authentication. The calls are asynchronous (`await()`). */
class FirebaseAuthRepository(private val auth: FirebaseAuth) : AuthRepository {

    private val user = MutableStateFlow(auth.currentUser?.toUser())
    override val currentUser: StateFlow<User?> = user.asStateFlow()

    override val offlineMode: Boolean = false

    init {
        auth.addAuthStateListener { user.value = it.currentUser?.toUser() }
    }

    override suspend fun signIn(email: String, password: String): AuthResult = call {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    override suspend fun signUp(email: String, password: String): AuthResult = call {
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
    }

    override suspend fun signOut() {
        auth.signOut()
        user.value = null
    }

    private suspend fun call(block: suspend () -> Unit): AuthResult = try {
        block()
        user.value = auth.currentUser?.toUser()
        AuthResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthWeakPasswordException) {
        AuthResult.Failure(AuthError.WeakPassword)
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        // Also thrown for a malformed email; with email enumeration protection, for an unknown email too.
        AuthResult.Failure(if (e.errorCode == "ERROR_INVALID_EMAIL") AuthError.InvalidEmail else AuthError.WrongCredentials)
    } catch (e: FirebaseAuthInvalidUserException) {
        AuthResult.Failure(AuthError.WrongCredentials)
    } catch (e: FirebaseAuthUserCollisionException) {
        AuthResult.Failure(AuthError.EmailInUse)
    } catch (e: FirebaseNetworkException) {
        AuthResult.Failure(AuthError.Network)
    } catch (e: Exception) {
        AuthResult.Failure(AuthError.Unknown)
    }

    private fun FirebaseUser.toUser() = User(uid = uid, email = email.orEmpty())
}
