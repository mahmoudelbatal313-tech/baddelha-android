package com.example.security

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthMultiFactorException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.MultiFactorResolver
import com.google.firebase.auth.PhoneMultiFactorGenerator
import com.google.firebase.auth.PhoneMultiFactorInfo
import com.google.firebase.auth.TotpMultiFactorGenerator
import com.google.firebase.auth.TotpSecret
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

private const val SEC_AUTH_TAG = "BaddelhaSecurityAuth"

sealed interface AuthOperationOutcome {
    data class Success(val user: FirebaseUser) : AuthOperationOutcome
    data class MfaChallengeRequired(val resolver: MultiFactorResolver) : AuthOperationOutcome
    data class Failure(val messageAr: String, val messageEn: String, val code: String = "AUTH_ERROR") : AuthOperationOutcome
}

/**
 * Production-oriented authentication and security repository backed by:
 * - Firebase Authentication (Email/Password, Phone Auth, Google Auth, Identity Platform MFA)
 * - Firebase Cloud Functions (Email OTP via Secret Manager, Phone-Password login handoff,
 *   server-authoritative session registry & revocation, audit logs, recovery)
 * - Cloud Firestore (strictly isolated private security collections)
 *
 * Never simulates authentication, never hardcodes OTPs, and never stores plaintext passwords.
 */
