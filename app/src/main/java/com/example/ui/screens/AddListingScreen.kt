package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material3.Switch
import com.example.data.AiModerationResult
import com.example.data.AppRemoteConfig
import com.example.data.EgyptLocations
import com.example.data.EgyptianVehicleCatalog
import com.example.data.FeatureFlags
import com.example.data.ItemCondition
import com.example.data.ListingDraft
import com.example.data.ListingMode
import com.example.data.MarketplaceCategories
import com.example.data.RealEstateDealType
import com.example.data.RealEstateFinishing
import com.example.data.RealEstatePropertyType
import com.example.data.VehicleFuelType
import com.example.data.VehicleLicenseStatus
import com.example.data.VehiclePaintCondition
import com.example.data.VehicleSubcategory
import com.example.data.VehicleSwapTarget
import com.example.data.VehicleTransmission
import com.example.ui.AiAssistState
import com.example.ui.BaddelhaViewModel
import com.example.ui.UiState
import com.example.ui.components.BaddelhaCurvedTopBar
import com.example.ui.components.CategoryStrip
import com.example.ui.components.DisabledFeatureFlaggedStrip
import com.example.ui.components.EgyptLocationPickerDialog
import com.example.ui.components.PhotoUploadSectionCard
import com.example.ui.components.PostSectionCard
import com.example.ui.components.TradeTypeSelectorCard
import com.example.ui.theme.BaddelhaAccent
import com.example.ui.theme.BaddelhaAccentContainer
import com.example.ui.theme.BaddelhaHeaderStart
import com.example.ui.theme.BaddelhaOnAccent
import com.example.ui.theme.BaddelhaPrimary
import com.example.ui.theme.BaddelhaWhite
import com.example.ui.theme.DonationAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Alias entry point matching the 'Post New Item' screen naming convention.
 */
@Composable
fun PostNewItemScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onListingPublished: (String) -> Unit,
    editListingId: String? = null,
    initialMode: ListingMode? = null,
    initialCategory: String? = null,
    appConfig: AppRemoteConfig = AppRemoteConfig(),
    onBack: (() -> Unit)? = null
) {
    AddListingScreen(
        viewModel = viewModel,
        isArabic = isArabic,
        onListingPublished = onListingPublished,
        editListingId = editListingId,
        initialMode = initialMode,
        initialCategory = initialCategory,
        appConfig = appConfig,
        onBack = onBack
    )
}

