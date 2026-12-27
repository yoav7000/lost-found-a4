package com.example.lostfound.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidationTest {

    @Test
    fun anEmailIsRequiredAndMustLookLikeOne() {
        assertEquals(CredentialError.Required, validateEmail(""))
        assertEquals(CredentialError.Required, validateEmail("   "))
        assertEquals(CredentialError.InvalidEmail, validateEmail("test"))
        assertEquals(CredentialError.InvalidEmail, validateEmail("test@example"))
        assertEquals(CredentialError.InvalidEmail, validateEmail("te st@example.com"))
        assertNull(validateEmail("test@example.com"))
        assertNull(validateEmail("  test@example.com  "))
    }

    @Test
    fun loginNeedsAnyPassword() {
        assertEquals(CredentialError.Required, validateLoginPassword(""))
        assertNull(validateLoginPassword("x"))
    }

    @Test
    fun aNewPasswordNeedsSixCharacters() {
        assertEquals(CredentialError.Required, validateNewPassword(""))
        assertEquals(CredentialError.TooShort, validateNewPassword("12345"))
        assertNull(validateNewPassword("123456"))
    }

    @Test
    fun theConfirmationMustMatch() {
        assertEquals(CredentialError.Required, validateConfirmation("secret123", ""))
        assertEquals(CredentialError.Mismatch, validateConfirmation("secret123", "secret124"))
        assertNull(validateConfirmation("secret123", "secret123"))
    }
}
