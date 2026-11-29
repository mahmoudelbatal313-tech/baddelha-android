package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EgyptAreaOrVillage
import com.example.data.EgyptCityOrMarkaz
import com.example.data.EgyptLocationSelection
import com.example.data.EgyptLocations
import com.example.data.Governorate
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer

/**
 * Reusable 3-level Egyptian Geographic Hierarchy Picker:
 * Governorate (27) -> Markaz / City / Qism -> Village / Neighborhood / Shiyakha
 * Supports instant bilingual search across all levels + strict parent-child filtering.
 */
@Composable
fun EgyptLocationPickerDialog(
    isArabic: Boolean,
    initialGovernorateId: String? = null,
    initialCityId: String? = null,
    initialAreaId: String? = null,
    allowSelectGovernorateOnly: Boolean = false,
    onSubmitCustomAreaRequest: ((governorateId: String, cityId: String, areaNameAr: String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSelected: (EgyptLocationSelection) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showCustomAreaInput by remember { mutableStateOf(false) }
    var customAreaText by remember { mutableStateOf("") }
    var selectedGov by remember {
        mutableStateOf<Governorate?>(
            initialGovernorateId?.takeIf { it.isNotBlank() }?.let { EgyptLocations.findById(it) }
        )
    }
    var selectedCity by remember {
        mutableStateOf<EgyptCityOrMarkaz?>(
            if (selectedGov != null && !initialCityId.isNullOrBlank()) {
                EgyptLocations.findCity(selectedGov!!.id, initialCityId)
            } else null
        )
    }
    var step by remember {
        mutableIntStateOf(
            when {
                selectedGov == null -> 1
                selectedCity == null -> 2
                else -> 3
            }
        )
    }

    val globalSearchResults = remember(searchQuery, selectedGov?.id) {
        if (searchQuery.trim().length >= 2) {
            EgyptLocations.search(searchQuery, governorateFilterId = null, maxResults = 35)
        } else {
            emptyList()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = BaddelhaPrimary)
                        Text(
                            text = if (isArabic) "اختر الموقع في مصر" else "Select Location in Egypt",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = if (isArabic) "إغلاق" else "Close")
                    }
                }
                // Breadcrumb chips
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = step == 1,
                        onClick = { step = 1 },
                        label = {
                            Text(
                                text = selectedGov?.label(isArabic)
                                    ?: if (isArabic) "1. المحافظة" else "1. Gov",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                    if (selectedGov != null) {
                        FilterChip(
                            selected = step == 2,
                            onClick = { step = 2 },
                            label = {
                                Text(
                                    text = selectedCity?.label(isArabic)
                                        ?: if (isArabic) "2. المركز/المدينة" else "2. City",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("egypt_location_search_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    placeholder = {
                        Text(
                            if (isArabic) "ابحث بمحافظة أو مركز أو قرية أو حي..."
                            else "Search governorate, city, village..."
                        )
                    }
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (searchQuery.trim().length >= 2) {
                        if (globalSearchResults.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) {
                                            "لا توجد نتائج مطابقة للبحث. يمكنك اختيار المحافظة والمركز ثم إدخال اسم القرية أو العزبة."
                                        } else {
                                            "No matching locations. Choose the governorate & city, then enter your unlisted village/ezba."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (selectedGov != null && selectedCity != null) {
                                        TextButton(
                                            onClick = {
                                                customAreaText = searchQuery.trim()
                                                searchQuery = ""
                                                step = 3
                                                showCustomAreaInput = true
                                            },
                                            modifier = Modifier.testTag("egypt_location_other_from_search")
                                        ) {
                                            Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text(
                                                if (isArabic) "إضافة «${searchQuery.trim()}» كمنطقة أخرى"
                                                else "Use '${searchQuery.trim()}' as unlisted area"
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            items(globalSearchResults) { res ->
                                LocationRowItem(
                                    title = res.title(isArabic),
                                    subtitle = res.subtitle(isArabic),
                                    selected = false,
                                    isArabic = isArabic,
                                    onClick = {
                                        if (res.level == 1 && !allowSelectGovernorateOnly && res.governorate.cities.isNotEmpty()) {
                                            selectedGov = res.governorate
                                            selectedCity = null
                                            searchQuery = ""
                                            step = 2
                                        } else {
                                            onSelected(res.toSelection())
                                        }
                                    }
                                )
                            }
                        }
                    } else {
                        when (step) {
                            1 -> {
                                items(EgyptLocations.governorates, key = { it.id }) { gov ->
                                    LocationRowItem(
                                        title = gov.label(isArabic),
                                        subtitle = if (isArabic) "${gov.cities.size} مراكز/أحياء" else "${gov.cities.size} divisions",
                                        selected = selectedGov?.id == gov.id,
                                        isArabic = isArabic,
                                        onClick = {
                                            selectedGov = gov
                                            selectedCity = null
                                            if (gov.cities.isEmpty()) {
                                                onSelected(
                                                    EgyptLocationSelection(
                                                        governorateId = gov.id,
                                                        governorateNameAr = gov.nameAr,
                                                        governorateNameEn = gov.nameEn
                                                    )
                                                )
                                            } else {
                                                step = 2
                                            }
                                        }
                                    )
                                }
                            }
                            2 -> {
                                val gov = selectedGov
                                if (gov != null) {
                                    if (allowSelectGovernorateOnly) {
                                        item {
                                            LocationRowItem(
                                                title = if (isArabic) "كل ${gov.nameAr}" else "All ${gov.nameEn}",
                                                subtitle = if (isArabic) "المحافظة بالكامل" else "Entire Governorate",
                                                selected = selectedCity == null,
                                                isArabic = isArabic,
                                                onClick = {
                                                    onSelected(
                                                        EgyptLocationSelection(
                                                            governorateId = gov.id,
                                                            governorateNameAr = gov.nameAr,
                                                            governorateNameEn = gov.nameEn
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                    }
                                    items(gov.cities, key = { it.id }) { city ->
                                        LocationRowItem(
                                            title = city.label(isArabic),
                                            subtitle = if (isArabic) "${city.areas.size} قرية / حي" else "${city.areas.size} areas/villages",
                                            selected = selectedCity?.id == city.id,
                                            isArabic = isArabic,
                                            onClick = {
                                                selectedCity = city
                                                if (city.areas.isEmpty()) {
                                                    onSelected(
                                                        EgyptLocationSelection(
                                                            governorateId = gov.id,
                                                            governorateNameAr = gov.nameAr,
                                                            governorateNameEn = gov.nameEn,
                                                            cityId = city.id,
                                                            cityNameAr = city.nameAr,
                                                            cityNameEn = city.nameEn
                                                        )
                                                    )
                                                } else {
                                                    step = 3
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            3 -> {
                                val gov = selectedGov
                                val city = selectedCity
                                if (gov != null && city != null) {
                                    item {
                                        LocationRowItem(
                                            title = if (isArabic) "كل ${city.nameAr}" else "All ${city.nameEn}",
                                            subtitle = gov.label(isArabic),
                                            selected = initialAreaId.isNullOrBlank(),
                                            isArabic = isArabic,
                                            onClick = {
                                                onSelected(
                                                    EgyptLocationSelection(
                                                        governorateId = gov.id,
                                                        governorateNameAr = gov.nameAr,
                                                        governorateNameEn = gov.nameEn,
                                                        cityId = city.id,
                                                        cityNameAr = city.nameAr,
                                                        cityNameEn = city.nameEn
                                                    )
                                                )
                                            }
                                        )
                                    }
                                    items(city.areas, key = { it.id }) { area: EgyptAreaOrVillage ->
                                        LocationRowItem(
                                            title = area.label(isArabic),
                                            subtitle = "${gov.label(isArabic)} • ${city.label(isArabic)}",
                                            selected = initialAreaId == area.id,
                                            isArabic = isArabic,
                                            onClick = {
                                                onSelected(
                                                    EgyptLocationSelection(
                                                        governorateId = gov.id,
                                                        governorateNameAr = gov.nameAr,
                                                        governorateNameEn = gov.nameEn,
                                                        cityId = city.id,
                                                        cityNameAr = city.nameAr,
                                                        cityNameEn = city.nameEn,
                                                        areaId = area.id,
                                                        areaNameAr = area.nameAr,
                                                        areaNameEn = area.nameEn
                                                    )
                                                )
                                            }
                                        )
                                    }
                                    item(key = "other_unlisted_area") {
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                        if (!showCustomAreaInput) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = BaddelhaPrimaryContainer.copy(alpha = 0.5f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("egypt_location_other_button")
                                                    .clickable { showCustomAreaInput = true }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AddLocationAlt,
                                                        contentDescription = null,
                                                        tint = BaddelhaPrimary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (isArabic) "منطقة / قرية / عزبة أخرى غير مدرجة" else "Other unlisted village / ezba / area",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = BaddelhaPrimary
                                                        )
                                                        Text(
                                                            text = if (isArabic) "اكتب اسم المنطقة لاستخدامها وإرسالها للمراجعة الإدارية" else "Enter your area name to use now & submit for admin review",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedTextField(
                                                    value = customAreaText,
                                                    onValueChange = { if (it.length <= 60) customAreaText = it },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("egypt_location_other_input"),
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(12.dp),
                                                    label = {
                                                        Text(
                                                            if (isArabic) "اسم القرية أو العزبة أو النجع"
                                                            else "Village / Ezba / Area name"
                                                        )
                                                    }
                                                )
                                                Button(
                                                    onClick = {
                                                        val clean = customAreaText.trim()
                                                        if (clean.length >= 2) {
                                                            onSubmitCustomAreaRequest?.invoke(gov.id, city.id, clean)
                                                            onSelected(
                                                                EgyptLocationSelection(
                                                                    governorateId = gov.id,
                                                                    governorateNameAr = gov.nameAr,
                                                                    governorateNameEn = gov.nameEn,
                                                                    cityId = city.id,
                                                                    cityNameAr = city.nameAr,
                                                                    cityNameEn = city.nameEn,
                                                                    areaId = null,
                                                                    areaNameAr = clean,
                                                                    areaNameEn = clean
                                                                )
                                                            )
                                                        }
                                                    },
                                                    enabled = customAreaText.trim().length >= 2,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("egypt_location_other_confirm")
                                                ) {
                                                    Text(
                                                        if (isArabic) "تأكيد المنطقة وإرسالها للمراجعة"
                                                        else "Confirm Area & Submit for Review"
                                                    )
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
        },
        confirmButton = {
            if (allowSelectGovernorateOnly && selectedGov != null) {
                TextButton(
                    onClick = {
                        val g = selectedGov!!
                        val c = selectedCity
                        onSelected(
                            EgyptLocationSelection(
                                governorateId = g.id,
                                governorateNameAr = g.nameAr,
                                governorateNameEn = g.nameEn,
                                cityId = c?.id,
                                cityNameAr = c?.nameAr,
                                cityNameEn = c?.nameEn
                            )
                        )
                    }
                ) {
                    Text(if (isArabic) "تأكيد الاختيار" else "Confirm")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إلغاء" else "Cancel")
            }
        }
    )
}

@Composable
private fun LocationRowItem(
    title: String,
    subtitle: String,
    selected: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) BaddelhaPrimaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.CheckCircle else if (isArabic) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = if (selected) BaddelhaPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
