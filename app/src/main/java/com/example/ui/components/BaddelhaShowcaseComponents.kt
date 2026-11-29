package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.EgyptLocations
import com.example.data.Listing
import com.example.data.ListingMode
import com.example.data.MarketplaceCategories
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaHeaderEnd
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaOnPrimaryContainer
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent
import com.example.ui.theme.DonationBackground
import com.example.ui.theme.DonationOnContainer
import com.example.ui.theme.StatusDanger
import com.google.firebase.Timestamp
import java.util.concurrent.TimeUnit

/**
 * Formats a Firestore timestamp into natural Arabic/English relative time
 * (e.g. "منذ يومين", "منذ 3 ساعات", "اليوم").
 */
fun formatRelativeTime(timestamp: Timestamp?, isArabic: Boolean): String {
    if (timestamp == null) return if (isArabic) "حديثاً" else "Just now"
    val diffMs = (System.currentTimeMillis() - timestamp.toDate().time).coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        minutes < 2 -> if (isArabic) "الآن" else "Just now"
        minutes < 60 -> if (isArabic) "منذ $minutes دقيقة" else "${minutes}m ago"
        hours < 24 -> if (isArabic) {
            when (hours) {
                1L -> "منذ ساعة"
                2L -> "منذ ساعتين"
                else -> "منذ $hours ساعات"
            }
        } else "${hours}h ago"
        days == 1L -> if (isArabic) "منذ يوم" else "Yesterday"
        days == 2L -> if (isArabic) "منذ يومين" else "2 days ago"
        days < 11L -> if (isArabic) "منذ $days أيام" else "$days days ago"
        else -> if (isArabic) "منذ $days يوم" else "$days days ago"
    }
}

/**
 * Signature BADDELHA curved top header bar: subtle emerald status-bar arch over a crisp
 * elevated white/surface title bar with centered heading, back icon, and optional actions.
 */
@Composable
fun BaddelhaCurvedTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    accentCapColor: Color = BaddelhaHeaderStart,
    actions: @Composable () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(accentCapColor)
            .statusBarsPadding()
    ) {
        Spacer(Modifier.height(6.dp))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .testTag("top_bar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 56.dp)
                )
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    actions()
                }
            }
        }
    }
}

/**
 * Custom Canvas rendering of the signature BADDELHA rounded-square swap emblem
 * (white arrow pointing right, warm gold arrow pointing left inside a deep emerald tile).
 */
