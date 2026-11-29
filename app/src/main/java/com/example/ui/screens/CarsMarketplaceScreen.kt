package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.EgyptLocations
import com.example.data.EgyptianVehicleCatalog
import com.example.data.ItemCondition
import com.example.data.Listing
import com.example.data.ListingMode
import com.example.data.ListingStatus
import com.example.data.VehicleFilterState
import com.example.data.VehicleFuelType
import com.example.data.VehicleSortOption
import com.example.data.VehicleSubcategory
import com.example.data.VehicleTransmission
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.EgyptLocationPickerDialog
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaHeaderEnd
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CarsMarketplaceScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    carsEnabled: Boolean = true,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onAddVehicleListing: () -> Unit
) {
    val listingsState by viewModel.listingsState.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val myProfile = (myProfileState as? UiState.Success)?.data

    var filter by remember { mutableStateOf(VehicleFilterState()) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var locationLabel by remember { mutableStateOf("") }

    val allCarListings = remember(listingsState, filter, myProfile?.governorate, myProfile?.cityId) {
        val raw = (listingsState as? UiState.Success)?.data.orEmpty()
            .filter { it.category == "cars" && it.parsedStatus == ListingStatus.ACTIVE && it.moderationStatus == "APPROVED" }
            .filter { filter.matches(it, myProfile?.governorate) }
        filter.applySort(raw, myProfile?.governorate, myProfile?.cityId)
    }

    Scaffold(
        floatingActionButton = {
            if (carsEnabled) {
                FloatingActionButton(
                    onClick = onAddVehicleListing,
                    containerColor = BaddelhaPrimary,
                    contentColor = BaddelhaWhite,
                    modifier = Modifier.testTag("cars_add_vehicle_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = if (isArabic) "إضافة سيارة" else "Add Vehicle")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Gradient Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(BaddelhaHeaderStart, BaddelhaHeaderEnd)))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = if (isArabic) "رجوع" else "Back",
                                    tint = BaddelhaWhite
                                )
                            }
                            Column {
                                Text(
                                    text = if (isArabic) "السيارات والمركبات" else "Cars & Vehicles",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = BaddelhaWhite,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isArabic) "بدل · بيع · عروض شراء مباشرة في كل مصر" else "Barter · Sale · Purchase Offers across Egypt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BaddelhaWhite.copy(alpha = 0.88f)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BaddelhaWhite.copy(alpha = 0.18f),
                            modifier = Modifier
                                .clickable { showFilterDialog = true }
                                .testTag("cars_open_filters_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.FilterList, contentDescription = null, tint = BaddelhaWhite, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (isArabic) "تصفية" else "Filters",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BaddelhaWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Search & Location bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = filter.modelQuery,
                            onValueChange = { filter = filter.copy(modelQuery = it) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cars_search_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = {
                                Text(
                                    if (isArabic) "ابحث بالموديل أو الماركة..." else "Search brand or model...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BaddelhaWhite,
                                unfocusedContainerColor = BaddelhaWhite
                            )
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BaddelhaWhite,
                            modifier = Modifier
                                .height(54.dp)
                                .clickable { showLocationDialog = true }
                                .testTag("cars_location_filter_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = locationLabel.ifBlank { if (isArabic) "كل مصر" else "All Egypt" },
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (!carsEnabled) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isArabic) "قسم السيارات والمركبات متوقف مؤقتاً من الإدارة" else "Cars & Vehicles section is currently disabled by Admin",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                return@Column
            }

            // Subcategory Chips (7 vehicle categories)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter.subcategory == null,
                    onClick = { filter = filter.copy(subcategory = null) },
                    label = { Text(if (isArabic) "الكل" else "All") }
                )
                VehicleSubcategory.entries.forEach { sub ->
                    FilterChip(
                        selected = filter.subcategory == sub,
                        onClick = { filter = filter.copy(subcategory = if (filter.subcategory == sub) null else sub) },
                        label = { Text(sub.label(isArabic)) }
                    )
                }
            }

            // Sort Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VehicleSortOption.entries.forEach { opt ->
                    FilterChip(
                        selected = filter.sortBy == opt,
                        onClick = { filter = filter.copy(sortBy = opt) },
                        label = { Text(opt.label(isArabic)) }
                    )
                }
            }

            // Legal Notice Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BaddelhaAccentContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Gavel, contentDescription = null, tint = BaddelhaOnAccent, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (isArabic) {
                            "تنبيه قانوني: تأكيد التسليم داخل بدّلها لا يُعد نقل ملكية قانوني للسيارة؛ يجب إتمام الفحص الفني والعقد الرسمي ونقل الرخصة بالشهر العقاري والمرور."
                        } else {
                            "Legal Notice: In-app handover does not transfer legal vehicle ownership. Always complete inspection and official traffic/notary transfer."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = BaddelhaOnAccent
                    )
                }
            }

            if (allCarListings.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = BaddelhaPrimary.copy(alpha = 0.6f),
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = if (isArabic) "لا توجد مركبات مطابقة حالياً" else "No matching vehicles yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = onAddVehicleListing,
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                        ) {
                            Text(if (isArabic) "أضف إعلان سيارتك الآن" else "Post Your Vehicle Now")
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(allCarListings, key = { it.id }) { listing ->
                        VehicleListingCard(
                            listing = listing,
                            isArabic = isArabic,
                            onClick = { onOpenListing(listing.id) }
                        )
                    }
                }
            }
        }
    }

    if (showLocationDialog) {
        EgyptLocationPickerDialog(
            isArabic = isArabic,
            initialGovernorateId = filter.governorateId,
            initialCityId = filter.cityId,
            allowSelectGovernorateOnly = true,
            onDismiss = { showLocationDialog = false },
            onSelected = { sel ->
                filter = filter.copy(governorateId = sel.governorateId, cityId = sel.cityId)
                locationLabel = sel.displayDistrict(isArabic)
                showLocationDialog = false
            }
        )
    }

    if (showFilterDialog) {
        VehicleAdvancedFiltersDialog(
            initial = filter,
            isArabic = isArabic,
            onDismiss = { showFilterDialog = false },
            onReset = {
                filter = VehicleFilterState()
                locationLabel = ""
                showFilterDialog = false
            },
            onApply = { updated ->
                filter = updated
                showFilterDialog = false
            }
        )
    }
}

