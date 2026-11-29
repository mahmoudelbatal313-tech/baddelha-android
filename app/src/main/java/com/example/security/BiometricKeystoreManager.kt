package com.example.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume

private const val BIOMETRIC_TAG = "BaddelhaBiometric"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS_PREFIX = "baddelha_bio_unlock_v1_"
private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_BITS = 128

sealed interface BiometricActionResult {
    data object Success : BiometricActionResult
    data object Cancelled : BiometricActionResult
    data object KeyInvalidated : BiometricActionResult
    data object FallbackToPassword : BiometricActionResult
    data class Error(val code: Int, val message: String) : BiometricActionResult
}

/**
 * Production AndroidX Biometric + Android Keystore cryptographic unlock manager.
 *
 * Security guarantees:
 * - Uses BIOMETRIC_STRONG with BiometricPrompt.CryptoObject (hardware-backed AES-256-GCM key).
 * - Key requires user biometric authentication for every cryptographic use (validity = 0).
 * - setInvalidatedByBiometricEnrollment(true) invalidates key if device biometrics change.
 * - Never stores biometric templates, images, or plaintext passwords.
 * - Bound strictly to (Firebase UID, random Device UUID). Automatically wiped on logout,
 *   account switch, session revocation, or key invalidation.
 */
class BiometricKeystoreManager(
    private val context: Context,
    private val deviceIdentityManager: DeviceIdentityManager
) {

    fun checkHardwareStatus(): BiometricHardwareStatus {
        val biometricManager = BiometricManager.from(context)
        return when (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricHardwareStatus.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricHardwareStatus.HARDWARE_UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricHardwareStatus.SECURITY_UPDATE_REQUIRED
            else -> BiometricHardwareStatus.UNSUPPORTED
        }
    }

    private fun keyAliasFor(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(uid.toByteArray(StandardCharsets.UTF_8))
            .take(12)
            .joinToString("") { "%02x".format(it) }
        return "$KEY_ALIAS_PREFIX$digest"
    }

    private fun deleteKeyFor(uid: String) {
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val alias = keyAliasFor(uid)
            if (ks.containsAlias(alias)) {
                ks.deleteEntry(alias)
            }
        } catch (e: Exception) {
            Log.w(BIOMETRIC_TAG, "Failed to delete keystore entry: ${e.message}")
        }
    }

    suspend fun clearAllBiometricMaterial(uid: String? = null) {
        val boundUid = uid ?: deviceIdentityManager.getBiometricBoundUid()
        if (!boundUid.isNullOrBlank()) {
            deleteKeyFor(boundUid)
        }
        deviceIdentityManager.clearBiometricUnlockState()
    }

    private fun createAuthBoundKey(uid: String): SecretKey {
        deleteKeyFor(uid)
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            keyAliasFor(uid),
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0, // Authenticate on every cryptographic operation
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }

        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }

    private fun loadSecretKey(uid: String): SecretKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val alias = keyAliasFor(uid)
        if (!ks.containsAlias(alias)) return null
        return ks.getKey(alias, null) as? SecretKey
    }

    private fun sha256Base64(bytes: ByteArray): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    /**
     * Enrolls biometric quick-unlock for the currently authenticated UID on this trusted device.
     * Displays the real native Android BiometricPrompt with an encryption CryptoObject.
     */
    suspend fun enrollBiometricUnlock(
        activity: FragmentActivity,
        uid: String,
        isArabic: Boolean
    ): BiometricActionResult {
        if (checkHardwareStatus() != BiometricHardwareStatus.AVAILABLE) {
            return BiometricActionResult.Error(
                -1,
                if (isArabic) "البصمة القوية غير متاحة أو غير مفعّلة على هذا الجهاز."
                else "Strong biometrics are not available or enrolled on this device."
            )
        }

        val cipher = try {
            val secretKey = createAuthBoundKey(uid)
            Cipher.getInstance(AES_GCM_TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, secretKey)
            }
        } catch (e: Exception) {
            Log.e(BIOMETRIC_TAG, "Unable to initialize encryption cipher", e)
            return BiometricActionResult.Error(
                -2,
                if (isArabic) "تعذّر تهيئة مفتاح الأمان المحلي على الجهاز."
                else "Failed to initialize hardware-backed keystore key."
            )
        }

        val promptResult = showNativePrompt(
            activity = activity,
            cipher = cipher,
            title = if (isArabic) "تفعيل الدخول بالبصمة" else "Enable Biometric Unlock",
            subtitle = if (isArabic) "أكّد هويتك لربط بصمة جهازك بجلسة بدّلها" else "Confirm identity to bind local unlock to your BADDELHA session",
            negativeText = if (isArabic) "إلغاء" else "Cancel"
        )

        return when (promptResult) {
            is PromptInternalResult.Authenticated -> {
                val authenticatedCipher = promptResult.cipher
                    ?: return BiometricActionResult.Error(-3, "Missing authenticated CryptoObject")
                try {
                    val deviceId = deviceIdentityManager.getOrCreateDeviceId()
                    val randomNonce = ByteArray(32).also { SecureRandom().nextBytes(it) }
                    val payload = "$uid|$deviceId|${Base64.encodeToString(randomNonce, Base64.NO_WRAP)}"
                        .toByteArray(StandardCharsets.UTF_8)
                    val ciphertext = authenticatedCipher.doFinal(payload)
                    val iv = authenticatedCipher.iv
                    deviceIdentityManager.saveBiometricUnlockBlob(
                        uid = uid,
                        ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
                        ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
                        tokenHashBase64 = sha256Base64(payload)
                    )
                    BiometricActionResult.Success
                } catch (e: Exception) {
                    Log.e(BIOMETRIC_TAG, "Biometric encryption failed", e)
                    clearAllBiometricMaterial(uid)
                    BiometricActionResult.Error(
                        -4,
                        if (isArabic) "فشل حفظ مفتاح البصمة بأمان." else "Failed to securely encrypt unlock token."
                    )
                }
            }
            PromptInternalResult.Cancelled -> BiometricActionResult.Cancelled
            PromptInternalResult.NegativeButton -> BiometricActionResult.Cancelled
            is PromptInternalResult.Error -> BiometricActionResult.Error(promptResult.code, promptResult.message)
        }
    }

    /**
     * Unlocks a trusted local session for the authenticated UID via native Android BiometricPrompt
     * and AES-GCM decryption backed by Android Keystore.
     */
    suspend fun unlockTrustedSession(
        activity: FragmentActivity,
        uid: String,
        isArabic: Boolean
    ): BiometricActionResult {
        val blob = deviceIdentityManager.readBiometricUnlockBlob(uid)
            ?: return BiometricActionResult.KeyInvalidated

        val secretKey = try {
            loadSecretKey(uid)
        } catch (e: Exception) {
            Log.w(BIOMETRIC_TAG, "Failed loading keystore key: ${e.message}")
            null
        } ?: run {
            clearAllBiometricMaterial(uid)
            return BiometricActionResult.KeyInvalidated
        }

        val cipher = try {
            val iv = Base64.decode(blob.ivBase64, Base64.NO_WRAP)
            Cipher.getInstance(AES_GCM_TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
        } catch (e: KeyPermanentlyInvalidatedException) {
            Log.w(BIOMETRIC_TAG, "Biometric key invalidated due to enrollment change", e)
            clearAllBiometricMaterial(uid)
            return BiometricActionResult.KeyInvalidated
        } catch (e: Exception) {
            Log.e(BIOMETRIC_TAG, "Unable to initialize decryption cipher", e)
            clearAllBiometricMaterial(uid)
            return BiometricActionResult.KeyInvalidated
        }

        val promptResult = showNativePrompt(
            activity = activity,
            cipher = cipher,
            title = if (isArabic) "فتح حساب بدّلها بالبصمة" else "Unlock BADDELHA with Biometrics",
            subtitle = if (isArabic) "استخدم البصمة أو الوجه للوصول السريع إلى جلستك الموثوقة" else "Authenticate to unlock your trusted session",
            negativeText = if (isArabic) "استخدام كلمة المرور" else "Use Password"
        )

        return when (promptResult) {
            is PromptInternalResult.Authenticated -> {
                val authenticatedCipher = promptResult.cipher
                    ?: return BiometricActionResult.KeyInvalidated
                try {
                    val ciphertext = Base64.decode(blob.ciphertextBase64, Base64.NO_WRAP)
                    val plaintext = authenticatedCipher.doFinal(ciphertext)
                    val decrypted = String(plaintext, StandardCharsets.UTF_8)
                    val expectedDeviceId = deviceIdentityManager.getOrCreateDeviceId()
                    val expectedHash = sha256Base64(plaintext)
                    val parts = decrypted.split("|")
                    val valid = parts.size == 3 &&
                        parts[0] == uid &&
                        parts[1] == expectedDeviceId &&
                        MessageDigest.isEqual(
                            expectedHash.toByteArray(StandardCharsets.UTF_8),
                            blob.tokenHashBase64.toByteArray(StandardCharsets.UTF_8)
                        )
                    if (valid) {
                        BiometricActionResult.Success
                    } else {
                        clearAllBiometricMaterial(uid)
                        BiometricActionResult.KeyInvalidated
                    }
                } catch (e: Exception) {
                    Log.w(BIOMETRIC_TAG, "Biometric decryption integrity check failed", e)
                    clearAllBiometricMaterial(uid)
                    BiometricActionResult.KeyInvalidated
                }
            }
            PromptInternalResult.NegativeButton -> BiometricActionResult.FallbackToPassword
            PromptInternalResult.Cancelled -> BiometricActionResult.Cancelled
            is PromptInternalResult.Error -> BiometricActionResult.Error(promptResult.code, promptResult.message)
        }
    }

    private sealed interface PromptInternalResult {
        data class Authenticated(val cipher: Cipher?) : PromptInternalResult
        data object NegativeButton : PromptInternalResult
        data object Cancelled : PromptInternalResult
        data class Error(val code: Int, val message: String) : PromptInternalResult
    }

    private suspend fun showNativePrompt(
        activity: FragmentActivity,
        cipher: Cipher,
        title: String,
        subtitle: String,
        negativeText: String
    ): PromptInternalResult = suspendCancellableCoroutine { cont ->
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (cont.isActive) {
                    cont.resume(PromptInternalResult.Authenticated(result.cryptoObject?.cipher))
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (!cont.isActive) return
                when (errorCode) {
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON -> cont.resume(PromptInternalResult.NegativeButton)
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_CANCELED -> cont.resume(PromptInternalResult.Cancelled)
                    else -> cont.resume(PromptInternalResult.Error(errorCode, errString.toString()))
                }
            }

            override fun onAuthenticationFailed() {
                // System prompt remains open and displays retry feedback natively.
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeText)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setConfirmationRequired(true)
            .build()

        activity.runOnUiThread {
            try {
                prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
            } catch (e: Exception) {
                if (cont.isActive) {
                    cont.resume(PromptInternalResult.Error(-99, e.localizedMessage ?: "Biometric prompt failed"))
                }
            }
        }

        cont.invokeOnCancellation {
            activity.runOnUiThread {
                try {
                    prompt.cancelAuthentication()
                } catch (_: Exception) {
                }
            }
        }
    }
}
