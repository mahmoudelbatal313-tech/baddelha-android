package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ListingMode(val labelAr: String, val labelEn: String) {
    BARTER_ONLY("بدّل فقط", "Barter Only"),
    BARTER_OR_PURCHASE("بدّل أو اقترح سعر", "Barter or Purchase Offer"),
    PURCHASE_ONLY("اقترح سعر شراء", "Purchase Offers Only"),
    FREE_DONATION("تبرّع مجاني", "Free Donation");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String): ListingMode =
            entries.firstOrNull { it.name == raw } ?: BARTER_OR_PURCHASE
    }
}

enum class ItemCondition(val labelAr: String, val labelEn: String) {
    NEW("جديد", "New"),
    LIKE_NEW("كسر زيرو", "Like New"),
    GOOD("حالة جيدة", "Good"),
    FAIR("مقبول", "Fair");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String): ItemCondition =
            entries.firstOrNull { it.name == raw } ?: GOOD
    }
}

enum class ListingStatus(val labelAr: String, val labelEn: String) {
    DRAFT("مسودة", "Draft"),
    PENDING_REVIEW("قيد المراجعة", "Pending Review"),
    ACTIVE("منشور", "Active"),
    RESERVED("محجوز", "Reserved"),
    SOLD("تم البيع", "Sold"),
    SWAPPED("تم البدل", "Swapped"),
    DONATED("تم التبرّع", "Donated"),
    COMPLETED("تم التسليم", "Completed"),
    REJECTED("مرفوض", "Rejected"),
    EXPIRED("منتهي الصلاحية", "Expired"),
    REMOVED("محذوف", "Removed");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    val isClosed: Boolean
        get() = this == SOLD || this == SWAPPED || this == DONATED || this == COMPLETED || this == REMOVED || this == EXPIRED

    companion object {
        fun fromRaw(raw: String): ListingStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class OfferType(val labelAr: String, val labelEn: String) {
    BARTER("عرض تبديل", "Barter Offer"),
    PURCHASE("عرض سعر شراء", "Purchase Offer"),
    DONATION_REQUEST("طلب تبرّع", "Donation Request");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String): OfferType =
            entries.firstOrNull { it.name == raw } ?: BARTER
    }
}

