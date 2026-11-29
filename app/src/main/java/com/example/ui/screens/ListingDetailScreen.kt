package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EgyptLocations
import com.example.data.ListingMode
import com.example.data.ListingStatus
import com.example.data.MarketplaceCategories
import com.example.data.OfferType
import com.example.data.RealEstateDealType
import com.example.data.SmartMatchingEngine
import com.example.data.VehicleFuelType
import com.example.data.VehicleLicenseStatus
import com.example.data.VehiclePaintCondition
import com.example.data.VehicleSubcategory
import com.example.data.VehicleSwapTarget
import com.example.data.VehicleTransmission
import com.example.ui.AiAssistState
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.BaddelhaEmptyState
import com.example.ui.components.ListingPhotoCarousel
import com.example.ui.components.ListingStatusPill
import com.example.ui.components.ModePill
import com.example.ui.components.PurchaseOfferSheetDialog
import com.example.ui.components.TrustBadgesRow
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.formatEgp
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaOnPrimaryContainer
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent
import com.example.ui.theme.DonationBackground
import com.example.ui.theme.StatusDanger
import java.util.Locale

private data class ReportReasonOption(val code: String, val labelAr: String, val labelEn: String)

private val REPORT_REASONS = listOf(
    ReportReasonOption("SCAM", "احتيال أو نصب", "Scam"),
    ReportReasonOption("PROHIBITED_ITEM", "غرض محظور", "Prohibited"),
    ReportReasonOption("FAKE_LISTING", "إعلان وهمي", "Fake Listing"),
    ReportReasonOption("HARASSMENT", "إساءة أو تحرش", "Harassment"),
    ReportReasonOption("DISPUTE", "نزاع تبادل", "Dispute"),
    ReportReasonOption("OTHER", "سبب آخر", "Other")
)

