package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AdminDashboardMetrics
import com.example.data.AdminUserRow
import com.example.data.EgyptLocations
import com.example.data.Listing
import com.example.data.ListingStatus
import com.example.data.MarketplaceCategories
import com.example.data.SuperAdminPolicy
import com.example.ui.AdminViewModel
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.BaddelhaEmptyState
import com.example.ui.components.ListingStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.components.formatEgp
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

/**
 * Exclusive Super Admin Control Panel («لوحة التحكم»).
 * Double-gated on verified `mahmoudelbatal313@gmail.com` + MFA enrollment + server Custom Claims / Firestore Rules.
 */
@Composable
fun SuperAdminDashboardScreen(
    adminViewModel: AdminViewModel,
    isMfaEnrolled: Boolean,
    isArabic: Boolean,
    onOpenMfaSetup: () -> Unit,
    onOpenListing: (String) -> Unit,
    onBack: () -> Unit
) {
    val isVerifiedSuperAdmin by adminViewModel.isVerifiedSuperAdmin.collectAsStateWithLifecycle()
    val metrics by adminViewModel.metrics.collectAsStateWithLifecycle()
    val users by adminViewModel.users.collectAsStateWithLifecycle()
    val listings by adminViewModel.allListings.collectAsStateWithLifecycle()
    val categories by adminViewModel.managedCategories.collectAsStateWithLifecycle()
    val reports by adminViewModel.allReports.collectAsStateWithLifecycle()
    val tickets by adminViewModel.allTickets.collectAsStateWithLifecycle()
    val locationRequests by adminViewModel.locationRequests.collectAsStateWithLifecycle()
    val campaigns by adminViewModel.notificationCampaigns.collectAsStateWithLifecycle()
    val appConfig by adminViewModel.appConfig.collectAsStateWithLifecycle()
    val policies by adminViewModel.legalPolicies.collectAsStateWithLifecycle()
    val auditLogs by adminViewModel.auditLogs.collectAsStateWithLifecycle()
    val busy by adminViewModel.busy.collectAsStateWithLifecycle()
    val statusMsg by adminViewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMsg by adminViewModel.errorMessage.collectAsStateWithLifecycle()

    // Strict non-admin hard guard: immediately kick out any unauthorized session
    LaunchedEffect(isVerifiedSuperAdmin) {
        if (!isVerifiedSuperAdmin) {
            onBack()
        }
    }

    if (!isVerifiedSuperAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            BaddelhaEmptyState(
                icon = Icons.Rounded.Security,
                title = if (isArabic) "غير مصرح بالوصول" else "Unauthorized Access",
                subtitle = if (isArabic) "لوحة التحكم مقصورة على حساب Super Admin المعتمد فقط." else "Control panel is restricted exclusively to the verified Super Admin account.",
                actionLabel = if (isArabic) "العودة" else "Back",
                onAction = onBack
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        Triple(Icons.Rounded.BarChart, "الإحصائيات", "Stats"),
        Triple(Icons.Rounded.Group, "المستخدمون", "Users"),
        Triple(Icons.Rounded.Inventory2, "الإعلانات", "Listings"),
        Triple(Icons.Rounded.Category, "الأقسام", "Categories"),
        Triple(Icons.Rounded.NotificationsActive, "الإشعارات", "Notify"),
        Triple(Icons.Rounded.Flag, "البلاغات والدعم", "Reports"),
        Triple(Icons.Rounded.Settings, "الإعدادات والسجل", "Settings")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("super_admin_dashboard_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isArabic) "لوحة التحكم · Super Admin" else "Control Panel · Super Admin",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { adminViewModel.refreshAdminAnalyticsAndUsers() },
                    modifier = Modifier.testTag("admin_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = BaddelhaPrimary)
                }
            }
        )

        if (busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = BaddelhaPrimary)
        }

        // MFA Enforcement Gate Banner / Blocker for Super Admin
        if (!isMfaEnrolled) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("admin_mfa_required_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = StatusWarningContainer),
                border = BorderStroke(1.dp, StatusWarning)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = StatusWarning)
                        Text(
                            text = if (isArabic) "تفعيل المصادقة الثنائية (MFA) مطلوب لحماية الإدارة" else "Multi-Factor Auth (MFA) Required",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusWarning
                        )
                    }
                    Text(
                        text = if (isArabic) {
                            "لحماية حساب Super Admin (${SuperAdminPolicy.EXCLUSIVE_SUPER_ADMIN_EMAIL}) وتنفيذ العمليات الإدارية المحمية على الخادم، يجب تفعيل المصادقة متعددة العوامل (SMS MFA) من إعدادات الأمان أولاً."
                        } else {
                            "To protect Super Admin (${SuperAdminPolicy.EXCLUSIVE_SUPER_ADMIN_EMAIL}) and authorize server-side Cloud Functions, please enroll SMS MFA in Security Settings."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onOpenMfaSetup,
                        colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                        modifier = Modifier.testTag("admin_enable_mfa_button")
                    ) {
                        Text(if (isArabic) "تفعيل المصادقة الثنائية الآن" else "Enroll MFA Now")
                    }
                }
            }
        }

        // Feedback banners
        statusMsg?.let { msg ->
            Surface(
                color = StatusSuccessContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = StatusSuccess, modifier = Modifier.weight(1f))
                    TextButton(onClick = { adminViewModel.clearMessages() }) { Text("✓") }
                }
            }
        }
        errorMsg?.let { err ->
            Surface(
                color = StatusDangerContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(err, style = MaterialTheme.typography.labelMedium, color = StatusDanger, modifier = Modifier.weight(1f))
                    TextButton(onClick = { adminViewModel.clearMessages() }) { Text("✕") }
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { idx, (icon, ar, en) ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(if (isArabic) ar else en, maxLines = 1) },
                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("admin_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> AdminStatsTab(metrics = metrics, isArabic = isArabic)
            1 -> AdminUsersTab(
                users = users,
                listings = listings,
                isArabic = isArabic,
                onManageUser = { uid, action, reason, days ->
                    adminViewModel.manageUser(uid, action, reason, days, isArabic)
                }
            )
            2 -> AdminListingsModerationTab(
                listings = listings,
                isArabic = isArabic,
                onOpenListing = onOpenListing,
                onModerate = { id, action, reason ->
                    adminViewModel.moderateListing(id, action, reason, isArabic)
                }
            )
            3 -> AdminCategoriesTab(
                categories = categories,
                isArabic = isArabic,
                onSaveCategory = { cat -> adminViewModel.upsertCategory(cat, isArabic) }
            )
            4 -> AdminNotificationsTab(
                campaigns = campaigns,
                isArabic = isArabic,
                onSendCampaign = { target, targetVal, tAr, tEn, bAr, bEn, img, route ->
                    adminViewModel.sendNotificationCampaign(target, targetVal, tAr, tEn, bAr, bEn, img, route, isArabic)
                }
            )
            5 -> AdminReportsAndSupportTab(
                reports = reports,
                tickets = tickets,
                locationRequests = locationRequests,
                isArabic = isArabic,
                onResolveReport = { id, st, prio, note, act ->
                    adminViewModel.resolveReport(id, st, prio, note, act, isArabic)
                },
                onResolveTicket = { id, st, reply ->
                    adminViewModel.resolveSupportTicket(id, st, reply, isArabic)
                },
                onReviewLocationRequest = { req, approve, note ->
                    adminViewModel.reviewLocationRequest(req, approve, note, isArabic)
                }
            )
            6 -> AdminSettingsPoliciesAuditTab(
                config = appConfig,
                policies = policies,
                auditLogs = auditLogs,
                isArabic = isArabic,
                onSaveConfig = { adminViewModel.saveAppSettings(it, isArabic) },
                onSavePolicies = { adminViewModel.saveLegalPolicies(it, isArabic) }
            )
        }
    }
}

