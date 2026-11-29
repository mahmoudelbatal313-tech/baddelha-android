package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Single authoritative Super Admin identity constant.
 * Always enforced on the server via Firebase Auth verified email + Custom Claims + MFA + Firestore Rules.
 */
object SuperAdminPolicy {
    const val EXCLUSIVE_SUPER_ADMIN_EMAIL = "mahmoudelbatal313@gmail.com"

    fun isExclusiveSuperAdminEmail(email: String?, emailVerified: Boolean): Boolean =
        emailVerified && email?.trim()?.equals(EXCLUSIVE_SUPER_ADMIN_EMAIL, ignoreCase = true) == true
}

@Keep
@IgnoreExtraProperties
data class AppRemoteConfig(
    @DocumentId val id: String = "settings",
    val saleEnabled: Boolean = true,
    val barterEnabled: Boolean = true,
    val donationsEnabled: Boolean = true,
    val carsEnabled: Boolean = true,
    val vehicleDonationEnabled: Boolean = false,
    val realEstateEnabled: Boolean = true,
    val maxPhotosPerListing: Int = 6,
    val maxListingsPerUser: Int = 30,
    val listingExpiryDays: Int = 60,
    val requirePreModeration: Boolean = false,
    val smsOtpEnabled: Boolean = false,
    val aiAssistantEnabled: Boolean = true,
    val aiDailyLimitPerUser: Int = 10,
    val aiCooldownSeconds: Int = 10,
    val maintenanceMode: Boolean = false,
    val maintenanceMessageAr: String = "التطبيق في وضع الصيانة لتحسين الخدمة. سنعود قريباً.",
    val maintenanceMessageEn: String = "Baddelha is currently under maintenance. We will be back shortly.",
    val minSupportedVersionCode: Int = 1,
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val playStoreUrl: String = "https://play.google.com/store/apps/details?id=com.aistudio.baddelha.egxmkp",
    val updateNotesAr: String = "تحديث جديد متاح يتضمن تحسينات في الأداء والأمان.",
    val updateNotesEn: String = "A new update is available with performance and security improvements.",
    val privacyPolicyUrl: String = "",
    val termsOfUseUrl: String = "",
    val supportEmail: String = "mahmoudelbatal313@gmail.com",
    val supportPhone: String = "",
    val supportWhatsapp: String = "",
    val homeBannerTitleAr: String = "",
    val homeBannerTitleEn: String = "",
    val homeBannerBodyAr: String = "",
    val homeBannerBodyEn: String = "",
    val globalAlertAr: String = "",
    val globalAlertEn: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun requiresForceUpdate(currentVersionCode: Int): Boolean =
        minSupportedVersionCode > currentVersionCode

    fun hasOptionalUpdate(currentVersionCode: Int): Boolean =
        !requiresForceUpdate(currentVersionCode) && latestVersionCode > currentVersionCode

    fun toWriteMap(): Map<String, Any> = mapOf(
        "saleEnabled" to saleEnabled,
        "barterEnabled" to barterEnabled,
        "donationsEnabled" to donationsEnabled,
        "carsEnabled" to carsEnabled,
        "vehicleDonationEnabled" to vehicleDonationEnabled,
        "realEstateEnabled" to realEstateEnabled,
        "maxPhotosPerListing" to maxPhotosPerListing.coerceIn(1, 10),
        "maxListingsPerUser" to maxListingsPerUser.coerceIn(1, 500),
        "listingExpiryDays" to listingExpiryDays.coerceIn(7, 365),
        "requirePreModeration" to requirePreModeration,
        "smsOtpEnabled" to false,
        "aiAssistantEnabled" to aiAssistantEnabled,
        "aiDailyLimitPerUser" to aiDailyLimitPerUser.coerceIn(0, 50),
        "aiCooldownSeconds" to aiCooldownSeconds.coerceIn(3, 120),
        "maintenanceMode" to maintenanceMode,
        "maintenanceMessageAr" to maintenanceMessageAr.trim().take(300),
        "maintenanceMessageEn" to maintenanceMessageEn.trim().take(300),
        "minSupportedVersionCode" to minSupportedVersionCode.coerceAtLeast(1),
        "latestVersionCode" to latestVersionCode.coerceAtLeast(minSupportedVersionCode.coerceAtLeast(1)),
        "latestVersionName" to latestVersionName.trim().take(24),
        "playStoreUrl" to playStoreUrl.trim().take(300),
        "updateNotesAr" to updateNotesAr.trim().take(300),
        "updateNotesEn" to updateNotesEn.trim().take(300),
        "privacyPolicyUrl" to privacyPolicyUrl.trim().take(300),
        "termsOfUseUrl" to termsOfUseUrl.trim().take(300),
        "supportEmail" to supportEmail.trim().take(120),
        "supportPhone" to supportPhone.trim().take(30),
        "supportWhatsapp" to supportWhatsapp.trim().take(30),
        "homeBannerTitleAr" to homeBannerTitleAr.trim().take(120),
        "homeBannerTitleEn" to homeBannerTitleEn.trim().take(120),
        "homeBannerBodyAr" to homeBannerBodyAr.trim().take(260),
        "homeBannerBodyEn" to homeBannerBodyEn.trim().take(260),
        "globalAlertAr" to globalAlertAr.trim().take(260),
        "globalAlertEn" to globalAlertEn.trim().take(260),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ManagedCategory(
    @DocumentId val id: String = "",
    val nameAr: String = "",
    val nameEn: String = "",
    val iconKey: String = "category",
    val imageUrl: String = "",
    val enabled: Boolean = true,
    val sortOrder: Int = 100,
    val subcategoriesAr: List<String> = emptyList(),
    val subcategoriesEn: List<String> = emptyList(),
    val allowedModes: List<String> = listOf(
        ListingMode.BARTER_ONLY.name,
        ListingMode.BARTER_OR_PURCHASE.name,
        ListingMode.PURCHASE_ONLY.name,
        ListingMode.FREE_DONATION.name
    ),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun label(isArabic: Boolean): String = if (isArabic) nameAr.ifBlank { nameEn } else nameEn.ifBlank { nameAr }

    fun toWriteMap(): Map<String, Any> = mapOf(
        "nameAr" to nameAr.trim().take(80),
        "nameEn" to nameEn.trim().take(80),
        "iconKey" to iconKey.trim().take(40),
        "imageUrl" to imageUrl.trim().take(500),
        "enabled" to enabled,
        "sortOrder" to sortOrder.coerceIn(0, 9999),
        "subcategoriesAr" to subcategoriesAr.map { it.trim().take(60) }.filter { it.isNotBlank() }.take(30),
        "subcategoriesEn" to subcategoriesEn.map { it.trim().take(60) }.filter { it.isNotBlank() }.take(30),
        "allowedModes" to allowedModes.filter { mode -> ListingMode.entries.any { it.name == mode } }.take(4),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

enum class SupportTicketType(val labelAr: String, val labelEn: String) {
    TECHNICAL_ISSUE("مشكلة تقنية", "Technical Issue"),
    COMPLAINT("شكوى", "Complaint"),
    CONTACT_ADMIN("تواصل مع الإدارة", "Contact Admin"),
    SUGGESTION("اقتراح تطوير", "App Suggestion");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): SupportTicketType =
            entries.firstOrNull { it.name == raw } ?: CONTACT_ADMIN
    }
}

enum class SupportTicketStatus(val labelAr: String, val labelEn: String) {
    OPEN("مفتوحة", "Open"),
    IN_PROGRESS("قيد المراجعة", "In Progress"),
    RESOLVED("تم الحل", "Resolved"),
    CLOSED("مغلقة", "Closed");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): SupportTicketStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val type: String = SupportTicketType.CONTACT_ADMIN.name,
    val subject: String = "",
    val message: String = "",
    val status: String = SupportTicketStatus.OPEN.name,
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: SupportTicketType get() = SupportTicketType.fromRaw(type)
    val parsedStatus: SupportTicketStatus get() = SupportTicketStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "userName" to userName.trim().take(80),
        "userEmail" to userEmail.trim().take(120),
        "type" to parsedType.name,
        "subject" to subject.trim().take(120),
        "message" to message.trim().take(1500),
        "status" to SupportTicketStatus.OPEN.name,
        "adminReply" to "",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

enum class AdminNotificationTarget(val labelAr: String, val labelEn: String) {
    ALL_USERS("جميع المستخدمين", "All Users"),
    SPECIFIC_USER("مستخدم محدد (UID)", "Specific User"),
    GOVERNORATE("محافظة محددة", "Specific Governorate"),
    CATEGORY_USERS("مستخدمو قسم محدد", "Category Users"),
    ACTIVE_USERS("المستخدمون النشطون", "Active Users"),
    INACTIVE_USERS("المستخدمون غير النشطين", "Inactive Users");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): AdminNotificationTarget =
            entries.firstOrNull { it.name == raw } ?: ALL_USERS
    }
}

