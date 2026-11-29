package com.example.data

enum class VehicleSubcategory(val id: String, val labelAr: String, val labelEn: String) {
    PASSENGER_CARS("passenger_cars", "السيارات الملاكي", "Passenger Cars"),
    TRUCKS_PICKUPS("trucks_pickups", "السيارات النقل", "Trucks & Pickups"),
    MOTORCYCLES("motorcycles", "الدراجات النارية", "Motorcycles"),
    MICROBUSES("microbuses", "الميكروباص", "Microbuses"),
    COMMERCIAL_VEHICLES("commercial_vehicles", "السيارات التجارية", "Commercial Vehicles"),
    SPARE_PARTS("spare_parts", "قطع غيار السيارات", "Spare Parts"),
    ACCESSORIES("accessories", "إكسسوارات السيارات", "Car Accessories");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): VehicleSubcategory? =
            entries.firstOrNull { it.name == raw || it.id == raw }
    }
}

enum class VehicleTransmission(val labelAr: String, val labelEn: String) {
    AUTOMATIC("أوتوماتيك", "Automatic"),
    MANUAL("مانيوال", "Manual"),
    CVT("CVT", "CVT"),
    DSG_DCT("DSG / DCT", "DSG / DCT"),
    ELECTRIC_SINGLE("أحادي (كهرباء)", "Single-Speed (EV)");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): VehicleTransmission? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class VehicleFuelType(val labelAr: String, val labelEn: String) {
    PETROL("بنزين", "Petrol"),
    NATURAL_GAS("غاز طبيعي / بنزين", "Natural Gas / Petrol"),
    DIESEL("سولار (ديزل)", "Diesel"),
    HYBRID("هايبرد (هجين)", "Hybrid"),
    ELECTRIC("كهرباء", "Electric");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): VehicleFuelType? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class VehiclePaintCondition(val labelAr: String, val labelEn: String) {
    FACTORY_ORIGINAL("فابريكا بالكامل", "Full Factory Paint"),
    FACTORY_INSIDE_REPAINTED_OUTSIDE("فابريكا دواخل / رشة برة", "Factory Inside / Repainted Outside"),
    PARTIAL_REPAINT("رشة أجزاء خارجية", "Partial Exterior Repaint"),
    FULL_REPAINT("رشة بالكامل", "Full Repaint"),
    NEEDS_BODYWORK("تحتاج سمكرة / دهان", "Needs Bodywork");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): VehiclePaintCondition? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class VehicleLicenseStatus(val labelAr: String, val labelEn: String) {
    VALID_PERSONAL("رخصة سارية (ملاكي)", "Valid Personal License"),
    VALID_COMMERCIAL("رخصة سارية (تجاري / نقل)", "Valid Commercial License"),
    EXPIRED_RENEWABLE("رخصة منتهية (قابلة للتجديد)", "Expired (Renewable)"),
    POWER_OF_ATTORNEY("توكيل مفتوح / رسمي", "Power of Attorney"),
    NOT_APPLICABLE("لا ينطبق (قطع غيار / إكسسوار)", "N/A (Parts / Accessories)");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): VehicleLicenseStatus? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class VehicleSwapTarget(val labelAr: String, val labelEn: String) {
    ANY_CAR("سيارة أخرى", "Another Vehicle"),
    REAL_ESTATE("عقار أو شقة", "Real Estate / Property"),
    OTHER_ALLOWED_ITEM("سلعة مسموح بها أخرى", "Other Allowed Item"),
    CAR_OR_REAL_ESTATE("سيارة أو عقار", "Vehicle or Real Estate");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromRaw(raw: String?): VehicleSwapTarget? =
            entries.firstOrNull { it.name == raw }
    }
}