@Composable
fun AddListingScreen(
    viewModel: BaddelhaViewModel,
    isArabic: Boolean,
    onListingPublished: (String) -> Unit,
    editListingId: String? = null,
    initialMode: ListingMode? = null,
    initialCategory: String? = null,
    appConfig: AppRemoteConfig = AppRemoteConfig(),
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aiState by viewModel.aiListingState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val defaultGov by viewModel.selectedGovernorate.collectAsStateWithLifecycle()
    val defaultDist by viewModel.selectedDistrict.collectAsStateWithLifecycle()
    val featureFlagsState by viewModel.featureFlagsState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val privateUserState by viewModel.privateUserState.collectAsStateWithLifecycle()
    val savedDraft by viewModel.listingDraft.collectAsStateWithLifecycle()

    val featureFlags = (featureFlagsState as? UiState.Success)?.data ?: FeatureFlags()
    val allowPurchaseOffersPref = (privateUserState as? UiState.Success)?.data?.allowPurchaseOffers ?: true
    val existingListing = remember(myListingsState, editListingId) {
        if (editListingId.isNullOrBlank()) null
        else (myListingsState as? UiState.Success)?.data?.firstOrNull { it.id == editListingId }
    }
    val isEditMode = !editListingId.isNullOrBlank()

    var initializedFromExisting by remember(editListingId) { mutableStateOf(false) }
    var draftRestored by remember(editListingId) { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var categoryId by remember(initialCategory) {
        mutableStateOf(initialCategory?.takeIf { it.isNotBlank() } ?: "mobile_phones")
    }
    var condition by remember { mutableStateOf(ItemCondition.GOOD) }
    var mode by remember(initialMode) {
        mutableStateOf(
            initialMode ?: if (allowPurchaseOffersPref) ListingMode.BARTER_OR_PURCHASE else ListingMode.BARTER_ONLY
        )
    }
    var governorateId by remember(defaultGov) { mutableStateOf(defaultGov) }
    var district by remember(defaultDist) { mutableStateOf(defaultDist) }
    var cityId by remember { mutableStateOf<String?>(null) }
    var cityName by remember { mutableStateOf<String?>(null) }
    var villageId by remember { mutableStateOf<String?>(null) }
    var villageName by remember { mutableStateOf<String?>(null) }
    var approxValueText by remember { mutableStateOf("") }
    var negotiable by remember { mutableStateOf(true) }
    var allowPurchaseOffers by remember(allowPurchaseOffersPref) { mutableStateOf(allowPurchaseOffersPref) }
    var wantedInExchange by remember { mutableStateOf("") }
    var realEstateDealType by remember { mutableStateOf(RealEstateDealType.SALE) }
    var propertyType by remember { mutableStateOf(RealEstatePropertyType.APARTMENT) }
    var areaSqmText by remember { mutableStateOf("") }
    var roomsText by remember { mutableStateOf("") }
    var bathroomsText by remember { mutableStateOf("") }
    var floorText by remember { mutableStateOf("") }
    var finishingType by remember { mutableStateOf(RealEstateFinishing.SUPER_LUX) }

    // Vehicles & Cars state
    var vehicleSubcategory by remember { mutableStateOf(VehicleSubcategory.PASSENGER_CARS) }
    var vehicleBrand by remember { mutableStateOf("") }
    var vehicleModel by remember { mutableStateOf("") }
    var vehicleTrim by remember { mutableStateOf("") }
    var vehicleYearText by remember { mutableStateOf("") }
    var vehicleMileageText by remember { mutableStateOf("") }
    var vehicleTransmission by remember { mutableStateOf(VehicleTransmission.AUTOMATIC) }
    var vehicleFuelType by remember { mutableStateOf(VehicleFuelType.PETROL) }
    var vehicleEngineCcText by remember { mutableStateOf("") }
    var vehicleColor by remember { mutableStateOf("") }
    var vehiclePaintCondition by remember { mutableStateOf(VehiclePaintCondition.FACTORY_ORIGINAL) }
    var vehicleLicenseStatus by remember { mutableStateOf(VehicleLicenseStatus.VALID_PERSONAL) }
    var vehicleLicenseExpiry by remember { mutableStateOf("") }
    var vehicleSwapTarget by remember { mutableStateOf(VehicleSwapTarget.ANY_CAR) }
    var desiredPriceDiffText by remember { mutableStateOf("") }
    var willingToPayDiff by remember { mutableStateOf(false) }
    var defectsNotes by remember { mutableStateOf("") }

    val maxPhotos = appConfig.maxPhotosPerListing.coerceIn(1, 10)
    val photos = remember { mutableStateListOf<String>() }
    var lastPickedUri by remember { mutableStateOf<Uri?>(null) }
    var uploadingPhotos by remember { mutableStateOf(false) }
    var checkingSafety by remember { mutableStateOf(false) }
    var moderationWarning by remember { mutableStateOf<AiModerationResult?>(null) }
    var showGovDialog by remember { mutableStateOf(false) }

    LaunchedEffect(existingListing) {
        if (existingListing != null && !initializedFromExisting) {
            title = existingListing.title
            description = existingListing.description
            categoryId = existingListing.category
            condition = existingListing.parsedCondition
            mode = existingListing.parsedMode
            governorateId = existingListing.governorate
            district = existingListing.district
            cityId = existingListing.cityId
            cityName = existingListing.cityName
            villageId = existingListing.villageId
            villageName = existingListing.villageName
            approxValueText = if (existingListing.approximateValueEgp > 0.0) {
                existingListing.approximateValueEgp.toLong().toString()
            } else ""
            negotiable = existingListing.negotiable
            allowPurchaseOffers = existingListing.allowPurchaseOffers
            wantedInExchange = existingListing.wantedInExchange.orEmpty()
            existingListing.parsedRealEstateDealType?.let { realEstateDealType = it }
            existingListing.parsedPropertyType?.let { propertyType = it }
            areaSqmText = existingListing.areaSqm?.toString().orEmpty()
            roomsText = existingListing.roomsCount?.toString().orEmpty()
            bathroomsText = existingListing.bathroomsCount?.toString().orEmpty()
            floorText = existingListing.floorNumber?.toString().orEmpty()
            existingListing.parsedFinishingType?.let { finishingType = it }
            VehicleSubcategory.fromRaw(existingListing.vehicleSubcategory)?.let { vehicleSubcategory = it }
            vehicleBrand = existingListing.vehicleBrand.orEmpty()
            vehicleModel = existingListing.vehicleModel.orEmpty()
            vehicleTrim = existingListing.vehicleTrim.orEmpty()
            vehicleYearText = existingListing.vehicleYear?.toString().orEmpty()
            vehicleMileageText = existingListing.vehicleMileageKm?.toString().orEmpty()
            VehicleTransmission.fromRaw(existingListing.vehicleTransmission)?.let { vehicleTransmission = it }
            VehicleFuelType.fromRaw(existingListing.vehicleFuelType)?.let { vehicleFuelType = it }
            vehicleEngineCcText = existingListing.vehicleEngineCc?.toString().orEmpty()
            vehicleColor = existingListing.vehicleColor.orEmpty()
            VehiclePaintCondition.fromRaw(existingListing.vehiclePaintCondition)?.let { vehiclePaintCondition = it }
            VehicleLicenseStatus.fromRaw(existingListing.vehicleLicenseStatus)?.let { vehicleLicenseStatus = it }
            vehicleLicenseExpiry = existingListing.vehicleLicenseExpiry.orEmpty()
            VehicleSwapTarget.fromRaw(existingListing.swapTargetType)?.let { vehicleSwapTarget = it }
            desiredPriceDiffText = existingListing.desiredPriceDiffEgp?.takeIf { it > 0.0 }?.toLong()?.toString().orEmpty()
            willingToPayDiff = existingListing.willingToPayDiff
            defectsNotes = existingListing.defectsNotes.orEmpty()
            photos.clear()
            photos.addAll(existingListing.photoUrls.take(maxPhotos))
            initializedFromExisting = true
        }
    }

    // Restore auto-saved draft in Create Mode
    LaunchedEffect(savedDraft, isEditMode, initialMode, initialCategory) {
        if (!isEditMode && !draftRestored) {
            if (savedDraft.isNotEmpty) {
                title = savedDraft.title
                description = savedDraft.description
                categoryId = initialCategory?.takeIf { it.isNotBlank() } ?: savedDraft.categoryId
                condition = ItemCondition.fromRaw(savedDraft.conditionName)
                mode = initialMode ?: ListingMode.fromRaw(savedDraft.modeName)
                approxValueText = savedDraft.approxValueText
                wantedInExchange = savedDraft.wantedInExchange
                realEstateDealType = RealEstateDealType.fromRaw(savedDraft.realEstateDealTypeName) ?: RealEstateDealType.SALE
                propertyType = RealEstatePropertyType.fromRaw(savedDraft.propertyTypeName) ?: RealEstatePropertyType.APARTMENT
                areaSqmText = savedDraft.areaSqmText
                roomsText = savedDraft.roomsText
                bathroomsText = savedDraft.bathroomsText
                floorText = savedDraft.floorText
                finishingType = RealEstateFinishing.fromRaw(savedDraft.finishingTypeName) ?: RealEstateFinishing.SUPER_LUX
                vehicleBrand = savedDraft.vehicleBrand
                vehicleModel = savedDraft.vehicleModel
                vehicleYearText = savedDraft.vehicleYearText
                vehicleMileageText = savedDraft.vehicleMileageText
            } else if (!allowPurchaseOffersPref) {
                mode = ListingMode.BARTER_ONLY
            }
            draftRestored = true
        }
    }

    // Persist draft automatically as user types in Create Mode
    LaunchedEffect(
        title, description, categoryId, condition, mode, approxValueText, wantedInExchange,
        realEstateDealType, propertyType, areaSqmText, roomsText, bathroomsText, floorText, finishingType,
        isEditMode, draftRestored
    ) {
        if (!isEditMode && draftRestored) {
            delay(500L)
            val draft = ListingDraft(
                title = title,
                description = description,
                categoryId = categoryId,
                conditionName = condition.name,
                modeName = mode.name,
                approxValueText = approxValueText,
                wantedInExchange = wantedInExchange,
                realEstateDealTypeName = realEstateDealType.name,
                propertyTypeName = propertyType.name,
                areaSqmText = areaSqmText,
                roomsText = roomsText,
                bathroomsText = bathroomsText,
                floorText = floorText,
                finishingTypeName = finishingType.name
            )
            if (draft.isNotEmpty) {
                viewModel.saveDraft(draft)
            }
        }
    }

    // Zero-permission Android Photo Picker supporting up to 6 photos via Firebase Storage
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            lastPickedUri = uris.first()
            scope.launch {
                uploadingPhotos = true
                val remainingSlots = (6 - photos.size).coerceAtLeast(0)
                uris.take(remainingSlots).forEach { uri ->
                    val uploaded = viewModel.encodePickedPhoto(
                        context = context,
                        uri = uri,
                        listingHintId = editListingId ?: "draft"
                    )
                    if (uploaded != null && photos.size < 6) {
                        photos.add(uploaded)
                    }
                }
                uploadingPhotos = false
            }
        }
    }

    val selectedGov = remember(governorateId) { EgyptLocations.findById(governorateId) }
    val selectedCategory = remember(categoryId) { MarketplaceCategories.findById(categoryId) }
    val isDonation = mode == ListingMode.FREE_DONATION
    val isSellOnly = mode == ListingMode.PURCHASE_ONLY
    val isRealEstate = categoryId == "real_estate"
    val isVehicle = categoryId == "cars"
    val isRentDeal = isRealEstate && (realEstateDealType == RealEstateDealType.RENT_MONTHLY || realEstateDealType == RealEstateDealType.RENT_YEARLY)

    if (showGovDialog) {
        EgyptLocationPickerDialog(
            isArabic = isArabic,
            initialGovernorateId = governorateId,
            initialCityId = cityId,
            initialAreaId = villageId,
            allowSelectGovernorateOnly = false,
            onSubmitCustomAreaRequest = { gId, cId, areaAr ->
                viewModel.submitCustomAreaRequest(gId, cId, areaAr)
            },
            onDismiss = { showGovDialog = false },
            onSelected = { sel ->
                governorateId = sel.governorateId
                cityId = sel.cityId
                cityName = sel.cityNameAr
                villageId = sel.areaId
                villageName = sel.areaNameAr
                district = listOfNotNull(sel.cityNameAr, sel.areaNameAr)
                    .filter { it.isNotBlank() }
                    .joinToString(" - ")
                    .ifBlank { selectedGov.districtsAr.firstOrNull().orEmpty() }
                showGovDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(if (isEditMode) "edit_listing_screen" else "add_listing_screen")
    ) {
        BaddelhaCurvedTopBar(
            title = if (isEditMode) {
                if (isArabic) "تعديل الإعلان" else "Edit Item"
            } else {
                if (isArabic) "إضافة إعلان جديد" else "Post New Item"
            },
            onBack = onBack,
            accentCapColor = if (isDonation) DonationAccent else BaddelhaHeaderStart
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Draft Auto-Save Banner
                if (!isEditMode && (title.isNotBlank() || description.isNotBlank())) {
                    item(key = "draft_banner") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isArabic) "✓ يتم حفظ المسودة تلقائياً" else "✓ Draft auto-saved",
                                style = MaterialTheme.typography.labelSmall,
                                color = BaddelhaPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = {
                                    title = ""
                                    description = ""
                                    approxValueText = ""
                                    wantedInExchange = ""
                                    areaSqmText = ""
                                    roomsText = ""
                                    bathroomsText = ""
                                    floorText = ""
                                    photos.toList().forEach { viewModel.deleteUploadedPhoto(it) }
                                    photos.clear()
                                    lastPickedUri = null
                                    viewModel.clearDraft()
                                },
                                modifier = Modifier.testTag("clear_draft_button")
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isArabic) "مسح المسودة" else "Clear Draft")
                            }
                        }
                    }
                }

                // 1. Dashed Photo Upload Gallery (Zero-permission Android Photo Picker — Screen 6)
                item(key = "photos_card") {
                    PhotoUploadSectionCard(
                        photos = photos,
                        selectedCategory = selectedCategory,
                        mode = mode,
                        uploadingPhotos = uploadingPhotos,
                        lastPickedUri = lastPickedUri,
                        aiEnabled = featureFlags.aiAssistantEnabled,
                        aiLoading = aiState is AiAssistState.Loading,
                        isArabic = isArabic,
                        onPickPhotos = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemovePhoto = { idx ->
                            val removed = photos.removeAt(idx)
                            if (!isEditMode || existingListing?.photoUrls?.contains(removed) != true) {
                                viewModel.deleteUploadedPhoto(removed)
                            }
                        },
                        onPromoteToCover = { idx ->
                            if (idx in 1 until photos.size) {
                                val chosen = photos.removeAt(idx)
                                photos.add(0, chosen)
                            }
                        },
                        onAnalyzePhotoWithAi = {
                            lastPickedUri?.let { uri ->
                                viewModel.analyzePhotoWithAi(context, uri, mode)
                            }
                        }
                    )
                }

                // 2. Prominent 3-Card Trade Type Selector with Radio Indicators (Screen 6)
                item(key = "trade_type_card") {
                    TradeTypeSelectorCard(
                        selectedMode = mode,
                        allowPurchaseOffersPref = allowPurchaseOffersPref,
                        isArabic = isArabic,
                        onModeChanged = { nextMode ->
                            mode = nextMode
                            if (nextMode == ListingMode.FREE_DONATION) {
                                approxValueText = ""
                                wantedInExchange = ""
                            }
                        }
                    )
                }

                // 3. Title, Description & Gemini AI Assist
                item(key = "details_card") {
                    PostSectionCard(
                        title = if (isArabic) "عنوان ووصف الإعلان" else "Item Details & Description",
                        icon = Icons.Rounded.Description,
                        iconTint = BaddelhaPrimary
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { if (it.length <= 100) title = it },
                            label = { Text(if (isArabic) "عنوان الإعلان *" else "Item Title *") },
                            placeholder = {
                                Text(
                                    when {
                                        isRealEstate && isArabic -> "مثال: شقة 140م سوبر لوكس بالتجمع الخامس"
                                        isRealEstate -> "e.g., 140 sqm Super Lux Apartment in New Cairo"
                                        isArabic -> "مثال: كنبة مودرن"
                                        else -> "e.g., Modern Sofa or iPhone 13 Pro"
                                    }
                                )
                            },
                            supportingText = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        if (title.isNotEmpty() && title.trim().length < 3) {
                                            if (isArabic) "أدخل 3 أحرف على الأقل" else "Enter at least 3 characters"
                                        } else ""
                                    )
                                    Text("${title.length}/100")
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_title_input")
                        )

                        OutlinedTextField(
                            value = description,
                            onValueChange = { if (it.length <= 1000) description = it },
                            label = { Text(if (isArabic) "الوصف والحالة التفصيلية *" else "Description & Condition *") },
                            placeholder = {
                                Text(
                                    if (isArabic) "اذكر المميزات، الملحقات المتاحة، وأي عيوب بوضوح..."
                                    else "Share item highlights, included accessories, and any wear clearly..."
                                )
                            },
                            supportingText = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        if (description.isNotEmpty() && description.trim().length < 5) {
                                            if (isArabic) "أدخل 5 أحرف على الأقل" else "Enter at least 5 characters"
                                        } else ""
                                    )
                                    Text("${description.length}/1000")
                                }
                            },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_description_input")
                        )

                        if (featureFlags.aiAssistantEnabled) {
                            OutlinedButton(
                                onClick = { viewModel.runAiListingAssistant(title, description, mode) },
                                enabled = (title.isNotBlank() || description.isNotBlank()) && aiState !is AiAssistState.Loading,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BaddelhaAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_assist_listing_button")
                            ) {
                                if (aiState is AiAssistState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isArabic) "جاري التحليل بالذكاء الاصطناعي..." else "Improving with AI...")
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = BaddelhaAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) "تحسين الوصف واقتراح القسم بالذكاء الاصطناعي" else "AI Description & Category Assist",
                                        color = BaddelhaPrimary
                                    )
                                }
                            }
                        }

                        when (val state = aiState) {
                            is AiAssistState.Success -> {
                                val suggestion = state.data
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = BaddelhaAccentContainer.copy(alpha = 0.55f)),
                                    border = BorderStroke(1.dp, BaddelhaAccent)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (isArabic) "اقتراحات المساعد الذكي" else "AI Suggestions",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BaddelhaOnAccent
                                        )
                                        Text(text = suggestion.improvedTitle, style = MaterialTheme.typography.bodyMedium)
                                        Text(text = suggestion.improvedDescription, style = MaterialTheme.typography.bodySmall)
                                        suggestion.suggestedCondition?.let { cond ->
                                            Text(
                                                text = (if (isArabic) "الحالة المقترحة: " else "Suggested Condition: ") + cond.label(isArabic),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BaddelhaOnAccent
                                            )
                                        }
                                        if (suggestion.suggestedExchangeIdeas.isNotEmpty()) {
                                            Text(
                                                text = (if (isArabic) "أفكار تبديل: " else "Swap ideas: ") +
                                                    suggestion.suggestedExchangeIdeas.joinToString(" · "),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = BaddelhaPrimary
                                            )
                                        }
                                        Text(
                                            text = suggestion.advisoryDisclaimer,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    title = suggestion.improvedTitle
                                                    description = suggestion.improvedDescription
                                                    categoryId = suggestion.suggestedCategoryId
                                                    suggestion.suggestedCondition?.let { condition = it }
                                                    if (!isDonation && suggestion.suggestedExchangeIdeas.isNotEmpty()) {
                                                        wantedInExchange = suggestion.suggestedExchangeIdeas.joinToString("، ")
                                                    }
                                                    viewModel.resetAiListingState()
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary),
                                                modifier = Modifier.testTag("apply_ai_suggestion_button")
                                            ) {
                                                Text(if (isArabic) "تطبيق الاقتراح" else "Apply")
                                            }
                                            TextButton(onClick = { viewModel.resetAiListingState() }) {
                                                Text(if (isArabic) "تجاهل" else "Dismiss")
                                            }
                                        }
                                    }
                                }
                            }
                            is AiAssistState.Error -> {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            else -> Unit
                        }
                    }
                }

                // 4. Category & Condition
                item(key = "category_condition_card") {
                    PostSectionCard(
                        title = if (isArabic) "القسم والحالة" else "Category & Condition",
                        icon = Icons.Rounded.Category,
                        iconTint = BaddelhaPrimary
                    ) {
                        CategoryStrip(
                            selectedCategoryId = categoryId,
                            isArabic = isArabic,
                            featureFlags = featureFlags,
                            includeAllChip = false,
                            onSelectCategory = { if (it != null) categoryId = it }
                        )
                        DisabledFeatureFlaggedStrip(isArabic = isArabic, featureFlags = featureFlags)

                        Text(
                            text = if (isArabic) "حالة الغرض" else "Condition",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ItemCondition.entries, key = { it.name }) { cond ->
                                FilterChip(
                                    selected = condition == cond,
                                    onClick = { condition = cond },
                                    label = { Text(cond.label(isArabic)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BaddelhaPrimary,
                                        selectedLabelColor = BaddelhaWhite
                                    )
                                )
                            }
                        }
                    }
                }

                // 4B. Real Estate Specifications Card (Sale / Monthly Rent / Yearly Rent / Exchange)
                if (isRealEstate) {
                    item(key = "real_estate_specs_card") {
                        PostSectionCard(
                            title = if (isArabic) "تفاصيل العقار (بيع · إيجار · تبادل)" else "Real Estate Specifications",
                            icon = Icons.Rounded.Apartment,
                            iconTint = BaddelhaPrimary
                        ) {
                            Text(
                                text = if (isArabic) "طبيعة المعاملة العقارية *" else "Deal Type *",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(RealEstateDealType.entries, key = { it.name }) { deal ->
                                    FilterChip(
                                        selected = realEstateDealType == deal,
                                        onClick = {
                                            realEstateDealType = deal
                                            if (deal == RealEstateDealType.EXCHANGE_ONLY && mode != ListingMode.BARTER_ONLY) {
                                                mode = ListingMode.BARTER_ONLY
                                            }
                                        },
                                        label = { Text(deal.label(isArabic)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BaddelhaPrimary,
                                            selectedLabelColor = BaddelhaWhite
                                        ),
                                        modifier = Modifier.testTag("re_deal_chip_${deal.name}")
                                    )
                                }
                            }

                            Text(
                                text = if (isArabic) "نوع العقار *" else "Property Type *",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(RealEstatePropertyType.entries, key = { it.name }) { prop ->
                                    FilterChip(
                                        selected = propertyType == prop,
                                        onClick = { propertyType = prop },
                                        label = { Text(prop.label(isArabic)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BaddelhaPrimary,
                                            selectedLabelColor = BaddelhaWhite
                                        ),
                                        modifier = Modifier.testTag("re_prop_chip_${prop.name}")
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = areaSqmText,
                                    onValueChange = { raw ->
                                        areaSqmText = com.example.security.EgyptianPhoneValidator
                                            .normalizeDigits(raw)
                                            .filter { ch -> ch in '0'..'9' }
                                            .take(6)
                                    },
                                    label = { Text(if (isArabic) "المساحة (م²)" else "Area (sqm)") },
                                    placeholder = { Text("140") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("re_area_input")
                                )
                                if (propertyType != RealEstatePropertyType.LAND && propertyType != RealEstatePropertyType.VILLA) {
                                    OutlinedTextField(
                                        value = floorText,
                                        onValueChange = { raw ->
                                            floorText = com.example.security.EgyptianPhoneValidator
                                                .normalizeDigits(raw)
                                                .filter { ch -> ch in '0'..'9' || ch == '-' }
                                                .take(3)
                                        },
                                        label = { Text(if (isArabic) "الدور (0=أرضي)" else "Floor (0=Ground)") },
                                        placeholder = { Text("3") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("re_floor_input")
                                    )
                                }
                            }

                            if (propertyType != RealEstatePropertyType.LAND) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = roomsText,
                                        onValueChange = { raw ->
                                            roomsText = com.example.security.EgyptianPhoneValidator
                                                .normalizeDigits(raw)
                                                .filter { ch -> ch in '0'..'9' }
                                                .take(2)
                                        },
                                        label = { Text(if (isArabic) "عدد الغرف" else "Bedrooms") },
                                        placeholder = { Text("3") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("re_rooms_input")
                                    )
                                    OutlinedTextField(
                                        value = bathroomsText,
                                        onValueChange = { raw ->
                                            bathroomsText = com.example.security.EgyptianPhoneValidator
                                                .normalizeDigits(raw)
                                                .filter { ch -> ch in '0'..'9' }
                                                .take(2)
                                        },
                                        label = { Text(if (isArabic) "عدد الحمامات" else "Bathrooms") },
                                        placeholder = { Text("2") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("re_baths_input")
                                    )
                                }

                                Text(
                                    text = if (isArabic) "مستوى التشطيب" else "Finishing",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(RealEstateFinishing.entries, key = { it.name }) { fin ->
                                        FilterChip(
                                            selected = finishingType == fin,
                                            onClick = { finishingType = fin },
                                            label = { Text(fin.label(isArabic)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = BaddelhaPrimary,
                                                selectedLabelColor = BaddelhaWhite
                                            ),
                                            modifier = Modifier.testTag("re_finishing_chip_${fin.name}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4C. Vehicles & Cars Specifications Card (السيارات والمركبات)
                if (isVehicle) {
                    item(key = "vehicle_specs_card") {
                        PostSectionCard(
                            title = if (isArabic) "مواصفات السيارة / المركبة" else "Vehicle Specifications",
                            icon = Icons.Rounded.DirectionsCar,
                            iconTint = BaddelhaPrimary
                        ) {
                            // Privacy & Legal Transfer Warning Banner
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = BaddelhaAccentContainer.copy(alpha = 0.55f)),
                                border = BorderStroke(1.dp, BaddelhaAccent)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Gavel,
                                        contentDescription = null,
                                        tint = BaddelhaOnAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isArabic) {
                                            "تنبيه خصوصية وقانوني: لا ترفع أبداً صور رخصة التسيير أو البطاقة الشخصية أو عقود الملكية بشكل عام. نقل ملكية المركبة يتم رسمياً خارج التطبيق في المرور أو الشهر العقاري."
                                        } else {
                                            "Privacy & Legal Notice: Never upload public photos of registration licenses, National ID, or ownership deeds. Official vehicle title transfer happens outside the app at Traffic Dept / Notary."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BaddelhaOnAccent
                                    )
                                }
                            }

                            Text(
                                text = if (isArabic) "نوع المركبة *" else "Vehicle Type *",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VehicleSubcategory.entries, key = { it.name }) { sub ->
                                    FilterChip(
                                        selected = vehicleSubcategory == sub,
                                        onClick = { vehicleSubcategory = sub },
                                        label = { Text(sub.label(isArabic)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BaddelhaPrimary,
                                            selectedLabelColor = BaddelhaWhite
                                        ),
                                        modifier = Modifier.testTag("veh_sub_chip_${sub.name}")
                                    )
                                }
                            }

                            Text(
                                text = if (isArabic) "الماركة *" else "Brand *",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(EgyptianVehicleCatalog.brands.take(18), key = { it.id }) { br ->
                                    val selected = vehicleBrand.equals(br.nameAr, ignoreCase = true) || vehicleBrand.equals(br.nameEn, ignoreCase = true)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            vehicleBrand = if (isArabic) br.nameAr else br.nameEn
                                        },
                                        label = { Text(if (isArabic) br.nameAr else br.nameEn) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BaddelhaPrimary,
                                            selectedLabelColor = BaddelhaWhite
                                        )
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = vehicleBrand,
                                    onValueChange = { if (it.length <= 40) vehicleBrand = it },
                                    label = { Text(if (isArabic) "الماركة (أو اكتب ماركة أخرى)" else "Brand") },
                                    placeholder = { Text(if (isArabic) "تويوتا / هيونداي..." else "Toyota / Hyundai...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("veh_brand_input")
                                )
                                OutlinedTextField(
                                    value = vehicleModel,
                                    onValueChange = { if (it.length <= 40) vehicleModel = it },
                                    label = { Text(if (isArabic) "الموديل *" else "Model *") },
                                    placeholder = { Text(if (isArabic) "كورولا / إلنترا..." else "Corolla / Elantra...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("veh_model_input")
                                )
                            }

                            val suggestedModels = remember(vehicleBrand) {
                                EgyptianVehicleCatalog.modelsForBrand(vehicleBrand)
                            }
                            if (suggestedModels.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(suggestedModels, key = { it }) { m ->
                                        FilterChip(
                                            selected = vehicleModel.equals(m, ignoreCase = true),
                                            onClick = { vehicleModel = m },
                                            label = { Text(m) }
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = vehicleYearText,
                                    onValueChange = { raw ->
                                        vehicleYearText = com.example.security.EgyptianPhoneValidator
                                            .normalizeDigits(raw)
                                            .filter { ch -> ch in '0'..'9' }
                                            .take(4)
                                    },
                                    label = { Text(if (isArabic) "سنة الصنع *" else "Year *") },
                                    placeholder = { Text("2021") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("veh_year_input")
                                )
                                OutlinedTextField(
                                    value = vehicleMileageText,
                                    onValueChange = { raw ->
                                        vehicleMileageText = com.example.security.EgyptianPhoneValidator
                                            .normalizeDigits(raw)
                                            .filter { ch -> ch in '0'..'9' }
                                            .take(7)
                                    },
                                    label = { Text(if (isArabic) "العداد (كم)" else "Mileage (km)") },
                                    placeholder = { Text("85000") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("veh_mileage_input")
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = vehicleTrim,
                                    onValueChange = { if (it.length <= 40) vehicleTrim = it },
                                    label = { Text(if (isArabic) "الفئة (Trim)" else "Trim / Edition") },
                                    placeholder = { Text(if (isArabic) "هاي لاين / توب لاين" else "Highline") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = vehicleEngineCcText,
                                    onValueChange = { raw ->
                                        vehicleEngineCcText = com.example.security.EgyptianPhoneValidator
                                            .normalizeDigits(raw)
                                            .filter { ch -> ch in '0'..'9' }
                                            .take(5)
                                    },
                                    label = { Text(if (isArabic) "سعة الموتور (CC)" else "Engine (CC)") },
                                    placeholder = { Text("1600") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = vehicleColor,
                                onValueChange = { if (it.length <= 30) vehicleColor = it },
                                label = { Text(if (isArabic) "اللون الخارجي" else "Color") },
                                placeholder = { Text(if (isArabic) "أبيض / فضي / أسود..." else "White / Silver / Black") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = if (isArabic) "ناقل الحركة" else "Transmission",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VehicleTransmission.entries, key = { it.name }) { tr ->
                                    FilterChip(
                                        selected = vehicleTransmission == tr,
                                        onClick = { vehicleTransmission = tr },
                                        label = { Text(tr.label(isArabic)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BaddelhaPrimary,
                                            selectedLabelColor = BaddelhaWhite
                                        )
                                    )
                                }
                            }

                            Text(
                                text = if (isArabic) "نوع الوقود" else "Fuel Type",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VehicleFuelType.entries, key = { it.name }) { fl ->
                                    FilterChip(
                                        selected = vehicleFuelType == fl,
                                        onClick = { vehicleFuelType = fl },
                                        label = { Text(fl.label(isArabic)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BaddelhaPrimary,
                                            selectedLabelColor = BaddelhaWhite
                                        )
                                    )
                                }
                            }

                            Text(
                                text = if (isArabic) "حالة الدهان والهيكل" else "Paint & Body Condition",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VehiclePaintCondition.entries, key = { it.name }) { pc ->
                                    FilterChip(
                                        selected = vehiclePaintCondition == pc,
                                        onClick = { vehiclePaintCondition = pc },
                                        label = { Text(pc.label(isArabic)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BaddelhaPrimary,
                                            selectedLabelColor = BaddelhaWhite
                                        )
                                    )
                                }
                            }

                            Text(
                                text = if (isArabic) "حالة الرخصة (دون رفع صورها)" else "License Status (Do NOT upload photos)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VehicleLicenseStatus.entries, key = { it.name }) { ls ->
                                    FilterChip(
                                        selected = vehicleLicenseStatus == ls,
                                        onClick = { vehicleLicenseStatus = ls },
                                        label = { Text(ls.label(isArabic)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BaddelhaPrimary,
                                            selectedLabelColor = BaddelhaWhite
                                        )
                                    )
                                }
                            }

                            if (vehicleLicenseStatus == VehicleLicenseStatus.VALID_PERSONAL ||
                                vehicleLicenseStatus == VehicleLicenseStatus.VALID_COMMERCIAL
                            ) {
                                OutlinedTextField(
                                    value = vehicleLicenseExpiry,
                                    onValueChange = { if (it.length <= 24) vehicleLicenseExpiry = it },
                                    label = { Text(if (isArabic) "انتهاء الرخصة (اختياري، مثال: 08/2027)" else "License Expiry (Optional, e.g. 08/2027)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (!isSellOnly && !isDonation) {
                                Text(
                                    text = if (isArabic) "تفضيل التبديل" else "Preferred Swap Target",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(VehicleSwapTarget.entries, key = { it.name }) { st ->
                                        FilterChip(
                                            selected = vehicleSwapTarget == st,
                                            onClick = { vehicleSwapTarget = st },
                                            label = { Text(st.label(isArabic)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = BaddelhaPrimary,
                                                selectedLabelColor = BaddelhaWhite
                                            )
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = desiredPriceDiffText,
                                    onValueChange = { raw ->
                                        desiredPriceDiffText = com.example.security.EgyptianPhoneValidator
                                            .normalizeDigits(raw)
                                            .filter { ch -> ch in '0'..'9' }
                                            .take(9)
                                    },
                                    label = { Text(if (isArabic) "فرق السعر المطلوب أو المتوقع (ج.م - اختياري)" else "Expected Price Difference (EGP - Optional)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isArabic) "مستعد لدفع فرق سعر للأعلى" else "Willing to pay price difference for upgrade",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = willingToPayDiff,
                                        onCheckedChange = { willingToPayDiff = it }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = defectsNotes,
                                onValueChange = { if (it.length <= 500) defectsNotes = it },
                                label = { Text(if (isArabic) "ملاحظات المعاينة أو أي عيوب / رش (للشفافية)" else "Inspection Notes / Defects (Optional)") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 5. Pricing / Barter Exchange Terms (hidden for Free Donations)
                if (!isDonation) {
                    item(key = "value_exchange_card") {
                        PostSectionCard(
                            title = when {
                                isRealEstate && isRentDeal -> if (isArabic) "قيمة الإيجار وشروط التبادل" else "Rent Amount & Swap Terms"
                                isRealEstate -> if (isArabic) "قيمة العقار وشروط التبادل" else "Property Value & Swap Terms"
                                isSellOnly -> if (isArabic) "السعر المقترح" else "Asking Price"
                                else -> if (isArabic) "تفاصيل التبديل والقيمة" else "Barter & Estimated Value"
                            },
                            icon = Icons.Rounded.LocalOffer,
                            iconTint = BaddelhaAccent
                        ) {
                            OutlinedTextField(
                                value = approxValueText,
                                onValueChange = { raw ->
                                    approxValueText = com.example.security.EgyptianPhoneValidator
                                        .normalizeDigits(raw)
                                        .filter { ch -> ch in '0'..'9' }
                                        .take(9)
                                },
                                label = {
                                    Text(
                                        when {
                                            isRealEstate && realEstateDealType == RealEstateDealType.RENT_MONTHLY && isArabic ->
                                                "الإيجار الشهري المطلوب (ج.م / شهر)"
                                            isRealEstate && realEstateDealType == RealEstateDealType.RENT_MONTHLY ->
                                                "Monthly Rent (EGP / month)"
                                            isRealEstate && realEstateDealType == RealEstateDealType.RENT_YEARLY && isArabic ->
                                                "الإيجار السنوي المطلوب (ج.م / سنة)"
                                            isRealEstate && realEstateDealType == RealEstateDealType.RENT_YEARLY ->
                                                "Yearly Rent (EGP / year)"
                                            isRealEstate && isArabic ->
                                                "سعر العقار أو القيمة التقديرية (ج.م)"
                                            isRealEstate ->
                                                "Property Price or Estimated Value (EGP)"
                                            isSellOnly && isArabic -> "السعر المطلوب بالجنيه المصري (ج.م)"
                                            isSellOnly -> "Asking Price (EGP)"
                                            isArabic -> "القيمة التقديرية بالجنيه (اختياري)"
                                            else -> "Estimated Value in EGP (Optional)"
                                        }
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_approx_value_input")
                            )

                            if (!isSellOnly) {
                                OutlinedTextField(
                                    value = wantedInExchange,
                                    onValueChange = { wantedInExchange = it },
                                    label = {
                                        Text(
                                            when {
                                                isRealEstate && isRentDeal && isArabic -> "هل تقبل تبادل سكن أو إيجار بمكان آخر؟"
                                                isRealEstate && isRentDeal -> "Open to home/rent swap in another area?"
                                                isRealEstate && isArabic -> "ماذا تقبل مقابل العقار؟ (عقار آخر / سيارة / فرق)"
                                                isRealEstate -> "What property or item swap do you accept?"
                                                isArabic -> "ماذا تود التبديل به؟"
                                                else -> "What would you like in exchange?"
                                            }
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            when {
                                                isRealEstate && isRentDeal && isArabic -> "مثال: تبادل سكن بشقة في الإسكندرية أو التجمع لنفس المدة..."
                                                isRealEstate && isRentDeal -> "e.g., Home swap with an apartment in Alexandria..."
                                                isRealEstate && isArabic -> "مثال: شقة أصغر بمدينة نصر + فرق، أو محل تجاري..."
                                                isRealEstate -> "e.g., Smaller apartment in Nasr City + difference..."
                                                isArabic -> "مثال: لابتوب، بلايستيشن، ساعة ذكية..."
                                                else -> "e.g., Laptop, PlayStation, Smartwatch..."
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_wanted_input")
                                )
                            }

                            // Negotiable & Allow Purchase Offers toggles
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) "السعر / التقييم قابل للتفاوض" else "Price / value is negotiable",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = negotiable,
                                    onCheckedChange = { negotiable = it }
                                )
                            }
                            if (mode == ListingMode.BARTER_ONLY) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isArabic) "السماح باستقبال عروض شراء نقدية" else "Allow cash purchase offers",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (isArabic) "يتيح للمهتمين تقديم عرض شراء مالي بجانب التبديل" else "Lets buyers submit a price offer alongside barter proposals",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = allowPurchaseOffers,
                                        onCheckedChange = { allowPurchaseOffers = it },
                                        modifier = Modifier.testTag("allow_purchase_offers_switch")
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Hierarchical 3-Level Egyptian Location (Governorate -> Markaz/City -> Village/Neighborhood)
                item(key = "location_card") {
                    PostSectionCard(
                        title = if (isArabic) "الموقع الجغرافي (محافظة · مركز/مدينة · قرية/حي)" else "Location (Governorate · City · Village/Area)",
                        icon = Icons.Rounded.LocationOn,
                        iconTint = BaddelhaPrimary
                    ) {
                        val locationDisplay = EgyptLocations.formatListingLocation(
                            governorateId = governorateId,
                            district = district,
                            cityName = cityName,
                            villageName = villageName,
                            showDistrict = true,
                            isArabic = isArabic
                        )
                        OutlinedButton(
                            onClick = { showGovDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("add_governorate_button")
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(locationDisplay)
                        }
                        OutlinedTextField(
                            value = district,
                            onValueChange = { district = it },
                            label = { Text(if (isArabic) "توضيح المنطقة / القرية (اختياري)" else "District / Village Detail (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_district_input")
                        )
                    }
                }

                // 7. Submit Action with Safety Pre-Check
                item(key = "publish_button_section") {
                    val performSubmit: () -> Unit = {
                        val approx = approxValueText.toDoubleOrNull() ?: 0.0
                        val parsedArea = areaSqmText.toIntOrNull()?.takeIf { it >= 1 }
                        val parsedRooms = if (propertyType == RealEstatePropertyType.LAND) null else roomsText.toIntOrNull()
                        val parsedBaths = if (propertyType == RealEstatePropertyType.LAND) null else bathroomsText.toIntOrNull()
                        val parsedFloor = if (propertyType == RealEstatePropertyType.LAND || propertyType == RealEstatePropertyType.VILLA) null else floorText.toIntOrNull()
                        val parsedFinishing = if (propertyType == RealEstatePropertyType.LAND) null else finishingType.name
                        val parsedVehYear = vehicleYearText.toIntOrNull()
                        val parsedVehMileage = vehicleMileageText.toIntOrNull()
                        val parsedVehCc = vehicleEngineCcText.toIntOrNull()
                        val parsedDiff = desiredPriceDiffText.toDoubleOrNull()
                        val effectiveAllowPurchase = if (isDonation) false else if (mode == ListingMode.BARTER_ONLY) allowPurchaseOffers else true

                        if (isEditMode && existingListing != null) {
                            viewModel.updateListing(
                                listing = existingListing.copy(
                                    title = title.trim(),
                                    description = description.trim(),
                                    category = categoryId,
                                    condition = condition.name,
                                    mode = mode.name,
                                    governorate = governorateId,
                                    district = district.trim().ifBlank { selectedGov.districtsAr.first() },
                                    cityId = cityId,
                                    cityName = cityName,
                                    villageId = villageId,
                                    villageName = villageName,
                                    approximateValueEgp = if (isDonation) 0.0 else approx,
                                    negotiable = !isDonation && negotiable,
                                    allowPurchaseOffers = effectiveAllowPurchase,
                                    wantedInExchange = wantedInExchange.trim().ifBlank { null },
                                    photoUrls = photos.toList(),
                                    serviceListing = categoryId == "services",
                                    realEstateDealType = if (isRealEstate) realEstateDealType.name else null,
                                    propertyType = if (isRealEstate) propertyType.name else null,
                                    areaSqm = if (isRealEstate) parsedArea else null,
                                    roomsCount = if (isRealEstate) parsedRooms else null,
                                    bathroomsCount = if (isRealEstate) parsedBaths else null,
                                    floorNumber = if (isRealEstate) parsedFloor else null,
                                    finishingType = if (isRealEstate) parsedFinishing else null,
                                    vehicleSubcategory = if (isVehicle) vehicleSubcategory.name else null,
                                    vehicleBrand = if (isVehicle) vehicleBrand.trim().ifBlank { null } else null,
                                    vehicleModel = if (isVehicle) vehicleModel.trim().ifBlank { null } else null,
                                    vehicleTrim = if (isVehicle) vehicleTrim.trim().ifBlank { null } else null,
                                    vehicleYear = if (isVehicle) parsedVehYear else null,
                                    vehicleMileageKm = if (isVehicle) parsedVehMileage else null,
                                    vehicleTransmission = if (isVehicle) vehicleTransmission.name else null,
                                    vehicleFuelType = if (isVehicle) vehicleFuelType.name else null,
                                    vehicleEngineCc = if (isVehicle) parsedVehCc else null,
                                    vehicleColor = if (isVehicle) vehicleColor.trim().ifBlank { null } else null,
                                    vehiclePaintCondition = if (isVehicle) vehiclePaintCondition.name else null,
                                    vehicleLicenseStatus = if (isVehicle) vehicleLicenseStatus.name else null,
                                    vehicleLicenseExpiry = if (isVehicle) vehicleLicenseExpiry.trim().ifBlank { null } else null,
                                    swapTargetType = if (isVehicle) vehicleSwapTarget.name else null,
                                    desiredPriceDiffEgp = if (isVehicle) parsedDiff else null,
                                    willingToPayDiff = if (isVehicle) willingToPayDiff else false,
                                    defectsNotes = if (isVehicle) defectsNotes.trim().ifBlank { null } else null
                                ),
                                onSuccess = { onListingPublished(existingListing.id) }
                            )
                        } else {
                            viewModel.createListing(
                                title = title,
                                description = description,
                                categoryId = categoryId,
                                condition = condition.name,
                                mode = mode,
                                governorateId = governorateId,
                                district = district,
                                approximateValueEgp = approx,
                                wantedInExchange = wantedInExchange,
                                photoUrls = photos.toList(),
                                serviceListing = categoryId == "services",
                                cityId = cityId,
                                cityName = cityName,
                                villageId = villageId,
                                villageName = villageName,
                                negotiable = negotiable,
                                allowPurchaseOffers = effectiveAllowPurchase,
                                realEstateDealType = if (isRealEstate) realEstateDealType.name else null,
                                propertyType = if (isRealEstate) propertyType.name else null,
                                areaSqm = if (isRealEstate) parsedArea else null,
                                roomsCount = if (isRealEstate) parsedRooms else null,
                                bathroomsCount = if (isRealEstate) parsedBaths else null,
                                floorNumber = if (isRealEstate) parsedFloor else null,
                                finishingType = if (isRealEstate) parsedFinishing else null,
                                vehicleSubcategory = if (isVehicle) vehicleSubcategory.name else null,
                                vehicleBrand = if (isVehicle) vehicleBrand.trim().ifBlank { null } else null,
                                vehicleModel = if (isVehicle) vehicleModel.trim().ifBlank { null } else null,
                                vehicleTrim = if (isVehicle) vehicleTrim.trim().ifBlank { null } else null,
                                vehicleYear = if (isVehicle) parsedVehYear else null,
                                vehicleMileageKm = if (isVehicle) parsedVehMileage else null,
                                vehicleTransmission = if (isVehicle) vehicleTransmission.name else null,
                                vehicleFuelType = if (isVehicle) vehicleFuelType.name else null,
                                vehicleEngineCc = if (isVehicle) parsedVehCc else null,
                                vehicleColor = if (isVehicle) vehicleColor.trim().ifBlank { null } else null,
                                vehiclePaintCondition = if (isVehicle) vehiclePaintCondition.name else null,
                                vehicleLicenseStatus = if (isVehicle) vehicleLicenseStatus.name else null,
                                vehicleLicenseExpiry = if (isVehicle) vehicleLicenseExpiry.trim().ifBlank { null } else null,
                                swapTargetType = if (isVehicle) vehicleSwapTarget.name else null,
                                desiredPriceDiffEgp = if (isVehicle) parsedDiff else null,
                                willingToPayDiff = if (isVehicle) willingToPayDiff else false,
                                defectsNotes = if (isVehicle) defectsNotes.trim().ifBlank { null } else null,
                                requirePreModeration = appConfig.requirePreModeration,
                                onSuccess = { newId ->
                                    title = ""
                                    description = ""
                                    approxValueText = ""
                                    wantedInExchange = ""
                                    areaSqmText = ""
                                    roomsText = ""
                                    bathroomsText = ""
                                    floorText = ""
                                    vehicleBrand = ""
                                    vehicleModel = ""
                                    vehicleTrim = ""
                                    vehicleYearText = ""
                                    vehicleMileageText = ""
                                    vehicleEngineCcText = ""
                                    vehicleColor = ""
                                    vehicleLicenseExpiry = ""
                                    desiredPriceDiffText = ""
                                    defectsNotes = ""
                                    photos.clear()
                                    lastPickedUri = null
                                    viewModel.clearDraft()
                                    onListingPublished(newId)
                                }
                            )
                        }
                    }

                    val canSubmit = title.trim().length >= 3 &&
                        description.trim().length >= 5 &&
                        !isBusy && !uploadingPhotos && !checkingSafety

                    Button(
                        onClick = {
                            scope.launch {
                                checkingSafety = true
                                val modResult = viewModel.moderateListingBeforePublish(title, description)
                                checkingSafety = false
                                if (!modResult.allowed || modResult.containsPrivateContactInfo) {
                                    moderationWarning = modResult
                                } else {
                                    performSubmit()
                                }
                            }
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDonation) DonationAccent else BaddelhaPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("publish_listing_button")
                    ) {
                        if (isBusy || checkingSafety) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = BaddelhaWhite,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.Rounded.AddCircleOutline, contentDescription = null, modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isEditMode -> if (isArabic) "حفظ تعديلات الإعلان" else "Save Item Changes"
                                    isDonation -> if (isArabic) "نشر التبرّع في خيرك لغيرك" else "Post Free Donation"
                                    else -> if (isArabic) "نشر الإعلان" else "Post Listing"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))

                    moderationWarning?.let { warning ->
                        AlertDialog(
                            onDismissRequest = { moderationWarning = null },
                            icon = { Icon(Icons.Rounded.Shield, contentDescription = null, tint = BaddelhaPrimary) },
                            title = {
                                Text(
                                    text = if (!warning.allowed) {
                                        if (isArabic) "إعلان مخالف لسياسات الأمان" else "Policy Safety Block"
                                    } else {
                                        if (isArabic) "تنبيه لحماية خصوصيتك" else "Privacy Safety Alert"
                                    }
                                )
                            },
                            text = { Text(warning.warningMessage) },
                            confirmButton = {
                                if (warning.allowed) {
                                    Button(
                                        onClick = {
                                            moderationWarning = null
                                            performSubmit()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                                    ) {
                                        Text(if (isArabic) "نشر على مسؤوليتي" else "Publish Anyway")
                                    }
                                } else {
                                    Button(
                                        onClick = { moderationWarning = null },
                                        colors = ButtonDefaults.buttonColors(containerColor = BaddelhaPrimary)
                                    ) {
                                        Text(if (isArabic) "تعديل الإعلان" else "Edit Item")
                                    }
                                }
                            },
                            dismissButton = {
                                if (warning.allowed) {
                                    TextButton(onClick = { moderationWarning = null }) {
                                        Text(if (isArabic) "تعديل النص وحذف الرقم" else "Edit Text")
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