@Keep
@IgnoreExtraProperties
data class AdminNotificationCampaign(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val targetType: String = AdminNotificationTarget.ALL_USERS.name,
    val targetValue: String = "",
    val titleAr: String = "",
    val titleEn: String = "",
    val bodyAr: String = "",
    val bodyEn: String = "",
    val imageUrl: String = "",
    val deepLinkRoute: String = "",
    val recipientCount: Int = 0,
    val pushDeliveredCount: Int = 0,
    val status: String = "SENT",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditEntry(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserWarning(
    @DocumentId val id: String = "",
    val userId: String = "",
    val adminUid: String = "",
    val reason: String = "",
    val message: String = "",
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationRequestRecord(
    @DocumentId val id: String = "",
    val requesterId: String = "",
    val governorateId: String = "",
    val cityId: String = "",
    val areaNameAr: String = "",
    val areaNameEn: String = "",
    val areaType: String = "OTHER",
    val status: String = "PENDING",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LegalPoliciesDoc(
    @DocumentId val id: String = "policies",
    val privacyPolicyAr: String = "",
    val privacyPolicyEn: String = "",
    val termsOfUseAr: String = "",
    val termsOfUseEn: String = "",
    val prohibitedItemsAr: String = "",
    val prohibitedItemsEn: String = "",
    val tradingPolicyAr: String = "",
    val tradingPolicyEn: String = "",
    val safetyRulesAr: String = "",
    val safetyRulesEn: String = "",
    val accountDeletionPolicyAr: String = "",
    val accountDeletionPolicyEn: String = "",
    val lastReviewedLabel: String = "Draft v1.0 — Ready for Legal Review",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AdminDashboardMetrics(
    val totalUsers: Int = 0,
    val activeUsers: Int = 0,
    val newUsersLast7Days: Int = 0,
    val verifiedUsers: Int = 0,
    val bannedUsers: Int = 0,
    val deletionRequests: Int = 0,
    val totalListings: Int = 0,
    val saleListings: Int = 0,
    val barterListings: Int = 0,
    val donationListings: Int = 0,
    val carListings: Int = 0,
    val pendingListings: Int = 0,
    val rejectedListings: Int = 0,
    val completedBarters: Int = 0,
    val completedSales: Int = 0,
    val completedDonations: Int = 0,
    val purchaseOffersCount: Int = 0,
    val openReportsCount: Int = 0,
    val openSupportTicketsCount: Int = 0,
    val listingsByGovernorate: List<Pair<String, Int>> = emptyList(),
    val dailyActivityCounts: List<Pair<String, Int>> = emptyList(),
    val weeklyActivityCounts: List<Pair<String, Int>> = emptyList(),
    val monthlyActivityCounts: List<Pair<String, Int>> = emptyList()
)

/**
 * Lightweight client-side anti-fraud & prohibited content detector.
 * Server-side rules & moderation remain the final authority.
 */
object AntiFraudGuard {
    private val suspiciousUrlRegex = Regex(
        pattern = "(https?://|www\\.|bit\\.ly|tinyurl|t\\.me/|wa\\.me/|rb\\.gy)",
        option = RegexOption.IGNORE_CASE
    )
    private val cardNumberRegex = Regex("\\b(?:\\d[ -]*?){13,16}\\b")
    private val cvvKeywordRegex = Regex("(cvv|cvc|otp|كود التحقق|الرقم السري|بطاقة البنك|الفيزا|تحويل عربون)", RegexOption.IGNORE_CASE)
    private val prohibitedKeywords = listOf(
        "سلاح", "مسدس", "بندقية", "ذخيرة", "مخدرات", "حشيش", "ترامادول",
        "أعضاء بشرية", "تزوير", "وثائق مزورة", "آثار فرعونية", "آثار للبيع",
        "firearm", "weapon", "ammunition", "narcotics", "counterfeit", "stolen"
    )

    data class SafetyCheckResult(
        val hasSuspiciousLink: Boolean = false,
        val hasPaymentOrCardRisk: Boolean = false,
        val matchedProhibitedTerm: String? = null
    ) {
        val hasWarning: Boolean get() = hasSuspiciousLink || hasPaymentOrCardRisk
        val isBlocked: Boolean get() = matchedProhibitedTerm != null
    }

    fun inspectText(text: String): SafetyCheckResult {
        val normalized = text.trim()
        if (normalized.isBlank()) return SafetyCheckResult()
        val hasLink = suspiciousUrlRegex.containsMatchIn(normalized)
        val hasCard = cardNumberRegex.containsMatchIn(normalized) || cvvKeywordRegex.containsMatchIn(normalized)
        val lower = normalized.lowercase()
        val prohibited = prohibitedKeywords.firstOrNull { lower.contains(it.lowercase()) }
        return SafetyCheckResult(
            hasSuspiciousLink = hasLink,
            hasPaymentOrCardRisk = hasCard,
            matchedProhibitedTerm = prohibited
        )
    }
}
