package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.FragmentActivity
import com.example.data.BaddelhaNotificationHelper
import com.example.data.EgyptLocations
import com.example.data.configureAppCheck
import com.example.ui.BaddelhaApp

/**
 * Uses FragmentActivity so AndroidX BiometricPrompt (BIOMETRIC_STRONG + CryptoObject)
 * launches the native Android system biometric authentication sheet safely, and handles
 * push-notification deep links via singleTop onNewIntent.
 */
class MainActivity : FragmentActivity() {

    private val pendingDeepLinkType = mutableStateOf<String?>(null)
    private val pendingDeepLinkRefId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EgyptLocations.initialize(applicationContext)
        val guard = com.example.data.AppEnvironment.validateCurrentFirebaseIsolation()
        if (!guard.allowed) {
            setContent { androidx.compose.material3.Text(guard.reasonAr + "\n" + guard.reasonEn) }
            return
        }
        configureAppCheck(this, intent)
        extractDeepLink(intent)
        enableEdgeToEdge()
        setContent {
            BaddelhaApp(
                deepLinkType = pendingDeepLinkType.value,
                deepLinkRefId = pendingDeepLinkRefId.value,
                onDeepLinkConsumed = {
                    pendingDeepLinkType.value = null
                    pendingDeepLinkRefId.value = null
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)
    }

    private fun extractDeepLink(intent: Intent?) {
        val type = intent?.getStringExtra(BaddelhaNotificationHelper.EXTRA_DEEP_LINK_TYPE)
            ?: intent?.getStringExtra("type")
        val refId = intent?.getStringExtra(BaddelhaNotificationHelper.EXTRA_DEEP_LINK_REF_ID)
            ?: intent?.getStringExtra("refId")
        val validatedExtra = DeepLinkValidator.validateNotificationExtra(type, refId)
        if (validatedExtra != null) {
            pendingDeepLinkType.value = validatedExtra.first
            pendingDeepLinkRefId.value = validatedExtra.second
            return
        }
        val uri = intent?.data ?: return
        val listingId = DeepLinkValidator.extractValidatedListingId(
            scheme = uri.scheme,
            host = uri.host,
            pathSegments = uri.pathSegments,
            queryId = uri.getQueryParameter("id")
        )
        if (listingId != null) {
            pendingDeepLinkType.value = "LISTING"
            pendingDeepLinkRefId.value = listingId
        }
    }
}

object DeepLinkValidator {
    private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,128}$")
    private val ALLOWED_TYPES = setOf(
        "LISTING",
        "OFFER_RECEIVED",
        "OFFER_ACCEPTED",
        "OFFER_REJECTED",
        "OFFER_COUNTERED",
        "COUNTEROFFER",
        "DONATION_REQUEST",
        "HANDOVER_CONFIRMED",
        "RESERVATION_RELEASED",
        "NEW_MESSAGE",
        "SYSTEM"
    )

    fun isValidId(value: String?): Boolean {
        val trimmed = value?.trim() ?: return false
        return SAFE_ID_REGEX.matches(trimmed)
    }

    fun validateNotificationExtra(type: String?, refId: String?): Pair<String, String?>? {
        val normalizedType = type?.trim()?.uppercase() ?: return null
        if (normalizedType !in ALLOWED_TYPES) return null
        val trimmedRef = refId?.trim()
        if (!trimmedRef.isNullOrEmpty() && !isValidId(trimmedRef)) return null
        return normalizedType to trimmedRef?.ifEmpty { null }
    }

    fun extractValidatedListingId(
        scheme: String?,
        host: String?,
        pathSegments: List<String>,
        queryId: String?
    ): String? {
        val normalizedScheme = scheme?.lowercase()
        val normalizedHost = host?.lowercase()
        val rawId = when {
            normalizedScheme == "baddelha" && normalizedHost == "listing" -> {
                pathSegments.firstOrNull() ?: queryId
            }
            normalizedScheme == "https" &&
                normalizedHost == "baddelha.app" &&
                pathSegments.firstOrNull() == "listing" -> {
                pathSegments.getOrNull(1)
            }
            else -> null
        }?.trim()
        return rawId?.takeIf { isValidId(it) }
    }
}
