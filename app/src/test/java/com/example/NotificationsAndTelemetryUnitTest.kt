package com.example

import com.example.data.BaddelhaCrashReporter
import com.example.data.BaddelhaPerformanceMonitor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationsAndTelemetryUnitTest {

    @Test
    fun deepLinkValidator_acceptsAllRequiredNotificationTypesAndRejectsInjection() {
        val requiredTypes = listOf(
            "NEW_MESSAGE" to "chat_room_123",
            "OFFER_RECEIVED" to "offer_45",
            "OFFER_ACCEPTED" to "offer_45",
            "OFFER_REJECTED" to "offer_45",
            "OFFER_COUNTERED" to "offer_45",
            "COUNTEROFFER" to "offer_45",
            "DONATION_REQUEST" to "don_12",
            "HANDOVER_CONFIRMED" to "offer_45",
            "RESERVATION_RELEASED" to "offer_45",
            "LISTING" to "listing_car_99",
            "SYSTEM" to ""
        )

        requiredTypes.forEach { (type, refId) ->
            val validated = DeepLinkValidator.validateNotificationExtra(type, refId)
            assertNotNull("Expected valid deep link for $type", validated)
            assertEquals(type, validated!!.first)
            if (refId.isBlank()) {
                assertNull(validated.second)
            } else {
                assertEquals(refId, validated.second)
            }
        }

        // Reject unknown notification types & path traversal / script injection
        assertNull(DeepLinkValidator.validateNotificationExtra("ADMIN_BYPASS", "123"))
        assertNull(DeepLinkValidator.validateNotificationExtra("LISTING", "../users/secret"))
        assertNull(DeepLinkValidator.validateNotificationExtra("NEW_MESSAGE", "chat;DROP TABLE"))
        assertNull(DeepLinkValidator.validateNotificationExtra(null, "listing_1"))
    }

    @Test
    fun deepLinkValidator_extractsValidListingUrlsOnly() {
        assertEquals(
            "car_2024_abc",
            DeepLinkValidator.extractValidatedListingId("baddelha", "listing", listOf("car_2024_abc"), null)
        )
        assertEquals(
            "apt_99",
            DeepLinkValidator.extractValidatedListingId("https", "baddelha.app", listOf("listing", "apt_99"), null)
        )
        // Reject untrusted hosts or invalid IDs
        assertNull(
            DeepLinkValidator.extractValidatedListingId("https", "evil.example.com", listOf("listing", "apt_99"), null)
        )
        assertNull(
            DeepLinkValidator.extractValidatedListingId("baddelha", "listing", listOf("../bad"), null)
        )
    }

    @Test
    fun crashReporter_scrubsEmailsPhonesOtpsPasswordsJwtAndPrivateChatFromTelemetry() {
        val fakeJwt = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJ1c2VyMTIzIn0.signaturePayloadXYZ123"
        val raw = "Auth failed for user@example.com phone=+201012345678 alt=01234567890 otp=492817 password=MySecret123! token=fcm_abc123 chatMessage=MeetAtHome5pm $fakeJwt"
        val sanitized = BaddelhaCrashReporter.sanitizeForTelemetry(raw, maxLength = 350)

        assertFalse(sanitized.contains("user@example.com"))
        assertFalse(sanitized.contains("+201012345678"))
        assertFalse(sanitized.contains("01234567890"))
        assertFalse(sanitized.contains("492817"))
        assertFalse(sanitized.contains("MySecret123!"))
        assertFalse(sanitized.contains("fcm_abc123"))
        assertFalse(sanitized.contains("MeetAtHome5pm"))
        assertFalse(sanitized.contains("signaturePayloadXYZ123"))
        assertTrue(sanitized.contains("[EMAIL_REDACTED]"))
        assertTrue(sanitized.contains("[PHONE_REDACTED]"))
        assertTrue(sanitized.contains("[JWT_REDACTED]"))
        assertTrue(sanitized.contains("[REDACTED]"))
    }

    @Test
    fun crashReporterAndPerformanceMonitor_degradeSafelyInJvmTestRuntime() = runTest {
        // Must never throw even when Firebase SDK is not initialized in unit tests
        BaddelhaCrashReporter.setSessionContext(language = "ar", isDebug = true, environmentName = "development")
        BaddelhaCrashReporter.recordNonFatal(
            tag = "UnitTestNonFatal",
            throwable = IllegalStateException("Synthetic test exception"),
            operation = "test",
            collectionPath = "listings"
        )
        val result = BaddelhaPerformanceMonitor.traceSuspend("unit_test_trace") { 42 }
        assertEquals(42, result)
    }

    @Test
    fun appEnvironment_blocksDebugBuildFromConnectingToProductionProject() {
        val blockedProd = com.example.data.AppEnvironment.validateProjectIsolation("baddelha-prod", isDebug = true, allowedProjects = mapOf("baddelha-prod" to com.example.data.RuntimeEnvironment.PRODUCTION))
        assertFalse(blockedProd.allowed)
        assertTrue(blockedProd.reasonAr.contains("baddelha-prod"))

        val blockedProduction = com.example.data.AppEnvironment.validateProjectIsolation("baddelha-production-eg", isDebug = true, allowedProjects = mapOf("baddelha-production-eg" to com.example.data.RuntimeEnvironment.PRODUCTION))
        assertFalse(blockedProduction.allowed)

        val allowedStaging = com.example.data.AppEnvironment.validateProjectIsolation("baddelha-staging", isDebug = true, allowedProjects = mapOf("baddelha-staging" to com.example.data.RuntimeEnvironment.STAGING))
        assertTrue(allowedStaging.allowed)
        assertEquals(com.example.data.RuntimeEnvironment.STAGING, allowedStaging.resolvedEnvironment)

        val allowedReleaseProd = com.example.data.AppEnvironment.validateProjectIsolation("baddelha-prod", isDebug = false, allowedProjects = mapOf("baddelha-prod" to com.example.data.RuntimeEnvironment.PRODUCTION))
        assertTrue(allowedReleaseProd.allowed)
        assertEquals(com.example.data.RuntimeEnvironment.PRODUCTION, allowedReleaseProd.resolvedEnvironment)
    }

    @Test
    fun aiCostController_enforcesKillSwitchCooldownAndDailyQuota() {
        com.example.data.AiCostController.configureForTesting(enabled = false, dailyLimit = 10, cooldownSeconds = 10)
        assertNotNull(com.example.data.AiCostController.tryConsumeQuota(nowMs = 10_000L, isArabic = true))
        assertFalse(com.example.data.AiCostController.canRunBackgroundModeration(nowMs = 10_000L))

        com.example.data.AiCostController.configureForTesting(enabled = true, dailyLimit = 2, cooldownSeconds = 10)
        // Call 1 succeeds
        assertNull(com.example.data.AiCostController.tryConsumeQuota(nowMs = 100_000L, isArabic = true))
        // Immediate retry within 10s cooldown blocked
        assertNotNull(com.example.data.AiCostController.tryConsumeQuota(nowMs = 103_000L, isArabic = true))
        // Call 2 after 11s succeeds
        assertNull(com.example.data.AiCostController.tryConsumeQuota(nowMs = 111_000L, isArabic = true))
        // Call 3 after cooldown blocked by daily cap (2/day)
        assertNotNull(com.example.data.AiCostController.tryConsumeQuota(nowMs = 130_000L, isArabic = true))

        // Restore safe defaults after test
        com.example.data.AiCostController.configureForTesting(enabled = true, dailyLimit = 10, cooldownSeconds = 10)
    }
}

