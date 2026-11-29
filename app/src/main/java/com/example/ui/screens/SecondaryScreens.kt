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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EgyptLocations
import com.example.data.FeatureFlags
import com.example.data.Listing
import com.example.data.ListingMode
import com.example.data.ListingStatus
import com.example.data.MarketplaceCategories
import com.example.security.EgyptianPhoneValidator
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.BaddelhaEmptyState
import com.example.ui.components.BaddelhaTopAppBar
import com.example.ui.components.CategoryStrip
import com.example.ui.components.GovernoratePickerDialog
import com.example.ui.components.ListingCard
import com.example.ui.components.ModePill
import com.example.ui.components.formatEgp
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaSecondary
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess

@Composable
fun MyListingsScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onOpenAdd: () -> Unit,
    onEditListing: (String) -> Unit = {}
) {
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val favIds = (favoritesState as? UiState.Success)?.data?.map { it.listingId }?.toSet().orEmpty()
    var removeListingTarget by remember { mutableStateOf<Listing?>(null) }

    removeListingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeListingTarget = null },
            title = { Text(if (isArabic) "تأكيد حذف الإعلان" else "Confirm Listing Removal") },
            text = {
                Text(
                    if (isArabic) "هل أنت متأكد من حذف إعلان «${target.title}»؟ لا يمكن التراجع عن هذا الإجراء."
                    else "Are you sure you want to remove \"${target.title}\"? This action cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeListing(target.id)
                        removeListingTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    modifier = Modifier.testTag("confirm_remove_my_listing_button")
                ) {
                    Text(if (isArabic) "حذف" else "Remove", color = BaddelhaWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeListingTarget = null }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("my_listings_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isArabic) "إعلاناتي" else "My Listings",
            onBack = onBack
        )
        val itemsList = (myListingsState as? UiState.Success)?.data.orEmpty()
        if (itemsList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                BaddelhaEmptyState(
                    title = if (isArabic) "لم تنشر أي إعلانات بعد" else "You haven't posted any listings",
                    subtitle = if (isArabic) "أضف أول إعلان للتبديل أو عرض سعر شراء أو التبرّع." else "Post your first item for barter, purchase offers, or free donation.",
                    actionLabel = if (isArabic) "إضافة إعلان" else "Add Listing",
                    onAction = onOpenAdd
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(itemsList, key = { it.id }) { listing ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ListingCard(
                            listing = listing,
                            isArabic = isArabic,
                            isFavorite = listing.id in favIds,
                            onFavoriteClick = { viewModel.toggleFavorite(listing, listing.id in favIds) },
                            onClick = { onOpenListing(listing.id) }
                        )
                        if (listing.parsedStatus == ListingStatus.ACTIVE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onEditListing(listing.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("my_listing_edit_${listing.id}")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isArabic) "تعديل" else "Edit")
                                }
                                OutlinedButton(
                                    onClick = { removeListingTarget = listing },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, StatusDanger),
                                    modifier = Modifier.testTag("my_listing_remove_${listing.id}")
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isArabic) "حذف" else "Remove", color = StatusDanger)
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
fun FavoritesScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit
) {
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("favorites_screen")
    ) {
        BaddelhaTopAppBar(title = if (isArabic) "المفضلة" else "Favorites", onBack = onBack)
        val itemsList = (favoritesState as? UiState.Success)?.data.orEmpty()
        if (itemsList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                BaddelhaEmptyState(
                    icon = Icons.Rounded.Favorite,
                    title = if (isArabic) "قائمة المفضلة فارغة" else "No favorites yet",
                    subtitle = if (isArabic) "اضغط على أيقونة القلب لحفظ الإعلانات التي تهمك." else "Tap the heart icon on listings to save them here."
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(itemsList, key = { it.id }) { fav ->
                    val gov = EgyptLocations.findById(fav.governorate)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenListing(fav.listingId) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(fav.listingTitle, style = MaterialTheme.typography.titleMedium)
                                Text(gov.label(isArabic), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            ModePill(ListingMode.fromRaw(fav.listingMode), isArabic)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WishlistScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val wishlistState by viewModel.wishlistState.collectAsStateWithLifecycle()
    val savedSearchesState by viewModel.savedSearchesState.collectAsStateWithLifecycle()
    val defaultGov by viewModel.selectedGovernorate.collectAsStateWithLifecycle()
    val featureFlagsState by viewModel.featureFlagsState.collectAsStateWithLifecycle()
    val featureFlags = (featureFlagsState as? UiState.Success)?.data ?: FeatureFlags()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BaddelhaTopAppBar(
                title = if (isArabic) "قائمة الاحتياجات والتنبيهات" else "Wishlist & Saved Alerts",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = BaddelhaPrimary,
                contentColor = BaddelhaWhite,
                modifier = Modifier.testTag("add_wishlist_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add wish")
            }
        }
    ) { innerPadding ->
        val wishes = (wishlistState as? UiState.Success)?.data.orEmpty()
        val savedSearches = (savedSearchesState as? UiState.Success)?.data.orEmpty()
        if (wishes.isEmpty() && savedSearches.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                BaddelhaEmptyState(
                    icon = Icons.Rounded.Bookmark,
                    title = if (isArabic) "أضف ما تبحث عنه" else "Add items you need",
                    subtitle = if (isArabic) "تساعد قائمة رغباتك وتنبيهات البحث المحفوظة محرك التطابق الذكي على إشعارك فور توفر إعلان مناسب." else "Your wishlist and saved search alerts power smart barter recommendations and instant alerts.",
                    actionLabel = if (isArabic) "إضافة احتياج" else "Add Wish",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (savedSearches.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isArabic) "تنبيهات البحث المحفوظة (${savedSearches.size})" else "Saved Search Alerts (${savedSearches.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    items(savedSearches, key = { "alert_${it.id}" }) { alert ->
                        val catLabel = alert.category.takeIf { it.isNotBlank() }?.let { MarketplaceCategories.findById(it).label(isArabic) }
                            ?: if (isArabic) "كل الأقسام" else "All Categories"
                        val govLabel = alert.governorate.takeIf { it.isNotBlank() }?.let { EgyptLocations.findById(it).label(isArabic) }
                            ?: if (isArabic) "كل المحافظات" else "All Egypt"
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("saved_search_card_${alert.id}"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = BaddelhaPrimaryContainer.copy(alpha = 0.35f)),
                            border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = alert.query.ifBlank { catLabel },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$catLabel · $govLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteSavedSearch(alert.id) },
                                    modifier = Modifier.testTag("delete_saved_search_${alert.id}")
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete alert", tint = StatusDanger)
                                }
                            }
                        }
                    }
                }

                if (wishes.isNotEmpty()) {
                    item {
                        Text(
                            text = if (isArabic) "قائمة الاحتياجات (${wishes.size})" else "Wishlist Items (${wishes.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    items(wishes, key = { it.id }) { wish ->
                        val cat = MarketplaceCategories.findById(wish.category)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(wish.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${cat.label(isArabic)} · ${EgyptLocations.findById(wish.governorate).label(isArabic)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    wish.estimatedBudgetEgp?.takeIf { it > 0.0 }?.let { budget ->
                                        Text(
                                            text = (if (isArabic) "الميزانية التقريبية: " else "Budget: ") + formatEgp(budget, isArabic),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BaddelhaPrimary
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.deleteWishItem(wish.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = StatusDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var selectedCategory by remember { mutableStateOf("mobile_phones") }
        var selectedGov by remember(defaultGov) { mutableStateOf(defaultGov) }
        var budgetText by remember { mutableStateOf("") }
        var wantsDonation by remember { mutableStateOf(false) }
        var showGovPicker by remember { mutableStateOf(false) }

        if (showGovPicker) {
            GovernoratePickerDialog(
                currentGovernorateId = selectedGov,
                isArabic = isArabic,
                allowAllEgypt = false,
                onSelect = { govId, _ -> if (govId != null) selectedGov = govId },
                onDismiss = { showGovPicker = false }
            )
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isArabic) "إضافة عنصر لقائمة الاحتياجات" else "Add Wishlist Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isArabic) "اسم الغرض المطلوب *" else "Desired item *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (isArabic) "القسم:" else "Category:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    CategoryStrip(
                        selectedCategoryId = selectedCategory,
                        isArabic = isArabic,
                        featureFlags = featureFlags,
                        includeAllChip = false,
                        onSelectCategory = { if (it != null) selectedCategory = it }
                    )
                    OutlinedButton(
                        onClick = { showGovPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(EgyptLocations.findById(selectedGov).label(isArabic))
                    }
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = EgyptianPhoneValidator.normalizeDigits(it).filter { ch -> ch.isDigit() } },
                        label = { Text(if (isArabic) "الميزانية التقديرية بالجنيه (اختياري)" else "Estimated Budget EGP (Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = wantsDonation, onCheckedChange = { wantsDonation = it })
                        Text(if (isArabic) "مناسب أيضاً كتبرّع (خيرك لغيرك)" else "Also interested in free donations")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.trim().length >= 2) {
                            viewModel.addWishItem(
                                title = title,
                                categoryId = selectedCategory,
                                governorateId = selectedGov,
                                budget = budgetText.toDoubleOrNull(),
                                notes = "",
                                wantsDonation = wantsDonation
                            )
                            showAddDialog = false
                        }
                    },
                    enabled = title.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "إضافة" else "Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}

@Composable
fun NotificationsScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit = {},
    onOpenExchanges: () -> Unit = {},
    onOpenListing: (String) -> Unit = {}
) {
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("notifications_screen")
    ) {
        BaddelhaCurvedTopBar(title = if (isArabic) "الإشعارات" else "Notifications", onBack = onBack)
        val list = (notificationsState as? UiState.Success)?.data.orEmpty()
        if (list.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                BaddelhaEmptyState(
                    icon = Icons.Rounded.Notifications,
                    title = if (isArabic) "لا توجد إشعارات جديدة" else "No notifications yet",
                    subtitle = if (isArabic) "ستصلك هنا تنبيهات العروض والمحادثات وتأكيدات التسليم فورياً." else "Real-time alerts for offers, messages, and handovers appear here."
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list, key = { it.id }) { notif ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!notif.read) viewModel.markNotificationRead(notif.id)
                                when (notif.type.uppercase()) {
                                    "NEW_MESSAGE" -> if (notif.refId.isNotBlank()) onOpenChat(notif.refId)
                                    "OFFER_RECEIVED",
                                    "OFFER_ACCEPTED",
                                    "OFFER_REJECTED",
                                    "OFFER_COUNTERED",
                                    "COUNTEROFFER",
                                    "DONATION_REQUEST",
                                    "HANDOVER_CONFIRMED",
                                    "RESERVATION_RELEASED" -> onOpenExchanges()
                                    "LISTING" -> if (notif.refId.isNotBlank()) onOpenListing(notif.refId)
                                }
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.read) MaterialTheme.colorScheme.surface else BaddelhaPrimaryContainer.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isArabic) notif.titleAr else notif.titleEn,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(if (isArabic) notif.bodyAr else notif.bodyEn, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SafetyCenterScreen(
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val tips = if (isArabic) {
        listOf(
            "لا تكشف عنوان منزلك الدقيق — استخدم المحافظة والمنطقة فقط.",
            "قم بالمعاينة والتسليم في مكان عام ومضاء جيداً (مول، محطة مترو، مقهى عام).",
            "استخدم كود التسليم المكون من 4 أرقام أو رمز QR داخل التطبيق عند الاستلام.",
            "لا توجد مدفوعات إلكترونية في النسخة الأولى — لا تحوّل أي عربون مسبقاً.",
            "قسم خيرك لغيرك مجاني 100% — أبلغ فوراً عن أي شخص يطلب مقابلاً مالياً على تبرّع.",
            "استخدم نظام الحجز داخل التطبيق لحماية نفسك من الحجز المزدوج والنزاعات."
        )
    } else {
        listOf(
            "Never share your exact home address — only governorate and district are displayed.",
            "Always inspect items and complete handovers in well-lit public places.",
            "Use the in-app 4-digit handover PIN or QR code upon physical meetup.",
            "No electronic payments in v1 — never send advance deposits or transfers.",
            "Khairak Lighairak donations are 100% free — report anyone asking for payment.",
            "Use Baddelha's atomic reservation flow to prevent double-booking disputes."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("safety_center_screen")
    ) {
        BaddelhaTopAppBar(title = if (isArabic) "إرشادات التبادل الآمن" else "Safety Tips", onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tips, key = { it }) { tip ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = BaddelhaPrimary)
                        Text(tip, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDashboardScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    val flagsState by viewModel.featureFlagsState.collectAsStateWithLifecycle()
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
    val listingsState by viewModel.listingsState.collectAsStateWithLifecycle()
    val profilesState by viewModel.allProfilesState.collectAsStateWithLifecycle()

    val flags = (flagsState as? UiState.Success)?.data ?: FeatureFlags()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val listings = (listingsState as? UiState.Success)?.data.orEmpty()
    val profiles = (profilesState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 Overview, 1 Listings, 2 Users, 3 Reports

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("admin_dashboard_screen")
    ) {
        BaddelhaTopAppBar(
            title = if (isArabic) "لوحة إدارة بدّلها" else "Baddelha Admin",
            onBack = onBack,
            containerColor = BaddelhaSecondary
        )

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(if (isArabic) "نظرة عامة" else "Overview") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(if (isArabic) "الإعلانات (${listings.size})" else "Listings (${listings.size})") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(if (isArabic) "المستخدمون (${profiles.size})" else "Users (${profiles.size})") }
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text(if (isArabic) "البلاغات (${reports.count { it.status == "OPEN" }})" else "Reports (${reports.count { it.status == "OPEN" }})") }
            )
        }

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (selectedTab) {
                0 -> {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${listings.size}", style = MaterialTheme.typography.titleLarge, color = BaddelhaPrimary)
                                    Text(if (isArabic) "الإعلانات" else "Listings", style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${profiles.size}", style = MaterialTheme.typography.titleLarge, color = BaddelhaPrimary)
                                    Text(if (isArabic) "المستخدمون" else "Users", style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${reports.count { it.status == "OPEN" }}", style = MaterialTheme.typography.titleLarge, color = StatusDanger)
                                    Text(if (isArabic) "بلاغات مفتوحة" else "Open Reports", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (isArabic) "إعدادات الوحدات والمزايا (Feature Flags)" else "Controlled Feature Flags",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                FlagSwitchRow(
                                    label = if (isArabic) "تفعيل قسم السيارات" else "Enable Cars Module",
                                    checked = flags.carsEnabled,
                                    onChange = { viewModel.adminToggleFeatureFlags(flags.copy(carsEnabled = it)) }
                                )
                                FlagSwitchRow(
                                    label = if (isArabic) "تفعيل قسم الشقق والعقارات" else "Enable Real Estate Module",
                                    checked = flags.realEstateEnabled,
                                    onChange = { viewModel.adminToggleFeatureFlags(flags.copy(realEstateEnabled = it)) }
                                )
                                FlagSwitchRow(
                                    label = if (isArabic) "التبادل متعدد الأطراف (مستقبلي)" else "Multi-Party Barter (Controlled)",
                                    checked = flags.multiPartyExchangeEnabled,
                                    onChange = { viewModel.adminToggleFeatureFlags(flags.copy(multiPartyExchangeEnabled = it)) }
                                )
                                FlagSwitchRow(
                                    label = if (isArabic) "المساعد الذكي (Gemini AI)" else "Gemini AI Assistant",
                                    checked = flags.aiAssistantEnabled,
                                    onChange = { viewModel.adminToggleFeatureFlags(flags.copy(aiAssistantEnabled = it)) }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    items(listings, key = { it.id }) { listing ->
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(listing.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${listing.ownerName} · ${listing.parsedStatus.label(isArabic)} · ${listing.moderationStatus}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { viewModel.adminModerateListing(listing.id, "APPROVED", "ACTIVE") },
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                                    ) { Text(if (isArabic) "اعتماد" else "Approve") }
                                    OutlinedButton(
                                        onClick = { viewModel.adminModerateListing(listing.id, "REMOVED", "REMOVED") },
                                        border = BorderStroke(1.dp, StatusDanger)
                                    ) { Text(if (isArabic) "إزالة الإعلان" else "Remove", color = StatusDanger) }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    items(profiles, key = { it.userId }) { user ->
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                        if (user.verified) {
                                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = "${EgyptLocations.findById(user.governorate).label(isArabic)} · ${user.completedTrades} تبادل",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { viewModel.adminToggleUserVerified(user.userId, !user.verified) }
                                ) {
                                    Text(
                                        if (user.verified) (if (isArabic) "إلغاء التوثيق" else "Unverify")
                                        else (if (isArabic) "توثيق ✓" else "Verify ✓")
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    if (reports.isEmpty()) {
                        item {
                            BaddelhaEmptyState(
                                title = if (isArabic) "لا توجد بلاغات حالياً" else "No reports",
                                subtitle = if (isArabic) "سوق بدّلها آمن حالياً." else "No active safety reports."
                            )
                        }
                    } else {
                        items(reports, key = { it.id }) { rep ->
                            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${rep.targetType} · ${rep.reason} (${rep.status})", style = MaterialTheme.typography.titleSmall)
                                    Text(rep.details, style = MaterialTheme.typography.bodySmall)
                                    if (rep.status == "OPEN") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { viewModel.adminResolveReport(rep.id, "RESOLVED", "Reviewed by admin") },
                                                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                                            ) { Text(if (isArabic) "حل البلاغ" else "Resolve") }
                                            OutlinedButton(onClick = { viewModel.adminResolveReport(rep.id, "DISMISSED", "Dismissed") }) {
                                                Text(if (isArabic) "رفض" else "Dismiss")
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
    }
}

@Composable
private fun FlagSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
