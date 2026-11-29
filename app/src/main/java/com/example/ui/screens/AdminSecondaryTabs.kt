package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AdminAuditEntry
import com.example.data.AdminNotificationCampaign
import com.example.data.AdminNotificationTarget
import com.example.data.AppRemoteConfig
import com.example.data.EgyptLocations
import com.example.data.LegalPoliciesDoc
import com.example.data.LocationRequestRecord
import com.example.data.ManagedCategory
import com.example.data.MarketplaceCategories
import com.example.data.SafetyReport
import com.example.data.SupportTicket
import com.example.data.SupportTicketStatus
import com.example.ui.components.StatusPill
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
internal fun AdminCategoriesTab(
    categories: List<ManagedCategory>,
    isArabic: Boolean,
    onSaveCategory: (ManagedCategory) -> Unit
) {
    var editingCat by remember { mutableStateOf<ManagedCategory?>(null) }
    val mergedCategories = remember(categories) {
        val byId = categories.associateBy { it.id }.toMutableMap()
        MarketplaceCategories.allCategories.forEachIndexed { idx, builtIn ->
            if (!byId.containsKey(builtIn.id)) {
                byId[builtIn.id] = ManagedCategory(
                    id = builtIn.id,
                    nameAr = builtIn.nameAr,
                    nameEn = builtIn.nameEn,
                    iconKey = builtIn.id,
                    enabled = true,
                    sortOrder = idx + 1
                )
            }
        }
        byId.values.sortedBy { it.sortOrder }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = { editingCat = ManagedCategory(id = "", sortOrder = mergedCategories.size + 1) },
                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                modifier = Modifier.fillMaxWidth().testTag("admin_add_category_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isArabic) "إضافة قسم جديد" else "Add New Category")
            }
        }
        items(mergedCategories, key = { it.id }) { cat ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${cat.nameAr} / ${cat.nameEn}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "ID: ${cat.id} · #${cat.sortOrder}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { editingCat = cat }) { Text(if (isArabic) "تعديل" else "Edit") }
                        Switch(
                            checked = cat.enabled,
                            onCheckedChange = { enabled -> onSaveCategory(cat.copy(enabled = enabled)) }
                        )
                    }
                }
            }
        }
    }

    editingCat?.let { target ->
        var idInput by remember(target.id) { mutableStateOf(target.id) }
        var nameAr by remember(target.id) { mutableStateOf(target.nameAr) }
        var nameEn by remember(target.id) { mutableStateOf(target.nameEn) }
        var orderText by remember(target.id) { mutableStateOf(target.sortOrder.toString()) }
        var subArText by remember(target.id) { mutableStateOf(target.subcategoriesAr.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = { editingCat = null },
            title = { Text(if (target.id.isBlank()) (if (isArabic) "إضافة قسم" else "Add Category") else (if (isArabic) "تعديل القسم" else "Edit Category")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = idInput,
                        onValueChange = { if (target.id.isBlank()) idInput = it.lowercase().filter { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' } },
                        enabled = target.id.isBlank(),
                        label = { Text("Category ID (e.g. bicycles)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = nameAr, onValueChange = { nameAr = it }, label = { Text(if (isArabic) "الاسم بالعربية *" else "Arabic Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text(if (isArabic) "الاسم بالإنجليزية *" else "English Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = orderText,
                        onValueChange = { orderText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(if (isArabic) "الترتيب" else "Sort Order") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subArText,
                        onValueChange = { subArText = it },
                        label = { Text(if (isArabic) "أقسام فرعية (مفصولة بفاصلة)" else "Subcategories (comma-separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanId = idInput.trim().ifBlank { nameEn.trim().lowercase().replace(" ", "_") }
                        if (cleanId.isNotBlank() && nameAr.isNotBlank()) {
                            onSaveCategory(
                                target.copy(
                                    id = cleanId,
                                    nameAr = nameAr.trim(),
                                    nameEn = nameEn.trim().ifBlank { nameAr.trim() },
                                    sortOrder = orderText.toIntOrNull() ?: 50,
                                    subcategoriesAr = subArText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                )
                            )
                            editingCat = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "حفظ" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingCat = null }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}

@Composable
internal fun AdminNotificationsTab(
    campaigns: List<AdminNotificationCampaign>,
    isArabic: Boolean,
    onSendCampaign: (
        target: AdminNotificationTarget,
        targetValue: String,
        titleAr: String,
        titleEn: String,
        bodyAr: String,
        bodyEn: String,
        imageUrl: String,
        deepLinkRoute: String
    ) -> Unit
) {
    var target by remember { mutableStateOf(AdminNotificationTarget.ALL_USERS) }
    var targetValue by remember { mutableStateOf("") }
    var titleAr by remember { mutableStateOf("") }
    var titleEn by remember { mutableStateOf("") }
    var bodyAr by remember { mutableStateOf("") }
    var bodyEn by remember { mutableStateOf("") }
    var imageUrl by remember { mutableStateOf("") }
    var deepLinkRoute by remember { mutableStateOf("home") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = BaddelhaPrimary)
                        Text(
                            text = if (isArabic) "إرسال إشعار رسمي (FCM + داخل التطبيق)" else "Send Official Notification",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AdminNotificationTarget.entries, key = { it.name }) { t ->
                            FilterChip(
                                selected = target == t,
                                onClick = { target = t },
                                label = { Text(t.label(isArabic)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BaddelhaPrimary,
                                    selectedLabelColor = BaddelhaWhite
                                )
                            )
                        }
                    }
                    if (target in listOf(AdminNotificationTarget.SPECIFIC_USER, AdminNotificationTarget.GOVERNORATE, AdminNotificationTarget.CATEGORY_USERS)) {
                        OutlinedTextField(
                            value = targetValue,
                            onValueChange = { targetValue = it },
                            label = {
                                Text(
                                    when (target) {
                                        AdminNotificationTarget.SPECIFIC_USER -> if (isArabic) "UID المستخدم *" else "User UID *"
                                        AdminNotificationTarget.GOVERNORATE -> if (isArabic) "معرّف المحافظة (مثل cairo / giza) *" else "Governorate ID (e.g. cairo) *"
                                        else -> if (isArabic) "معرّف القسم (مثل cars / real_estate) *" else "Category ID (e.g. cars) *"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(value = titleAr, onValueChange = { titleAr = it.take(100) }, label = { Text(if (isArabic) "العنوان بالعربية *" else "Arabic Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_notif_title_ar"))
                    OutlinedTextField(value = bodyAr, onValueChange = { bodyAr = it.take(400) }, label = { Text(if (isArabic) "نص الإشعار بالعربية *" else "Arabic Body *") }, minLines = 2, modifier = Modifier.fillMaxWidth().testTag("admin_notif_body_ar"))
                    OutlinedTextField(value = titleEn, onValueChange = { titleEn = it.take(100) }, label = { Text(if (isArabic) "العنوان بالإنجليزية (اختياري)" else "English Title (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bodyEn, onValueChange = { bodyEn = it.take(400) }, label = { Text(if (isArabic) "نص الإشعار بالإنجليزية (اختياري)" else "English Body (Optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = deepLinkRoute, onValueChange = { deepLinkRoute = it.take(120) }, label = { Text(if (isArabic) "رابط الشاشة الداخلية (مثل cars / home)" else "Deep-link Route (e.g. cars / home)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it.take(300) }, label = { Text(if (isArabic) "رابط صورة اختيارية (HTTPS)" else "Optional Image URL (HTTPS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onSendCampaign(target, targetValue, titleAr, titleEn, bodyAr, bodyEn, imageUrl, deepLinkRoute)
                            titleAr = ""
                            bodyAr = ""
                            titleEn = ""
                            bodyEn = ""
                        },
                        enabled = titleAr.trim().length >= 2 && bodyAr.trim().length >= 3,
                        colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                        modifier = Modifier.fillMaxWidth().testTag("admin_send_notif_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isArabic) "إرسال الإشعار الآن" else "Send Notification Now")
                    }
                }
            }
        }

        item {
            Text(
                text = if (isArabic) "سجل الإشعارات المرسلة (${campaigns.size})" else "Notification History (${campaigns.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        items(campaigns, key = { it.id }) { camp ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(camp.titleAr.ifBlank { camp.titleEn }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(camp.bodyAr.ifBlank { camp.bodyEn }, style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "${AdminNotificationTarget.fromRaw(camp.targetType).label(isArabic)} · ${camp.recipientCount} ${if (isArabic) "مستلم" else "recipients"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BaddelhaPrimary
                    )
                }
            }
        }
    }
}

@Composable
internal fun AdminReportsAndSupportTab(
    reports: List<SafetyReport>,
    tickets: List<SupportTicket>,
    locationRequests: List<LocationRequestRecord>,
    isArabic: Boolean,
    onResolveReport: (reportId: String, status: String, priority: String, adminNote: String, actionTaken: String) -> Unit,
    onResolveTicket: (ticketId: String, status: SupportTicketStatus, adminReply: String) -> Unit,
    onReviewLocationRequest: (request: LocationRequestRecord, approve: Boolean, adminNote: String) -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Reports, 1 = Support Tickets, 2 = Location Requests
    var activeReport by remember { mutableStateOf<SafetyReport?>(null) }
    var activeTicket by remember { mutableStateOf<SupportTicket?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        label = { Text(if (isArabic) "البلاغات (${reports.size})" else "Safety Reports (${reports.size})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = BaddelhaPrimary, selectedLabelColor = BaddelhaWhite)
                    )
                }
                item {
                    FilterChip(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        label = { Text(if (isArabic) "تذاكر الدعم (${tickets.size})" else "Support Tickets (${tickets.size})") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = BaddelhaPrimary, selectedLabelColor = BaddelhaWhite)
                    )
                }
                item {
                    val pendingCount = locationRequests.count { it.status == "PENDING" }
                    FilterChip(
                        selected = mode == 2,
                        onClick = { mode = 2 },
                        label = { Text(if (isArabic) "طلبات المناطق ($pendingCount)" else "Area Requests ($pendingCount)") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = BaddelhaPrimary, selectedLabelColor = BaddelhaWhite),
                        modifier = Modifier.testTag("admin_location_requests_chip")
                    )
                }
            }
        }

        if (mode == 0) {
            items(reports, key = { it.id }) { rep ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill("${rep.targetType} · ${rep.reason}", StatusDangerContainer, StatusDanger)
                            StatusPill("${rep.priority} · ${rep.status}", if (rep.status == "OPEN") StatusWarningContainer else StatusSuccessContainer, if (rep.status == "OPEN") StatusWarning else StatusSuccess)
                        }
                        Text(rep.details, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = if (isArabic) "المبلّغ: ${rep.reporterName} · الهدف: ${rep.targetId}" else "Reporter: ${rep.reporterName} · Target: ${rep.targetId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { activeReport = rep },
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                        ) { Text(if (isArabic) "معالجة البلاغ" else "Handle Report") }
                    }
                }
            }
        } else if (mode == 1) {
            items(tickets, key = { it.id }) { t ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill(t.parsedType.label(isArabic), BaddelhaPrimaryContainer, BaddelhaPrimary)
                            StatusPill(t.parsedStatus.label(isArabic), if (t.parsedStatus == SupportTicketStatus.OPEN) StatusWarningContainer else StatusSuccessContainer, if (t.parsedStatus == SupportTicketStatus.OPEN) StatusWarning else StatusSuccess)
                        }
                        Text(t.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(t.message, style = MaterialTheme.typography.bodySmall)
                        Text("${t.userName} · ${t.userEmail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (t.adminReply.isNotBlank()) {
                            Text(
                                text = (if (isArabic) "رد الإدارة: " else "Admin Reply: ") + t.adminReply,
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusSuccess
                            )
                        }
                        Button(
                            onClick = { activeTicket = t },
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                        ) { Text(if (isArabic) "الرد وتحديث التذكرة" else "Reply & Update") }
                    }
                }
            }
        }
        if (mode == 2) {
            items(locationRequests, key = { it.id }) { req ->
                val govObj = EgyptLocations.governorates.firstOrNull { it.id == req.governorateId }
                val govName = govObj?.label(isArabic) ?: req.governorateId
                val cityName = govObj?.cities?.firstOrNull { it.id == req.cityId }?.label(isArabic) ?: req.cityId
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill("$govName · $cityName", BaddelhaPrimaryContainer, BaddelhaPrimary)
                            StatusPill(
                                req.status,
                                when (req.status) {
                                    "APPROVED" -> StatusSuccessContainer
                                    "REJECTED" -> StatusDangerContainer
                                    else -> StatusWarningContainer
                                },
                                when (req.status) {
                                    "APPROVED" -> StatusSuccess
                                    "REJECTED" -> StatusDanger
                                    else -> StatusWarning
                                }
                            )
                        }
                        Text(req.areaNameAr, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (req.adminNote.isNotBlank()) {
                            Text(req.adminNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (req.status == "PENDING") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onReviewLocationRequest(req, true, "تمت المراجعة والاعتماد") },
                                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                                    modifier = Modifier.weight(1f)
                                ) { Text(if (isArabic) "اعتماد وإضافة" else "Approve") }
                                OutlinedButton(
                                    onClick = { onReviewLocationRequest(req, false, "مكررة أو غير مطابقة للتبعية الإدارية") },
                                    modifier = Modifier.weight(1f)
                                ) { Text(if (isArabic) "رفض" else "Reject", color = StatusDanger) }
                            }
                        }
                    }
                }
            }
        }
    }

    activeReport?.let { rep ->
        var priority by remember(rep.id) { mutableStateOf(rep.priority) }
        var status by remember(rep.id) { mutableStateOf("RESOLVED") }
        var actionTaken by remember(rep.id) { mutableStateOf(rep.actionTaken.orEmpty()) }
        var adminNote by remember(rep.id) { mutableStateOf(rep.adminNote.orEmpty()) }
        AlertDialog(
            onDismissRequest = { activeReport = null },
            title = { Text(if (isArabic) "معالجة البلاغ" else "Resolve Report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("LOW", "MEDIUM", "HIGH", "CRITICAL").forEach { p ->
                            item(key = p) { FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) }) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("RESOLVED", "DISMISSED").forEach { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s) })
                        }
                    }
                    OutlinedTextField(value = actionTaken, onValueChange = { actionTaken = it }, label = { Text(if (isArabic) "الإجراء المتخذ" else "Action Taken") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = adminNote, onValueChange = { adminNote = it }, label = { Text(if (isArabic) "ملاحظة الإدارة" else "Admin Note") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResolveReport(rep.id, status, priority, adminNote, actionTaken)
                        activeReport = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "حفظ" else "Save") }
            },
            dismissButton = { TextButton(onClick = { activeReport = null }) { Text(if (isArabic) "إلغاء" else "Cancel") } }
        )
    }

    activeTicket?.let { ticket ->
        var status by remember(ticket.id) { mutableStateOf(SupportTicketStatus.RESOLVED) }
        var reply by remember(ticket.id) { mutableStateOf(ticket.adminReply) }
        AlertDialog(
            onDismissRequest = { activeTicket = null },
            title = { Text(ticket.subject) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SupportTicketStatus.entries, key = { it.name }) { s ->
                            FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.label(isArabic)) })
                        }
                    }
                    OutlinedTextField(value = reply, onValueChange = { reply = it }, label = { Text(if (isArabic) "رد الإدارة للمستخدم *" else "Admin Reply *") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResolveTicket(ticket.id, status, reply.trim())
                        activeTicket = null
                    },
                    enabled = reply.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "إرسال الرد" else "Send Reply") }
            },
            dismissButton = { TextButton(onClick = { activeTicket = null }) { Text(if (isArabic) "إلغاء" else "Cancel") } }
        )
    }
}

