package com.example.security

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.UUID

private val Context.securityDataStore by preferencesDataStore(name = "baddelha_security_prefs")

/**
 * Manages privacy-preserving installation identity (random UUID, NEVER IMEI/hardware serial),
 * device metadata, UID-bound biometric lock state, and client-side progressive login cooldowns.
 */
class DeviceIdentityManager(private val context: Context) {

    companion object {
        private val KEY_INSTALLATION_ID = stringPreferencesKey("installation_uuid")
        private val KEY_ACTIVE_SESSION_ID = stringPreferencesKey("active_session_id")
        private val KEY_BIOMETRIC_UID = stringPreferencesKey("biometric_bound_uid")
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        private val KEY_BIOMETRIC_CIPHERTEXT = stringPreferencesKey("biometric_token_ct")
        private val KEY_BIOMETRIC_IV = stringPreferencesKey("biometric_token_iv")
        private val KEY_BIOMETRIC_TOKEN_HASH = stringPreferencesKey("biometric_token_hash")
        private val KEY_FAILED_LOGIN_COUNT = intPreferencesKey("failed_login_count")
        private val KEY_LOGIN_COOLDOWN_UNTIL = longPreferencesKey("login_cooldown_until_ms")
    }

    suspend fun getOrCreateDeviceId(): String {
        val existing = context.securityDataStore.data.first()[KEY_INSTALLATION_ID]
        if (!existing.isNullOrBlank()) return existing
        val generated = "dev_${UUID.randomUUID()}"
        context.securityDataStore.edit { prefs ->
            prefs[KEY_INSTALLATION_ID] = generated
        }
        return generated
    }

