package com.example.data

import android.content.Context

data class EgyptAreaOrVillage(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val type: String = "NEIGHBORHOOD"
) {
    fun label(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
}

data class EgyptCityOrMarkaz(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val type: String = "MARKAZ",
    val areas: List<EgyptAreaOrVillage> = emptyList()
) {
    fun label(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
}

data class Governorate(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val districtsAr: List<String>,
    val districtsEn: List<String> = districtsAr,
    val cities: List<EgyptCityOrMarkaz> = emptyList()
) {
    val districts: List<String> get() = districtsAr
    fun label(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
    fun districts(isArabic: Boolean): List<String> = if (isArabic) districtsAr else districtsEn
}

data class EgyptLocationMetadata(
    val version: String = "2.2.0",
    val source: String = "CAPMAS / OCHA COD-AB Egypt Official Administrative Divisions Reference",
    val updatedAt: String = "2026-11-29",
    val coverageNoteAr: String = "",
    val coverageNoteEn: String = "",
    val governorateCount: Int = 27,
    val cityMarkazCount: Int = 0,
    val areaVillageCount: Int = 0
)

/**
 * Dynamically approved custom area synced from Firestore `custom_locations`
 * so newly approved villages/ezbas/nagas appear across all users without an APK update.
 */
data class ApprovedCustomLocation(
    val id: String,
    val governorateId: String,
    val cityId: String,
    val areaNameAr: String,
    val areaNameEn: String,
    val areaType: String = "OTHER"
)

data class EgyptLocationSelection(
    val governorateId: String,
    val governorateNameAr: String,
    val governorateNameEn: String,
    val cityId: String? = null,
    val cityNameAr: String? = null,
    val cityNameEn: String? = null,
    val areaId: String? = null,
    val areaNameAr: String? = null,
    val areaNameEn: String? = null
) {
    fun displayDistrict(isArabic: Boolean): String = when {
        !areaNameAr.isNullOrBlank() -> if (isArabic) areaNameAr else areaNameEn.orEmpty().ifBlank { areaNameAr }
        !cityNameAr.isNullOrBlank() -> if (isArabic) cityNameAr else cityNameEn.orEmpty().ifBlank { cityNameAr }
        else -> if (isArabic) governorateNameAr else governorateNameEn
    }

    fun formatBreadcrumb(isArabic: Boolean): String {
        val parts = mutableListOf(if (isArabic) governorateNameAr else governorateNameEn)
        val c = if (isArabic) cityNameAr else cityNameEn
        val a = if (isArabic) areaNameAr else areaNameEn
        if (!c.isNullOrBlank()) parts.add(c)
        if (!a.isNullOrBlank() && a != c) parts.add(a)
        return parts.joinToString(" • ")
    }
}

data class EgyptLocationSearchResult(
    val level: Int, // 1 = Governorate, 2 = City/Markaz, 3 = Village/Area
    val governorate: Governorate,
    val city: EgyptCityOrMarkaz? = null,
    val area: EgyptAreaOrVillage? = null
) {
    fun title(isArabic: Boolean): String = when (level) {
        3 -> area?.label(isArabic).orEmpty()
        2 -> city?.label(isArabic).orEmpty()
        else -> governorate.label(isArabic)
    }

    fun subtitle(isArabic: Boolean): String = when (level) {
        3 -> "${governorate.label(isArabic)} • ${city?.label(isArabic).orEmpty()}"
        2 -> governorate.label(isArabic)
        else -> if (isArabic) "محافظة" else "Governorate"
    }

    fun toSelection(): EgyptLocationSelection = EgyptLocationSelection(
        governorateId = governorate.id,
        governorateNameAr = governorate.nameAr,
        governorateNameEn = governorate.nameEn,
        cityId = city?.id,
        cityNameAr = city?.nameAr,
        cityNameEn = city?.nameEn,
        areaId = area?.id,
        areaNameAr = area?.nameAr,
        areaNameEn = area?.nameEn
    )
}

object EgyptLocations {
    private data class SearchIndexEntry(
        val level: Int,
        val governorateId: String,
        val normalizedAr: String,
        val normalizedEn: String,
        val result: EgyptLocationSearchResult
    )

    @Volatile
    private var baseGovernorates: List<Governorate> = buildFallbackGovernorates()

    @Volatile
    private var loadedGovernorates: List<Governorate> = baseGovernorates

    @Volatile
    private var searchIndex: List<SearchIndexEntry> = buildSearchIndex(loadedGovernorates)

    @Volatile
    private var loadedMetadata: EgyptLocationMetadata = computeMetadata(
        version = "2.2.0-fallback",
        source = "Built-in Egypt 27 Governorates Fallback",
        updatedAt = "2026-11-29",
        coverageNoteAr = "",
        coverageNoteEn = "",
        govs = loadedGovernorates
    )

    @Volatile
    private var initializedFromAsset: Boolean = false

    val governorates: List<Governorate>
        get() = loadedGovernorates

    val metadata: EgyptLocationMetadata
        get() = loadedMetadata

    fun initialize(context: Context) {
        if (initializedFromAsset) return
        synchronized(this) {
            if (initializedFromAsset) return
            runCatching {
                val json = context.assets.open("egypt_locations_v2.json").bufferedReader().use { it.readText() }
                initializeFromJson(json)
                initializedFromAsset = true
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun initializeFromJson(jsonText: String): EgyptLocationMetadata {
        val root = (parseSimpleJson(jsonText) as? Map<String, Any?>) ?: return loadedMetadata
        val govArray = (root["governorates"] as? List<Any?>) ?: return loadedMetadata
        val parsed = mutableListOf<Governorate>()
        for (gElem in govArray) {
            val gObj = gElem as? Map<String, Any?> ?: continue
            val govId = gObj["id"] as? String ?: continue
            val govAr = gObj["nameAr"] as? String ?: continue
            val govEn = gObj["nameEn"] as? String ?: continue
            val citiesArr = gObj["cities"] as? List<Any?>
            val cities = mutableListOf<EgyptCityOrMarkaz>()
            val flatDistrictsAr = linkedSetOf<String>()
            val flatDistrictsEn = linkedSetOf<String>()
            if (citiesArr != null) {
                for (cElem in citiesArr) {
                    val cObj = cElem as? Map<String, Any?> ?: continue
                    val cityId = cObj["id"] as? String ?: continue
                    val cityAr = cObj["nameAr"] as? String ?: continue
                    val cityEn = cObj["nameEn"] as? String ?: continue
                    val cityType = (cObj["type"] as? String) ?: "MARKAZ"
                    val areasArr = cObj["areas"] as? List<Any?>
                    val areas = mutableListOf<EgyptAreaOrVillage>()
                    if (areasArr != null) {
                        for (aElem in areasArr) {
                            val aObj = aElem as? Map<String, Any?> ?: continue
                            val area = EgyptAreaOrVillage(
                                id = aObj["id"] as? String ?: continue,
                                nameAr = aObj["nameAr"] as? String ?: continue,
                                nameEn = aObj["nameEn"] as? String ?: continue,
                                type = (aObj["type"] as? String) ?: "NEIGHBORHOOD"
                            )
                            areas.add(area)
                            flatDistrictsAr.add(area.nameAr)
                            flatDistrictsEn.add(area.nameEn)
                        }
                    }
                    if (flatDistrictsAr.isEmpty()) {
                        flatDistrictsAr.add(cityAr)
                        flatDistrictsEn.add(cityEn)
                    }
                    cities.add(
                        EgyptCityOrMarkaz(
                            id = cityId,
                            nameAr = cityAr,
                            nameEn = cityEn,
                            type = cityType,
                            areas = areas
                        )
                    )
                }
            }
            parsed.add(
                Governorate(
                    id = govId,
                    nameAr = govAr,
                    nameEn = govEn,
                    districtsAr = flatDistrictsAr.toList().ifEmpty { listOf(govAr) },
                    districtsEn = flatDistrictsEn.toList().ifEmpty { listOf(govEn) },
                    cities = cities
                )
            )
        }
        if (parsed.size == 27) {
            baseGovernorates = parsed
            loadedGovernorates = parsed
            searchIndex = buildSearchIndex(parsed)
            loadedMetadata = computeMetadata(
                version = (root["version"] as? String) ?: "2.2.0",
                source = (root["source"] as? String) ?: "CAPMAS / OCHA COD-AB",
                updatedAt = (root["updatedAt"] as? String) ?: "2026-11-29",
                coverageNoteAr = (root["coverageNoteAr"] as? String) ?: "",
                coverageNoteEn = (root["coverageNoteEn"] as? String) ?: "",
                govs = parsed
            )
        }
        return loadedMetadata
    }

    /**
     * Merges Super-Admin-approved dynamic locations (from Firestore `custom_locations`)
     * into the in-memory hierarchy and rebuilds the normalized search index safely
     * without mutating any existing IDs.
     */
    fun mergeApprovedCustomLocations(customLocations: List<ApprovedCustomLocation>) {
        if (customLocations.isEmpty()) return
        synchronized(this) {
            val groupedByGovCity = customLocations.groupBy { it.governorateId to it.cityId }
            val merged = baseGovernorates.map { gov ->
                val updatedCities = gov.cities.map { city ->
                    val additions = groupedByGovCity[gov.id to city.id].orEmpty()
                    if (additions.isEmpty()) {
                        city
                    } else {
                        val existingIds = city.areas.map { it.id }.toMutableSet()
                        val existingNormNames = city.areas.map { normalizeArabic(it.nameAr) }.toMutableSet()
                        val extraAreas = additions.mapNotNull { item ->
                            val cleanAr = item.areaNameAr.trim()
                            val normAr = normalizeArabic(cleanAr)
                            if (cleanAr.length < 2 || existingIds.contains(item.id) || existingNormNames.contains(normAr)) {
                                null
                            } else {
                                existingIds.add(item.id)
                                existingNormNames.add(normAr)
                                EgyptAreaOrVillage(
                                    id = item.id,
                                    nameAr = cleanAr,
                                    nameEn = item.areaNameEn.trim().ifBlank { cleanAr },
                                    type = item.areaType
                                )
                            }
                        }
                        if (extraAreas.isEmpty()) city else city.copy(areas = city.areas + extraAreas)
                    }
                }
                val updatedDistrictsAr = updatedCities.flatMap { c -> c.areas.map { it.nameAr } }
                    .distinct().ifEmpty { gov.districtsAr }
                val updatedDistrictsEn = updatedCities.flatMap { c -> c.areas.map { it.nameEn } }
                    .distinct().ifEmpty { gov.districtsEn }
                gov.copy(
                    cities = updatedCities,
                    districtsAr = updatedDistrictsAr,
                    districtsEn = updatedDistrictsEn
                )
            }
            loadedGovernorates = merged
            searchIndex = buildSearchIndex(merged)
            loadedMetadata = loadedMetadata.copy(
                cityMarkazCount = merged.sumOf { it.cities.size },
                areaVillageCount = merged.sumOf { g -> g.cities.sumOf { it.areas.size } }
            )
        }
    }

    data class LocationProposalValidation(
        val valid: Boolean,
        val errorAr: String = "",
        val errorEn: String = ""
    )

    private val BLOCKED_FAKE_LOCATION_TERMS = setOf(
        "test", "testing", "fake", "asdf", "qwerty", "xxx", "aaa",
        "تجربه", "تست", "اختبار", "وهمي", "بدون", "غير معروف"
    )
    private val VALID_LOCATION_LETTERS_REGEX = Regex("[a-zA-Z\\u0621-\\u064A]{2,}")
    private val REPEATED_JUNK_CHARS_REGEX = Regex("(.)\\1{3,}")

    /**
     * Validates a user-submitted unlisted village/ezba/naga before writing to `location_requests`:
     * - Rejects empty, too-short, digit-only, repeated-character junk, or fake/test strings.
     * - Rejects duplicates that already exist under the same governorate + city/markaz
     *   (across both the bundled catalog and Super-Admin-approved `custom_locations`).
     */
    fun validateNewAreaProposal(
        governorateId: String,
        cityId: String,
        rawNameAr: String
    ): LocationProposalValidation {
        val clean = rawNameAr.trim()
        if (clean.length < 2 || clean.length > 60) {
            return LocationProposalValidation(
                valid = false,
                errorAr = "يرجى كتابة اسم منطقة صحيح (من حرفين إلى 60 حرفاً).",
                errorEn = "Please enter a valid area name (2 to 60 characters)."
            )
        }
        val norm = normalizeArabic(clean)
        if (!VALID_LOCATION_LETTERS_REGEX.containsMatchIn(norm) ||
            REPEATED_JUNK_CHARS_REGEX.containsMatchIn(norm) ||
            norm in BLOCKED_FAKE_LOCATION_TERMS
        ) {
            return LocationProposalValidation(
                valid = false,
                errorAr = "الاسم المُدخل يبدو غير حقيقي أو تجريبياً. يرجى كتابة اسم القرية أو العزبة الصحيح.",
                errorEn = "Area name appears invalid or fake. Please enter a genuine village or area name."
            )
        }
        val gov = loadedGovernorates.firstOrNull { it.id.equals(governorateId, ignoreCase = true) }
            ?: return LocationProposalValidation(
                valid = false,
                errorAr = "المحافظة المحددة غير صالحة.",
                errorEn = "Selected governorate is invalid."
            )
        val city = gov.cities.firstOrNull { it.id == cityId }
            ?: return LocationProposalValidation(
                valid = false,
                errorAr = "المركز أو المدينة المحددة غير تابعة لهذه المحافظة.",
                errorEn = "Selected city/markaz does not belong to this governorate."
            )
        fun stripPrefix(normalized: String): String =
            normalized.replace(Regex("^(قريه|عزبه|حي|شياخه|نجع|كفر|مدينه|منطقه)\\s+"), "").trim()
        val strippedNorm = stripPrefix(norm)
        val duplicateExists = city.areas.any { area ->
            val areaNorm = normalizeArabic(area.nameAr)
            areaNorm == norm || stripPrefix(areaNorm) == strippedNorm
        } || normalizeArabic(city.nameAr) == norm || stripPrefix(normalizeArabic(city.nameAr)) == strippedNorm
        if (duplicateExists) {
            return LocationProposalValidation(
                valid = false,
                errorAr = "هذه المنطقة مدرجة بالفعل ضمن ${city.nameAr}. يمكنك اختيارها مباشرة من القائمة.",
                errorEn = "This area is already listed under ${city.nameEn}. Please select it from the list."
            )
        }
        return LocationProposalValidation(valid = true)
    }

    private fun parseSimpleJson(text: String): Any? {
        var pos = 0
        val len = text.length

        fun skipWs() {
            while (pos < len && text[pos].isWhitespace()) pos++
        }

        fun parseString(): String {
            pos++ // skip opening quote
            val sb = StringBuilder()
            while (pos < len) {
                val c = text[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) break
                        when (val esc = text[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 <= len) {
                                    val code = text.substring(pos, pos + 4).toIntOrNull(16)
                                    if (code != null) sb.append(code.toChar())
                                    pos += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= len) return null
            return when (text[pos]) {
                '{' -> {
                    pos++
                    val map = LinkedHashMap<String, Any?>()
                    skipWs()
                    if (pos < len && text[pos] == '}') {
                        pos++
                        return map
                    }
                    while (pos < len) {
                        skipWs()
                        val key = parseString()
                        skipWs()
                        if (pos < len && text[pos] == ':') pos++
                        map[key] = parseValue()
                        skipWs()
                        if (pos < len && text[pos] == ',') {
                            pos++
                        } else if (pos < len && text[pos] == '}') {
                            pos++
                            break
                        } else {
                            break
                        }
                    }
                    map
                }
                '[' -> {
                    pos++
                    val list = ArrayList<Any?>()
                    skipWs()
                    if (pos < len && text[pos] == ']') {
                        pos++
                        return list
                    }
                    while (pos < len) {
                        list.add(parseValue())
                        skipWs()
                        if (pos < len && text[pos] == ',') {
                            pos++
                        } else if (pos < len && text[pos] == ']') {
                            pos++
                            break
                        } else {
                            break
                        }
                    }
                    list
                }
                '"' -> parseString()
                't' -> { pos += 4; true }
                'f' -> { pos += 5; false }
                'n' -> { pos += 4; null }
                else -> {
                    val start = pos
                    while (pos < len && text[pos] !in charArrayOf(',', '}', ']', ' ', '\n', '\r', '\t')) pos++
                    val raw = text.substring(start, pos)
                    raw.toLongOrNull() ?: raw.toDoubleOrNull() ?: raw
                }
            }
        }

        return parseValue()
    }

    fun findById(id: String): Governorate =
        loadedGovernorates.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: loadedGovernorates.first()

    fun citiesForGovernorate(governorateId: String): List<EgyptCityOrMarkaz> =
        findById(governorateId).cities

    fun findCity(governorateId: String, cityId: String?): EgyptCityOrMarkaz? {
        if (cityId.isNullOrBlank()) return null
        return findById(governorateId).cities.firstOrNull { it.id == cityId }
    }

    fun areasForCity(governorateId: String, cityId: String?): List<EgyptAreaOrVillage> =
        findCity(governorateId, cityId)?.areas.orEmpty()

    fun findArea(governorateId: String, cityId: String?, areaId: String?): EgyptAreaOrVillage? {
        if (areaId.isNullOrBlank()) return null
        return areasForCity(governorateId, cityId).firstOrNull { it.id == areaId }
    }

    /**
     * Validates strict parent-child hierarchy so a city/village can NEVER be attached
     * to the wrong governorate or wrong parent Markaz/City.
     */
    fun isValidHierarchy(governorateId: String, cityId: String?, areaId: String?): Boolean {
        val gov = loadedGovernorates.firstOrNull { it.id == governorateId } ?: return false
        if (cityId.isNullOrBlank()) {
            return areaId.isNullOrBlank()
        }
        val city = gov.cities.firstOrNull { it.id == cityId } ?: return false
        if (areaId.isNullOrBlank()) return true
        return city.areas.any { it.id == areaId }
    }

    fun formatListingLocation(
        governorateId: String,
        district: String,
        cityName: String?,
        villageName: String?,
        showDistrict: Boolean,
        isArabic: Boolean
    ): String {
        val govLabel = findById(governorateId).label(isArabic)
        if (!showDistrict) return govLabel
        val leaf = villageName?.takeIf { it.isNotBlank() }
            ?: district.takeIf { it.isNotBlank() }
            ?: cityName?.takeIf { it.isNotBlank() }
        return if (leaf != null && !leaf.equals(govLabel, ignoreCase = true)) {
            "$govLabel • $leaf"
        } else {
            govLabel
        }
    }

    /**
     * Fast O(N) indexed bilingual search over pre-normalized strings (zero per-keystroke
     * Arabic normalization allocations across thousands of areas).
     */
    fun search(query: String, governorateFilterId: String? = null, maxResults: Int = 40): List<EgyptLocationSearchResult> {
        val q = normalizeArabic(query)
        if (q.isBlank()) return emptyList()
        val index = searchIndex
        val results = ArrayList<EgyptLocationSearchResult>(minOf(maxResults, 32))
        val filterGov = governorateFilterId?.takeIf { it.isNotBlank() }
        for (entry in index) {
            if (filterGov != null && entry.governorateId != filterGov) continue
            if (entry.normalizedAr.contains(q) || entry.normalizedEn.contains(q)) {
                results.add(entry.result)
                if (results.size >= maxResults) break
            }
        }
        return results
    }

    private fun buildSearchIndex(govs: List<Governorate>): List<SearchIndexEntry> {
        val entries = ArrayList<SearchIndexEntry>(1600)
        for (gov in govs) {
            entries.add(
                SearchIndexEntry(
                    level = 1,
                    governorateId = gov.id,
                    normalizedAr = normalizeArabic(gov.nameAr),
                    normalizedEn = gov.nameEn.lowercase(),
                    result = EgyptLocationSearchResult(level = 1, governorate = gov)
                )
            )
            for (city in gov.cities) {
                entries.add(
                    SearchIndexEntry(
                        level = 2,
                        governorateId = gov.id,
                        normalizedAr = normalizeArabic(city.nameAr),
                        normalizedEn = city.nameEn.lowercase(),
                        result = EgyptLocationSearchResult(level = 2, governorate = gov, city = city)
                    )
                )
                for (area in city.areas) {
                    entries.add(
                        SearchIndexEntry(
                            level = 3,
                            governorateId = gov.id,
                            normalizedAr = normalizeArabic(area.nameAr),
                            normalizedEn = area.nameEn.lowercase(),
                            result = EgyptLocationSearchResult(level = 3, governorate = gov, city = city, area = area)
                        )
                    )
                }
            }
        }
        return entries
    }

    fun normalizeSearch(raw: String): String = normalizeArabic(raw)

    private fun normalizeArabic(raw: String): String = raw
        .trim()
        .lowercase()
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ة', 'ه')
        .replace('ى', 'ي')

    private fun computeMetadata(
        version: String,
        source: String,
        updatedAt: String,
        coverageNoteAr: String,
        coverageNoteEn: String,
        govs: List<Governorate>
    ): EgyptLocationMetadata {
        val citiesCount = govs.sumOf { it.cities.size }
        val areasCount = govs.sumOf { g -> g.cities.sumOf { it.areas.size } }
        return EgyptLocationMetadata(
            version = version,
            source = source,
            updatedAt = updatedAt,
            coverageNoteAr = coverageNoteAr,
            coverageNoteEn = coverageNoteEn,
            governorateCount = govs.size,
            cityMarkazCount = citiesCount,
            areaVillageCount = areasCount
        )
    }

    private fun buildFallbackGovernorates(): List<Governorate> = listOf(
        Governorate("cairo", "القاهرة", "Cairo", listOf("مدينة نصر", "المعادي", "التجمع الخامس", "مصر الجديدة", "الزمالك", "حلوان")),
        Governorate("giza", "الجيزة", "Giza", listOf("المهندسين", "الدقي", "6 أكتوبر", "الشيخ زايد", "الهرم", "مركز البدرشين", "سقارة")),
        Governorate("alexandria", "الإسكندرية", "Alexandria", listOf("سموحة", "سيدي جابر", "ميامي", "ستانلي", "المنتزه", "برج العرب")),
        Governorate("qalyubia", "القليوبية", "Qalyubia", listOf("بنها", "شبرا الخيمة", "العبور", "قليوب", "طوخ")),
        Governorate("dakahlia", "الدقهلية", "Dakahlia", listOf("المنصورة", "طلخا", "ميت غمر", "دكرنس", "المنصورة الجديدة")),
        Governorate("sharqia", "الشرقية", "Sharqia", listOf("الزقازيق", "العاشر من رمضان", "بلبيس", "فاقوس", "منيا القمح")),
        Governorate("gharbia", "الغربية", "Gharbia", listOf("طنطا", "المحلة الكبرى", "كفر الزيات", "زفتى")),
        Governorate("monufia", "المنوفية", "Monufia", listOf("شبين الكوم", "مدينة السادات", "منوف", "أشمون", "قويسنا")),
        Governorate("beheira", "البحيرة", "Beheira", listOf("دمنهور", "كفر الدوار", "رشيد", "إيتاي البارود", "النوبارية")),
        Governorate("kafr_el_sheikh", "كفر الشيخ", "Kafr El Sheikh", listOf("كفر الشيخ", "دسوق", "بلطيم", "الحامول")),
        Governorate("damietta", "دمياط", "Damietta", listOf("دمياط", "دمياط الجديدة", "رأس البر", "فارسكور")),
        Governorate("port_said", "بورسعيد", "Port Said", listOf("حي الشرق", "بورفؤاد", "الزهور", "المناخ")),
        Governorate("ismailia", "الإسماعيلية", "Ismailia", listOf("مدينة الإسماعيلية", "فايد", "التل الكبير", "القنطرة")),
        Governorate("suez", "السويس", "Suez", listOf("حي السويس", "الأربعين", "فيصل", "العين السخنة")),
        Governorate("fayoum", "الفيوم", "Fayoum", listOf("مدينة الفيوم", "الفيوم الجديدة", "سنورس", "إطسا")),
        Governorate("beni_suef", "بني سويف", "Beni Suef", listOf("بني سويف", "بني سويف الجديدة", "الواسطى", "ناصر")),
        Governorate("minya", "المنيا", "Minya", listOf("المنيا", "المنيا الجديدة", "ملوي", "سمالوط", "بني مزار")),
        Governorate("asyut", "أسيوط", "Asyut", listOf("أسيوط", "أسيوط الجديدة", "ديروط", "منفلوط", "أبو تيج")),
        Governorate("sohag", "سوهاج", "Sohag", listOf("سوهاج", "سوهاج الجديدة", "أخميم", "جرجا", "طهطا")),
        Governorate("qena", "قنا", "Qena", listOf("قنا", "قنا الجديدة", "نجع حمادي", "قوص", "دشنا")),
        Governorate("luxor", "الأقصر", "Luxor", listOf("مدينة الأقصر", "طيبة الجديدة", "إسنا", "أرمنت")),
        Governorate("aswan", "أسوان", "Aswan", listOf("أسوان", "أسوان الجديدة", "كوم أمبو", "إدفو")),
        Governorate("red_sea", "البحر الأحمر", "Red Sea", listOf("الغردقة", "الجونة", "سفاجا", "مرسى علم", "القصير")),
        Governorate("new_valley", "الوادي الجديد", "New Valley", listOf("الخارجة", "الداخلة", "الفرافرة", "باريس")),
        Governorate("matrouh", "مطروح", "Matrouh", listOf("مرسى مطروح", "العلمين الجديدة", "الحمام", "سيوة")),
        Governorate("north_sinai", "شمال سيناء", "North Sinai", listOf("العريش", "بئر العبد", "الشيخ زويد")),
        Governorate("south_sinai", "جنوب سيناء", "South Sinai", listOf("شرم الشيخ", "دهب", "طور سيناء", "نويبع", "رأس سدر"))
    )
}