@Composable
internal fun AdminSettingsPoliciesAuditTab(
    config: AppRemoteConfig,
    policies: LegalPoliciesDoc,
    auditLogs: List<AdminAuditEntry>,
    isArabic: Boolean,
    onSaveConfig: (AppRemoteConfig) -> Unit,
    onSavePolicies: (LegalPoliciesDoc) -> Unit
) {
    var draft by remember(config) { mutableStateOf(config) }
    var showPoliciesDialog by remember { mutableStateOf(false) }
    val dateFmt = remember(isArabic) {
        SimpleDateFormat("dd/MM HH:mm", if (isArabic) Locale.forLanguageTag("ar-EG") else Locale.ENGLISH)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isArabic) "التحكم في المزايا والأقسام عن بُعد" else "Remote Feature Toggles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    SettingSwitchRow(if (isArabic) "تفعيل البيع" else "Enable Sale", draft.saleEnabled) { draft = draft.copy(saleEnabled = it) }
                    SettingSwitchRow(if (isArabic) "تفعيل التبادل" else "Enable Barter", draft.barterEnabled) { draft = draft.copy(barterEnabled = it) }
                    SettingSwitchRow(if (isArabic) "تفعيل خيرك لغيرك (التبرعات)" else "Enable Donations", draft.donationsEnabled) { draft = draft.copy(donationsEnabled = it) }
                    SettingSwitchRow(if (isArabic) "تفعيل قسم السيارات والمركبات" else "Enable Cars & Vehicles", draft.carsEnabled) { draft = draft.copy(carsEnabled = it) }
                    SettingSwitchRow(if (isArabic) "السماح بالتبرع في السيارات" else "Allow Vehicle Donations", draft.vehicleDonationEnabled) { draft = draft.copy(vehicleDonationEnabled = it) }
                    SettingSwitchRow(if (isArabic) "تفعيل العقارات" else "Enable Real Estate", draft.realEstateEnabled) { draft = draft.copy(realEstateEnabled = it) }
                    SettingSwitchRow(if (isArabic) "مراجعة الإعلانات قبل النشر" else "Require Pre-Moderation", draft.requirePreModeration) { draft = draft.copy(requirePreModeration = it) }
                    SettingSwitchRow(if (isArabic) "تفعيل المساعد الذكي (Gemini AI)" else "Enable AI Assistant (Gemini)", draft.aiAssistantEnabled) { draft = draft.copy(aiAssistantEnabled = it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.aiDailyLimitPerUser.toString(),
                            onValueChange = { v -> v.toIntOrNull()?.let { draft = draft.copy(aiDailyLimitPerUser = it.coerceIn(0, 50)) } },
                            label = { Text(if (isArabic) "الحد اليومي للذكاء الاصطناعي" else "AI Daily Cap") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.aiCooldownSeconds.toString(),
                            onValueChange = { v -> v.toIntOrNull()?.let { draft = draft.copy(aiCooldownSeconds = it.coerceIn(3, 120)) } },
                            label = { Text(if (isArabic) "تهدئة AI (ثانية)" else "AI Cooldown (s)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SettingSwitchRow(if (isArabic) "وضع الصيانة للتطبيق" else "Maintenance Mode", draft.maintenanceMode) { draft = draft.copy(maintenanceMode = it) }

                    OutlinedTextField(value = draft.maintenanceMessageAr, onValueChange = { draft = draft.copy(maintenanceMessageAr = it) }, label = { Text(if (isArabic) "رسالة وضع الصيانة (عربي)" else "Maintenance Message (AR)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.maxPhotosPerListing.toString(),
                            onValueChange = { v -> v.toIntOrNull()?.let { draft = draft.copy(maxPhotosPerListing = it.coerceIn(1, 10)) } },
                            label = { Text(if (isArabic) "أقصى عدد صور" else "Max Photos") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.listingExpiryDays.toString(),
                            onValueChange = { v -> v.toIntOrNull()?.let { draft = draft.copy(listingExpiryDays = it.coerceIn(7, 365)) } },
                            label = { Text(if (isArabic) "صلاحية الإعلان (يوم)" else "Expiry Days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.minSupportedVersionCode.toString(),
                            onValueChange = { v -> v.toIntOrNull()?.let { draft = draft.copy(minSupportedVersionCode = it.coerceAtLeast(1)) } },
                            label = { Text(if (isArabic) "أدنى إصدار إجباري (Code)" else "Min Force VersionCode") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.latestVersionCode.toString(),
                            onValueChange = { v -> v.toIntOrNull()?.let { draft = draft.copy(latestVersionCode = it.coerceAtLeast(1)) } },
                            label = { Text(if (isArabic) "أحدث إصدار (Code)" else "Latest VersionCode") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(value = draft.playStoreUrl, onValueChange = { draft = draft.copy(playStoreUrl = it) }, label = { Text("Google Play Store URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.supportEmail, onValueChange = { draft = draft.copy(supportEmail = it) }, label = { Text(if (isArabic) "بريد الدعم الفني" else "Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.supportPhone, onValueChange = { draft = draft.copy(supportPhone = it) }, label = { Text(if (isArabic) "هاتف الدعم (اختياري)" else "Support Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.supportWhatsapp, onValueChange = { draft = draft.copy(supportWhatsapp = it) }, label = { Text(if (isArabic) "رقم واتساب الدعم (اختياري)" else "Support WhatsApp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.homeBannerTitleAr, onValueChange = { draft = draft.copy(homeBannerTitleAr = it) }, label = { Text(if (isArabic) "عنوان بانر الصفحة الرئيسية" else "Home Banner Title (AR)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.homeBannerBodyAr, onValueChange = { draft = draft.copy(homeBannerBodyAr = it) }, label = { Text(if (isArabic) "نص بانر الصفحة الرئيسية" else "Home Banner Body (AR)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.globalAlertAr, onValueChange = { draft = draft.copy(globalAlertAr = it) }, label = { Text(if (isArabic) "تنبيه عام أعلى التطبيق" else "Global Top Alert (AR)") }, modifier = Modifier.fillMaxWidth())

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveConfig(draft) },
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                            modifier = Modifier.weight(1f).testTag("admin_save_settings_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isArabic) "حفظ الإعدادات" else "Save Settings")
                        }
                        OutlinedButton(
                            onClick = { showPoliciesDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isArabic) "تعديل السياسات" else "Edit Policies")
                        }
                    }
                }
            }
        }

        // Immutable Audit Log Viewer
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = BaddelhaPrimary)
                Text(
                    text = if (isArabic) "سجل التدقيق الإداري المحمي (${auditLogs.size})" else "Immutable Admin Audit Log (${auditLogs.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        items(auditLogs, key = { it.id }) { log ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = BaddelhaPrimary)
                        Text(log.createdAt?.toDate()?.let { dateFmt.format(it) }.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${log.targetType}: ${log.targetId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (log.details.isNotBlank()) {
                        Text(log.details, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (showPoliciesDialog) {
        var polDraft by remember(policies) { mutableStateOf(policies) }
        AlertDialog(
            onDismissRequest = { showPoliciesDialog = false },
            title = { Text(if (isArabic) "تعديل الصفحات القانونية والسياسات" else "Edit Legal Policies") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = polDraft.privacyPolicyAr, onValueChange = { polDraft = polDraft.copy(privacyPolicyAr = it) }, label = { Text(if (isArabic) "سياسة الخصوصية (عربي)" else "Privacy Policy (AR)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = polDraft.termsOfUseAr, onValueChange = { polDraft = polDraft.copy(termsOfUseAr = it) }, label = { Text(if (isArabic) "شروط الاستخدام (عربي)" else "Terms of Use (AR)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = polDraft.prohibitedItemsAr, onValueChange = { polDraft = polDraft.copy(prohibitedItemsAr = it) }, label = { Text(if (isArabic) "السلع المحظورة (عربي)" else "Prohibited Items (AR)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = polDraft.tradingPolicyAr, onValueChange = { polDraft = polDraft.copy(tradingPolicyAr = it) }, label = { Text(if (isArabic) "سياسة التبادل والبيع والتبرع (عربي)" else "Trading Policy (AR)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = polDraft.safetyRulesAr, onValueChange = { polDraft = polDraft.copy(safetyRulesAr = it) }, label = { Text(if (isArabic) "قواعد الأمان ومنع الاحتيال (عربي)" else "Safety Rules (AR)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = polDraft.accountDeletionPolicyAr, onValueChange = { polDraft = polDraft.copy(accountDeletionPolicyAr = it) }, label = { Text(if (isArabic) "سياسة حذف الحساب والبيانات (عربي)" else "Account Deletion Policy (AR)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSavePolicies(polDraft)
                        showPoliciesDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "حفظ السياسات" else "Save Policies") }
            },
            dismissButton = { TextButton(onClick = { showPoliciesDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") } }
        )
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
