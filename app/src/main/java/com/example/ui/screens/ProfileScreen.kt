package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.EgyptLocations
import com.example.data.SmartMatchingEngine
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.BaddelhaIconBadge
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.GovernoratePickerDialog
import com.example.ui.components.ThemePresetSelectorRow
import com.example.ui.components.TrustBadgesRow
import com.example.ui.components.UserAvatarCircle
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent
import com.example.ui.theme.StatusDanger
import java.util.Locale

@Composable
fun ProfileScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    isVerifiedSuperAdmin: Boolean = false,
    onOpenMyListings: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenWishlist: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSafetyCenter: () -> Unit,
    onOpenSupportCenter: () -> Unit = {},
    onOpenLegalPolicies: () -> Unit = {},
    onOpenAdminDashboard: () -> Unit,
    onOpenDeleteAccount: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val privateUserState by viewModel.privateUserState.collectAsStateWithLifecycle()
    val isAdmin = isVerifiedSuperAdmin
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val wishlistState by viewModel.wishlistState.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val themePreset by viewModel.themePreset.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val priv = (privateUserState as? UiState.Success)?.data
    val myListingsCount = (myListingsState as? UiState.Success)?.data?.size ?: 0
    val favoritesCount = (favoritesState as? UiState.Success)?.data?.size ?: 0
    val wishlistCount = (wishlistState as? UiState.Success)?.data?.size ?: 0
    val liveRating = remember(reviewsState, profile) {
        viewModel.computeLiveRating(viewModel.currentUserId, profile)
    }

    var showEditDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for Profile Avatar
    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadAvatarAndSave(context, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("profile_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isArabic) "حسابي" else "My Profile"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile Hero Card with Live Avatar Upload
            item {
                val gov = EgyptLocations.findById(profile?.governorate ?: "cairo")
                val avatarUrl = profile?.avatarUrl ?: viewModel.currentUserAvatar
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.2f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("profile_avatar_button")
                                    .clickable {
                                        avatarPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                            ) {
                                val fallbackName = if (isArabic) "عضو بدّلها" else "Baddelha Member"
                                UserAvatarCircle(
                                    avatarUrl = avatarUrl,
                                    displayName = profile?.displayName ?: viewModel.currentUserDisplayName.ifBlank { fallbackName },
                                    size = 64.dp
                                )
                                Surface(
                                    color = BaddelhaPrimary,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .align(Alignment.BottomEnd)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Change avatar", tint = BaddelhaWhite, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = profile?.displayName ?: viewModel.currentUserDisplayName.ifBlank { if (isArabic) "عضو بدّلها" else "Baddelha Member" },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (profile?.verified == true) {
                                        Icon(Icons.Rounded.Verified, contentDescription = "Verified", tint = BaddelhaPrimary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                val fallbackDistrict = if (isArabic) "مدينة نصر" else "Nasr City"
                                Text(
                                    text = "${gov.label(isArabic)} · ${profile?.district?.ifBlank { fallbackDistrict } ?: fallbackDistrict}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val bio = profile?.bio
                                if (!bio.isNullOrBlank()) {
                                    Text(
                                        text = bio,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("edit_profile_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }

                        val trustBadges = remember(profile, liveRating) {
                            SmartMatchingEngine.computeTrustBadges(profile, liveRating.first, liveRating.second)
                        }
                        if (trustBadges.isNotEmpty()) {
                            TrustBadgesRow(badges = trustBadges, isArabic = isArabic)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            StatPill(
                                value = "${profile?.completedTrades ?: 0}",
                                label = if (isArabic) "تبادلات" else "Trades"
                            )
                            StatPill(
                                value = "${profile?.completedDonations ?: 0}",
                                label = if (isArabic) "تبرّعات" else "Donations",
                                highlightColor = DonationAccent
                            )
                            StatPill(
                                value = if (liveRating.second > 0L) String.format(Locale.US, "%.1f ★", liveRating.first) else "—",
                                label = if (isArabic) "التقييم (${liveRating.second})" else "Rating (${liveRating.second})"
                            )
                        }
                    }
                }
            }

            // Navigation Menu Links
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        ProfileMenuRow(
                            icon = Icons.Rounded.Inventory2,
                            iconTint = BaddelhaPrimary,
                            title = if (isArabic) "إعلاناتي ($myListingsCount)" else "My Listings ($myListingsCount)",
                            onClick = onOpenMyListings,
                            testTag = "profile_my_listings"
                        )
                        ProfileMenuRow(
                            icon = Icons.Rounded.Favorite,
                            iconTint = Color(0xFFE11D48),
                            title = if (isArabic) "المفضلة ($favoritesCount)" else "Favorites ($favoritesCount)",
                            onClick = onOpenFavorites,
                            testTag = "profile_favorites"
                        )
                        ProfileMenuRow(
                            icon = Icons.Rounded.Bookmark,
                            iconTint = Color(0xFFD97706),
                            title = if (isArabic) "قائمة الاحتياجات للتوافق الذكي ($wishlistCount)" else "Smart Matching Wishlist ($wishlistCount)",
                            onClick = onOpenWishlist,
                            testTag = "profile_wishlist"
                        )
                        ProfileMenuRow(
                            icon = Icons.Rounded.Notifications,
                            iconTint = Color(0xFF0284C7),
                            title = if (isArabic) "الإشعارات" else "Notifications",
                            onClick = onOpenNotifications,
                            testTag = "profile_notifications"
                        )
                        ProfileMenuRow(
                            icon = Icons.Rounded.Shield,
                            iconTint = Color(0xFF15803D),
                            title = if (isArabic) "مركز الأمان والخصوصية" else "Security Center",
                            onClick = onOpenSafetyCenter,
                            testTag = "profile_safety"
                        )
                        ProfileMenuRow(
                            icon = Icons.Rounded.SupportAgent,
                            iconTint = Color(0xFF0F766E),
                            title = if (isArabic) "مركز الدعم والمساعدة" else "Help & Support Center",
                            onClick = onOpenSupportCenter,
                            testTag = "profile_support_center"
                        )
                        ProfileMenuRow(
                            icon = Icons.Rounded.Gavel,
                            iconTint = Color(0xFF64748B),
                            title = if (isArabic) "السياسات والخصوصية" else "Legal Policies & Privacy",
                            onClick = onOpenLegalPolicies,
                            testTag = "profile_legal_policies"
                        )
                        if (isAdmin) {
                            ProfileMenuRow(
                                icon = Icons.Rounded.AdminPanelSettings,
                                iconTint = Color(0xFF4F46E5),
                                title = if (isArabic) "لوحة التحكم" else "Control Panel",
                                onClick = onOpenAdminDashboard,
                                testTag = "profile_admin"
                            )
                        }
                    }
                }
            }

            // Appearance (Dark/Light/System), Language & Privacy Controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isArabic) "المظهر واللغة والخصوصية" else "Appearance, Language & Privacy",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = BaddelhaPrimary)
                            Text(if (isArabic) "مظهر التطبيق" else "App Theme", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val options = listOf(
                                Triple("SYSTEM", if (isArabic) "تلقائي" else "System", Icons.Rounded.SettingsBrightness),
                                Triple("LIGHT", if (isArabic) "فاتح" else "Light", Icons.Rounded.LightMode),
                                Triple("DARK", if (isArabic) "داكن" else "Dark", Icons.Rounded.DarkMode)
                            )
                            options.forEach { (key, label, modeIcon) ->
                                FilterChip(
                                    selected = themeMode == key,
                                    onClick = { viewModel.setThemeMode(key) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = modeIcon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BaddelhaPrimary,
                                        selectedLabelColor = BaddelhaWhite,
                                        selectedLeadingIconColor = BaddelhaWhite
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_chip_$key")
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = BaddelhaPrimary)
                            Text(
                                text = if (isArabic) "ثيمات بدّلها الاحترافية" else "Curated Pro Themes",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        ThemePresetSelectorRow(
                            selectedPresetName = themePreset,
                            isArabic = isArabic,
                            onSelectPreset = { viewModel.setThemePreset(it) }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Language, contentDescription = null, tint = BaddelhaPrimary)
                                Text(if (isArabic) "اللغة العربية (RTL)" else "Arabic Language (RTL)")
                            }
                            Switch(
                                checked = isArabic,
                                onCheckedChange = { viewModel.setLanguage(it) },
                                modifier = Modifier.testTag("profile_arabic_switch")
                            )
                        }
                        if (priv != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "إظهار المنطقة في الإعلانات (بدون عنوان دقيق)" else "Show district (never exact street)",
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = priv.showLocationDistrict,
                                    onCheckedChange = {
                                        viewModel.updatePrivacy(it, priv.allowPurchaseOffers, priv.notificationsEnabled)
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "استقبال عروض الشراء" else "Allow purchase offers",
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = priv.allowPurchaseOffers,
                                    onCheckedChange = {
                                        viewModel.updatePrivacy(priv.showLocationDistrict, it, priv.notificationsEnabled)
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "تفعيل الإشعارات الفورية" else "Enable real-time notifications",
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = priv.notificationsEnabled,
                                    onCheckedChange = {
                                        viewModel.updatePrivacy(priv.showLocationDistrict, priv.allowPurchaseOffers, it)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Sign Out & Account Deletion
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isArabic) "تسجيل الخروج" else "Sign Out")
                    }

                    TextButton(
                        onClick = onOpenDeleteAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_delete_account_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusDanger)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isArabic) "حذف الحساب نهائياً" else "Delete Account Permanently",
                            color = StatusDanger
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var displayName by remember(profile) { mutableStateOf(profile?.displayName ?: viewModel.currentUserDisplayName) }
        var govId by remember(profile) { mutableStateOf(profile?.governorate ?: "cairo") }
        var district by remember(profile) { mutableStateOf(profile?.district ?: "مدينة نصر") }
        var bio by remember(profile) { mutableStateOf(profile?.bio.orEmpty()) }
        var showGovPicker by remember { mutableStateOf(false) }

        if (showGovPicker) {
            GovernoratePickerDialog(
                currentGovernorateId = govId,
                isArabic = isArabic,
                allowAllEgypt = false,
                onSelect = { selected, pickedDist ->
                    if (selected != null) {
                        govId = selected
                        district = pickedDist
                    }
                },
                onDismiss = { showGovPicker = false }
            )
        }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(if (isArabic) "تعديل الملف الشخصي" else "Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text(if (isArabic) "الاسم المعروض" else "Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { showGovPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(EgyptLocations.findById(govId).label(isArabic))
                    }
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it },
                        label = { Text(if (isArabic) "المنطقة / الحي" else "District") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text(if (isArabic) "نبذة مختصرة" else "Short Bio") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateProfileDetails(
                            displayName = displayName,
                            governorateId = govId,
                            district = district,
                            bio = bio,
                            categories = profile?.preferredCategories.orEmpty()
                        )
                        showEditDialog = false
                    },
                    enabled = displayName.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "حفظ" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}

@Composable
private fun StatPill(
    value: String,
    label: String,
    highlightColor: androidx.compose.ui.graphics.Color = BaddelhaPrimary
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = highlightColor)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    iconTint: Color = BaddelhaPrimary,
    title: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            BaddelhaIconBadge(
                icon = icon,
                tint = iconTint,
                size = 38.dp,
                iconSize = 20.dp,
                cornerRadius = 12.dp
            )
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
