package com.example.data

import kotlin.math.abs
import kotlin.math.max

/**
 * Pure deterministic smart matching engine comparing user needs (wishlist & own listings),
 * categories, approximate value, Egyptian governorate/district, item condition, and seller reputation.
 */
object SmartMatchingEngine {

    fun computeRecommendations(
        currentUserId: String,
        userGovernorate: String,
        userDistrict: String,
        preferredCategories: List<String>,
        userWishlist: List<WishItem>,
        userActiveListings: List<Listing>,
        allActiveListings: List<Listing>,
        sellerProfiles: Map<String, PublicProfile>,
        blockedUserIds: Set<String>
    ): List<SmartMatchRecommendation> {
        val candidates = allActiveListings.filter { listing ->
            listing.ownerId != currentUserId &&
                listing.parsedStatus == ListingStatus.ACTIVE &&
                listing.ownerId !in blockedUserIds
        }

        val myCategories = (preferredCategories + userWishlist.map { it.category }).toSet()
        val myKeywords = (userWishlist.map { it.title } + userActiveListings.mapNotNull { it.wantedInExchange })
            .flatMap { it.lowercase().split(" ", "،", ",", "+", "/") }
            .filter { it.length >= 2 }
            .toSet()

        val myAvgValue = userActiveListings
            .map { it.approximateValueEgp }
            .filter { it > 0.0 }
            .takeIf { it.isNotEmpty() }
            ?.average()

        return candidates.map { listing ->
            var score = 0
            val reasonsAr = mutableListOf<String>()
            val reasonsEn = mutableListOf<String>()
            var mutual = false

            // 1. Category & Wishlist alignment (up to 35 pts)
            val wishlistMatch = userWishlist.any { wish ->
                wish.category == listing.category ||
                    listing.title.contains(wish.title, ignoreCase = true) ||
                    wish.title.contains(listing.title, ignoreCase = true)
            }
            if (wishlistMatch) {
                score += 35
                reasonsAr.add("يطابق قائمة رغباتك")
                reasonsEn.add("Matches your wishlist")
            } else if (listing.category in myCategories) {
                score += 20
                reasonsAr.add("ضمن فئاتك المفضلة")
                reasonsEn.add("In your preferred categories")
            }

            // 2. Mutual exchange suggestion (up to 30 pts)
            val wantedText = listing.wantedInExchange.orEmpty().lowercase()
            val mutualMatchHit = wantedText.isNotBlank() && userActiveListings.any { myItem ->
                val cat = MarketplaceCategories.findById(myItem.category)
                wantedText.contains(cat.nameAr.lowercase()) ||
                    wantedText.contains(cat.nameEn.lowercase()) ||
                    myItem.title.lowercase().split(" ").any { token ->
                        token.length >= 3 && wantedText.contains(token)
                    }
            }
            if (mutualMatchHit) {
                score += 30
                mutual = true
                reasonsAr.add("تبديل متبادل محتمل مع إعلانك")
                reasonsEn.add("Potential mutual barter with your listing")
            } else if (myKeywords.any { listing.title.lowercase().contains(it) || listing.description.lowercase().contains(it) }) {
                score += 12
                reasonsAr.add("يطابق اهتماماتك")
                reasonsEn.add("Matches your interests")
            }

            // 3. Location proximity (up to 20 pts)
            if (listing.governorate == userGovernorate) {
                score += 14
                if (listing.district.equals(userDistrict, ignoreCase = true)) {
                    score += 6
                    reasonsAr.add("في نفس منطقتك (${listing.district})")
                    reasonsEn.add("In your same district (${listing.district})")
                } else {
                    val govNameAr = EgyptLocations.findById(listing.governorate).nameAr
                    val govNameEn = EgyptLocations.findById(listing.governorate).nameEn
                    reasonsAr.add("قريب منك في $govNameAr")
                    reasonsEn.add("Nearby in $govNameEn")
                }
            }

            // 4. Approximate value compatibility (up to 15 pts)
            if (listing.parsedMode == ListingMode.FREE_DONATION && userWishlist.any { it.wantsDonation && it.category == listing.category }) {
                score += 15
                reasonsAr.add("تبرّع مجاني يطابق احتياجك")
                reasonsEn.add("Free donation matching your need")
            } else if (myAvgValue != null && listing.approximateValueEgp > 0.0) {
                val ratio = abs(listing.approximateValueEgp - myAvgValue) / max(myAvgValue, listing.approximateValueEgp)
                if (ratio <= 0.30) {
                    score += 15
                    reasonsAr.add("قيمة تقديرية متقاربة للتبديل")
                    reasonsEn.add("Comparable approximate barter value")
                } else if (ratio <= 0.55) {
                    score += 7
                }
            }

            // 5. Condition & Seller Reputation (up to 15 pts)
            when (listing.parsedCondition) {
                ItemCondition.NEW, ItemCondition.LIKE_NEW -> score += 6
                ItemCondition.GOOD -> score += 3
                ItemCondition.FAIR -> score += 1
            }
            val seller = sellerProfiles[listing.ownerId]
            if (seller != null) {
                if (seller.verified) {
                    score += 5
                    reasonsAr.add("حساب موثّق")
                    reasonsEn.add("Verified member")
                }
                if (seller.ratingAvg >= 4.0) {
                    score += 4
                }
            }

            // Ensure at least one clean reason for top items
            if (reasonsAr.isEmpty()) {
                reasonsAr.add("مقترح لك في سوق بدّلها")
                reasonsEn.add("Recommended on Baddelha")
            }

            SmartMatchRecommendation(
                listing = listing,
                matchScore = score.coerceIn(10, 99),
                reasonsAr = reasonsAr.take(3),
                reasonsEn = reasonsEn.take(3),
                mutualMatch = mutual
            )
        }
            .sortedWith(compareByDescending<SmartMatchRecommendation> { it.mutualMatch }.thenByDescending { it.matchScore })
            .take(15)
    }

