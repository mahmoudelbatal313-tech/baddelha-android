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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AntiFraudGuard
import com.example.data.ListingMode
import com.example.data.MarketplaceCategories
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.BaddelhaEmptyState
import com.example.ui.components.BaddelhaIconBadge
import com.example.ui.components.BaddelhaTopAppBar
import com.example.ui.components.ListingPhotoBox
import com.example.ui.components.PhotoLightboxDialog
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaOnPrimaryContainer
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationBackground
import com.example.ui.theme.DonationOnContainer
import com.example.ui.theme.StatusDanger
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ChatListScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onOpenChatRoom: (String) -> Unit
) {
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val privateUserState by viewModel.privateUserState.collectAsStateWithLifecycle()
    val blockedIds = remember(privateUserState) {
        (privateUserState as? UiState.Success)?.data?.blockedUserIds?.toSet().orEmpty()
    }
    var hideChatTargetId by remember { mutableStateOf<String?>(null) }
    val timeFmt = remember(isArabic) {
        SimpleDateFormat("hh:mm a", if (isArabic) Locale.forLanguageTag("ar-EG") else Locale.ENGLISH)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("chat_list_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isArabic) "الرسائل الخاصة" else "Private Messages"
        )

        when (val state = chatsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BaddelhaPrimary)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    BaddelhaEmptyState(
                        title = if (isArabic) "تعذر تحميل المحادثات" else "Could not load chats",
                        subtitle = state.message
                    )
                }
            }
            is UiState.Success -> {
                val visibleThreads = remember(state.data, blockedIds, viewModel.currentUserId) {
                    state.data.filter { thread ->
                        val otherUid = if (thread.ownerId == viewModel.currentUserId) thread.buyerId else thread.ownerId
                        otherUid !in blockedIds && viewModel.currentUserId !in thread.hiddenBy
                    }
                }
                if (visibleThreads.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                        BaddelhaEmptyState(
                            icon = Icons.Rounded.ChatBubble,
                            title = if (isArabic) "لا توجد محادثات بعد" else "No conversations yet",
                            subtitle = if (isArabic) {
                                "ابدأ محادثة خاصة من أي إعلان للتفاوض على التبديل أو السعر أو استلام التبرّع."
                            } else {
                                "Start a private chat from any listing to negotiate barter, offers, or donation handover."
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(visibleThreads, key = { it.id }) { thread ->
                            val otherName = if (thread.ownerId == viewModel.currentUserId) {
                                thread.buyerName
                            } else {
                                thread.ownerName
                            }
                            val hasUnread = thread.isUnreadFor(viewModel.currentUserId)
                            val timeLabel = thread.updatedAt?.toDate()?.let { timeFmt.format(it) }.orEmpty()

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_thread_${thread.id}")
                                    .clickable { onOpenChatRoom(thread.id) },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (hasUnread) BaddelhaPrimaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (hasUnread) BaddelhaPrimary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box {
                                        BaddelhaIconBadge(
                                            icon = Icons.Rounded.Person,
                                            tint = BaddelhaPrimary,
                                            size = 46.dp,
                                            iconSize = 24.dp,
                                            cornerRadius = 14.dp
                                        )
                                        if (hasUnread) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(BaddelhaAccent)
                                                    .align(Alignment.TopEnd)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = otherName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (timeLabel.isNotBlank()) {
                                                Text(
                                                    text = timeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            text = thread.listingTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BaddelhaPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = thread.lastMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { hideChatTargetId = thread.id },
                                        modifier = Modifier.testTag("hide_chat_${thread.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = if (isArabic) "إخفاء المحادثة" else "Hide chat",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        hideChatTargetId?.let { targetId ->
            AlertDialog(
                onDismissRequest = { hideChatTargetId = null },
                title = { Text(if (isArabic) "إخفاء المحادثة" else "Hide Conversation") },
                text = {
                    Text(
                        if (isArabic) "هل تريد إخفاء هذه المحادثة من صندوق رسائلك؟ سيظل بإمكان الطرف الآخر الاحتفاظ بنسخته الخاصة."
                        else "Hide this conversation from your inbox? The other participant will still keep their own copy."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.hideChatThread(targetId)
                            hideChatTargetId = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                    ) { Text(if (isArabic) "إخفاء" else "Hide", color = BaddelhaWhite) }
                },
                dismissButton = {
                    TextButton(onClick = { hideChatTargetId = null }) {
                        Text(if (isArabic) "إلغاء" else "Cancel")
                    }
                }
            )
        }
    }
}

@Composable
fun ChatRoomScreen(
    chatId: String,
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeChatMessagesState.collectAsStateWithLifecycle()
    val privateUserState by viewModel.privateUserState.collectAsStateWithLifecycle()
    val myListings by viewModel.myListingsState.collectAsStateWithLifecycle()
    var messageInput by remember { mutableStateOf("") }
    var showMeetupDialog by remember { mutableStateOf(false) }
    var showShareListingDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    var pendingFraudWarning by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var lightboxImageUrl by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val timeFmt = remember(isArabic) {
        SimpleDateFormat("hh:mm a", if (isArabic) Locale.forLanguageTag("ar-EG") else Locale.ENGLISH)
    }

    LaunchedEffect(chatId) {
        viewModel.setActiveChat(chatId)
    }
    DisposableEffect(chatId) {
        onDispose { viewModel.setActiveChat(null) }
    }

    val thread = remember(chatsState, chatId) {
        (chatsState as? UiState.Success)?.data?.firstOrNull { it.id == chatId }
    }
    val otherUserId = thread?.let {
        if (it.ownerId == viewModel.currentUserId) it.buyerId else it.ownerId
    }.orEmpty()
    val otherName = thread?.let {
        if (it.ownerId == viewModel.currentUserId) it.buyerName else it.ownerName
    } ?: if (isArabic) "محادثة خاصة" else "Private Chat"

    val blockedIds = remember(privateUserState) {
        (privateUserState as? UiState.Success)?.data?.blockedUserIds?.toSet().orEmpty()
    }
    val isOtherBlocked = otherUserId.isNotBlank() && otherUserId in blockedIds

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(chatId, messages.size) {
        viewModel.markChatRead(chatId)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Zero-permission Photo Picker for Chat Images
    val chatPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val currentThread = thread
        if (uri != null && currentThread != null) {
            viewModel.sendChatPhoto(context, currentThread, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .testTag("chat_room_screen")
    ) {
        BaddelhaTopAppBar(
            title = otherName,
            onBack = onBack,
            actions = {
                if (thread != null && !isOtherBlocked) {
                    IconButton(
                        onClick = { showShareListingDialog = true },
                        modifier = Modifier.testTag("chat_share_listing_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = if (isArabic) "مشاركة إعلان" else "Share Listing",
                            tint = BaddelhaWhite
                        )
                    }
                }
                if (otherUserId.isNotBlank()) {
                    IconButton(
                        onClick = { showReportDialog = true },
                        modifier = Modifier.testTag("chat_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = if (isArabic) "الإبلاغ عن المحادثة" else "Report Chat",
                            tint = BaddelhaWhite
                        )
                    }
                    IconButton(
                        onClick = { showBlockDialog = true },
                        modifier = Modifier.testTag("chat_block_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = if (isArabic) "حظر المستخدم" else "Block User",
                            tint = BaddelhaWhite
                        )
                    }
                }
            }
        )

        // Clickable Listing Context Banner
        if (thread != null && thread.listingId.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenListing(thread.listingId) }
                    .testTag("chat_listing_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "بخصوص الإعلان:" else "Regarding listing:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = thread.listingTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = BaddelhaPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open listing",
                        tint = BaddelhaPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Safety reminder bar
        Surface(
            color = BaddelhaPrimaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(16.dp))
                Text(
                    text = if (isArabic) {
                        "تذكير أمان: قابل الطرف الآخر في مكان عام، ولا تشارك رقم بطاقة بنكية أو كود OTP، ولا تحوّل عربوناً قبل المعاينة."
                    } else {
                        "Safety tip: Meet in a public place, never share bank cards or OTP codes, and never wire advance deposits."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = BaddelhaOnPrimaryContainer
                )
            }
        }

        when (val state = messagesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BaddelhaPrimary)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    BaddelhaEmptyState(
                        title = if (isArabic) "لا يمكن فتح المحادثة" else "Cannot access chat",
                        subtitle = state.message
                    )
                }
            }
            is UiState.Success -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.data, key = { it.id }) { msg ->
                        val isMe = msg.senderId == viewModel.currentUserId
                        val isMeetup = msg.messageType == "MEETUP"
                        val timeText = msg.createdAt?.toDate()?.let { timeFmt.format(it) }.orEmpty()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (isMe) 16.dp else 4.dp,
                                    bottomEnd = if (isMe) 4.dp else 16.dp
                                ),
                                color = when {
                                    isMeetup -> DonationBackground
                                    isMe -> BaddelhaPrimary
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                border = when {
                                    isMeetup -> BorderStroke(1.dp, BaddelhaPrimary.copy(alpha = 0.45f))
                                    isMe -> null
                                    else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                },
                                modifier = Modifier.widthIn(max = 292.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (!isMe) {
                                        Text(
                                            text = msg.senderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BaddelhaPrimary
                                        )
                                    }
                                    if (!msg.imageUrl.isNullOrBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(170.dp)
                                                .clickable { lightboxImageUrl = msg.imageUrl }
                                        ) {
                                            ListingPhotoBox(
                                                photoUrl = msg.imageUrl,
                                                category = MarketplaceCategories.activeCategories.first(),
                                                mode = ListingMode.BARTER_OR_PURCHASE,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = when {
                                            isMeetup -> DonationOnContainer
                                            isMe -> BaddelhaWhite
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (timeText.isNotBlank()) {
                                        Text(
                                            text = timeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isMe && !isMeetup) {
                                                BaddelhaWhite.copy(alpha = 0.78f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.align(Alignment.End)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Message Composer (or Blocked User Notice)
        if (isOtherBlocked) {
            Surface(
                color = StatusDanger.copy(alpha = 0.1f),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, tint = StatusDanger)
                        Text(
                            text = if (isArabic) "لقد قمت بحظر هذا المستخدم." else "You blocked this user.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusDanger
                        )
                    }
                    TextButton(onClick = { viewModel.toggleBlockUser(otherUserId) }) {
                        Text(if (isArabic) "إلغاء الحظر" else "Unblock", color = BaddelhaPrimary)
                    }
                }
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            chatPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = thread != null,
                        modifier = Modifier.testTag("chat_attach_photo_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Send photo", tint = BaddelhaPrimary)
                    }
                    IconButton(
                        onClick = { showMeetupDialog = true },
                        enabled = thread != null,
                        modifier = Modifier.testTag("chat_meetup_button")
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = "Propose safe meetup", tint = BaddelhaAccent)
                    }
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it.take(1000) },
                        placeholder = { Text(if (isArabic) "اكتب رسالتك..." else "Type a message...") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(2.dp))
                    FilledIconButton(
                        onClick = {
                            val currentThread = thread
                            if (currentThread != null && messageInput.isNotBlank()) {
                                val check = AntiFraudGuard.inspectText(messageInput)
                                if (check.isBlocked || check.hasWarning) {
                                    val msg = when {
                                        check.isBlocked && isArabic ->
                                            "تحتوي الرسالة على محتوى محظور وفق سياسات بدّلها ولا يمكن إرسالها."
                                        check.isBlocked ->
                                            "This message contains prohibited content and cannot be sent."
                                        check.hasPaymentOrCardRisk && isArabic ->
                                            "تحذير أمان: رصدنا أرقام بطاقة بنكية أو كلمات متعلقة بالدفع/أكواد التحقق OTP. لا تشارك بياناتك البنكية ولا تحوّل عربوناً قبل المعاينة!"
                                        check.hasPaymentOrCardRisk ->
                                            "Security Warning: Detected potential bank card numbers or OTP/payment keywords. Never share financial credentials or send advance deposits!"
                                        isArabic ->
                                            "تحذير أمان: تحتوي الرسالة على رابط خارجي. تجنّب فتح الروابط غير الموثوقة خارج تطبيق بدّلها."
                                        else ->
                                            "Security Warning: This message contains an external link. Avoid opening untrusted links outside Baddelha."
                                    }
                                    pendingFraudWarning = Triple(messageInput, msg, check.isBlocked)
                                } else {
                                    viewModel.sendChatMessage(currentThread, messageInput)
                                    messageInput = ""
                                }
                            }
                        },
                        enabled = thread != null && messageInput.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = BaddelhaPrimary,
                            contentColor = BaddelhaWhite
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }
            }
        }

        pendingFraudWarning?.let { (textToSend, warningMsg, isBlocked) ->
            AlertDialog(
                onDismissRequest = { pendingFraudWarning = null },
                icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusDanger) },
                title = { Text(if (isArabic) "تحذير أمان قبل الإرسال" else "Security Warning Before Sending") },
                text = { Text(warningMsg) },
                confirmButton = {
                    if (!isBlocked) {
                        Button(
                            onClick = {
                                thread?.let { viewModel.sendChatMessage(it, textToSend) }
                                messageInput = ""
                                pendingFraudWarning = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                        ) { Text(if (isArabic) "إرسال على مسؤوليتي" else "Send Anyway") }
                    } else {
                        Button(
                            onClick = { pendingFraudWarning = null },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                        ) { Text(if (isArabic) "حسناً" else "OK", color = BaddelhaWhite) }
                    }
                },
                dismissButton = {
                    if (!isBlocked) {
                        TextButton(onClick = { pendingFraudWarning = null }) {
                            Text(if (isArabic) "تعديل الرسالة" else "Edit Message")
                        }
                    }
                }
            )
        }
    }

    // Safe Public Meetup Proposal Dialog
    if (showMeetupDialog && thread != null) {
        var landmark by remember { mutableStateOf("") }
        var timeText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMeetupDialog = false },
            title = { Text(if (isArabic) "اقتراح نقطة لقاء آمنة" else "Propose Safe Public Meetup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = BaddelhaAccentContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (isArabic) {
                                "اختر مكاناً عاماً ومزدحماً فقط (مثل محطة مترو أو مول تجاري) ولا تشارك عنوان منزلك."
                            } else {
                                "Choose a busy public landmark (metro station, mall, café) — never share your home address."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = landmark,
                        onValueChange = { landmark = it },
                        label = { Text(if (isArabic) "المكان العام (مثال: سيتي ستارز / محطة مترو)" else "Public Landmark") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text(if (isArabic) "الموعد المقترح (مثال: غداً 5 مساءً)" else "Suggested Time") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (landmark.trim().length >= 3 && timeText.trim().length >= 2) {
                            viewModel.sendMeetupProposal(thread, landmark, timeText)
                            showMeetupDialog = false
                        }
                    },
                    enabled = landmark.trim().length >= 3 && timeText.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                ) { Text(if (isArabic) "إرسال الاقتراح" else "Send Proposal") }
            },
            dismissButton = {
                TextButton(onClick = { showMeetupDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    // Share My Active Listing Card inside Chat
    if (showShareListingDialog && thread != null) {
        val activeListings = remember(myListings) {
            (myListings as? UiState.Success)?.data.orEmpty().filter { it.status == "ACTIVE" }
        }
        AlertDialog(
            onDismissRequest = { showShareListingDialog = false },
            title = { Text(if (isArabic) "مشاركة إعلان داخل المحادثة" else "Share a Listing in Chat") },
            text = {
                if (activeListings.isEmpty()) {
                    Text(
                        if (isArabic) "لا توجد لديك إعلانات نشطة حالياً لمشاركتها."
                        else "You have no active listings to share right now."
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeListings, key = { it.id }) { item ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.sendListingCardMessage(thread, item)
                                        showShareListingDialog = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.parsedMode.label(isArabic), style = MaterialTheme.typography.labelSmall, color = BaddelhaPrimary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareListingDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close")
                }
            }
        )
    }

    // Report User / Chat Dialog
    if (showReportDialog && otherUserId.isNotBlank()) {
        var reason by remember { mutableStateOf("SCAM") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(if (isArabic) "الإبلاغ عن المحادثة / المستخدم" else "Report Conversation / User") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "SCAM" to (if (isArabic) "احتيال" else "Scam"),
                            "HARASSMENT" to (if (isArabic) "إساءة" else "Abuse"),
                            "OTHER" to (if (isArabic) "أخرى" else "Other")
                        ).forEach { (code, label) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (reason == code) StatusDanger else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { reason = code }
                            ) {
                                Text(
                                    text = label,
                                    color = if (reason == code) BaddelhaWhite else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it.take(800) },
                        label = { Text(if (isArabic) "تفاصيل البلاغ (3 أحرف على الأقل)" else "Details (min 3 chars)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (details.trim().length >= 3) {
                            viewModel.submitReport("USER", otherUserId, reason, "Chat $chatId: ${details.trim()}")
                            showReportDialog = false
                        }
                    },
                    enabled = details.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) { Text(if (isArabic) "إرسال البلاغ" else "Submit Report", color = BaddelhaWhite) }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    // Block / Unblock Confirmation Dialog
    if (showBlockDialog && otherUserId.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = {
                Text(
                    if (isOtherBlocked) {
                        if (isArabic) "إلغاء حظر المستخدم" else "Unblock User"
                    } else {
                        if (isArabic) "حظر المستخدم" else "Block User"
                    }
                )
            },
            text = {
                Text(
                    if (isOtherBlocked) {
                        if (isArabic) "هل تريد إلغاء حظر $otherName والسماح باستئناف المحادثة؟"
                        else "Unblock $otherName and allow messaging again?"
                    } else {
                        if (isArabic) "سيؤدي حظر $otherName إلى إيقاف إرسال الرسائل في هذه المحادثة فوراً."
                        else "Blocking $otherName will immediately prevent messaging in this chat."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.toggleBlockUser(otherUserId)
                        showBlockDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (isOtherBlocked) BaddelhaPrimary else StatusDanger)
                ) {
                    Text(
                        if (isOtherBlocked) (if (isArabic) "إلغاء الحظر" else "Unblock")
                        else (if (isArabic) "تأكيد الحظر" else "Block"),
                        color = BaddelhaWhite
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    lightboxImageUrl?.let { imgUrl ->
        PhotoLightboxDialog(
            photoUrls = listOf(imgUrl),
            onDismiss = { lightboxImageUrl = null }
        )
    }
}
