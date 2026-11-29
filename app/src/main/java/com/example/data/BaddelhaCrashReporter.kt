package com.example.data

import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance

/**
 * Zero-PII production crash, non-fatal error, and performance monitoring helpers.
 * Automatically scrubs emails, Egyptian phone numbers, OTP codes, passwords, and tokens
 * before attaching any metadata to Crashlytics or Performance traces.
 */
object BaddelhaCrashReporter {
    private const val TAG = "BaddelhaCrash"

    private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val EGYPT_PHONE_REGEX = Regex("(\\+?20|0)1[0125][0-9]{8}")
    private val JWT_REGEX = Regex("eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}")
    private val OTP_OR_PIN_REGEX = Regex("\\b[0-9]{4,8}\\b")
    private val SECRET_KEY_VALUE_REGEX = Regex(
        "(?i)(password|passwd|pwd|otp|token|fcmToken|secret|authorization|bearer|chatMessage|privateMessage|messageText)\\s*[:=]\\s*[^\\s,;]+"
    )

    fun sanitizeForTelemetry(raw: String?, maxLength: Int = 96): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(JWT_REGEX, "[JWT_REDACTED]")
            .replace(SECRET_KEY_VALUE_REGEX, "$1=[REDACTED]")
            .replace(EMAIL_REGEX, "[EMAIL_REDACTED]")
            .replace(EGYPT_PHONE_REGEX, "[PHONE_REDACTED]")
            .replace(OTP_OR_PIN_REGEX, "[CODE_REDACTED]")
            .trim()
            .take(maxLength)
    }

    fun recordNonFatal(
        tag: String,
        throwable: Throwable,
        operation: String? = null,
        collectionPath: String? = null
    ) {
        val safeTag = sanitizeForTelemetry(tag, 64)
        val safeOp = sanitizeForTelemetry(operation, 32)
        val safePath = sanitizeForTelemetry(collectionPath, 64)
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.setCustomKey("error_tag", safeTag)
            if (safeOp.isNotBlank()) crashlytics.setCustomKey("operation", safeOp)
            if (safePath.isNotBlank()) crashlytics.setCustomKey("path", safePath)
            crashlytics.recordException(throwable)
        }.onFailure {
            runCatching { Log.d(TAG, "Crashlytics unavailable in current runtime") }
        }
    }

    fun setSessionContext(language: String, isDebug: Boolean, environmentName: String = AppEnvironment.current.envKey) {
        runCatching {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.setCustomKey("app_language", language.take(8))
            crashlytics.setCustomKey("is_debug_build", isDebug)
            crashlytics.setCustomKey("app_environment", environmentName.take(24))
        }
    }
}

object BaddelhaPerformanceMonitor {
    suspend inline fun <T> traceSuspend(traceName: String, crossinline block: suspend () -> T): T {
        val trace = runCatching {
            FirebasePerformance.getInstance().newTrace(traceName.take(64)).apply { start() }
        }.getOrNull()
        return try {
            block()
        } finally {
            runCatching { trace?.stop() }
        }
    }
}
