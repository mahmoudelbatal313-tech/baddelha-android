package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ListingMode
import com.example.data.MarketplaceCategory
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaOnPrimaryContainer
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaRose
import com.example.ui.theme.BaddelhaRoseContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent
import com.example.ui.theme.DonationBackground
import com.example.ui.theme.DonationOnContainer

/**
 * Reusable elevated Material 3 form section wrapper for the Post New Item screen.
 */
@Composable
fun PostSectionCard(
    title: String,
    icon: ImageVector,
    iconTint: Color = BaddelhaPrimary,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    BaddelhaIconBadge(
                        icon = icon,
                        tint = iconTint,
                        size = 36.dp,
                        iconSize = 19.dp,
                        cornerRadius = 11.dp
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                trailing?.invoke()
            }
            content()
        }
    }
}

/**
 * Prominent 3-option Trade Type selector (Barter, Sell, Donate) with tactile
 * icon badges and an inline option under Barter to also welcome cash purchase offers.
 */
@Composable
fun TradeTypeSelectorCard(
    selectedMode: ListingMode,
    allowPurchaseOffersPref: Boolean,
    isArabic: Boolean,
    onModeChanged: (ListingMode) -> Unit
) {
    val isBarterSelected = selectedMode == ListingMode.BARTER_ONLY || selectedMode == ListingMode.BARTER_OR_PURCHASE
    val isSellSelected = selectedMode == ListingMode.PURCHASE_ONLY
    val isDonateSelected = selectedMode == ListingMode.FREE_DONATION

    PostSectionCard(
        title = if (isArabic) "نوع الإعلان" else "Listing Type",
        icon = when {
            isDonateSelected -> Icons.Rounded.VolunteerActivism
            isSellSelected -> Icons.Rounded.AccountBalanceWallet
            else -> Icons.Rounded.SwapHoriz
        },
        iconTint = when {
            isDonateSelected -> BaddelhaRose
            isSellSelected -> BaddelhaAccent
            else -> BaddelhaPrimary
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TradeTypeTile(
                title = if (isArabic) "التبادل" else "Barter",
                subtitle = if (isArabic) "استبدال بمنتج آخر" else "Swap for item",
                icon = Icons.Rounded.SwapHoriz,
                accentColor = BaddelhaPrimary,
                containerColor = BaddelhaPrimaryContainer,
                labelColor = BaddelhaOnPrimaryContainer,
                selected = isBarterSelected,
                onClick = {
                    val next = if (allowPurchaseOffersPref) {
                        ListingMode.BARTER_OR_PURCHASE
                    } else {
                        ListingMode.BARTER_ONLY
                    }
                    onModeChanged(next)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_mode_BARTER_ONLY")
            )
            TradeTypeTile(
                title = if (isArabic) "عروض الشراء" else "Sell",
                subtitle = if (isArabic) "استقبال عروض سعر" else "Cash offers",
                icon = Icons.Rounded.AccountBalanceWallet,
                accentColor = BaddelhaAccent,
                containerColor = BaddelhaAccentContainer,
                labelColor = BaddelhaOnAccent,
                selected = isSellSelected,
                onClick = { onModeChanged(ListingMode.PURCHASE_ONLY) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_mode_PURCHASE_ONLY")
            )
            TradeTypeTile(
                title = if (isArabic) "التبرّع" else "Donate",
                subtitle = if (isArabic) "مجاناً" else "100% Free",
                icon = if (isDonateSelected) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                accentColor = BaddelhaRose,
                containerColor = BaddelhaRoseContainer,
                labelColor = BaddelhaRose,
                selected = isDonateSelected,
                onClick = { onModeChanged(ListingMode.FREE_DONATION) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_mode_FREE_DONATION")
            )
        }

        // Inline toggle under Barter to also accept cash purchase offers (BARTER_OR_PURCHASE)
        AnimatedVisibility(visible = isBarterSelected) {
            Surface(
                color = BaddelhaPrimaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "قبول عروض الشراء أيضاً" else "Also accept cash purchase offers",
                            style = MaterialTheme.typography.labelLarge,
                            color = BaddelhaOnPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isArabic) {
                                "يتيح للمستخدمين اقتراح تبديل أو تقديم عرض سعر"
                            } else {
                                "Lets buyers propose either a barter swap or a cash price"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = selectedMode == ListingMode.BARTER_OR_PURCHASE,
                        onCheckedChange = { acceptCash ->
                            onModeChanged(
                                if (acceptCash) ListingMode.BARTER_OR_PURCHASE else ListingMode.BARTER_ONLY
                            )
                        },
                        modifier = Modifier.testTag("add_mode_BARTER_OR_PURCHASE")
                    )
                }
            }
        }

        if (!allowPurchaseOffersPref && (selectedMode == ListingMode.PURCHASE_ONLY || selectedMode == ListingMode.BARTER_OR_PURCHASE)) {
            Text(
                text = if (isArabic) {
                    "ملاحظة: أنت عطّلت عروض الشراء في إعدادات الخصوصية. يمكنك التبديل لوضع «تبديل فقط» أو تفعيلها من حسابي."
                } else {
                    "Note: Purchase offers are disabled in your privacy settings. Switch to Barter Only or update Profile settings."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = isDonateSelected) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DonationBackground,
                border = BorderStroke(1.dp, DonationAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolunteerActivism,
                        contentDescription = null,
                        tint = DonationAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isArabic) {
                            "خيرك لغيرك: إعلانات التبرّع مجانية بالكامل ولا تقبل أي عروض مالية أو تبديل."
                        } else {
                            "Khairak Lighairak: Donations are 100% free and never allow financial or barter offers."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = DonationOnContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun TradeTypeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    labelColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "trade_tile_scale"
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .scale(scale)
            .height(132.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) containerColor else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else accentColor.copy(alpha = 0.85f),
                modifier = Modifier.size(28.dp)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) labelColor else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            // Radio circle indicator at the bottom matching Screen 6
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .border(
                        width = if (selected) 2.dp else 1.5.dp,
                        color = if (selected) accentColor else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
            }
        }
    }
}

/**
 * Interactive Photo Upload card backed by Android's zero-permission Photo Picker.
 * Features a signature dashed upload dropzone (Screen 6) supporting up to 6 photos,
 * cover-photo promotion, single-tap removal, upload progress, and Gemini Vision auto-fill.
 */
@Composable
fun PhotoUploadSectionCard(
    photos: List<String>,
    selectedCategory: MarketplaceCategory,
    mode: ListingMode,
    uploadingPhotos: Boolean,
    lastPickedUri: Uri?,
    aiEnabled: Boolean,
    aiLoading: Boolean,
    isArabic: Boolean,
    onPickPhotos: () -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onPromoteToCover: (Int) -> Unit,
    onAnalyzePhotoWithAi: () -> Unit
) {
    val dashStrokeColor = BaddelhaPrimary.copy(alpha = 0.45f)

    PostSectionCard(
        title = if (isArabic) "صور الإعلان" else "Listing Photos",
        icon = Icons.Rounded.PhotoLibrary,
        iconTint = if (mode == ListingMode.FREE_DONATION) DonationAccent else BaddelhaPrimary,
        trailing = {
            StatusPill(
                label = "${photos.size} / 6",
                containerColor = if (photos.isNotEmpty()) BaddelhaPrimaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (photos.isNotEmpty()) BaddelhaOnPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    ) {
        if (photos.isEmpty()) {
            // Dashed-border soft dropzone matching Screen 6
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .drawBehind {
                        drawRoundRect(
                            color = dashStrokeColor,
                            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                            style = Stroke(
                                width = 1.6.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                            )
                        )
                    }
                    .clickable(enabled = !uploadingPhotos, onClick = onPickPhotos)
                    .testTag("pick_photos_button"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (uploadingPhotos) {
                        CircularProgressIndicator(
                            color = BaddelhaPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (isArabic) "جاري رفع الصور بأمان..." else "Uploading photos securely...",
                            style = MaterialTheme.typography.labelLarge,
                            color = BaddelhaOnPrimaryContainer
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (isArabic) "أضف صوراً للمنتج" else "Add photos for your item",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isArabic) "(حتى 6 صور)" else "(Up to 6 photos)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(photos.size, key = { idx -> "${photos[idx]}_$idx" }) { idx ->
                    val isCover = idx == 0
                    Box(
                        modifier = Modifier
                            .size(102.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = if (isCover) 2.dp else 1.dp,
                                color = if (isCover) BaddelhaPrimary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable(enabled = !isCover) { onPromoteToCover(idx) }
                    ) {
                        ListingPhotoBox(
                            photoUrl = photos[idx],
                            category = selectedCategory,
                            mode = mode,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Accessible 48dp touch target wrapping crisp circular remove badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(48.dp)
                                .testTag("remove_photo_$idx")
                                .clickable { onRemovePhoto(idx) }
                                .padding(6.dp),
                            contentAlignment = Alignment.TopEnd
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = if (isArabic) "حذف الصورة" else "Remove photo",
                                        tint = BaddelhaWhite,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        // Cover / Make Cover footer badge
                        Surface(
                            color = if (isCover) BaddelhaPrimary.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.56f),
                            shape = RoundedCornerShape(topEnd = 10.dp, bottomStart = 14.dp),
                            modifier = Modifier.align(Alignment.BottomStart)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (isCover) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = BaddelhaAccent,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                                Text(
                                    text = if (isCover) {
                                        if (isArabic) "الغلاف" else "Cover"
                                    } else {
                                        if (isArabic) "تعيين غلاف" else "Set cover"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BaddelhaWhite
                                )
                            }
                        }
                    }
                }

                if (photos.size < 6) {
                    item(key = "add_more_photo_tile") {
                        Surface(
                            onClick = onPickPhotos,
                            enabled = !uploadingPhotos,
                            shape = RoundedCornerShape(16.dp),
                            color = BaddelhaPrimaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.5.dp, BaddelhaPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .size(102.dp)
                                .testTag("pick_photos_button")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (uploadingPhotos) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                        color = BaddelhaPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = if (isArabic) "إضافة صور" else "Add photos",
                                        tint = BaddelhaPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (isArabic) "أضف صورة" else "Add Photo",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BaddelhaOnPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (lastPickedUri != null && aiEnabled) {
            OutlinedButton(
                onClick = onAnalyzePhotoWithAi,
                enabled = !aiLoading,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BaddelhaPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_vision_photo_button")
            ) {
                Icon(Icons.Rounded.ImageSearch, contentDescription = null, tint = BaddelhaPrimary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isArabic) {
                        "تحليل الصورة وكتابة الإعلان تلقائياً بالذكاء الاصطناعي"
                    } else {
                        "Auto-fill Description & Category from Photo"
                    },
                    color = BaddelhaPrimary
                )
            }
        }
    }
}
