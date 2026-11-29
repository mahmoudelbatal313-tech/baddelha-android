package com.example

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

class ExampleUnitTest {

    @Test
    fun bottomNavigation_definesCoreFiveArabicSections() {
        assertEquals(
            listOf("الرئيسية", "التبادلات", "أضف", "الرسائل", "حسابي"),
            BaddelhaBottomDestinations.map { it.labelAr }
        )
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
    fun navigationRoutes_coverMarketplaceListingsChatProfile() {
        assertEquals("home", BaddelhaRoutes.HOME)
        assertEquals("marketplace", BaddelhaRoutes.MARKETPLACE)
        assertEquals("listings", BaddelhaRoutes.LISTINGS)
        assertEquals("chat", BaddelhaRoutes.CHAT)
        assertEquals("profile", BaddelhaRoutes.PROFILE)
        assertEquals("listing/abc123", BaddelhaRoutes.listingDetail("abc123"))
        assertEquals("chat_room/room_1", BaddelhaRoutes.chatRoom("room_1"))
    }

    @Test
    fun egyptLocations_containsAll27Governorates() {
        assertEquals(27, EgyptLocations.governorates.size)
        assertEquals("القاهرة", EgyptLocations.findById("cairo").nameAr)
        assertEquals("الإسكندرية", EgyptLocations.findById("alexandria").nameAr)
    }

    @Test
    fun categories_enableCarsRealEstateAndAllActiveMarketplaceSections() {
        val activeIds = MarketplaceCategories.activeCategories.map { it.id }
        assertTrue("cars" in activeIds)
        assertTrue("real_estate" in activeIds)
        assertEquals(17, MarketplaceCategories.activeCategories.size)
        assertEquals(activeIds.size, activeIds.toSet().size)
    }

    @Test
    fun smartMatching_prioritizesMutualBarterAndLocalGovernorate() {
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
    fun freeDonationListing_forcesZeroApproximateValue() {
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

    @Test
    fun listing_toCreateMap_capsPhotosAtSix_andZeroesDonationValue() {
        val listing = Listing(
            ownerId = "user-123",
            ownerName = "أحمد محمود",
            title = "كتب جامعية للتبرع",
            description = "مجموعة كتب ممتازة للطلاب",
            category = "books",
            mode = ListingMode.FREE_DONATION.name,
            approximateValueEgp = 500.0,
            photoUrls = List(8) { idx -> "https://example.com/photo_$idx.jpg" }
        )

        val map = listing.toCreateMap()
        assertEquals(0.0, map["approximateValueEgp"])
        assertEquals("ACTIVE", map["status"])
        @Suppress("UNCHECKED_CAST")
        val photos = map["photoUrls"] as List<String>
        assertEquals(6, photos.size)
        assertEquals("https://example.com/photo_5.jpg", photos.last())
    }

    @Test
    fun donationNeedRequest_toCreateMap_populatesRequiredFields() {
        val req = com.example.data.DonationNeedRequest(
            requesterId = "u-1",
            requesterName = "منى حسن",
            title = "ملابس أطفال شتوي",
            description = "مقاس 6 سنوات",
            category = "clothes",
            governorate = "cairo"
        )

        val map = req.toCreateMap()
        assertEquals("u-1", map["requesterId"])
        assertEquals("OPEN", map["status"])
        assertEquals("ملابس أطفال شتوي", map["title"])
        assertEquals("cairo", map["governorate"])
        assertTrue(map["createdAt"] != null)
        assertTrue(map["updatedAt"] != null)
    }

    @Test
    fun realEstateListing_serializesSaleRentAndPropertySpecsCorrectly() {
        val apt = Listing(
            ownerId = "user-re-1",
            ownerName = "كريم سعيد",
            title = "شقة 150م سوبر لوكس بالتجمع الخامس",
            description = "شقة بحري 3 غرف و2 حمام متاحة للتبادل أو البيع أو الإيجار",
            category = "real_estate",
            mode = ListingMode.BARTER_OR_PURCHASE.name,
            approximateValueEgp = 15_000_000.0,
            realEstateDealType = com.example.data.RealEstateDealType.SALE.name,
            propertyType = com.example.data.RealEstatePropertyType.APARTMENT.name,
            areaSqm = 150,
            roomsCount = 3,
            bathroomsCount = 2,
            floorNumber = 4,
            finishingType = com.example.data.RealEstateFinishing.SUPER_LUX.name
        )
        assertTrue(apt.isRealEstateListing())
        assertTrue(!apt.isRentDeal())
        val map = apt.toCreateMap()
        assertEquals(15_000_000.0, map["approximateValueEgp"])
        assertEquals("SALE", map["realEstateDealType"])
        assertEquals("APARTMENT", map["propertyType"])
        assertEquals(150, map["areaSqm"])
        assertEquals(3, map["roomsCount"])
        assertEquals(2, map["bathroomsCount"])
        assertEquals(4, map["floorNumber"])
        assertEquals("SUPER_LUX", map["finishingType"])

        val rentApt = apt.copy(
            realEstateDealType = com.example.data.RealEstateDealType.RENT_MONTHLY.name,
            approximateValueEgp = 12_000.0
        )
        assertTrue(rentApt.isRentDeal())
        assertEquals(" / شهر", rentApt.formatValueSuffix(isArabic = true))
        assertEquals(" / mo", rentApt.formatValueSuffix(isArabic = false))
    }
}
