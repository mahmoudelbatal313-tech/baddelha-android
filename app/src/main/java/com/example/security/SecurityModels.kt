package com.example.security

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserPrivateRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneE164: String = "",
    val emailVerified: Boolean = false,
    val phoneVerified: Boolean = false,
    val termsAcceptedAt: Timestamp? = null,
    val ageConfirmed18Plus: Boolean = false,
    val trustLevel: String = "UNVERIFIED", // UNVERIFIED, PARTIAL, VERIFIED, ADMIN
    val adminMfaRequired: Boolean = false,
    val isAdmin: Boolean = false,
    val linkedProviders: List<String> = emptyList(),
    val accountStatus: String = "ACTIVE", // ACTIVE, LOCKED, RECOVERY_PENDING, DELETED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isFullyVerified: Boolean
        get() = emailVerified && accountStatus == "ACTIVE"
}

@Keep
@IgnoreExtraProperties
data class SecuritySettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val biometricEnabledOnAnyDevice: Boolean = false,
    val mfaEnrolled: Boolean = false,
    val mfaMethods: List<String> = emptyList(), // "totp", "phone"
    val mfaRequired: Boolean = false,
    val newDeviceAlerts: Boolean = true,
    val loginNotifications: Boolean = true,
    val sessionVersion: Long = 1L,
    val failedLoginAttempts: Long = 0L,
    val lockedUntil: Timestamp? = null,
    @ServerTimestamp val passwordUpdatedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrustedDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "", // Random UUID installation ID (never IMEI)
    val deviceName: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val approximateRegion: String = "Egypt",
    val biometricEnrolled: Boolean = false,
    val trusted: Boolean = true,
    val status: String = "ACTIVE", // ACTIVE, REVOKED
    @ServerTimestamp val firstSeenAt: Timestamp? = null,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    val revokedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val androidVersion: String = "",
    val approximateRegion: String = "Egypt",
    val authMethod: String = "password",
    val status: String = "ACTIVE", // ACTIVE, REVOKED, EXPIRED
    val sessionVersion: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val revokedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SecurityEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val titleAr: String = "",
    val titleEn: String = "",
    val detailsAr: String = "",
    val detailsEn: String = "",
    val deviceModel: String = "",
    val approximateRegion: String = "Egypt",
    val severity: String = "INFO", // INFO, WARNING, CRITICAL
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class BiometricHardwareStatus {
    AVAILABLE,
    NOT_ENROLLED,
    NO_HARDWARE,
    HARDWARE_UNAVAILABLE,
    SECURITY_UPDATE_REQUIRED,
    UNSUPPORTED
}

enum class LoginMethodTab {
    EMAIL_PASSWORD,
    PHONE_PASSWORD,
    PHONE_OTP
}

enum class OtpPurpose(val raw: String) {
    EMAIL_VERIFICATION("email_verification"),
    ACCOUNT_RECOVERY("account_recovery"),
    EMAIL_CHANGE("email_change")
}

data class RegistrationInput(
    val fullName: String,
    val phoneRaw: String,
    val emailRaw: String,
    val password: String,
    val confirmPassword: String,
    val acceptedTerms: Boolean,
    val confirmedAge18Plus: Boolean
)

data class OtpChallengeSession(
    val challengeId: String = "",
    val emailMasked: String = "",
    val purpose: OtpPurpose = OtpPurpose.EMAIL_VERIFICATION,
    val expiresAtMillis: Long = 0L,
    val resendAvailableAtMillis: Long = 0L,
    val attemptsRemaining: Int = 5
)

data class MfaEnrollmentData(
    val totpSecretKey: String = "",
    val totpQrUri: String = "",
    val enrolledFactors: List<EnrolledFactorSummary> = emptyList()
)

data class EnrolledFactorSummary(
    val uid: String,
    val factorId: String,
    val displayName: String,
    val enrollmentTimestampSeconds: Long
)
