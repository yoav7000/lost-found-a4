package com.example.lostfound.data

/** A problem with what the user typed on Login or Sign up, shown under the field. */
enum class CredentialError { Required, InvalidEmail, TooShort, Mismatch }

/** Firebase Authentication's own minimum password length. */
const val MIN_PASSWORD_LENGTH = 6

private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

fun validateEmail(email: String): CredentialError? = when {
    email.isBlank() -> CredentialError.Required
    !EMAIL.matches(email.trim()) -> CredentialError.InvalidEmail
    else -> null
}

/** Login only needs a password; Firebase decides whether it is right. */
fun validateLoginPassword(password: String): CredentialError? =
    if (password.isEmpty()) CredentialError.Required else null

fun validateNewPassword(password: String): CredentialError? = when {
    password.isEmpty() -> CredentialError.Required
    password.length < MIN_PASSWORD_LENGTH -> CredentialError.TooShort
    else -> null
}

fun validateConfirmation(password: String, confirmation: String): CredentialError? = when {
    confirmation.isEmpty() -> CredentialError.Required
    confirmation != password -> CredentialError.Mismatch
    else -> null
}