@Composable
private fun VehicleListingCard(
    listing: Listing,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale.US) }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("vehicle_card_${listing.id}")
    ) {
        Column {
            if (listing.photoUrls.isNotEmpty()) {
                AsyncImage(
                    model = listing.photoUrls.first(),
                    contentDescription = listing.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                )
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BaddelhaPrimaryContainer
                    ) {
                        Text(
                            text = listing.parsedMode.label(isArabic),
                            style = MaterialTheme.typography.labelSmall,
                            color = BaddelhaPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (listing.featured) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BaddelhaAccent
                        ) {
                            Text(
                                text = if (isArabic) "مميز" else "Featured",
                                style = MaterialTheme.typography.labelSmall,
                                color = BaddelhaWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Text(
                    text = listing.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val specs = buildList {
                    listing.vehicleBrand?.let { add(it) }
                    listing.vehicleModel?.let { add(it) }
                    listing.vehicleYear?.let { add(it.toString()) }
                    listing.vehicleMileageKm?.let { add("${formatter.format(it)} ${if (isArabic) "كم" else "km"}") }
                    listing.parsedVehicleTransmission?.let { add(it.label(isArabic)) }
                    listing.parsedVehicleFuelType?.let { add(it.label(isArabic)) }
                }
                if (specs.isNotEmpty()) {
                    Text(
                        text = specs.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (listing.parsedMode == ListingMode.FREE_DONATION) {
                            if (isArabic) "تبرع مجاني" else "Free Donation"
                        } else {
                            "${formatter.format(listing.approximateValueEgp.toLong())} ${if (isArabic) "ج.م" else "EGP"}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = BaddelhaPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = EgyptLocations.formatListingLocation(
                            governorateId = listing.governorate,
                            district = listing.district,
                            cityName = listing.cityName,
                            villageName = listing.villageName,
                            showDistrict = listing.showDistrict,
                            isArabic = isArabic
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleAdvancedFiltersDialog(
    initial: VehicleFilterState,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onApply: (VehicleFilterState) -> Unit
) {
    var brand by remember { mutableStateOf(initial.brand.orEmpty()) }
    var minYear by remember { mutableStateOf(initial.minYear?.toString().orEmpty()) }
    var maxYear by remember { mutableStateOf(initial.maxYear?.toString().orEmpty()) }
    var minPrice by remember { mutableStateOf(initial.minPriceEgp?.toLong()?.toString().orEmpty()) }
    var maxPrice by remember { mutableStateOf(initial.maxPriceEgp?.toLong()?.toString().orEmpty()) }
    var maxKm by remember { mutableStateOf(initial.maxMileageKm?.toString().orEmpty()) }
    var transmission by remember { mutableStateOf(initial.transmission) }
    var fuel by remember { mutableStateOf(initial.fuelType) }
    var condition by remember { mutableStateOf(initial.condition) }
    var dealMode by remember { mutableStateOf(initial.dealMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = if (isArabic) "فلاتر السيارات والمركبات" else "Vehicle Filters",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (isArabic) "الماركة" else "Brand", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = brand.isBlank(),
                        onClick = { brand = "" },
                        label = { Text(if (isArabic) "الكل" else "All") }
                    )
                    EgyptianVehicleCatalog.brands.take(18).forEach { b ->
                        FilterChip(
                            selected = brand.equals(b.nameEn, true) || brand == b.id,
                            onClick = { brand = if (brand == b.nameEn) "" else b.nameEn },
                            label = { Text(b.label(isArabic)) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minYear,
                        onValueChange = { minYear = it.filter(Char::isDigit).take(4) },
                        label = { Text(if (isArabic) "من سنة" else "Min Year") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxYear,
                        onValueChange = { maxYear = it.filter(Char::isDigit).take(4) },
                        label = { Text(if (isArabic) "إلى سنة" else "Max Year") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minPrice,
                        onValueChange = { minPrice = it.filter(Char::isDigit).take(9) },
                        label = { Text(if (isArabic) "أقل سعر (ج.م)" else "Min EGP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxPrice,
                        onValueChange = { maxPrice = it.filter(Char::isDigit).take(9) },
                        label = { Text(if (isArabic) "أعلى سعر (ج.م)" else "Max EGP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = maxKm,
                    onValueChange = { maxKm = it.filter(Char::isDigit).take(7) },
                    label = { Text(if (isArabic) "الحد الأقصى للعداد (كم)" else "Max Mileage (km)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(if (isArabic) "ناقل الحركة" else "Transmission", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleTransmission.entries.forEach { t ->
                        FilterChip(
                            selected = transmission == t,
                            onClick = { transmission = if (transmission == t) null else t },
                            label = { Text(t.label(isArabic)) }
                        )
                    }
                }

                Text(if (isArabic) "نوع الوقود" else "Fuel Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleFuelType.entries.forEach { f ->
                        FilterChip(
                            selected = fuel == f,
                            onClick = { fuel = if (fuel == f) null else f },
                            label = { Text(f.label(isArabic)) }
                        )
                    }
                }

                Text(if (isArabic) "الحالة" else "Condition", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ItemCondition.entries.forEach { c ->
                        FilterChip(
                            selected = condition == c,
                            onClick = { condition = if (condition == c) null else c },
                            label = { Text(c.label(isArabic)) }
                        )
                    }
                }

                Text(if (isArabic) "نوع المعاملة" else "Deal Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ListingMode.entries.forEach { m ->
                        FilterChip(
                            selected = dealMode == m,
                            onClick = { dealMode = if (dealMode == m) null else m },
                            label = { Text(m.label(isArabic)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        initial.copy(
                            brand = brand.ifBlank { null },
                            minYear = minYear.toIntOrNull(),
                            maxYear = maxYear.toIntOrNull(),
                            minPriceEgp = minPrice.toDoubleOrNull(),
                            maxPriceEgp = maxPrice.toDoubleOrNull(),
                            maxMileageKm = maxKm.toIntOrNull(),
                            transmission = transmission,
                            fuelType = fuel,
                            condition = condition,
                            dealMode = dealMode
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
            ) {
                Text(if (isArabic) "تطبيق" else "Apply")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onReset) { Text(if (isArabic) "إعادة ضبط" else "Reset") }
                OutlinedButton(onClick = onDismiss) { Text(if (isArabic) "إغلاق" else "Close") }
            }
        }
    )
}