data class VehicleBrand(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val popularModels: List<String>
) {
    fun label(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
}

object EgyptianVehicleCatalog {
    val brands: List<VehicleBrand> = listOf(
        VehicleBrand("toyota", "تويوتا", "Toyota", listOf("Corolla", "Yaris", "Fortuner", "Hilux", "C-HR", "Belta", "HiAce", "Camry")),
        VehicleBrand("hyundai", "هيونداي", "Hyundai", listOf("Elantra", "Accent", "Tucson", "Verna", "i10", "Bayon", "Matrix", "Sonata")),
        VehicleBrand("kia", "كيا", "Kia", listOf("Cerato", "Sportage", "Picanto", "Rio", "Carens", "Sorento", "Xceed")),
        VehicleBrand("nissan", "نيسان", "Nissan", listOf("Sunny", "Sentra", "Qashqai", "Juke", "X-Trail", "Tiida", "Pick-Up")),
        VehicleBrand("chevrolet", "شيفروليه", "Chevrolet", listOf("Optra", "Aveo", "Lanos", "Captiva", "Cruze", "D-Max (دبابة)", "N300", "Spark")),
        VehicleBrand("mg", "إم جي", "MG", listOf("MG 5", "MG 6", "ZS", "HS", "RX5", "One")),
        VehicleBrand("chery", "شيري", "Chery", listOf("Arrizo 5", "Tiggo 3", "Tiggo 4 Pro", "Tiggo 7", "Tiggo 8", "Envy")),
        VehicleBrand("byd", "بي واي دي", "BYD", listOf("F3", "L3", "Dolphin", "Song Plus", "Atto 3")),
        VehicleBrand("mitsubishi", "ميتسوبيشي", "Mitsubishi", listOf("Lancer", "Eclipse Cross", "Xpander", "Attrage", "Pajero", "L200")),
        VehicleBrand("mercedes", "مرسيدس بنز", "Mercedes-Benz", listOf("C180", "C200", "E200", "A180", "GLA", "GLC", "CLA")),
        VehicleBrand("bmw", "بي إم دبليو", "BMW", listOf("318i", "320i", "520i", "X1", "X3", "X5", "218i")),
        VehicleBrand("peugeot", "بيجو", "Peugeot", listOf("301", "508", "2008", "3008", "5008", "408")),
        VehicleBrand("renault", "رينو", "Renault", listOf("Logan", "Megane", "Duster", "Sandero", "Stepway", "Kadjar", "Taliant")),
        VehicleBrand("fiat", "فيات", "Fiat", listOf("Tipo", "Punto", "500X", "128", "Shahin", "Doblo")),
        VehicleBrand("skoda", "سكودا", "Skoda", listOf("Octavia", "Kodiaq", "Kamiq", "Scala", "Fabia", "Superb")),
        VehicleBrand("volkswagen", "فولكس فاجن", "Volkswagen", listOf("Passat", "Tiguan", "Golf", "Jetta", "T-Roc", "ID.4")),
        VehicleBrand("opel", "أوبل", "Opel", listOf("Astra", "Corsa", "Crossland", "Grandland", "Insignia", "Vectra", "Mokka")),
        VehicleBrand("suzuki", "سوزوكي", "Suzuki", listOf("Swift", "Dzire", "Alto", "Ertiga", "Baleno", "Ciaz", "Van", "S-Presso")),
        VehicleBrand("geely", "جيلي", "Geely", listOf("Emgrand 7", "Coolray", "Okavango", "GX3 Pro", "Starray")),
        VehicleBrand("honda", "هوندا", "Honda", listOf("Civic", "City", "CR-V", "HR-V", "Accord")),
        VehicleBrand("ford", "فورد", "Ford", listOf("Focus", "Kuga", "Fiesta", "EcoSport", "Fusion")),
        VehicleBrand("seat", "سيات", "Seat", listOf("Ibiza", "Leon", "Arona", "Ateca", "Tarraco")),
        VehicleBrand("jeep", "جيب", "Jeep", listOf("Grand Cherokee", "Renegade", "Wrangler", "Compass")),
        VehicleBrand("isuzu", "إيسوزو", "Isuzu", listOf("D-Max", "NPR", "NKR", "MU-X")),
        VehicleBrand("king_long", "كينج لونج", "King Long", listOf("Microbus 14 Seats", "Van")),
        VehicleBrand("bajaj", "باجاج", "Bajaj", listOf("Boxer 150", "Pulsar 180", "Dominar")),
        VehicleBrand("benelli", "بينيلي", "Benelli", listOf("VLR", "VLM", "TNT 150", "TNT 250")),
        VehicleBrand("haojue", "هاوجي", "Haojue", listOf("KA 150", "TR 150", "Express")),
        VehicleBrand("other", "أخرى", "Other", emptyList())
    )

    fun searchBrands(query: String): List<VehicleBrand> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return brands
        return brands.filter {
            it.nameAr.lowercase().contains(q) ||
                it.nameEn.lowercase().contains(q) ||
                it.id.contains(q)
        }
    }

    fun findBrand(raw: String?): VehicleBrand? {
        if (raw.isNullOrBlank()) return null
        val q = raw.trim().lowercase()
        return brands.firstOrNull {
            it.id.equals(q, ignoreCase = true) ||
                it.nameEn.equals(q, ignoreCase = true) ||
                it.nameAr.equals(q, ignoreCase = true)
        }
    }

    fun modelsForBrand(brand: String?): List<String> = findBrand(brand)?.popularModels.orEmpty()

    const val MIN_VEHICLE_YEAR = 1970
    const val MAX_VEHICLE_YEAR = 2027
    const val MAX_VEHICLE_MILEAGE_KM = 2_000_000
    const val MAX_ENGINE_CC = 12_000

    fun isValidYear(year: Int?): Boolean = year == null || year in MIN_VEHICLE_YEAR..MAX_VEHICLE_YEAR
    fun isValidMileage(km: Int?): Boolean = km == null || km in 0..MAX_VEHICLE_MILEAGE_KM
    fun isValidEngineCc(cc: Int?): Boolean = cc == null || cc in 50..MAX_ENGINE_CC
}