enum class OfferStatus(val labelAr: String, val labelEn: String) {
    PENDING("قيد الانتظار", "Pending"),
    COUNTERED("عرض مضاد", "Counteroffer"),
    ACCEPTED("مقبول ومحجوز", "Accepted & Reserved"),
    REJECTED("مرفوض", "Rejected"),
    CANCELLED("ملغي", "Cancelled"),
    COMPLETED("مكتمل", "Completed");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String): OfferStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class RealEstateDealType(
    val labelAr: String,
    val labelEn: String,
    val shortBadgeAr: String,
    val shortBadgeEn: String
) {
    SALE("للبيع أو التبادل", "Sale or Swap", "للبيع", "Sale"),
    RENT_MONTHLY("إيجار شهري / تبادل سكن", "Monthly Rent / Swap", "إيجار شهري", "Monthly Rent"),
    RENT_YEARLY("إيجار سنوي / تبادل", "Yearly Rent / Swap", "إيجار سنوي", "Yearly Rent"),
    EXCHANGE_ONLY("تبادل عقاري فقط", "Property Swap Only", "تبادل عقاري", "Swap Only");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
    fun shortBadge(isArabic: Boolean): String = if (isArabic) shortBadgeAr else shortBadgeEn

    companion object {
        fun fromRaw(raw: String?): RealEstateDealType? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class RealEstatePropertyType(val labelAr: String, val labelEn: String) {
    APARTMENT("شقة", "Apartment"),
    VILLA("فيلا", "Villa"),
    DUPLEX("دوبلكس", "Duplex"),
    STUDIO("ستوديو", "Studio"),
    CHALET("شاليه", "Chalet"),
    SHOP("محل تجاري", "Shop"),
    OFFICE("مكتب إداري", "Office"),
    LAND("أرض", "Land");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): RealEstatePropertyType? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class RealEstateFinishing(val labelAr: String, val labelEn: String) {
    SUPER_LUX("سوبر لوكس", "Super Lux"),
    LUX("لوكس", "Lux"),
    FURNISHED("مفروش بالكامل", "Fully Furnished"),
    SEMI_FINISHED("نصف تشطيب", "Semi-Finished"),
    CORE_SHELL("على الطوب الأحمر", "Core & Shell");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): RealEstateFinishing? =
            entries.firstOrNull { it.name == raw }
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val governorate: String = "cairo",
    val district: String = "مدينة نصر",
    val cityId: String? = null,
    val villageId: String? = null,
    val avatarUrl: String? = null,
    val bio: String? = null,
    val verified: Boolean = false,
    val ratingAvg: Double = 0.0,
    val ratingCount: Long = 0L,
    val completedTrades: Long = 0L,
    val completedDonations: Long = 0L,
    val preferredCategories: List<String> = emptyList(),
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName,
        "governorate" to governorate,
        "district" to district,
        "cityId" to cityId?.takeIf { it.isNotBlank() },
        "villageId" to villageId?.takeIf { it.isNotBlank() },
        "avatarUrl" to avatarUrl?.takeIf { it.isNotBlank() },
        "bio" to bio?.takeIf { it.isNotBlank() },
        "verified" to false,
        "ratingAvg" to 0.0,
        "ratingCount" to 0L,
        "completedTrades" to 0L,
        "completedDonations" to 0L,
        "preferredCategories" to preferredCategories.take(12),
        "publicVisible" to true,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val phone: String? = null,
    val fcmToken: String? = null,
    val showLocationDistrict: Boolean = true,
    val allowPurchaseOffers: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val blockedUserIds: List<String> = emptyList(),
    val language: String = "ar",
    val accountStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "email" to email,
        "phone" to phone?.takeIf { it.isNotBlank() },
        "fcmToken" to fcmToken?.takeIf { it.isNotBlank() },
        "showLocationDistrict" to showLocationDistrict,
        "allowPurchaseOffers" to allowPurchaseOffers,
        "notificationsEnabled" to notificationsEnabled,
        "blockedUserIds" to blockedUserIds.take(100),
        "language" to if (language == "en") "en" else "ar",
        "accountStatus" to "ACTIVE",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Listing(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "mobile_phones",
    val condition: String = ItemCondition.GOOD.name,
    val mode: String = ListingMode.BARTER_OR_PURCHASE.name,
    val governorate: String = "cairo",
    val district: String = "مدينة نصر",
    val cityId: String? = null,
    val cityName: String? = null,
    val villageId: String? = null,
    val villageName: String? = null,
    val showDistrict: Boolean = true,
    val approximateValueEgp: Double = 0.0,
    val negotiable: Boolean = true,
    val allowPurchaseOffers: Boolean = true,
    val wantedInExchange: String? = null,
    val photoUrls: List<String> = emptyList(),
    val serviceListing: Boolean = false,
    val realEstateDealType: String? = null,
    val propertyType: String? = null,
    val areaSqm: Int? = null,
    val roomsCount: Int? = null,
    val bathroomsCount: Int? = null,
    val floorNumber: Int? = null,
    val finishingType: String? = null,
    // Vehicles & Cars structured fields
    val vehicleSubcategory: String? = null,
    val vehicleBrand: String? = null,
    val vehicleModel: String? = null,
    val vehicleTrim: String? = null,
    val vehicleYear: Int? = null,
    val vehicleMileageKm: Int? = null,
    val vehicleTransmission: String? = null,
    val vehicleFuelType: String? = null,
    val vehicleEngineCc: Int? = null,
    val vehicleColor: String? = null,
    val vehiclePaintCondition: String? = null,
    val vehicleLicenseStatus: String? = null,
    val vehicleLicenseExpiry: String? = null,
    val swapTargetType: String? = null,
    val desiredPriceDiffEgp: Double? = null,
    val willingToPayDiff: Boolean = false,
    val defectsNotes: String? = null,
    val featured: Boolean = false,
    val rejectionReason: String? = null,
    val moderationNote: String? = null,
    val status: String = ListingStatus.ACTIVE.name,
    val reservedByOfferId: String = "",
    val reservedByUserId: String = "",
    val moderationStatus: String = "APPROVED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedMode: ListingMode get() = ListingMode.fromRaw(mode)
    val parsedCondition: ItemCondition get() = ItemCondition.fromRaw(condition)
    val parsedStatus: ListingStatus get() = ListingStatus.fromRaw(status)
    val parsedRealEstateDealType: RealEstateDealType? get() = RealEstateDealType.fromRaw(realEstateDealType)
    val parsedPropertyType: RealEstatePropertyType? get() = RealEstatePropertyType.fromRaw(propertyType)
    val parsedFinishingType: RealEstateFinishing? get() = RealEstateFinishing.fromRaw(finishingType)
    val parsedVehicleSubcategory: VehicleSubcategory? get() = VehicleSubcategory.fromRaw(vehicleSubcategory)
    val parsedVehicleTransmission: VehicleTransmission? get() = VehicleTransmission.fromRaw(vehicleTransmission)
    val parsedVehicleFuelType: VehicleFuelType? get() = VehicleFuelType.fromRaw(vehicleFuelType)
    val parsedVehiclePaintCondition: VehiclePaintCondition? get() = VehiclePaintCondition.fromRaw(vehiclePaintCondition)
    val parsedVehicleLicenseStatus: VehicleLicenseStatus? get() = VehicleLicenseStatus.fromRaw(vehicleLicenseStatus)
    val parsedSwapTargetType: VehicleSwapTarget? get() = VehicleSwapTarget.fromRaw(swapTargetType)

    fun isRealEstateListing(): Boolean = category == "real_estate"
    fun isVehicleListing(): Boolean = category == "cars"
    fun requiresLegalTransferDisclaimer(): Boolean = isRealEstateListing() || isVehicleListing()

    fun canAcceptPurchaseOffers(): Boolean = when (parsedMode) {
        ListingMode.FREE_DONATION -> false
        ListingMode.PURCHASE_ONLY, ListingMode.BARTER_OR_PURCHASE -> true
        ListingMode.BARTER_ONLY -> allowPurchaseOffers
    }

    fun isRentDeal(): Boolean = isRealEstateListing() && (
        parsedRealEstateDealType == RealEstateDealType.RENT_MONTHLY ||
            parsedRealEstateDealType == RealEstateDealType.RENT_YEARLY
    )

    fun formatValueSuffix(isArabic: Boolean): String = when {
        !isRealEstateListing() -> ""
        parsedRealEstateDealType == RealEstateDealType.RENT_MONTHLY -> if (isArabic) " / شهر" else " / mo"
        parsedRealEstateDealType == RealEstateDealType.RENT_YEARLY -> if (isArabic) " / سنة" else " / yr"
        else -> ""
    }

    fun toCreateMap(requirePreModeration: Boolean = false): Map<String, Any> {
        val safeValue = if (parsedMode == ListingMode.FREE_DONATION) 0.0 else approximateValueEgp.coerceIn(0.0, 200_000_000.0)
        val isRealEstate = category == "real_estate"
        val isVehicle = category == "cars"
        val initialStatus = if (requirePreModeration) ListingStatus.PENDING_REVIEW.name else ListingStatus.ACTIVE.name
        val initialModeration = if (requirePreModeration) "PENDING" else "APPROVED"
        return mapOf(
            "ownerId" to ownerId,
            "ownerName" to ownerName.take(80),
            "title" to title.trim().take(120),
            "description" to description.trim().take(1500),
            "category" to category,
            "condition" to parsedCondition.name,
            "mode" to parsedMode.name,
            "governorate" to governorate,
            "district" to district.trim().take(80),
            "cityId" to cityId?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "cityName" to cityName?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "villageId" to villageId?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "villageName" to villageName?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "showDistrict" to showDistrict,
            "approximateValueEgp" to safeValue,
            "negotiable" to (parsedMode != ListingMode.FREE_DONATION && negotiable),
            "allowPurchaseOffers" to (parsedMode != ListingMode.FREE_DONATION && allowPurchaseOffers),
            "wantedInExchange" to wantedInExchange?.trim()?.take(300)?.takeIf { it.isNotBlank() },
            "photoUrls" to photoUrls.take(6),
            "serviceListing" to serviceListing,
            "realEstateDealType" to if (isRealEstate) parsedRealEstateDealType?.name else null,
            "propertyType" to if (isRealEstate) parsedPropertyType?.name else null,
            "areaSqm" to if (isRealEstate) areaSqm?.takeIf { it >= 1 }?.coerceIn(1, 100_000) else null,
            "roomsCount" to if (isRealEstate) roomsCount?.coerceIn(0, 50) else null,
            "bathroomsCount" to if (isRealEstate) bathroomsCount?.coerceIn(0, 20) else null,
            "floorNumber" to if (isRealEstate) floorNumber?.coerceIn(-2, 100) else null,
            "finishingType" to if (isRealEstate) parsedFinishingType?.name else null,
            "vehicleSubcategory" to if (isVehicle) parsedVehicleSubcategory?.name else null,
            "vehicleBrand" to if (isVehicle) vehicleBrand?.trim()?.take(60)?.takeIf { it.isNotBlank() } else null,
            "vehicleModel" to if (isVehicle) vehicleModel?.trim()?.take(60)?.takeIf { it.isNotBlank() } else null,
            "vehicleTrim" to if (isVehicle) vehicleTrim?.trim()?.take(60)?.takeIf { it.isNotBlank() } else null,
            "vehicleYear" to if (isVehicle) vehicleYear?.takeIf { it in EgyptianVehicleCatalog.MIN_VEHICLE_YEAR..EgyptianVehicleCatalog.MAX_VEHICLE_YEAR } else null,
            "vehicleMileageKm" to if (isVehicle) vehicleMileageKm?.coerceIn(0, EgyptianVehicleCatalog.MAX_VEHICLE_MILEAGE_KM) else null,
            "vehicleTransmission" to if (isVehicle) parsedVehicleTransmission?.name else null,
            "vehicleFuelType" to if (isVehicle) parsedVehicleFuelType?.name else null,
            "vehicleEngineCc" to if (isVehicle) vehicleEngineCc?.takeIf { it in 50..EgyptianVehicleCatalog.MAX_ENGINE_CC } else null,
            "vehicleColor" to if (isVehicle) vehicleColor?.trim()?.take(40)?.takeIf { it.isNotBlank() } else null,
            "vehiclePaintCondition" to if (isVehicle) parsedVehiclePaintCondition?.name else null,
            "vehicleLicenseStatus" to if (isVehicle) parsedVehicleLicenseStatus?.name else null,
            "vehicleLicenseExpiry" to if (isVehicle) vehicleLicenseExpiry?.trim()?.take(30)?.takeIf { it.isNotBlank() } else null,
            "swapTargetType" to if (isVehicle) parsedSwapTargetType?.name else null,
            "desiredPriceDiffEgp" to if (isVehicle) desiredPriceDiffEgp?.coerceIn(0.0, 200_000_000.0) else null,
            "willingToPayDiff" to if (isVehicle) willingToPayDiff else null,
            "defectsNotes" to if (isVehicle) defectsNotes?.trim()?.take(600)?.takeIf { it.isNotBlank() } else null,
            "featured" to false,
            "status" to initialStatus,
            "reservedByOfferId" to "",
            "reservedByUserId" to "",
            "moderationStatus" to initialModeration,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }
}

@Keep
@IgnoreExtraProperties
data class Offer(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val listingOwnerId: String = "",
    val listingOwnerName: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val offerType: String = OfferType.BARTER.name,
    val offeredListingIds: List<String> = emptyList(),
    val offeredItemsSummary: String = "",
    val proposedPriceEgp: Double = 0.0,
    val counterPriceEgp: Double? = null,
    val message: String = "",
    val status: String = OfferStatus.PENDING.name,
    val participantIds: List<String> = emptyList(),
    val handoverCode: String = "",
    val ownerConfirmedHandover: Boolean = false,
    val senderConfirmedHandover: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: OfferType get() = OfferType.fromRaw(offerType)
    val parsedStatus: OfferStatus get() = OfferStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "listingId" to listingId,
        "listingTitle" to listingTitle.take(120),
        "listingOwnerId" to listingOwnerId,
        "listingOwnerName" to listingOwnerName.take(80),
        "senderId" to senderId,
        "senderName" to senderName.take(80),
        "offerType" to parsedType.name,
        "offeredListingIds" to offeredListingIds.take(5),
        "offeredItemsSummary" to offeredItemsSummary.trim().take(500),
        "proposedPriceEgp" to if (parsedType == OfferType.PURCHASE) proposedPriceEgp.coerceIn(1.0, 200_000_000.0) else 0.0,
        "message" to message.trim().take(600),
        "status" to OfferStatus.PENDING.name,
        "participantIds" to listOf(listingOwnerId, senderId),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val ownerId: String = "",
    val ownerName: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val offerId: String? = null,
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val lastReadBy: Map<String, Long> = emptyMap(),
    val hiddenBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isUnreadFor(uid: String): Boolean {
        if (uid.isBlank() || lastSenderId.isBlank() || lastSenderId == uid) return false
        if (uid in hiddenBy) return false
        val lastReadMs = lastReadBy[uid] ?: 0L
        val updatedMs = (updatedAt ?: createdAt)?.toDate()?.time ?: Long.MAX_VALUE
        return updatedMs > lastReadMs
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val imageUrl: String? = null,
    val messageType: String = "TEXT",
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val listingMode: String = ListingMode.BARTER_OR_PURCHASE.name,
    val governorate: String = "cairo",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WishItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "mobile_phones",
    val governorate: String = "cairo",
    val estimatedBudgetEgp: Double? = null,
    val notes: String? = null,
    val wantsDonation: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(120),
        "category" to category,
        "governorate" to governorate,
        "estimatedBudgetEgp" to estimatedBudgetEgp?.coerceIn(0.0, 200_000_000.0),
        "notes" to notes?.trim()?.take(400)?.takeIf { it.isNotBlank() },
        "wantsDonation" to wantsDonation,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val type: String = "SYSTEM",
    val titleAr: String = "",
    val titleEn: String = "",
    val bodyAr: String = "",
    val bodyEn: String = "",
    val refId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val offerId: String = "",
    val listingId: String = "",
    val reviewerId: String = "",
    val reviewerName: String = "",
    val revieweeId: String = "",
    val rating: Long = 5L,
    val responseSpeedRating: Long? = null,
    val commitmentRating: Long? = null,
    val accuracyRating: Long? = null,
    val comment: String = "",
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetType: String = "LISTING",
    val targetId: String = "",
    val reason: String = "SCAM",
    val priority: String = "MEDIUM",
    val details: String = "",
    val status: String = "OPEN",
    val adminNote: String? = null,
    val actionTaken: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeatureFlags(
    @DocumentId val id: String = "feature_flags",
    val carsEnabled: Boolean = true,
    val realEstateEnabled: Boolean = true,
    val multiPartyExchangeEnabled: Boolean = false,
    val aiAssistantEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SmartMatchRecommendation(
    val listing: Listing,
    val matchScore: Int,
    val reasonsAr: List<String>,
    val reasonsEn: List<String>,
    val mutualMatch: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class SavedSearch(
    @DocumentId val id: String = "",
    val query: String = "",
    val category: String = "",
    val governorate: String = "",
    val mode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "query" to query.trim().take(120),
        "category" to category.trim().take(50),
        "governorate" to governorate.trim().take(60),
        "mode" to mode?.trim()?.take(40)?.takeIf { it.isNotBlank() },
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

data class TriPartySwapLoop(
    val myListing: Listing,
    val partnerBListing: Listing,
    val partnerCListing: Listing,
    val matchScore: Int,
    val summaryAr: String,
    val summaryEn: String
)

enum class TrustBadge(val labelAr: String, val labelEn: String) {
    VERIFIED_IDENTITY("حساب موثّق", "Verified ID"),
    GENEROUS_DONOR("متبرّع سخي", "Generous Donor"),
    EXPERIENCED_TRADER("خبير تبادل", "Pro Swapper"),
    TOP_RATED("تقييم متميز", "Top Rated");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

data class ListingDraft(
    val title: String = "",
    val description: String = "",
    val categoryId: String = "mobile_phones",
    val conditionName: String = ItemCondition.GOOD.name,
    val modeName: String = ListingMode.BARTER_OR_PURCHASE.name,
    val approxValueText: String = "",
    val wantedInExchange: String = "",
    val allowPurchaseOffers: Boolean = true,
    val negotiable: Boolean = true,
    val realEstateDealTypeName: String = RealEstateDealType.SALE.name,
    val propertyTypeName: String = RealEstatePropertyType.APARTMENT.name,
    val areaSqmText: String = "",
    val roomsText: String = "",
    val bathroomsText: String = "",
    val floorText: String = "",
    val finishingTypeName: String = RealEstateFinishing.SUPER_LUX.name,
    val vehicleSubcategoryName: String = VehicleSubcategory.PASSENGER_CARS.name,
    val vehicleBrand: String = "",
    val vehicleModel: String = "",
    val vehicleTrim: String = "",
    val vehicleYearText: String = "",
    val vehicleMileageText: String = "",
    val vehicleTransmissionName: String = VehicleTransmission.AUTOMATIC.name,
    val vehicleFuelTypeName: String = VehicleFuelType.PETROL.name,
    val vehicleEngineCcText: String = "",
    val vehicleColor: String = "",
    val vehiclePaintConditionName: String = VehiclePaintCondition.FACTORY_ORIGINAL.name,
    val vehicleLicenseStatusName: String = VehicleLicenseStatus.VALID_PERSONAL.name,
    val vehicleLicenseExpiry: String = "",
    val swapTargetTypeName: String = VehicleSwapTarget.ANY_CAR.name,
    val desiredPriceDiffText: String = "",
    val willingToPayDiff: Boolean = false,
    val defectsNotes: String = ""
) {
    val isNotEmpty: Boolean
        get() = title.isNotBlank() || description.isNotBlank() || approxValueText.isNotBlank() || wantedInExchange.isNotBlank() || vehicleBrand.isNotBlank()
}

data class GuestCatalogItem(
    val id: String = "",
    val title: String = "",
    val category: String = "mobile_phones",
    val condition: String = ItemCondition.GOOD.name,
    val mode: String = ListingMode.BARTER_OR_PURCHASE.name,
    val governorate: String = "cairo",
    val approximateValueEgp: Double = 0.0,
    val wantedInExchange: String = "",
    val photoUrl: String = ""
) {
    val parsedMode: ListingMode get() = ListingMode.fromRaw(mode)
    val parsedCondition: ItemCondition get() = ItemCondition.fromRaw(condition)
}

@Keep
@IgnoreExtraProperties
data class DonationNeedRequest(
    @DocumentId val id: String = "",
    val requesterId: String = "",
    val requesterName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "clothes",
    val governorate: String = "cairo",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "requesterId" to requesterId,
        "requesterName" to requesterName.trim().take(80),
        "title" to title.trim().take(120),
        "description" to description.trim().take(500).takeIf { it.isNotBlank() },
        "category" to category.trim().take(50),
        "governorate" to governorate.trim().take(60),
        "status" to "OPEN",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}
