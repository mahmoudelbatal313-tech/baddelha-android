package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EgyptLocations
import com.example.data.ListingStatus
import com.example.data.SmartMatchingEngine
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.BaddelhaEmptyState
import com.example.ui.components.BaddelhaTopAppBar
import com.example.ui.components.ListingCard
import com.example.ui.components.TrustBadgesRow
import com.example.ui.components.UserAvatarCircle
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.DonationAccent
import java.util.Locale

@Composable
fun SellerProfileScreen(
    sellerId: String,
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit
) {
    val profilesState by viewModel.allProfilesState.collectAsStateWithLifecycle()
    val listingsState by viewModel.listingsState.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()

    val seller = remember(profilesState, sellerId) {
        (profilesState as? UiState.Success)?.data?.firstOrNull { it.userId == sellerId }
    }
    val sellerListings = remember(listingsState, sellerId) {
        (listingsState as? UiState.Success)?.data.orEmpty()
            .filter { it.ownerId == sellerId && it.parsedStatus == ListingStatus.ACTIVE }
    }
    val sellerReviews = remember(reviewsState, sellerId) {
        (reviewsState as? UiState.Success)?.data.orEmpty()
            .filter { it.revieweeId == sellerId }
    }
    val favIds = remember(favoritesState) {
        (favoritesState as? UiState.Success)?.data?.map { it.listingId }?.toSet().orEmpty()
    }
    val ratingPair = remember(reviewsState, seller, sellerId) {
        viewModel.computeLiveRating(sellerId, seller)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("seller_profile_screen")
    ) {
        BaddelhaTopAppBar(
            title = seller?.displayName?.ifBlank { if (isArabic) "ملف العضو" else "Member Profile" }
                ?: if (isArabic) "ملف العضو" else "Member Profile",
            onBack = onBack
        )

        if (seller == null) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                BaddelhaEmptyState(
                    title = if (isArabic) "الملف غير متاح" else "Profile unavailable",
                    subtitle = if (isArabic) "لم نتمكن من العثور على ملف هذا العضو حالياً." else "We could not load this member's public profile.",
                    actionLabel = if (isArabic) "رجوع" else "Back",
                    onAction = onBack
                )
            }
            return
        }

        val gov = EgyptLocations.findById(seller.governorate)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Seller Header Card (Public-only fields — never exposes phone or email)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            UserAvatarCircle(
                                avatarUrl = seller.avatarUrl,
                                displayName = seller.displayName,
                                size = 64.dp
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = seller.displayName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (seller.verified) {
                                        Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = BaddelhaPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = "${gov.label(isArabic)} · ${seller.district}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!seller.bio.isNullOrBlank()) {
                                    Text(
                                        text = seller.bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        val trustBadges = remember(seller, ratingPair) {
                            SmartMatchingEngine.computeTrustBadges(seller, ratingPair.first, ratingPair.second)
                        }
                        if (trustBadges.isNotEmpty()) {
                            TrustBadgesRow(badges = trustBadges, isArabic = isArabic)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            SellerStatColumn(
                                value = "${seller.completedTrades}",
                                label = if (isArabic) "تبادلات" else "Trades",
                                color = BaddelhaPrimary
                            )
                            SellerStatColumn(
                                value = "${seller.completedDonations}",
                                label = if (isArabic) "تبرّعات" else "Donations",
                                color = DonationAccent
                            )
                            SellerStatColumn(
                                value = if (ratingPair.second > 0L) String.format(Locale.US, "%.1f ★ (%d)", ratingPair.first, ratingPair.second) else "—",
                                label = if (isArabic) "التقييم" else "Rating",
                                color = BaddelhaAccent
                            )
                        }
                    }
                }
            }

            // Seller's Active Listings
            item {
                Text(
                    text = if (isArabic) "إعلانات العضو المتاحة (${sellerListings.size})" else "Active Listings (${sellerListings.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (sellerListings.isEmpty()) {
                item {
                    Text(
                        text = if (isArabic) "لا توجد إعلانات نشطة حالياً." else "No active listings right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(sellerListings, key = { it.id }) { listing ->
                    ListingCard(
                        listing = listing,
                        isArabic = isArabic,
                        isFavorite = listing.id in favIds,
                        onFavoriteClick = { viewModel.toggleFavorite(listing, listing.id in favIds) },
                        onClick = { onOpenListing(listing.id) }
                    )
                }
            }

            // Public Reviews
            item {
                Text(
                    text = if (isArabic) "التقييمات (${sellerReviews.size})" else "Reviews (${sellerReviews.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (sellerReviews.isEmpty()) {
                item {
                    Text(
                        text = if (isArabic) "لا توجد تقييمات لهذا العضو بعد." else "No reviews for this member yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(sellerReviews, key = { it.id }) { review ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(review.reviewerName, style = MaterialTheme.typography.titleSmall)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    repeat(review.rating.toInt().coerceIn(1, 5)) {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = BaddelhaAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            if (review.comment.isNotBlank()) {
                                Text(
                                    text = review.comment,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerStatColumn(
    value: String,
    label: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