@Composable
fun BaddelhaSwapEmblem(
    size: Dp = 64.dp,
    showBorder: Boolean = true,
    modifier: Modifier = Modifier
) {
    val startColor = BaddelhaHeaderStart
    val endColor = BaddelhaHeaderEnd
    val goldColor = BaddelhaAccent

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .then(
                if (showBorder) {
                    Modifier.border(
                        width = (size * 0.032f).coerceAtLeast(1.5.dp),
                        color = BaddelhaWhite.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(size * 0.28f)
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(size * 0.18f)) {
            val w = this.size.width
            val h = this.size.height
            val strokeW = (w * 0.14f).coerceAtLeast(2.2f)

            // Top arrow pointing RIGHT (pure white)
            val topY = h * 0.30f
            drawLine(
                color = BaddelhaWhite,
                start = Offset(w * 0.14f, topY),
                end = Offset(w * 0.82f, topY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            val topHead = Path().apply {
                moveTo(w * 0.62f, h * 0.12f)
                lineTo(w * 0.86f, topY)
                lineTo(w * 0.62f, h * 0.48f)
            }
            drawPath(
                path = topHead,
                color = BaddelhaWhite,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Bottom arrow pointing LEFT (warm gold #F5B942)
            val botY = h * 0.70f
            drawLine(
                color = goldColor,
                start = Offset(w * 0.86f, botY),
                end = Offset(w * 0.18f, botY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            val botHead = Path().apply {
                moveTo(w * 0.38f, h * 0.52f)
                lineTo(w * 0.14f, botY)
                lineTo(w * 0.38f, h * 0.88f)
            }
            drawPath(
                path = botHead,
                color = goldColor,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Iconic BADDELHA Splash / Welcome Hero Card with deep emerald gradient, subtle Egyptian
 * skyline silhouette (Pyramids, Cairo minarets & domes, palm silhouette), framed swap emblem,
 * wordmark, curved gold arc underline, and tagline.
 */
@Composable
fun BaddelhaEgyptianHeroBanner(
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val startColor = BaddelhaHeaderStart
    val endColor = BaddelhaHeaderEnd
    val goldColor = BaddelhaAccent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(startColor, endColor, Color(0xFF044943))
                )
            )
    ) {
        // Subtle Egyptian Skyline (Pyramids + Cairo Minarets + Domes) at the bottom
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .align(Alignment.BottomCenter)
        ) {
            val w = size.width
            val h = size.height
            val backSil = Color.White.copy(alpha = 0.08f)
            val frontSil = Color.White.copy(alpha = 0.13f)

            // Great Pyramids of Giza (left-center)
            val pyramid1 = Path().apply {
                moveTo(w * 0.05f, h)
                lineTo(w * 0.22f, h * 0.28f)
                lineTo(w * 0.39f, h)
                close()
            }
            val pyramid2 = Path().apply {
                moveTo(w * 0.26f, h)
                lineTo(w * 0.39f, h * 0.44f)
                lineTo(w * 0.52f, h)
                close()
            }
            val pyramidSmall = Path().apply {
                moveTo(w * 0.0f, h)
                lineTo(w * 0.09f, h * 0.56f)
                lineTo(w * 0.18f, h)
                close()
            }
            drawPath(pyramid1, color = frontSil)
            drawPath(pyramid2, color = backSil)
            drawPath(pyramidSmall, color = backSil)

            // Cairo Mosque Dome & Minarets (right)
            drawArc(
                color = frontSil,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(w * 0.64f, h * 0.48f),
                size = Size(w * 0.18f, h * 0.52f)
            )
            // Tall Minaret
            drawRoundRect(
                color = frontSil,
                topLeft = Offset(w * 0.83f, h * 0.20f),
                size = Size(w * 0.032f, h * 0.80f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Spire cap
            val spire = Path().apply {
                moveTo(w * 0.825f, h * 0.22f)
                lineTo(w * 0.846f, h * 0.08f)
                lineTo(w * 0.867f, h * 0.22f)
                close()
            }
            drawPath(spire, color = frontSil)

            // Second smaller minaret
            drawRoundRect(
                color = backSil,
                topLeft = Offset(w * 0.90f, h * 0.36f),
                size = Size(w * 0.028f, h * 0.64f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Ground band
            drawRect(
                color = frontSil,
                topLeft = Offset(0f, h * 0.86f),
                size = Size(w, h * 0.14f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 22.dp, bottom = 24.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BaddelhaSwapEmblem(size = 76.dp, showBorder = true)
            Text(
                text = "بدّلها",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = BaddelhaWhite
            )
            Text(
                text = "BADDELHA",
                style = MaterialTheme.typography.labelLarge,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Bold,
                color = BaddelhaWhite.copy(alpha = 0.92f)
            )
            // Signature curved warm gold arc underline
            Canvas(
                modifier = Modifier
                    .width(126.dp)
                    .height(10.dp)
            ) {
                val arcPath = Path().apply {
                    moveTo(0f, size.height * 0.85f)
                    quadraticTo(size.width * 0.5f, -size.height * 0.35f, size.width, size.height * 0.85f)
                }
                drawPath(
                    path = arcPath,
                    color = goldColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }
            Text(
                text = if (isArabic) "بدّل  ·  اشتري  ·  اتبرّع" else "Swap  ·  Buy  ·  Donate",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = BaddelhaWhite.copy(alpha = 0.95f)
            )
        }
    }
}

/**
 * Signature 2-column vertical product/donation card matching Screens 2 & 5 of the
 * BADDELHA visual showcase: full-bleed top photo, floating circular white heart button,
 * optional bright mint "مجاناً" overlay badge for donations, title, governorate pin,
 * and soft mode badge footer.
 */
@Composable
fun ListingGridCard(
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isDonation) DonationAccent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Photo Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                ListingPhotoBox(
                    photoUrl = listing.photoUrls.firstOrNull(),
                    category = category,
                    mode = listing.parsedMode,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                )

                // Floating circular white favorite button (48dp accessible hit zone)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .testTag("favorite_button_${listing.id}")
                        .clickable(onClick = onFavoriteClick)
                        .padding(8.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Surface(
                        shape = CircleShape,
                        color = BaddelhaWhite.copy(alpha = 0.94f),
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isArabic) "مفضلة" else "Favorite",
                                tint = if (isFavorite) StatusDanger else Color(0xFF475569),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                // Real Estate Deal Type overlay pill (Sale / Monthly Rent / Yearly Rent / Swap)
                val reDeal = if (!isDonation && listing.isRealEstateListing()) listing.parsedRealEstateDealType else null
                if (isDonation) {
                    Surface(
                        color = Color(0xFFBFF5DF),
                        shape = RoundedCornerShape(50),
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = if (isArabic) "مجاناً" else "Free",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0A5C3B),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                } else if (reDeal != null) {
                    val isRent = listing.isRentDeal()
                    Surface(
                        color = if (isRent) Color(0xFFFEF3C7) else BaddelhaPrimary,
                        shape = RoundedCornerShape(50),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = reDeal.shortBadge(isArabic),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isRent) Color(0xFF92400E) else BaddelhaWhite,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                if (!isDonation && listing.photoUrls.size > 1) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.52f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "+${listing.photoUrls.size - 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BaddelhaWhite,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            // Card Details Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = listing.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = BaddelhaPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = locationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (listing.isRealEstateListing()) {
                    val specParts = buildList {
                        listing.parsedPropertyType?.let { add(it.label(isArabic)) }
                        listing.areaSqm?.let { add(if (isArabic) "$it م²" else "$it m²") }
                        listing.roomsCount?.takeIf { it > 0 }?.let { add(if (isArabic) "$it غرف" else "$it BR") }
                    }
                    if (specParts.isNotEmpty()) {
                        Text(
                            text = specParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BaddelhaPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isDonation) {
                    Spacer(Modifier.height(2.dp))
                    val valueSuffix = listing.formatValueSuffix(isArabic)
                    val (pillBg, pillFg, pillIcon, pillLabel) = when (listing.parsedMode) {
                        ListingMode.BARTER_ONLY -> QuadBadge(
                            BaddelhaPrimaryContainer,
                            BaddelhaOnPrimaryContainer,
                            Icons.Rounded.SwapHoriz,
                            if (isArabic) "للتبادل" else "Barter"
                        )
                        ListingMode.PURCHASE_ONLY -> QuadBadge(
                            BaddelhaAccentContainer,
                            BaddelhaOnAccent,
                            Icons.Rounded.AccountBalanceWallet,
                            if (listing.approximateValueEgp > 0.0) {
                                formatEgp(listing.approximateValueEgp, isArabic) + valueSuffix
                            } else if (listing.isRentDeal()) {
                                if (isArabic) "عرض إيجار" else "Rent Offer"
                            } else if (isArabic) "عرض سعر" else "Offer Price"
                        )
                        ListingMode.BARTER_OR_PURCHASE -> QuadBadge(
                            BaddelhaPrimaryContainer,
                            BaddelhaOnPrimaryContainer,
                            Icons.Rounded.SwapHoriz,
                            when {
                                listing.isRentDeal() && listing.approximateValueEgp > 0.0 ->
                                    formatEgp(listing.approximateValueEgp, isArabic) + valueSuffix
                                listing.isRentDeal() -> if (isArabic) "إيجار · أو تبادل" else "Rent / Swap"
                                else -> if (isArabic) "للتبادل · أو سعر" else "Swap / Offer"
                            }
                        )
                        ListingMode.FREE_DONATION -> QuadBadge(
                            DonationBackground,
                            DonationOnContainer,
                            Icons.Rounded.VolunteerActivism,
                            if (isArabic) "مجاناً" else "Free"
                        )
                    }
                    Surface(
                        color = pillBg,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = pillIcon,
                                contentDescription = null,
                                tint = pillFg,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = pillLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = pillFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class QuadBadge(
    val bg: Color,
    val fg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String
)

/**
 * Botanical Hero Banner for "خيرك لغيرك" Donations (Screen 5):
 * Soft mint container with stylized translucent green leaf branches on both sides,
 * centered heart-in-hand emblem, bold Arabic title, and emotional tagline.
 */
@Composable
fun BotanicalDonationHeroCard(
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val leafColor = DonationAccent.copy(alpha = 0.24f)
    val leafStemColor = DonationAccent.copy(alpha = 0.32f)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = DonationBackground),
        border = BorderStroke(1.dp, DonationAccent.copy(alpha = 0.25f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Decorative botanical leaf branches on left & right edges
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height

                // Right botanical stem & leaves
                drawLine(
                    color = leafStemColor,
                    start = Offset(w * 0.96f, h * 0.92f),
                    end = Offset(w * 0.87f, h * 0.22f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawOval(
                    color = leafColor,
                    topLeft = Offset(w * 0.84f, h * 0.14f),
                    size = Size(w * 0.08f, h * 0.22f)
                )
                drawOval(
                    color = leafColor,
                    topLeft = Offset(w * 0.88f, h * 0.36f),
                    size = Size(w * 0.09f, h * 0.20f)
                )
                drawOval(
                    color = leafColor,
                    topLeft = Offset(w * 0.80f, h * 0.44f),
                    size = Size(w * 0.09f, h * 0.18f)
                )

                // Left botanical stem & leaves
                drawLine(
                    color = leafStemColor,
                    start = Offset(w * 0.04f, h * 0.94f),
                    end = Offset(w * 0.12f, h * 0.38f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
                drawOval(
                    color = leafColor,
                    topLeft = Offset(w * 0.08f, h * 0.32f),
                    size = Size(w * 0.08f, h * 0.22f)
                )
                drawOval(
                    color = leafColor,
                    topLeft = Offset(w * 0.02f, h * 0.52f),
                    size = Size(w * 0.09f, h * 0.20f)
                )
                drawOval(
                    color = leafColor,
                    topLeft = Offset(w * 0.11f, h * 0.58f),
                    size = Size(w * 0.08f, h * 0.17f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VolunteerActivism,
                    contentDescription = null,
                    tint = DonationAccent,
                    modifier = Modifier.size(38.dp)
                )
                Text(
                    text = if (isArabic) "خيرك لغيرك" else "Khairak Lighairak",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = DonationOnContainer,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isArabic) {
                        "حاجة أنت مش محتاجها\nممكن تفرق في حياة غيرك"
                    } else {
                        "Something you don't need\ncan change someone's life"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = DonationOnContainer.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Full-screen styled "تقديم عرض شراء" modal matching Screen 4 of the BADDELHA visual showcase:
 * curved top bar, listing preview card, EGP price input with "ج.م." suffix, optional message,
 * emerald send CTA, and soft mint negotiation-protection banner.
 */
@Composable
fun PurchaseOfferSheetDialog(
    listing: Listing,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSubmitOffer: (priceEgp: Double, note: String) -> Unit
) {
    val category = remember(listing.category) { MarketplaceCategories.findById(listing.category) }
    var priceText by remember {
        mutableStateOf(
            if (listing.approximateValueEgp > 0.0) listing.approximateValueEgp.toLong().toString() else ""
        )
    }
    var note by remember { mutableStateOf("") }
    val validPrice = (priceText.toDoubleOrNull() ?: 0.0) > 0.0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                val isRentOffer = listing.isRentDeal()
                BaddelhaCurvedTopBar(
                    title = if (isRentOffer) {
                        if (isArabic) "تقديم عرض إيجار" else "Submit Rent Offer"
                    } else {
                        if (isArabic) "تقديم عرض شراء" else "Submit Purchase Offer"
                    },
                    onBack = onDismiss
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Item Preview Card
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ListingPhotoBox(
                                photoUrl = listing.photoUrls.firstOrNull(),
                                category = category,
                                mode = listing.parsedMode,
                                modifier = Modifier
                                    .size(width = 88.dp, height = 74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = listing.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (listing.parsedMode == ListingMode.BARTER_OR_PURCHASE) {
                                        if (isArabic) "متاح للتبادل واستقبال عروض الشراء" else "Available for barter & purchase offers"
                                    } else {
                                        if (isArabic) "متاح لاستقبال عروض الشراء" else "Open for purchase price offers"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Price Input
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isRentOffer) {
                                if (isArabic) "قيمة الإيجار التي ترغب في تقديمها" else "Rent Amount You'd Like to Offer"
                            } else {
                                if (isArabic) "السعر الذي ترغب في تقديمه" else "Price You'd Like to Offer"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { raw ->
                                priceText = com.example.security.EgyptianPhoneValidator
                                    .normalizeDigits(raw)
                                    .filter { ch -> ch in '0'..'9' }
                                    .take(9)
                            },
                            placeholder = { Text(if (isRentOffer) "8000" else "4500") },
                            suffix = {
                                Text(
                                    text = (if (isArabic) "ج.م." else "EGP") + listing.formatValueSuffix(isArabic),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("purchase_price_input")
                        )
                    }

                    // Optional Message
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isArabic) "رسالة لصاحب الإعلان (اختياري)" else "Message to Owner (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        OutlinedTextField(
                            value = note,
                            onValueChange = { note = it },
                            placeholder = {
                                Text(
                                    if (isArabic) "هل المنتج متاح للمعاينة هذا الأسبوع؟" else "Is this item available for inspection this week?"
                                )
                            },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Primary Submit Button
                    Button(
                        onClick = {
                            val egp = priceText.toDoubleOrNull() ?: 0.0
                            if (egp > 0.0) onSubmitOffer(egp, note)
                        },
                        enabled = validPrice,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BaddelhaPrimary,
                            contentColor = BaddelhaWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("confirm_purchase_offer_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isRentOffer) {
                                if (isArabic) "إرسال عرض الإيجار" else "Send Rent Offer"
                            } else {
                                if (isArabic) "إرسال عرض الشراء" else "Send Purchase Offer"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Soft Mint Negotiation Info Box
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BaddelhaPrimaryContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = BaddelhaPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (isArabic) {
                                    "سيتم إرسال عرضك لصاحب الإعلان، ويمكنه قبوله أو رفضه أو التفاوض معك على سعر آخر. الدفع عند المعاينة والاستلام."
                                } else {
                                    "Your offer will be sent to the owner, who can accept, decline, or negotiate another price. Pay in person upon safe inspection."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = BaddelhaOnPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
