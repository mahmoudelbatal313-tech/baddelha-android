package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.functions.functions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.EgyptLocations
import com.example.data.FeatureFlags
import com.example.data.Governorate
import com.example.data.Listing
import com.example.data.ListingMode
import com.example.data.ListingStatus
import com.example.data.MarketplaceCategories
import com.example.data.MarketplaceCategory
import com.example.data.TrustBadge
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaHeaderEnd
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaOnPrimaryContainer
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaSecondary
import com.example.ui.theme.BaddelhaThemePreset
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent
import com.example.ui.theme.DonationBackground
import com.example.ui.theme.DonationOnContainer
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

fun formatEgp(amount: Double, isArabic: Boolean): String {
    val formatted = NumberFormat.getNumberInstance(Locale.US).format(amount.toLong())
    return if (isArabic) "$formatted ج.م" else "$formatted EGP"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BaddelhaTopAppBar(
    title: String,
    onBack: (() -> Unit)? = null,
    containerColor: Color = BaddelhaHeaderStart,
    contentColor: Color = BaddelhaWhite,
    actions: @Composable () -> Unit = {}
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("top_bar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = contentColor
                    )
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = containerColor,
            titleContentColor = contentColor,
            navigationIconContentColor = contentColor,
            actionIconContentColor = contentColor
        )
    )
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ModePill(mode: ListingMode, isArabic: Boolean, modifier: Modifier = Modifier) {
    val (bg, fg) = when (mode) {
        ListingMode.BARTER_ONLY -> BaddelhaPrimaryContainer to BaddelhaPrimary
        ListingMode.BARTER_OR_PURCHASE -> BaddelhaAccentContainer to BaddelhaOnAccent
        ListingMode.PURCHASE_ONLY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ListingMode.FREE_DONATION -> DonationBackground to DonationAccent
    }
    StatusPill(label = mode.label(isArabic), containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun ListingStatusPill(status: ListingStatus, isArabic: Boolean, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        ListingStatus.ACTIVE -> StatusSuccessContainer to StatusSuccess
        ListingStatus.RESERVED, ListingStatus.PENDING_REVIEW -> StatusWarningContainer to StatusWarning
        ListingStatus.COMPLETED, ListingStatus.SOLD, ListingStatus.SWAPPED, ListingStatus.DONATED ->
            BaddelhaPrimaryContainer to BaddelhaOnPrimaryContainer
        ListingStatus.DRAFT, ListingStatus.EXPIRED ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        ListingStatus.REJECTED, ListingStatus.REMOVED -> StatusDangerContainer to StatusDanger
    }
    StatusPill(label = status.label(isArabic), containerColor = bg, contentColor = fg, modifier = modifier)
}

/**
 * Unified tactile squircle icon container used throughout BADDELHA for crisp,
 * modern visual hierarchy across menu items, category emblems, and action tiles.
 */
@Composable
fun BaddelhaIconBadge(
    icon: ImageVector,
    tint: Color = BaddelhaPrimary,
    containerColor: Color = tint.copy(alpha = 0.13f),
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 13.dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        containerColor,
                        tint.copy(alpha = 0.06f)
                    )
                )
            )
            .border(1.dp, tint.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Interactive visual gallery of BADDELHA's 5 curated professional themes.
 */
@Composable
fun ThemePresetSelectorRow(
    selectedPresetName: String,
    isArabic: Boolean,
    onSelectPreset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePreset = BaddelhaThemePreset.fromRaw(selectedPresetName)
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(BaddelhaThemePreset.entries, key = { it.name }) { preset ->
            val selected = preset == activePreset
            val cardScale by animateFloatAsState(
                targetValue = if (selected) 1.03f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "theme_card_scale"
            )
            Card(
                onClick = { onSelectPreset(preset.name) },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        BaddelhaPrimaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    }
                ),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) preset.previewPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .width(136.dp)
                    .scale(cardScale)
                    .testTag("theme_preset_${preset.name}")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Miniature header swatch preview
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(preset.previewPrimary, preset.previewSecondary)
                                )
                            )
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterStart),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(preset.previewAccent)
                                    .border(1.5.dp, BaddelhaWhite.copy(alpha = 0.85f), CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(BaddelhaWhite.copy(alpha = 0.85f))
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(BaddelhaWhite),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = preset.previewPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = preset.title(isArabic),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = preset.subtitle(isArabic),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Quick Theme & Appearance picker dialog launched from the Home header palette icon.
 */
@Composable
fun ThemeQuickPickerDialog(
    currentThemeMode: String,
    currentThemePreset: String,
    isArabic: Boolean,
    onSelectMode: (String) -> Unit,
    onSelectPreset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            BaddelhaIconBadge(
                icon = Icons.Rounded.Palette,
                tint = BaddelhaPrimary,
                size = 46.dp,
                iconSize = 24.dp,
                cornerRadius = 15.dp
            )
        },
        title = {
            Text(
                text = if (isArabic) "ثيمات ومظهر بدّلها" else "Baddelha Themes & Mode",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = if (isArabic) "وضع الإضاءة" else "Display Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        Triple("SYSTEM", if (isArabic) "تلقائي" else "Auto", Icons.Rounded.SettingsBrightness),
                        Triple("LIGHT", if (isArabic) "فاتح" else "Light", Icons.Rounded.LightMode),
                        Triple("DARK", if (isArabic) "داكن" else "Dark", Icons.Rounded.DarkMode)
                    )
                    modes.forEach { (key, label, icon) ->
                        val active = currentThemeMode == key
                        FilterChip(
                            selected = active,
                            onClick = { onSelectMode(key) },
                            leadingIcon = {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BaddelhaPrimary,
                                selectedLabelColor = BaddelhaWhite,
                                selectedLeadingIconColor = BaddelhaWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_theme_mode_$key")
                        )
                    }
                }

                Text(
                    text = if (isArabic) "اختر الثيم الاحترافي" else "Choose Curated Theme",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ThemePresetSelectorRow(
                    selectedPresetName = currentThemePreset,
                    isArabic = isArabic,
                    onSelectPreset = onSelectPreset
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(if (isArabic) "تم" else "Done", color = BaddelhaWhite)
            }
        }
    )
}

