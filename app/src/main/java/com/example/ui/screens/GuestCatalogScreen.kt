package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BaddelhaRepository
import com.example.data.EgyptLocations
import com.example.data.GuestCatalogItem
import com.example.data.ListingMode
import com.example.data.MarketplaceCategories
import com.example.ui.components.ListingPhotoBox
import com.example.ui.components.ModePill
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaHeaderEnd
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccentSolid
import com.example.ui.theme.BaddelhaPrimary

/**
 * Privacy-preserving Guest Mode browsing screen powered by the App-Check-protected
 * `getPublicCatalogPreview` Cloud Function without opening raw Firestore rules.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestCatalogScreen(
    repository: BaddelhaRepository,
    isArabic: Boolean,
    onSignInClick: () -> Unit
) {
    var items by remember { mutableStateOf<List<GuestCatalogItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        isLoading = true
        repository.fetchPublicGuestCatalog()
            .onSuccess { list ->
                items = list
                errorMessage = null
            }
            .onFailure {
                errorMessage = if (isArabic) {
                    "سجّل الدخول الآن لاستعراض إعلانات المقايضة والتبرّع الحية في مصر."
                } else {
                    "Sign in now to browse live barter and donation listings across Egypt."
                }
            }
        isLoading = false
    }

    val filtered = remember(items, searchQuery, selectedCategory) {
        items.filter { item ->
            (selectedCategory == null || item.category == selectedCategory) &&
                (searchQuery.isBlank() || item.title.contains(searchQuery, ignoreCase = true) ||
                    item.wantedInExchange.contains(searchQuery, ignoreCase = true))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.baddelha_logo),
                            contentDescription = "بدّلها",
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Column {
                            Text(
                                text = if (isArabic) "تصفح بدّلها (ضيف)" else "Browse Baddelha (Guest)",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isArabic) "معاينة سريعة للسوق المصري" else "Quick Egyptian marketplace preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    Button(
                        onClick = onSignInClick,
                        colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("guest_top_signin_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = if (isArabic) "دخول" else "Sign in",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(BaddelhaHeaderStart, BaddelhaHeaderEnd)))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (isArabic) "بدّل حاجتك بأمان في كل محافظات مصر" else "Swap items safely across Egypt",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = if (isArabic) {
                                    "تصفح العروض المتاحة كضيف، وسجّل دخولك مجاناً لتقديم عروض المقايضة، التواصل بالمحادثة الآمنة، وحجز المنتجات."
                                } else {
                                    "Preview available items as a guest, then sign in free to send swap offers, chat safely, and reserve items."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Button(
                                onClick = onSignInClick,
                                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaAccent, contentColor = BaddelhaOnAccentSolid),
                                modifier = Modifier.testTag("guest_hero_signin_button")
                            ) {
                                Text(
                                    text = if (isArabic) "تسجيل الدخول / إنشاء حساب مجاني" else "Sign In / Create Free Account",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guest_search_input"),
                    placeholder = { Text(if (isArabic) "ابحث عن موبايل، لابتوب، أجهزة..." else "Search phones, laptops, appliances...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text(if (isArabic) "الكل" else "All") }
                        )
                    }
                    items(MarketplaceCategories.activeCategories.take(8), key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat.id,
                            onClick = { selectedCategory = if (selectedCategory == cat.id) null else cat.id },
                            label = { Text(cat.label(isArabic)) }
                        )
                    }
                }
            }

            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = BaddelhaPrimary)
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.SwapHoriz,
                                        contentDescription = null,
                                        tint = BaddelhaPrimary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column {
                                        Text(
                                            text = if (isArabic) "كيف تعمل منصة بدّلها؟" else "How Baddelha Works",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isArabic) "بدّل · اشتري · اتبرّع في كل محافظات مصر" else "Barter · Offer · Donate across Egypt",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                listOf(
                                    if (isArabic) "1. المقايضة المباشرة: استبدل ما لا تحتاجه بسلعة مفيدة بدون وسيط." else "1. Direct Barter: Swap unused items for what you need.",
                                    if (isArabic) "2. عروض الشراء: قدّم سعراً بالجنيه المصري وتفاوض بأمان." else "2. Purchase Offers: Propose a fair EGP price and negotiate safely.",
                                    if (isArabic) "3. خيرك لغيرك: تبرّع مجاناً أو استجب لطلبات الاحتياج في محافظتك." else "3. Khairak Lighairak: Donate freely or fulfill local need requests."
                                ).forEach { step ->
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(32.dp))
                                Text(
                                    text = errorMessage ?: if (isArabic) {
                                        "سجّل الدخول بحسابك لاستعراض كل الإعلانات الحية، المحادثات، وعروض التبادل فوراً."
                                    } else {
                                        "Sign in to unlock live listings, secure chats, and barter offers immediately."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Button(
                                    onClick = onSignInClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                                    modifier = Modifier.testTag("guest_empty_signin_button")
                                ) {
                                    Text(
                                        text = if (isArabic) "سجّل الدخول الآن مجاناً" else "Sign In Free Now",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val cat = remember(item.category) { MarketplaceCategories.findById(item.category) }
                    Card(
                        onClick = onSignInClick,
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guest_listing_card_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ListingPhotoBox(
                                photoUrl = item.photoUrl.takeIf { it.isNotBlank() },
                                category = cat,
                                mode = item.parsedMode,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ModePill(mode = item.parsedMode, isArabic = isArabic)
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = EgyptLocations.findById(item.governorate).label(isArabic),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (item.parsedMode != ListingMode.FREE_DONATION && item.approximateValueEgp > 0) {
                                        Text(
                                            text = if (isArabic) " • ~${item.approximateValueEgp.toLong()} ج.م" else " • ~${item.approximateValueEgp.toLong()} EGP",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BaddelhaPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (item.wantedInExchange.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp), tint = BaddelhaPrimary)
                                        Text(
                                            text = if (isArabic) "مطلوب: ${item.wantedInExchange}" else "Wants: ${item.wantedInExchange}",
                                            style = MaterialTheme.typography.labelSmall,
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
        }
    }
}
