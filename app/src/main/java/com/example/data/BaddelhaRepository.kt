package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class BaddelhaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isMissingIndexError(error: Throwable): Boolean {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        return fsError?.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
    }

    private fun isFunctionUnavailable(error: Throwable): Boolean {
        val fnErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFunctionsException>()
            .firstOrNull() ?: return false
        return fnErr.code == FirebaseFunctionsException.Code.NOT_FOUND ||
            fnErr.code == FirebaseFunctionsException.Code.UNIMPLEMENTED ||
            fnErr.code == FirebaseFunctionsException.Code.UNAVAILABLE
    }

    private fun <T> Flow<T>.handleSnapshotErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    // --- USER PROFILES & ACCOUNT INITIALIZATION ---

    suspend fun ensureUserInitialized(
        uid: String,
        displayName: String,
        email: String,
        avatarUrl: String?,
        defaultGovernorate: String = "cairo",
        defaultDistrict: String = "مدينة نصر"
    ): Result<Unit> {
        val publicPath = "public_profiles/$uid"
        val privatePath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Refusing cross-user initialization." }

            val publicRef = db.collection("public_profiles").document(uid)
            val publicSnap = publicRef.get().await()
            if (!publicSnap.exists()) {
                val safeName = displayName.trim().ifBlank { "عضو بدّلها" }.take(60)
                    .let { if (it.length < 2) "عضو بدّلها" else it }
                val profile = PublicProfile(
                    userId = uid,
                    displayName = safeName,
                    governorate = defaultGovernorate,
                    district = defaultDistrict,
                    avatarUrl = avatarUrl?.take(500)
                )
                publicRef.set(profile.toCreateMap()).await()
            }

            val privateRef = db.collection("users").document(uid)
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val priv = PrivateUser(
                    userId = uid,
                    email = email.take(160)
                )
                privateRef.set(priv.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$publicPath / $privatePath")
            Result.failure(e)
        }
    }

    fun observePublicProfile(userId: String): Flow<PublicProfile?> = flow {
        val uid = requireUserId()
        val path = "public_profiles/$userId"
        emitAll(
            db.collection("public_profiles").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .handleSnapshotErrors(uid, OperationType.GET, path)
        )
    }

    fun observeAllPublicProfiles(): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        val path = "public_profiles"
        emitAll(
            db.collection("public_profiles")
                .whereEqualTo("publicVisible", true)
                .limit(150)
                .snapshots()
                .map { snap -> snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observePrivateUser(userId: String): Flow<PrivateUser?> = flow {
        val uid = requireUserId()
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(PrivateUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .handleSnapshotErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun updateProfile(
        displayName: String,
        governorate: String,
        district: String,
        bio: String,
        preferredCategories: List<String>,
        syncDisplayName: Boolean = true
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "public_profiles/$uid"
        return try {
            val safeName = displayName.trim().take(60)
            require(safeName.length >= 2) { "Display name must be at least 2 characters" }
            val payload = mutableMapOf<String, Any>(
                "displayName" to safeName,
                "governorate" to governorate,
                "district" to district.trim().take(80).ifBlank { EgyptLocations.findById(governorate).districtsAr.first() },
                "preferredCategories" to preferredCategories.take(12),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            payload["bio"] = if (bio.isNotBlank()) bio.trim().take(300) else FieldValue.delete()
            db.collection("public_profiles").document(uid).update(payload).await()

            if (syncDisplayName) {
                // Sync updated displayName across user's active listings so ownerName never goes stale
                val syncedOnServer = runCatching {
                    Firebase.functions.getHttpsCallable("syncUserDisplayName")
                        .call(mapOf("displayName" to safeName))
                        .await()
                    true
                }.getOrDefault(false)
                if (!syncedOnServer) {
                    runCatching {
                        val activeSnap = db.collection("listings")
                            .whereEqualTo("ownerId", uid)
                            .whereEqualTo("status", ListingStatus.ACTIVE.name)
                            .limit(50)
                            .get()
                            .await()
                        if (!activeSnap.isEmpty) {
                            val batch = db.batch()
                            activeSnap.documents.forEach { doc ->
                                batch.update(
                                    doc.reference,
                                    mapOf(
                                        "ownerName" to safeName,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            batch.commit().await()
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(
        showLocationDistrict: Boolean,
        allowPurchaseOffers: Boolean,
        notificationsEnabled: Boolean,
        language: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "showLocationDistrict" to showLocationDistrict,
                    "allowPurchaseOffers" to allowPurchaseOffers,
                    "notificationsEnabled" to notificationsEnabled,
                    "language" to if (language == "en") "en" else "ar",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(targetUserId: String, currentBlocked: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(targetUserId != uid) { "Cannot block yourself" }
            val updated = if (targetUserId in currentBlocked) {
                currentBlocked - targetUserId
            } else {
                (currentBlocked + targetUserId).distinct().take(100)
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "blockedUserIds" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAvatarUrl(avatarUrl: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "public_profiles/$uid"
        return try {
            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "avatarUrl" to avatarUrl.take(2048),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveFcmToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (token.isBlank()) return Result.success(Unit)
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "fcmToken" to token.take(512),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestAccountDeletion(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            // Archive any active listings first so zero ghost listings remain
            val myActive = runCatching {
                db.collection("listings")
                    .whereEqualTo("ownerId", uid)
                    .whereEqualTo("status", ListingStatus.ACTIVE.name)
                    .get()
                    .await()
            }.getOrNull()
            if (myActive != null && !myActive.isEmpty) {
                myActive.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc ->
                        batch.update(
                            doc.reference,
                            mapOf(
                                "status" to ListingStatus.REMOVED.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    runCatching { batch.commit().await() }
                }
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "accountStatus" to "DELETION_REQUESTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("public_profiles").document(uid).delete().await()
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- FEATURE FLAGS & ADMIN CHECK ---

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        runCatching { user.reload().await() }
        return runCatching {
            val claims = user.getIdToken(true).await().claims
            val firebase = claims["firebase"] as? Map<*, *>
            SuperAdminPolicy.isExclusiveSuperAdminEmail(user.email, user.isEmailVerified) && claims["superAdmin"] == true && claims["role"] == "super_admin" && firebase?.get("sign_in_second_factor") == "totp" && db.collection("admins").document(user.uid).get().await().getString("role") == "super_admin"
        }.getOrDefault(false)
    }

    fun observeFeatureFlags(): Flow<FeatureFlags> = flow {
        val uid = requireUserId()
        val path = "app_config/feature_flags"
        emitAll(
            db.collection("app_config").document("feature_flags")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(FeatureFlags::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: FeatureFlags()
                    } else {
                        FeatureFlags()
                    }
                }
                .handleSnapshotErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun updateFeatureFlags(flags: FeatureFlags): Result<Unit> {
        val path = "app_config/feature_flags"
        return try {
            requireUserId()
            db.collection("app_config").document("feature_flags").set(
                mapOf(
                    "carsEnabled" to flags.carsEnabled,
                    "realEstateEnabled" to flags.realEstateEnabled,
                    "multiPartyExchangeEnabled" to flags.multiPartyExchangeEnabled,
                    "aiAssistantEnabled" to flags.aiAssistantEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- LISTINGS ---

    fun observeApprovedListings(pageLimit: Long = 40L): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        val path = "listings"
        val orderedFlow = db.collection("listings")
            .whereEqualTo("moderationStatus", "APPROVED")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(pageLimit)
            .snapshots()
            .map { snap -> snap.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                if (isMissingIndexError(error)) {
                    emitAll(
                        db.collection("listings")
                            .whereEqualTo("moderationStatus", "APPROVED")
                            .limit(100)
                            .snapshots()
                            .map { snap ->
                                snap.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                            }
                    )
                } else {
                    throw error
                }
            }
            .handleSnapshotErrors(uid, OperationType.LIST, path)
        emitAll(orderedFlow)
    }

    suspend fun fetchMoreApprovedListings(beforeTimestamp: Timestamp, pageSize: Long = 20L): Result<List<Listing>> {
        val path = "listings"
        return try {
            requireUserId()
            val snap = db.collection("listings")
                .whereEqualTo("moderationStatus", "APPROVED")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .startAfter(beforeTimestamp)
                .limit(pageSize)
                .get()
                .await()
            Result.success(snap.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchListingById(listingId: String): Result<Listing?> {
        val path = "listings/$listingId"
        return try {
            requireUserId()
            if (listingId.isBlank()) return Result.success(null)
            val snap = db.collection("listings").document(listingId).get().await()
            val listing = if (snap.exists()) {
                snap.toObject(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(listing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeMyListings(userId: String): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        val path = "listings"
        val orderedFlow = db.collection("listings")
            .whereEqualTo("ownerId", userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snap -> snap.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                if (isMissingIndexError(error)) {
                    emitAll(
                        db.collection("listings")
                            .whereEqualTo("ownerId", userId)
                            .limit(100)
                            .snapshots()
                            .map { snap ->
                                snap.toObjects(Listing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                            }
                    )
                } else {
                    throw error
                }
            }
            .handleSnapshotErrors(uid, OperationType.LIST, path)
        emitAll(orderedFlow)
    }

    suspend fun createListing(
        listing: Listing,
        allowCars: Boolean = true,
        allowRealEstate: Boolean = true,
        requirePreModeration: Boolean = false
    ): Result<String> {
        val path = "listings"
        return try {
            val uid = requireUserId()
            val security = db.collection("users_private").document(uid).get().await()
            require(auth.currentUser?.isEmailVerified == true && security.getBoolean("emailVerified") == true && security.getString("accountStatus") == "ACTIVE") { "يرجى تأكيد البريد الإلكتروني والحساب أولاً / Verify your email first" }
            require(com.example.security.EgyptianPhoneValidator.normalizeToE164(security.getString("phoneE164").orEmpty()) != null) { "يرجى إضافة رقم التواصل من مركز الأمان / Add contact phone in Security Center" }
            require(listing.title.trim().length >= 3) { "العنوان يجب أن يكون 3 أحرف على الأقل" }
            require(listing.description.trim().length >= 5) { "الوصف يجب أن يكون 5 أحرف على الأقل" }
            val safety = AntiFraudGuard.inspectText("${listing.title} ${listing.description} ${listing.wantedInExchange.orEmpty()}")
            require(!safety.isBlocked) { "يحتوي الإعلان على سلعة محظورة بموجب سياسة بدّلها" }
            if (listing.category == "cars") require(allowCars) { "قسم السيارات مغلق مؤقتاً من الإدارة" }
            if (listing.category == "real_estate") require(allowRealEstate) { "قسم العقارات مغلق مؤقتاً من الإدارة" }
            val docRef = db.collection("listings").document()
            val toSave = listing.copy(ownerId = uid)
            docRef.set(toSave.toCreateMap(requirePreModeration = requirePreModeration)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateListing(
        listing: Listing,
        allowCars: Boolean = true,
        allowRealEstate: Boolean = true
    ): Result<Unit> {
        val path = "listings/${listing.id}"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "Listing ID required" }
            require(listing.ownerId == uid) { "Only owner can edit listing" }
            require(listing.title.trim().length >= 3) { "العنوان يجب أن يكون 3 أحرف على الأقل" }
            require(listing.description.trim().length >= 5) { "الوصف يجب أن يكون 5 أحرف على الأقل" }
            val safety = AntiFraudGuard.inspectText("${listing.title} ${listing.description} ${listing.wantedInExchange.orEmpty()}")
            require(!safety.isBlocked) { "يحتوي الإعلان على سلعة محظورة بموجب سياسة بدّلها" }
            if (listing.category == "cars") require(allowCars) { "قسم السيارات مغلق مؤقتاً من الإدارة" }
            if (listing.category == "real_estate") require(allowRealEstate) { "قسم العقارات مغلق مؤقتاً من الإدارة" }
            val safeValue = if (listing.parsedMode == ListingMode.FREE_DONATION) 0.0
            else listing.approximateValueEgp.coerceIn(0.0, 200_000_000.0)
            val isRealEstate = listing.category == "real_estate"
            val isVehicle = listing.category == "cars"
            val payload = mutableMapOf<String, Any>(
                "title" to listing.title.trim().take(120),
                "description" to listing.description.trim().take(1500),
                "category" to listing.category,
                "condition" to listing.parsedCondition.name,
                "mode" to listing.parsedMode.name,
                "governorate" to listing.governorate,
                "district" to listing.district.trim().take(80),
                "showDistrict" to listing.showDistrict,
                "approximateValueEgp" to safeValue,
                "negotiable" to (listing.parsedMode != ListingMode.FREE_DONATION && listing.negotiable),
                "allowPurchaseOffers" to (listing.parsedMode != ListingMode.FREE_DONATION && listing.allowPurchaseOffers),
                "photoUrls" to listing.photoUrls.take(6),
                "serviceListing" to listing.serviceListing,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            payload["cityId"] = listing.cityId?.trim()?.take(80)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
            payload["cityName"] = listing.cityName?.trim()?.take(80)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
            payload["villageId"] = listing.villageId?.trim()?.take(80)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
            payload["villageName"] = listing.villageName?.trim()?.take(80)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
            val cleanedWanted = listing.wantedInExchange?.trim()?.take(300)
            payload["wantedInExchange"] = if (!cleanedWanted.isNullOrBlank()) cleanedWanted else FieldValue.delete()
            if (isRealEstate) {
                payload["realEstateDealType"] = listing.parsedRealEstateDealType?.name ?: FieldValue.delete()
                payload["propertyType"] = listing.parsedPropertyType?.name ?: FieldValue.delete()
                payload["areaSqm"] = listing.areaSqm?.takeIf { it >= 1 }?.coerceIn(1, 100_000) ?: FieldValue.delete()
                payload["roomsCount"] = listing.roomsCount?.coerceIn(0, 50) ?: FieldValue.delete()
                payload["bathroomsCount"] = listing.bathroomsCount?.coerceIn(0, 20) ?: FieldValue.delete()
                payload["floorNumber"] = listing.floorNumber?.coerceIn(-2, 100) ?: FieldValue.delete()
                payload["finishingType"] = listing.parsedFinishingType?.name ?: FieldValue.delete()
            } else {
                payload["realEstateDealType"] = FieldValue.delete()
                payload["propertyType"] = FieldValue.delete()
                payload["areaSqm"] = FieldValue.delete()
                payload["roomsCount"] = FieldValue.delete()
                payload["bathroomsCount"] = FieldValue.delete()
                payload["floorNumber"] = FieldValue.delete()
                payload["finishingType"] = FieldValue.delete()
            }
            if (isVehicle) {
                payload["vehicleSubcategory"] = listing.parsedVehicleSubcategory?.name ?: FieldValue.delete()
                payload["vehicleBrand"] = listing.vehicleBrand?.trim()?.take(60)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
                payload["vehicleModel"] = listing.vehicleModel?.trim()?.take(60)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
                payload["vehicleTrim"] = listing.vehicleTrim?.trim()?.take(60)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
                payload["vehicleYear"] = listing.vehicleYear?.takeIf { it in EgyptianVehicleCatalog.MIN_VEHICLE_YEAR..EgyptianVehicleCatalog.MAX_VEHICLE_YEAR } ?: FieldValue.delete()
                payload["vehicleMileageKm"] = listing.vehicleMileageKm?.coerceIn(0, EgyptianVehicleCatalog.MAX_VEHICLE_MILEAGE_KM) ?: FieldValue.delete()
                payload["vehicleTransmission"] = listing.parsedVehicleTransmission?.name ?: FieldValue.delete()
                payload["vehicleFuelType"] = listing.parsedVehicleFuelType?.name ?: FieldValue.delete()
                payload["vehicleEngineCc"] = listing.vehicleEngineCc?.takeIf { it in 50..EgyptianVehicleCatalog.MAX_ENGINE_CC } ?: FieldValue.delete()
                payload["vehicleColor"] = listing.vehicleColor?.trim()?.take(40)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
                payload["vehiclePaintCondition"] = listing.parsedVehiclePaintCondition?.name ?: FieldValue.delete()
                payload["vehicleLicenseStatus"] = listing.parsedVehicleLicenseStatus?.name ?: FieldValue.delete()
                payload["vehicleLicenseExpiry"] = listing.vehicleLicenseExpiry?.trim()?.take(30)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
                payload["swapTargetType"] = listing.parsedSwapTargetType?.name ?: FieldValue.delete()
                payload["desiredPriceDiffEgp"] = listing.desiredPriceDiffEgp?.coerceIn(0.0, 200_000_000.0) ?: FieldValue.delete()
                payload["willingToPayDiff"] = listing.willingToPayDiff
                payload["defectsNotes"] = listing.defectsNotes?.trim()?.take(600)?.takeIf { it.isNotBlank() } ?: FieldValue.delete()
            } else {
                payload["vehicleSubcategory"] = FieldValue.delete()
                payload["vehicleBrand"] = FieldValue.delete()
                payload["vehicleModel"] = FieldValue.delete()
                payload["vehicleTrim"] = FieldValue.delete()
                payload["vehicleYear"] = FieldValue.delete()
                payload["vehicleMileageKm"] = FieldValue.delete()
                payload["vehicleTransmission"] = FieldValue.delete()
                payload["vehicleFuelType"] = FieldValue.delete()
                payload["vehicleEngineCc"] = FieldValue.delete()
                payload["vehicleColor"] = FieldValue.delete()
                payload["vehiclePaintCondition"] = FieldValue.delete()
                payload["vehicleLicenseStatus"] = FieldValue.delete()
                payload["vehicleLicenseExpiry"] = FieldValue.delete()
                payload["swapTargetType"] = FieldValue.delete()
                payload["desiredPriceDiffEgp"] = FieldValue.delete()
                payload["willingToPayDiff"] = FieldValue.delete()
                payload["defectsNotes"] = FieldValue.delete()
            }
            db.collection("listings").document(listing.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeListing(listingId: String): Result<Unit> {
        val path = "listings/$listingId"
        return try {
            requireUserId()
            db.collection("listings").document(listingId).update(
                mapOf(
                    "status" to ListingStatus.REMOVED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminModerateListing(listingId: String, moderationStatus: String, listingStatus: String): Result<Unit> {
        val path = "listings/$listingId"
        return try {
            requireUserId()
            db.collection("listings").document(listingId).update(
                mapOf(
                    "moderationStatus" to moderationStatus,
                    "status" to listingStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- OFFERS & ATOMIC RESERVATION TRANSACTIONS ---

    fun observeMyOffers(userId: String): Flow<List<Offer>> = flow {
        val uid = requireUserId()
        val path = "offers"
        emitAll(
            db.collection("offers")
                .whereArrayContains("participantIds", userId)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Offer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitOffer(
        listing: Listing,
        senderName: String,
        offerType: OfferType,
        offeredListingIds: List<String>,
        offeredItemsSummary: String,
        proposedPriceEgp: Double,
        message: String
    ): Result<String> {
        val path = "offers"
        return try {
            val uid = requireUserId()
            require(listing.ownerId != uid) { "لا يمكنك تقديم عرض على إعلانك الخاص" }
            require(listing.parsedStatus == ListingStatus.ACTIVE) { "الإعلان غير متاح حالياً" }

            // Strict business invariant validation matching firestore.rules
            when (listing.parsedMode) {
                ListingMode.FREE_DONATION -> {
                    require(offerType == OfferType.DONATION_REQUEST && proposedPriceEgp == 0.0 && offeredListingIds.isEmpty()) {
                        "إعلانات التبرّع لا تقبل عروضاً مالية أو تبديل"
                    }
                }
                ListingMode.BARTER_ONLY -> {
                    if (offerType == OfferType.PURCHASE) {
                        require(listing.allowPurchaseOffers && proposedPriceEgp > 0.0) {
                            "هذا الإعلان للتبديل فقط ولا يقبل عروض شراء"
                        }
                    } else {
                        require(offerType == OfferType.BARTER && proposedPriceEgp >= 0.0) {
                            "هذا الإعلان للتبديل فقط"
                        }
                    }
                }
                ListingMode.PURCHASE_ONLY -> {
                    require(offerType == OfferType.PURCHASE && proposedPriceEgp > 0.0) {
                        "يرجى إدخال سعر شراء مقترح بالجنيه المصري"
                    }
                }
                ListingMode.BARTER_OR_PURCHASE -> {
                    if (offerType == OfferType.PURCHASE) {
                        require(proposedPriceEgp > 0.0) { "يرجى إدخال سعر شراء مقترح صحيح" }
                    } else {
                        require(offerType == OfferType.BARTER && proposedPriceEgp >= 0.0) { "نوع العرض غير مسموح" }
                    }
                }
            }

            val docRef = db.collection("offers").document()
            val persistedPrice = when (offerType) {
                OfferType.DONATION_REQUEST -> 0.0
                OfferType.PURCHASE, OfferType.BARTER -> proposedPriceEgp.coerceIn(0.0, 200_000_000.0)
            }
            val offer = Offer(
                listingId = listing.id,
                listingTitle = listing.title,
                listingOwnerId = listing.ownerId,
                listingOwnerName = listing.ownerName,
                senderId = uid,
                senderName = senderName.ifBlank { "عضو بدّلها" },
                offerType = offerType.name,
                offeredListingIds = offeredListingIds.take(5),
                offeredItemsSummary = offeredItemsSummary.trim().take(500),
                proposedPriceEgp = persistedPrice,
                message = message.trim().take(600),
                status = OfferStatus.PENDING.name,
                participantIds = listOf(listing.ownerId, uid)
            )
            docRef.set(offer.toCreateMap()).await()

            // Send real-time notification to listing owner
            val notifType = if (offerType == OfferType.DONATION_REQUEST) "DONATION_REQUEST" else "OFFER_RECEIVED"
            val titleAr = when (offerType) {
                OfferType.BARTER -> "عرض تبديل جديد"
                OfferType.PURCHASE -> "اقتراح سعر شراء جديد"
                OfferType.DONATION_REQUEST -> "طلب تبرّع جديد (خيرك لغيرك)"
            }
            val titleEn = when (offerType) {
                OfferType.BARTER -> "New Barter Offer"
                OfferType.PURCHASE -> "New Purchase Offer"
                OfferType.DONATION_REQUEST -> "New Donation Request"
            }
            sendNotification(
                recipientId = listing.ownerId,
                type = notifType,
                titleAr = titleAr,
                titleEn = titleEn,
                bodyAr = "$senderName قدّم طلباً على: ${listing.title}",
                bodyEn = "$senderName sent a proposal on: ${listing.title}",
                refId = docRef.id
            )

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Server-authoritative atomic offer acceptance:
     * 1) Prefers Cloud Function `acceptOfferAtomically` (reserves target listing + buyer's offered barter listings + generates 4-digit handover PIN).
     * 2) Falls back to client Firestore atomic transaction if Cloud Functions are not yet deployed.
     */
    suspend fun acceptOfferAtomically(offer: Offer): Result<String> {
        val listingPath = "listings/${offer.listingId}"
        val offerPath = "offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(offer.listingOwnerId == uid) { "Only the listing owner can accept an offer" }

            var acceptedViaServer = false
            try {
                Firebase.functions.getHttpsCallable("acceptOfferAtomically")
                    .call(mapOf("offerId" to offer.id, "listingId" to offer.listingId))
                    .await()
                acceptedViaServer = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isFunctionUnavailable(e)) throw e
            }

            if (!acceptedViaServer) {
                val generatedPin = (1000 + SecureRandom().nextInt(9000)).toString()
                db.runTransaction { tx ->
                    val listingRef = db.collection("listings").document(offer.listingId)
                    val offerRef = db.collection("offers").document(offer.id)

                    val listingSnap = tx.get(listingRef)
                    val offerSnap = tx.get(offerRef)

                    if (!listingSnap.exists()) {
                        throw IllegalStateException("الإعلان غير موجود")
                    }
                    if (!offerSnap.exists()) {
                        throw IllegalStateException("العرض غير موجود")
                    }

                    if (listingSnap.getString("ownerId") != uid ||
                        offerSnap.getString("listingId") != offer.listingId ||
                        offerSnap.getString("listingOwnerId") != uid
                    ) {
                        throw IllegalStateException("العرض لا يرتبط بهذا الإعلان.")
                    }

                    val currentListingStatus = listingSnap.getString("status") ?: ""
                    val currentReservedOffer = listingSnap.getString("reservedByOfferId") ?: ""
                    val currentOfferStatus = offerSnap.getString("status") ?: ""

                    if (currentListingStatus != ListingStatus.ACTIVE.name || currentReservedOffer.isNotEmpty()) {
                        throw IllegalStateException("تم حجز هذا الإعلان بالفعل لعرض آخر ولا يمكن حجزه مرتين.")
                    }
                    if (currentOfferStatus !in listOf(OfferStatus.PENDING.name, OfferStatus.COUNTERED.name)) {
                        throw IllegalStateException("لا يمكن قبول هذا العرض في حالته الحالية.")
                    }

                    tx.update(
                        listingRef,
                        mapOf(
                            "status" to ListingStatus.RESERVED.name,
                            "reservedByOfferId" to offer.id,
                            "reservedByUserId" to offer.senderId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        offerRef,
                        mapOf(
                            "status" to OfferStatus.ACCEPTED.name,
                            "handoverCode" to generatedPin,
                            "ownerConfirmedHandover" to false,
                            "senderConfirmedHandover" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
            }

            // Create/open private handover chat thread & notify offer sender
            val chatId = ensureChatThread(
                listingId = offer.listingId,
                listingTitle = offer.listingTitle,
                ownerId = offer.listingOwnerId,
                ownerName = offer.listingOwnerName,
                buyerId = offer.senderId,
                buyerName = offer.senderName,
                offerId = offer.id,
                initialMessage = "تم قبول العرض وحجز الإعلان بنجاح! لننسق موعد التسليم في مكان عام آمن."
            ).getOrDefault("")

            sendNotification(
                recipientId = offer.senderId,
                type = "OFFER_ACCEPTED",
                titleAr = "تم قبول عرضك وحجز الإعلان!",
                titleEn = "Your offer was accepted & reserved!",
                bodyAr = "وافق ${offer.listingOwnerName} على عرضك لإعلان ${offer.listingTitle}",
                bodyEn = "${offer.listingOwnerName} accepted your offer for ${offer.listingTitle}",
                refId = offer.id
            )
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$listingPath | $offerPath")
            Result.failure(e)
        }
    }

    suspend fun rejectOffer(offer: Offer): Result<Unit> {
        val path = "offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(offer.listingOwnerId == uid)
            db.collection("offers").document(offer.id).update(
                mapOf(
                    "status" to OfferStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendNotification(
                recipientId = offer.senderId,
                type = "OFFER_REJECTED",
                titleAr = "تحديث بخصوص عرضك",
                titleEn = "Update on your offer",
                bodyAr = "لم يتم قبول عرضك على ${offer.listingTitle}",
                bodyEn = "Your offer on ${offer.listingTitle} was declined",
                refId = offer.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun counterPurchaseOffer(offer: Offer, counterPriceEgp: Double, note: String): Result<Unit> {
        val path = "offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(offer.listingOwnerId == uid)
            require(offer.parsedType == OfferType.PURCHASE || offer.parsedType == OfferType.BARTER)
            require(counterPriceEgp > 0.0 && counterPriceEgp <= 200_000_000.0)
            db.collection("offers").document(offer.id).update(
                mapOf(
                    "status" to OfferStatus.COUNTERED.name,
                    "counterPriceEgp" to counterPriceEgp,
                    "message" to note.trim().take(600).ifBlank { "عرض مضاد بسعر ${counterPriceEgp.toLong()} ج.م" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendNotification(
                recipientId = offer.senderId,
                type = "OFFER_COUNTERED",
                titleAr = "عرض سعر مضاد",
                titleEn = "Counteroffer received",
                bodyAr = "اقترح ${offer.listingOwnerName} سعراً مضاداً ${counterPriceEgp.toLong()} ج.م",
                bodyEn = "${offer.listingOwnerName} proposed a counteroffer of ${counterPriceEgp.toLong()} EGP",
                refId = offer.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviseCounteredPurchaseOffer(offer: Offer, newPriceEgp: Double, note: String): Result<Unit> {
        val path = "offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(offer.senderId == uid)
            require((offer.parsedType == OfferType.PURCHASE || offer.parsedType == OfferType.BARTER) && offer.parsedStatus == OfferStatus.COUNTERED)
            require(newPriceEgp >= 0.0 && (offer.parsedType != OfferType.PURCHASE || newPriceEgp > 0.0) && newPriceEgp <= 200_000_000.0)
            db.collection("offers").document(offer.id).update(
                mapOf(
                    "status" to OfferStatus.PENDING.name,
                    "proposedPriceEgp" to newPriceEgp,
                    "message" to note.trim().take(600).ifBlank { "موافق على السعر الجديد ${newPriceEgp.toLong()} ج.م" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendNotification(
                recipientId = offer.listingOwnerId,
                type = "OFFER_RECEIVED",
                titleAr = "رد على العرض المضاد",
                titleEn = "Counteroffer response",
                bodyAr = "حدّث ${offer.senderName} سعره إلى ${newPriceEgp.toLong()} ج.م",
                bodyEn = "${offer.senderName} updated their price to ${newPriceEgp.toLong()} EGP",
                refId = offer.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelOutgoingOffer(offer: Offer): Result<Unit> {
        val path = "offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(offer.senderId == uid)
            db.collection("offers").document(offer.id).update(
                mapOf(
                    "status" to OfferStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun releaseReservationAtomically(offer: Offer): Result<Unit> {
        val path = "listings/${offer.listingId} | offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(offer.listingOwnerId == uid)
            var releasedViaServer = false
            try {
                Firebase.functions.getHttpsCallable("releaseReservationAtomically")
                    .call(mapOf("offerId" to offer.id, "listingId" to offer.listingId))
                    .await()
                releasedViaServer = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isFunctionUnavailable(e)) throw e
            }

            if (!releasedViaServer) {
                db.runTransaction { tx ->
                    val listingRef = db.collection("listings").document(offer.listingId)
                    val offerRef = db.collection("offers").document(offer.id)
                    val listingSnap = tx.get(listingRef)
                    val offerSnap = tx.get(offerRef)
                    if (listingSnap.getString("ownerId") != uid ||
                        offerSnap.getString("listingId") != offer.listingId ||
                        listingSnap.getString("reservedByOfferId") != offer.id
                    ) {
                        throw IllegalStateException("العرض لا يطابق حجز هذا الإعلان.")
                    }
                    if (listingSnap.getString("status") != ListingStatus.RESERVED.name) {
                        throw IllegalStateException("الإعلان ليس في حالة حجز حالياً")
                    }
                    tx.update(
                        listingRef,
                        mapOf(
                            "status" to ListingStatus.ACTIVE.name,
                            "reservedByOfferId" to "",
                            "reservedByUserId" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        offerRef,
                        mapOf(
                            "status" to OfferStatus.CANCELLED.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmHandoverAtomically(offer: Offer): Result<Unit> =
        confirmHandoverWithPin(offer = offer, enteredPin = null, isOwner = true)

    /**
     * Supports dual handover confirmation:
     * - Owner can confirm handover directly or show the 4-digit PIN / QR code to receiver.
     * - Receiver enters the 4-digit handoverCode from the owner to confirm receipt atomically.
     */
    suspend fun confirmHandoverWithPin(
        offer: Offer,
        enteredPin: String?,
        isOwner: Boolean
    ): Result<Unit> {
        val path = "listings/${offer.listingId} | offers/${offer.id}"
        return try {
            val uid = requireUserId()
            if (isOwner) {
                require(offer.listingOwnerId == uid) { "فقط صاحب الإعلان يمكنه تأكيد التسليم المباشر" }
            } else {
                require(offer.senderId == uid) { "غير مصرح بتأكيد الاستلام" }
                val expected = offer.handoverCode.trim()
                val provided = enteredPin?.trim().orEmpty()
                if (expected.isNotEmpty() && provided != expected) {
                    return Result.failure(IllegalArgumentException("كود الاستلام غير صحيح. اطلب الكود المكون من 4 أرقام من المعلن."))
                }
            }

            var completedViaServer = false
            try {
                Firebase.functions.getHttpsCallable("confirmHandoverAtomically")
                    .call(
                        mapOf(
                            "offerId" to offer.id,
                            "listingId" to offer.listingId,
                            "enteredPin" to enteredPin.orEmpty()
                        )
                    )
                    .await()
                completedViaServer = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isFunctionUnavailable(e)) throw e
            }

            if (!completedViaServer) {
                db.runTransaction { tx ->
                    val listingRef = db.collection("listings").document(offer.listingId)
                    val offerRef = db.collection("offers").document(offer.id)
                    val profileRef = db.collection("public_profiles").document(uid)

                    val listingSnap = tx.get(listingRef)
                    val offerSnap = tx.get(offerRef)
                    val profileSnap = tx.get(profileRef)

                    if (offerSnap.getString("listingId") != offer.listingId ||
                        listingSnap.getString("reservedByOfferId") != offer.id
                    ) {
                        throw IllegalStateException("العرض لا يطابق حجز هذا الإعلان.")
                    }
                    if (listingSnap.getString("status") != ListingStatus.RESERVED.name ||
                        offerSnap.getString("status") != OfferStatus.ACCEPTED.name
                    ) {
                        throw IllegalStateException("يجب أن يكون الإعلان محجوزاً لتأكيد التسليم")
                    }

                    tx.update(
                        listingRef,
                        mapOf(
                            "status" to ListingStatus.COMPLETED.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    val offerUpdates = mutableMapOf<String, Any>(
                        "status" to OfferStatus.COMPLETED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (isOwner) {
                        offerUpdates["ownerConfirmedHandover"] = true
                    } else {
                        offerUpdates["senderConfirmedHandover"] = true
                    }
                    tx.update(offerRef, offerUpdates)

                    if (profileSnap.exists()) {
                        val counterField = if (offer.parsedType == OfferType.DONATION_REQUEST) {
                            "completedDonations"
                        } else {
                            "completedTrades"
                        }
                        tx.update(
                            profileRef,
                            mapOf(
                                counterField to FieldValue.increment(1),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
            }

            val otherUserId = if (isOwner) offer.senderId else offer.listingOwnerId
            sendNotification(
                recipientId = otherUserId,
                type = "HANDOVER_CONFIRMED",
                titleAr = "تم تأكيد التسليم بنجاح!",
                titleEn = "Handover confirmed!",
                bodyAr = "اكتملت عملية ${offer.listingTitle} — يمكنك الآن تقييم التجربة.",
                bodyEn = "Handover completed for ${offer.listingTitle} — you can now leave a review.",
                refId = offer.id
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PRIVATE CHAT (PARTICIPANT-ONLY) ---

    fun observeMyChats(userId: String): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("participantIds", userId)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeChatMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "chats/$chatId/messages"
        val orderedFlow = db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("participantIds", userId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(120)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .reversed()
            }
            .catch { error ->
                if (isMissingIndexError(error)) {
                    emitAll(
                        db.collection("chats").document(chatId).collection("messages")
                            .whereArrayContains("participantIds", userId)
                            .limit(120)
                            .snapshots()
                            .map { snap ->
                                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                            }
                    )
                } else {
                    throw error
                }
            }
            .handleSnapshotErrors(uid, OperationType.LIST, path)
        emitAll(orderedFlow)
    }

    suspend fun markChatRead(chatId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (chatId.isBlank()) return Result.success(Unit)
        return try {
            db.collection("chats").document(chatId).update(
                mapOf("lastReadBy.$uid" to System.currentTimeMillis())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun ensureChatThread(
        listingId: String,
        listingTitle: String,
        ownerId: String,
        ownerName: String,
        buyerId: String,
        buyerName: String,
        offerId: String? = null,
        initialMessage: String = "مرحباً! بخصوص هذا الإعلان على بدّلها."
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sortedPair = listOf(ownerId, buyerId).sorted()
        val chatId = "${listingId}_${sortedPair[0].take(12)}_${sortedPair[1].take(12)}"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(120)
        val path = "chats/$chatId"
        return try {
            require(ownerId != buyerId) { "Cannot chat with yourself" }
            val chatRef = db.collection("chats").document(chatId)
            val existing = chatRef.get().await()
            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "participantIds" to listOf(ownerId, buyerId),
                    "ownerId" to ownerId,
                    "ownerName" to ownerName.take(80).ifBlank { "المعلن" },
                    "buyerId" to buyerId,
                    "buyerName" to buyerName.take(80).ifBlank { "المستخدم" },
                    "listingId" to listingId,
                    "listingTitle" to listingTitle.take(120),
                    "lastMessage" to initialMessage.take(600),
                    "lastSenderId" to uid,
                    "lastReadBy" to mapOf(uid to System.currentTimeMillis()),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                offerId?.takeIf { it.isNotBlank() }?.let { payload["offerId"] = it }
                chatRef.set(payload).await()

                val senderName = if (uid == ownerId) ownerName else buyerName
                chatRef.collection("messages").document().set(
                    mapOf(
                        "senderId" to uid,
                        "senderName" to senderName.take(80).ifBlank { "عضو بدّلها" },
                        "text" to initialMessage.take(1000),
                        "messageType" to "TEXT",
                        "participantIds" to listOf(ownerId, buyerId),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun sendChatMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        imageUrl: String? = null,
        messageType: String = "TEXT"
    ): Result<Unit> {
        val path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val trimmed = text.trim().take(1000)
            require(trimmed.isNotEmpty()) { "Message cannot be empty" }
            val chatRef = db.collection("chats").document(chat.id)
            val msgPayload = mutableMapOf<String, Any>(
                "senderId" to uid,
                "senderName" to senderName.take(80).ifBlank { "عضو بدّلها" },
                "text" to trimmed,
                "messageType" to if (messageType in listOf("TEXT", "IMAGE", "MEETUP")) messageType else "TEXT",
                "participantIds" to chat.participantIds,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!imageUrl.isNullOrBlank()) {
                msgPayload["imageUrl"] = imageUrl
            }
            val batch = db.batch()
            val newMsgRef = chatRef.collection("messages").document()
            batch.set(newMsgRef, msgPayload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessage" to trimmed.take(600),
                    "lastSenderId" to uid,
                    "lastReadBy.$uid" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            val otherUid = chat.participantIds.firstOrNull { it != uid }
            if (otherUid != null) {
                sendNotification(
                    recipientId = otherUid,
                    type = "NEW_MESSAGE",
                    titleAr = "رسالة جديدة من $senderName",
                    titleEn = "New message from $senderName",
                    bodyAr = trimmed.take(120),
                    bodyEn = trimmed.take(120),
                    refId = chat.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun hideChatThread(chatId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf("hiddenBy" to FieldValue.arrayUnion(uid))
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- FAVORITES, WISHLIST & NOTIFICATIONS ---

    fun observeFavorites(userId: String): Flow<List<FavoriteItem>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/favorites"
        emitAll(
            db.collection("users").document(userId).collection("favorites")
                .limit(100)
                .snapshots()
                .map { snap -> snap.toObjects(FavoriteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun toggleFavorite(listing: Listing, currentlyFavorite: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/favorites/${listing.id}"
        return try {
            val docRef = db.collection("users").document(uid).collection("favorites").document(listing.id)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "listingId" to listing.id,
                        "listingTitle" to listing.title.take(120),
                        "listingMode" to listing.parsedMode.name,
                        "governorate" to listing.governorate,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeWishlist(userId: String): Flow<List<WishItem>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/wishlist"
        emitAll(
            db.collection("users").document(userId).collection("wishlist")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WishItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addWishItem(wish: WishItem): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/wishlist"
        return try {
            require(wish.title.trim().length >= 2)
            db.collection("users").document(uid).collection("wishlist").document()
                .set(wish.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWishItem(wishId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/wishlist/$wishId"
        return try {
            db.collection("users").document(uid).collection("wishlist").document(wishId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeSavedSearches(userId: String): Flow<List<SavedSearch>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/saved_searches"
        emitAll(
            db.collection("users").document(userId).collection("saved_searches")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap -> snap.toObjects(SavedSearch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveSearchAlert(
        query: String,
        category: String,
        governorate: String,
        mode: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/saved_searches"
        return try {
            require(query.isNotBlank() || category.isNotBlank() || governorate.isNotBlank()) {
                "يرجى اختيار كلمة بحث أو قسم أو محافظة لحفظ التنبيه"
            }
            val saved = SavedSearch(
                query = query.trim().take(120),
                category = category.trim().take(50),
                governorate = governorate.trim().take(60),
                mode = mode
            )
            db.collection("users").document(uid).collection("saved_searches").document()
                .set(saved.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedSearch(searchId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/saved_searches/$searchId"
        return try {
            db.collection("users").document(uid).collection("saved_searches").document(searchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchPublicGuestCatalog(): Result<List<GuestCatalogItem>> {
        return try {
            val result = Firebase.functions.getHttpsCallable("getPublicCatalogPreview")
                .call(emptyMap<String, Any>())
                .await()
            @Suppress("UNCHECKED_CAST")
            val payload = result.data as? Map<String, Any?> ?: emptyMap()
            @Suppress("UNCHECKED_CAST")
            val rawItems = payload["items"] as? List<Map<String, Any?>> ?: emptyList()
            val items = rawItems.map { m ->
                GuestCatalogItem(
                    id = m["id"]?.toString().orEmpty(),
                    title = m["title"]?.toString().orEmpty(),
                    category = m["category"]?.toString().orEmpty().ifBlank { "mobile_phones" },
                    condition = m["condition"]?.toString().orEmpty().ifBlank { ItemCondition.GOOD.name },
                    mode = m["mode"]?.toString().orEmpty().ifBlank { ListingMode.BARTER_OR_PURCHASE.name },
                    governorate = m["governorate"]?.toString().orEmpty().ifBlank { "cairo" },
                    approximateValueEgp = (m["approximateValueEgp"] as? Number)?.toDouble() ?: 0.0,
                    wantedInExchange = m["wantedInExchange"]?.toString().orEmpty(),
                    photoUrl = m["photoUrl"]?.toString().orEmpty()
                )
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap -> snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            db.collection("users").document(uid).collection("notifications")
                .document(notificationId).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun sendNotification(
        recipientId: String,
        type: String,
        titleAr: String,
        titleEn: String,
        bodyAr: String,
        bodyEn: String,
        refId: String
    ) {
        val senderId = auth.currentUser?.uid ?: return
        val path = "users/$recipientId/notifications"
        try {
            db.collection("users").document(recipientId).collection("notifications").document().set(
                mapOf(
                    "recipientId" to recipientId,
                    "senderId" to senderId,
                    "type" to type,
                    "titleAr" to titleAr.take(120),
                    "titleEn" to titleEn.take(120),
                    "bodyAr" to bodyAr.take(300),
                    "bodyEn" to bodyEn.take(300),
                    "refId" to refId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    // --- REVIEWS & SAFETY REPORTS ---

    fun observeReviews(): Flow<List<Review>> = flow {
        val uid = requireUserId()
        val path = "reviews"
        val orderedFlow = db.collection("reviews")
            .whereEqualTo("publicVisible", true)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(200)
            .snapshots()
            .map { snap -> snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                if (isMissingIndexError(error)) {
                    emitAll(
                        db.collection("reviews")
                            .whereEqualTo("publicVisible", true)
                            .limit(200)
                            .snapshots()
                            .map { snap ->
                                snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                            }
                    )
                } else {
                    throw error
                }
            }
            .handleSnapshotErrors(uid, OperationType.LIST, path)
        emitAll(orderedFlow)
    }

    suspend fun submitReview(
        offer: Offer,
        reviewerName: String,
        rating: Int,
        comment: String,
        responseSpeedRating: Int? = null,
        commitmentRating: Int? = null,
        accuracyRating: Int? = null
    ): Result<Unit> {
        val path = "reviews"
        return try {
            val uid = requireUserId()
            require(offer.parsedStatus == OfferStatus.COMPLETED) { "التقييم متاح بعد إتمام التسليم فقط" }
            val revieweeId = if (uid == offer.listingOwnerId) offer.senderId else offer.listingOwnerId
            val docId = "${offer.id}_${uid}".take(120)
            val payload = mutableMapOf<String, Any>(
                "offerId" to offer.id,
                "listingId" to offer.listingId,
                "reviewerId" to uid,
                "reviewerName" to reviewerName.take(80).ifBlank { "عضو بدّلها" },
                "revieweeId" to revieweeId,
                "rating" to rating.coerceIn(1, 5),
                "comment" to comment.trim().take(500),
                "publicVisible" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            responseSpeedRating?.let { payload["responseSpeedRating"] = it.coerceIn(1, 5) }
            commitmentRating?.let { payload["commitmentRating"] = it.coerceIn(1, 5) }
            accuracyRating?.let { payload["accuracyRating"] = it.coerceIn(1, 5) }
            db.collection("reviews").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reporterName: String,
        targetType: String,
        targetId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            require(details.trim().length >= 3) { "يرجى توضيح تفاصيل البلاغ" }
            db.collection("reports").document().set(
                mapOf(
                    "reporterId" to uid,
                    "reporterName" to reporterName.take(80).ifBlank { "عضو بدّلها" },
                    "targetType" to targetType,
                    "targetId" to targetId.take(128),
                    "reason" to reason,
                    "details" to details.trim().take(1000),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeReports(isAdmin: Boolean, userId: String): Flow<List<SafetyReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        val query = if (isAdmin) {
            db.collection("reports").limit(100)
        } else {
            db.collection("reports").whereEqualTo("reporterId", userId).limit(100)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    // --- COMMUNITY DONATION NEED REQUESTS ("طلبات الإحتياج") ---

    fun observeCommunityDonationNeeds(limitCount: Long = 60L): Flow<List<DonationNeedRequest>> = flow {
        val uid = requireUserId()
        val path = "donation_requests"
        emitAll(
            db.collection("donation_requests")
                .whereEqualTo("status", "OPEN")
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DonationNeedRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .handleSnapshotErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createDonationNeedRequest(request: DonationNeedRequest): Result<Unit> {
        val path = "donation_requests"
        return try {
            val uid = requireUserId()
            require(request.title.trim().length >= 3) { "يرجى كتابة عنوان واضح لطلب الاحتياج" }
            val payload = request.copy(requesterId = uid).toCreateMap()
            db.collection("donation_requests").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markDonationNeedStatus(requestId: String, newStatus: String): Result<Unit> {
        val path = "donation_requests/$requestId"
        return try {
            requireUserId()
            require(newStatus in listOf("OPEN", "FULFILLED", "REMOVED"))
            db.collection("donation_requests").document(requestId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveReport(reportId: String, status: String, adminNote: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "adminNote" to adminNote.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserVerified(targetUserId: String, verified: Boolean): Result<Unit> {
        val path = "public_profiles/$targetUserId"
        return try {
            requireUserId()
            db.collection("public_profiles").document(targetUserId).update(
                mapOf(
                    "verified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFcmToken(
        uid: String,
        token: String,
        deviceId: String? = null,
        appVersion: String = ""
    ): Result<Unit> {
        val clean = token.trim()
        if (clean.length < 10 || clean.length > 512) return Result.success(Unit)
        val safeDeviceId = deviceId?.trim()?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")?.take(128)
        val path = if (!safeDeviceId.isNullOrBlank()) "users/$uid/fcm_tokens/$safeDeviceId" else "users/$uid"
        return try {
            requireUserId()
            if (!safeDeviceId.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any>(
                    "deviceId" to safeDeviceId,
                    "token" to clean,
                    "platform" to "android",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (appVersion.isNotBlank()) {
                    payload["appVersion"] = appVersion.take(40)
                }
                db.collection("users")
                    .document(uid)
                    .collection("fcm_tokens")
                    .document(safeDeviceId)
                    .set(payload)
                    .await()
            }
            // Mirror latest token to legacy field for single-field fallback compatibility
            runCatching {
                db.collection("users").document(uid).update(
                    mapOf(
                        "fcmToken" to clean,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Removes ONLY the signing-out device's FCM token from `users/{uid}/fcm_tokens/{deviceId}`
     * so other phones logged into the same account continue receiving push notifications.
     */
    suspend fun clearFcmToken(uid: String, deviceId: String? = null): Result<Unit> {
        if (uid.isBlank()) return Result.success(Unit)
        val safeDeviceId = deviceId?.trim()?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")?.take(128)
        val path = if (!safeDeviceId.isNullOrBlank()) "users/$uid/fcm_tokens/$safeDeviceId" else "users/$uid"
        return try {
            requireUserId()
            if (!safeDeviceId.isNullOrBlank()) {
                db.collection("users")
                    .document(uid)
                    .collection("fcm_tokens")
                    .document(safeDeviceId)
                    .delete()
                    .await()
            } else {
                db.collection("users").document(uid).update(
                    mapOf(
                        "fcmToken" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes ALL registered device tokens under `users/{uid}/fcm_tokens` during account deletion.
     */
    suspend fun clearAllFcmTokens(uid: String): Result<Unit> {
        if (uid.isBlank()) return Result.success(Unit)
        val path = "users/$uid/fcm_tokens"
        return try {
            requireUserId()
            val snap = db.collection("users").document(uid).collection("fcm_tokens").get().await()
            if (!snap.isEmpty) {
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            runCatching {
                db.collection("users").document(uid).update(
                    mapOf("fcmToken" to "", "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Submits an unlisted Egyptian village/ezba/naga to `location_requests` for Super Admin review.
     */
    suspend fun submitLocationRequest(
        governorateId: String,
        cityId: String,
        areaNameAr: String,
        areaType: String = "OTHER"
    ): Result<Unit> {
        val cleanAr = areaNameAr.trim().take(60)
        val validation = EgyptLocations.validateNewAreaProposal(governorateId, cityId, cleanAr)
        if (!validation.valid) {
            return Result.failure(IllegalArgumentException(validation.errorAr.ifBlank { "Invalid location request fields" }))
        }
        val path = "location_requests"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("location_requests").document()
            docRef.set(
                mapOf(
                    "requesterId" to uid,
                    "governorateId" to governorateId,
                    "cityId" to cityId,
                    "areaNameAr" to cleanAr,
                    "areaNameEn" to cleanAr,
                    "areaType" to areaType,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Loads Super-Admin-approved dynamic locations from `custom_locations` for live in-memory merge.
     */
    suspend fun loadApprovedCustomLocations(): List<ApprovedCustomLocation> {
        return try {
            if (auth.currentUser == null) return emptyList()
            val snap = db.collection("custom_locations")
                .whereEqualTo("active", true)
                .limit(500)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val govId = doc.getString("governorateId").orEmpty()
                val cityId = doc.getString("cityId").orEmpty()
                val nameAr = doc.getString("areaNameAr").orEmpty()
                if (govId.isBlank() || cityId.isBlank() || nameAr.length < 2) {
                    null
                } else {
                    ApprovedCustomLocation(
                        id = doc.id,
                        governorateId = govId,
                        cityId = cityId,
                        areaNameAr = nameAr,
                        areaNameEn = doc.getString("areaNameEn").orEmpty().ifBlank { nameAr },
                        areaType = doc.getString("areaType").orEmpty().ifBlank { "OTHER" }
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }
}

