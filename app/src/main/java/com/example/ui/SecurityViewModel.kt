package com.example.ui

import android.app.Activity
import android.content.Context
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.security.AuthOperationOutcome
import com.example.security.BiometricActionResult
import com.example.security.BiometricHardwareStatus
import com.example.security.BiometricKeystoreManager
import com.example.security.DeviceIdentityManager
import com.example.security.EgyptianPhoneValidator
import com.example.security.EnrolledFactorSummary
import com.example.security.LoginCooldownState
import com.example.security.OtpChallengeSession
import com.example.security.OtpPurpose
import com.example.security.RegistrationInput
import com.example.security.SecurityAuthRepository
import com.example.security.SecurityEvent
import com.example.security.SecuritySettings
import com.example.security.SessionRecord
import com.example.security.TrustedDevice
import com.example.security.UserPrivateRecord
import com.google.firebase.auth.MultiFactorResolver
import com.google.firebase.auth.PhoneMultiFactorInfo
import com.google.firebase.auth.TotpSecret
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class SecurityViewModel(
    context: Context,
    val repository: SecurityAuthRepository = SecurityAuthRepository(context),
    val deviceIdentityManager: DeviceIdentityManager = DeviceIdentityManager(context),
    val biometricManager: BiometricKeystoreManager = BiometricKeystoreManager(context, deviceIdentityManager)
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    private val _cooldownSeconds = MutableStateFlow(0L)
    val cooldownSeconds: StateFlow<Long> = _cooldownSeconds.asStateFlow()

    // OTP state
    private val _otpSession = MutableStateFlow<OtpChallengeSession?>(null)
    val otpSession: StateFlow<OtpChallengeSession?> = _otpSession.asStateFlow()

    private val _otpResendSeconds = MutableStateFlow(0L)
    val otpResendSeconds: StateFlow<Long> = _otpResendSeconds.asStateFlow()

    // Phone Auth SMS state
    private val _phoneVerificationId = MutableStateFlow<String?>(null)
    val phoneVerificationId: StateFlow<String?> = _phoneVerificationId.asStateFlow()

    private val _phoneResendSeconds = MutableStateFlow(0L)
    val phoneResendSeconds: StateFlow<Long> = _phoneResendSeconds.asStateFlow()

    // MFA challenge (during sign-in) and enrollment state
    private val _pendingMfaResolver = MutableStateFlow<MultiFactorResolver?>(null)
    val pendingMfaResolver: StateFlow<MultiFactorResolver?> = _pendingMfaResolver.asStateFlow()

    private val _mfaSmsSignInVerificationId = MutableStateFlow<String?>(null)
    val mfaSmsSignInVerificationId: StateFlow<String?> = _mfaSmsSignInVerificationId.asStateFlow()

    private val _pendingTotpSecret = MutableStateFlow<TotpSecret?>(null)
    val pendingTotpSecret: StateFlow<TotpSecret?> = _pendingTotpSecret.asStateFlow()

    private val _pendingTotpQrUri = MutableStateFlow<String?>(null)
    val pendingTotpQrUri: StateFlow<String?> = _pendingTotpQrUri.asStateFlow()

    private val _smsMfaVerificationId = MutableStateFlow<String?>(null)
    val smsMfaVerificationId: StateFlow<String?> = _smsMfaVerificationId.asStateFlow()

    private val _enrolledMfaFactors = MutableStateFlow<List<EnrolledFactorSummary>>(emptyList())
    val enrolledMfaFactors: StateFlow<List<EnrolledFactorSummary>> = _enrolledMfaFactors.asStateFlow()

    // Biometric state
    private val _biometricHardwareStatus = MutableStateFlow(biometricManager.checkHardwareStatus())
    val biometricHardwareStatus: StateFlow<BiometricHardwareStatus> = _biometricHardwareStatus.asStateFlow()

    private val _biometricEnabledLocal = MutableStateFlow(false)
    val biometricEnabledLocal: StateFlow<Boolean> = _biometricEnabledLocal.asStateFlow()

    private val _biometricLockRequired = MutableStateFlow(false)
    val biometricLockRequired: StateFlow<Boolean> = _biometricLockRequired.asStateFlow()

    // Current device ID for highlighting "This Device"
    private val _currentDeviceId = MutableStateFlow("")
    val currentDeviceId: StateFlow<String> = _currentDeviceId.asStateFlow()

    // Real-time Firestore security streams
    private val _userPrivate = MutableStateFlow<UserPrivateRecord?>(null)
    val userPrivate: StateFlow<UserPrivateRecord?> = _userPrivate.asStateFlow()

    private val _securitySettings = MutableStateFlow<SecuritySettings?>(null)
    val securitySettings: StateFlow<SecuritySettings?> = _securitySettings.asStateFlow()

    private val _trustedDevices = MutableStateFlow<List<TrustedDevice>>(emptyList())
    val trustedDevices: StateFlow<List<TrustedDevice>> = _trustedDevices.asStateFlow()

    private val _activeSessions = MutableStateFlow<List<SessionRecord>>(emptyList())
    val activeSessions: StateFlow<List<SessionRecord>> = _activeSessions.asStateFlow()

    private val _securityEvents = MutableStateFlow<List<SecurityEvent>>(emptyList())
    val securityEvents: StateFlow<List<SecurityEvent>> = _securityEvents.asStateFlow()

    private val _sessionRevokedRemotely = MutableStateFlow(false)
    val sessionRevokedRemotely: StateFlow<Boolean> = _sessionRevokedRemotely.asStateFlow()

    private var boundUid: String? = null
    private var observerJobs: List<Job> = emptyList()
    private var cooldownTimerJob: Job? = null
    private var otpTimerJob: Job? = null
    private var phoneTimerJob: Job? = null

    init {
        viewModelScope.launch {
            _currentDeviceId.value = deviceIdentityManager.getOrCreateDeviceId()
            refreshCooldownTicker()
        }
    }

    fun clearFeedback() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    fun reportExternalError(message: String) {
        _errorMessage.value = message
    }

    fun onGoogleSignInCompleted() {
        viewModelScope.launch {
            deviceIdentityManager.clearFailedLoginAttempts()
            _biometricLockRequired.value = false
            repository.registerCurrentDeviceSession(deviceIdentityManager, authMethod = "google_signin")
        }
    }

    fun refreshBiometricStatus() {
        _biometricHardwareStatus.value = biometricManager.checkHardwareStatus()
        viewModelScope.launch {
            val uid = repository.currentUser()?.uid
            _biometricEnabledLocal.value = if (uid != null) {
                deviceIdentityManager.isBiometricEnabledForUid(uid)
            } else {
                false
            }
        }
    }

    /**
     * Binds all real-time Firestore security observers and performs server-enforced session validation
     * whenever the authenticated Firebase UID changes.
     */
    fun bindAuthenticatedUser(uid: String?, isFreshLogin: Boolean = false) {
        if (uid == boundUid && uid != null) return
        observerJobs.forEach { it.cancel() }
        observerJobs = emptyList()
        boundUid = uid
        _userPrivate.value = null
        _otpSession.value = null
        otpTimerJob?.cancel()
        _otpResendSeconds.value = 0L
        _sessionRevokedRemotely.value = false

        if (uid == null) {
            _userPrivate.value = null
            _securitySettings.value = null
            _trustedDevices.value = emptyList()
            _activeSessions.value = emptyList()
            _securityEvents.value = emptyList()
            _enrolledMfaFactors.value = emptyList()
            _biometricEnabledLocal.value = false
            _biometricLockRequired.value = false
            return
        }

        _enrolledMfaFactors.value = repository.getEnrolledMfaFactors()
        _biometricHardwareStatus.value = biometricManager.checkHardwareStatus()

        viewModelScope.launch {
            // Wipe stale biometric key if bound to a DIFFERENT account (account switch protection)
            val prevBioUid = deviceIdentityManager.getBiometricBoundUid()
            if (!prevBioUid.isNullOrBlank() && prevBioUid != uid) {
                biometricManager.clearAllBiometricMaterial(prevBioUid)
            }

            val bioEnabled = deviceIdentityManager.isBiometricEnabledForUid(uid)
            _biometricEnabledLocal.value = bioEnabled
            _biometricLockRequired.value = bioEnabled && !isFreshLogin

            // Seed private security profile if Google user or existing user doesn't have one yet
            val currentUser = repository.currentUser()
            if (currentUser != null && currentUser.uid == uid) {
                repository.initializePrivateSecurityProfile(
                    uid = uid,
                    fullName = currentUser.displayName.orEmpty().ifBlank { "عضو بدّلها" },
                    email = currentUser.email.orEmpty(),
                    phoneE164 = currentUser.phoneNumber.orEmpty(),
                    ageConfirmed18Plus = true,
                    providerIds = currentUser.providerData.map { it.providerId }.distinct()
                )
            }

            // Server-enforced active session check (handles remote revocation / global logout)
            val valid = repository.validateCurrentSessionServerSide(deviceIdentityManager)
            if (!valid) {
                biometricManager.clearAllBiometricMaterial(uid)
                deviceIdentityManager.setActiveSessionId(null)
                _sessionRevokedRemotely.value = true
            }
        }

        observerJobs = listOf(
            viewModelScope.launch {
                repository.observeUserPrivateRecord(uid).collectLatest { _userPrivate.value = it }
            },
            viewModelScope.launch {
                repository.observeSecuritySettings(uid).collectLatest { _securitySettings.value = it }
            },
            viewModelScope.launch {
                repository.observeTrustedDevices(uid).collectLatest { _trustedDevices.value = it }
            },
            viewModelScope.launch {
                repository.observeActiveSessions(uid).collectLatest { _activeSessions.value = it }
            },
            viewModelScope.launch {
                repository.observeSecurityEvents(uid).collectLatest { _securityEvents.value = it }
            },
            viewModelScope.launch {
                deviceIdentityManager.biometricEnabledForUidFlow(uid).collectLatest {
                    _biometricEnabledLocal.value = it
                }
            }
        )
    }

    // =========================================================================
    // REGISTRATION
    // =========================================================================

    fun registerAccount(
        input: RegistrationInput,
        isArabic: Boolean,
        onRegistered: () -> Unit
    ) {
        clearFeedback()
        if (!EgyptianPhoneValidator.isValidFullName(input.fullName)) {
            _errorMessage.value = if (isArabic) "أدخل الاسم الكامل بشكل صحيح (3 أحرف على الأقل)." else "Enter your full name (at least 3 characters)."
            return
        }
        val normalizedPhone = EgyptianPhoneValidator.normalizeToE164(input.phoneRaw)
        if (normalizedPhone == null) {
            _errorMessage.value = if (isArabic) "أدخل رقم هاتف محمول مصري صحيح (مثل 010xxxxxxxx أو +2010xxxxxxxx)." else "Enter a valid Egyptian mobile number (+2010/11/12/15...)."
            return
        }
        if (!EgyptianPhoneValidator.isValidEmail(input.emailRaw)) {
            _errorMessage.value = if (isArabic) "أدخل عنوان بريد إلكتروني صحيح." else "Enter a valid email address."
            return
        }
        val pwEval = EgyptianPhoneValidator.evaluatePassword(input.password)
        if (!pwEval.isValid) {
            _errorMessage.value = if (isArabic) "كلمة المرور يجب أن تكون 12 حرفاً على الأقل وتحتوي على أحرف كبيرة وصغيرة وأرقام ورموز." else "Password must be at least 12 characters and meet strength requirements."
            return
        }
        if (input.password != input.confirmPassword) {
            _errorMessage.value = if (isArabic) "تأكيد كلمة المرور غير مطابق." else "Passwords do not match."
            return
        }
        if (!input.acceptedTerms) {
            _errorMessage.value = if (isArabic) "يجب الموافقة على الشروط والأحكام وسياسة الخصوصية." else "You must accept Terms & Privacy Policy."
            return
        }
        if (!input.confirmedAge18Plus) {
            _errorMessage.value = if (isArabic) "يجب تأكيد أن عمرك 18 عاماً أو أكثر." else "You must confirm you are 18+."
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            when (val outcome = repository.registerWithEmailAndPassword(input, normalizedPhone, deviceIdentityManager)) {
                is AuthOperationOutcome.Success -> {
                    deviceIdentityManager.clearFailedLoginAttempts()
                    _biometricLockRequired.value = false
                    _isLoading.value = false
                    onRegistered()
                }
                is AuthOperationOutcome.Failure -> {
                    _isLoading.value = false
                    _errorMessage.value = if (isArabic) outcome.messageAr else outcome.messageEn
                }
                is AuthOperationOutcome.MfaChallengeRequired -> {
                    _isLoading.value = false
                    _pendingMfaResolver.value = outcome.resolver
                }
            }
        }
    }

    // =========================================================================
    // LOGIN (EMAIL+PASSWORD, PHONE+PASSWORD, PHONE OTP, MFA RESOLUTION)
    // =========================================================================

    fun loginWithEmailPassword(email: String, password: String, isArabic: Boolean, onSuccess: () -> Unit) {
        clearFeedback()
        if (_cooldownSeconds.value > 0L) {
            _errorMessage.value = if (isArabic) "يُرجى الانتظار ${_cooldownSeconds.value} ثانية قبل المحاولة مرة أخرى." else "Please wait ${_cooldownSeconds.value}s before trying again."
            return
        }
        if (!EgyptianPhoneValidator.isValidEmail(email) || password.isEmpty()) {
            _errorMessage.value = if (isArabic) "بيانات تسجيل الدخول غير صحيحة." else "Invalid login credentials."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            when (val outcome = repository.signInWithEmailAndPassword(email, password, deviceIdentityManager)) {
                is AuthOperationOutcome.Success -> {
                    deviceIdentityManager.clearFailedLoginAttempts()
                    _cooldownSeconds.value = 0L
                    _biometricLockRequired.value = false
                    _isLoading.value = false
                    onSuccess()
                }
                is AuthOperationOutcome.MfaChallengeRequired -> {
                    _isLoading.value = false
                    _pendingMfaResolver.value = outcome.resolver
                }
                is AuthOperationOutcome.Failure -> {
                    deviceIdentityManager.recordFailedLoginAttempt()
                    refreshCooldownTicker()
                    _isLoading.value = false
                    _errorMessage.value = if (isArabic) outcome.messageAr else outcome.messageEn
                }
            }
        }
    }

    // =========================================================================
    // EMAIL 6-DIGIT OTP (CLOUD FUNCTIONS + SECRET MANAGER)
    // =========================================================================

    fun sendEmailOtpChallenge(purpose: OtpPurpose = OtpPurpose.EMAIL_VERIFICATION, targetEmail: String? = null) {
        clearFeedback()
        if (_otpResendSeconds.value > 0L || _isLoading.value) return
        viewModelScope.launch {
            _isLoading.value = true
            val devId = deviceIdentityManager.getOrCreateDeviceId()
            val res = repository.requestEmailOtp(purpose, devId, targetEmail)
            _isLoading.value = false
            res.onSuccess { session ->
                _otpSession.value = session
                val waitSec = ((session.resendAvailableAtMillis - System.currentTimeMillis()) / 1000L).coerceIn(1L, 60L)
                startOtpResendCountdown(waitSec)
                _successMessage.value = "تم إرسال رمز التحقق المكون من 6 أرقام إلى ${session.emailMasked}"
            }.onFailure {
                _errorMessage.value = it.message
            }
        }
    }

    fun submitEmailOtpCode(otpCode: String, onVerified: () -> Unit) {
        val session = _otpSession.value
        if (session == null || session.challengeId.isBlank()) {
            _errorMessage.value = "اضغط على «إرسال الرمز» لاستلام رمز التحقق أولاً."
            return
        }
        val clean = EgyptianPhoneValidator.extractSixDigitOtp(otpCode)
        if (clean.length != 6) return

        clearFeedback()
        viewModelScope.launch {
            _isLoading.value = true
            val devId = deviceIdentityManager.getOrCreateDeviceId()
            val res = repository.verifyEmailOtp(session.challengeId, clean, session.purpose, devId)
            _isLoading.value = false
            res.onSuccess {
                _otpSession.value = null
                _successMessage.value = "تم تأكيد البريد الإلكتروني بنجاح!"
                onVerified()
            }.onFailure { err ->
                _errorMessage.value = err.message
                _otpSession.value = session.copy(attemptsRemaining = (session.attemptsRemaining - 1).coerceAtLeast(0))
            }
        }
    }

    // =========================================================================
    // BIOMETRIC ENROLLMENT, UNLOCK & REVOCATION
    // =========================================================================

    fun enableBiometrics(activity: FragmentActivity, isArabic: Boolean) {
        val uid = repository.currentUser()?.uid ?: return
        clearFeedback()
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = biometricManager.enrollBiometricUnlock(activity, uid, isArabic)) {
                BiometricActionResult.Success -> {
                    _biometricEnabledLocal.value = true
                    _successMessage.value = if (isArabic) "تم تفعيل الدخول بالبصمة بنجاح ومرتبط بمفتاح أمان جهازك." else "Biometric unlock enabled with hardware-backed Keystore."
                }
                BiometricActionResult.Cancelled -> Unit
                BiometricActionResult.KeyInvalidated,
                BiometricActionResult.FallbackToPassword -> {
                    _errorMessage.value = if (isArabic) "تعذّر تفعيل البصمة. حاول مرة أخرى." else "Unable to enable biometrics."
                }
                is BiometricActionResult.Error -> {
                    _errorMessage.value = res.message
                }
            }
            _isLoading.value = false
        }
    }

    fun disableBiometrics(isArabic: Boolean) {
        val uid = repository.currentUser()?.uid
        clearFeedback()
        viewModelScope.launch {
            biometricManager.clearAllBiometricMaterial(uid)
            _biometricEnabledLocal.value = false
            _biometricLockRequired.value = false
            _successMessage.value = if (isArabic) "تم إيقاف البصمة ومسح مفتاح الأمان المحلي من الجهاز." else "Biometrics disabled and local keystore key wiped."
        }
    }

    fun triggerBiometricUnlock(
        activity: FragmentActivity,
        isArabic: Boolean,
        onFallbackSignOut: () -> Unit
    ) {
        val uid = repository.currentUser()?.uid ?: return
        clearFeedback()
        viewModelScope.launch {
            when (val res = biometricManager.unlockTrustedSession(activity, uid, isArabic)) {
                BiometricActionResult.Success -> {
                    // Verify server session hasn't been revoked remotely before unlocking
                    val active = repository.validateCurrentSessionServerSide(deviceIdentityManager)
                    if (active) {
                        _biometricLockRequired.value = false
                    } else {
                        biometricManager.clearAllBiometricMaterial(uid)
                        _errorMessage.value = if (isArabic) "تم إنهاء هذه الجلسة عن بُعد. سجّل الدخول مجدداً." else "Session revoked remotely. Please sign in again."
                        onFallbackSignOut()
                    }
                }
                BiometricActionResult.KeyInvalidated -> {
                    _errorMessage.value = if (isArabic) "تغيّرت بصمات الجهاز أو تم إبطال المفتاح. يُرجى تسجيل الدخول بكلمة المرور." else "Biometric key invalidated. Please sign in with your password."
                    onFallbackSignOut()
                }
                BiometricActionResult.FallbackToPassword -> onFallbackSignOut()
                BiometricActionResult.Cancelled -> Unit
                is BiometricActionResult.Error -> _errorMessage.value = res.message
            }
        }
    }

    // =========================================================================
    // MFA (TOTP & CHALLENGE RESOLUTION)
    // =========================================================================

    fun startTotpMfaSetup() {
        clearFeedback()
        viewModelScope.launch {
            _isLoading.value = true
            val res = repository.startTotpEnrollment()
            _isLoading.value = false
            res.onSuccess { (secret, qrUri) ->
                _pendingTotpSecret.value = secret
                _pendingTotpQrUri.value = qrUri
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun finalizeTotpMfaSetup(code: String) {
        val secret = _pendingTotpSecret.value ?: return
        clearFeedback()
        viewModelScope.launch {
            _isLoading.value = true
            val res = repository.finalizeTotpEnrollment(secret, code)
            _isLoading.value = false
            res.onSuccess {
                _pendingTotpSecret.value = null
                _pendingTotpQrUri.value = null
                _enrolledMfaFactors.value = repository.getEnrolledMfaFactors()
                _successMessage.value = "تم تفعيل التحقق بخطوتين (TOTP) بنجاح!"
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun requestEmailChangeWithReauth(currentPassword: String, newEmailRaw: String, isArabic: Boolean) {
        clearFeedback()
        if (currentPassword.isBlank()) {
            _errorMessage.value = if (isArabic) "أدخل كلمة المرور الحالية لإعادة تأكيد هويتك." else "Enter current password to reauthenticate."
            return
        }
        if (!EgyptianPhoneValidator.isValidEmail(newEmailRaw)) {
            _errorMessage.value = if (isArabic) "أدخل عنوان بريد إلكتروني جديد صحيح." else "Enter a valid new email address."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            val reauth = repository.reauthenticateWithPassword(currentPassword)
            if (reauth.isFailure) {
                _isLoading.value = false
                _errorMessage.value = reauth.exceptionOrNull()?.message
                return@launch
            }
            val devId = deviceIdentityManager.getOrCreateDeviceId()
            val otpRes = repository.requestEmailOtp(OtpPurpose.EMAIL_CHANGE, devId, newEmailRaw)
            _isLoading.value = false
            otpRes.onSuccess { session ->
                _otpSession.value = session
                val waitSec = ((session.resendAvailableAtMillis - System.currentTimeMillis()) / 1000L).coerceIn(1L, 60L)
                startOtpResendCountdown(waitSec)
                _successMessage.value = if (isArabic) "تم إرسال رمز تحقق إلى ${session.emailMasked}. أدخله لتأكيد التغيير." else "Verification code sent to ${session.emailMasked}."
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun saveContactPhone(phoneRaw: String, password: String, isArabic: Boolean, onComplete: () -> Unit) {
        clearFeedback()
        val phone = EgyptianPhoneValidator.normalizeToE164(phoneRaw)
        if (phone == null) { _errorMessage.value = if (isArabic) "رقم هاتف مصري غير صالح" else "Invalid Egyptian mobile number"; return }
        viewModelScope.launch {
            _isLoading.value = true
            repository.saveContactPhone(phone, password).onSuccess {
                _successMessage.value = if (isArabic) "تم حفظ رقم التواصل" else "Contact number saved"
                onComplete()
            }.onFailure { _errorMessage.value = it.message }
            _isLoading.value = false
        }
    }

    fun removeMfaFactor(factorUid: String) {
        clearFeedback()
        viewModelScope.launch {
            _isLoading.value = true
            val res = repository.unenrollMfaFactor(factorUid)
            _isLoading.value = false
            res.onSuccess {
                _enrolledMfaFactors.value = repository.getEnrolledMfaFactors()
                _successMessage.value = "تمت إزالة وسيلة التحقق الثنائي."
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun resolveMfaTotpChallenge(factorUid: String, sixDigitCode: String, isArabic: Boolean, onSuccess: () -> Unit) {
        val resolver = _pendingMfaResolver.value ?: return
        clearFeedback()
        viewModelScope.launch {
            _isLoading.value = true
            when (val res = repository.resolveTotpMfaSignIn(resolver, factorUid, sixDigitCode, deviceIdentityManager)) {
                is AuthOperationOutcome.Success -> {
                    deviceIdentityManager.clearFailedLoginAttempts()
                    _biometricLockRequired.value = false
                    _pendingMfaResolver.value = null
                    _mfaSmsSignInVerificationId.value = null
                    _isLoading.value = false
                    onSuccess()
                }
                is AuthOperationOutcome.Failure -> {
                    _isLoading.value = false
                    _errorMessage.value = if (isArabic) res.messageAr else res.messageEn
                }
                is AuthOperationOutcome.MfaChallengeRequired -> {
                    _isLoading.value = false
                }
            }
        }
    }

    fun dismissMfaChallenge() {
        _pendingMfaResolver.value = null
        _mfaSmsSignInVerificationId.value = null
    }

    // =========================================================================
    // SESSIONS, PASSWORD CHANGE, RECOVERY, GLOBAL LOGOUT & ACCOUNT DELETION
    // =========================================================================

    fun revokeRemoteSession(sessionId: String, deviceId: String) {
        clearFeedback()
        viewModelScope.launch {
            _isLoading.value = true
            val res = repository.revokeDeviceSession(sessionId, deviceId)
            _isLoading.value = false
            res.onSuccess {
                _successMessage.value = "تم إنهاء جلسة الجهاز عن بُعد بنجاح."
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun logoutAllDevices(onSignedOut: () -> Unit) {
        clearFeedback()
        val uid = repository.currentUser()?.uid
        viewModelScope.launch {
            _isLoading.value = true
            val res = repository.revokeAllSessionsGlobally()
            biometricManager.clearAllBiometricMaterial(uid)
            deviceIdentityManager.setActiveSessionId(null)
            _isLoading.value = false
            res.onFailure { _errorMessage.value = it.message }
            onSignedOut()
        }
    }

    fun sendForgotPasswordEmail(email: String, isArabic: Boolean) {
        clearFeedback()
        if (!EgyptianPhoneValidator.isValidEmail(email)) {
            _errorMessage.value = if (isArabic) "أدخل عنوان بريد إلكتروني صحيح." else "Enter a valid email address."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            val res = repository.sendPasswordResetEmail(email)
            _isLoading.value = false
            res.onSuccess {
                // Anti-enumeration generic confirmation
                _successMessage.value = if (isArabic) {
                    "إذا كان البريد الإلكتروني مسجلاً لدينا، فقد تم إرسال رابط آمن لإعادة تعيين كلمة المرور."
                } else {
                    "If this email is registered, a secure password reset link has been sent."
                }
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun submitAccountRecovery(email: String, phoneRaw: String, reason: String, isArabic: Boolean) {
        clearFeedback()
        if (!EgyptianPhoneValidator.isValidEmail(email)) {
            _errorMessage.value = if (isArabic) "أدخل البريد الإلكتروني المرتبط بحسابك." else "Enter your account email."
            return
        }
        val normalizedPhone = if (phoneRaw.isBlank()) null else EgyptianPhoneValidator.normalizeToE164(phoneRaw)
        viewModelScope.launch {
            _isLoading.value = true
            val devId = deviceIdentityManager.getOrCreateDeviceId()
            val res = repository.requestAccountRecovery(email, normalizedPhone, reason, devId)
            _isLoading.value = false
            res.onSuccess {
                _successMessage.value = if (isArabic) {
                    "تم استلام طلب الاستعادة، وإيقاف الجلسات النشطة احترازياً إن وجد حساب مطابق. تحقق من بريدك الإلكتروني."
                } else {
                    "Recovery request submitted and active sessions revoked if a matching account exists. Check your email."
                }
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        revokeOthers: Boolean,
        isArabic: Boolean,
        onChanged: () -> Unit = {}
    ) {
        clearFeedback()
        if (currentPassword.isEmpty()) {
            _errorMessage.value = if (isArabic) "أدخل كلمة المرور الحالية لإعادة تأكيد هويتك." else "Enter current password to reauthenticate."
            return
        }
        val eval = EgyptianPhoneValidator.evaluatePassword(newPassword)
        if (!eval.isValid) {
            _errorMessage.value = if (isArabic) "كلمة المرور الجديدة يجب أن تكون 12 حرفاً على الأقل وقوية." else "New password must be at least 12 characters and strong."
            return
        }
        if (newPassword != confirmPassword) {
            _errorMessage.value = if (isArabic) "تأكيد كلمة المرور الجديدة غير مطابق." else "New passwords do not match."
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            val res = repository.changePasswordWithReauth(currentPassword, newPassword, revokeOthers)
            _isLoading.value = false
            res.onSuccess {
                _successMessage.value = if (isArabic) "تم تغيير كلمة المرور بنجاح وإرسال إشعار لبريدك الإلكتروني." else "Password updated and notification email sent."
                onChanged()
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun deleteAccountSecurely(currentPassword: String?, onDeleted: () -> Unit) {
        clearFeedback()
        val uid = repository.currentUser()?.uid
        viewModelScope.launch {
            _isLoading.value = true
            val res = repository.deleteAccountWithReauth(currentPassword)
            _isLoading.value = false
            res.onSuccess {
                biometricManager.clearAllBiometricMaterial(uid)
                deviceIdentityManager.setActiveSessionId(null)
                onDeleted()
            }.onFailure { _errorMessage.value = it.message }
        }
    }

    fun toggleSecurityAlerts(newDeviceAlerts: Boolean, loginNotifications: Boolean) {
        val uid = repository.currentUser()?.uid ?: return
        viewModelScope.launch {
            repository.updateSecurityNotificationPrefs(uid, newDeviceAlerts, loginNotifications)
        }
    }

    fun onUserSigningOut(onCleared: () -> Unit = {}) {
        val uid = repository.currentUser()?.uid
        viewModelScope.launch {
            biometricManager.clearAllBiometricMaterial(uid)
            deviceIdentityManager.setActiveSessionId(null)
            _biometricLockRequired.value = false
            onCleared()
        }
    }

    private fun refreshCooldownTicker() {
        cooldownTimerJob?.cancel()
        cooldownTimerJob = viewModelScope.launch {
            val state: LoginCooldownState = deviceIdentityManager.getLoginCooldownState()
            var remaining = state.remainingSeconds()
            _cooldownSeconds.value = remaining
            while (remaining > 0L) {
                delay(1000L)
                remaining = state.remainingSeconds()
                _cooldownSeconds.value = remaining
            }
        }
    }

    private fun startOtpResendCountdown(seconds: Long) {
        otpTimerJob?.cancel()
        otpTimerJob = viewModelScope.launch {
            var remaining = seconds
            _otpResendSeconds.value = remaining
            while (remaining > 0L) {
                delay(1000L)
                remaining--
                _otpResendSeconds.value = remaining
            }
        }
    }

    private fun startPhoneResendCountdown(seconds: Long) {
        phoneTimerJob?.cancel()
        phoneTimerJob = viewModelScope.launch {
            var remaining = seconds
            _phoneResendSeconds.value = remaining
            while (remaining > 0L) {
                delay(1000L)
                remaining--
                _phoneResendSeconds.value = remaining
            }
        }
    }
}
