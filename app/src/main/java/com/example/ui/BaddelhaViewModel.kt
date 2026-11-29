package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AiFairTradeEvaluation
import com.example.data.AiListingSuggestion
import com.example.data.AiMatchAdvice
import com.example.data.AiModerationResult
import com.example.data.AppNotification
import com.example.data.BaddelhaCrashReporter
import com.example.data.BaddelhaRepository
import com.example.data.BaddelhaStorageService
import com.example.data.ChatMessage
import com.example.data.ChatThread
import com.example.data.DonationNeedRequest
import com.example.data.EgyptLocations
import com.example.data.FavoriteItem
import com.example.data.FcmTokenSyncManager
import com.example.data.FeatureFlags
import com.example.data.GeminiAiService
import com.example.data.ItemCondition
import com.example.data.LanguagePreferences
import com.example.data.Listing
import com.example.data.ListingDraft
import com.example.data.ListingMode
import com.example.data.ListingStatus
import com.example.data.Offer
import com.example.data.OfferType
import com.example.data.PrivateUser
import com.example.data.PublicProfile
import com.example.data.Review
import com.example.data.SafetyReport
import com.example.data.SavedSearch
import com.example.data.SmartMatchRecommendation
import com.example.data.SmartMatchingEngine
import com.example.data.TriPartySwapLoop
import com.example.data.WishItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiAssistState<out T> {
    data object Idle : AiAssistState<Nothing>
    data object Loading : AiAssistState<Nothing>
    data class Success<T>(val data: T) : AiAssistState<T>
    data class Error(val message: String) : AiAssistState<Nothing>
}

enum class ListingSortOption(val labelAr: String, val labelEn: String) {
    NEWEST("الأحدث", "Newest"),
    NEAREST("الأقرب لمحافظتك", "Nearest"),
    VALUE_LOW_HIGH("الأقل قيمة", "Value: Low to High"),
    VALUE_HIGH_LOW("الأعلى قيمة", "Value: High to Low");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

data class HomeFilterState(
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val selectedMode: ListingMode? = null,
    val selectedCondition: ItemCondition? = null,
    val selectedGovernorateId: String? = null,
    val selectedRealEstateDealType: com.example.data.RealEstateDealType? = null,
    val selectedPropertyType: com.example.data.RealEstatePropertyType? = null,
    val donationOnlyFilter: Boolean = false,
    val purchaseEligibleOnly: Boolean = false,
    val sortBy: ListingSortOption = ListingSortOption.NEWEST
)

@OptIn(ExperimentalCoroutinesApi::class)
class BaddelhaViewModel(
    private val repository: BaddelhaRepository,
    private val aiService: GeminiAiService,
    private val preferences: LanguagePreferences,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String,
    val currentUserAvatar: String?,
    private val storageService: BaddelhaStorageService = BaddelhaStorageService()
) : ViewModel() {

    companion object {
        private const val TAG = "BaddelhaVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toSafeUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                BaddelhaCrashReporter.recordNonFatal(TAG, rootError, operation = "stream_collect")
                emit(UiState.Error(rootError.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _filterState = MutableStateFlow(HomeFilterState())
    val filterState: StateFlow<HomeFilterState> = _filterState.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)

    private val _aiListingState = MutableStateFlow<AiAssistState<AiListingSuggestion>>(AiAssistState.Idle)
    val aiListingState: StateFlow<AiAssistState<AiListingSuggestion>> = _aiListingState.asStateFlow()

    private val _aiMatchAdviceState = MutableStateFlow<AiAssistState<AiMatchAdvice>>(AiAssistState.Idle)
    val aiMatchAdviceState: StateFlow<AiAssistState<AiMatchAdvice>> = _aiMatchAdviceState.asStateFlow()

    private val _aiFairTradeState = MutableStateFlow<AiAssistState<AiFairTradeEvaluation>>(AiAssistState.Idle)
    val aiFairTradeState: StateFlow<AiAssistState<AiFairTradeEvaluation>> = _aiFairTradeState.asStateFlow()

    private val _extraPaginatedListings = MutableStateFlow<List<Listing>>(emptyList())
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _hasMoreListings = MutableStateFlow(true)
    val hasMoreListings: StateFlow<Boolean> = _hasMoreListings.asStateFlow()

    private val _singleListingMap = MutableStateFlow<Map<String, Listing>>(emptyMap())
    val singleListingMap: StateFlow<Map<String, Listing>> = _singleListingMap.asStateFlow()

    private val _refreshTrigger = MutableStateFlow(0)

    val isArabic: StateFlow<Boolean> = preferences.isArabicFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        true
    )

    val selectedGovernorate: StateFlow<String> = preferences.selectedGovernorateFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        "cairo"
    )

    val selectedDistrict: StateFlow<String> = preferences.selectedDistrictFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        "مدينة نصر"
    )