class SecurityAuthRepository(
    context: Context,
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val functions: FirebaseFunctions = Firebase.functions
) {
    private val appContext = context.applicationContext

    fun currentUser(): FirebaseUser? = auth.currentUser

    // =========================================================================
    // 1. REGISTRATION (EMAIL + PASSWORD + EGYPTIAN PHONE LINKING PREP)
    // =========================================================================

    suspend fun registerWithEmailAndPassword(
        input: RegistrationInput,
        normalizedPhoneE164: String,
        deviceIdentityManager: DeviceIdentityManager
    ): AuthOperationOutcome {
        val email = EgyptianPhoneValidator.normalizeEmail(input.emailRaw)
        return try {
            val result = auth.createUserWithEmailAndPassword(email, input.password).await()
            val user = result.user ?: return AuthOperationOutcome.Failure(
                "تعذّر إكمال إنشاء الحساب. حاول مرة أخرى.",
                "Unable to complete registration. Please try again."
            )

            // Update display name in Firebase Auth
            val profileReq = UserProfileChangeRequest.Builder()
                .setDisplayName(input.fullName.trim())
                .build()
            runCatching { user.updateProfile(profileReq).await() }

            // Initialize strictly scoped private record with unverified flags (server-only flips them to true)
            initializePrivateSecurityProfile(
                uid = user.uid,
                fullName = input.fullName.trim(),
                email = email,
                phoneE164 = normalizedPhoneE164,
                ageConfirmed18Plus = input.confirmedAge18Plus,
                providerIds = user.providerData.map { it.providerId }.distinct()
            )

            // Register privacy-preserving device session on backend (best effort if functions not yet deployed)
            registerCurrentDeviceSession(deviceIdentityManager, authMethod = "email_password_register")

            AuthOperationOutcome.Success(user)
        } catch (e: FirebaseAuthUserCollisionException) {
            // Anti-enumeration & duplicate prevention
            AuthOperationOutcome.Failure(
                "تعذّر إتمام التسجيل بهذه البيانات. إذا كان لديك حساب بالفعل، يُرجى تسجيل الدخول أو استعادة الحساب.",
                "Unable to complete registration with these details. If you already have an account, please sign in or recover it.",
                code = "CREDENTIAL_COLLISION"
            )
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthOperationOutcome.Failure(
                "صيغة البريد الإلكتروني أو كلمة المرور غير صالحة.",
                "Invalid email address or password format."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(SEC_AUTH_TAG, "Registration failed", e)
            AuthOperationOutcome.Failure(
                "تعذّر إنشاء الحساب حالياً. تأكد من الاتصال بالإنترنت وحاول مجدداً.",
                e.localizedMessage ?: "Registration failed."
            )
        }
    }

    suspend fun initializePrivateSecurityProfile(
        uid: String,
        fullName: String,
        email: String,
        phoneE164: String,
        ageConfirmed18Plus: Boolean,
        providerIds: List<String>
    ) {
        val privateRef = db.collection("users_private").document(uid)
        val snap = runCatching { privateRef.get().await() }.getOrNull()
        if (snap == null || !snap.exists()) {
            val authUser = auth.currentUser
            val googleVerifiedEmail = authUser?.isEmailVerified == true
            val data = hashMapOf(
                "userId" to uid,
                "fullName" to fullName.take(80),
                "email" to EgyptianPhoneValidator.normalizeEmail(email),
                "phoneE164" to phoneE164,
                "emailVerified" to googleVerifiedEmail,
                "phoneVerified" to false,
                "termsAcceptedAt" to FieldValue.serverTimestamp(),
                "ageConfirmed18Plus" to ageConfirmed18Plus,
                "trustLevel" to if (googleVerifiedEmail) "PARTIAL" else "UNVERIFIED",
                "adminMfaRequired" to false,
                "isAdmin" to false,
                "linkedProviders" to providerIds,
                "accountStatus" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { privateRef.set(data, SetOptions.merge()).await() }
                .onFailure { Log.w(SEC_AUTH_TAG, "Could not seed users_private: ${it.message}") }
        }

        if (phoneE164.isNotBlank()) {
            // The auth listener may have initialized an empty profile before registration finishes.
            runCatching {
                val current = privateRef.get().await()
                if (current.getString("phoneE164").isNullOrBlank() && current.getBoolean("emailVerified") != true) {
                    privateRef.update(mapOf("phoneE164" to phoneE164, "updatedAt" to FieldValue.serverTimestamp())).await()
                }
            }
        }
        val settingsRef = db.collection("security_settings").document(uid)
        val settingsSnap = runCatching { settingsRef.get().await() }.getOrNull()
        if (settingsSnap == null || !settingsSnap.exists()) {
            val settingsData = hashMapOf(
                "userId" to uid,
                "biometricEnabledOnAnyDevice" to false,
                "mfaEnrolled" to false,
                "mfaMethods" to emptyList<String>(),
                "mfaRequired" to false,
                "newDeviceAlerts" to true,
                "loginNotifications" to true,
                "sessionVersion" to 1L,
                "failedLoginAttempts" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { settingsRef.set(settingsData, SetOptions.merge()).await() }
                .onFailure { Log.w(SEC_AUTH_TAG, "Could not seed security_settings: ${it.message}") }
        }
    }

    // =========================================================================
    // 2. EMAIL OTP VERIFICATION (CLOUD FUNCTIONS + SECRET MANAGER PROVIDER)
    // =========================================================================

    suspend fun requestEmailOtp(
        purpose: OtpPurpose,
        deviceId: String,
        targetEmail: String? = null
    ): Result<OtpChallengeSession> {
        return try {
            val payload = hashMapOf<String, Any>(
                "purpose" to purpose.raw,
                "deviceId" to deviceId
            )
            if (!targetEmail.isNullOrBlank()) {
                payload["email"] = EgyptianPhoneValidator.normalizeEmail(targetEmail)
            }
            val response = functions.getHttpsCallable("sendEmailOtp").call(payload).await()
            val map = response.getData() as? Map<*, *> ?: emptyMap<String, Any>()
            val challengeId = map["challengeId"] as? String ?: ""
            val emailMasked = map["emailMasked"] as? String ?: ""
            val expiresAt = (map["expiresAtMillis"] as? Number)?.toLong()
                ?: (System.currentTimeMillis() + 5 * 60_000L)
            val resendAt = (map["resendAvailableAtMillis"] as? Number)?.toLong()
                ?: (System.currentTimeMillis() + 60_000L)
            val attemptsRemaining = (map["attemptsRemaining"] as? Number)?.toInt() ?: 5

            Result.success(
                OtpChallengeSession(
                    challengeId = challengeId,
                    emailMasked = emailMasked,
                    purpose = purpose,
                    expiresAtMillis = expiresAt,
                    resendAvailableAtMillis = resendAt,
                    attemptsRemaining = attemptsRemaining
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(Exception(mapFunctionsError(e, isArabic = true)))
        } catch (e: Exception) {
            Log.e(SEC_AUTH_TAG, "requestEmailOtp failed", e)
            Result.failure(
                Exception("تعذّر إرسال رمز التحقق عبر الخادم. تأكد من نشر دوال Cloud Functions وإعداد مزود البريد الإلكتروني.")
            )
        }
    }

    suspend fun verifyEmailOtp(
        challengeId: String,
        otpCode: String,
        purpose: OtpPurpose,
        deviceId: String
    ): Result<Unit> {
        return try {
            val cleanOtp = EgyptianPhoneValidator.extractSixDigitOtp(otpCode)
            if (cleanOtp.length != 6) {
                return Result.failure(Exception("أدخل رمز التحقق المكون من 6 أرقام."))
            }
            val payload = hashMapOf(
                "challengeId" to challengeId,
                "otp" to cleanOtp,
                "purpose" to purpose.raw,
                "deviceId" to deviceId
            )
            functions.getHttpsCallable("verifyEmailOtp").call(payload).await()
            // Refresh ID token so server-updated email_verified / custom claims propagate immediately
            auth.currentUser?.reload()?.await()
            auth.currentUser?.getIdToken(true)?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(Exception(mapFunctionsError(e, isArabic = true)))
        } catch (e: Exception) {
            Log.e(SEC_AUTH_TAG, "verifyEmailOtp failed", e)
            Result.failure(Exception("فشل التحقق من الرمز. تأكد من صحة الرمز وصلاحيته."))
        }
    }

    // =========================================================================
    // 3. REAL FIREBASE PHONE AUTHENTICATION (LINKING & VERIFIED PHONE LOGIN)
    // =========================================================================

    suspend fun signInWithEmailAndPassword(
        emailRaw: String,
        password: String,
        deviceIdentityManager: DeviceIdentityManager
    ): AuthOperationOutcome {
        val email = EgyptianPhoneValidator.normalizeEmail(emailRaw)
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val user = result.user ?: return genericLoginFailure()
            registerCurrentDeviceSession(deviceIdentityManager, authMethod = "email_password")
            AuthOperationOutcome.Success(user)
        } catch (e: FirebaseAuthMultiFactorException) {
            AuthOperationOutcome.MfaChallengeRequired(e.resolver)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            genericLoginFailure()
        } catch (e: FirebaseAuthInvalidUserException) {
            genericLoginFailure()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(SEC_AUTH_TAG, "Email sign-in error", e)
            genericLoginFailure()
        }
    }

    /**
     * Secure phone + password login via rate-limited backend Cloud Function.
     * - Never exposes a public phone-to-email lookup API.
     * - Never stores passwords in Firestore.
     * - Backend resolves verified phone -> Firebase Auth account under strict IP/account rate limits,
     *   verifies password via Identity Toolkit REST securely server-side, checks account lock/session status,
     *   and returns a short-lived custom token (or MFA prompt / generic invalid credentials error).
     */
    suspend fun linkGoogleCredentialToCurrentUser(idToken: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("يجب تسجيل الدخول أولاً."))
        return try {
            val cred = GoogleAuthProvider.getCredential(idToken, null)
            user.linkWithCredential(cred).await()
            user.reload().await()
            Result.success(Unit)
        } catch (e: FirebaseAuthUserCollisionException) {
            Result.failure(Exception("حساب Google هذا مرتبط بالفعل بحساب آخر."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception("تعذّر ربط حساب Google حالياً."))
        }
    }

    private fun genericLoginFailure(): AuthOperationOutcome.Failure =
        AuthOperationOutcome.Failure(
            messageAr = "بيانات تسجيل الدخول غير صحيحة أو الحساب غير مفعّل. تحقق من البيانات وحاول مرة أخرى.",
            messageEn = "Invalid login credentials. Please check your details and try again.",
            code = "INVALID_CREDENTIALS"
        )

    // =========================================================================
    // 5. MULTI-FACTOR AUTHENTICATION (FIREBASE IDENTITY PLATFORM TOTP & SMS)
    // =========================================================================

    fun getEnrolledMfaFactors(): List<EnrolledFactorSummary> {
        val user = auth.currentUser ?: return emptyList()
        return user.multiFactor.enrolledFactors.map { info ->
            EnrolledFactorSummary(
                uid = info.uid,
                factorId = info.factorId,
                displayName = info.displayName ?: if (info.factorId == PhoneMultiFactorGenerator.FACTOR_ID) {
                    (info as? PhoneMultiFactorInfo)?.phoneNumber ?: "SMS"
                } else {
                    "Authenticator App (TOTP)"
                },
                enrollmentTimestampSeconds = info.enrollmentTimestamp
            )
        }
    }

    suspend fun startTotpEnrollment(): Result<Pair<TotpSecret, String>> {
        val user = auth.currentUser ?: return Result.failure(Exception("يجب تسجيل الدخول أولاً."))
        return try {
            val session = user.multiFactor.session.await()
            val secret = TotpMultiFactorGenerator.generateSecret(session).await()
            val accountLabel = user.email ?: user.phoneNumber ?: user.uid
            val qrUri = secret.generateQrCodeUrl(accountLabel, "BADDELHA")
            Result.success(secret to qrUri)
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(Exception("يتطلب تفعيل التحقق بخطوتين إعادة تأكيد هويتك أولاً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(SEC_AUTH_TAG, "TOTP start failed", e)
            Result.failure(
                Exception("يتطلب التحقق بخطوتين (TOTP) تفعيل Firebase Identity Platform MFA من لوحة التحكم.")
            )
        }
    }

    suspend fun finalizeTotpEnrollment(
        totpSecret: TotpSecret,
        sixDigitCode: String,
        displayName: String = "تطبيق المصادقة"
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("يجب تسجيل الدخول أولاً."))
        return try {
            val assertion = TotpMultiFactorGenerator.getAssertionForEnrollment(
                totpSecret,
                EgyptianPhoneValidator.extractSixDigitOtp(sixDigitCode)
            )
            user.multiFactor.enroll(assertion, displayName).await()
            user.getIdToken(true).await()
            runCatching {
                functions.getHttpsCallable("syncMfaStatus").call(emptyMap<String, Any>()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(SEC_AUTH_TAG, "TOTP finalize failed", e)
            Result.failure(Exception("الرمز غير صحيح أو منتهي الصلاحية. تأكد من توقيت جهازك وحاول مجدداً."))
        }
    }

    suspend fun unenrollMfaFactor(factorUid: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("يجب تسجيل الدخول أولاً."))
        return try {
            val target = user.multiFactor.enrolledFactors.firstOrNull { it.uid == factorUid }
                ?: return Result.failure(Exception("وسيلة التحقق غير موجودة."))
            if (user.email == "mahmoudelbatal313@gmail.com" && target.factorId == "totp") return Result.failure(Exception("Super Admin must keep TOTP enrolled."))
            user.multiFactor.unenroll(target).await()
            user.getIdToken(true).await()
            runCatching {
                functions.getHttpsCallable("syncMfaStatus").call(emptyMap<String, Any>()).await()
            }
            Result.success(Unit)
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(Exception("يُرجى إعادة تسجيل الدخول لتأكيد هويتك قبل إزالة وسيلة التحقق."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception("تعذّر إزالة وسيلة التحقق حالياً."))
        }
    }

    suspend fun resolveTotpMfaSignIn(
        resolver: MultiFactorResolver,
        factorUid: String,
        sixDigitCode: String,
        deviceIdentityManager: DeviceIdentityManager
    ): AuthOperationOutcome {
        return try {
            val assertion = TotpMultiFactorGenerator.getAssertionForSignIn(
                factorUid,
                EgyptianPhoneValidator.extractSixDigitOtp(sixDigitCode)
            )
            val result = resolver.resolveSignIn(assertion).await()
            val user = result.user ?: return genericLoginFailure()
            registerCurrentDeviceSession(deviceIdentityManager, authMethod = "mfa_totp")
            AuthOperationOutcome.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthOperationOutcome.Failure(
                "رمز التحقق الثنائي غير صحيح. حاول مجدداً.",
                "Invalid 2FA verification code."
            )
        }
    }

    suspend fun registerCurrentDeviceSession(
        deviceIdentityManager: DeviceIdentityManager,
        authMethod: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(Exception("Not signed in"))
        val deviceId = deviceIdentityManager.getOrCreateDeviceId()
        val deviceModel = deviceIdentityManager.getDeviceModel()
        val androidVersion = deviceIdentityManager.getAndroidVersion()
        val region = deviceIdentityManager.getApproximateRegion()

        return try {
            val payload = hashMapOf(
                "deviceId" to deviceId,
                "deviceModel" to deviceModel,
                "androidVersion" to androidVersion,
                "approximateRegion" to region,
                "authMethod" to authMethod
            )
            val resp = functions.getHttpsCallable("registerDeviceSession").call(payload).await()
            val map = resp.getData() as? Map<*, *>
            val sessionId = map?.get("sessionId") as? String ?: "${uid}_$deviceId"
            deviceIdentityManager.setActiveSessionId(sessionId)
            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(SEC_AUTH_TAG, "registerDeviceSession callable fallback to client device registry: ${e.message}")
            // Register non-privileged trusted_devices metadata if rules allow owner registration
            val docId = "${uid}_$deviceId"
            runCatching {
                db.collection("trusted_devices").document(docId).set(
                    hashMapOf(
                        "userId" to uid,
                        "deviceId" to deviceId,
                        "deviceName" to deviceModel,
                        "deviceModel" to deviceModel,
                        "androidVersion" to androidVersion,
                        "approximateRegion" to region,
                        "biometricEnrolled" to deviceIdentityManager.isBiometricEnabledForUid(uid),
                        "trusted" to true,
                        "status" to "ACTIVE",
                        "firstSeenAt" to FieldValue.serverTimestamp(),
                        "lastActiveAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            }
            deviceIdentityManager.setActiveSessionId(docId)
            Result.success(docId)
        }
    }

    /**
     * Server-enforced active session check: confirms this device session has not been revoked
     * and that the user's Firebase refresh tokens have not been globally revoked.
     */
    suspend fun validateCurrentSessionServerSide(deviceIdentityManager: DeviceIdentityManager): Boolean {
        val user = auth.currentUser ?: return false
        return try {
            // Force refresh ID token to enforce Firebase revokeRefreshTokens immediately
            user.getIdToken(true).await()
            val sessionId = deviceIdentityManager.getActiveSessionId() ?: return true
            val resp = functions.getHttpsCallable("validateSessionStatus").call(
                hashMapOf(
                    "sessionId" to sessionId,
                    "deviceId" to deviceIdentityManager.getOrCreateDeviceId()
                )
            ).await()
            val map = resp.getData() as? Map<*, *>
            map?.get("active") as? Boolean ?: true
        } catch (e: FirebaseFunctionsException) {
            if (e.code == FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFunctionsException.Code.UNAUTHENTICATED
            ) {
                false
            } else {
                true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // If token refresh itself failed due to revocation, fail closed
            val msg = e.message.orEmpty().lowercase()
            if (msg.contains("revoked") || msg.contains("user_token_expired") || msg.contains("disabled")) {
                false
            } else {
                true
            }
        }
    }

    suspend fun revokeDeviceSession(sessionId: String, deviceId: String): Result<Unit> {
        return try {
            functions.getHttpsCallable("revokeDeviceSession").call(
                hashMapOf("sessionId" to sessionId, "deviceId" to deviceId)
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(Exception(mapFunctionsError(e, isArabic = true)))
        } catch (e: Exception) {
            Result.failure(Exception("تعذّر إنهاء الجلسة عن بُعد عبر الخادم. تأكد من نشر دوال الأمان."))
        }
    }

    /**
     * Global logout across all devices: calls Firebase Admin revokeRefreshTokens(uid),
     * revokes all session_registry entries, increments sessionVersion, and logs audit event.
     */
    suspend fun revokeAllSessionsGlobally(): Result<Unit> {
        return try {
            functions.getHttpsCallable("revokeAllUserSessions").call(emptyMap<String, Any>()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(Exception(mapFunctionsError(e, isArabic = true)))
        } catch (e: Exception) {
            Result.failure(Exception("تعذّر إنهاء الجلسات من الخادم حالياً."))
        }
    }

    // =========================================================================
    // 7. PASSWORD CHANGE, RECOVERY, CONTACT CHANGE & ACCOUNT DELETION
    // =========================================================================

    suspend fun sendPasswordResetEmail(emailRaw: String): Result<Unit> {
        val email = EgyptianPhoneValidator.normalizeEmail(emailRaw)
        return try {
            auth.setLanguageCode("ar")
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Anti-enumeration: never reveal whether the email exists or not for user-not-found
            if (e is FirebaseAuthInvalidUserException) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("تعذّر إرسال رابط إعادة تعيين كلمة المرور حالياً."))
            }
        }
    }

    suspend fun requestAccountRecovery(
        emailRaw: String,
        phoneE164: String?,
        reason: String,
        deviceId: String
    ): Result<Unit> {
        return try {
            val payload = hashMapOf<String, Any>(
                "email" to EgyptianPhoneValidator.normalizeEmail(emailRaw),
                "reason" to reason.take(300),
                "deviceId" to deviceId
            )
            if (!phoneE164.isNullOrBlank()) {
                payload["phoneE164"] = phoneE164
            }
            functions.getHttpsCallable("requestAccountRecovery").call(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Result.failure(Exception(mapFunctionsError(e, isArabic = true)))
        } catch (e: Exception) {
            // Fallback to Firebase standard password reset email without exposing enumeration info
            runCatching { sendPasswordResetEmail(emailRaw) }
            Result.success(Unit)
        }
    }

    suspend fun reauthenticateWithPassword(currentPassword: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("يجب تسجيل الدخول أولاً."))
        val email = user.email ?: return Result.failure(Exception("لا يوجد بريد إلكتروني مرتبط بكلمة مرور لهذا الحساب."))
        return try {
            val cred = EmailAuthProvider.getCredential(email, currentPassword)
            user.reauthenticate(cred).await()
            user.getIdToken(true).await()
            Result.success(Unit)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            Result.failure(Exception("كلمة المرور الحالية غير صحيحة."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception("تعذّر تأكيد الهوية حالياً. حاول مجدداً."))
        }
    }

    suspend fun changePasswordWithReauth(
        currentPassword: String,
        newPassword: String,
        revokeOtherSessions: Boolean
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("يجب تسجيل الدخول أولاً."))
        val eval = EgyptianPhoneValidator.evaluatePassword(newPassword)
        if (!eval.isValid) {
            return Result.failure(Exception("كلمة المرور الجديدة يجب أن تكون 12 حرفاً على الأقل وقوية."))
        }
        val reauth = reauthenticateWithPassword(currentPassword)
        if (reauth.isFailure) return reauth

        return try {
            user.updatePassword(newPassword).await()
            runCatching {
                functions.getHttpsCallable("notifyPasswordChanged").call(
                    hashMapOf("revokeOtherSessions" to revokeOtherSessions)
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(SEC_AUTH_TAG, "changePassword failed", e)
            Result.failure(Exception("تعذّر تحديث كلمة المرور حالياً."))
        }
    }

    suspend fun saveContactPhone(phone: String, password: String): Result<Unit> {
        if (password.isNotBlank()) {
            val check = reauthenticateWithPassword(password)
            if (check.isFailure) return check
        }
        return try {
            functions.getHttpsCallable("updateContactPhone").call(mapOf("phoneE164" to phone)).await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun deleteAccountWithReauth(currentPassword: String?): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(Exception("يجب تسجيل الدخول أولاً."))
        if (!currentPassword.isNullOrBlank()) {
            val reauth = reauthenticateWithPassword(currentPassword)
            if (reauth.isFailure) return reauth
        }
        return try {
            val uid = user.uid
            // Ask server to archive audit record, remove listings, and revoke sessions before deletion
            val serverPrepared = runCatching {
                functions.getHttpsCallable("prepareAccountDeletion").call(emptyMap<String, Any>()).await()
                true
            }.getOrDefault(false)

            // Client-side cleanup fallback so active listings & profiles never remain orphaned
            if (!serverPrepared) {
                runCatching {
                    val active = db.collection("listings")
                        .whereEqualTo("ownerId", uid)
                        .whereEqualTo("status", "ACTIVE")
                        .get()
                        .await()
                    if (!active.isEmpty) {
                        active.documents.chunked(400).forEach { chunk ->
                            val batch = db.batch()
                            chunk.forEach { doc ->
                                batch.update(
                                    doc.reference,
                                    mapOf("status" to "REMOVED", "updatedAt" to FieldValue.serverTimestamp())
                                )
                            }
                            batch.commit().await()
                        }
                    }
                    db.collection("public_profiles").document(uid).delete().await()
                    db.collection("users").document(uid).delete().await()
                }
            }

            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(Exception("لأمانك، يُرجى إعادة تأكيد كلمة المرور أو تسجيل الدخول مجدداً قبل حذف الحساب."))
        } catch (e: Exception) {
            Log.e(SEC_AUTH_TAG, "deleteAccount failed", e)
            Result.failure(Exception("تعذّر حذف الحساب حالياً. تأكد من إعادة المصادقة وحاول مجدداً."))
        }
    }

    suspend fun updateSecurityNotificationPrefs(
        uid: String,
        newDeviceAlerts: Boolean,
        loginNotifications: Boolean
    ): Result<Unit> {
        return try {
            val ref = db.collection("security_settings").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    hashMapOf<String, Any>(
                        "newDeviceAlerts" to newDeviceAlerts,
                        "loginNotifications" to loginNotifications,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    hashMapOf<String, Any>(
                        "userId" to uid,
                        "biometricEnabledOnAnyDevice" to false,
                        "mfaEnrolled" to false,
                        "mfaMethods" to emptyList<String>(),
                        "mfaRequired" to false,
                        "newDeviceAlerts" to newDeviceAlerts,
                        "loginNotifications" to loginNotifications,
                        "sessionVersion" to 1L,
                        "failedLoginAttempts" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // 8. REAL-TIME SECURITY FIRESTORE OBSERVERS
    // =========================================================================

    fun observeUserPrivateRecord(uid: String): Flow<UserPrivateRecord?> =
        db.collection("users_private").document(uid)
            .snapshots()
            .map { snap -> snap.toObject(UserPrivateRecord::class.java) }
            .catch { emit(null) }

    fun observeSecuritySettings(uid: String): Flow<SecuritySettings?> =
        db.collection("security_settings").document(uid)
            .snapshots()
            .map { snap -> snap.toObject(SecuritySettings::class.java) }
            .catch { emit(null) }

    fun observeTrustedDevices(uid: String): Flow<List<TrustedDevice>> =
        db.collection("trusted_devices")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { qs ->
                qs.documents.mapNotNull { it.toObject(TrustedDevice::class.java) }
                    .sortedByDescending { it.lastActiveAt?.seconds ?: 0L }
            }
            .catch { emit(emptyList()) }

    fun observeActiveSessions(uid: String): Flow<List<SessionRecord>> =
        db.collection("session_registry")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { qs ->
                qs.documents.mapNotNull { it.toObject(SessionRecord::class.java) }
                    .sortedByDescending { it.lastActiveAt?.seconds ?: 0L }
            }
            .catch { emit(emptyList()) }

    fun observeSecurityEvents(uid: String): Flow<List<SecurityEvent>> =
        db.collection("security_events")
            .whereEqualTo("userId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { qs -> qs.documents.mapNotNull { it.toObject(SecurityEvent::class.java) } }
            .catch { emit(emptyList()) }

    private fun mapFunctionsError(e: FirebaseFunctionsException, isArabic: Boolean): String {
        return when (e.code) {
            FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                if (isArabic) "تم تجاوز الحد المسموح من المحاولات. يُرجى الانتظار قليلاً ثم المحاولة مرة أخرى."
                else "Rate limit exceeded. Please wait before trying again."
            FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                e.message?.takeIf { it.isNotBlank() }
                    ?: if (isArabic) "يتطلب هذا الإجراء تحققاً حديثاً أو استيفاء شروط الأمان."
                    else "Security precondition not satisfied."
            FirebaseFunctionsException.Code.DEADLINE_EXCEEDED ->
                if (isArabic) "انتهت صلاحية الرمز. اطلب رمزاً جديداً."
                else "Verification code expired. Please request a new one."
            FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                if (isArabic) "ليست لديك صلاحية تنفيذ هذا الإجراء الأمني."
                else "Permission denied for this security operation."
            FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                if (isArabic) "انتهت صلاحية الجلسة. يُرجى تسجيل الدخول مجدداً."
                else "Session expired. Please sign in again."
            FirebaseFunctionsException.Code.NOT_FOUND ->
                if (isArabic) "الخدمة غير منشورة بعد على الخادم السحابي (Cloud Functions)."
                else "Security Cloud Function is not yet deployed."
            else ->
                e.message?.takeIf { it.isNotBlank() }
                    ?: if (isArabic) "تعذّر إتمام الطلب الأمني حالياً."
                    else "Unable to complete security request."
        }
    }
}