    /**
     * Directed 3-cycle barter graph detector (A -> B -> C -> A):
     * Finds loops where My listing satisfies B's want, B's listing satisfies C's want,
     * and C's listing satisfies My want (or category match with comparable value).
     */
    fun findTriPartyBarterLoops(
        currentUserId: String,
        userActiveListings: List<Listing>,
        allActiveListings: List<Listing>,
        blockedUserIds: Set<String>
    ): List<TriPartySwapLoop> {
        val myBarterItems = userActiveListings.filter {
            it.ownerId == currentUserId &&
                it.parsedStatus == ListingStatus.ACTIVE &&
                it.parsedMode in listOf(ListingMode.BARTER_ONLY, ListingMode.BARTER_OR_PURCHASE)
        }
        if (myBarterItems.isEmpty()) return emptyList()

        val others = allActiveListings.filter {
            it.ownerId != currentUserId &&
                it.ownerId !in blockedUserIds &&
                it.parsedStatus == ListingStatus.ACTIVE &&
                it.parsedMode in listOf(ListingMode.BARTER_ONLY, ListingMode.BARTER_OR_PURCHASE)
        }
        if (others.size < 2) return emptyList()

        val loops = mutableListOf<TriPartySwapLoop>()
        val seenKeys = mutableSetOf<String>()

        for (myItem in myBarterItems) {
            // Candidates B who want what I have
            val bCandidates = others.filter { b -> wantsMatch(b.wantedInExchange, myItem) }
            for (bItem in bCandidates) {
                // Candidates C (distinct owner from B) who want what B has, AND whose item I want
                val cCandidates = others.filter { c ->
                    c.ownerId != bItem.ownerId &&
                        c.id != bItem.id &&
                        wantsMatch(c.wantedInExchange, bItem) &&
                        wantsMatch(myItem.wantedInExchange, c)
                }
                for (cItem in cCandidates) {
                    val key = "${myItem.id}|${bItem.id}|${cItem.id}"
                    if (!seenKeys.add(key)) continue
                    var score = 78
                    if (myItem.governorate == bItem.governorate) score += 7
                    if (myItem.governorate == cItem.governorate) score += 7
                    val vals = listOf(myItem.approximateValueEgp, bItem.approximateValueEgp, cItem.approximateValueEgp).filter { it > 0.0 }
                    if (vals.size == 3) {
                        val spread = (vals.max() - vals.min()) / vals.max().coerceAtLeast(1.0)
                        if (spread <= 0.35) score += 7
                    }
                    loops.add(
                        TriPartySwapLoop(
                            myListing = myItem,
                            partnerBListing = bItem,
                            partnerCListing = cItem,
                            matchScore = score.coerceIn(70, 99),
                            summaryAr = "أنت تعطي (${myItem.title}) لـ ${bItem.ownerName} ← ويعطي (${bItem.title}) لـ ${cItem.ownerName} ← وتحصل على (${cItem.title})!",
                            summaryEn = "You give (${myItem.title}) to ${bItem.ownerName} → who gives (${bItem.title}) to ${cItem.ownerName} → and you receive (${cItem.title})!"
                        )
                    )
                    if (loops.size >= 6) return loops.sortedByDescending { it.matchScore }
                }
            }
        }
        return loops.sortedByDescending { it.matchScore }
    }

    private fun wantsMatch(wantedTextRaw: String?, candidateListing: Listing): Boolean {
        val wanted = wantedTextRaw.orEmpty().trim().lowercase()
        if (wanted.length < 2) return false
        val cat = MarketplaceCategories.findById(candidateListing.category)
        if (wanted.contains(cat.nameAr.lowercase()) || wanted.contains(cat.nameEn.lowercase())) {
            return true
        }
        val titleTokens = candidateListing.title.lowercase()
            .split(" ", "،", ",", "-", "/", "+")
            .filter { it.length >= 3 }
        return titleTokens.any { wanted.contains(it) }
    }

    fun computeTrustBadges(
        profile: PublicProfile?,
        ratingAvg: Double,
        ratingCount: Long
    ): List<TrustBadge> {
        if (profile == null) return emptyList()
        return buildList {
            if (profile.verified) add(TrustBadge.VERIFIED_IDENTITY)
            if (profile.completedDonations >= 1L) add(TrustBadge.GENEROUS_DONOR)
            if (profile.completedTrades >= 3L) add(TrustBadge.EXPERIENCED_TRADER)
            if (ratingCount >= 2L && ratingAvg >= 4.5) add(TrustBadge.TOP_RATED)
        }
    }
}
