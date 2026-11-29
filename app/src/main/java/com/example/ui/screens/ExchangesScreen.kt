package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Offer
import com.example.data.OfferStatus
import com.example.data.OfferType
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.BaddelhaEmptyState
import com.example.ui.components.QrCodeGenerator
import com.example.ui.components.QrScannerDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.formatEgp
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaOnPrimaryContainer
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent
import com.example.ui.theme.DonationBackground
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@Composable
fun ExchangesScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onOpenListing: (String) -> Unit,
    onOpenChat: (String) -> Unit
) {
    val offersState by viewModel.offersState.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Incoming, 1 = Outgoing
    var counterTarget by remember { mutableStateOf<Offer?>(null) }
    var reviseTarget by remember { mutableStateOf<Offer?>(null) }
    var reviewTarget by remember { mutableStateOf<Offer?>(null) }
    var releaseTarget by remember { mutableStateOf<Offer?>(null) }

    val reviewedOfferIds = remember(reviewsState, viewModel.currentUserId) {
        (reviewsState as? UiState.Success)?.data.orEmpty()
            .filter { it.reviewerId == viewModel.currentUserId }
            .map { it.offerId }
            .toSet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("exchanges_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isArabic) "التبادلات والعروض" else "Exchanges & Offers"
        )

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(if (isArabic) "العروض الواردة" else "Incoming") },
                modifier = Modifier.testTag("exchanges_tab_incoming")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(if (isArabic) "عروضي الصادرة" else "Outgoing") },
                modifier = Modifier.testTag("exchanges_tab_outgoing")
            )
        }

        when (val state = offersState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BaddelhaPrimary)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    BaddelhaEmptyState(
                        title = if (isArabic) "تعذر تحميل العروض" else "Could not load offers",
                        subtitle = state.message
                    )
                }
            }
            is UiState.Success -> {
                val filtered = remember(state.data, selectedTab, viewModel.currentUserId) {
                    if (selectedTab == 0) {
                        state.data.filter { it.listingOwnerId == viewModel.currentUserId }
                    } else {
                        state.data.filter { it.senderId == viewModel.currentUserId }
                    }
                }

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        BaddelhaEmptyState(
                            icon = Icons.Rounded.SwapHoriz,
                            title = if (selectedTab == 0) {
                                if (isArabic) "لا توجد عروض واردة بعد" else "No incoming offers yet"
                            } else {
                                if (isArabic) "لم ترسل أي عروض بعد" else "No outgoing offers yet"
                            },
                            subtitle = if (isArabic) {
                                "جميع طلبات التبديل وعروض الشراء وطلبات التبرّع ستظهر هنا مع حماية ضد الحجز المزدوج."
                            } else {
                                "Barter proposals, purchase offers, and donation requests appear here with atomic anti-double-reservation protection."
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { offer ->
                            OfferItemCard(
                                offer = offer,
                                isIncoming = selectedTab == 0,
                                isArabic = isArabic,
                                alreadyReviewed = offer.id in reviewedOfferIds,
                                onOpenListing = { onOpenListing(offer.listingId) },
                                onAccept = { viewModel.acceptOffer(offer, onChatOpened = onOpenChat) },
                                onReject = { viewModel.rejectOffer(offer) },
                                onCounter = { counterTarget = offer },
                                onRevise = { reviseTarget = offer },
                                onCancel = { viewModel.cancelOffer(offer) },
                                onRelease = { releaseTarget = offer },
                                onConfirmHandover = { viewModel.confirmHandover(offer) },
                                onConfirmHandoverByPin = { pin -> viewModel.confirmHandoverByReceiverPin(offer, pin) },
                                onLeaveReview = { reviewTarget = offer }
                            )
                        }
                    }
                }
            }
        }
    }

    // Counteroffer Dialog (Owner on Purchase Offer)
    counterTarget?.let { offer ->
        var priceText by remember(offer.id) { mutableStateOf(offer.proposedPriceEgp.toLong().toString()) }
        var note by remember(offer.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { counterTarget = null },
            title = { Text(if (isArabic) "إرسال عرض سعر مضاد" else "Send Counteroffer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { raw ->
                            priceText = com.example.security.EgyptianPhoneValidator
                                .normalizeDigits(raw)
                                .filter { ch -> ch in '0'..'9' }
                                .take(9)
                        },
                        label = { Text(if (isArabic) "السعر المضاد (ج.م)" else "Counter Price (EGP)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(if (isArabic) "ملاحظة للمشتري" else "Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val price = priceText.toDoubleOrNull() ?: 0.0
                        if (price > 0.0) {
                            viewModel.counterOffer(offer, price, note)
                            counterTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "إرسال" else "Send") }
            },
            dismissButton = {
                TextButton(onClick = { counterTarget = null }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    // Revise Countered Offer Dialog (Buyer)
    reviseTarget?.let { offer ->
        var priceText by remember(offer.id) { mutableStateOf((offer.counterPriceEgp ?: offer.proposedPriceEgp).toLong().toString()) }
        var note by remember(offer.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviseTarget = null },
            title = { Text(if (isArabic) "تحديث عرض الشراء" else "Revise Purchase Offer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { raw ->
                            priceText = com.example.security.EgyptianPhoneValidator
                                .normalizeDigits(raw)
                                .filter { ch -> ch in '0'..'9' }
                                .take(9)
                        },
                        label = { Text(if (isArabic) "السعر الجديد (ج.م)" else "Updated Price (EGP)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(if (isArabic) "رسالة للمعلن" else "Message") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val price = priceText.toDoubleOrNull() ?: 0.0
                        if (price > 0.0) {
                            viewModel.reviseCounteredOffer(offer, price, note)
                            reviseTarget = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "تأكيد" else "Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { reviseTarget = null }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    // Post-Handover Review Dialog with Sub-Ratings
    reviewTarget?.let { offer ->
        var rating by remember(offer.id) { mutableIntStateOf(5) }
        var responseSpeedRating by remember(offer.id) { mutableIntStateOf(5) }
        var commitmentRating by remember(offer.id) { mutableIntStateOf(5) }
        var accuracyRating by remember(offer.id) { mutableIntStateOf(5) }
        var comment by remember(offer.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            title = { Text(if (isArabic) "تقييم التجربة" else "Rate Experience") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isArabic) "التقييم العام" else "Overall Rating",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { rating = star }) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "$star stars",
                                    tint = if (star <= rating) BaddelhaAccent else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                    SubRatingRow(
                        label = if (isArabic) "سرعة الرد" else "Response Speed",
                        value = responseSpeedRating,
                        onChange = { responseSpeedRating = it }
                    )
                    SubRatingRow(
                        label = if (isArabic) "الالتزام بالاتفاق" else "Commitment",
                        value = commitmentRating,
                        onChange = { commitmentRating = it }
                    )
                    SubRatingRow(
                        label = if (isArabic) "مطابقة الوصف" else "Item Accuracy",
                        value = accuracyRating,
                        onChange = { accuracyRating = it }
                    )
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text(if (isArabic) "اكتب تعليقك" else "Your comment") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReview(
                            offer = offer,
                            rating = rating,
                            comment = comment,
                            responseSpeedRating = responseSpeedRating,
                            commitmentRating = commitmentRating,
                            accuracyRating = accuracyRating
                        )
                        reviewTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "إرسال التقييم" else "Submit Review") }
            },
            dismissButton = {
                TextButton(onClick = { reviewTarget = null }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    // Release Reservation Confirmation Dialog
    releaseTarget?.let { offer ->
        AlertDialog(
            onDismissRequest = { releaseTarget = null },
            title = { Text(if (isArabic) "تأكيد فك الحجز" else "Confirm Release Reservation") },
            text = {
                Text(
                    if (isArabic) "هل تريد فك حجز «${offer.listingTitle}» وإلغاء هذا العرض المقبول وإعادة الإعلان متاحاً للجميع؟"
                    else "Release the reservation on \"${offer.listingTitle}\", cancel this accepted offer, and make the listing active again?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.releaseReservation(offer)
                        releaseTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    modifier = Modifier.testTag("confirm_release_reservation_button")
                ) { Text(if (isArabic) "فك الحجز" else "Release", color = BaddelhaWhite) }
            },
            dismissButton = {
                TextButton(onClick = { releaseTarget = null }) { Text(if (isArabic) "تراجع" else "Cancel") }
            }
        )
    }
}

@Composable
private fun OfferItemCard(
    offer: Offer,
    isIncoming: Boolean,
    isArabic: Boolean,
    alreadyReviewed: Boolean,
    onOpenListing: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onCounter: () -> Unit,
    onRevise: () -> Unit,
    onCancel: () -> Unit,
    onRelease: () -> Unit,
    onConfirmHandover: () -> Unit,
    onConfirmHandoverByPin: (String) -> Unit,
    onLeaveReview: () -> Unit
) {
    val (typeBg, typeFg) = when (offer.parsedType) {
        OfferType.BARTER -> BaddelhaPrimaryContainer to BaddelhaPrimary
        OfferType.PURCHASE -> BaddelhaAccentContainer to BaddelhaOnAccent
        OfferType.DONATION_REQUEST -> DonationBackground to DonationAccent
    }
    val (statusBg, statusFg) = when (offer.parsedStatus) {
        OfferStatus.PENDING -> StatusWarningContainer to StatusWarning
        OfferStatus.COUNTERED -> BaddelhaAccentContainer to BaddelhaOnAccent
        OfferStatus.ACCEPTED -> StatusSuccessContainer to StatusSuccess
        OfferStatus.COMPLETED -> BaddelhaPrimaryContainer to BaddelhaPrimary
        OfferStatus.REJECTED, OfferStatus.CANCELLED -> StatusDangerContainer to StatusDanger
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offer_card_${offer.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(offer.parsedType.label(isArabic), typeBg, typeFg)
                StatusPill(offer.parsedStatus.label(isArabic), statusBg, statusFg)
            }

            TextButton(onClick = onOpenListing, contentPadding = PaddingValues(0.dp)) {
                Text(
                    text = offer.listingTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = if (isIncoming) {
                    (if (isArabic) "مقدّم العرض: " else "From: ") + offer.senderName
                } else {
                    (if (isArabic) "صاحب الإعلان: " else "Owner: ") + offer.listingOwnerName
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (offer.parsedType == OfferType.PURCHASE) {
                Text(
                    text = (if (isArabic) "السعر المقترح: " else "Proposed Price: ") + formatEgp(offer.proposedPriceEgp, isArabic),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BaddelhaPrimary
                )
                offer.counterPriceEgp?.let { counter ->
                    Text(
                        text = (if (isArabic) "السعر المضاد من المالك: " else "Owner Counteroffer: ") + formatEgp(counter, isArabic),
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusWarning
                    )
                }
            } else if (offer.offeredItemsSummary.isNotBlank()) {
                Text(
                    text = (if (isArabic) "المعروض للتبديل: " else "Offered: ") + offer.offeredItemsSummary,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (offer.proposedPriceEgp > 0.0) {
                    Text(
                        text = (if (isArabic) "+ فرق سعر نقدي: " else "+ Cash Difference: ") + formatEgp(offer.proposedPriceEgp, isArabic),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BaddelhaPrimary
                    )
                }
                offer.counterPriceEgp?.let { counter ->
                    Text(
                        text = (if (isArabic) "فرق السعر المضاد من المالك: " else "Owner Counter Difference: ") + formatEgp(counter, isArabic),
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusWarning
                    )
                }
            }

            if (offer.message.isNotBlank()) {
                Text(
                    text = offer.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Dual Handover Verification Card (QR + 4-digit PIN) on ACCEPTED offers
            if (offer.parsedStatus == OfferStatus.ACCEPTED && offer.handoverCode.length == 4) {
                DualHandoverCard(
                    offer = offer,
                    isOwner = isIncoming,
                    isArabic = isArabic,
                    onConfirmByPin = onConfirmHandoverByPin
                )
            }

            // Clean Multi-Row Lifecycle Action Buttons (never truncates Arabic labels!)
            if (isIncoming && offer.parsedStatus in listOf(OfferStatus.PENDING, OfferStatus.COUNTERED)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAccept,
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("accept_offer_${offer.id}")
                        ) { Text(if (isArabic) "قبول وحجز" else "Accept") }

                        if (offer.parsedType == OfferType.PURCHASE || offer.parsedType == OfferType.BARTER) {
                            OutlinedButton(
                                onClick = onCounter,
                                modifier = Modifier.weight(1f)
                            ) { Text(if (isArabic) "عرض مضاد" else "Counter") }
                        } else {
                            OutlinedButton(
                                onClick = onReject,
                                border = BorderStroke(1.dp, StatusDanger),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (isArabic) "رفض" else "Reject", color = StatusDanger) }
                        }
                    }
                    if (offer.parsedType == OfferType.PURCHASE || offer.parsedType == OfferType.BARTER) {
                        OutlinedButton(
                            onClick = onReject,
                            border = BorderStroke(1.dp, StatusDanger),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (isArabic) "رفض العرض" else "Reject Offer", color = StatusDanger) }
                    }
                }
            }

            if (isIncoming && offer.parsedStatus == OfferStatus.ACCEPTED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onConfirmHandover,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_handover_${offer.id}")
                    ) { Text(if (isArabic) "تأكيد التسليم" else "Confirm Handover") }

                    OutlinedButton(onClick = onRelease) {
                        Text(if (isArabic) "فك الحجز" else "Release")
                    }
                }
            }

            if (!isIncoming && offer.parsedStatus in listOf(OfferStatus.PENDING, OfferStatus.COUNTERED)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (offer.parsedStatus == OfferStatus.COUNTERED &&
                        (offer.parsedType == OfferType.PURCHASE || offer.parsedType == OfferType.BARTER)
                    ) {
                        Button(
                            onClick = onRevise,
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isArabic) "رد بسعر جديد" else "Revise Offer") }
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        border = BorderStroke(1.dp, StatusDanger),
                        modifier = if (offer.parsedStatus == OfferStatus.COUNTERED && offer.parsedType == OfferType.PURCHASE) Modifier else Modifier.fillMaxWidth()
                    ) { Text(if (isArabic) "إلغاء العرض" else "Cancel", color = StatusDanger) }
                }
            }

            if (offer.parsedStatus == OfferStatus.COMPLETED) {
                if (alreadyReviewed) {
                    Surface(
                        color = DonationBackground,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isArabic) "تم إرسال تقييمك لهذه التجربة ✓" else "You already reviewed this exchange ✓",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusSuccess,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onLeaveReview,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("leave_review_${offer.id}")
                    ) { Text(if (isArabic) "تقييم التجربة" else "Leave Review") }
                }
            }
        }
    }
}

@Composable
private fun DualHandoverCard(
    offer: Offer,
    isOwner: Boolean,
    isArabic: Boolean,
    onConfirmByPin: (String) -> Unit
) {
    var enteredPin by remember(offer.id) { mutableStateOf("") }
    var showQr by remember(offer.id) { mutableStateOf(false) }
    var showScanner by remember(offer.id) { mutableStateOf(false) }

    Surface(
        color = BaddelhaPrimaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isArabic) "توثيق التسليم الآمن (كود 4 أرقام + QR)" else "Secure Dual Handover Verification",
                    style = MaterialTheme.typography.labelLarge,
                    color = BaddelhaOnPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isOwner) {
                Text(
                    text = if (isArabic) {
                        "أعطِ هذا الكود للطرف الآخر فقط عند المعاينة والاستلام الفعلي في مكان عام:"
                    } else {
                        "Share this 4-digit PIN with the receiver only when handing over in person:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BaddelhaPrimary)
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = offer.handoverCode.toCharArray().joinToString("  "),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = BaddelhaPrimary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                    OutlinedButton(onClick = { showQr = !showQr }) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showQr) (if (isArabic) "إخفاء QR" else "Hide QR") else "QR")
                    }
                }
                if (showQr) {
                    val qrBmp = remember(offer.id, offer.handoverCode) {
                        QrCodeGenerator.generateQrBitmap("BADDELHA:HANDOVER:${offer.id}:${offer.handoverCode}", 360)
                    }
                    if (qrBmp != null) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Surface(color = BaddelhaWhite, shape = RoundedCornerShape(12.dp)) {
                                Image(
                                    bitmap = qrBmp.asImageBitmap(),
                                    contentDescription = "Handover QR",
                                    modifier = Modifier
                                        .size(160.dp)
                                        .padding(8.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = if (isArabic) {
                        "عند استلام الغرض ومعاينته، أدخل كود التسليم المكون من 4 أرقام من المعلن لإتمام العملية:"
                    } else {
                        "Upon inspecting the item in person, enter the owner's 4-digit handover PIN to complete:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { raw ->
                            enteredPin = com.example.security.EgyptianPhoneValidator
                                .normalizeDigits(raw)
                                .filter { ch -> ch in '0'..'9' }
                                .take(4)
                        },
                        label = { Text(if (isArabic) "كود الاستلام" else "4-digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receiver_handover_pin_${offer.id}")
                    )
                    Button(
                        onClick = { onConfirmByPin(enteredPin) },
                        enabled = enteredPin.length == 4,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("receiver_confirm_pin_${offer.id}")
                    ) {
                        Text(if (isArabic) "تأكيد الاستلام" else "Verify", textAlign = TextAlign.Center)
                    }
                }
                OutlinedButton(
                    onClick = { showScanner = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receiver_scan_qr_${offer.id}")
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "مسح كود QR بالكاميرا" else "Scan Handover QR")
                }
            }
        }
    }

    if (showScanner) {
        QrScannerDialog(
            isArabic = isArabic,
            expectedOfferId = offer.id,
            onCodeScanned = { scannedPin ->
                enteredPin = scannedPin
                showScanner = false
                onConfirmByPin(scannedPin)
            },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
private fun SubRatingRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            (1..5).forEach { star ->
                IconButton(
                    onClick = { onChange(star) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "$label $star",
                        tint = if (star <= value) BaddelhaAccent else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
