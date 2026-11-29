package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.baddelhaDataStore by preferencesDataStore(name = "baddelha_settings")

class LanguagePreferences(private val context: Context) {
    private val keyIsArabic = booleanPreferencesKey("is_arabic")
    private val keyGovernorate = stringPreferencesKey("selected_governorate")
    private val keyDistrict = stringPreferencesKey("selected_district")
    private val keyThemeMode = stringPreferencesKey("theme_mode")
    private val keyThemePreset = stringPreferencesKey("theme_preset")
    private val keyDraftTitle = stringPreferencesKey("draft_title")
    private val keyDraftDesc = stringPreferencesKey("draft_desc")
    private val keyDraftCategory = stringPreferencesKey("draft_category")
    private val keyDraftCondition = stringPreferencesKey("draft_condition")
    private val keyDraftMode = stringPreferencesKey("draft_mode")
    private val keyDraftValue = stringPreferencesKey("draft_value")
    private val keyDraftWanted = stringPreferencesKey("draft_wanted")
    private val keyDraftReDealType = stringPreferencesKey("draft_re_deal_type")
    private val keyDraftRePropertyType = stringPreferencesKey("draft_re_property_type")
    private val keyDraftReArea = stringPreferencesKey("draft_re_area")
    private val keyDraftReRooms = stringPreferencesKey("draft_re_rooms")
    private val keyDraftReBaths = stringPreferencesKey("draft_re_baths")
    private val keyDraftReFloor = stringPreferencesKey("draft_re_floor")
    private val keyDraftReFinishing = stringPreferencesKey("draft_re_finishing")

    val isArabicFlow: Flow<Boolean> = context.baddelhaDataStore.data.map { prefs ->
        prefs[keyIsArabic] ?: true // Arabic RTL is the default language
    }

    val selectedGovernorateFlow: Flow<String> = context.baddelhaDataStore.data.map { prefs ->
        prefs[keyGovernorate] ?: "cairo"
    }

    val selectedDistrictFlow: Flow<String> = context.baddelhaDataStore.data.map { prefs ->
        prefs[keyDistrict] ?: "مدينة نصر"
    }

    /** "SYSTEM", "LIGHT", or "DARK" */
    val themeModeFlow: Flow<String> = context.baddelhaDataStore.data.map { prefs ->
        prefs[keyThemeMode] ?: "SYSTEM"
    }

    /** "BADDELHA_EMERALD", "ROYAL_NILE", "DESERT_AMBER", "ALEXANDRIA_AZURE", or "CAIRO_NOIR" */
    val themePresetFlow: Flow<String> = context.baddelhaDataStore.data.map { prefs ->
        prefs[keyThemePreset] ?: "BADDELHA_EMERALD"
    }

    val listingDraftFlow: Flow<ListingDraft> = context.baddelhaDataStore.data.map { prefs ->
        ListingDraft(
            title = prefs[keyDraftTitle].orEmpty(),
            description = prefs[keyDraftDesc].orEmpty(),
            categoryId = prefs[keyDraftCategory] ?: "mobile_phones",
            conditionName = prefs[keyDraftCondition] ?: ItemCondition.GOOD.name,
            modeName = prefs[keyDraftMode] ?: ListingMode.BARTER_OR_PURCHASE.name,
            approxValueText = prefs[keyDraftValue].orEmpty(),
            wantedInExchange = prefs[keyDraftWanted].orEmpty(),
            realEstateDealTypeName = prefs[keyDraftReDealType] ?: RealEstateDealType.SALE.name,
            propertyTypeName = prefs[keyDraftRePropertyType] ?: RealEstatePropertyType.APARTMENT.name,
            areaSqmText = prefs[keyDraftReArea].orEmpty(),
            roomsText = prefs[keyDraftReRooms].orEmpty(),
            bathroomsText = prefs[keyDraftReBaths].orEmpty(),
            floorText = prefs[keyDraftReFloor].orEmpty(),
            finishingTypeName = prefs[keyDraftReFinishing] ?: RealEstateFinishing.SUPER_LUX.name
        )
    }

    suspend fun setArabic(isArabic: Boolean) {
        context.baddelhaDataStore.edit { prefs ->
            prefs[keyIsArabic] = isArabic
        }
    }

    suspend fun setLocation(governorateId: String, district: String) {
        context.baddelhaDataStore.edit { prefs ->
            prefs[keyGovernorate] = governorateId
            prefs[keyDistrict] = district
        }
    }

    suspend fun setThemeMode(mode: String) {
        val safeMode = if (mode in listOf("SYSTEM", "LIGHT", "DARK")) mode else "SYSTEM"
        context.baddelhaDataStore.edit { prefs ->
            prefs[keyThemeMode] = safeMode
        }
    }

    suspend fun setThemePreset(presetName: String) {
        val allowed = setOf("BADDELHA_EMERALD", "ROYAL_NILE", "DESERT_AMBER", "ALEXANDRIA_AZURE", "CAIRO_NOIR")
        val safePreset = if (presetName in allowed) presetName else "BADDELHA_EMERALD"
        context.baddelhaDataStore.edit { prefs ->
            prefs[keyThemePreset] = safePreset
        }
    }

    suspend fun saveListingDraft(draft: ListingDraft) {
        context.baddelhaDataStore.edit { prefs ->
            prefs[keyDraftTitle] = draft.title.take(120)
            prefs[keyDraftDesc] = draft.description.take(1500)
            prefs[keyDraftCategory] = draft.categoryId
            prefs[keyDraftCondition] = draft.conditionName
            prefs[keyDraftMode] = draft.modeName
            prefs[keyDraftValue] = draft.approxValueText.take(20)
            prefs[keyDraftWanted] = draft.wantedInExchange.take(300)
            prefs[keyDraftReDealType] = draft.realEstateDealTypeName
            prefs[keyDraftRePropertyType] = draft.propertyTypeName
            prefs[keyDraftReArea] = draft.areaSqmText.take(8)
            prefs[keyDraftReRooms] = draft.roomsText.take(4)
            prefs[keyDraftReBaths] = draft.bathroomsText.take(4)
            prefs[keyDraftReFloor] = draft.floorText.take(4)
            prefs[keyDraftReFinishing] = draft.finishingTypeName
        }
    }

    suspend fun clearListingDraft() {
        context.baddelhaDataStore.edit { prefs ->
            prefs.remove(keyDraftTitle)
            prefs.remove(keyDraftDesc)
            prefs.remove(keyDraftCategory)
            prefs.remove(keyDraftCondition)
            prefs.remove(keyDraftMode)
            prefs.remove(keyDraftValue)
            prefs.remove(keyDraftWanted)
            prefs.remove(keyDraftReDealType)
            prefs.remove(keyDraftRePropertyType)
            prefs.remove(keyDraftReArea)
            prefs.remove(keyDraftReRooms)
            prefs.remove(keyDraftReBaths)
            prefs.remove(keyDraftReFloor)
            prefs.remove(keyDraftReFinishing)
        }
    }
}
