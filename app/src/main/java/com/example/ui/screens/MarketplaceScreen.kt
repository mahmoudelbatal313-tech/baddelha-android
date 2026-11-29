package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EgyptLocations
import com.example.data.FeatureFlags
import com.example.data.ItemCondition
import com.example.data.ListingMode
import com.example.data.ListingStatus
import com.example.data.MarketplaceCategories
import com.example.data.RealEstateDealType
import com.example.data.RealEstatePropertyType
import com.example.ui.BaddelhaViewModel
import com.example.ui.ListingSortOption
import com.example.ui.UiState
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.BaddelhaEmptyState
import com.example.ui.components.BotanicalDonationHeroCard
import com.example.ui.components.CategoryStrip
import com.example.ui.components.GovernoratePickerDialog
import com.example.ui.components.ListingGridCard
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccentSolid
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaSecondary
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    initialDonationsOnly: Boolean,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onOpenAdd: () -> Unit,
    onOpenDonateListing: () -> Unit = onOpenAdd,
    onOpenChat: (String) -> Unit = {}
) {
    val listingsState by viewModel.listingsState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val privateUserState by viewModel.privateUserState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val featureFlagsState by viewModel.featureFlagsState.collectAsStateWithLifecycle()
    val userGovernorate by viewModel.selectedGovernorate.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val hasMoreListings by viewModel.hasMoreListings.collectAsStateWithLifecycle()

    val featureFlags = (featureFlagsState as? UiState.Success)?.data ?: FeatureFlags()
    val communityNeedsState by viewModel.communityNeedsState.collectAsStateWithLifecycle()
    val blockedIds = remember(privateUserState) {
        (privateUserState as? UiState.Success)?.data?.blockedUserIds?.toSet().orEmpty()
    }
    val needRequests = remember(communityNeedsState, filterState, blockedIds) {
        val raw = (communityNeedsState as? UiState.Success)?.data.orEmpty()
            .filter { it.requesterId !in blockedIds }
        raw.filter { req ->
            val q = filterState.searchQuery.trim()
            val matchesQ = q.isEmpty() ||
                req.title.contains(q, ignoreCase = true) ||
                req.description.contains(q, ignoreCase = true)
            val matchesCat = filterState.selectedCategoryId == null || req.category == filterState.selectedCategoryId
            val matchesGov = filterState.selectedGovernorateId == null || req.governorate == filterState.selectedGovernorateId
            matchesQ && matchesCat && matchesGov
        }
    }
    var showGovDialog by remember { mutableStateOf(false) }
    var showAddNeedDialog by remember { mutableStateOf(false) }
    var donationSubTab by remember { mutableIntStateOf(0) } // 0 = كل التبرّعات, 1 = طلبات الإحتياج

    LaunchedEffect(initialDonationsOnly) {
        if (initialDonationsOnly) {
            viewModel.updateFilter {
                it.copy(
                    selectedMode = ListingMode.FREE_DONATION,
                    purchaseEligibleOnly = false,
                    donationOnlyFilter = true
                )
            }
        }
    }

    val favoriteIds = remember(favoritesState) {
        (favoritesState as? UiState.Success)?.data?.map { it.listingId }?.toSet().orEmpty()
    }
    val allListings = remember(listingsState, blockedIds) {
        (listingsState as? UiState.Success)?.data.orEmpty()
            .filter { it.parsedStatus == ListingStatus.ACTIVE && it.ownerId !in blockedIds }
    }
    val filtered = remember(allListings, filterState, userGovernorate) {
        val base = allListings.filter { item ->
            val q = filterState.searchQuery.trim()
            val matchesQ = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.description.contains(q, ignoreCase = true) ||
                item.wantedInExchange.orEmpty().contains(q, ignoreCase = true) ||
                item.district.contains(q, ignoreCase = true)
            val matchesCat = filterState.selectedCategoryId == null || item.category == filterState.selectedCategoryId
            val matchesMode = when {
                filterState.purchaseEligibleOnly -> item.parsedMode in listOf(ListingMode.PURCHASE_ONLY, ListingMode.BARTER_OR_PURCHASE)
                filterState.selectedMode != null -> item.parsedMode == filterState.selectedMode
                else -> true
            }
            val matchesCondition = filterState.selectedCondition == null || item.parsedCondition == filterState.selectedCondition
            val matchesGov = filterState.selectedGovernorateId == null || item.governorate == filterState.selectedGovernorateId
            val matchesDealType = filterState.selectedRealEstateDealType == null ||
                item.parsedRealEstateDealType == filterState.selectedRealEstateDealType
            val matchesPropType = filterState.selectedPropertyType == null ||
                item.parsedPropertyType == filterState.selectedPropertyType
            matchesQ && matchesCat && matchesMode && matchesCondition && matchesGov && matchesDealType && matchesPropType
        }
        when (filterState.sortBy) {
            ListingSortOption.NEWEST -> base.sortedByDescending { it.createdAt?.seconds ?: 0L }
            ListingSortOption.NEAREST -> base.sortedWith(
                compareByDescending<com.example.data.Listing> { it.governorate == userGovernorate }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
            )
            ListingSortOption.VALUE_LOW_HIGH -> base.sortedBy {
                if (it.approximateValueEgp <= 0.0) Double.MAX_VALUE else it.approximateValueEgp
            }
            ListingSortOption.VALUE_HIGH_LOW -> base.sortedByDescending { it.approximateValueEgp }
        }
    }
    val gridRows = remember(filtered) { filtered.chunked(2) }

    if (showGovDialog) {
        GovernoratePickerDialog(
            currentGovernorateId = filterState.selectedGovernorateId,
            isArabic = isArabic,
            allowAllEgypt = true,
            onSelect = { govId, _ ->
                viewModel.updateFilter { it.copy(selectedGovernorateId = govId) }
            },
            onDismiss = { showGovDialog = false }
        )
    }

    if (showAddNeedDialog) {
        var needTitle by remember { mutableStateOf("") }
        var needDesc by remember { mutableStateOf("") }
        var needCat by remember { mutableStateOf("clothes") }
        AlertDialog(
            onDismissRequest = { showAddNeedDialog = false },
            title = {
                Text(
                    text = if (isArabic) "نشر طلب احتياج مجتمعي" else "Post a Community Need",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) {
                            "سيظهر طلبك لمتبرّعي «خيرك لغيرك» في محافظتك ليساعدوك مجاناً."
                        } else {
                            "Your request will be visible to Khairak Lighairak donors in your governorate."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = needTitle,
                        onValueChange = { needTitle = it },
                        label = { Text(if (isArabic) "ماذا تحتاج؟ (مثال: كتب ثانوية أو ملابس أطفال)" else "What do you need?") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("need_request_title_input")
                    )
                    OutlinedTextField(
                        value = needDesc,
                        onValueChange = { needDesc = it },
                        label = { Text(if (isArabic) "تفاصيل إضافية (اختياري)" else "Extra details (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("need_request_desc_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MarketplaceCategories.activeCategories.take(7), key = { it.id }) { cat ->
                            FilterChip(
                                selected = needCat == cat.id,
                                onClick = { needCat = cat.id },
                                label = { Text(cat.label(isArabic), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createDonationNeedRequest(
                            title = needTitle,
                            description = needDesc,
                            category = needCat,
                            governorateId = filterState.selectedGovernorateId ?: userGovernorate,
                            onSuccess = { showAddNeedDialog = false }
                        )
                    },
                    enabled = needTitle.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                    modifier = Modifier.testTag("need_request_submit_button")
                ) {
                    Text(if (isArabic) "نشر الطلب" else "Publish Request", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNeedDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }

    val isDonationMode = filterState.selectedMode == ListingMode.FREE_DONATION && !filterState.purchaseEligibleOnly

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("marketplace_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isDonationMode) {
                if (isArabic) "خيرك لغيرك" else "Khairak Lighairak"
            } else {
                if (isArabic) "سوق بدّلها" else "Baddelha Marketplace"
            },
            onBack = onBack,
            accentCapColor = if (isDonationMode) DonationAccent else BaddelhaHeaderStart
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshMarketplace() },
            modifier = Modifier.weight(1f)
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isDonationMode) {
                item {
                    BotanicalDonationHeroCard(
                        isArabic = isArabic,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // 2-Tab Segmented Pill Toggle: "كل التبرّعات" | "طلبات الإحتياج" (Screen 5)
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = { donationSubTab = 0 },
                                shape = RoundedCornerShape(50),
                                color = if (donationSubTab == 0) BaddelhaPrimary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("donations_tab_all")
                            ) {
                                Text(
                                    text = if (isArabic) "كل التبرّعات" else "All Donations",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (donationSubTab == 0) BaddelhaWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                            Surface(
                                onClick = { donationSubTab = 1 },
                                shape = RoundedCornerShape(50),
                                color = if (donationSubTab == 1) BaddelhaPrimary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("donations_tab_needs")
                            ) {
                                Text(
                                    text = if (isArabic) "طلبات الإحتياج" else "Need Requests",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (donationSubTab == 1) BaddelhaWhite else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = filterState.searchQuery,
                        onValueChange = { q -> viewModel.updateFilter { it.copy(searchQuery = q) } },
                        placeholder = { Text(if (isArabic) "ابحث في السوق..." else "Search marketplace...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("marketplace_search_input")
                    )
                    OutlinedButton(
                        onClick = { showGovDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("marketplace_gov_button")
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = filterState.selectedGovernorateId?.let { EgyptLocations.findById(it).label(isArabic) }
                                ?: if (isArabic) "المحافظة" else "Gov",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Mode filter chips (synced with Home quick actions!)
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = filterState.selectedMode == null && !filterState.purchaseEligibleOnly,
                            onClick = {
                                viewModel.updateFilter {
                                    it.copy(selectedMode = null, purchaseEligibleOnly = false, donationOnlyFilter = false)
                                }
                            },
                            label = { Text(if (isArabic) "الكل" else "All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BaddelhaPrimary,
                                selectedLabelColor = BaddelhaWhite
                            ),
                            modifier = Modifier.testTag("mode_filter_all")
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.purchaseEligibleOnly,
                            onClick = {
                                viewModel.updateFilter {
                                    val next = !it.purchaseEligibleOnly
                                    it.copy(
                                        purchaseEligibleOnly = next,
                                        selectedMode = if (next) null else it.selectedMode,
                                        donationOnlyFilter = false
                                    )
                                }
                            },
                            leadingIcon = { Icon(Icons.Rounded.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (isArabic) "يقبل عرض سعر" else "Accepts Offers") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BaddelhaSecondary,
                                selectedLabelColor = BaddelhaWhite,
                                selectedLeadingIconColor = BaddelhaAccent
                            ),
                            modifier = Modifier.testTag("mode_filter_purchase_eligible")
                        )
                    }
                    items(ListingMode.entries, key = { it.name }) { mode ->
                        val active = filterState.selectedMode == mode && !filterState.purchaseEligibleOnly
                        FilterChip(
                            selected = active,
                            onClick = {
                                viewModel.updateFilter {
                                    it.copy(
                                        selectedMode = if (active) null else mode,
                                        purchaseEligibleOnly = false,
                                        donationOnlyFilter = !active && mode == ListingMode.FREE_DONATION
                                    )
                                }
                            },
                            label = { Text(mode.label(isArabic)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (mode == ListingMode.FREE_DONATION) DonationAccent else BaddelhaPrimary,
                                selectedLabelColor = BaddelhaWhite
                            ),
                            modifier = Modifier.testTag("mode_filter_${mode.name}")
                        )
                    }
                }
            }

            // Dynamic Category Strip (honors Admin feature flags!)
            item {
                CategoryStrip(
                    selectedCategoryId = filterState.selectedCategoryId,
                    isArabic = isArabic,
                    featureFlags = featureFlags,
                    onSelectCategory = { cat ->
                        viewModel.updateFilter {
                            it.copy(
                                selectedCategoryId = cat,
                                selectedRealEstateDealType = if (cat == "real_estate") it.selectedRealEstateDealType else null,
                                selectedPropertyType = if (cat == "real_estate") it.selectedPropertyType else null
                            )
                        }
                    }
                )
            }

            // Dedicated Real Estate Filter Row (Sale / Monthly Rent / Yearly Rent / Swap + Property Types)
            if (filterState.selectedCategoryId == "real_estate") {
                item(key = "real_estate_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = filterState.selectedRealEstateDealType == null,
                                    onClick = { viewModel.updateFilter { it.copy(selectedRealEstateDealType = null) } },
                                    label = { Text(if (isArabic) "كل العقارات" else "All Deals", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BaddelhaPrimary,
                                        selectedLabelColor = BaddelhaWhite
                                    ),
                                    modifier = Modifier.testTag("re_filter_deal_all")
                                )
                            }
                            items(RealEstateDealType.entries, key = { "re_deal_${it.name}" }) { deal ->
                                val selected = filterState.selectedRealEstateDealType == deal
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        viewModel.updateFilter {
                                            it.copy(selectedRealEstateDealType = if (selected) null else deal)
                                        }
                                    },
                                    label = { Text(deal.shortBadge(isArabic), style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BaddelhaPrimary,
                                        selectedLabelColor = BaddelhaWhite
                                    ),
                                    modifier = Modifier.testTag("re_filter_deal_${deal.name}")
                                )
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(RealEstatePropertyType.entries, key = { "re_prop_${it.name}" }) { prop ->
                                val selected = filterState.selectedPropertyType == prop
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        viewModel.updateFilter {
                                            it.copy(selectedPropertyType = if (selected) null else prop)
                                        }
                                    },
                                    label = { Text(prop.label(isArabic), style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BaddelhaAccent,
                                        selectedLabelColor = BaddelhaOnAccentSolid
                                    ),
                                    modifier = Modifier.testTag("re_filter_prop_${prop.name}")
                                )
                            }
                        }
                    }
                }
            }

            // Condition & Sort Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ListingSortOption.entries, key = { "sort_${it.name}" }) { opt ->
                        val selected = filterState.sortBy == opt
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.updateFilter { it.copy(sortBy = opt) } },
                            leadingIcon = if (selected) {
                                { Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(15.dp)) }
                            } else null,
                            label = { Text(opt.label(isArabic), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BaddelhaAccent,
                                selectedLabelColor = BaddelhaOnAccentSolid,
                                selectedLeadingIconColor = BaddelhaOnAccentSolid
                            ),
                            modifier = Modifier.testTag("sort_chip_${opt.name}")
                        )
                    }
                    items(ItemCondition.entries, key = { "cond_${it.name}" }) { cond ->
                        val active = filterState.selectedCondition == cond
                        FilterChip(
                            selected = active,
                            onClick = {
                                viewModel.updateFilter { it.copy(selectedCondition = if (active) null else cond) }
                            },
                            label = { Text(cond.label(isArabic), style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BaddelhaPrimary,
                                selectedLabelColor = BaddelhaWhite
                            ),
                            modifier = Modifier.testTag("condition_filter_${cond.name}")
                        )
                    }
                }
            }

            // Save Search Alert CTA when any filter is active
            val hasAlertCriteria = filterState.searchQuery.isNotBlank() ||
                filterState.selectedCategoryId != null ||
                filterState.selectedGovernorateId != null
            if (hasAlertCriteria) {
                item {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveSearchAlert(
                                query = filterState.searchQuery,
                                category = filterState.selectedCategoryId.orEmpty(),
                                governorate = filterState.selectedGovernorateId.orEmpty(),
                                mode = filterState.selectedMode?.name
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BaddelhaPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("marketplace_save_search_alert_button")
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isArabic) " احفظ تنبيه لهذا البحث (سنخبرك فور نشر إعلان مطابق)" else " Save Alert for This Search",
                            style = MaterialTheme.typography.labelLarge,
                            color = BaddelhaPrimary
                        )
                    }
                }
            }

            if (isDonationMode && donationSubTab == 1) {
                item {
                    OutlinedButton(
                        onClick = { showAddNeedDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, DonationAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("add_community_need_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = DonationAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isArabic) "أضف طلب احتياج جديد للمجتمع" else "Post a Community Need Request",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = DonationAccent
                        )
                    }
                }

                if (needRequests.isEmpty()) {
                    item {
                        BaddelhaEmptyState(
                            title = if (isArabic) "لا توجد طلبات احتياج حالياً" else "No community need requests yet",
                            subtitle = if (isArabic) {
                                "انشر طلب احتياج ليراه المتبرّعون في محافظتك، أو تصفح كل التبرّعات المجانية المتاحة الآن."
                            } else {
                                "Post a need request so local donors can help, or browse all free donations available now."
                            },
                            icon = Icons.Rounded.VolunteerActivism,
                            actionLabel = if (isArabic) "أضف طلب احتياج" else "Post a Need",
                            onAction = { showAddNeedDialog = true },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    items(needRequests, key = { "need_${it.id}" }) { req ->
                        val isMine = req.requesterId == viewModel.currentUserId
                        val cat = MarketplaceCategories.findById(req.category)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, DonationAccent.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("community_need_card_${req.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.VolunteerActivism,
                                        contentDescription = null,
                                        tint = DonationAccent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${req.requesterName} • ${cat.label(isArabic)} • ${EgyptLocations.findById(req.governorate).label(isArabic)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (req.description.isNotBlank()) {
                                    Text(
                                        text = req.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (isMine) {
                                        OutlinedButton(
                                            onClick = { viewModel.markDonationNeedFulfilled(req.id) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("fulfill_need_${req.id}")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isArabic) "تم التوفير" else "Mark Fulfilled",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                viewModel.startOrOpenNeedChat(req) { chatId ->
                                                    onOpenChat(chatId)
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = BaddelhaPrimary,
                                                contentColor = BaddelhaWhite
                                            ),
                                            modifier = Modifier.testTag("help_need_${req.id}")
                                        ) {
                                            Icon(Icons.Rounded.VolunteerActivism, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (isArabic) "تواصل للتبرّع" else "Chat to Donate",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    BaddelhaEmptyState(
                        title = if (isArabic) "لا توجد نتائج مطابقة" else "No matching listings",
                        subtitle = if (isArabic) "جرّب تعديل الفلاتر أو أضف إعلانك الخاص الآن." else "Try clearing filters or publish your own item now.",
                        actionLabel = if (isArabic) "أضف إعلاناً" else "Post Listing",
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

                if (hasMoreListings && allListings.size >= 20) {
                    item {
                        OutlinedButton(
                            onClick = { viewModel.loadMoreListings() },
                            enabled = !isLoadingMore,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("marketplace_load_more_button")
                        ) {
                            if (isLoadingMore) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text(if (isArabic) "تحميل المزيد" else "Load More")
                            }
                        }
                    }
                }
            }
        }
        }

        // Sticky Bottom Emerald CTA Button in Donations Mode (Screen 5)
        if (isDonationMode) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Button(
                        onClick = onOpenDonateListing,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BaddelhaPrimary,
                            contentColor = BaddelhaWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("donations_bottom_cta_button")
                    ) {
                        Icon(Icons.Rounded.VolunteerActivism, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) "تبرّع بحاجة عندك" else "Donate Something You Have",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
