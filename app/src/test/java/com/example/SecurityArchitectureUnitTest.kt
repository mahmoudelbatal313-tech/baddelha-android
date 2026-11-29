package com.example

import com.example.data.ChatThread
import com.example.data.GeminiAiService
import com.example.data.Listing
import com.example.data.PublicProfile
import com.example.data.SmartMatchingEngine
import com.example.data.TrustBadge
import com.example.security.EgyptianPhoneValidator
import com.example.security.LoginCooldownState
import com.example.security.UserPrivateRecord
import com.example.security.computeProgressiveCooldownSeconds
import androidx.compose.ui.graphics.Color
import com.example.ui.components.extractHandoverPin
import com.example.ui.theme.BaddelhaLightColorScheme
import com.example.ui.theme.BaddelhaThemePreset
import com.example.ui.theme.BaddelhaTypography
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.paletteFor
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityArchitectureUnitTest {

    @Test
    fun egyptianPhoneNormalization_acceptsAllFourOperatorsAndFormats() {
        // Vodafone 010, Etisalat 011, Orange 012, WE 015
        assertEquals("+201012345678", EgyptianPhoneValidator.normalizeToE164("01012345678"))
        assertEquals("+201112345678", EgyptianPhoneValidator.normalizeToE164("011 1234 5678"))
        assertEquals("+201212345678", EgyptianPhoneValidator.normalizeToE164("+20 12-1234-5678"))
        assertEquals("+201512345678", EgyptianPhoneValidator.normalizeToE164("00201512345678"))
        assertEquals("+201098765432", EgyptianPhoneValidator.normalizeToE164("201098765432"))
        assertEquals("+201098765432", EgyptianPhoneValidator.normalizeToE164("1098765432"))
        // Arabic-Indic numerals
        assertEquals("+201012345678", EgyptianPhoneValidator.normalizeToE164("٠١٠١٢٣٤٥٦٧٨"))
    }

    @Test
    fun egyptianPhoneNormalization_rejectsInvalidPrefixesAndLengths() {
        assertNull(EgyptianPhoneValidator.normalizeToE164("01312345678")) // Invalid operator prefix
        assertNull(EgyptianPhoneValidator.normalizeToE164("01412345678"))
        assertNull(EgyptianPhoneValidator.normalizeToE164("0101234567"))  // Too short
        assertNull(EgyptianPhoneValidator.normalizeToE164("010123456789")) // Too long
        assertNull(EgyptianPhoneValidator.normalizeToE164("+14155552671")) // Non-Egyptian
        assertNull(EgyptianPhoneValidator.normalizeToE164("0223456789"))   // Landline
        assertNull(EgyptianPhoneValidator.normalizeToE164(""))
    }

    @Test
    fun passwordPolicy_enforcesMinimum12CharsAndStrength() {
        // Short passwords must fail
        assertFalse(EgyptianPhoneValidator.evaluatePassword("Short1!").isValid)
        assertFalse(EgyptianPhoneValidator.evaluatePassword("Abcdef123!@").isValid) // 11 chars

        // Common weak 12-char passwords must fail
        assertFalse(EgyptianPhoneValidator.evaluatePassword("password1234").isValid)
        assertFalse(EgyptianPhoneValidator.evaluatePassword("123456789012").isValid)

        // Strong 12+ char passwords pass
        val strong = EgyptianPhoneValidator.evaluatePassword("Baddelha#2026!")
        assertTrue(strong.isValid)
        assertTrue(strong.hasMinLength)
        assertTrue(strong.score >= 3)

        // Long 16+ char mixed passphrases pass
        val passphrase = EgyptianPhoneValidator.evaluatePassword("Cairo-Nile-Barter-99")
        assertTrue(passphrase.isValid)
        assertEquals(4, passphrase.score)
    }

    @Test
    fun emailValidationAndMasking_workCorrectly() {
        assertTrue(EgyptianPhoneValidator.isValidEmail("User.Name+eg@Baddelha.app"))
        assertEquals("user.name+eg@baddelha.app", EgyptianPhoneValidator.normalizeEmail("  User.Name+eg@Baddelha.app "))
        assertFalse(EgyptianPhoneValidator.isValidEmail("not-an-email"))
        assertFalse(EgyptianPhoneValidator.isValidEmail("bad..dots@example.com"))

        val masked = EgyptianPhoneValidator.maskEmail("mahmoud@example.com")
        assertTrue(masked.startsWith("ma***d@example.com"))
    }

    @Test
    fun sixDigitOtpExtractor_handlesPasteSnippetsAndArabicDigits() {
        assertEquals("482910", EgyptianPhoneValidator.extractSixDigitOtp("رمز التحقق الخاص بحسابك هو: 482910"))
        assertEquals("739204", EgyptianPhoneValidator.extractSixDigitOtp("٧٣٩٢٠٤"))
        assertEquals("123456", EgyptianPhoneValidator.extractSixDigitOtp("123-456-999"))
    }

    @Test
    fun progressiveLoginCooldown_scalesDeterministically() {
        assertEquals(0L, computeProgressiveCooldownSeconds(1))
        assertEquals(0L, computeProgressiveCooldownSeconds(2))
        assertEquals(15L, computeProgressiveCooldownSeconds(3))
        assertEquals(30L, computeProgressiveCooldownSeconds(4))
        assertEquals(60L, computeProgressiveCooldownSeconds(5))
        assertEquals(180L, computeProgressiveCooldownSeconds(6))
        assertEquals(300L, computeProgressiveCooldownSeconds(8))

        val active = LoginCooldownState(failedAttempts = 3, cooldownUntilMillis = 10_000L)
        assertEquals(4L, active.remainingSeconds(nowMs = 6_500L))
        assertEquals(0L, active.remainingSeconds(nowMs = 10_500L))
    }

    @Test
    fun emailVerificationGate_doesNotRequirePhoneVerification() {
        val unverified = UserPrivateRecord(emailVerified = false, phoneVerified = false)
        val emailOnly = UserPrivateRecord(emailVerified = true, phoneVerified = false)
        val phoneOnly = UserPrivateRecord(emailVerified = false, phoneVerified = true)
        val bothVerified = UserPrivateRecord(emailVerified = true, phoneVerified = true)

        assertFalse(unverified.isFullyVerified)
        assertTrue(emailOnly.isFullyVerified)
        assertFalse(phoneOnly.isFullyVerified)
        assertTrue(bothVerified.isFullyVerified)
        assertFalse(emailOnly.copy(accountStatus = "LOCKED").isFullyVerified)
    }

    @Test
    fun triPartyBarterEngine_detectsDirectedThreeWayCycleAndSkipsBlockedUsers() {
        val myListing = Listing(
            id = "L1",
            ownerId = "u_me",
            ownerName = "أنا",
            title = "بلايستيشن 5 بحالة ممتازة",
            category = "electronics",
            mode = "BARTER_ONLY",
            governorate = "cairo",
            approximateValueEgp = 18000.0,
            wantedInExchange = "لابتوب ديل أو كمبيوتر"
        )
        val partnerB = Listing(
            id = "L2",
            ownerId = "u_b",
            ownerName = "أحمد",
            title = "دراجة هوائية رياضية",
            category = "sports",
            mode = "BARTER_OR_PURCHASE",
            governorate = "cairo",
            approximateValueEgp = 17000.0,
            wantedInExchange = "بلايستيشن أو إلكترونيات"
        )
        val partnerC = Listing(
            id = "L3",
            ownerId = "u_c",
            ownerName = "سارة",
            title = "لابتوب ديل مستعمل نظيف",
            category = "computers",
            mode = "BARTER_ONLY",
            governorate = "cairo",
            approximateValueEgp = 19000.0,
            wantedInExchange = "دراجة هوائية أو رياضة"
        )

        val loops = SmartMatchingEngine.findTriPartyBarterLoops(
            currentUserId = "u_me",
            userActiveListings = listOf(myListing),
            allActiveListings = listOf(myListing, partnerB, partnerC),
            blockedUserIds = emptySet()
        )
        assertEquals(1, loops.size)
        assertEquals("L2", loops.first().partnerBListing.id)
        assertEquals("L3", loops.first().partnerCListing.id)
        assertTrue(loops.first().matchScore >= 90)

        // Blocking partner B breaks the cycle
        val blockedLoops = SmartMatchingEngine.findTriPartyBarterLoops(
            currentUserId = "u_me",
            userActiveListings = listOf(myListing),
            allActiveListings = listOf(myListing, partnerB, partnerC),
            blockedUserIds = setOf("u_b")
        )
        assertTrue(blockedLoops.isEmpty())
    }

    @Test
    fun trustBadges_computedFromVerificationDonationsTradesAndRatings() {
        val profile = PublicProfile(
            userId = "u1",
            verified = true,
            completedTrades = 4,
            completedDonations = 2
        )
        val badges = SmartMatchingEngine.computeTrustBadges(profile, ratingAvg = 4.8, ratingCount = 5)
        assertTrue(TrustBadge.VERIFIED_IDENTITY in badges)
        assertTrue(TrustBadge.GENEROUS_DONOR in badges)
        assertTrue(TrustBadge.EXPERIENCED_TRADER in badges)
        assertTrue(TrustBadge.TOP_RATED in badges)

        val newUser = PublicProfile(userId = "u2", verified = false, completedTrades = 0, completedDonations = 0)
        assertTrue(SmartMatchingEngine.computeTrustBadges(newUser, ratingAvg = 5.0, ratingCount = 1).isEmpty())
    }

    @Test
    fun chatThreadUnreadTracking_respectsLastReadByTimestamp() {
        val t1Ms = 1_000_000L
        val t2 = Timestamp(2000, 0) // 2_000_000L ms

        val unreadThread = ChatThread(
            id = "c1",
            lastSenderId = "bob",
            updatedAt = t2,
            lastReadBy = mapOf("alice" to t1Ms)
        )
        assertTrue(unreadThread.isUnreadFor("alice"))
        assertFalse(unreadThread.isUnreadFor("bob"))

        val readThread = unreadThread.copy(lastReadBy = mapOf("alice" to 2_000_000L))
        assertFalse(readThread.isUnreadFor("alice"))
    }

    @Test
    fun localSafetyPrecheck_blocksProhibitedItemsAndWarnsOnExposedContacts() {
        val ai = GeminiAiService()
        val prohibited = ai.runLocalSafetyPrecheck("مسدس صوت معدل للبيع", isArabic = true)
        assertFalse(prohibited.allowed)

        val exposedPhone = ai.runLocalSafetyPrecheck("هاتف نظيف للتبديل كلمني 01012345678", isArabic = true)
        assertTrue(exposedPhone.allowed)
        assertTrue(exposedPhone.containsPrivateContactInfo)

        val clean = ai.runLocalSafetyPrecheck("ساعة ذكية مستعملة بحالة ممتازة للتبديل بسماعة", isArabic = true)
        assertTrue(clean.allowed)
        assertFalse(clean.containsPrivateContactInfo)
    }

    @Test
    fun extractHandoverPin_validatesOfferBindingAndFourDigitFormat() {
        assertEquals("4829", extractHandoverPin("BADDELHA:HANDOVER:offer_123:4829", "offer_123"))
        assertNull(extractHandoverPin("BADDELHA:HANDOVER:offer_other:4829", "offer_123"))
        assertEquals("9012", extractHandoverPin("9012", "offer_123"))
        assertNull(extractHandoverPin("not-a-pin", "offer_123"))
    }

    @Test
    fun themePresets_resolveFallbackAndProduceDistinctLightAndDarkPalettes() {
        assertEquals(BaddelhaThemePreset.BADDELHA_EMERALD, BaddelhaThemePreset.fromRaw("UNKNOWN_THEME"))
        assertEquals(5, BaddelhaThemePreset.entries.size)

        val lightPrimaries = BaddelhaThemePreset.entries.map { preset ->
            val light = paletteFor(preset, darkTheme = false)
            val dark = paletteFor(preset, darkTheme = true)
            assertEquals(preset, BaddelhaThemePreset.fromRaw(preset.name))
            assertTrue(light.background != dark.background)
            assertTrue(light.textPrimary != dark.textPrimary)
            light.primary
        }
        assertEquals(5, lightPrimaries.toSet().size)
    }

    @Test
    fun material3BrandTheme_usesExactBaddelhaColorsAndCairoTypographyAcrossAllRoles() {
        assertEquals(Color(0xFF087D70), BaddelhaLightColorScheme.primary)
        assertEquals(Color(0xFF172D40), BaddelhaLightColorScheme.secondary)
        assertEquals(Color(0xFFF5B942), BaddelhaLightColorScheme.tertiary)
        assertEquals(Color(0xFFE8F5EE), BaddelhaLightColorScheme.primaryContainer)

        val allTextStyles = listOf(
            BaddelhaTypography.displayLarge,
            BaddelhaTypography.displayMedium,
            BaddelhaTypography.displaySmall,
            BaddelhaTypography.headlineLarge,
            BaddelhaTypography.headlineMedium,
            BaddelhaTypography.headlineSmall,
            BaddelhaTypography.titleLarge,
            BaddelhaTypography.titleMedium,
            BaddelhaTypography.titleSmall,
            BaddelhaTypography.bodyLarge,
            BaddelhaTypography.bodyMedium,
            BaddelhaTypography.bodySmall,
            BaddelhaTypography.labelLarge,
            BaddelhaTypography.labelMedium,
            BaddelhaTypography.labelSmall
        )
        assertTrue(allTextStyles.all { it.fontFamily == CairoFontFamily })
    }

    @Test
    fun deepLinkValidator_acceptsValidLinksAndBlocksSchemeTraversalAndUnknownTypes() {
        // Valid custom scheme and HTTPS app links
        assertEquals(
            "listing_abc_123",
            DeepLinkValidator.extractValidatedListingId("baddelha", "listing", listOf("listing_abc_123"), null)
        )
        assertEquals(
            "listing-99",
            DeepLinkValidator.extractValidatedListingId("baddelha", "listing", emptyList(), "listing-99")
        )
        assertEquals(
            "item_42",
            DeepLinkValidator.extractValidatedListingId("https", "baddelha.app", listOf("listing", "item_42"), null)
        )

        // Reject insecure HTTP, wrong host, path traversal, script/SQL chars, oversized IDs
        assertNull(DeepLinkValidator.extractValidatedListingId("http", "baddelha.app", listOf("listing", "item_42"), null))
        assertNull(DeepLinkValidator.extractValidatedListingId("https", "evil.example", listOf("listing", "item_42"), null))
        assertNull(DeepLinkValidator.extractValidatedListingId("https", "baddelha.app", listOf("listing", "../admin"), null))
        assertNull(DeepLinkValidator.extractValidatedListingId("baddelha", "listing", listOf("id?foo=bar"), null))
        assertNull(DeepLinkValidator.extractValidatedListingId("baddelha", "listing", listOf("a".repeat(200)), null))

        // Notification extra validation (including Pass 2 aligned types)
        assertEquals(
            "OFFER_RECEIVED" to "offer_123",
            DeepLinkValidator.validateNotificationExtra("offer_received", "offer_123")
        )
        assertEquals(
            "OFFER_COUNTERED" to "offer_456",
            DeepLinkValidator.validateNotificationExtra("OFFER_COUNTERED", "offer_456")
        )
        assertEquals(
            "COUNTEROFFER" to "offer_456",
            DeepLinkValidator.validateNotificationExtra("counteroffer", "offer_456")
        )
        assertEquals(
            "RESERVATION_RELEASED" to "offer_789",
            DeepLinkValidator.validateNotificationExtra("reservation_released", "offer_789")
        )
        assertEquals(
            "LISTING" to "listing_99",
            DeepLinkValidator.validateNotificationExtra("listing", "listing_99")
        )
        assertNull(DeepLinkValidator.validateNotificationExtra("UNKNOWN_ACTION", "offer_123"))
        assertNull(DeepLinkValidator.validateNotificationExtra("LISTING", "../secret"))
    }

    @Test
    fun localSafetyPrecheck_detectsArabicIndicPhoneNumbersAndNormalizesDigits() {
        assertEquals("4500", EgyptianPhoneValidator.normalizeDigits("٤٥٠٠"))
        assertEquals("01012345678", EgyptianPhoneValidator.normalizeDigits("٠١٠١٢٣٤٥٦٧٨"))

        val ai = GeminiAiService()
        val arabicDigitsLeak = ai.runLocalSafetyPrecheck("موبايل نظيف للتبديل تواصل على ٠١٠١٢٣٤٥٦٧٨", isArabic = true)
        assertTrue(arabicDigitsLeak.allowed)
        assertTrue(arabicDigitsLeak.containsPrivateContactInfo)
    }
}
