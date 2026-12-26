package com.example.auth

import java.nio.charset.StandardCharsets

enum class IdentifierValidationError {
    EMPTY,
    INVALID_FORMAT,
}

enum class PasswordValidationError {
    EMPTY,
    TOO_SHORT,
    TOO_LONG_BYTES,
    MISSING_LETTER_OR_DIGIT,
    MISSING_STRONG_POLICY,
    MISMATCH,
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
    private const val MIN_LOGIN_PASSWORD_LENGTH = 8
    private const val MIN_REGISTRATION_PASSWORD_LENGTH = 10
    private const val MAX_BCRYPT_BYTES = 72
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
    private val PROFILE_PHONE_REGEX = Regex("^\\+?[0-9]{8,15}$")
    private val DOCUMENT_REGEX = Regex("^[A-Za-z0-9/-]{4,40}$")
    private val REGISTER_USERNAME_REGEX = Regex("^[A-Za-z0-9._]{3,40}$")
    private val POSTAL_CODE_REGEX = Regex("^[A-Za-z0-9\\- ]{4,12}$")
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val RECEIPT_REF_REGEX = Regex("^[A-Za-z0-9_/-]{4,40}$")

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

    fun validateEmail(raw: String): Boolean {
        val cleaned = normalizeIdentifier(raw)
        return EMAIL_REGEX.matches(cleaned)
    }

    fun validateProfilePhone(raw: String): Boolean {
        val compact = PHONE_CLEANUP_REGEX.replace(normalizeDigits(raw.trim()), "")
        return PROFILE_PHONE_REGEX.matches(compact)
    }

    fun normalizeProfilePhone(raw: String): String =
        PHONE_CLEANUP_REGEX.replace(normalizeDigits(raw.trim()), "")

    fun validateRegistrationUsername(raw: String): Boolean =
        REGISTER_USERNAME_REGEX.matches(raw.trim())

    fun validatePassword(raw: String): PasswordValidationError? {
        if (raw.isEmpty()) return PasswordValidationError.EMPTY
        if (raw.length < MIN_LOGIN_PASSWORD_LENGTH || raw.length > MAX_INPUT_LENGTH) {
            return PasswordValidationError.TOO_SHORT
        }
        return null
    }

    /**
     * Registration password (`mobile-fa.md` Section 4):
     * Must contain letter + digit, >= 10 chars, <= 72 UTF-8 bytes.
     */
    fun validateRegistrationPassword(raw: String): PasswordValidationError? {
        if (raw.isEmpty()) return PasswordValidationError.EMPTY
        if (raw.codePointCount(0, raw.length) < MIN_REGISTRATION_PASSWORD_LENGTH) return PasswordValidationError.TOO_SHORT
        if (raw.toByteArray(StandardCharsets.UTF_8).size > MAX_BCRYPT_BYTES) {
            return PasswordValidationError.TOO_LONG_BYTES
        }
        val hasLetter = raw.any { it in 'a'..'z' || it in 'A'..'Z' }
        val hasDigit = raw.any { it in '0'..'9' }
        if (!hasLetter || !hasDigit) return PasswordValidationError.MISSING_LETTER_OR_DIGIT
        return null
    }

    /**
     * Recovery/reset password (`mobile-fa.md` Section 4):
     * Must contain uppercase, lowercase, digit, and symbol, >= 10 chars, <= 72 bytes.
     */
    fun validateStrongRecoveryPassword(raw: String): PasswordValidationError? {
        if (raw.isEmpty()) return PasswordValidationError.EMPTY
        if (raw.length < MIN_REGISTRATION_PASSWORD_LENGTH) return PasswordValidationError.TOO_SHORT
        if (raw.toByteArray(StandardCharsets.UTF_8).size > MAX_BCRYPT_BYTES) {
            return PasswordValidationError.TOO_LONG_BYTES
        }
        val hasUpper = raw.any { it.isUpperCase() }
        val hasLower = raw.any { it.isLowerCase() }
        val hasDigit = raw.any { it.isDigit() }
        val hasSymbol = raw.any { !it.isLetterOrDigit() }
        if (!hasUpper || !hasLower || !hasDigit || !hasSymbol) {
            return PasswordValidationError.MISSING_STRONG_POLICY
        }
        return null
    }

    private const val MIN_USERNAME_LENGTH = 3
    private const val MAX_USERNAME_LENGTH = 64
    private const val MIN_DEVICE_ID_LENGTH = 22
    private const val MAX_DEVICE_ID_LENGTH = 64
    private const val MIN_CHALLENGE_ID_LENGTH = 16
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

    fun isValidSixDigitOtp(raw: String): Boolean {
        val clean = normalizeDigits(raw.trim())
        return clean.length == 6 && clean.all { it.isDigit() }
    }

    fun validateFullName(raw: String): Boolean = raw.trim().length in 2..100

    fun validateDocumentNumber(raw: String): Boolean {
        val trimmed = normalizeDigits(raw.trim())
        return trimmed.isNotEmpty() && DOCUMENT_REGEX.matches(trimmed)
    }

    fun validatePostalCode(raw: String): Boolean =
        POSTAL_CODE_REGEX.matches(normalizeDigits(raw.trim()))

    fun validateBirthDate(raw: String): Boolean {
        val iso = normalizeDigits(raw.trim())
        if (!validateIsoDate(iso) || iso < "1900-01-01") return false
        val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        format.isLenient = false
        return runCatching { format.parse(iso)!! <= java.util.Date() }.getOrDefault(false)
    }

    fun validateIsoDate(raw: String): Boolean =
        ISO_DATE_REGEX.matches(normalizeDigits(raw.trim()))

    fun validateReceiptReference(raw: String): Boolean {
        val clean = normalizeDigits(raw.trim())
        if (!RECEIPT_REF_REGEX.matches(clean)) return false
        return clean.count { it.isLetterOrDigit() } >= 4
    }

    fun isValidIdempotencyKey(raw: String): Boolean =
        raw.length in 16..128 && raw.all { it.isLetterOrDigit() || it == '-' || it == '_' }
}
