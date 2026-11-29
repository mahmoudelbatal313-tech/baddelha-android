package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppRemoteConfig
import com.example.data.EgyptLocations
import com.example.data.FeatureFlags
import com.example.data.ListingMode
import com.example.data.ListingStatus
import com.example.data.MarketplaceCategories
import com.example.data.SmartMatchRecommendation
import com.example.data.TriPartySwapLoop
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.BaddelhaEmptyState
import com.example.ui.components.BaddelhaSwapEmblem
import com.example.ui.components.BotanicalDonationHeroCard
import com.example.ui.components.CategoryStrip
import com.example.ui.components.DisabledFeatureFlaggedStrip
import com.example.ui.components.GovernoratePickerDialog
import com.example.ui.components.ListingGridCard
import com.example.ui.components.ListingPhotoBox
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemeQuickPickerDialog
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaHeaderEnd
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaOnAccentSolid
import com.example.ui.theme.BaddelhaOnPrimaryContainer
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaRose
import com.example.ui.theme.BaddelhaRoseContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onOpenListing: (String) -> Unit,
    onOpenMarketplace: (donationsOnly: Boolean) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAdd: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenCars: () -> Unit = {},
    appConfig: AppRemoteConfig = AppRemoteConfig(),
    applyStatusBarPadding: Boolean = true
) {
    val listingsState by viewModel.listingsState.collectAsStateWithLifecycle()
    val profileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val privateUserState by viewModel.privateUserState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val smartMatches by viewModel.smartMatches.collectAsStateWithLifecycle()
    val triPartyLoops by viewModel.triPartyLoops.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val hasMoreListings by viewModel.hasMoreListings.collectAsStateWithLifecycle()
    val selectedGovPref by viewModel.selectedGovernorate.collectAsStateWithLifecycle()
    val selectedDistrictPref by viewModel.selectedDistrict.collectAsStateWithLifecycle()
    val featureFlagsState by viewModel.featureFlagsState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val themePreset by viewModel.themePreset.collectAsStateWithLifecycle()

    val featureFlags = (featureFlagsState as? UiState.Success)?.data ?: FeatureFlags()
    var showGovDialog by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val blockedIds = remember(privateUserState) {
        (privateUserState as? UiState.Success)?.data?.blockedUserIds?.toSet().orEmpty()
    }
    val favoriteIds = remember(favoritesState) {
        (favoritesState as? UiState.Success)?.data?.map { it.listingId }?.toSet().orEmpty()
    }
    val unreadNotifications = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0
    }

    val activeGovId = profile?.governorate ?: selectedGovPref
    val activeDistrict = profile?.district ?: selectedDistrictPref
    val activeGov = remember(activeGovId) { EgyptLocations.findById(activeGovId) }

    val allActiveListings = remember(listingsState, blockedIds) {
        (listingsState as? UiState.Success)?.data.orEmpty()
            .filter { it.parsedStatus == ListingStatus.ACTIVE && it.ownerId !in blockedIds }
    }

    val filteredListings = remember(allActiveListings, filterState) {
        allActiveListings.filter { item ->
            val q = filterState.searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.description.contains(q, ignoreCase = true) ||
                item.wantedInExchange.orEmpty().contains(q, ignoreCase = true) ||
                item.district.contains(q, ignoreCase = true)
            val matchesCat = filterState.selectedCategoryId == null || item.category == filterState.selectedCategoryId
            val matchesMode = filterState.selectedMode == null || item.parsedMode == filterState.selectedMode
            val matchesGov = filterState.selectedGovernorateId == null || item.governorate == filterState.selectedGovernorateId
            matchesQuery && matchesCat && matchesMode && matchesGov
        }
    }

    val donationListings = remember(filteredListings) {
        filteredListings.filter { it.parsedMode == ListingMode.FREE_DONATION }
    }
    val nearbyListings = remember(filteredListings, activeGovId) {
        filteredListings.filter { it.governorate == activeGovId && it.parsedMode != ListingMode.FREE_DONATION }
    }
    val generalListings = remember(filteredListings) {
        filteredListings.filter { it.parsedMode != ListingMode.FREE_DONATION }
    }
    val primaryFeed = remember(nearbyListings, generalListings) {
        if (nearbyListings.isNotEmpty()) {
            val nearbyIds = nearbyListings.mapTo(HashSet(nearbyListings.size)) { it.id }
            nearbyListings + generalListings.filter { it.id !in nearbyIds }
        } else {
            generalListings
        }
    }
    val gridRows = remember(primaryFeed) { primaryFeed.chunked(2) }
    val donationRows = remember(donationListings) { donationListings.chunked(2) }

    if (showGovDialog) {
        GovernoratePickerDialog(
            currentGovernorateId = filterState.selectedGovernorateId,
            isArabic = isArabic,
            allowAllEgypt = true,
            onSelect = { govId, district ->
                viewModel.updateFilter { it.copy(selectedGovernorateId = govId) }
                if (govId != null) {
                    viewModel.setLocation(govId, district)
                }
            },
            onDismiss = { showGovDialog = false }
        )
    }

    if (showThemePicker) {
        ThemeQuickPickerDialog(
            currentThemeMode = themeMode,
            currentThemePreset = themePreset,
            isArabic = isArabic,
            onSelectMode = { viewModel.setThemeMode(it) },
            onSelectPreset = { viewModel.setThemePreset(it) },
            onDismiss = { showThemePicker = false }
        )
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshMarketplace() },
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Signature Compact Emerald Header + Floating Pill Search (Screen 2)
        item {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                shadowElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(BaddelhaHeaderStart, BaddelhaHeaderEnd)
                            )
                        )
                        .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        // Start: Profile Quick Icon + Theme Picker
                        Row(
                            modifier = Modifier.align(Alignment.CenterStart),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onOpenProfile,
                                modifier = Modifier.testTag("home_profile_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(BaddelhaWhite.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = if (isArabic) "حسابي" else "Profile",
                                        tint = BaddelhaWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showThemePicker = true },
                                modifier = Modifier.testTag("home_theme_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Palette,
                                    contentDescription = if (isArabic) "ثيمات التطبيق" else "App themes",
                                    tint = BaddelhaAccent,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        // Center: Iconic "بدّلها" Wordmark + Mini Swap Emblem
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = if (isArabic) "بدّلها" else "BADDELHA",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = BaddelhaWhite
                            )
                            BaddelhaSwapEmblem(size = 28.dp, showBorder = false)
                        }

                        // End: Language + Notification Bell
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.setLanguage(!isArabic) },
                                modifier = Modifier.testTag("home_language_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Language,
                                    contentDescription = if (isArabic) "تغيير اللغة" else "Switch language",
                                    tint = BaddelhaWhite.copy(alpha = 0.9f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("home_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifications > 0) {
                                            Badge(
                                                containerColor = BaddelhaAccent,
                                                contentColor = BaddelhaOnAccentSolid
                                            ) {
                                                Text(unreadNotifications.coerceAtMost(99).toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.Notifications,
                                        contentDescription = if (isArabic) "الإشعارات" else "Notifications",
                                        tint = BaddelhaWhite,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Crisp Floating Search Pill
                    OutlinedTextField(
                        value = filterState.searchQuery,
                        onValueChange = { q -> viewModel.updateFilter { it.copy(searchQuery = q) } },
                        placeholder = {
                            Text(
                                text = if (isArabic) "ابحث عن أي شيء ..." else "Search for anything...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingIcon = {
                            if (filterState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateFilter { it.copy(searchQuery = "") } }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            focusedBorderColor = BaddelhaAccent,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_search_input")
                    )
                }
            }
        }

        // Three Signature Pastel Quick Action Squares: بدّل / اعرض سعر / اتبرّع (Screen 2)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionCard(
                    title = if (isArabic) "بدّل" else "Barter",
                    icon = Icons.Rounded.SwapHoriz,
                    containerColor = BaddelhaPrimaryContainer,
                    iconTint = BaddelhaPrimary,
                    labelColor = BaddelhaOnPrimaryContainer,
                    onClick = { onOpenAdd() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_barter")
                )
                QuickActionCard(
                    title = if (isArabic) "اعرض سعر" else "Offer Price",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    containerColor = BaddelhaAccentContainer,
                    iconTint = BaddelhaOnAccent,
                    labelColor = BaddelhaOnAccent,
                    onClick = {
                        viewModel.updateFilter {
                            it.copy(
                                selectedMode = null,
                                purchaseEligibleOnly = true,
                                donationOnlyFilter = false
                            )
                        }
                        onOpenMarketplace(false)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_offer")
                )
                QuickActionCard(
                    title = if (isArabic) "اتبرّع" else "Donate",
                    icon = Icons.Rounded.VolunteerActivism,
                    containerColor = BaddelhaRoseContainer,
                    iconTint = BaddelhaRose,
                    labelColor = BaddelhaRose,
                    onClick = {
                        viewModel.updateFilter {
                            it.copy(
                                selectedMode = ListingMode.FREE_DONATION,
                                purchaseEligibleOnly = false,
                                donationOnlyFilter = true
                            )
                        }
                        onOpenMarketplace(true)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_donate")
                )
            }
        }

        // Categories + "عرض الكل" Shortcut + Pastel Icon Tiles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "الأقسام" else "Categories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = {
                            viewModel.updateFilter {
                                it.copy(selectedMode = null, purchaseEligibleOnly = false, donationOnlyFilter = false)
                            }
                            onOpenMarketplace(false)
                        },
                        modifier = Modifier.testTag("open_marketplace_button")
                    ) {
                        Text(
                            text = if (isArabic) "عرض الكل" else "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = BaddelhaPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                CategoryStrip(
                    selectedCategoryId = filterState.selectedCategoryId,
                    isArabic = isArabic,
                    featureFlags = featureFlags,
                    onSelectCategory = { cat -> viewModel.updateFilter { it.copy(selectedCategoryId = cat) } }
                )
                DisabledFeatureFlaggedStrip(isArabic = isArabic, featureFlags = featureFlags)
            }
        }

        // Smart Matching Recommendations Carousel
        if (smartMatches.isNotEmpty() && filterState.searchQuery.isBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = BaddelhaAccent, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (isArabic) "تطابقات ذكية لك" else "Smart Matches For You",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(smartMatches, key = { it.listing.id }) { rec ->
                            SmartMatchRecommendationCard(
                                rec = rec,
                                isArabic = isArabic,
                                onClick = { onOpenListing(rec.listing.id) }
                            )
                        }
                    }
                }
            }
        }

        // Tri-Party Barter Loops (A -> B -> C -> A)
        if (triPartyLoops.isNotEmpty() && filterState.searchQuery.isBlank()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Loop, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (isArabic) "مقايضة ثلاثية ذكية (A ← B ← C)" else "Tri-Party Swap Loops (A → B → C)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(triPartyLoops, key = { "${it.myListing.id}_${it.partnerBListing.id}_${it.partnerCListing.id}" }) { loop ->
                            TriPartyLoopCard(
                                loop = loop,
                                isArabic = isArabic,
                                onOpenTarget = { onOpenListing(loop.partnerCListing.id) }
                            )
                        }
                    }
                }
            }
        }

        // Admin Configurable Home Banner (Remote Config)
        val bannerTitle = if (isArabic) appConfig.homeBannerTitleAr else appConfig.homeBannerTitleEn
        val bannerBody = if (isArabic) appConfig.homeBannerBodyAr else appConfig.homeBannerBodyEn
        if (bannerTitle.isNotBlank() || bannerBody.isNotBlank()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_admin_banner"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = BaddelhaAccentContainer),
                    border = BorderStroke(1.dp, BaddelhaAccent)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (bannerTitle.isNotBlank()) {
                            Text(bannerTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BaddelhaOnAccent)
                        }
                        if (bannerBody.isNotBlank()) {
                            Text(bannerBody, style = MaterialTheme.typography.bodySmall, color = BaddelhaOnAccent)
                        }
                    }
                }
            }
        }

        // Dedicated Cars & Vehicles Marketplace Spotlight Card (السيارات والمركبات)
        if (appConfig.carsEnabled && featureFlags.carsEnabled) {
            item {
                Card(
                    onClick = onOpenCars,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_cars_marketplace_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(BaddelhaPrimaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = BaddelhaPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isArabic) "السيارات والمركبات · بيع وتبديل" else "Cars & Vehicles · Buy & Swap",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isArabic) "تصفّح السيارات والموتوسيكلات بفلترة الماركة والموديل والمحافظة" else "Browse cars & motorcycles by brand, year, and governorate",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        StatusPill(
                            label = if (isArabic) "تصفّح" else "Explore",
                            containerColor = BaddelhaPrimary,
                            contentColor = BaddelhaWhite
                        )
                    }
                }
            }
        }

        // Dedicated Botanical "خيرك لغيرك" Donation Banner (Screen 5)
        item {
            BotanicalDonationHeroCard(
                isArabic = isArabic,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .testTag("home_donation_banner")
                    .clickable { onOpenMarketplace(true) }
            )
        }

        // Listings Feed — 2-Column Grid matching Screen 2
        when (val state = listingsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = BaddelhaPrimary)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    BaddelhaEmptyState(
                        title = if (isArabic) "تعذر تحميل الإعلانات" else "Could not load listings",
                        subtitle = state.message,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
            is UiState.Success -> {
                // "إعلانات قريبة منك" Header + Interactive Governorate Picker Chip
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = BaddelhaPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isArabic) "إعلانات قريبة منك" else "Listings Near You",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Surface(
                            onClick = { showGovDialog = true },
                            color = BaddelhaPrimaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("home_location_chip")
                        ) {
                            Text(
                                text = filterState.selectedGovernorateId?.let {
                                    EgyptLocations.findById(it).label(isArabic)
                                } ?: "${activeGov.label(isArabic)} · $activeDistrict",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = BaddelhaOnPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (primaryFeed.isEmpty() && donationListings.isEmpty()) {
                    item {
                        BaddelhaEmptyState(
                            title = if (isArabic) "لا توجد إعلانات متاحة حالياً" else "No active listings yet",
                            subtitle = if (isArabic) {
                                "كن أول من يضيف إعلاناً للتبديل أو عرض السعر أو التبرّع في محافظتك."
                            } else {
                                "Be the first to post an item for barter, purchase offers, or donation."
                            },
                            actionLabel = if (isArabic) "أضف أول إعلان" else "Add First Listing",
                            onAction = onOpenAdd,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    items(gridRows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { listing ->
                                ListingGridCard(
                                    listing = listing,
                                    isArabic = isArabic,
                                    isFavorite = listing.id in favoriteIds,
                                    onFavoriteClick = { viewModel.toggleFavorite(listing, listing.id in favoriteIds) },
                                    onClick = { onOpenListing(listing.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (donationListings.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "تبرّعات خيرك لغيرك" else "Khairak Lighairak Donations",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DonationAccent
                            )
                            TextButton(onClick = { onOpenMarketplace(true) }) {
                                Text(
                                    text = if (isArabic) "عرض الكل" else "View All",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DonationAccent
                                )
                            }
                        }
                    }
                    items(donationRows, key = { row -> "don_${row.joinToString("_") { it.id }}" }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { listing ->
                                ListingGridCard(
                                    listing = listing,
                                    isArabic = isArabic,
                                    isFavorite = listing.id in favoriteIds,
                                    onFavoriteClick = { viewModel.toggleFavorite(listing, listing.id in favoriteIds) },
                                    onClick = { onOpenListing(listing.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (hasMoreListings && allActiveListings.size >= 20) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.loadMoreListings() },
                                enabled = !isLoadingMore,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_load_more_button")
                            ) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(if (isArabic) "تحميل المزيد من الإعلانات" else "Load More Listings")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun TriPartyLoopCard(
    loop: TriPartySwapLoop,
    isArabic: Boolean,
    onOpenTarget: () -> Unit
) {
    Card(
        onClick = onOpenTarget,
        modifier = Modifier
            .width(280.dp)
            .testTag("tri_party_loop_card_${loop.partnerCListing.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    label = if (isArabic) "حلقة ثلاثية ${loop.matchScore}%" else "3-Way Loop ${loop.matchScore}%",
                    containerColor = BaddelhaPrimary,
                    contentColor = BaddelhaWhite
                )
                Icon(Icons.Rounded.Loop, contentDescription = null, tint = BaddelhaAccent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = if (isArabic) loop.summaryAr else loop.summaryEn,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isArabic) "اضغط لعرض: ${loop.partnerCListing.title} ←" else "Tap to view: ${loop.partnerCListing.title} →",
                style = MaterialTheme.typography.labelSmall,
                color = BaddelhaPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    labelColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(92.dp),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, iconTint.copy(alpha = 0.16f)),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = labelColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SmartMatchRecommendationCard(
    rec: SmartMatchRecommendation,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val category = remember(rec.listing.category) { MarketplaceCategories.findById(rec.listing.category) }
    val reason = if (isArabic) rec.reasonsAr.firstOrNull() else rec.reasonsEn.firstOrNull()

    Card(
        modifier = Modifier
            .width(216.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (rec.mutualMatch) BaddelhaAccent else BaddelhaPrimary.copy(alpha = 0.25f)
        )
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ListingPhotoBox(
                    photoUrl = rec.listing.photoUrls.firstOrNull(),
                    category = category,
                    mode = rec.listing.parsedMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(94.dp)
                )
                StatusPill(
                    label = "${rec.matchScore}%",
                    containerColor = if (rec.mutualMatch) BaddelhaAccent else BaddelhaPrimary,
                    contentColor = if (rec.mutualMatch) BaddelhaOnAccentSolid else BaddelhaWhite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }
            Text(
                text = rec.listing.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!reason.isNullOrBlank()) {
                Text(
                    text = reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = BaddelhaPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
