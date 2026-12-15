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

enum class PhoneRegion(val dialCode: String) {
    AFGHANISTAN("+93"),
    IRAN("+98"),
}

object InputValidator {
    private const val MIN_PASSWORD_LENGTH = 8
    private const val MAX_INPUT_LENGTH = 128

    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
    )
    private val PHONE_CLEANUP_REGEX = Regex("[\\s\\-()]")
    private val AFGHAN_LOCAL_PHONE_REGEX = Regex("^07\\d{8}$")
    private val IRAN_LOCAL_PHONE_REGEX = Regex("^09\\d{9}$")
    private val IRAN_NATIONAL_NO_ZERO_REGEX = Regex("^9\\d{9}$")
    private val INTL_ZERO_ZERO_PHONE_REGEX = Regex("^00[1-9]\\d{7,14}$")
    private val INTL_E164_PHONE_REGEX = Regex("^\\+?[1-9]\\d{7,14}$")
    private val DOCUMENT_REGEX = Regex("^[A-Za-z0-9\\-/]{5,32}$")

    fun normalizeDigits(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeIdentifier(raw: String): String =
        normalizeDigits(raw.trim()).take(MAX_INPUT_LENGTH)

    fun normalizeRegistrationIdentifier(raw: String, region: PhoneRegion): String {
        val cleaned = normalizeIdentifier(raw)
        if (cleaned.isEmpty() || cleaned.contains('@')) return cleaned

        val compact = PHONE_CLEANUP_REGEX.replace(cleaned, "")
        return when {
            region == PhoneRegion.IRAN && IRAN_NATIONAL_NO_ZERO_REGEX.matches(compact) ->
                "+98$compact"
            else -> cleaned
        }
    }

    fun validateIdentifier(raw: String): IdentifierValidationError? {
        val cleaned = normalizeIdentifier(raw)
        if (cleaned.isEmpty()) return IdentifierValidationError.EMPTY

        if (EMAIL_REGEX.matches(cleaned)) return null

        val compactPhone = PHONE_CLEANUP_REGEX.replace(cleaned, "")
        if (
            AFGHAN_LOCAL_PHONE_REGEX.matches(compactPhone) ||
            IRAN_LOCAL_PHONE_REGEX.matches(compactPhone) ||
            INTL_ZERO_ZERO_PHONE_REGEX.matches(compactPhone) ||
            INTL_E164_PHONE_REGEX.matches(compactPhone)
        ) {
            return null
        }

        return IdentifierValidationError.INVALID_FORMAT
    }

    fun validatePassword(raw: String): PasswordValidationError? {
        if (raw.isEmpty()) return PasswordValidationError.EMPTY
        if (raw.length < MIN_PASSWORD_LENGTH || raw.length > MAX_INPUT_LENGTH) {
            return PasswordValidationError.TOO_SHORT
        }
        return null
    }

    private const val MIN_USERNAME_LENGTH = 3
    private const val MAX_USERNAME_LENGTH = 64
    private const val MIN_DEVICE_ID_LENGTH = 22
    private const val MAX_DEVICE_ID_LENGTH = 64
    private const val MIN_CHALLENGE_ID_LENGTH = 32
    private const val MAX_CHALLENGE_ID_LENGTH = 128
    private const val MIN_MFA_CODE_LENGTH = 4
    private const val MAX_MFA_CODE_LENGTH = 16
    private val DEVICE_ID_REGEX = Regex("^[A-Za-z0-9_-]{22,64}$")

    fun validateLoginUsername(raw: String): IdentifierValidationError? {
        val cleaned = normalizeIdentifier(raw)
        if (cleaned.isEmpty()) return IdentifierValidationError.EMPTY
        if (cleaned.length < MIN_USERNAME_LENGTH || cleaned.length > MAX_USERNAME_LENGTH) {
            return IdentifierValidationError.INVALID_FORMAT
        }
        return null
    }

    fun isValidDeviceId(raw: String): Boolean =
        raw.length in MIN_DEVICE_ID_LENGTH..MAX_DEVICE_ID_LENGTH && DEVICE_ID_REGEX.matches(raw)

    fun isValidChallengeId(raw: String): Boolean =
        raw.trim().length in MIN_CHALLENGE_ID_LENGTH..MAX_CHALLENGE_ID_LENGTH

    fun isValidMfaCode(raw: String): Boolean =
        normalizeDigits(raw.trim()).length in MIN_MFA_CODE_LENGTH..MAX_MFA_CODE_LENGTH

    fun validateFullName(raw: String): Boolean = raw.trim().length in 2..100

    fun validateDocumentNumber(raw: String): Boolean {
        val trimmed = normalizeDigits(raw.trim())
        return trimmed.isNotEmpty() && DOCUMENT_REGEX.matches(trimmed)
    }
}
