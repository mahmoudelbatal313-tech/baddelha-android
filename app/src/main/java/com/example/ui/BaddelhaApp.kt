package com.example.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.BaddelhaNotificationHelper
import com.example.data.BaddelhaRepository
import com.example.data.GeminiAiService
import com.example.data.LanguagePreferences
import com.example.data.ListingMode
import com.example.data.OfferStatus
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.ui.navigation.BaddelhaBottomDestinations
import com.example.ui.navigation.BaddelhaRoutes
import com.example.ui.screens.AddListingScreen
import com.example.ui.screens.AppMaintenanceAndUpdateGate
import com.example.ui.screens.AuthEntryHost
import com.example.ui.screens.BiometricLockGateScreen
import com.example.ui.screens.BiometricSettingsScreen
import com.example.ui.screens.CarsMarketplaceScreen
import com.example.ui.screens.ChangeContactScreen
import com.example.ui.screens.ChangePasswordScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ConnectedDevicesScreen
import com.example.ui.screens.DeleteAccountSecurityScreen
import com.example.ui.screens.EmailOtpVerificationScreen
import com.example.ui.screens.ExchangesScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.GuestCatalogScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LegalPoliciesScreen
import com.example.ui.screens.ListingDetailScreen
import com.example.ui.screens.LogoutAllDevicesScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.MyListingsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PhoneVerificationScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SafetyCenterScreen
import com.example.ui.screens.SecurityActivityLogScreen
import com.example.ui.screens.SecurityCenterHubScreen
import com.example.ui.screens.SellerProfileScreen
import com.example.ui.screens.SuperAdminDashboardScreen
import com.example.ui.screens.SupportCenterScreen
import com.example.ui.screens.TwoFactorAuthScreen
import com.example.ui.screens.WishlistScreen
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaHeaderEnd
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaOnAccentSolid
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaPrimaryContainer
import com.example.ui.theme.BaddelhaTheme
import com.example.ui.theme.BaddelhaThemePreset
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.CairoFontFamily
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun BaddelhaApp(
    deepLinkType: String? = null,
    deepLinkRefId: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val preferences = remember(appContext) { LanguagePreferences(appContext) }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val isArabic by preferences.isArabicFlow.collectAsStateWithLifecycle(initialValue = true)
    val themeMode by preferences.themeModeFlow.collectAsStateWithLifecycle(initialValue = "SYSTEM")
    val themePresetRaw by preferences.themePresetFlow.collectAsStateWithLifecycle(initialValue = "BADDELHA_EMERALD")
    val themePreset = remember(themePresetRaw) { BaddelhaThemePreset.fromRaw(themePresetRaw) }
    val darkTheme = when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val securityViewModel: SecurityViewModel = viewModel(
        factory = remember(appContext) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SecurityViewModel(appContext) as T
                }
            }
        }
    )

    val adminViewModel: AdminViewModel = viewModel(
        factory = remember(appContext) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AdminViewModel(appContext) as T
                }
            }
        }
    )

    var freshLoginFlag by remember { mutableStateOf(false) }
    var guestBrowsingMode by remember { mutableStateOf(false) }
    val verificationProfile by securityViewModel.userPrivate.collectAsStateWithLifecycle()
    val biometricLockRequired by securityViewModel.biometricLockRequired.collectAsStateWithLifecycle()
    val sessionRevokedRemotely by securityViewModel.sessionRevokedRemotely.collectAsStateWithLifecycle()
    val appConfig by adminViewModel.appConfig.collectAsStateWithLifecycle()
    val guestRepository = remember(appContext) { BaddelhaRepository(appContext) }
    val isolationCheck = remember { com.example.data.AppEnvironment.validateCurrentFirebaseIsolation() }

    LaunchedEffect(appConfig) {
        com.example.data.AiCostController.updateFromConfig(appConfig)
    }

    LaunchedEffect(currentUser?.uid, isolationCheck.allowed) {
        if (!isolationCheck.allowed) return@LaunchedEffect
        val uid = currentUser?.uid
        if (uid != null) {
            guestBrowsingMode = false
            com.example.data.FcmTokenSyncManager.syncCurrentToken(appContext, guestRepository, uid)
        }
        securityViewModel.bindAuthenticatedUser(uid, isFreshLogin = freshLoginFlag)
        adminViewModel.bindUserSession(uid)
        freshLoginFlag = false
    }

    val performFullSignOut: () -> Unit = {
        val signingOutUid = currentUser?.uid
        scope.launch {
            com.example.data.FcmTokenSyncManager.clearTokenForUser(appContext, guestRepository, signingOutUid)
            securityViewModel.onUserSigningOut(
                onCleared = {
                    signOutUser(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }

    LaunchedEffect(sessionRevokedRemotely) {
        if (sessionRevokedRemotely) {
            performFullSignOut()
        }
    }

    // BaddelhaTheme automatically enforces Arabic RTL + Cairo typography + 5 curated professional themes + Dark/Light/System
    BaddelhaTheme(isArabic = isArabic, darkTheme = darkTheme, themePreset = themePreset) {
        if (!isolationCheck.allowed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                com.example.ui.components.BaddelhaEmptyState(
                    icon = androidx.compose.material.icons.Icons.Rounded.Warning,
                    title = if (isArabic) "حماية عزل بيئة الإنتاج" else "Production Isolation Guard",
                    subtitle = if (isArabic) isolationCheck.reasonAr else isolationCheck.reasonEn
                )
            }
            return@BaddelhaTheme
        }

        val signedInUser = currentUser
        when {
            signedInUser == null && guestBrowsingMode -> {
                BackHandler { guestBrowsingMode = false }
                GuestCatalogScreen(
                    repository = guestRepository,
                    isArabic = isArabic,
                    onSignInClick = { guestBrowsingMode = false }
                )
            }

            signedInUser == null -> {
                AuthEntryHost(
                    securityViewModel = securityViewModel,
                    isArabic = isArabic,
                    smsOtpEnabled = false,
                    onToggleLanguage = {
                        scope.launch { preferences.setArabic(!isArabic) }
                    },
                    onBrowseAsGuest = { guestBrowsingMode = true },
                    onAuthSuccess = {
                        freshLoginFlag = true
                    }
                )
            }

            biometricLockRequired -> {
                BiometricLockGateScreen(
                    securityViewModel = securityViewModel,
                    isArabic = isArabic,
                    onFallbackPasswordSignOut = performFullSignOut
                )
            }

            verificationProfile?.userId != signedInUser.uid || verificationProfile?.emailVerified != true -> {
                BackHandler { performFullSignOut() }
                LaunchedEffect(signedInUser.uid, verificationProfile?.userId) {
                    if (verificationProfile?.userId == signedInUser.uid && verificationProfile?.emailVerified == false) securityViewModel.sendEmailOtpChallenge()
                }
                EmailOtpVerificationScreen(securityViewModel = securityViewModel, isArabic = isArabic, onBack = performFullSignOut, onVerified = {})
            }

            else -> {
                val viewModel: BaddelhaViewModel = viewModel(
                    key = signedInUser.uid,
                    factory = remember(signedInUser.uid) {
                        object : ViewModelProvider.Factory {
                            @Suppress("UNCHECKED_CAST")
                            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                                return BaddelhaViewModel(
                                    repository = BaddelhaRepository(appContext),
                                    aiService = GeminiAiService(),
                                    preferences = preferences,
                                    currentUserId = signedInUser.uid,
                                    currentUserEmail = signedInUser.email.orEmpty(),
                                    currentUserDisplayName = signedInUser.displayName.orEmpty(),
                                    currentUserAvatar = signedInUser.photoUrl?.toString()
                                ) as T
                            }
                        }
                    }
                )
                BaddelhaMainShell(
                    viewModel = viewModel,
                    securityViewModel = securityViewModel,
                    adminViewModel = adminViewModel,
                    isArabic = isArabic,
                    deepLinkType = deepLinkType,
                    deepLinkRefId = deepLinkRefId,
                    onDeepLinkConsumed = onDeepLinkConsumed,
                    onSignOut = performFullSignOut
                )
            }
        }
    }
}

@Composable
fun BaddelhaMainShell(
    viewModel: BaddelhaViewModel,
    securityViewModel: SecurityViewModel,
    adminViewModel: AdminViewModel,
    isArabic: Boolean,
    deepLinkType: String? = null,
    deepLinkRefId: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val actionError by viewModel.actionError.collectAsStateWithLifecycle()
    val offersState by viewModel.offersState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val userPrivate by securityViewModel.userPrivate.collectAsStateWithLifecycle()
    val enrolledMfaFactors by securityViewModel.enrolledMfaFactors.collectAsStateWithLifecycle()
    val isVerifiedSuperAdmin by adminViewModel.isVerifiedSuperAdmin.collectAsStateWithLifecycle()
    val appConfig by adminViewModel.appConfig.collectAsStateWithLifecycle()
    val legalPolicies by adminViewModel.legalPolicies.collectAsStateWithLifecycle()

    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val privateUserState by viewModel.privateUserState.collectAsStateWithLifecycle()
    val seenNotificationIds = remember(viewModel.currentUserId) { mutableSetOf<String>() }
    var notificationsInitialized by remember(viewModel.currentUserId) { mutableStateOf(false) }

    // Request Android 13+ POST_NOTIFICATIONS permission gracefully on first signed-in launch
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }
    LaunchedEffect(viewModel.currentUserId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val status = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            if (status != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    LaunchedEffect(notificationsState, privateUserState, isArabic) {
        val list = (notificationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (!notificationsInitialized) {
            seenNotificationIds.addAll(list.map { it.id })
            notificationsInitialized = true
            return@LaunchedEffect
        }
        val allowNotifications = (privateUserState as? UiState.Success)?.data?.notificationsEnabled ?: true
        list.forEach { notif ->
            if (seenNotificationIds.add(notif.id) && !notif.read && allowNotifications) {
                val title = if (isArabic) notif.titleAr.ifBlank { notif.titleEn } else notif.titleEn.ifBlank { notif.titleAr }
                val body = if (isArabic) notif.bodyAr.ifBlank { notif.bodyEn } else notif.bodyEn.ifBlank { notif.bodyAr }
                BaddelhaNotificationHelper.showRealtimeNotification(
                    context = context,
                    notificationId = notif.id,
                    title = title,
                    body = body,
                    deepLinkType = notif.type,
                    deepLinkRefId = notif.refId
                )
            }
        }
    }

    val pendingIncomingOffersCount = remember(offersState, viewModel.currentUserId) {
        (offersState as? UiState.Success)?.data?.count {
            it.listingOwnerId == viewModel.currentUserId && it.parsedStatus == OfferStatus.PENDING
        } ?: 0
    }
    val unreadChatsCount = remember(chatsState, viewModel.currentUserId) {
        (chatsState as? UiState.Success)?.data?.count {
            it.isUnreadFor(viewModel.currentUserId)
        } ?: 0
    }

    LaunchedEffect(actionMessage, actionError) {
        val msg = actionMessage ?: actionError
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessages()
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Handle FCM notification deep links
    LaunchedEffect(deepLinkType, deepLinkRefId) {
        if (!deepLinkType.isNullOrBlank()) {
            when (deepLinkType.uppercase()) {
                "NEW_MESSAGE" -> {
                    if (!deepLinkRefId.isNullOrBlank()) {
                        navController.navigate(BaddelhaRoutes.chatRoom(deepLinkRefId))
                    } else {
                        navigateTopLevel(BaddelhaRoutes.CHAT)
                    }
                }
                "OFFER_RECEIVED",
                "OFFER_ACCEPTED",
                "OFFER_REJECTED",
                "OFFER_COUNTERED",
                "COUNTEROFFER",
                "DONATION_REQUEST",
                "HANDOVER_CONFIRMED",
                "RESERVATION_RELEASED" -> navigateTopLevel(BaddelhaRoutes.EXCHANGES)
                "LISTING" -> {
                    if (!deepLinkRefId.isNullOrBlank()) {
                        navController.navigate(BaddelhaRoutes.listingDetail(deepLinkRefId))
                    }
                }
                else -> navController.navigate(BaddelhaRoutes.NOTIFICATIONS)
            }
            onDeepLinkConsumed()
        }
    }

    val showNavigationChrome = currentRoute in BaddelhaRoutes.topLevelBottomBarRoutes
    val currentPrivate = userPrivate
    val isFirebaseEmailVerified = com.google.firebase.Firebase.auth.currentUser?.isEmailVerified == true
    val needsVerificationBanner = showNavigationChrome &&
        currentPrivate != null &&
        !currentPrivate.emailVerified &&
        !isFirebaseEmailVerified

    var isOffline by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        fun checkOnline(): Boolean {
            val active = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        isOffline = !checkOnline()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { isOffline = false }
            override fun onLost(network: Network) { isOffline = !checkOnline() }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(callback) } }
    }

    AppMaintenanceAndUpdateGate(
        config = appConfig,
        isVerifiedSuperAdmin = isVerifiedSuperAdmin,
        isArabic = isArabic
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail && showNavigationChrome) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .testTag("baddelha_navigation_rail")
                ) {
                    Spacer(Modifier.weight(1f))
                    BaddelhaBottomDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        val badgeCount = when (dest.route) {
                            BaddelhaRoutes.EXCHANGES -> pendingIncomingOffersCount
                            BaddelhaRoutes.CHAT -> unreadChatsCount
                            else -> 0
                        }
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.12f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "rail_icon_scale"
                        )
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                if (dest.isPrimaryAction) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .scale(iconScale)
                                            .shadow(4.dp, CircleShape)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(BaddelhaHeaderStart, BaddelhaPrimary)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = dest.label(isArabic),
                                            tint = BaddelhaWhite,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                } else {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge(containerColor = BaddelhaAccent, contentColor = BaddelhaOnAccentSolid) {
                                                    Text(badgeCount.coerceAtMost(99).toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label(isArabic),
                                            modifier = Modifier
                                                .size(24.dp)
                                                .scale(iconScale)
                                        )
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = dest.label(isArabic),
                                    fontFamily = CairoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected || dest.isPrimaryAction) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = BaddelhaPrimary,
                                selectedTextColor = BaddelhaPrimary,
                                indicatorColor = if (dest.isPrimaryAction) androidx.compose.ui.graphics.Color.Transparent else BaddelhaPrimaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = if (dest.isPrimaryAction) BaddelhaPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail && showNavigationChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            windowInsets = WindowInsets.navigationBars,
                            modifier = Modifier.testTag("baddelha_bottom_navigation_bar")
                        ) {
                            BaddelhaBottomDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val badgeCount = when (dest.route) {
                                    BaddelhaRoutes.EXCHANGES -> pendingIncomingOffersCount
                                    BaddelhaRoutes.CHAT -> unreadChatsCount
                                    else -> 0
                                }
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.12f else 1f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "nav_icon_scale"
                                )

                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        if (dest.isPrimaryAction) {
                                            Box(
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .scale(iconScale)
                                                    .shadow(5.dp, CircleShape)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(BaddelhaHeaderStart, BaddelhaPrimary)
                                                        )
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = dest.label(isArabic),
                                                    tint = BaddelhaWhite,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                        } else {
                                            BadgedBox(
                                                badge = {
                                                    if (badgeCount > 0) {
                                                        Badge(
                                                            containerColor = BaddelhaAccent,
                                                            contentColor = BaddelhaOnAccentSolid
                                                        ) {
                                                            Text(
                                                                text = badgeCount.coerceAtMost(99).toString(),
                                                                fontFamily = CairoFontFamily
                                                            )
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label(isArabic),
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .scale(iconScale)
                                                )
                                            }
                                        }
                                    },
                                    label = if (dest.isPrimaryAction) null else {
                                        {
                                            Text(
                                                text = dest.label(isArabic),
                                                fontFamily = CairoFontFamily,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = BaddelhaPrimary,
                                        selectedTextColor = BaddelhaPrimary,
                                        indicatorColor = if (dest.isPrimaryAction) androidx.compose.ui.graphics.Color.Transparent else BaddelhaPrimaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = if (dest.isPrimaryAction) BaddelhaPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isOffline) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .testTag("offline_connectivity_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isArabic) {
                                        "أنت تتصفح النسخة المحفوظة بدون إنترنت · ستتم المزامنة تلقائياً فور عودة الاتصال"
                                    } else {
                                        "Offline mode · Browsing cached items, syncing automatically when reconnected"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (needsVerificationBanner) {
                        Surface(
                            color = BaddelhaAccentContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .clickable { navController.navigate(BaddelhaRoutes.VERIFY_EMAIL_OTP) }
                                .testTag("verification_required_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = BaddelhaPrimary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (isArabic) {
                                        "أكّد بريدك الإلكتروني لتفعيل النشر والتبادل ←"
                                    } else {
                                        "Verify your email to enable posting & exchanges →"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BaddelhaOnAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = BaddelhaRoutes.HOME,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("baddelha_nav_host")
                        ) {
                            // 1. الرئيسية (Home)
                            composable(BaddelhaRoutes.HOME) {
                                HomeScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) },
                                    onOpenMarketplace = { donationsOnly ->
                                        navController.navigate(BaddelhaRoutes.marketplace(donationsOnly))
                                    },
                                    onOpenNotifications = { navController.navigate(BaddelhaRoutes.NOTIFICATIONS) },
                                    onOpenAdd = { navigateTopLevel(BaddelhaRoutes.ADD) },
                                    onOpenProfile = { navigateTopLevel(BaddelhaRoutes.PROFILE) },
                                    onOpenCars = { navController.navigate(BaddelhaRoutes.CARS) },
                                    appConfig = appConfig,
                                    applyStatusBarPadding = !needsVerificationBanner && !isOffline
                                )
                            }

                            composable(BaddelhaRoutes.CARS) {
                                CarsMarketplaceScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    carsEnabled = appConfig.carsEnabled,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) },
                                    onAddVehicleListing = {
                                        navController.navigate(BaddelhaRoutes.addListing(initialCategory = "cars"))
                                    }
                                )
                            }

                            composable(
                                route = BaddelhaRoutes.MARKETPLACE_PATTERN,
                                arguments = listOf(
                                    navArgument("donationsOnly") {
                                        type = NavType.BoolType
                                        defaultValue = false
                                    }
                                )
                            ) { backStackEntry ->
                                val donationsOnly = backStackEntry.arguments?.getBoolean("donationsOnly") ?: false
                                MarketplaceScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    initialDonationsOnly = donationsOnly,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) },
                                    onOpenAdd = { navigateTopLevel(BaddelhaRoutes.ADD) },
                                    onOpenDonateListing = {
                                        navController.navigate(BaddelhaRoutes.addListing(ListingMode.FREE_DONATION.name))
                                    },
                                    onOpenChat = { chatId -> navController.navigate(BaddelhaRoutes.chatRoom(chatId)) }
                                )
                            }

                            composable(BaddelhaRoutes.LISTINGS) {
                                MyListingsScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) },
                                    onOpenAdd = { navigateTopLevel(BaddelhaRoutes.ADD) },
                                    onEditListing = { id -> navController.navigate(BaddelhaRoutes.editListing(id)) }
                                )
                            }

                            // 2. التبادلات (Exchanges)
                            composable(BaddelhaRoutes.EXCHANGES) {
                                ExchangesScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) },
                                    onOpenChat = { chatId -> navController.navigate(BaddelhaRoutes.chatRoom(chatId)) }
                                )
                            }

                            // 3. أضف (Add Listing)
                            composable(BaddelhaRoutes.ADD) {
                                AddListingScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    appConfig = appConfig,
                                    onListingPublished = { newId ->
                                        navController.navigate(BaddelhaRoutes.listingDetail(newId))
                                    }
                                )
                            }

                            composable(
                                route = BaddelhaRoutes.ADD_PATTERN,
                                arguments = listOf(
                                    navArgument("initialMode") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    },
                                    navArgument("initialCategory") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    }
                                )
                            ) { backStackEntry ->
                                val rawMode = backStackEntry.arguments?.getString("initialMode")
                                val rawCategory = backStackEntry.arguments?.getString("initialCategory")
                                val parsedInitialMode = rawMode?.let { ListingMode.fromRaw(it) }
                                AddListingScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    initialMode = parsedInitialMode,
                                    initialCategory = rawCategory,
                                    appConfig = appConfig,
                                    onBack = { navController.popBackStack() },
                                    onListingPublished = { newId ->
                                        navController.navigate(BaddelhaRoutes.listingDetail(newId))
                                    }
                                )
                            }

                            // Edit Existing Listing
                            composable(
                                route = BaddelhaRoutes.EDIT_LISTING,
                                arguments = listOf(navArgument("listingId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val listingId = backStackEntry.arguments?.getString("listingId").orEmpty()
                                AddListingScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    editListingId = listingId,
                                    onBack = { navController.popBackStack() },
                                    onListingPublished = { navController.popBackStack() }
                                )
                            }

                            // Public Seller Profile
                            composable(
                                route = BaddelhaRoutes.SELLER_PROFILE,
                                arguments = listOf(navArgument("sellerId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val sellerId = backStackEntry.arguments?.getString("sellerId").orEmpty()
                                SellerProfileScreen(
                                    sellerId = sellerId,
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) }
                                )
                            }

                            // 4. الرسائل (Chat Threads)
                            composable(BaddelhaRoutes.CHAT) {
                                ChatListScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onOpenChatRoom = { chatId ->
                                        navController.navigate(BaddelhaRoutes.chatRoom(chatId))
                                    }
                                )
                            }

                            composable(
                                route = BaddelhaRoutes.CHAT_ROOM,
                                arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
                                ChatRoomScreen(
                                    chatId = chatId,
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) }
                                )
                            }

                            composable(
                                route = BaddelhaRoutes.LISTING_DETAIL,
                                arguments = listOf(navArgument("listingId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val listingId = backStackEntry.arguments?.getString("listingId").orEmpty()
                                ListingDetailScreen(
                                    listingId = listingId,
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onOpenChat = { chatId -> navController.navigate(BaddelhaRoutes.chatRoom(chatId)) },
                                    onOfferSubmitted = { navigateTopLevel(BaddelhaRoutes.EXCHANGES) },
                                    onEditListing = { id -> navController.navigate(BaddelhaRoutes.editListing(id)) },
                                    onOpenSellerProfile = { sellerId -> navController.navigate(BaddelhaRoutes.sellerProfile(sellerId)) }
                                )
                            }

                            // 5. حسابي (Profile)
                            composable(BaddelhaRoutes.PROFILE) {
                                ProfileScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    isVerifiedSuperAdmin = isVerifiedSuperAdmin,
                                    onOpenMyListings = { navController.navigate(BaddelhaRoutes.LISTINGS) },
                                    onOpenFavorites = { navController.navigate(BaddelhaRoutes.FAVORITES) },
                                    onOpenWishlist = { navController.navigate(BaddelhaRoutes.WISHLIST) },
                                    onOpenNotifications = { navController.navigate(BaddelhaRoutes.NOTIFICATIONS) },
                                    onOpenSafetyCenter = { navController.navigate(BaddelhaRoutes.SECURITY_CENTER) },
                                    onOpenSupportCenter = { navController.navigate(BaddelhaRoutes.SUPPORT_CENTER) },
                                    onOpenLegalPolicies = { navController.navigate(BaddelhaRoutes.LEGAL_POLICIES) },
                                    onOpenAdminDashboard = {
                                        if (isVerifiedSuperAdmin) {
                                            navController.navigate(BaddelhaRoutes.ADMIN)
                                        }
                                    },
                                    onOpenDeleteAccount = { navController.navigate(BaddelhaRoutes.DELETE_ACCOUNT_SECURITY) },
                                    onSignOut = onSignOut
                                )
                            }

                            composable(BaddelhaRoutes.SUPPORT_CENTER) {
                                SupportCenterScreen(
                                    adminViewModel = adminViewModel,
                                    userName = viewModel.currentUserDisplayName.ifBlank { "Baddelha Member" },
                                    userEmail = viewModel.currentUserEmail,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.LEGAL_POLICIES) {
                                LegalPoliciesScreen(
                                    policies = legalPolicies,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.NOTIFICATIONS) {
                                NotificationsScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onOpenChat = { chatId -> navController.navigate(BaddelhaRoutes.chatRoom(chatId)) },
                                    onOpenExchanges = { navigateTopLevel(BaddelhaRoutes.EXCHANGES) },
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) }
                                )
                            }

                            composable(BaddelhaRoutes.WISHLIST) {
                                WishlistScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.FAVORITES) {
                                FavoritesScreen(
                                    viewModel = viewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) }
                                )
                            }

                            composable(BaddelhaRoutes.SAFETY) {
                                SafetyCenterScreen(
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.ADMIN) {
                                if (!isVerifiedSuperAdmin) {
                                    LaunchedEffect(Unit) {
                                        navController.popBackStack()
                                    }
                                } else {
                                    SuperAdminDashboardScreen(
                                        adminViewModel = adminViewModel,
                                        isMfaEnrolled = enrolledMfaFactors.isNotEmpty(),
                                        isArabic = isArabic,
                                        onOpenMfaSetup = { navController.navigate(BaddelhaRoutes.TWO_FACTOR_AUTH) },
                                        onOpenListing = { id -> navController.navigate(BaddelhaRoutes.listingDetail(id)) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }

                            // =========================================================
                            // SECURITY CENTER & ACCOUNT PROTECTION ROUTES
                            // =========================================================

                            composable(BaddelhaRoutes.SECURITY_CENTER) {
                                SecurityCenterHubScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onOpenVerifyEmail = { navController.navigate(BaddelhaRoutes.VERIFY_EMAIL_OTP) },
                                    onOpenVerifyPhone = { navController.navigate(BaddelhaRoutes.VERIFY_PHONE) },
                                    onOpenBiometrics = { navController.navigate(BaddelhaRoutes.BIOMETRIC_SETTINGS) },
                                    onOpenTwoFactor = { navController.navigate(BaddelhaRoutes.TWO_FACTOR_AUTH) },
                                    onOpenConnectedDevices = { navController.navigate(BaddelhaRoutes.CONNECTED_DEVICES) },
                                    onOpenActivityLog = { navController.navigate(BaddelhaRoutes.SECURITY_ACTIVITY_LOG) },
                                    onOpenChangePassword = { navController.navigate(BaddelhaRoutes.CHANGE_PASSWORD) },
                                    onOpenChangeContact = { navController.navigate(BaddelhaRoutes.CHANGE_CONTACT) },
                                    onOpenLogoutAll = { navController.navigate(BaddelhaRoutes.LOGOUT_ALL_DEVICES) },
                                    onOpenDeleteAccount = { navController.navigate(BaddelhaRoutes.DELETE_ACCOUNT_SECURITY) },
                                    onOpenSafetyTips = { navController.navigate(BaddelhaRoutes.SAFETY) }
                                )
                            }

                            composable(BaddelhaRoutes.VERIFY_EMAIL_OTP) {
                                EmailOtpVerificationScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onVerified = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.VERIFY_PHONE) {
                                PhoneVerificationScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onVerified = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.BIOMETRIC_SETTINGS) {
                                BiometricSettingsScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.TWO_FACTOR_AUTH) {
                                TwoFactorAuthScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.CONNECTED_DEVICES) {
                                ConnectedDevicesScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.SECURITY_ACTIVITY_LOG) {
                                SecurityActivityLogScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.CHANGE_PASSWORD) {
                                ChangePasswordScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.CHANGE_CONTACT) {
                                ChangeContactScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(BaddelhaRoutes.LOGOUT_ALL_DEVICES) {
                                LogoutAllDevicesScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onSignedOut = onSignOut
                                )
                            }

                            composable(BaddelhaRoutes.DELETE_ACCOUNT_SECURITY) {
                                DeleteAccountSecurityScreen(
                                    securityViewModel = securityViewModel,
                                    isArabic = isArabic,
                                    onBack = { navController.popBackStack() },
                                    onAccountDeleted = onSignOut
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