/**
 * Renders user avatars reliably whether stored as an HTTPS Storage URL or compact data:image base64 URI,
 * with a clean brand-styled initial fallback.
 */
@Composable
fun UserAvatarCircle(
    avatarUrl: String?,
    displayName: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val decodedBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = avatarUrl) {
        value = if (!avatarUrl.isNullOrBlank() && avatarUrl.startsWith("data:image")) {
            withContext(Dispatchers.Default) {
                try {
                    val base64Part = avatarUrl.substringAfter("base64,", "")
                    if (base64Part.isNotEmpty()) {
                        val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    } else null
                } catch (_: OutOfMemoryError) {
                    null
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(BaddelhaPrimaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val avatarBmp = decodedBitmap
        when {
            avatarBmp != null -> {
                Image(
                    bitmap = avatarBmp,
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !avatarUrl.isNullOrBlank() && avatarUrl.startsWith("http") -> {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString()
                if (!initial.isNullOrBlank()) {
                    Text(
                        text = initial,
                        style = if (size >= 56.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BaddelhaPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = displayName,
                        tint = BaddelhaPrimary,
                        modifier = Modifier.size(size * 0.52f)
                    )
                }
            }
        }
    }
}

@Composable
fun TrustBadgesRow(
    badges: List<TrustBadge>,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    if (badges.isEmpty()) return
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(badges, key = { it.name }) { badge ->
            val (bg, fg, icon) = when (badge) {
                TrustBadge.VERIFIED_IDENTITY -> Triple(BaddelhaPrimaryContainer, BaddelhaPrimary, Icons.Rounded.Verified)
                TrustBadge.GENEROUS_DONOR -> Triple(DonationBackground, DonationAccent, Icons.Rounded.VolunteerActivism)
                TrustBadge.EXPERIENCED_TRADER -> Triple(BaddelhaAccentContainer, BaddelhaOnAccent, Icons.Rounded.WorkspacePremium)
                TrustBadge.TOP_RATED -> Triple(StatusWarningContainer, StatusWarning, Icons.Rounded.Star)
            }
            Surface(color = bg, shape = RoundedCornerShape(50)) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                    Text(
                        text = badge.label(isArabic),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fg
                    )
                }
            }
        }
    }
}

/**
 * Decodes legacy Base64 data URIs asynchronously on Dispatchers.Default so scrolling stays jank-free,
 * and loads Firebase Storage / HTTPS URLs via Coil AsyncImage.
 */
@Composable
fun ListingPhotoBox(
    photoUrl: String?,
    category: MarketplaceCategory,
    mode: ListingMode,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val decodedBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoUrl) {
        value = if (!photoUrl.isNullOrBlank() && photoUrl.startsWith("chat-private://")) {
            try {
                val response = Firebase.functions.getHttpsCallable("readPrivateChatImage").call(mapOf("path" to photoUrl.removePrefix("chat-private://"))).await()
                val encoded = (response.data as? Map<*, *>)?.get("base64") as? String ?: ""
                withContext(Dispatchers.Default) {
                    val bytes = Base64.decode(encoded, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        } else if (!photoUrl.isNullOrBlank() && photoUrl.startsWith("data:image")) {
            withContext(Dispatchers.Default) {
                try {
                    val base64Part = photoUrl.substringAfter("base64,", "")
                    if (base64Part.isNotEmpty()) {
                        val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    } else null
                } catch (_: OutOfMemoryError) {
                    null
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            null
        }
    }

    val gradientColors = if (mode == ListingMode.FREE_DONATION) {
        listOf(DonationBackground, DonationAccent.copy(alpha = 0.22f))
    } else {
        listOf(BaddelhaPrimary.copy(alpha = 0.16f), BaddelhaHeaderEnd.copy(alpha = 0.10f))
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(gradientColors)),
        contentAlignment = Alignment.Center
    ) {
        val photoBmp = decodedBitmap
        when {
            photoBmp != null -> {
                Image(
                    bitmap = photoBmp,
                    contentDescription = category.nameAr,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !photoUrl.isNullOrBlank() && photoUrl.startsWith("http") -> {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = category.nameAr,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(8.dp)
                ) {
                    Icon(
                        imageVector = if (mode == ListingMode.FREE_DONATION) {
                            Icons.Rounded.VolunteerActivism
                        } else {
                            category.icon
                        },
                        contentDescription = null,
                        tint = if (mode == ListingMode.FREE_DONATION) DonationAccent else BaddelhaPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }
    }
}

/**
 * Multi-photo swipeable HorizontalPager gallery with counter badge, indicator dots,
 * and tap-to-open Full-Screen Lightbox Dialog.
 */
@Composable
fun ListingPhotoCarousel(
    photoUrls: List<String>,
    category: MarketplaceCategory,
    mode: ListingMode,
    modifier: Modifier = Modifier
) {
    var lightboxStartPage by remember { mutableStateOf<Int?>(null) }

    if (photoUrls.isEmpty()) {
        ListingPhotoBox(
            photoUrl = null,
            category = category,
            mode = mode,
            modifier = modifier
        )
        return
    }

    val pagerState = rememberPagerState(pageCount = { photoUrls.size })

    Box(modifier = modifier.clip(RoundedCornerShape(18.dp))) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { lightboxStartPage = page }
                    .testTag("listing_carousel_photo_$page")
            ) {
                ListingPhotoBox(
                    photoUrl = photoUrls[page],
                    category = category,
                    mode = mode,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Photo count & zoom hint badge
        Surface(
            color = Color.Black.copy(alpha = 0.56f),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = BaddelhaWhite, modifier = Modifier.size(14.dp))
                Text(
                    text = "${pagerState.currentPage + 1}/${photoUrls.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BaddelhaWhite
                )
            }
        }

        if (photoUrls.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(photoUrls.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .size(if (active) 9.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) BaddelhaAccent else BaddelhaWhite.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }

    lightboxStartPage?.let { initialPage ->
        PhotoLightboxDialog(
            photoUrls = photoUrls,
            initialPage = initialPage,
            category = category,
            mode = mode,
            onDismiss = { lightboxStartPage = null }
        )
    }
}

@Composable
fun PhotoLightboxDialog(
    photoUrls: List<String>,
    initialPage: Int = 0,
    category: MarketplaceCategory = MarketplaceCategories.activeCategories.first(),
    mode: ListingMode = ListingMode.BARTER_OR_PURCHASE,
    onDismiss: () -> Unit
) {
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, (photoUrls.size - 1).coerceAtLeast(0)),
        pageCount = { photoUrls.size.coerceAtLeast(1) }
    )
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ListingPhotoBox(
                        photoUrl = photoUrls.getOrNull(page),
                        category = category,
                        mode = mode,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = BaddelhaWhite)
            }

            if (photoUrls.size > 1) {
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${photoUrls.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = BaddelhaWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ListingCard(
    listing: Listing,
    isArabic: Boolean,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = remember(listing.category) { MarketplaceCategories.findById(listing.category) }
    val gov = remember(listing.governorate) { EgyptLocations.findById(listing.governorate) }
    val isDonation = listing.parsedMode == ListingMode.FREE_DONATION
    val locationLabel = if (listing.showDistrict && listing.district.isNotBlank()) {
        "${gov.label(isArabic)} · ${listing.district}"
    } else {
        gov.label(isArabic)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("listing_card_${listing.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDonation) DonationBackground.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDonation) DonationAccent.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                ListingPhotoBox(
                    photoUrl = listing.photoUrls.firstOrNull(),
                    category = category,
                    mode = listing.parsedMode,
                    modifier = Modifier.size(96.dp)
                )
                if (listing.photoUrls.size > 1) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = "+${listing.photoUrls.size - 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BaddelhaWhite,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    ModePill(mode = listing.parsedMode, isArabic = isArabic)
                    IconButton(
                        onClick = onFavoriteClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("favorite_button_${listing.id}")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isArabic) "مفضلة" else "Favorite",
                            tint = if (isFavorite) StatusDanger else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = listing.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = BaddelhaPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = locationLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (listing.isRealEstateListing()) {
                    val specSummary = buildList {
                        listing.parsedRealEstateDealType?.let { add(it.shortBadge(isArabic)) }
                        listing.parsedPropertyType?.let { add(it.label(isArabic)) }
                        listing.areaSqm?.let { add(if (isArabic) "$it م²" else "$it m²") }
                        listing.roomsCount?.takeIf { it > 0 }?.let { add(if (isArabic) "$it غرف" else "$it BR") }
                    }.joinToString(" · ")
                    if (specSummary.isNotBlank()) {
                        Text(
                            text = specSummary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BaddelhaPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isDonation -> if (isArabic) "مجاني · خيرك لغيرك" else "Free · Donation"
                            listing.approximateValueEgp > 0.0 -> {
                                val prefix = when {
                                    listing.isRentDeal() -> if (isArabic) "الإيجار: " else "Rent: "
                                    isArabic -> "قيمة تقريبية: "
                                    else -> "Approx: "
                                }
                                prefix + formatEgp(listing.approximateValueEgp, isArabic) + listing.formatValueSuffix(isArabic)
                            }
                            else -> if (isArabic) "اقترح تبديل أو سعر" else "Open for barter/offers"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDonation) DonationOnContainer else BaddelhaPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (listing.parsedStatus != ListingStatus.ACTIVE) {
                        Spacer(Modifier.width(6.dp))
                        ListingStatusPill(status = listing.parsedStatus, isArabic = isArabic)
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryStrip(
    selectedCategoryId: String?,
    isArabic: Boolean,
    onSelectCategory: (String?) -> Unit,
    modifier: Modifier = Modifier,
    featureFlags: FeatureFlags = FeatureFlags(),
    includeAllChip: Boolean = true
) {
    val visibleCategories = remember(featureFlags) {
        buildList {
            addAll(MarketplaceCategories.activeCategories)
            if (featureFlags.carsEnabled) {
                MarketplaceCategories.controlledFlaggedCategories
                    .firstOrNull { it.id == "cars" }
                    ?.let { add(it.copy(nameAr = "سيارات", nameEn = "Cars", isFeatureFlagged = false)) }
            }
            if (featureFlags.realEstateEnabled) {
                MarketplaceCategories.controlledFlaggedCategories
                    .firstOrNull { it.id == "real_estate" }
                    ?.let { add(it.copy(nameAr = "شقق وعقارات", nameEn = "Real Estate", isFeatureFlagged = false)) }
            }
        }
    }

    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (includeAllChip) {
            item {
                val selected = selectedCategoryId == null
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .width(66.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectCategory(null) }
                        .padding(vertical = 2.dp)
                        .testTag("category_chip_all")
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) BaddelhaPrimary else BaddelhaPrimaryContainer.copy(alpha = 0.65f),
                        border = if (selected) BorderStroke(2.dp, BaddelhaPrimary) else null,
                        shadowElevation = if (selected) 3.dp else 0.dp,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = if (isArabic) "الكل" else "All",
                                tint = if (selected) BaddelhaWhite else BaddelhaPrimary,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isArabic) "الكل" else "All",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) BaddelhaPrimary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        items(visibleCategories, key = { it.id }) { cat ->
            val selected = selectedCategoryId == cat.id
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .width(68.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        if (includeAllChip) {
                            onSelectCategory(if (selected) null else cat.id)
                        } else {
                            onSelectCategory(cat.id)
                        }
                    }
                    .padding(vertical = 2.dp)
                    .testTag("category_chip_${cat.id}")
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) BaddelhaPrimary else cat.accentColor.copy(alpha = 0.14f),
                    border = if (selected) BorderStroke(2.dp, BaddelhaPrimary) else BorderStroke(1.dp, cat.accentColor.copy(alpha = 0.18f)),
                    shadowElevation = if (selected) 3.dp else 0.dp,
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = cat.label(isArabic),
                            tint = if (selected) BaddelhaWhite else cat.accentColor,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
                Text(
                    text = cat.label(isArabic),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) BaddelhaPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun DisabledFeatureFlaggedStrip(
    isArabic: Boolean,
    modifier: Modifier = Modifier,
    featureFlags: FeatureFlags = FeatureFlags()
) {
    val stillDisabled = remember(featureFlags) {
        MarketplaceCategories.controlledFlaggedCategories.filter { cat ->
            when (cat.id) {
                "cars" -> !featureFlags.carsEnabled
                "real_estate" -> !featureFlags.realEstateEnabled
                else -> true
            }
        }
    }
    if (stillDisabled.isEmpty()) return

    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(stillDisabled, key = { it.id }) { flagged ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = flagged.label(isArabic),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun BaddelhaEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.SwapHoriz,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BaddelhaIconBadge(
                icon = icon,
                tint = BaddelhaPrimary,
                size = 62.dp,
                iconSize = 30.dp,
                cornerRadius = 18.dp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                    modifier = Modifier.testTag("empty_state_action_button")
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * Egyptian Geographic Picker preserving full backward compatibility while leveraging the
 * 3-level searchable EgyptLocationPickerDialog (27 Governorates -> Markaz/City -> Village/Area).
 */
@Composable
fun GovernoratePickerDialog(
    currentGovernorateId: String?,
    isArabic: Boolean,
    allowAllEgypt: Boolean,
    onSelect: (governorateId: String?, defaultDistrict: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!allowAllEgypt) {
        EgyptLocationPickerDialog(
            isArabic = isArabic,
            initialGovernorateId = currentGovernorateId,
            allowSelectGovernorateOnly = false,
            onDismiss = onDismiss,
            onSelected = { sel ->
                val combined = listOfNotNull(sel.cityNameAr, sel.areaNameAr)
                    .filter { it.isNotBlank() }
                    .joinToString(" - ")
                    .ifBlank { EgyptLocations.findById(sel.governorateId).districtsAr.firstOrNull().orEmpty() }
                onSelect(sel.governorateId, combined)
                onDismiss()
            }
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedGovId by remember { mutableStateOf(currentGovernorateId) }
    val filteredGovs = remember(searchQuery) {
        val q = EgyptLocations.normalizeSearch(searchQuery)
        if (q.isEmpty()) EgyptLocations.governorates
        else EgyptLocations.governorates.filter { gov ->
            EgyptLocations.normalizeSearch(gov.nameAr).contains(q) ||
                EgyptLocations.normalizeSearch(gov.nameEn).contains(q) ||
                gov.cities.any { c ->
                    EgyptLocations.normalizeSearch(c.nameAr).contains(q) ||
                        EgyptLocations.normalizeSearch(c.nameEn).contains(q)
                }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isArabic) "اختر المحافظة (27 محافظة)" else "Select Governorate (27)",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (isArabic) "ابحث عن محافظة أو مدينة..." else "Search governorate or city...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (searchQuery.isBlank()) {
                        item {
                            Surface(
                                onClick = {
                                    onSelect(null, "")
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selectedGovId == null) BaddelhaPrimaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gov_option_all")
                            ) {
                                Text(
                                    text = if (isArabic) "كل محافظات مصر" else "All of Egypt",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selectedGovId == null) BaddelhaPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                    items(filteredGovs, key = { it.id }) { gov ->
                        val isSelected = selectedGovId == gov.id
                        Surface(
                            onClick = {
                                selectedGovId = gov.id
                                onSelect(gov.id, gov.districtsAr.firstOrNull().orEmpty())
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) BaddelhaPrimaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gov_option_${gov.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = gov.label(isArabic),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) BaddelhaPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isArabic) "${gov.cities.size} مركز/حي" else "${gov.cities.size} areas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إغلاق" else "Close")
            }
        }
    )
}