@Composable
fun ListingDetailScreen(
    listingId: String,
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOfferSubmitted: () -> Unit,
    onEditListing: (String) -> Unit = {},
    onOpenSellerProfile: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val listingsState by viewModel.listingsState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val singleListingMap by viewModel.singleListingMap.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val allProfilesState by viewModel.allProfilesState.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    val aiMatchState by viewModel.aiMatchAdviceState.collectAsStateWithLifecycle()
    val aiFairTradeState by viewModel.aiFairTradeState.collectAsStateWithLifecycle()

    LaunchedEffect(listingId) {
        viewModel.ensureListingLoaded(listingId)
    }

    DisposableEffect(listingId) {
        onDispose {
            viewModel.resetAiMatchAdvice()
            viewModel.resetAiFairTrade()
        }
    }

    val allListings = (listingsState as? UiState.Success)?.data.orEmpty()
    val myListings = (myListingsState as? UiState.Success)?.data.orEmpty()
    val listing = remember(allListings, myListings, singleListingMap, listingId) {
        allListings.firstOrNull { it.id == listingId }
            ?: myListings.firstOrNull { it.id == listingId }
            ?: singleListingMap[listingId]
    }
    val favoriteIds = remember(favoritesState) {
        (favoritesState as? UiState.Success)?.data?.map { it.listingId }?.toSet().orEmpty()
    }
    val sellerProfile = remember(allProfilesState, listing) {
        val profiles = (allProfilesState as? UiState.Success)?.data.orEmpty()
        listing?.let { item -> profiles.firstOrNull { it.userId == item.ownerId } }
    }
    val sellerRatingPair = remember(reviewsState, sellerProfile, listing) {
        listing?.let { viewModel.computeLiveRating(it.ownerId, sellerProfile) } ?: (0.0 to 0L)
    }
    val sellerBadges = remember(sellerProfile, sellerRatingPair) {
        SmartMatchingEngine.computeTrustBadges(sellerProfile, sellerRatingPair.first, sellerRatingPair.second)
    }

    var showBarterDialog by remember { mutableStateOf(false) }
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var showDonationDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("listing_detail_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isArabic) "تفاصيل الإعلان" else "Listing Details",
            onBack = onBack,
            accentCapColor = if (listing?.parsedMode == ListingMode.FREE_DONATION) DonationAccent else BaddelhaHeaderStart,
            actions = {
                if (listing != null) {
                    IconButton(
                        onClick = {
                            val shareText = if (isArabic) {
                                "شوف الإعلان ده على بدّلها (BADDELHA):\n${listing.title}\nbaddelha://listing/${listing.id}"
                            } else {
                                "Check out this listing on BADDELHA:\n${listing.title}\nbaddelha://listing/${listing.id}"
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, listing.title)
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(shareIntent, if (isArabic) "مشاركة الإعلان" else "Share Listing")
                                )
                            }
                        },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = if (isArabic) "مشاركة" else "Share",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (listing.ownerId != viewModel.currentUserId) {
                        Box {
                            IconButton(
                                onClick = { showMoreMenu = true },
                                modifier = Modifier.testTag("detail_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = if (isArabic) "خيارات" else "More",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (isArabic) "الإبلاغ عن الإعلان" else "Report Listing") },
                                    leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showReportDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isArabic) "حظر المعلن" else "Block Owner", color = StatusDanger) },
                                    leadingIcon = { Icon(Icons.Rounded.Block, contentDescription = null, tint = StatusDanger) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.toggleBlockUser(listing.ownerId)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        )

        if (listing == null) {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                BaddelhaEmptyState(
                    title = if (isArabic) "الإعلان غير متاح" else "Listing unavailable",
                    subtitle = if (isArabic) "ربما تم حذفه أو تسليمه بالفعل." else "This listing may have been removed or completed.",
                    actionLabel = if (isArabic) "العودة" else "Go Back",
                    onAction = onBack
                )
            }
            return
        }

        val isOwner = listing.ownerId == viewModel.currentUserId
        val isDonation = listing.parsedMode == ListingMode.FREE_DONATION
        val isActive = listing.parsedStatus == ListingStatus.ACTIVE
        val category = remember(listing.category) { MarketplaceCategories.findById(listing.category) }
        val gov = remember(listing.governorate) { EgyptLocations.findById(listing.governorate) }
        val locationSegment = EgyptLocations.formatListingLocation(
            governorateId = listing.governorate,
            district = listing.district,
            cityName = listing.cityName,
            villageName = listing.villageName,
            showDistrict = listing.showDistrict,
            isArabic = isArabic
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Multi-Photo Carousel with Floating Circular White Heart Button (Screen 3)
            item {
                val isFav = listing.id in favoriteIds
                Box(modifier = Modifier.fillMaxWidth()) {
                    ListingPhotoCarousel(
                        photoUrls = listing.photoUrls,
                        category = category,
                        mode = listing.parsedMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(248.dp)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(48.dp)
                            .testTag("detail_favorite_button")
                            .clickable { viewModel.toggleFavorite(listing, isFav) },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = BaddelhaWhite.copy(alpha = 0.94f),
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = if (isArabic) "مفضلة" else "Favorite",
                                    tint = if (isFav) StatusDanger else Color(0xFF475569),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Title, Location & Relative Time Row (Screen 3)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModePill(mode = listing.parsedMode, isArabic = isArabic)
                        if (listing.parsedStatus != ListingStatus.ACTIVE) {
                            ListingStatusPill(status = listing.parsedStatus, isArabic = isArabic)
                        }
                    }
                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "$locationSegment · ${listing.parsedCondition.label(isArabic)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                            Text(
                                text = formatRelativeTime(listing.createdAt, isArabic),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!isDonation && listing.approximateValueEgp > 0.0) {
                        val valueLabelPrefix = when {
                            listing.parsedRealEstateDealType == RealEstateDealType.RENT_MONTHLY ->
                                if (isArabic) "الإيجار الشهري المقترح: " else "Proposed Monthly Rent: "
                            listing.parsedRealEstateDealType == RealEstateDealType.RENT_YEARLY ->
                                if (isArabic) "الإيجار السنوي المقترح: " else "Proposed Yearly Rent: "
                            listing.isRealEstateListing() ->
                                if (isArabic) "القيمة التقديرية للعقار: " else "Estimated Property Value: "
                            else ->
                                if (isArabic) "القيمة التقديرية الاسترشادية: " else "Approximate Value: "
                        }
                        Text(
                            text = valueLabelPrefix +
                                formatEgp(listing.approximateValueEgp, isArabic) +
                                listing.formatValueSuffix(isArabic),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = BaddelhaPrimary
                        )
                    }
                }
            }

            // Dedicated Real Estate Specifications Card
            if (listing.isRealEstateListing()) {
                item {
                    val specItems = buildList {
                        listing.parsedRealEstateDealType?.let {
                            add((if (isArabic) "المعاملة" else "Deal") to it.label(isArabic))
                        }
                        listing.parsedPropertyType?.let {
                            add((if (isArabic) "نوع العقار" else "Property") to it.label(isArabic))
                        }
                        listing.areaSqm?.let {
                            add((if (isArabic) "المساحة" else "Area") to (if (isArabic) "$it م²" else "$it sqm"))
                        }
                        listing.roomsCount?.let {
                            add((if (isArabic) "الغرف" else "Rooms") to it.toString())
                        }
                        listing.bathroomsCount?.let {
                            add((if (isArabic) "الحمامات" else "Baths") to it.toString())
                        }
                        listing.floorNumber?.let { fl ->
                            val flText = when {
                                fl == 0 -> if (isArabic) "أرضي" else "Ground"
                                fl < 0 -> if (isArabic) "بدروم ($fl)" else "Basement ($fl)"
                                else -> if (isArabic) "الدور $fl" else "Floor $fl"
                            }
                            add((if (isArabic) "الدور" else "Floor") to flText)
                        }
                        listing.parsedFinishingType?.let {
                            add((if (isArabic) "التشطيب" else "Finishing") to it.label(isArabic))
                        }
                    }
                    if (specItems.isNotEmpty()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_real_estate_specs_card"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apartment,
                                        contentDescription = null,
                                        tint = BaddelhaPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (isArabic) "مواصفات العقار" else "Property Specifications",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                specItems.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { (k, v) ->
                                            Surface(
                                                color = BaddelhaPrimaryContainer.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = k,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = v,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                        if (pair.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dedicated Vehicles & Cars Specifications Card
            if (listing.isVehicleListing()) {
                item {
                    val vehSpecs = buildList {
                        VehicleSubcategory.fromRaw(listing.vehicleSubcategory)?.let {
                            add((if (isArabic) "نوع المركبة" else "Type") to it.label(isArabic))
                        }
                        listing.vehicleBrand?.takeIf { it.isNotBlank() }?.let {
                            add((if (isArabic) "الماركة" else "Brand") to it)
                        }
                        listing.vehicleModel?.takeIf { it.isNotBlank() }?.let {
                            add((if (isArabic) "الموديل" else "Model") to it)
                        }
                        listing.vehicleTrim?.takeIf { it.isNotBlank() }?.let {
                            add((if (isArabic) "الفئة" else "Trim") to it)
                        }
                        listing.vehicleYear?.let {
                            add((if (isArabic) "سنة الصنع" else "Year") to it.toString())
                        }
                        listing.vehicleMileageKm?.let {
                            add((if (isArabic) "العداد" else "Mileage") to (if (isArabic) "$it كم" else "$it km"))
                        }
                        VehicleTransmission.fromRaw(listing.vehicleTransmission)?.let {
                            add((if (isArabic) "ناقل الحركة" else "Transmission") to it.label(isArabic))
                        }
                        VehicleFuelType.fromRaw(listing.vehicleFuelType)?.let {
                            add((if (isArabic) "الوقود" else "Fuel") to it.label(isArabic))
                        }
                        listing.vehicleEngineCc?.let {
                            add((if (isArabic) "الموتور" else "Engine") to "$it CC")
                        }
                        listing.vehicleColor?.takeIf { it.isNotBlank() }?.let {
                            add((if (isArabic) "اللون" else "Color") to it)
                        }
                        VehiclePaintCondition.fromRaw(listing.vehiclePaintCondition)?.let {
                            add((if (isArabic) "حالة الدهان" else "Paint") to it.label(isArabic))
                        }
                        VehicleLicenseStatus.fromRaw(listing.vehicleLicenseStatus)?.let {
                            val exp = listing.vehicleLicenseExpiry?.takeIf { e -> e.isNotBlank() }?.let { e -> " ($e)" }.orEmpty()
                            add((if (isArabic) "الرخصة" else "License") to (it.label(isArabic) + exp))
                        }
                        VehicleSwapTarget.fromRaw(listing.swapTargetType)?.let {
                            add((if (isArabic) "تفضيل التبديل" else "Swap Target") to it.label(isArabic))
                        }
                        listing.desiredPriceDiffEgp?.takeIf { it > 0.0 }?.let {
                            add((if (isArabic) "فرق السعر المتوقع" else "Price Diff") to formatEgp(it, isArabic))
                        }
                    }
                    if (vehSpecs.isNotEmpty() || !listing.defectsNotes.isNullOrBlank()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_vehicle_specs_card"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsCar,
                                        contentDescription = null,
                                        tint = BaddelhaPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (isArabic) "مواصفات المركبة" else "Vehicle Specifications",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                vehSpecs.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { (k, v) ->
                                            Surface(
                                                color = BaddelhaPrimaryContainer.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(v, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                                if (listing.willingToPayDiff) {
                                    Text(
                                        text = if (isArabic) "✓ المعلن مستعد لدفع فرق سعر للأعلى" else "✓ Owner willing to pay price difference for upgrade",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BaddelhaPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                listing.defectsNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                                    Surface(
                                        color = BaddelhaAccentContainer.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = if (isArabic) "ملاحظات المعاينة والعيوب:" else "Inspection & Defects Notes:",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = BaddelhaOnAccent
                                            )
                                            Text(notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legal Transfer Disclaimer for Vehicles & Real Estate
            if (listing.requiresLegalTransferDisclaimer()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_legal_disclaimer_card"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = BaddelhaAccentContainer.copy(alpha = 0.5f)),
                        border = BorderStroke(1.dp, BaddelhaAccent)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Rounded.Gavel, contentDescription = null, tint = BaddelhaOnAccent, modifier = Modifier.size(20.dp))
                            Text(
                                text = if (isArabic) {
                                    "إخلاء مسؤولية قانوني: تطبيق «بدّلها» وسيط تواصل فقط. تأكيد التسليم داخل التطبيق لا يُعد نقل ملكية قانوني للمركبة أو العقار، ويجب إتمام الفحص الفني والعقود الرسمية في الشهر العقاري أو إدارة المرور المختصة."
                                } else {
                                    "Legal Disclaimer: BADDELHA is a listing & communication platform only. In-app handover confirmation does NOT legally transfer vehicle or property title. Always complete technical inspection and official registration at Traffic Dept / Notary."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = BaddelhaOnAccent
                            )
                        }
                    }
                }
            }

            // Clickable Seller Profile Row with Blue Verified Badge & Gold Star Rating (Screen 3)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_seller_card")
                        .clickable { onOpenSellerProfile(listing.ownerId) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                UserAvatarCircle(
                                    avatarUrl = sellerProfile?.avatarUrl,
                                    displayName = listing.ownerName,
                                    size = 46.dp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = listing.ownerName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (sellerProfile?.verified == true) {
                                            Icon(
                                                Icons.Rounded.Verified,
                                                contentDescription = "Verified",
                                                tint = Color(0xFF2563EB),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (sellerRatingPair.second > 0L) {
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = BaddelhaAccent, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = if (isArabic) {
                                                    String.format(Locale.US, "%.1f (%d تقييم)", sellerRatingPair.first, sellerRatingPair.second)
                                                } else {
                                                    String.format(Locale.US, "%.1f (%d reviews)", sellerRatingPair.first, sellerRatingPair.second)
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            Text(
                                                text = if (isArabic) {
                                                    "تبادلات: ${sellerProfile?.completedTrades ?: 0} · عرض الملف ←"
                                                } else {
                                                    "Trades: ${sellerProfile?.completedTrades ?: 0} · View Profile →"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            if (!isOwner) {
                                Row {
                                    IconButton(
                                        onClick = { showReportDialog = true },
                                        modifier = Modifier.testTag("detail_report_button")
                                    ) {
                                        Icon(Icons.Rounded.Flag, contentDescription = "Report", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = { viewModel.toggleBlockUser(listing.ownerId) },
                                        modifier = Modifier.testTag("detail_block_button")
                                    ) {
                                        Icon(Icons.Rounded.Block, contentDescription = "Block", tint = StatusDanger)
                                    }
                                }
                            }
                        }
                        if (sellerBadges.isNotEmpty()) {
                            TrustBadgesRow(badges = sellerBadges, isArabic = isArabic)
                        }
                    }
                }
            }

            // Signature Soft Mint "المطلوب مقابل التبادل" Callout Box (Screen 3)
            if (!listing.wantedInExchange.isNullOrBlank() && !isDonation) {
                item {
                    Surface(
                        color = BaddelhaPrimaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = BaddelhaPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isArabic) "المطلوب مقابل التبادل:" else "Wanted in Exchange:",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = BaddelhaOnPrimaryContainer
                                )
                                Text(
                                    text = listing.wantedInExchange,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BaddelhaOnPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (listing.parsedMode == ListingMode.BARTER_OR_PURCHASE) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isArabic) "يقبل أيضاً عروض الشراء من الراغبين." else "Also welcomes cash purchase offers from interested buyers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Description Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDonation) DonationBackground else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isArabic) "الوصف" else "Description",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = listing.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Gemini AI Match & Safe Meetup Advisor
            if (!isOwner) {
                item {
                    OutlinedButton(
                        onClick = { viewModel.runAiMatchAdvice(listing) },
                        enabled = aiMatchState !is AiAssistState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BaddelhaAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_ai_match_button")
                    ) {
                        if (aiMatchState is AiAssistState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = BaddelhaAccent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isArabic) "استشارة التوافق الذكي (Gemini AI)" else "Smart Match & Negotiation Advice",
                                color = BaddelhaPrimary
                            )
                        }
                    }

                    if (aiMatchState is AiAssistState.Success) {
                        val advice = (aiMatchState as AiAssistState.Success).data
                        Spacer(Modifier.height(8.dp))
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = BaddelhaAccentContainer.copy(alpha = 0.5f)),
                            border = BorderStroke(1.dp, BaddelhaAccent)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(advice.summary, style = MaterialTheme.typography.bodyMedium, color = BaddelhaOnAccent)
                                advice.negotiationTips.forEach { tip ->
                                    Text("• $tip", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = advice.advisoryDisclaimer,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Strict Mode-Enforced Action CTAs
            item {
                if (isOwner) {
                    if (isActive) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onEditListing(listing.id) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("owner_edit_listing_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isArabic) "تعديل الإعلان" else "Edit Listing")
                            }
                            OutlinedButton(
                                onClick = { showRemoveConfirmDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, StatusDanger),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("owner_remove_listing_button")
                            ) {
                                Text(if (isArabic) "حذف الإعلان" else "Remove Listing", color = StatusDanger)
                            }
                        }
                    }
                } else if (!isActive) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Text(
                            text = if (isArabic) "هذا الإعلان محجوز أو مكتمل حالياً ولا يقبل عروضاً جديدة." else "This listing is reserved or completed and cannot receive new offers.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (listing.parsedMode) {
                            ListingMode.FREE_DONATION -> {
                                Button(
                                    onClick = { showDonationDialog = true },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = DonationAccent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("request_donation_button")
                                ) {
                                    Icon(Icons.Rounded.VolunteerActivism, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) "اطلب التبرّع مجاناً (خيرك لغيرك)" else "Request Free Donation",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                            ListingMode.BARTER_ONLY -> {
                                Button(
                                    onClick = { showBarterDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary, contentColor = BaddelhaWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("propose_barter_button")
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            listing.isRentDeal() -> if (isArabic) "اعرض تبادل سكن" else "Propose Home Swap"
                                            listing.isRealEstateListing() -> if (isArabic) "اعرض تبادل عقاري" else "Propose Property Swap"
                                            listing.isVehicleListing() -> if (isArabic) "اعرض تبديل مركبة" else "Propose Vehicle Swap"
                                            else -> if (isArabic) "اعرض تبادل" else "Propose Barter"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (listing.canAcceptPurchaseOffers()) {
                                    OutlinedButton(
                                        onClick = { showPurchaseDialog = true },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.5.dp, BaddelhaPrimary),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            contentColor = BaddelhaPrimary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("propose_purchase_price_button")
                                    ) {
                                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = BaddelhaPrimary)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isArabic) "تقديم عرض شراء" else "Submit Purchase Offer",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = BaddelhaPrimary
                                        )
                                    }
                                }
                            }
                            ListingMode.PURCHASE_ONLY -> {
                                Button(
                                    onClick = { showPurchaseDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary, contentColor = BaddelhaWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("propose_purchase_price_button")
                                ) {
                                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (listing.isRentDeal()) {
                                            if (isArabic) "اقترح قيمة الإيجار" else "Propose Rent Offer"
                                        } else {
                                            if (isArabic) "اقترح سعر شراء" else "Propose Purchase Price"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            ListingMode.BARTER_OR_PURCHASE -> {
                                Button(
                                    onClick = { showBarterDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary, contentColor = BaddelhaWhite),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("propose_barter_button")
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            listing.isRentDeal() -> if (isArabic) "اعرض تبادل سكن" else "Propose Home Swap"
                                            listing.isRealEstateListing() -> if (isArabic) "اعرض تبادل عقاري" else "Propose Property Swap"
                                            else -> if (isArabic) "اعرض تبادل" else "Propose Barter"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showPurchaseDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.5.dp, BaddelhaPrimary),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = BaddelhaPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("propose_purchase_price_button")
                                ) {
                                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = BaddelhaPrimary)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (listing.isRentDeal()) {
                                            if (isArabic) "اقترح قيمة الإيجار" else "Propose Rent Offer"
                                        } else {
                                            if (isArabic) "اقترح سعر شراء" else "Propose Purchase Price"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BaddelhaPrimary
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { viewModel.startOrOpenChat(listing, onReady = onOpenChat) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("detail_start_chat_button")
                        ) {
                            Icon(Icons.Rounded.ChatBubble, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isArabic) "مراسلة خاصة مع المعلن" else "Private Chat with Owner")
                        }
                    }
                }
            }
        }

        if (showRemoveConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showRemoveConfirmDialog = false },
                title = { Text(if (isArabic) "تأكيد حذف الإعلان" else "Confirm Listing Removal") },
                text = {
                    Text(
                        if (isArabic) "هل أنت متأكد من حذف إعلان «${listing.title}»؟ لا يمكن التراجع عن هذا الإجراء."
                        else "Are you sure you want to remove \"${listing.title}\"? This action cannot be undone."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showRemoveConfirmDialog = false
                            viewModel.removeListing(listing.id)
                            onBack()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                        modifier = Modifier.testTag("confirm_remove_listing_button")
                    ) {
                        Text(if (isArabic) "حذف" else "Remove", color = BaddelhaWhite)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRemoveConfirmDialog = false }) {
                        Text(if (isArabic) "إلغاء" else "Cancel")
                    }
                }
            )
        }

        // Barter Offer Dialog (Scrollable Multi-Item Selection — no 4-item cap!)
        if (showBarterDialog) {
            val activeMine = remember(myListings) { myListings.filter { it.parsedStatus == ListingStatus.ACTIVE } }
            val selectedIds = remember { mutableStateListOf<String>() }
            var customSummary by remember { mutableStateOf("") }
            var cashDiffText by remember { mutableStateOf("") }
            var note by remember { mutableStateOf("") }

            AlertDialog(
                onDismissRequest = { showBarterDialog = false },
                title = { Text(if (isArabic) "تقديم عرض تبديل" else "Send Barter Proposal") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (activeMine.isNotEmpty()) {
                            Text(
                                text = if (isArabic) "اختر منتجاً أو أكثر من إعلاناتك (${activeMine.size}):" else "Select one or more of your items (${activeMine.size}):",
                                style = MaterialTheme.typography.labelLarge
                            )
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                            ) {
                                items(activeMine, key = { it.id }) { mine ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (mine.id in selectedIds) selectedIds.remove(mine.id) else selectedIds.add(mine.id)
                                            }
                                    ) {
                                        Checkbox(
                                            checked = mine.id in selectedIds,
                                            onCheckedChange = { checked ->
                                                if (checked) selectedIds.add(mine.id) else selectedIds.remove(mine.id)
                                            }
                                        )
                                        Text(mine.title, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = customSummary,
                            onValueChange = { customSummary = it },
                            label = { Text(if (isArabic) "أو صف المنتجات/الخدمة المعروضة للتبديل" else "Or describe items/service offered") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = cashDiffText,
                            onValueChange = { raw ->
                                cashDiffText = com.example.security.EgyptianPhoneValidator
                                    .normalizeDigits(raw)
                                    .filter { ch -> ch in '0'..'9' }
                                    .take(9)
                            },
                            label = { Text(if (isArabic) "فرق سعر نقدي إضافي (اختياري - ج.م)" else "Optional Cash Difference (EGP)") },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                            ),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("barter_cash_diff_input")
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            label = { Text(if (isArabic) "رسالة للمعلن" else "Message to owner") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // AI Fair-Trade Barter Evaluator
                        val selectedItems = activeMine.filter { it.id in selectedIds }
                        val previewSummary = listOf(
                            selectedItems.joinToString(" + ") { it.title },
                            customSummary.trim()
                        ).filter { it.isNotBlank() }.joinToString(" · ")
                        val previewValue = selectedItems.sumOf { it.approximateValueEgp }

                        OutlinedButton(
                            onClick = { viewModel.evaluateFairTrade(listing, previewSummary, previewValue) },
                            enabled = previewSummary.isNotBlank() && aiFairTradeState !is AiAssistState.Loading,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BaddelhaAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("evaluate_fair_trade_button")
                        ) {
                            if (aiFairTradeState is AiAssistState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Balance, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isArabic) "قياس عدالة التبادل بالذكاء الاصطناعي" else "Check Fair-Trade Score (AI)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BaddelhaPrimary
                                )
                            }
                        }

                        when (val ft = aiFairTradeState) {
                            is AiAssistState.Success -> {
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = BaddelhaAccentContainer.copy(alpha = 0.55f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${ft.data.fairnessScore}% · ${ft.data.verdictLabel}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BaddelhaOnAccent
                                        )
                                        if (ft.data.reasoning.isNotBlank()) {
                                            Text(ft.data.reasoning, style = MaterialTheme.typography.bodySmall)
                                        }
                                        if (ft.data.bridgeSuggestion.isNotBlank()) {
                                            Text(
                                                text = (if (isArabic) "اقتراح توازن: " else "Tip: ") + ft.data.bridgeSuggestion,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BaddelhaPrimary
                                            )
                                        }
                                    }
                                }
                            }
                            is AiAssistState.Error -> {
                                Text(ft.message, style = MaterialTheme.typography.labelSmall, color = StatusDanger)
                            }
                            else -> Unit
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val selectedTitles = activeMine.filter { it.id in selectedIds }.joinToString(" + ") { it.title }
                            val summary = listOf(selectedTitles, customSummary.trim()).filter { it.isNotBlank() }.joinToString(" · ")
                            val cashDiff = cashDiffText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            viewModel.submitOffer(
                                listing = listing,
                                offerType = OfferType.BARTER,
                                offeredListingIds = selectedIds.toList(),
                                offeredItemsSummary = summary.ifBlank { if (isArabic) "عرض تبديل" else "Barter offer" },
                                proposedPriceEgp = cashDiff,
                                message = note,
                                onSuccess = {
                                    showBarterDialog = false
                                    viewModel.resetAiFairTrade()
                                    onOfferSubmitted()
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                    ) {
                        Text(if (isArabic) "إرسال العرض" else "Send Offer")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showBarterDialog = false
                        viewModel.resetAiFairTrade()
                    }) {
                        Text(if (isArabic) "إلغاء" else "Cancel")
                    }
                }
            )
        }

        // Full-Screen Styled Purchase Offer Sheet ("تقديم عرض شراء" — Screen 4)
        if (showPurchaseDialog) {
            PurchaseOfferSheetDialog(
                listing = listing,
                isArabic = isArabic,
                onDismiss = { showPurchaseDialog = false },
                onSubmitOffer = { egp, note ->
                    viewModel.submitOffer(
                        listing = listing,
                        offerType = OfferType.PURCHASE,
                        offeredListingIds = emptyList(),
                        offeredItemsSummary = "",
                        proposedPriceEgp = egp,
                        message = note,
                        onSuccess = {
                            showPurchaseDialog = false
                            onOfferSubmitted()
                        }
                    )
                }
            )
        }

        // Free Donation Request Dialog
        if (showDonationDialog) {
            var reason by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showDonationDialog = false },
                title = { Text(if (isArabic) "طلب تبرّع · خيرك لغيرك" else "Request Free Donation") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isArabic) "اذكر باختصار سبب احتياجك للغرض ليختار المتبرّع المستفيد الأنسب." else "Briefly explain your need so the donor can select a recipient.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text(if (isArabic) "رسالة للمتبرّع" else "Message to donor") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.submitOffer(
                                listing = listing,
                                offerType = OfferType.DONATION_REQUEST,
                                offeredListingIds = emptyList(),
                                offeredItemsSummary = "",
                                proposedPriceEgp = 0.0,
                                message = reason.ifBlank { if (isArabic) "أحتاج هذا الغرض، جزاكم الله خيراً" else "I need this item, thank you!" },
                                onSuccess = {
                                    showDonationDialog = false
                                    onOfferSubmitted()
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DonationAccent),
                        modifier = Modifier.testTag("confirm_donation_request_button")
                    ) {
                        Text(if (isArabic) "إرسال طلب التبرّع" else "Send Request")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDonationDialog = false }) {
                        Text(if (isArabic) "إلغاء" else "Cancel")
                    }
                }
            )
        }

        // Report Listing Dialog with Real Reason Picker
        if (showReportDialog) {
            var selectedReason by remember { mutableStateOf("SCAM") }
            var details by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showReportDialog = false },
                title = { Text(if (isArabic) "الإبلاغ عن الإعلان" else "Report Listing") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isArabic) "اختر نوع المخالفة:" else "Select reason:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(REPORT_REASONS, key = { it.code }) { opt ->
                                FilterChip(
                                    selected = selectedReason == opt.code,
                                    onClick = { selectedReason = opt.code },
                                    label = { Text(if (isArabic) opt.labelAr else opt.labelEn, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = StatusDanger,
                                        selectedLabelColor = BaddelhaWhite
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = details,
                            onValueChange = { details = it },
                            label = { Text(if (isArabic) "تفاصيل البلاغ (3 أحرف على الأقل)" else "Report details (min 3 chars)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (details.trim().length >= 3) {
                                viewModel.submitReport("LISTING", listing.id, selectedReason, details)
                                showReportDialog = false
                            }
                        },
                        enabled = details.trim().length >= 3,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                    ) {
                        Text(if (isArabic) "إرسال البلاغ" else "Submit Report")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showReportDialog = false }) {
                        Text(if (isArabic) "إلغاء" else "Cancel")
                    }
                }
            )
        }
    }
}
