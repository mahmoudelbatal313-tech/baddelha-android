package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class AdminUserRow(
    val profile: PublicProfile,
    val privateUser: PrivateUser?
)

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun isVerifiedExclusiveSuperAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return SuperAdminPolicy.isExclusiveSuperAdminEmail(user.email, user.isEmailVerified)
    }

    private fun requireVerifiedSuperAdminUid(): String {
        val user = auth.currentUser
            ?: throw SecurityException("Authentication required.")
        if (!SuperAdminPolicy.isExclusiveSuperAdminEmail(user.email, user.isEmailVerified)) {
            throw SecurityException("Super Admin access is restricted exclusively to verified ${SuperAdminPolicy.EXCLUSIVE_SUPER_ADMIN_EMAIL}.")
        }
        return user.uid
    }

    private fun isFunctionUnavailable(error: Throwable): Boolean {
        val fnErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFunctionsException>()
            .firstOrNull() ?: return false
        return fnErr.code == FirebaseFunctionsException.Code.NOT_FOUND ||
            fnErr.code == FirebaseFunctionsException.Code.UNIMPLEMENTED ||
            fnErr.code == FirebaseFunctionsException.Code.UNAVAILABLE
    }

    /**
     * Refreshes Firebase Auth user, triggers server-side Custom Claims bootstrap for the exclusive
     * Super Admin account (mahmoudelbatal313@gmail.com), and refreshes ID token claims.
     */
    suspend fun bootstrapSuperAdminClaims(): Result<Boolean> {
        return try {
            val user = auth.currentUser ?: return Result.success(false)
            runCatching { user.reload().await() }
            if (!SuperAdminPolicy.isExclusiveSuperAdminEmail(user.email, user.isEmailVerified)) {
                return Result.success(false)
            }
            val callRes = runCatching {
                Firebase.functions
                    .getHttpsCallable("bootstrapSuperAdminClaims")
                    .call(emptyMap<String, Any>())
                    .await()
            }
            callRes.getOrThrow()
            user.getIdToken(true).await()
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- REMOTE APP CONFIG, POLICIES & CATEGORIES (OBSERVED BY ALL USERS) ---

    fun observeAppRemoteConfig(): Flow<AppRemoteConfig> =
        db.collection("app_config").document("settings")
            .snapshots()
            .map { snap -> snap.toObject(AppRemoteConfig::class.java) ?: AppRemoteConfig() }
            .catch { emit(AppRemoteConfig()) }

    fun observeLegalPolicies(): Flow<LegalPoliciesDoc> =
        db.collection("app_config").document("policies")
            .snapshots()
            .map { snap -> snap.toObject(LegalPoliciesDoc::class.java) ?: LegalPoliciesDoc() }
            .catch { emit(LegalPoliciesDoc()) }

    fun observeManagedCategories(): Flow<List<ManagedCategory>> =
        db.collection("categories")
            .orderBy("sortOrder", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(ManagedCategory::class.java) } }
            .catch { emit(emptyList()) }

    // --- SUPPORT TICKETS (USER + SUPER ADMIN) ---

    fun observeMySupportTickets(uid: String): Flow<List<SupportTicket>> =
        db.collection("support_tickets")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { it.toObject(SupportTicket::class.java) }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { emit(emptyList()) }

    suspend fun createSupportTicket(
        type: SupportTicketType,
        subject: String,
        message: String,
        userName: String,
        userEmail: String
    ): Result<String> {
        return try {
            val uid = auth.currentUser?.uid ?: throw SecurityException("Sign in required.")
            val ticket = SupportTicket(
                userId = uid,
                userName = userName.ifBlank { "Baddelha User" },
                userEmail = userEmail,
                type = type.name,
                subject = subject,
                message = message
            )
            val ref = db.collection("support_tickets").document()
            ref.set(ticket.toCreateMap()).await()
            Result.success(ref.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- SUPER ADMIN OBSERVERS ---

    fun observeAllSupportTickets(): Flow<List<SupportTicket>> =
        db.collection("support_tickets")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(150)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(SupportTicket::class.java) } }
            .catch { emit(emptyList()) }

    fun observeAdminListings(limitCount: Long = 200L): Flow<List<Listing>> =
        db.collection("listings")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(Listing::class.java) } }
            .catch { emit(emptyList()) }

    fun observeAdminReports(): Flow<List<SafetyReport>> =
        db.collection("reports")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(150)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(SafetyReport::class.java) } }
            .catch { emit(emptyList()) }

    fun observeAdminAuditLogs(): Flow<List<AdminAuditEntry>> =
        db.collection("admin_audit_logs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(120)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(AdminAuditEntry::class.java) } }
            .catch { emit(emptyList()) }

    fun observeNotificationCampaigns(): Flow<List<AdminNotificationCampaign>> =
        db.collection("admin_notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(AdminNotificationCampaign::class.java) } }
            .catch { emit(emptyList()) }

    fun observeLocationRequests(): Flow<List<LocationRequestRecord>> =
        db.collection("location_requests")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(120)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(LocationRequestRecord::class.java) } }
            .catch { emit(emptyList()) }

    // --- SUPER ADMIN LIVE ANALYTICS & USERS SNAPSHOT ---

    suspend fun loadAdminUsers(): Result<List<AdminUserRow>> {
        return try {
            requireVerifiedSuperAdminUid()
            val profilesSnap = db.collection("public_profiles").limit(300).get().await()
            val privSnap = db.collection("users").limit(300).get().await()
            val privMap = privSnap.documents
                .mapNotNull { it.toObject(PrivateUser::class.java) }
                .associateBy { it.userId.ifBlank { it.id } }
            val rows = profilesSnap.documents
                .mapNotNull { it.toObject(PublicProfile::class.java) }
                .map { prof ->
                    val uid = prof.userId.ifBlank { prof.id }
                    AdminUserRow(profile = prof, privateUser = privMap[uid])
                }
                .sortedByDescending { it.profile.createdAt?.seconds ?: 0L }
            Result.success(rows)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun computeLiveDashboardMetrics(): Result<AdminDashboardMetrics> {
        return try {
            requireVerifiedSuperAdminUid()
            val profiles = db.collection("public_profiles").limit(500).get().await()
                .documents.mapNotNull { it.toObject(PublicProfile::class.java) }
            val privUsers = db.collection("users").limit(500).get().await()
                .documents.mapNotNull { it.toObject(PrivateUser::class.java) }
            val listings = db.collection("listings").limit(500).get().await()
                .documents.mapNotNull { it.toObject(Listing::class.java) }
            val offers = db.collection("offers").limit(500).get().await()
                .documents.mapNotNull { it.toObject(Offer::class.java) }
            val reports = db.collection("reports").limit(300).get().await()
                .documents.mapNotNull { it.toObject(SafetyReport::class.java) }
            val tickets = db.collection("support_tickets").limit(300).get().await()
                .documents.mapNotNull { it.toObject(SupportTicket::class.java) }

            val nowMs = System.currentTimeMillis()
            val sevenDaysAgoMs = nowMs - 7L * 86_400_000L
            val fourteenDaysAgoMs = nowMs - 14L * 86_400_000L

            val activeUsers = privUsers.count {
                it.accountStatus == "ACTIVE" &&
                    ((it.updatedAt?.toDate()?.time ?: 0L) >= fourteenDaysAgoMs)
            }
            val newUsers7d = profiles.count { (it.createdAt?.toDate()?.time ?: 0L) >= sevenDaysAgoMs }
            val verifiedUsers = profiles.count { it.verified }
            val bannedUsers = privUsers.count { it.accountStatus == "SUSPENDED" }
            val deletionReqs = privUsers.count { it.accountStatus == "DELETION_REQUESTED" }

            val saleListings = listings.count {
                it.parsedMode == ListingMode.PURCHASE_ONLY || it.parsedMode == ListingMode.BARTER_OR_PURCHASE
            }
            val barterListings = listings.count {
                it.parsedMode == ListingMode.BARTER_ONLY || it.parsedMode == ListingMode.BARTER_OR_PURCHASE
            }
            val donationListings = listings.count { it.parsedMode == ListingMode.FREE_DONATION }
            val carListings = listings.count { it.category == "cars" }
            val pendingListings = listings.count {
                it.parsedStatus == ListingStatus.PENDING_REVIEW || it.moderationStatus == "PENDING"
            }
            val rejectedListings = listings.count {
                it.parsedStatus == ListingStatus.REJECTED || it.moderationStatus == "REJECTED"
            }

            val completedBarters = offers.count {
                it.parsedStatus == OfferStatus.COMPLETED && it.parsedType == OfferType.BARTER
            }
            val completedSales = offers.count {
                it.parsedStatus == OfferStatus.COMPLETED && it.parsedType == OfferType.PURCHASE
            }
            val completedDonations = offers.count {
                it.parsedStatus == OfferStatus.COMPLETED && it.parsedType == OfferType.DONATION_REQUEST
            }
            val purchaseOffersCount = offers.count { it.parsedType == OfferType.PURCHASE }
            val openReports = reports.count { it.status == "OPEN" }
            val openTickets = tickets.count { it.status == "OPEN" || it.status == "IN_PROGRESS" }

            val byGov = listings
                .groupingBy { it.governorate.ifBlank { "cairo" } }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .take(8)
                .map { it.key to it.value }

            val dayFmt = SimpleDateFormat("MM/dd", Locale.US)
            val dailyBuckets = (6 downTo 0).map { offset ->
                val cal = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -offset)
                }
                val label = dayFmt.format(cal.time)
                val count = listings.count { l ->
                    val ts = l.createdAt?.toDate() ?: return@count false
                    dayFmt.format(ts) == label
                }
                label to count
            }

            val weeklyBuckets = (3 downTo 0).map { weekOffset ->
                val endMs = nowMs - weekOffset * 7L * 86_400_000L
                val startMs = endMs - 7L * 86_400_000L
                val count = listings.count { l ->
                    val t = l.createdAt?.toDate()?.time ?: 0L
                    t in startMs..endMs
                }
                "W-${weekOffset + 1}" to count
            }

            val monthFmt = SimpleDateFormat("MMM", Locale.US)
            val monthlyBuckets = (5 downTo 0).map { mOffset ->
                val cal = Calendar.getInstance().apply { add(Calendar.MONTH, -mOffset) }
                val label = monthFmt.format(cal.time)
                val yr = cal.get(Calendar.YEAR)
                val mo = cal.get(Calendar.MONTH)
                val count = listings.count { l ->
                    val d: Date = l.createdAt?.toDate() ?: return@count false
                    val c = Calendar.getInstance().apply { time = d }
                    c.get(Calendar.YEAR) == yr && c.get(Calendar.MONTH) == mo
                }
                label to count
            }

            Result.success(
                AdminDashboardMetrics(
                    totalUsers = maxOf(profiles.size, privUsers.size),
                    activeUsers = activeUsers,
                    newUsersLast7Days = newUsers7d,
                    verifiedUsers = verifiedUsers,
                    bannedUsers = bannedUsers,
                    deletionRequests = deletionReqs,
                    totalListings = listings.size,
                    saleListings = saleListings,
                    barterListings = barterListings,
                    donationListings = donationListings,
                    carListings = carListings,
                    pendingListings = pendingListings,
                    rejectedListings = rejectedListings,
                    completedBarters = completedBarters,
                    completedSales = completedSales,
                    completedDonations = completedDonations,
                    purchaseOffersCount = purchaseOffersCount,
                    openReportsCount = openReports,
                    openSupportTicketsCount = openTickets,
                    listingsByGovernorate = byGov,
                    dailyActivityCounts = dailyBuckets,
                    weeklyActivityCounts = weeklyBuckets,
                    monthlyActivityCounts = monthlyBuckets
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- SUPER ADMIN MUTATIONS WITH IMMUTABLE AUDIT LOG ---

    private suspend fun writeAuditLog(action: String, targetType: String, targetId: String, details: String) {
        val adminUid = requireVerifiedSuperAdminUid()
        db.collection("admin_audit_logs").add(
            mapOf(
                "adminUid" to adminUid,
                "adminEmail" to SuperAdminPolicy.EXCLUSIVE_SUPER_ADMIN_EMAIL,
                "action" to action.take(80),
                "targetType" to targetType.take(60),
                "targetId" to targetId.take(128),
                "details" to details.take(600),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun manageUser(
        targetUid: String,
        action: String,
        reason: String = "",
        banDays: Int = 7
    ): Result<Unit> {
        return try {
            val adminUid = requireVerifiedSuperAdminUid()
            val fnCall = runCatching {
                Firebase.functions
                    .getHttpsCallable("adminManageUser")
                    .call(
                        mapOf(
                            "targetUid" to targetUid,
                            "action" to action,
                            "reason" to reason,
                            "banDays" to banDays
                        )
                    )
                    .await()
            }
            if (fnCall.isFailure) {
                val err = fnCall.exceptionOrNull()!!
                if (!isFunctionUnavailable(err)) return Result.failure(err)
                // Direct Super Admin Firestore path when Functions are not yet deployed
                when (action.uppercase()) {
                    "VERIFY" -> db.collection("public_profiles").document(targetUid)
                        .update(mapOf("verified" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
                    "UNVERIFY" -> db.collection("public_profiles").document(targetUid)
                        .update(mapOf("verified" to false, "updatedAt" to FieldValue.serverTimestamp())).await()
                    "TEMP_BAN", "PERM_BAN" -> db.collection("users").document(targetUid)
                        .update(mapOf("accountStatus" to "SUSPENDED", "updatedAt" to FieldValue.serverTimestamp())).await()
                    "UNBAN" -> db.collection("users").document(targetUid)
                        .update(mapOf("accountStatus" to "ACTIVE", "updatedAt" to FieldValue.serverTimestamp())).await()
                    "WARN" -> {
                        db.collection("user_warnings").add(
                            mapOf(
                                "userId" to targetUid,
                                "adminUid" to adminUid,
                                "reason" to "ADMIN_WARNING",
                                "message" to reason.take(600),
                                "acknowledged" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        db.collection("users").document(targetUid).collection("notifications").add(
                            mapOf(
                                "recipientId" to targetUid,
                                "senderId" to adminUid,
                                "type" to "SYSTEM",
                                "titleAr" to "تنبيه إداري من بدّلها",
                                "titleEn" to "Administrative Warning",
                                "bodyAr" to reason.take(280),
                                "bodyEn" to reason.take(280),
                                "refId" to "",
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                writeAuditLog("USER_$action", "USER", targetUid, reason.ifBlank { action })
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun moderateListing(
        listingId: String,
        action: String,
        reason: String = ""
    ): Result<Unit> {
        return try {
            requireVerifiedSuperAdminUid()
            val fnCall = runCatching {
                Firebase.functions
                    .getHttpsCallable("adminModerateListing")
                    .call(mapOf("listingId" to listingId, "action" to action, "reason" to reason))
                    .await()
            }
            if (fnCall.isFailure) {
                val err = fnCall.exceptionOrNull()!!
                if (!isFunctionUnavailable(err)) return Result.failure(err)
                val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                when (action.uppercase()) {
                    "APPROVE" -> {
                        updates["status"] = ListingStatus.ACTIVE.name
                        updates["moderationStatus"] = "APPROVED"
                        updates["rejectionReason"] = ""
                    }
                    "REJECT" -> {
                        updates["status"] = ListingStatus.REJECTED.name
                        updates["moderationStatus"] = "REJECTED"
                        updates["rejectionReason"] = reason.ifBlank { "مخالفة سياسة النشر" }.take(400)
                    }
                    "REQUEST_EDIT" -> {
                        updates["status"] = ListingStatus.PENDING_REVIEW.name
                        updates["moderationStatus"] = "EDIT_REQUESTED"
                        updates["moderationNote"] = reason.ifBlank { "يرجى مراجعة وتعديل تفاصيل الإعلان" }.take(400)
                    }
                    "HIDE" -> {
                        updates["moderationStatus"] = "FLAGGED"
                        updates["moderationNote"] = reason.take(400)
                    }
                    "REMOVE" -> {
                        updates["status"] = ListingStatus.REMOVED.name
                        updates["moderationStatus"] = "REMOVED"
                        updates["rejectionReason"] = reason.take(400)
                    }
                    "FEATURE" -> updates["featured"] = true
                    "UNFEATURE" -> updates["featured"] = false
                }
                db.collection("listings").document(listingId).update(updates).await()
                writeAuditLog("LISTING_$action", "LISTING", listingId, reason.ifBlank { action })
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertManagedCategory(category: ManagedCategory): Result<Unit> {
        return try {
            requireVerifiedSuperAdminUid()
            val cleanId = category.id.trim().lowercase().replace(Regex("[^a-z0-9_\\-]"), "_")
            require(cleanId.isNotBlank()) { "Category ID is required." }
            db.collection("categories").document(cleanId)
                .set(category.toWriteMap(), SetOptions.merge())
                .await()
            writeAuditLog("UPSERT_CATEGORY", "CATEGORY", cleanId, "nameAr=${category.nameAr} enabled=${category.enabled}")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAppRemoteConfig(config: AppRemoteConfig): Result<Unit> {
        return try {
            requireVerifiedSuperAdminUid()
            db.collection("app_config").document("settings")
                .set(config.toWriteMap(), SetOptions.merge())
                .await()
            // Keep legacy feature_flags synchronized so existing rules/clients stay consistent
            db.collection("app_config").document("feature_flags")
                .set(
                    mapOf(
                        "carsEnabled" to config.carsEnabled,
                        "realEstateEnabled" to config.realEstateEnabled,
                        "multiPartyExchangeEnabled" to false,
                        "aiAssistantEnabled" to config.aiAssistantEnabled,
                        "smsOtpEnabled" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            writeAuditLog(
                "UPDATE_APP_SETTINGS",
                "APP_CONFIG",
                "settings",
                "maintenance=${config.maintenanceMode} cars=${config.carsEnabled} smsOtp=${config.smsOtpEnabled} ai=${config.aiAssistantEnabled}/${config.aiDailyLimitPerUser} preMod=${config.requirePreModeration}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateLegalPolicies(policies: LegalPoliciesDoc): Result<Unit> {
        return try {
            requireVerifiedSuperAdminUid()
            db.collection("app_config").document("policies")
                .set(
                    mapOf(
                        "privacyPolicyAr" to policies.privacyPolicyAr,
                        "privacyPolicyEn" to policies.privacyPolicyEn,
                        "termsOfUseAr" to policies.termsOfUseAr,
                        "termsOfUseEn" to policies.termsOfUseEn,
                        "prohibitedItemsAr" to policies.prohibitedItemsAr,
                        "prohibitedItemsEn" to policies.prohibitedItemsEn,
                        "tradingPolicyAr" to policies.tradingPolicyAr,
                        "tradingPolicyEn" to policies.tradingPolicyEn,
                        "safetyRulesAr" to policies.safetyRulesAr,
                        "safetyRulesEn" to policies.safetyRulesEn,
                        "accountDeletionPolicyAr" to policies.accountDeletionPolicyAr,
                        "accountDeletionPolicyEn" to policies.accountDeletionPolicyEn,
                        "lastReviewedLabel" to policies.lastReviewedLabel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .await()
            writeAuditLog("UPDATE_LEGAL_POLICIES", "APP_CONFIG", "policies", policies.lastReviewedLabel)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendAdminNotification(
        target: AdminNotificationTarget,
        targetValue: String,
        titleAr: String,
        titleEn: String,
        bodyAr: String,
        bodyEn: String,
        imageUrl: String = "",
        deepLinkRoute: String = ""
    ): Result<Int> {
        return try {
            val adminUid = requireVerifiedSuperAdminUid()
            val fnCall = runCatching {
                Firebase.functions
                    .getHttpsCallable("adminSendPushNotification")
                    .call(
                        mapOf(
                            "targetType" to target.name,
                            "targetValue" to targetValue.trim(),
                            "titleAr" to titleAr.trim(),
                            "titleEn" to titleEn.ifBlank { titleAr }.trim(),
                            "bodyAr" to bodyAr.trim(),
                            "bodyEn" to bodyEn.ifBlank { bodyAr }.trim(),
                            "imageUrl" to imageUrl.trim(),
                            "deepLinkRoute" to deepLinkRoute.trim()
                        )
                    )
                    .await()
            }
            if (fnCall.isSuccess) {
                val map = fnCall.getOrNull()?.getData() as? Map<*, *>
                val count = (map?.get("recipientCount") as? Number)?.toInt() ?: 0
                return Result.success(count)
            }
            val err = fnCall.exceptionOrNull()!!
            if (!isFunctionUnavailable(err)) return Result.failure(err)

            // Firestore in-app notification fallback when Functions are not deployed yet
            val recipientIds: List<String> = when (target) {
                AdminNotificationTarget.SPECIFIC_USER -> listOfNotNull(targetValue.trim().takeIf { it.isNotBlank() })
                AdminNotificationTarget.GOVERNORATE -> db.collection("public_profiles")
                    .whereEqualTo("governorate", targetValue.trim())
                    .limit(200).get().await().documents.map { it.id }
                AdminNotificationTarget.CATEGORY_USERS -> db.collection("listings")
                    .whereEqualTo("category", targetValue.trim())
                    .limit(200).get().await().documents
                    .mapNotNull { it.getString("ownerId") }.distinct()
                else -> db.collection("users").limit(200).get().await().documents
                    .filter { it.getString("accountStatus") != "SUSPENDED" }
                    .map { it.id }
            }
            for (uid in recipientIds) {
                db.collection("users").document(uid).collection("notifications").add(
                    mapOf(
                        "recipientId" to uid,
                        "senderId" to adminUid,
                        "type" to "SYSTEM",
                        "titleAr" to titleAr.trim().take(120),
                        "titleEn" to titleEn.ifBlank { titleAr }.trim().take(120),
                        "bodyAr" to bodyAr.trim().take(300),
                        "bodyEn" to bodyEn.ifBlank { bodyAr }.trim().take(300),
                        "refId" to deepLinkRoute.trim().take(120),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            db.collection("admin_notifications").add(
                mapOf(
                    "adminUid" to adminUid,
                    "targetType" to target.name,
                    "targetValue" to targetValue.trim(),
                    "titleAr" to titleAr.trim().take(120),
                    "titleEn" to titleEn.ifBlank { titleAr }.trim().take(120),
                    "bodyAr" to bodyAr.trim().take(300),
                    "bodyEn" to bodyEn.ifBlank { bodyAr }.trim().take(300),
                    "imageUrl" to imageUrl.trim().take(500),
                    "deepLinkRoute" to deepLinkRoute.trim().take(120),
                    "recipientCount" to recipientIds.size,
                    "pushDeliveredCount" to 0,
                    "status" to "IN_APP_SENT",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog("SEND_ADMIN_NOTIFICATION", "NOTIFICATION_CAMPAIGN", target.name, "recipients=${recipientIds.size}")
            Result.success(recipientIds.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolveReport(
        reportId: String,
        status: String,
        priority: String,
        adminNote: String,
        actionTaken: String
    ): Result<Unit> {
        return try {
            requireVerifiedSuperAdminUid()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "priority" to priority,
                    "adminNote" to adminNote.trim().take(500),
                    "actionTaken" to actionTaken.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog("RESOLVE_REPORT", "REPORT", reportId, "status=$status action=$actionTaken")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolveSupportTicket(
        ticketId: String,
        status: SupportTicketStatus,
        adminReply: String
    ): Result<Unit> {
        return try {
            requireVerifiedSuperAdminUid()
            val fnCall = runCatching {
                Firebase.functions
                    .getHttpsCallable("adminResolveSupportTicket")
                    .call(mapOf("ticketId" to ticketId, "status" to status.name, "adminReply" to adminReply.trim()))
                    .await()
            }
            if (fnCall.isFailure) {
                val err = fnCall.exceptionOrNull()!!
                if (!isFunctionUnavailable(err)) return Result.failure(err)
                db.collection("support_tickets").document(ticketId).update(
                    mapOf(
                        "status" to status.name,
                        "adminReply" to adminReply.trim().take(1500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeAuditLog("RESOLVE_SUPPORT_TICKET", "SUPPORT_TICKET", ticketId, "status=${status.name}")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reviewLocationRequest(
        request: LocationRequestRecord,
        approve: Boolean,
        adminNote: String = ""
    ): Result<Unit> {
        return try {
            requireVerifiedSuperAdminUid()
            val decision = if (approve) "APPROVE" else "REJECT"
            if (approve) {
                val check = EgyptLocations.validateNewAreaProposal(
                    request.governorateId,
                    request.cityId,
                    request.areaNameAr
                )
                if (!check.valid) {
                    return Result.failure(IllegalArgumentException(check.errorAr))
                }
            }
            val fnCall = runCatching {
                Firebase.functions
                    .getHttpsCallable("adminReviewLocationRequest")
                    .call(
                        mapOf(
                            "requestId" to request.id,
                            "decision" to decision,
                            "areaNameAr" to request.areaNameAr.trim(),
                            "areaNameEn" to request.areaNameEn.ifBlank { request.areaNameAr }.trim(),
                            "adminNote" to adminNote.trim()
                        )
                    )
                    .await()
            }
            if (fnCall.isFailure) {
                val err = fnCall.exceptionOrNull()!!
                if (!isFunctionUnavailable(err)) return Result.failure(err)
                val reqRef = db.collection("location_requests").document(request.id)
                if (approve) {
                    val customId = "custom_${request.id}"
                    reqRef.update(
                        mapOf(
                            "status" to "APPROVED",
                            "adminNote" to adminNote.trim().take(300),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    db.collection("custom_locations").document(customId).set(
                        mapOf(
                            "governorateId" to request.governorateId,
                            "cityId" to request.cityId,
                            "areaNameAr" to request.areaNameAr.trim().take(60),
                            "areaNameEn" to request.areaNameEn.ifBlank { request.areaNameAr }.trim().take(60),
                            "areaType" to request.areaType.ifBlank { "OTHER" },
                            "active" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    ).await()
                } else {
                    reqRef.update(
                        mapOf(
                            "status" to "REJECTED",
                            "adminNote" to adminNote.ifBlank { "المنطقة مكررة أو غير صالحة" }.take(300),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                writeAuditLog(
                    "LOCATION_REQUEST_$decision",
                    "LOCATION_REQUEST",
                    request.id,
                    "${request.governorateId}/${request.cityId}:${request.areaNameAr}"
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
