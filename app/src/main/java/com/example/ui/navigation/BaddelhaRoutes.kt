package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.SwapHorizontalCircle
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SwapHorizontalCircle
import androidx.compose.ui.graphics.vector.ImageVector

object BaddelhaRoutes {
    // Core Bottom Navigation Bar routes
    const val HOME = "home"
    const val EXCHANGES = "exchanges"
    const val ADD = "add"
    const val CHAT = "chat"
    const val PROFILE = "profile"

    // Dedicated Marketplace, Listings & Sub-feature routes
    const val MARKETPLACE = "marketplace"
    const val LISTINGS = "listings"
    const val LISTING_DETAIL = "listing/{listingId}"
    const val EDIT_LISTING = "edit_listing/{listingId}"
    const val SELLER_PROFILE = "seller/{sellerId}"
    const val CHAT_ROOM = "chat_room/{chatId}"
    const val NOTIFICATIONS = "notifications"
    const val WISHLIST = "wishlist"
    const val FAVORITES = "favorites"
    const val SAFETY = "safety"
    const val ADMIN = "admin"
    const val CARS = "cars"
    const val SUPPORT_CENTER = "support_center"
    const val LEGAL_POLICIES = "legal_policies"

    // Authentication & Security Center routes (14-screen architecture + contact change)
    const val SECURITY_CENTER = "security_center"
    const val VERIFY_EMAIL_OTP = "verify_email_otp"
    const val VERIFY_PHONE = "verify_phone"
    const val BIOMETRIC_SETTINGS = "biometric_settings"
    const val TWO_FACTOR_AUTH = "two_factor_auth"
    const val CONNECTED_DEVICES = "connected_devices"
    const val SECURITY_ACTIVITY_LOG = "security_activity_log"
    const val CHANGE_PASSWORD = "change_password"
    const val CHANGE_CONTACT = "change_contact"
    const val LOGOUT_ALL_DEVICES = "logout_all_devices"
    const val DELETE_ACCOUNT_SECURITY = "delete_account_security"

    fun listingDetail(listingId: String): String = "listing/$listingId"
    fun editListing(listingId: String): String = "edit_listing/$listingId"
    fun sellerProfile(sellerId: String): String = "seller/$sellerId"
    fun chatRoom(chatId: String): String = "chat_room/$chatId"
    fun marketplace(donationsOnly: Boolean = false): String =
        if (donationsOnly) "$MARKETPLACE?donationsOnly=true" else MARKETPLACE
    fun addListing(initialMode: String? = null, initialCategory: String? = null): String {
        val params = buildList {
            if (!initialMode.isNullOrBlank()) add("initialMode=$initialMode")
            if (!initialCategory.isNullOrBlank()) add("initialCategory=$initialCategory")
        }
        return if (params.isEmpty()) ADD else "$ADD?${params.joinToString("&")}"
    }

    const val MARKETPLACE_PATTERN = "$MARKETPLACE?donationsOnly={donationsOnly}"
    const val ADD_PATTERN = "$ADD?initialMode={initialMode}&initialCategory={initialCategory}"

    val topLevelBottomBarRoutes: Set<String> = setOf(
        HOME,
        EXCHANGES,
        ADD,
        ADD_PATTERN,
        CHAT,
        PROFILE,
        MARKETPLACE_PATTERN,
        MARKETPLACE,
        LISTINGS,
        CARS
    )
}

data class BottomNavDestination(
    val route: String,
    val labelAr: String,
    val labelEn: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isPrimaryAction: Boolean = false
) {
    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

val BaddelhaBottomDestinations = listOf(
    BottomNavDestination(
        route = BaddelhaRoutes.HOME,
        labelAr = "الرئيسية",
        labelEn = "Home",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    BottomNavDestination(
        route = BaddelhaRoutes.EXCHANGES,
        labelAr = "التبادلات",
        labelEn = "Exchanges",
        selectedIcon = Icons.Rounded.SwapHorizontalCircle,
        unselectedIcon = Icons.Outlined.SwapHorizontalCircle,
        testTag = "nav_exchanges"
    ),
    BottomNavDestination(
        route = BaddelhaRoutes.ADD,
        labelAr = "أضف",
        labelEn = "Add",
        selectedIcon = Icons.Rounded.AddCircle,
        unselectedIcon = Icons.Outlined.AddCircleOutline,
        testTag = "nav_add",
        isPrimaryAction = true
    ),
    BottomNavDestination(
        route = BaddelhaRoutes.CHAT,
        labelAr = "الرسائل",
        labelEn = "Chat",
        selectedIcon = Icons.Rounded.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
        testTag = "nav_chat"
    ),
    BottomNavDestination(
        route = BaddelhaRoutes.PROFILE,
        labelAr = "حسابي",
        labelEn = "Profile",
        selectedIcon = Icons.Rounded.Person,
        unselectedIcon = Icons.Outlined.PersonOutline,
        testTag = "nav_profile"
    )
)
