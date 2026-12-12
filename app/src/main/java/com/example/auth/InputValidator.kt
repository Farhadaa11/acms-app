package com.example.auth

enum class IdentifierValidationError {
    EMPTY,
    INVALID_FORMAT,
}

enum class PasswordValidationError {
    EMPTY,
    TOO_SHORT,
}

enum class RegistrationFieldError {
    EMPTY_NAME,
    INVALID_DOCUMENT,
}

object InputValidator {
    private const val MIN_PASSWORD_LENGTH = 8
    private const val MAX_INPUT_LENGTH = 128

    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
    )
    private val PHONE_CLEANUP_REGEX = Regex("[\\s\\-()]")
    private val PHONE_REGEX = Regex("^(\\+?[1-9]\\d{7,14}|07\\d{8})$")
    private val DOCUMENT_REGEX = Regex("^[A-Za-z0-9\\-/]{5,32}$")

    fun normalizeIdentifier(raw: String): String = raw.trim().take(MAX_INPUT_LENGTH)

    fun validateIdentifier(raw: String): IdentifierValidationError? {
        val cleaned = normalizeIdentifier(raw)
        if (cleaned.isEmpty()) return IdentifierValidationError.EMPTY

        if (EMAIL_REGEX.matches(cleaned)) return null

        val compactPhone = PHONE_CLEANUP_REGEX.replace(cleaned, "")
        if (PHONE_REGEX.matches(compactPhone)) return null

        return IdentifierValidationError.INVALID_FORMAT
    }

    fun validatePassword(raw: String): PasswordValidationError? {
        if (raw.isEmpty()) return PasswordValidationError.EMPTY
        if (raw.length < MIN_PASSWORD_LENGTH || raw.length > MAX_INPUT_LENGTH) {
            return PasswordValidationError.TOO_SHORT
        }
        return null
    }

    fun validateFullName(raw: String): Boolean = raw.trim().length in 2..100

    fun validateDocumentNumber(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.isNotEmpty() && DOCUMENT_REGEX.matches(trimmed)
    }
}
