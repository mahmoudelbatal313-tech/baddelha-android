package com.example.security

/**
 * Strict validation and normalization utilities for Egyptian phone numbers (E.164),
 * email addresses, full names, and strong passwords (>= 12 characters).
 */
object EgyptianPhoneValidator {

    private val ARABIC_INDIC_MAP = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9'
    )

    // Egyptian mobile networks: Vodafone (010), Etisalat/e& (011), Orange (012), WE (015)
    private val STRICT_EGYPT_E164_REGEX = Regex("^\\+201[0125][0-9]{8}$")

    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9._%+\\-]{1,64}@[A-Za-z0-9.\\-]{1,190}\\.[A-Za-z]{2,24}$"
    )

    private val COMMON_WEAK_PASSWORDS = setOf(
        "password1234", "123456789012", "qwerty123456", "baddelha1234",
        "egypt1234567", "admin1234567", "welcome12345", "iloveyou1234"
    )

    /**
     * Converts Arabic-Indic/Eastern-Arabic digits into ASCII digits.
     */
    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(ARABIC_INDIC_MAP[ch] ?: ch)
        }
        return sb.toString()
    }

    /**
     * Normalizes an Egyptian mobile phone input into strict E.164 format (+201[0125]XXXXXXXX).
     * Accepts formats like:
     * - 01012345678
     * - 1012345678
     * - 201012345678
     * - 00201012345678
     * - +20 10 1234 5678
     * - Arabic-Indic digits: ٠١٠١٢٣٤٥٦٧٨
     * Returns null if not a valid Egyptian mobile number.
     */
    fun normalizeToE164(rawInput: String): String? {
        val ascii = normalizeDigits(rawInput).trim()
        if (ascii.isEmpty()) return null

        val cleaned = ascii.replace(Regex("[\\s\\-()\\u200E\\u200F\\u061C]"), "")
        val normalized = when {
            cleaned.startsWith("+200") && cleaned.length == 14 -> "+20" + cleaned.substring(4)
            cleaned.startsWith("+20") -> cleaned
            cleaned.startsWith("0020") -> "+20" + cleaned.substring(4)
            cleaned.startsWith("20") && cleaned.length == 12 -> "+$cleaned"
            cleaned.startsWith("01") && cleaned.length == 11 -> "+20" + cleaned.substring(1)
            cleaned.startsWith("1") && cleaned.length == 10 -> "+20$cleaned"
            else -> return null
        }

        return if (STRICT_EGYPT_E164_REGEX.matches(normalized)) normalized else null
    }

    fun isValidEgyptianE164(e164: String): Boolean = STRICT_EGYPT_E164_REGEX.matches(e164)

    fun maskPhone(e164: String): String {
        if (e164.length < 8) return "****"
        return "${e164.take(5)}*****${e164.takeLast(3)}"
    }

    fun normalizeEmail(rawEmail: String): String = rawEmail.trim().lowercase()

    fun isValidEmail(rawEmail: String): Boolean {
        val email = normalizeEmail(rawEmail)
        return email.length in 5..254 && !email.contains("..") && EMAIL_REGEX.matches(email)
    }

    fun maskEmail(rawEmail: String): String {
        val email = normalizeEmail(rawEmail)
        val parts = email.split("@")
        if (parts.size != 2) return "***"
        val local = parts[0]
        val maskedLocal = when {
            local.length <= 2 -> "${local.firstOrNull() ?: '*'}*"
            else -> "${local.take(2)}***${local.last()}"
        }
        return "$maskedLocal@${parts[1]}"
    }

    fun isValidFullName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.length in 3..80 && trimmed.any { it.isLetter() }
    }

    /**
     * Evaluates password strength against BADDELHA's production policy:
     * - Minimum 12 characters
     * - Contains uppercase, lowercase, digit, and symbol (or 16+ char passphrase with mixed classes)
     * - Not a common weak password
     * - Never blocks pasting or password managers.
     */
    fun evaluatePassword(password: String): PasswordEvaluation {
        val minLengthOk = password.length >= 12
        val hasUpper = password.any { it.isUpperCase() }
        val hasLower = password.any { it.isLowerCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() && !it.isWhitespace() }
        val notCommon = password.lowercase().replace(Regex("\\s+"), "") !in COMMON_WEAK_PASSWORDS
        val noOuterWhitespace = password == password.trim() && password.isNotEmpty()

        val classesCount = listOf(hasUpper, hasLower, hasDigit, hasSymbol).count { it }
        val strongPassphrase = password.length >= 16 && classesCount >= 2
        val standardStrong = minLengthOk && classesCount >= 3 && hasDigit && (hasUpper || hasSymbol)
        val isValid = minLengthOk && notCommon && noOuterWhitespace && (standardStrong || strongPassphrase)

        val score = when {
            password.isEmpty() -> 0
            !minLengthOk -> 1
            !isValid -> 2
            password.length >= 16 && classesCount == 4 -> 4
            else -> 3
        }

        return PasswordEvaluation(
            isValid = isValid,
            score = score,
            hasMinLength = minLengthOk,
            hasUpper = hasUpper,
            hasLower = hasLower,
            hasDigit = hasDigit,
            hasSymbol = hasSymbol,
            notCommon = notCommon
        )
    }

    /**
     * Extracts a clean 6-digit numeric OTP from pasted text or SMS/email snippets.
     */
    fun extractSixDigitOtp(raw: String): String {
        return normalizeDigits(raw).filter { it.isDigit() }.take(6)
    }
}

data class PasswordEvaluation(
    val isValid: Boolean,
    val score: Int, // 0..4
    val hasMinLength: Boolean,
    val hasUpper: Boolean,
    val hasLower: Boolean,
    val hasDigit: Boolean,
    val hasSymbol: Boolean,
    val notCommon: Boolean
)
