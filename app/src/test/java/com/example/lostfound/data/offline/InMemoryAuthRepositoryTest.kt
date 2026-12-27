package com.example.lostfound.data.offline

import com.example.lostfound.data.AuthError
import com.example.lostfound.data.AuthResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryAuthRepositoryTest {

    private val auth = InMemoryAuthRepository(delayMillis = 0)

    @Test
    fun signUpSignsTheNewUserIn() = runTest {
        assertNull(auth.currentUser.value)
        assertEquals(AuthResult.Success, auth.signUp("test@example.com", "secret123"))
        assertEquals("test@example.com", auth.currentUser.value?.email)
        assertTrue(auth.offlineMode)
    }

    @Test
    fun anEmailCanHaveOnlyOneAccountWhateverItsCase() = runTest {
        auth.signUp("test@example.com", "secret123")
        assertEquals(AuthResult.Failure(AuthError.EmailInUse), auth.signUp("Test@Example.com", "other123"))
    }

    @Test
    fun aShortPasswordIsWeak() = runTest {
        assertEquals(AuthResult.Failure(AuthError.WeakPassword), auth.signUp("test@example.com", "12345"))
        assertNull(auth.currentUser.value)
    }

    @Test
    fun signInNeedsTheRightPassword() = runTest {
        auth.signUp("test@example.com", "secret123")
        auth.signOut()
        assertNull(auth.currentUser.value)

        assertEquals(AuthResult.Failure(AuthError.WrongCredentials), auth.signIn("test@example.com", "wrong-password"))
        assertNull(auth.currentUser.value)
        assertEquals(AuthResult.Failure(AuthError.WrongCredentials), auth.signIn("nobody@example.com", "secret123"))

        assertEquals(AuthResult.Success, auth.signIn("test@example.com", "secret123"))
        assertNotNull(auth.currentUser.value)
    }

    @Test
    fun theSameEmailAlwaysGivesTheSameUid() = runTest {
        auth.signUp("test@example.com", "secret123")
        val uid = auth.currentUser.value!!.uid
        // After a restart the accounts are gone; signing up again gives the same user, so Room's items come back.
        val afterRestart = InMemoryAuthRepository(delayMillis = 0)
        afterRestart.signUp("TEST@example.com", "secret123")
        assertEquals(uid, afterRestart.currentUser.value!!.uid)
        assertEquals(uid, InMemoryAuthRepository.uidFor("test@example.com"))
    }
}