data class VehicleFilterState(
    val subcategory: VehicleSubcategory? = null,
    val brand: String? = null,
    val modelQuery: String = "",
    val minYear: Int? = null,
    val maxYear: Int? = null,
    val minPriceEgp: Double? = null,
    val maxPriceEgp: Double? = null,
    val maxMileageKm: Int? = null,
    val transmission: VehicleTransmission? = null,
    val fuelType: VehicleFuelType? = null,
    val condition: ItemCondition? = null,
    val dealMode: ListingMode? = null,
    val governorateId: String? = null,
    val cityId: String? = null,
    val sortBy: VehicleSortOption = VehicleSortOption.NEWEST
) {
    fun matches(listing: Listing, userGovernorateId: String? = null): Boolean {
        if (listing.category != "cars") return false
        if (subcategory != null && listing.vehicleSubcategory != subcategory.name && listing.vehicleSubcategory != subcategory.id) return false
        if (!brand.isNullOrBlank()) {
            val b = listing.vehicleBrand.orEmpty()
            val matchBrand = b.equals(brand, ignoreCase = true) ||
                EgyptianVehicleCatalog.findBrand(brand)?.let {
                    b.equals(it.id, true) || b.equals(it.nameEn, true) || b.equals(it.nameAr, true)
                } == true
            if (!matchBrand) return false
        }
        if (modelQuery.isNotBlank()) {
            val q = modelQuery.trim().lowercase()
            val hay = listOfNotNull(listing.vehicleModel, listing.vehicleTrim, listing.title).joinToString(" ").lowercase()
            if (!hay.contains(q)) return false
        }
        if (minYear != null && (listing.vehicleYear ?: 0) < minYear) return false
        if (maxYear != null && (listing.vehicleYear ?: Int.MAX_VALUE) > maxYear) return false
        if (minPriceEgp != null && listing.approximateValueEgp < minPriceEgp) return false
        if (maxPriceEgp != null && listing.approximateValueEgp > maxPriceEgp) return false
        if (maxMileageKm != null && (listing.vehicleMileageKm ?: Int.MAX_VALUE) > maxMileageKm) return false
        if (transmission != null && listing.vehicleTransmission != transmission.name) return false
        if (fuelType != null && listing.vehicleFuelType != fuelType.name) return false
        if (condition != null && listing.condition != condition.name) return false
        if (dealMode != null && listing.mode != dealMode.name) return false
        if (!governorateId.isNullOrBlank() && listing.governorate != governorateId) return false
        if (!cityId.isNullOrBlank() && listing.cityId != cityId && !listing.district.equals(cityId, ignoreCase = true)) return false
        return true
    }

    fun applySort(items: List<Listing>, userGovernorateId: String?, userCityId: String?): List<Listing> = when (sortBy) {
        VehicleSortOption.NEWEST -> items.sortedByDescending { it.createdAt?.seconds ?: 0L }
        VehicleSortOption.LOWEST_PRICE -> items.sortedBy { it.approximateValueEgp }
        VehicleSortOption.HIGHEST_PRICE -> items.sortedByDescending { it.approximateValueEgp }
        VehicleSortOption.NEAREST -> items.sortedWith(
            compareByDescending<Listing> {
                when {
                    !userCityId.isNullOrBlank() && it.cityId == userCityId -> 3
                    !userGovernorateId.isNullOrBlank() && it.governorate == userGovernorateId -> 2
                    else -> 0
                }
            }.thenByDescending { it.createdAt?.seconds ?: 0L }
        )
    }
}

enum class VehicleSortOption(val labelAr: String, val labelEn: String) {
    NEWEST("الأحدث", "Newest"),
    LOWEST_PRICE("الأقل سعراً", "Lowest Price"),
    HIGHEST_PRICE("الأعلى سعراً", "Highest Price"),
    NEAREST("الأقرب لموقعك", "Nearest");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}
