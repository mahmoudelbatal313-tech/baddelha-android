package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.EgyptLocations
import com.example.data.Listing
import com.example.data.ListingMode
import com.example.data.MarketplaceCategories
import com.example.data.PublicProfile
import com.example.data.SmartMatchingEngine
import com.example.data.WishItem
import com.example.ui.navigation.BaddelhaBottomDestinations
import com.example.ui.navigation.BaddelhaRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app_name matches Baddelha Arabic brand`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("بدّلها", context.getString(R.string.app_name))
    }

    @Test
    fun `bottom navigation defines all 5 core Arabic sections`() {
        val labelsAr = BaddelhaBottomDestinations.map { it.labelAr }
        assertEquals(listOf("الرئيسية", "التبادلات", "أضف", "الرسائل", "حسابي"), labelsAr)
        assertEquals(
            listOf(
                BaddelhaRoutes.HOME,
                BaddelhaRoutes.EXCHANGES,
                BaddelhaRoutes.ADD,
                BaddelhaRoutes.CHAT,
                BaddelhaRoutes.PROFILE
            ),
            BaddelhaBottomDestinations.map { it.route }
        )
    }

    @Test
    fun `all 27 Egyptian governorates are configured`() {
        assertEquals(27, EgyptLocations.governorates.size)
        assertEquals("القاهرة", EgyptLocations.findById("cairo").nameAr)
    }

    @Test
    fun `real estate is active while cars remains feature flagged`() {
        val activeIds = MarketplaceCategories.activeCategories.map { it.id }
        assertTrue("cars" !in activeIds)
        assertTrue("real_estate" in activeIds)
        assertTrue(MarketplaceCategories.controlledFlaggedCategories.all { it.isFeatureFlagged })
    }

    @Test
    fun `smart matching prioritizes mutual barter and local governorate`() {
        val myListing = Listing(
            id = "mine_1",
            ownerId = "user_a",
            title = "تابلت لينوفو",
            category = "computers",
            governorate = "cairo",
            district = "مدينة نصر",
            approximateValueEgp = 7500.0
        )
        val mutualCandidate = Listing(
            id = "cand_1",
            ownerId = "user_b",
            title = "هاتف سامسونج",
            category = "mobile_phones",
            governorate = "cairo",
            district = "مدينة نصر",
            approximateValueEgp = 8000.0,
            wantedInExchange = "تابلت أو كمبيوتر"
        )
        val distantCandidate = Listing(
            id = "cand_2",
            ownerId = "user_c",
            title = "كتاب تاريخ",
            category = "books",
            governorate = "aswan",
            district = "مدينة أسوان",
            approximateValueEgp = 200.0
        )
        val recs = SmartMatchingEngine.computeRecommendations(
            currentUserId = "user_a",
            userGovernorate = "cairo",
            userDistrict = "مدينة نصر",
            preferredCategories = listOf("mobile_phones"),
            userWishlist = listOf(WishItem(title = "هاتف سامسونج", category = "mobile_phones", governorate = "cairo")),
            userActiveListings = listOf(myListing),
            allActiveListings = listOf(distantCandidate, mutualCandidate),
            sellerProfiles = mapOf("user_b" to PublicProfile(userId = "user_b", verified = true, ratingAvg = 4.8)),
            blockedUserIds = emptySet()
        )
        assertEquals("cand_1", recs.first().listing.id)
        assertTrue(recs.first().mutualMatch)
    }

    @Test
    fun `free donation listing forces zero approximate value`() {
        val donation = Listing(
            ownerId = "user_a",
            ownerName = "أحمد",
            title = "كتب دراسية",
            description = "مجموعة كتب للثانوية العامة مجانية بالكامل",
            mode = ListingMode.FREE_DONATION.name,
            approximateValueEgp = 900.0
        )
        assertEquals(0.0, donation.toCreateMap()["approximateValueEgp"])
    }
}