    fun getDeviceModel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val combined = if (model.startsWith(manufacturer, ignoreCase = true)) {
            model
        } else {
            "$manufacturer $model".trim()
        }
        return combined.ifBlank { "Android Device" }.take(64)
    }

    fun getAndroidVersion(): String {
        val release = Build.VERSION.RELEASE.orEmpty().ifBlank { "${Build.VERSION.SDK_INT}" }
        return "Android $release (API ${Build.VERSION.SDK_INT})"
    }

    fun getApproximateRegion(): String {
        val country = Locale.getDefault().country
        return if (country.equals("EG", ignoreCase = true) || country.isBlank()) {
            "Egypt"
        } else {
            "Region: $country"
        }
    }

    suspend fun getActiveSessionId(): String? =
        context.securityDataStore.data.first()[KEY_ACTIVE_SESSION_ID]

    suspend fun setActiveSessionId(sessionId: String?) {
        context.securityDataStore.edit { prefs ->
            if (sessionId.isNullOrBlank()) {
                prefs.remove(KEY_ACTIVE_SESSION_ID)
            } else {
                prefs[KEY_ACTIVE_SESSION_ID] = sessionId
            }
        }
    }

    fun biometricEnabledForUidFlow(uid: String): Flow<Boolean> =
        context.securityDataStore.data.map { prefs ->
            prefs[KEY_BIOMETRIC_ENABLED] == true &&
                prefs[KEY_BIOMETRIC_UID] == uid &&
                !prefs[KEY_BIOMETRIC_CIPHERTEXT].isNullOrBlank() &&
                !prefs[KEY_BIOMETRIC_IV].isNullOrBlank()
        }

    suspend fun isBiometricEnabledForUid(uid: String): Boolean {
        val prefs = context.securityDataStore.data.first()
        return prefs[KEY_BIOMETRIC_ENABLED] == true &&
            prefs[KEY_BIOMETRIC_UID] == uid &&
            !prefs[KEY_BIOMETRIC_CIPHERTEXT].isNullOrBlank() &&
            !prefs[KEY_BIOMETRIC_IV].isNullOrBlank()
    }

    suspend fun getBiometricBoundUid(): String? =
        context.securityDataStore.data.first()[KEY_BIOMETRIC_UID]

    suspend fun saveBiometricUnlockBlob(
        uid: String,
        ciphertextBase64: String,
        ivBase64: String,
        tokenHashBase64: String
    ) {
        context.securityDataStore.edit { prefs ->
            prefs[KEY_BIOMETRIC_UID] = uid
            prefs[KEY_BIOMETRIC_ENABLED] = true
            prefs[KEY_BIOMETRIC_CIPHERTEXT] = ciphertextBase64
            prefs[KEY_BIOMETRIC_IV] = ivBase64
            prefs[KEY_BIOMETRIC_TOKEN_HASH] = tokenHashBase64
        }
    }

    suspend fun readBiometricUnlockBlob(uid: String): BiometricStoredBlob? {
        val prefs = context.securityDataStore.data.first()
        if (prefs[KEY_BIOMETRIC_ENABLED] != true || prefs[KEY_BIOMETRIC_UID] != uid) return null
        val ct = prefs[KEY_BIOMETRIC_CIPHERTEXT] ?: return null
        val iv = prefs[KEY_BIOMETRIC_IV] ?: return null
        val hash = prefs[KEY_BIOMETRIC_TOKEN_HASH] ?: return null
        return BiometricStoredBlob(uid = uid, ciphertextBase64 = ct, ivBase64 = iv, tokenHashBase64 = hash)
    }

    suspend fun clearBiometricUnlockState() {
        context.securityDataStore.edit { prefs ->
            prefs.remove(KEY_BIOMETRIC_UID)
            prefs[KEY_BIOMETRIC_ENABLED] = false
            prefs.remove(KEY_BIOMETRIC_CIPHERTEXT)
            prefs.remove(KEY_BIOMETRIC_IV)
            prefs.remove(KEY_BIOMETRIC_TOKEN_HASH)
        }
    }

    // Client-side progressive cooldown (complements server-side rate limiting)
    suspend fun recordFailedLoginAttempt(nowMs: Long = System.currentTimeMillis()): LoginCooldownState {
        var nextCount = 0
        var cooldownUntil = 0L
        context.securityDataStore.edit { prefs ->
            nextCount = (prefs[KEY_FAILED_LOGIN_COUNT] ?: 0) + 1
            val delaySeconds = computeProgressiveCooldownSeconds(nextCount)
            cooldownUntil = if (delaySeconds > 0) nowMs + delaySeconds * 1000L else 0L
            prefs[KEY_FAILED_LOGIN_COUNT] = nextCount
            prefs[KEY_LOGIN_COOLDOWN_UNTIL] = cooldownUntil
        }
        return LoginCooldownState(failedAttempts = nextCount, cooldownUntilMillis = cooldownUntil)
    }

    suspend fun clearFailedLoginAttempts() {
        context.securityDataStore.edit { prefs ->
            prefs[KEY_FAILED_LOGIN_COUNT] = 0
            prefs[KEY_LOGIN_COOLDOWN_UNTIL] = 0L
        }
    }

    suspend fun getLoginCooldownState(): LoginCooldownState {
        val prefs = context.securityDataStore.data.first()
        return LoginCooldownState(
            failedAttempts = prefs[KEY_FAILED_LOGIN_COUNT] ?: 0,
            cooldownUntilMillis = prefs[KEY_LOGIN_COOLDOWN_UNTIL] ?: 0L
        )
    }
}

data class BiometricStoredBlob(
    val uid: String,
    val ciphertextBase64: String,
    val ivBase64: String,
    val tokenHashBase64: String
)

data class LoginCooldownState(
    val failedAttempts: Int = 0,
    val cooldownUntilMillis: Long = 0L
) {
    fun remainingSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val diff = cooldownUntilMillis - nowMs
        return if (diff > 0L) (diff + 999L) / 1000L else 0L
    }
}

/**
 * Pure function for deterministic progressive cooldown calculation:
 * - Attempts 1..2: 0s
 * - Attempt 3: 15s
 * - Attempt 4: 30s
 * - Attempt 5: 60s
 * - Attempt 6: 180s
 * - Attempt 7+: 300s (5 minutes)
 */
fun computeProgressiveCooldownSeconds(failedAttempts: Int): Long = when {
    failedAttempts <= 2 -> 0L
    failedAttempts == 3 -> 15L
    failedAttempts == 4 -> 30L
    failedAttempts == 5 -> 60L
    failedAttempts == 6 -> 180L
    else -> 300L
}