@Composable
private fun AdminStatsTab(
    metrics: AdminDashboardMetrics,
    isArabic: Boolean
) {
    var chartPeriod by remember { mutableIntStateOf(0) } // 0=Daily, 1=Weekly, 2=Monthly
    val chartData = when (chartPeriod) {
        0 -> metrics.dailyActivityCounts
        1 -> metrics.weeklyActivityCounts
        else -> metrics.monthlyActivityCounts
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = BaddelhaPrimary)
                Text(
                    text = if (isArabic) "إحصائيات بدّلها الحية من قاعدة البيانات" else "Live Baddelha Database Metrics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        item {
            KpiGridRow(
                items = listOf(
                    Triple(if (isArabic) "إجمالي المستخدمين" else "Total Users", metrics.totalUsers.toString(), BaddelhaPrimary),
                    Triple(if (isArabic) "المستخدمون النشطون" else "Active Users", metrics.activeUsers.toString(), StatusSuccess),
                    Triple(if (isArabic) "جدد آخر 7 أيام" else "New (7d)", metrics.newUsersLast7Days.toString(), BaddelhaAccent)
                )
            )
        }
        item {
            KpiGridRow(
                items = listOf(
                    Triple(if (isArabic) "الموثقون" else "Verified", metrics.verifiedUsers.toString(), Color(0xFF2563EB)),
                    Triple(if (isArabic) "المحظورون" else "Banned", metrics.bannedUsers.toString(), StatusDanger),
                    Triple(if (isArabic) "طلبات الحذف" else "Deletions", metrics.deletionRequests.toString(), StatusWarning)
                )
            )
        }
        item {
            KpiGridRow(
                items = listOf(
                    Triple(if (isArabic) "كل الإعلانات" else "Listings", metrics.totalListings.toString(), BaddelhaPrimary),
                    Triple(if (isArabic) "التبادل" else "Barter", metrics.barterListings.toString(), BaddelhaPrimary),
                    Triple(if (isArabic) "البيع" else "Sale", metrics.saleListings.toString(), BaddelhaAccent)
                )
            )
        }
        item {
            KpiGridRow(
                items = listOf(
                    Triple(if (isArabic) "التبرعات" else "Donations", metrics.donationListings.toString(), DonationAccent),
                    Triple(if (isArabic) "السيارات" else "Cars", metrics.carListings.toString(), Color(0xFF0F766E)),
                    Triple(if (isArabic) "قيد المراجعة" else "Pending", metrics.pendingListings.toString(), StatusWarning)
                )
            )
        }
        item {
            KpiGridRow(
                items = listOf(
                    Triple(if (isArabic) "تبادلات مكتملة" else "Done Barters", metrics.completedBarters.toString(), StatusSuccess),
                    Triple(if (isArabic) "مبيعات مكتملة" else "Done Sales", metrics.completedSales.toString(), StatusSuccess),
                    Triple(if (isArabic) "عروض الشراء" else "Purchase Offers", metrics.purchaseOffersCount.toString(), BaddelhaAccent)
                )
            )
        }
        item {
            KpiGridRow(
                items = listOf(
                    Triple(if (isArabic) "بلاغات مفتوحة" else "Open Reports", metrics.openReportsCount.toString(), StatusDanger),
                    Triple(if (isArabic) "تذاكر الدعم" else "Open Tickets", metrics.openSupportTicketsCount.toString(), StatusWarning),
                    Triple(if (isArabic) "مرفوضة" else "Rejected", metrics.rejectedListings.toString(), StatusDanger)
                )
            )
        }

        // Interactive Compose Bar Chart (Daily / Weekly / Monthly)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) "نمو الإعلانات (رسم بياني حي)" else "Listings Activity Chart (Live)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0 to (if (isArabic) "يومي" else "Daily"),
                            1 to (if (isArabic) "أسبوعي" else "Weekly"),
                            2 to (if (isArabic) "شهري" else "Monthly")
                        ).forEach { (idx, label) ->
                            FilterChip(
                                selected = chartPeriod == idx,
                                onClick = { chartPeriod = idx },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BaddelhaPrimary,
                                    selectedLabelColor = BaddelhaWhite
                                )
                            )
                        }
                    }
                    if (chartData.isEmpty()) {
                        Text(
                            text = if (isArabic) "لا توجد بيانات نشاط مسجلة بعد" else "No recorded activity data yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        AdminBarChart(points = chartData)
                    }
                }
            }
        }

        // Top Governorates Distribution
        if (metrics.listingsByGovernorate.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isArabic) "أكثر المحافظات نشاطاً" else "Most Active Governorates",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val maxCount = metrics.listingsByGovernorate.maxOf { it.second }.coerceAtLeast(1)
                        metrics.listingsByGovernorate.take(8).forEach { (govId, count) ->
                            val govLabel = EgyptLocations.findById(govId).label(isArabic)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(govLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text("$count", style = MaterialTheme.typography.labelMedium, color = BaddelhaPrimary, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { count.toFloat() / maxCount.toFloat() },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = BaddelhaPrimary,
                                    trackColor = BaddelhaPrimaryContainer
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
private fun KpiGridRow(items: List<Triple<String, String, Color>>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (label, value, color) ->
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = color
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminBarChart(points: List<Pair<String, Int>>) {
    val maxVal = points.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    val barColor = BaddelhaPrimary
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val gap = 14f
            val barWidth = ((size.width - gap * (count + 1)) / count).coerceAtLeast(10f)
            points.forEachIndexed { idx, (_, value) ->
                val ratio = value.toFloat() / maxVal.toFloat()
                val barHeight = (size.height * 0.88f * ratio).coerceAtLeast(6f)
                val left = gap + idx * (barWidth + gap)
                val top = size.height - barHeight
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { (label, value) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("$value", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = BaddelhaPrimary)
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<AdminUserRow>,
    listings: List<Listing>,
    isArabic: Boolean,
    onManageUser: (targetUid: String, action: String, reason: String, banDays: Int) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") } // ALL, VERIFIED, BANNED, DELETION
    var actionDialog by remember { mutableStateOf<Triple<AdminUserRow, String, String>?>(null) }

    val listingCounts = remember(listings) { listings.groupingBy { it.ownerId }.eachCount() }

    val filtered = remember(users, search, filter) {
        val q = search.trim().lowercase()
        users.filter { row ->
            val p = row.profile
            val priv = row.privateUser
            val matchesFilter = when (filter) {
                "VERIFIED" -> p.verified
                "BANNED" -> priv?.accountStatus == "SUSPENDED"
                "DELETION" -> priv?.accountStatus == "DELETION_REQUESTED"
                else -> true
            }
            val matchesSearch = q.isEmpty() ||
                p.displayName.lowercase().contains(q) ||
                p.userId.lowercase().contains(q) ||
                priv?.email?.lowercase()?.contains(q) == true ||
                priv?.phone?.lowercase()?.contains(q) == true
            matchesFilter && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(if (isArabic) "ابحث بالاسم أو الهاتف أو البريد أو UID..." else "Search by name, phone, email, or UID...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_users_search")
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "ALL" to (if (isArabic) "الكل (${users.size})" else "All (${users.size})"),
                    "VERIFIED" to (if (isArabic) "موثّق" else "Verified"),
                    "BANNED" to (if (isArabic) "محظور" else "Banned"),
                    "DELETION" to (if (isArabic) "طلبات حذف" else "Deletion Req")
                ).forEach { (code, label) ->
                    item(key = code) {
                        FilterChip(
                            selected = filter == code,
                            onClick = { filter = code },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BaddelhaPrimary,
                                selectedLabelColor = BaddelhaWhite
                            )
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                BaddelhaEmptyState(
                    icon = Icons.Rounded.Group,
                    title = if (isArabic) "لا يوجد مستخدمون مطابقون" else "No matching users",
                    subtitle = ""
                )
            }
        } else {
            items(filtered, key = { it.profile.userId }) { row ->
                val p = row.profile
                val priv = row.privateUser
                val isBanned = priv?.accountStatus == "SUSPENDED"
                val userListingsCount = listingCounts[p.userId] ?: 0
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (isBanned) StatusDanger.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(p.displayName.ifBlank { p.userId.take(10) }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (p.verified) Icon(Icons.Rounded.Verified, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(16.dp))
                            }
                            if (isBanned) {
                                StatusPill(if (isArabic) "محظور" else "Banned", StatusDangerContainer, StatusDanger)
                            } else if (priv?.accountStatus == "DELETION_REQUESTED") {
                                StatusPill(if (isArabic) "طلب حذف" else "Del Req", StatusWarningContainer, StatusWarning)
                            }
                        }
                        Text(
                            text = listOfNotNull(
                                priv?.email?.takeIf { it.isNotBlank() },
                                priv?.phone?.takeIf { it.isNotBlank() },
                                EgyptLocations.findById(p.governorate).label(isArabic)
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isArabic) "الإعلانات: $userListingsCount · التبادلات: ${p.completedTrades} · UID: ${p.userId.take(10)}"
                            else "Listings: $userListingsCount · Trades: ${p.completedTrades} · UID: ${p.userId.take(10)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                OutlinedButton(
                                    onClick = { onManageUser(p.userId, if (p.verified) "UNVERIFY" else "VERIFY", "", 0) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (p.verified) (if (isArabic) "إلغاء التوثيق" else "Unverify") else (if (isArabic) "توثيق" else "Verify"))
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { actionDialog = Triple(row, "WARN", if (isArabic) "إرسال تحذير رسمي" else "Send Official Warning") },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isArabic) "تحذير" else "Warn")
                                }
                            }
                            if (isBanned) {
                                item {
                                    Button(
                                        onClick = { onManageUser(p.userId, "UNBAN", "Unbanned by Super Admin", 0) },
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text(if (isArabic) "فك الحظر" else "Unban") }
                                }
                            } else {
                                item {
                                    OutlinedButton(
                                        onClick = { actionDialog = Triple(row, "BAN_TEMP", if (isArabic) "حظر مؤقت (7 أيام)" else "Temp Ban (7d)") },
                                        border = BorderStroke(1.dp, StatusWarning),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) { Text(if (isArabic) "حظر 7 أيام" else "Ban 7d", color = StatusWarning) }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = { actionDialog = Triple(row, "BAN_PERM", if (isArabic) "حظر دائم" else "Permanent Ban") },
                                        border = BorderStroke(1.dp, StatusDanger),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Block, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isArabic) "حظر دائم" else "Perm Ban", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    actionDialog?.let { (row, action, title) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { actionDialog = null },
            title = { Text("$title · ${row.profile.displayName}") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(if (isArabic) "السبب / الملاحظة *" else "Reason / Note *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onManageUser(row.profile.userId, action, reason.trim(), if (action == "BAN_TEMP") 7 else 0)
                        actionDialog = null
                    },
                    enabled = reason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = if (action == "WARN") BaddelhaPrimary else StatusDanger)
                ) { Text(if (isArabic) "تنفيذ" else "Apply", color = BaddelhaWhite) }
            },
            dismissButton = {
                TextButton(onClick = { actionDialog = null }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}

@Composable
private fun AdminListingsModerationTab(
    listings: List<Listing>,
    isArabic: Boolean,
    onOpenListing: (String) -> Unit,
    onModerate: (listingId: String, action: String, reason: String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var visibleLimit by remember { mutableIntStateOf(25) }
    var reasonDialog by remember { mutableStateOf<Triple<Listing, String, String>?>(null) }

    val duplicateTitles = remember(listings) {
        listings.groupBy { it.title.trim().lowercase() }
            .filter { it.key.length >= 6 && it.value.size > 1 }
            .keys
    }

    val filtered = remember(listings, search, statusFilter) {
        val q = search.trim().lowercase()
        listings.filter { item ->
            val stOk = when (statusFilter) {
                "PENDING" -> item.parsedStatus == ListingStatus.PENDING_REVIEW || item.moderationStatus == "PENDING_REVIEW"
                "ACTIVE" -> item.parsedStatus == ListingStatus.ACTIVE
                "REJECTED" -> item.parsedStatus == ListingStatus.REJECTED || item.moderationStatus == "REJECTED"
                "CARS" -> item.category == "cars"
                "DUPLICATES" -> item.title.trim().lowercase() in duplicateTitles
                else -> true
            }
            val qOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.ownerName.lowercase().contains(q) ||
                item.id.lowercase().contains(q)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(if (isArabic) "ابحث في الإعلانات أو اسم المعلن..." else "Search listings or owner...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_listings_search")
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "ALL" to (if (isArabic) "الكل (${listings.size})" else "All (${listings.size})"),
                    "PENDING" to (if (isArabic) "قيد المراجعة" else "Pending"),
                    "ACTIVE" to (if (isArabic) "نشط" else "Active"),
                    "CARS" to (if (isArabic) "السيارات" else "Cars"),
                    "REJECTED" to (if (isArabic) "مرفوض" else "Rejected"),
                    "DUPLICATES" to (if (isArabic) "مكررة (${duplicateTitles.size})" else "Duplicates")
                ).forEach { (code, label) ->
                    item(key = code) {
                        FilterChip(
                            selected = statusFilter == code,
                            onClick = { statusFilter = code },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BaddelhaPrimary,
                                selectedLabelColor = BaddelhaWhite
                            )
                        )
                    }
                }
            }
        }

        items(filtered.take(visibleLimit), key = { it.id }) { item ->
            val isDuplicate = item.title.trim().lowercase() in duplicateTitles
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { onOpenListing(item.id) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        ListingStatusPill(status = item.parsedStatus, isArabic = isArabic)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${MarketplaceCategories.findById(item.category).label(isArabic)} · ${EgyptLocations.findById(item.governorate).label(isArabic)} · ${item.ownerName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (item.featured) {
                            StatusPill(if (isArabic) "مميز" else "Featured", BaddelhaAccentContainer, BaddelhaOnAccent)
                        }
                    }
                    if (isDuplicate) {
                        Text(
                            text = if (isArabic) "⚠ تنبيه: يوجد إعلان آخر بنفس العنوان (مشتبه بالتكرار)" else "⚠ Potential duplicate title detected",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWarning
                        )
                    }
                    if (item.approximateValueEgp > 0.0) {
                        Text(formatEgp(item.approximateValueEgp, isArabic), style = MaterialTheme.typography.labelMedium, color = BaddelhaPrimary, fontWeight = FontWeight.Bold)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            Button(
                                onClick = { onModerate(item.id, "APPROVE", "") },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isArabic) "موافقة" else "Approve")
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { reasonDialog = Triple(item, "REJECT", if (isArabic) "رفض الإعلان" else "Reject Listing") },
                                border = BorderStroke(1.dp, StatusDanger),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text(if (isArabic) "رفض" else "Reject", color = StatusDanger) }
                        }
                        item {
                            OutlinedButton(
                                onClick = { reasonDialog = Triple(item, "REQUEST_EDIT", if (isArabic) "طلب تعديل من المعلن" else "Request Edit") },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isArabic) "طلب تعديل" else "Edit Req")
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { onModerate(item.id, if (item.featured) "UNFEATURE" else "FEATURE", "") },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = BaddelhaAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (item.featured) (if (isArabic) "إلغاء التمييز" else "Unfeature") else (if (isArabic) "تمييز" else "Feature"))
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { onModerate(item.id, "HIDE", "Hidden by admin") },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isArabic) "إخفاء" else "Hide")
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { reasonDialog = Triple(item, "REMOVE", if (isArabic) "حذف الإعلان نهائياً" else "Remove Listing") },
                                border = BorderStroke(1.dp, StatusDanger),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isArabic) "حذف" else "Remove", color = StatusDanger)
                            }
                        }
                    }
                }
            }
        }

        if (filtered.size > visibleLimit) {
            item {
                OutlinedButton(
                    onClick = { visibleLimit += 25 },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isArabic) "عرض المزيد (${filtered.size - visibleLimit} متبقي)" else "Load More (${filtered.size - visibleLimit} left)")
                }
            }
        }
    }

    reasonDialog?.let { (item, action, title) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reasonDialog = null },
            title = { Text(title) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(if (isArabic) "السبب الواضح للمعلن *" else "Clear reason for owner *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onModerate(item.id, action, reason.trim())
                        reasonDialog = null
                    },
                    enabled = reason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = if (action == "REQUEST_EDIT") BaddelhaPrimary else StatusDanger)
                ) { Text(if (isArabic) "تأكيد" else "Confirm", color = BaddelhaWhite) }
            },
            dismissButton = {
                TextButton(onClick = { reasonDialog = null }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}