    val themeMode: StateFlow<String> = preferences.themeModeFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        "SYSTEM"
    )

    val themePreset: StateFlow<String> = preferences.themePresetFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        "BADDELHA_EMERALD"
    )

    val listingDraft: StateFlow<ListingDraft> = preferences.listingDraftFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        ListingDraft()
    )

    val myProfileState: StateFlow<UiState<PublicProfile?>> =
        repository.observePublicProfile(currentUserId).toSafeUiState("Failed to load profile")

    val privateUserState: StateFlow<UiState<PrivateUser?>> =
        repository.observePrivateUser(currentUserId).toSafeUiState("Failed to load account settings")

    val allProfilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observeAllPublicProfiles().toSafeUiState("Failed to load profiles")

    private val liveListingsFlow: Flow<List<Listing>> =
        _refreshTrigger.flatMapLatest { repository.observeApprovedListings(pageLimit = 40L) }

    val listingsState: StateFlow<UiState<List<Listing>>> =
        combine(liveListingsFlow, _extraPaginatedListings) { live, extra ->
            val seen = LinkedHashMap<String, Listing>()
            live.forEach { seen[it.id] = it }
            extra.forEach { if (!seen.containsKey(it.id)) seen[it.id] = it }
            seen.values.toList()
        }.toSafeUiState("Failed to load listings")

    val myListingsState: StateFlow<UiState<List<Listing>>> =
        repository.observeMyListings(currentUserId).toSafeUiState("Failed to load your listings")

    val offersState: StateFlow<UiState<List<Offer>>> =
        repository.observeMyOffers(currentUserId).toSafeUiState("Failed to load offers")

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeMyChats(currentUserId).toSafeUiState("Failed to load messages")

    val activeChatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatId.flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeChatMessages(chatId, currentUserId)
        }.toSafeUiState("Failed to load chat messages")

    val favoritesState: StateFlow<UiState<List<FavoriteItem>>> =
        repository.observeFavorites(currentUserId).toSafeUiState("Failed to load favorites")

    val wishlistState: StateFlow<UiState<List<WishItem>>> =
        repository.observeWishlist(currentUserId).toSafeUiState("Failed to load wishlist")

    val communityNeedsState: StateFlow<UiState<List<DonationNeedRequest>>> =
        repository.observeCommunityDonationNeeds().toSafeUiState("Failed to load need requests")

    val savedSearchesState: StateFlow<UiState<List<SavedSearch>>> =
        repository.observeSavedSearches(currentUserId).toSafeUiState("Failed to load saved searches")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toSafeUiState("Failed to load notifications")

    val reviewsState: StateFlow<UiState<List<Review>>> =
        repository.observeReviews().toSafeUiState("Failed to load reviews")

    val featureFlagsState: StateFlow<UiState<FeatureFlags>> =
        repository.observeFeatureFlags().toSafeUiState("Failed to load feature flags")

    val reportsState: StateFlow<UiState<List<SafetyReport>>> =
        _isAdmin.flatMapLatest { admin ->
            repository.observeReports(admin, currentUserId)
        }.toSafeUiState("Failed to load reports")

    val smartMatches: StateFlow<List<SmartMatchRecommendation>> = combine(
        myProfileState,
        privateUserState,
        wishlistState,
        myListingsState,
        listingsState,
        allProfilesState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profile = (values[0] as? UiState.Success<PublicProfile?>)?.data
        @Suppress("UNCHECKED_CAST")
        val priv = (values[1] as? UiState.Success<PrivateUser?>)?.data
        @Suppress("UNCHECKED_CAST")
        val wishes = (values[2] as? UiState.Success<List<WishItem>>)?.data.orEmpty()
        @Suppress("UNCHECKED_CAST")
        val mine = (values[3] as? UiState.Success<List<Listing>>)?.data.orEmpty()
        @Suppress("UNCHECKED_CAST")
        val allListings = (values[4] as? UiState.Success<List<Listing>>)?.data.orEmpty()
        @Suppress("UNCHECKED_CAST")
        val allProfiles = (values[5] as? UiState.Success<List<PublicProfile>>)?.data.orEmpty()

        SmartMatchingEngine.computeRecommendations(
            currentUserId = currentUserId,
            userGovernorate = profile?.governorate ?: selectedGovernorate.value,
            userDistrict = profile?.district ?: selectedDistrict.value,
            preferredCategories = profile?.preferredCategories.orEmpty(),
            userWishlist = wishes,
            userActiveListings = mine.filter { it.parsedStatus == ListingStatus.ACTIVE },
            allActiveListings = allListings,
            sellerProfiles = allProfiles.associateBy { it.userId },
            blockedUserIds = priv?.blockedUserIds?.toSet().orEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    val triPartyLoops: StateFlow<List<TriPartySwapLoop>> = combine(
        privateUserState,
        myListingsState,
        listingsState
    ) { privState, myState, allState ->
        val blocked = (privState as? UiState.Success)?.data?.blockedUserIds?.toSet().orEmpty()
        val mine = (myState as? UiState.Success)?.data.orEmpty()
        val all = (allState as? UiState.Success)?.data.orEmpty()
        SmartMatchingEngine.findTriPartyBarterLoops(
            currentUserId = currentUserId,
            userActiveListings = mine,
            allActiveListings = all,
            blockedUserIds = blocked
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            BaddelhaCrashReporter.setSessionContext(
                language = if (isArabic.value) "ar" else "en",
                isDebug = BuildConfig.DEBUG
            )
            repository.ensureUserInitialized(
                uid = currentUserId,
                displayName = currentUserDisplayName,
                email = currentUserEmail,
                avatarUrl = currentUserAvatar,
                defaultGovernorate = selectedGovernorate.value,
                defaultDistrict = selectedDistrict.value
            )
            _isAdmin.value = repository.checkIsAdmin()
            val approvedAreas = repository.loadApprovedCustomLocations()
            if (approvedAreas.isNotEmpty()) {
                EgyptLocations.mergeApprovedCustomLocations(approvedAreas)
            }
        }
    }

    fun submitCustomAreaRequest(governorateId: String, cityId: String, areaNameAr: String) {
        viewModelScope.launch {
            repository.submitLocationRequest(
                governorateId = governorateId,
                cityId = cityId,
                areaNameAr = areaNameAr,
                areaType = "OTHER"
            ).onSuccess {
                _actionMessage.value = if (isArabic.value) {
                    "تم اختيار «$areaNameAr» وإرسالها للإدارة لإضافتها للدليل"
                } else {
                    "Selected '$areaNameAr' and submitted for admin directory review"
                }
            }
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setThemePreset(presetName: String) {
        viewModelScope.launch {
            preferences.setThemePreset(presetName)
        }
    }

    private fun formatFriendlyError(e: Throwable, fallbackAr: String, fallbackEn: String): String {
        val raw = e.message.orEmpty()
        return if (raw.contains("PERMISSION_DENIED", ignoreCase = true) ||
            raw.contains("Missing or insufficient permissions", ignoreCase = true)
        ) {
            if (isArabic.value) {
                "تحقق من تأكيد البريد الإلكتروني وحالة الحساب، وأضف رقم التواصل قبل نشر الإعلان."
            } else {
                "Verify your email and account status; add a contact phone before publishing."
            }
        } else {
            e.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isArabic.value) fallbackAr else fallbackEn
        }
    }

    fun computeLiveRating(userId: String, profile: PublicProfile?): Pair<Double, Long> {
        if (profile != null && profile.ratingCount > 0L) {
            return profile.ratingAvg to profile.ratingCount
        }
        val allReviews = (reviewsState.value as? UiState.Success)?.data.orEmpty()
        val userReviews = allReviews.filter { it.revieweeId == userId }
        if (userReviews.isEmpty()) return 0.0 to 0L
        val avg = userReviews.map { it.rating.toDouble() }.average()
        return avg to userReviews.size.toLong()
    }

    fun clearBannerMessages() {
        _actionMessage.value = null
        _actionError.value = null
    }

    fun setLanguage(arabic: Boolean) {
        viewModelScope.launch {
            preferences.setArabic(arabic)
            val priv = (privateUserState.value as? UiState.Success)?.data
            if (priv != null) {
                repository.updatePrivacySettings(
                    showLocationDistrict = priv.showLocationDistrict,
                    allowPurchaseOffers = priv.allowPurchaseOffers,
                    notificationsEnabled = priv.notificationsEnabled,
                    language = if (arabic) "ar" else "en"
                )
            }
        }
    }

    fun setLocation(governorateId: String, district: String) {
        viewModelScope.launch {
            preferences.setLocation(governorateId, district)
            val prof = (myProfileState.value as? UiState.Success)?.data
            if (prof != null) {
                repository.updateProfile(
                    displayName = prof.displayName,
                    governorate = governorateId,
                    district = district,
                    bio = prof.bio.orEmpty(),
                    preferredCategories = prof.preferredCategories,
                    syncDisplayName = false
                )
            }
        }
    }

    fun updateFilter(transform: (HomeFilterState) -> HomeFilterState) {
        _filterState.value = transform(_filterState.value)
    }

    fun setActiveChat(chatId: String?) {
        _activeChatId.value = chatId
    }

    fun markChatRead(chatId: String) {
        if (chatId.isBlank()) return
        viewModelScope.launch {
            repository.markChatRead(chatId)
        }
    }

    fun refreshMarketplace() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            _extraPaginatedListings.value = emptyList()
            _hasMoreListings.value = true
            _refreshTrigger.value += 1
            delay(450L)
            _isRefreshing.value = false
        }
    }

    fun loadMoreListings() {
        if (_isLoadingMore.value || !_hasMoreListings.value) return
        val current = (listingsState.value as? UiState.Success)?.data.orEmpty()
        val lastTimestamp = current.lastOrNull()?.createdAt ?: return
        viewModelScope.launch {
            _isLoadingMore.value = true
            repository.fetchMoreApprovedListings(beforeTimestamp = lastTimestamp, pageSize = 20L)
                .onSuccess { more ->
                    if (more.isEmpty()) {
                        _hasMoreListings.value = false
                    } else {
                        val existingIds = current.map { it.id }.toSet()
                        val uniqueNew = more.filter { it.id !in existingIds }
                        if (uniqueNew.isEmpty()) {
                            _hasMoreListings.value = false
                        } else {
                            _extraPaginatedListings.value = _extraPaginatedListings.value + uniqueNew
                            if (more.size < 20) _hasMoreListings.value = false
                        }
                    }
                }
                .onFailure {
                    _hasMoreListings.value = false
                }
            _isLoadingMore.value = false
        }
    }

    fun ensureListingLoaded(listingId: String) {
        if (listingId.isBlank()) return
        val alreadyLoaded = (listingsState.value as? UiState.Success)?.data?.any { it.id == listingId } == true ||
            (myListingsState.value as? UiState.Success)?.data?.any { it.id == listingId } == true ||
            _singleListingMap.value.containsKey(listingId)
        if (alreadyLoaded) return
        viewModelScope.launch {
            repository.fetchListingById(listingId).onSuccess { listing ->
                if (listing != null) {
                    _singleListingMap.value = _singleListingMap.value + (listing.id to listing)
                }
            }
        }
    }

    fun saveDraft(draft: ListingDraft) {
        viewModelScope.launch {
            preferences.saveListingDraft(draft)
        }
    }

    fun clearDraft() {
        viewModelScope.launch {
            preferences.clearListingDraft()
        }
    }

    fun deleteUploadedPhoto(url: String) {
        viewModelScope.launch {
            storageService.deleteStorageUrl(url)
        }
    }

    suspend fun moderateListingBeforePublish(title: String, description: String): AiModerationResult {
        return aiService.moderateListingContent(title, description, isArabic.value)
    }

    fun saveSearchAlert(query: String, category: String, governorate: String, mode: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSearchAlert(query, category, governorate, mode)
                .onSuccess {
                    _actionMessage.value = if (isArabic.value) {
                        "تم حفظ التنبيه! سنخبرك فور نشر إعلان مطابق."
                    } else {
                        "Alert saved! We will notify you when a matching item is posted."
                    }
                }
                .onFailure { e ->
                    _actionError.value = formatFriendlyError(e, "تعذر حفظ التنبيه", "Could not save search alert")
                }
            _isBusy.value = false
        }
    }

    fun deleteSavedSearch(searchId: String) {
        viewModelScope.launch {
            repository.deleteSavedSearch(searchId)
                .onFailure { e ->
                    _actionError.value = formatFriendlyError(e, "تعذر حذف التنبيه", "Could not delete alert")
                }
        }
    }

    // --- LISTING ACTIONS ---

    fun createListing(
        title: String,
        description: String,
        categoryId: String,
        condition: String,
        mode: ListingMode,
        governorateId: String,
        district: String,
        approximateValueEgp: Double,
        wantedInExchange: String,
        photoUrls: List<String>,
        serviceListing: Boolean,
        cityId: String? = null,
        cityName: String? = null,
        villageId: String? = null,
        villageName: String? = null,
        negotiable: Boolean = true,
        allowPurchaseOffers: Boolean = true,
        realEstateDealType: String? = null,
        propertyType: String? = null,
        areaSqm: Int? = null,
        roomsCount: Int? = null,
        bathroomsCount: Int? = null,
        floorNumber: Int? = null,
        finishingType: String? = null,
        vehicleSubcategory: String? = null,
        vehicleBrand: String? = null,
        vehicleModel: String? = null,
        vehicleTrim: String? = null,
        vehicleYear: Int? = null,
        vehicleMileageKm: Int? = null,
        vehicleTransmission: String? = null,
        vehicleFuelType: String? = null,
        vehicleEngineCc: Int? = null,
        vehicleColor: String? = null,
        vehiclePaintCondition: String? = null,
        vehicleLicenseStatus: String? = null,
        vehicleLicenseExpiry: String? = null,
        swapTargetType: String? = null,
        desiredPriceDiffEgp: Double? = null,
        willingToPayDiff: Boolean = false,
        defectsNotes: String? = null,
        requirePreModeration: Boolean = false,
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            clearBannerMessages()
            val profile = (myProfileState.value as? UiState.Success)?.data
            val priv = (privateUserState.value as? UiState.Success)?.data
            val flags = (featureFlagsState.value as? UiState.Success)?.data ?: FeatureFlags()
            val ownerName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            val isRealEstate = categoryId == "real_estate"
            val isVehicle = categoryId == "cars"
            val listing = Listing(
                ownerId = currentUserId,
                ownerName = ownerName,
                title = title,
                description = description,
                category = categoryId,
                condition = condition,
                mode = mode.name,
                governorate = governorateId,
                district = district.ifBlank { EgyptLocations.findById(governorateId).districtsAr.first() },
                cityId = cityId,
                cityName = cityName,
                villageId = villageId,
                villageName = villageName,
                showDistrict = priv?.showLocationDistrict ?: true,
                approximateValueEgp = if (mode == ListingMode.FREE_DONATION) 0.0 else approximateValueEgp,
                negotiable = mode != ListingMode.FREE_DONATION && negotiable,
                allowPurchaseOffers = mode != ListingMode.FREE_DONATION && allowPurchaseOffers,
                wantedInExchange = wantedInExchange.ifBlank { null },
                photoUrls = photoUrls,
                serviceListing = serviceListing || categoryId == "services",
                realEstateDealType = if (isRealEstate) realEstateDealType else null,
                propertyType = if (isRealEstate) propertyType else null,
                areaSqm = if (isRealEstate) areaSqm else null,
                roomsCount = if (isRealEstate) roomsCount else null,
                bathroomsCount = if (isRealEstate) bathroomsCount else null,
                floorNumber = if (isRealEstate) floorNumber else null,
                finishingType = if (isRealEstate) finishingType else null,
                vehicleSubcategory = if (isVehicle) vehicleSubcategory else null,
                vehicleBrand = if (isVehicle) vehicleBrand else null,
                vehicleModel = if (isVehicle) vehicleModel else null,
                vehicleTrim = if (isVehicle) vehicleTrim else null,
                vehicleYear = if (isVehicle) vehicleYear else null,
                vehicleMileageKm = if (isVehicle) vehicleMileageKm else null,
                vehicleTransmission = if (isVehicle) vehicleTransmission else null,
                vehicleFuelType = if (isVehicle) vehicleFuelType else null,
                vehicleEngineCc = if (isVehicle) vehicleEngineCc else null,
                vehicleColor = if (isVehicle) vehicleColor else null,
                vehiclePaintCondition = if (isVehicle) vehiclePaintCondition else null,
                vehicleLicenseStatus = if (isVehicle) vehicleLicenseStatus else null,
                vehicleLicenseExpiry = if (isVehicle) vehicleLicenseExpiry else null,
                swapTargetType = if (isVehicle) swapTargetType else null,
                desiredPriceDiffEgp = if (isVehicle) desiredPriceDiffEgp else null,
                willingToPayDiff = if (isVehicle) willingToPayDiff else false,
                defectsNotes = if (isVehicle) defectsNotes else null
            )
            repository.createListing(
                listing = listing,
                allowCars = flags.carsEnabled,
                allowRealEstate = flags.realEstateEnabled,
                requirePreModeration = requirePreModeration
            )
                .onSuccess { id ->
                    _actionMessage.value = if (requirePreModeration) {
                        if (isArabic.value) "تم إرسال إعلانك للمراجعة الإدارية بنجاح" else "Listing submitted for admin review"
                    } else {
                        if (isArabic.value) "تم نشر إعلانك بنجاح!" else "Listing published successfully!"
                    }
                    onSuccess(id)
                }
                .onFailure { e ->
                    _actionError.value = formatFriendlyError(e, "تعذر نشر الإعلان حالياً", "Failed to publish listing")
                }
            _isBusy.value = false
        }
    }

    fun updateListing(listing: Listing, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            clearBannerMessages()
            val flags = (featureFlagsState.value as? UiState.Success)?.data ?: FeatureFlags()
            repository.updateListing(
                listing = listing,
                allowCars = flags.carsEnabled,
                allowRealEstate = true
            )
                .onSuccess {
                    _actionMessage.value = if (isArabic.value) "تم تحديث الإعلان بنجاح" else "Listing updated"
                    onSuccess()
                }
                .onFailure { e ->
                    _actionError.value = formatFriendlyError(e, "تعذر تحديث الإعلان", "Failed to update listing")
                }
            _isBusy.value = false
        }
    }

    fun removeListing(listingId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.removeListing(listingId)
                .onSuccess {
                    _actionMessage.value = if (isArabic.value) "تم حذف الإعلان" else "Listing removed"
                }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر حذف الإعلان", "Failed to remove listing") }
            _isBusy.value = false
        }
    }

    // --- OFFER & ATOMIC TRANSACTION ACTIONS ---

    fun submitOffer(
        listing: Listing,
        offerType: OfferType,
        offeredListingIds: List<String>,
        offeredItemsSummary: String,
        proposedPriceEgp: Double,
        message: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            clearBannerMessages()
            val profile = (myProfileState.value as? UiState.Success)?.data
            val senderName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            repository.submitOffer(
                listing = listing,
                senderName = senderName,
                offerType = offerType,
                offeredListingIds = offeredListingIds,
                offeredItemsSummary = offeredItemsSummary,
                proposedPriceEgp = proposedPriceEgp,
                message = message
            ).onSuccess {
                _actionMessage.value = if (isArabic.value) "تم إرسال عرضك بنجاح!" else "Offer sent successfully!"
                onSuccess()
            }.onFailure { e ->
                _actionError.value = formatFriendlyError(e, "تعذر إرسال العرض حالياً", "Failed to send offer")
            }
            _isBusy.value = false
        }
    }

    fun acceptOffer(offer: Offer, onChatOpened: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            clearBannerMessages()
            repository.acceptOfferAtomically(offer)
                .onSuccess { chatId ->
                    _actionMessage.value = if (isArabic.value) {
                        "تم قبول العرض وحجز الإعلان بشكل حصري!"
                    } else {
                        "Offer accepted and item reserved atomically!"
                    }
                    if (chatId.isNotBlank()) onChatOpened(chatId)
                }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر حجز الإعلان", "Could not reserve listing") }
            _isBusy.value = false
        }
    }

    fun rejectOffer(offer: Offer) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.rejectOffer(offer)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم رفض العرض" else "Offer rejected" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر رفض العرض", "Could not reject offer") }
            _isBusy.value = false
        }
    }

    fun counterOffer(offer: Offer, counterPriceEgp: Double, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.counterPurchaseOffer(offer, counterPriceEgp, note)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم إرسال العرض المضاد" else "Counteroffer sent" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إرسال العرض المضاد", "Could not send counteroffer") }
            _isBusy.value = false
        }
    }

    fun reviseCounteredOffer(offer: Offer, newPriceEgp: Double, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.reviseCounteredPurchaseOffer(offer, newPriceEgp, note)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم إرسال ردك بنجاح" else "Revised offer sent" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تحديث العرض", "Could not revise offer") }
            _isBusy.value = false
        }
    }

    fun cancelOffer(offer: Offer) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.cancelOutgoingOffer(offer)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم إلغاء العرض" else "Offer cancelled" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إلغاء العرض", "Could not cancel offer") }
            _isBusy.value = false
        }
    }

    fun releaseReservation(offer: Offer) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.releaseReservationAtomically(offer)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم إلغاء الحجز وإعادة الإعلان متاحاً" else "Reservation released" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إلغاء الحجز", "Could not release reservation") }
            _isBusy.value = false
        }
    }

    fun confirmHandover(offer: Offer) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.confirmHandoverWithPin(offer = offer, enteredPin = null, isOwner = true)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم تأكيد التسليم بنجاح!" else "Handover confirmed!" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تأكيد التسليم", "Failed to confirm handover") }
            _isBusy.value = false
        }
    }

    fun confirmHandoverByReceiverPin(offer: Offer, pin: String) {
        viewModelScope.launch {
            _isBusy.value = true
            clearBannerMessages()
            repository.confirmHandoverWithPin(offer = offer, enteredPin = pin, isOwner = false)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم تأكيد الاستلام وإتمام العملية بنجاح!" else "Handover verified and completed!" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "كود الاستلام غير صحيح", "Invalid handover code") }
            _isBusy.value = false
        }
    }

    // --- CHAT ---

    fun startOrOpenChat(listing: Listing, onReady: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            repository.ensureChatThread(
                listingId = listing.id,
                listingTitle = listing.title,
                ownerId = listing.ownerId,
                ownerName = listing.ownerName,
                buyerId = currentUserId,
                buyerName = myName
            ).onSuccess { chatId ->
                _activeChatId.value = chatId
                onReady(chatId)
            }.onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر فتح المحادثة", "Could not open chat") }
            _isBusy.value = false
        }
    }

    fun startOrOpenNeedChat(need: DonationNeedRequest, onReady: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName }
                ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            val intro = if (isArabic.value) {
                "مرحباً! لديّ ما تحتاجه بخصوص «${need.title}» في خيرك لغيرك وأود التبرّع به لك."
            } else {
                "Hi! I can donate what you need for \"${need.title}\" via Khairak Lighairak."
            }
            repository.ensureChatThread(
                listingId = "need_${need.id}".take(100),
                listingTitle = if (isArabic.value) "طلب احتياج: ${need.title}" else "Need: ${need.title}",
                ownerId = need.requesterId,
                ownerName = need.requesterName.ifBlank { "عضو بدّلها" },
                buyerId = currentUserId,
                buyerName = myName,
                initialMessage = intro
            ).onSuccess { chatId ->
                _activeChatId.value = chatId
                onReady(chatId)
            }.onFailure { e ->
                _actionError.value = formatFriendlyError(e, "تعذر فتح المحادثة", "Could not open chat")
            }
            _isBusy.value = false
        }
    }

    fun sendChatMessage(chat: ChatThread, text: String) {
        viewModelScope.launch {
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            repository.sendChatMessage(chat, myName, text)
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إرسال الرسالة", "Failed to send message") }
        }
    }

    fun sendChatPhoto(context: Context, chat: ChatThread, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            storageService.uploadChatPhoto(context, chat.id, currentUserId, chat.participantIds, uri)
                .onSuccess { url ->
                    val caption = if (isArabic.value) "📷 صورة مرفقة" else "📷 Photo attached"
                    repository.sendChatMessage(chat, myName, caption, imageUrl = url, messageType = "IMAGE")
                        .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إرسال الصورة", "Failed to send photo") }
                }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر رفع الصورة", "Failed to upload photo") }
            _isBusy.value = false
        }
    }

    fun sendMeetupProposal(chat: ChatThread, landmark: String, timeText: String) {
        viewModelScope.launch {
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            val msg = if (isArabic.value) {
                "📍 اقتراح نقطة لقاء آمنة\nالمكان: ${landmark.trim()}\nالموعد: ${timeText.trim()}\n(تذكير: المعاينة والتسليم في مكان عام مزدحم)"
            } else {
                "📍 Safe Public Meetup Proposal\nLocation: ${landmark.trim()}\nTime: ${timeText.trim()}\n(Tip: Always inspect and meet in a busy public place)"
            }
            repository.sendChatMessage(chat, myName, msg, messageType = "MEETUP")
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إرسال اقتراح اللقاء", "Failed to send meetup proposal") }
        }
    }

    fun sendListingCardMessage(chat: ChatThread, listing: Listing) {
        viewModelScope.launch {
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            val pricePart = if (listing.approximateValueEgp > 0.0) {
                if (isArabic.value) " · القيمة: ${listing.approximateValueEgp.toLong()} ج.م" else " · Value: ${listing.approximateValueEgp.toLong()} EGP"
            } else ""
            val msg = if (isArabic.value) {
                "🏷️ مشاركة إعلان: ${listing.title}\n${listing.parsedMode.labelAr}$pricePart"
            } else {
                "🏷️ Shared Listing: ${listing.title}\n${listing.parsedMode.labelEn}$pricePart"
            }
            repository.sendChatMessage(
                chat = chat,
                senderName = myName,
                text = msg,
                imageUrl = listing.photoUrls.firstOrNull(),
                messageType = "LISTING_CARD"
            ).onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر مشاركة الإعلان", "Failed to share listing") }
        }
    }

    fun uploadAvatarAndSave(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            clearBannerMessages()
            storageService.uploadAvatar(context, currentUserId, uri)
                .onSuccess { url ->
                    repository.updateAvatarUrl(url)
                        .onSuccess {
                            _actionMessage.value = if (isArabic.value) "تم تحديث صورة الملف الشخصي!" else "Profile photo updated!"
                        }
                        .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر حفظ الصورة", "Failed to save photo") }
                }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر رفع الصورة", "Failed to upload photo") }
            _isBusy.value = false
        }
    }

    // --- FAVORITES, WISHLIST, NOTIFICATIONS, REVIEWS, SAFETY ---

    fun toggleFavorite(listing: Listing, currentlyFavorite: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(listing, currentlyFavorite)
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تحديث المفضلة", "Failed to update favorites") }
        }
    }

    fun addWishItem(title: String, categoryId: String, governorateId: String, budget: Double?, notes: String, wantsDonation: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addWishItem(
                WishItem(
                    title = title,
                    category = categoryId,
                    governorate = governorateId,
                    estimatedBudgetEgp = budget,
                    notes = notes.ifBlank { null },
                    wantsDonation = wantsDonation
                )
            ).onSuccess {
                _actionMessage.value = if (isArabic.value) "تمت الإضافة لقائمة رغباتك للتوافق الذكي" else "Added to wishlist for smart matching"
            }.onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إضافة العنصر للرغبات", "Failed to add wishlist item") }
            _isBusy.value = false
        }
    }

    fun deleteWishItem(wishId: String) {
        viewModelScope.launch {
            repository.deleteWishItem(wishId)
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر حذف العنصر", "Failed to delete item") }
        }
    }

    fun createDonationNeedRequest(
        title: String,
        description: String,
        category: String,
        governorateId: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName }
                ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            repository.createDonationNeedRequest(
                DonationNeedRequest(
                    requesterId = currentUserId,
                    requesterName = myName,
                    title = title,
                    description = description,
                    category = category,
                    governorate = governorateId
                )
            ).onSuccess {
                _actionMessage.value = if (isArabic.value) {
                    "تم نشر طلب الاحتياج في مجتمع خيرك لغيرك"
                } else {
                    "Need request published to Khairak Lighairak"
                }
                onSuccess()
            }.onFailure { e ->
                _actionError.value = formatFriendlyError(
                    e,
                    "تعذر نشر طلب الاحتياج",
                    "Failed to post need request"
                )
            }
            _isBusy.value = false
        }
    }

    fun markDonationNeedFulfilled(requestId: String) {
        viewModelScope.launch {
            repository.markDonationNeedStatus(requestId, "FULFILLED")
                .onSuccess {
                    _actionMessage.value = if (isArabic.value) {
                        "الحمد لله! تم تحديد الطلب كمُلبّى"
                    } else {
                        "Marked request as fulfilled"
                    }
                }
                .onFailure { e ->
                    _actionError.value = formatFriendlyError(
                        e,
                        "تعذر تحديث حالة الطلب",
                        "Failed to update request status"
                    )
                }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun hideChatThread(chatId: String) {
        viewModelScope.launch {
            repository.hideChatThread(chatId)
                .onSuccess {
                    _actionMessage.value = if (isArabic.value) "تم إخفاء المحادثة من قائمتك" else "Chat hidden from your inbox"
                }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إخفاء المحادثة", "Failed to hide chat") }
        }
    }

    fun submitReview(
        offer: Offer,
        rating: Int,
        comment: String,
        responseSpeedRating: Int? = null,
        commitmentRating: Int? = null,
        accuracyRating: Int? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            repository.submitReview(
                offer = offer,
                reviewerName = myName,
                rating = rating,
                comment = comment,
                responseSpeedRating = responseSpeedRating,
                commitmentRating = commitmentRating,
                accuracyRating = accuracyRating
            )
                .onSuccess { _actionMessage.value = if (isArabic.value) "شكراً لتقييمك!" else "Thank you for your review!" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إرسال التقييم", "Failed to submit review") }
            _isBusy.value = false
        }
    }

    fun submitReport(targetType: String, targetId: String, reason: String, details: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (myProfileState.value as? UiState.Success)?.data
            val myName = profile?.displayName?.ifBlank { currentUserDisplayName } ?: currentUserDisplayName.ifBlank { "عضو بدّلها" }
            repository.submitReport(myName, targetType, targetId, reason, details)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم إرسال البلاغ لفريق الأمان" else "Report sent to safety team" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر إرسال البلاغ", "Failed to submit report") }
            _isBusy.value = false
        }
    }

    fun toggleBlockUser(targetUserId: String) {
        viewModelScope.launch {
            val currentBlocked = (privateUserState.value as? UiState.Success)?.data?.blockedUserIds.orEmpty()
            repository.toggleBlockUser(targetUserId, currentBlocked)
                .onSuccess {
                    val nowBlocked = targetUserId !in currentBlocked
                    _actionMessage.value = if (isArabic.value) {
                        if (nowBlocked) "تم حظر المستخدم" else "تم إلغاء حظر المستخدم"
                    } else {
                        if (nowBlocked) "User blocked" else "User unblocked"
                    }
                }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تحديث قائمة الحظر", "Failed to update block list") }
        }
    }

    fun updateProfileDetails(displayName: String, governorateId: String, district: String, bio: String, categories: List<String>) {
        viewModelScope.launch {
            _isBusy.value = true
            preferences.setLocation(governorateId, district)
            repository.updateProfile(displayName, governorateId, district, bio, categories)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم حفظ بيانات الحساب" else "Profile saved" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر حفظ بيانات الحساب", "Failed to save profile") }
            _isBusy.value = false
        }
    }

    fun updatePrivacy(showLocationDistrict: Boolean, allowPurchaseOffers: Boolean, notificationsEnabled: Boolean) {
        viewModelScope.launch {
            repository.updatePrivacySettings(
                showLocationDistrict = showLocationDistrict,
                allowPurchaseOffers = allowPurchaseOffers,
                notificationsEnabled = notificationsEnabled,
                language = if (isArabic.value) "ar" else "en"
            ).onSuccess {
                _actionMessage.value = if (isArabic.value) "تم تحديث إعدادات الخصوصية" else "Privacy settings updated"
            }.onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تحديث الإعدادات", "Failed to update privacy settings") }
        }
    }

    fun deleteAccount(onComplete: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.requestAccountDeletion()
                .onSuccess { onComplete() }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر حذف الحساب", "Failed to delete account") }
            _isBusy.value = false
        }
    }

    // --- ADMIN CONTROLS ---

    fun adminToggleFeatureFlags(flags: FeatureFlags) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateFeatureFlags(flags)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم تحديث إعدادات المزايا" else "Feature flags updated" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تحديث إعدادات المزايا", "Failed to update feature flags") }
            _isBusy.value = false
        }
    }

    fun adminModerateListing(listingId: String, moderationStatus: String, listingStatus: String) {
        viewModelScope.launch {
            repository.adminModerateListing(listingId, moderationStatus, listingStatus)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم تحديث حالة الإعلان" else "Listing moderation updated" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تحديث حالة الإعلان", "Failed to moderate listing") }
        }
    }

    fun adminResolveReport(reportId: String, status: String, note: String) {
        viewModelScope.launch {
            repository.adminResolveReport(reportId, status, note)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم تحديث البلاغ" else "Report updated" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تحديث البلاغ", "Failed to resolve report") }
        }
    }

    fun adminToggleUserVerified(userId: String, verified: Boolean) {
        viewModelScope.launch {
            repository.adminSetUserVerified(userId, verified)
                .onSuccess { _actionMessage.value = if (isArabic.value) "تم تحديث توثيق الحساب" else "Verification updated" }
                .onFailure { e -> _actionError.value = formatFriendlyError(e, "تعذر تحديث توثيق الحساب", "Failed to update verification") }
        }
    }

    // --- GEMINI AI ASSISTANCE (FIREBASE AI LOGIC) ---

    fun runAiListingAssistant(rawTitle: String, rawNotes: String, mode: ListingMode) {
        if (rawTitle.isBlank() && rawNotes.isBlank()) return
        viewModelScope.launch {
            _aiListingState.value = AiAssistState.Loading
            aiService.assistListingCreation(rawTitle, rawNotes, mode, isArabic.value)
                .onSuccess { _aiListingState.value = AiAssistState.Success(it) }
                .onFailure { e ->
                    _aiListingState.value = AiAssistState.Error(
                        e.localizedMessage ?: if (isArabic.value) "تعذر الاتصال بالمساعد الذكي" else "AI assistant unavailable"
                    )
                }
        }
    }

    fun analyzePhotoWithAi(context: Context, uri: Uri, mode: ListingMode) {
        viewModelScope.launch {
            _aiListingState.value = AiAssistState.Loading
            val bitmap = storageService.loadBitmapForAiVision(context, uri)
            if (bitmap == null) {
                _aiListingState.value = AiAssistState.Error(
                    if (isArabic.value) "تعذر قراءة الصورة لتحليلها بالذكاء الاصطناعي."
                    else "Could not read photo for AI analysis."
                )
                return@launch
            }
            try {
                aiService.analyzePhotoForListing(bitmap, mode, isArabic.value)
                    .onSuccess { _aiListingState.value = AiAssistState.Success(it) }
                    .onFailure { e ->
                        _aiListingState.value = AiAssistState.Error(
                            e.localizedMessage ?: if (isArabic.value) "تعذر تحليل الصورة حالياً" else "AI photo analysis failed"
                        )
                    }
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun resetAiListingState() {
        _aiListingState.value = AiAssistState.Idle
    }

    fun runAiMatchAdvice(listing: Listing) {
        viewModelScope.launch {
            _aiMatchAdviceState.value = AiAssistState.Loading
            val wishes = (wishlistState.value as? UiState.Success)?.data.orEmpty()
            val myItems = (myListingsState.value as? UiState.Success)?.data.orEmpty()
            val summary = buildString {
                if (wishes.isNotEmpty()) append("Wishlist: ${wishes.joinToString { it.title }}. ")
                if (myItems.isNotEmpty()) append("My items: ${myItems.joinToString { it.title }}.")
                if (isEmpty()) append("General Egyptian marketplace user interested in fair barter.")
            }
            val govName = EgyptLocations.findById(listing.governorate).label(isArabic.value)
            aiService.getSmartMatchAdvice(summary, listing.title, listing.parsedMode, govName, isArabic.value)
                .onSuccess { _aiMatchAdviceState.value = AiAssistState.Success(it) }
                .onFailure { e ->
                    _aiMatchAdviceState.value = AiAssistState.Error(
                        e.localizedMessage ?: if (isArabic.value) "تعذر تحليل التوافق الذكي" else "AI match analysis failed"
                    )
                }
        }
    }

    fun resetAiMatchAdvice() {
        _aiMatchAdviceState.value = AiAssistState.Idle
    }

    fun evaluateFairTrade(
        targetListing: Listing,
        offeredItemsSummary: String,
        offeredApproxEgp: Double
    ) {
        if (offeredItemsSummary.isBlank()) return
        viewModelScope.launch {
            _aiFairTradeState.value = AiAssistState.Loading
            aiService.evaluateFairTradeOffer(
                targetListing = targetListing,
                offeredItemsSummary = offeredItemsSummary,
                offeredApproxEgp = offeredApproxEgp,
                isArabic = isArabic.value
            )
                .onSuccess { _aiFairTradeState.value = AiAssistState.Success(it) }
                .onFailure { e ->
                    _aiFairTradeState.value = AiAssistState.Error(
                        e.localizedMessage ?: if (isArabic.value) "تعذر تقييم عدالة التبادل" else "Could not evaluate fair trade"
                    )
                }
        }
    }

    fun resetAiFairTrade() {
        _aiFairTradeState.value = AiAssistState.Idle
    }

    /**
     * Uploads a user-selected Android Photo Picker URI to Firebase Storage (with compact fallback),
     * returning a cloud download URL suitable for syncing up to 5 high-quality listing photos.
     */
    suspend fun encodePickedPhoto(context: Context, uri: Uri, listingHintId: String = "draft"): String? {
        return storageService.uploadListingPhoto(
            context = context,
            ownerId = currentUserId,
            listingId = listingHintId,
            uri = uri
        ).getOrNull()
    }
}
