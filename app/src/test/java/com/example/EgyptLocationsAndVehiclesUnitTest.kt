package com.example

import com.example.data.AntiFraudGuard
import com.example.data.AppRemoteConfig
import com.example.data.ApprovedCustomLocation
import com.example.data.EgyptLocations
import com.example.data.EgyptianVehicleCatalog
import com.example.data.ItemCondition
import com.example.data.Listing
import com.example.data.ListingMode
import com.example.data.SuperAdminPolicy
import com.example.data.VehicleFilterState
import com.example.data.VehicleFuelType
import com.example.data.VehicleSortOption
import com.example.data.VehicleSubcategory
import com.example.data.VehicleTransmission
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class EgyptLocationsAndVehiclesUnitTest {

    @Before
    fun loadEgyptLocationsAsset() {
        val candidates = listOf(
            File("src/main/assets/egypt_locations_v2.json"),
            File("app/src/main/assets/egypt_locations_v2.json")
        )
        val assetFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not find egypt_locations_v2.json in ${candidates.map { it.absolutePath }}")
        EgyptLocations.initializeFromJson(assetFile.readText(Charsets.UTF_8))
    }

    @Test
    fun egyptLocations_hasAll27GovernoratesAndNoDuplicateIds() {
        val govs = EgyptLocations.governorates
        assertEquals(27, govs.size)

        val govIds = govs.map { it.id }
        assertEquals("Duplicate governorate IDs detected", govIds.size, govIds.toSet().size)

        val cityIds = mutableListOf<String>()
        val areaIds = mutableListOf<String>()
        govs.forEach { g ->
            assertTrue("Governorate ${g.id} must have cities/markazes", g.cities.isNotEmpty())
            assertTrue("Governorate ${g.id} must have Arabic label", g.nameAr.isNotBlank())
            assertTrue("Governorate ${g.id} must have English label", g.nameEn.isNotBlank())
            g.cities.forEach { c ->
                cityIds.add(c.id)
                assertTrue("City ${c.id} must have areas/villages", c.areas.isNotEmpty())
                c.areas.forEach { a ->
                    areaIds.add(a.id)
                    assertTrue("Area ${a.id} must have Arabic label", a.nameAr.isNotBlank())
                    assertTrue("Area ${a.id} must have English label", a.nameEn.isNotBlank())
                }
            }
        }
        assertEquals("Duplicate city/markaz IDs detected", cityIds.size, cityIds.toSet().size)
        assertEquals("Duplicate area/village IDs detected", areaIds.size, areaIds.toSet().size)

        assertTrue("Expected >= 280 CAPMAS cities/markazes, got ${cityIds.size}", cityIds.size >= 280)
        assertTrue("Expected >= 1100 villages/neighborhoods/ezbas, got ${areaIds.size}", areaIds.size >= 1100)
    }

    @Test
    fun egyptLocations_fastIndexedSearchAndDynamicCloudCustomLocationMergeWork() {
        // 1. Verify pre-computed indexed search runs rapidly across 1,400+ places
        val queries = listOf("سقاره", "نجع حمادي", "كوم امبو", "اشمون", "دسوق", "ملوي", "طهطا", "العلمين", "شرم الشيخ", "سموحة")
        val startNs = System.nanoTime()
        queries.forEach { q ->
            val hits = EgyptLocations.search(q)
            assertTrue("Expected search results for '$q'", hits.isNotEmpty())
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue("Indexed search took too long: ${elapsedMs}ms", elapsedMs < 250L)

        // 2. Verify live cloud merge adds approved unlisted ezbas/nagas without breaking existing IDs
        val custom = listOf(
            ApprovedCustomLocation(
                id = "custom_test_ezba_1",
                governorateId = "giza",
                cityId = "giza_badrashein",
                areaNameAr = "عزبة النخل القبلية التجريبية",
                areaNameEn = "Ezbet El Nakhl Test",
                areaType = "EZBA"
            )
        )
        EgyptLocations.mergeApprovedCustomLocations(custom)
        assertTrue(EgyptLocations.isValidHierarchy("giza", "giza_badrashein", "custom_test_ezba_1"))
        val mergedHits = EgyptLocations.search("عزبة النخل القبلية التجريبية")
        assertTrue(mergedHits.any { it.area?.id == "custom_test_ezba_1" })
        // Existing legacy IDs remain completely intact
        assertTrue(EgyptLocations.isValidHierarchy("giza", "giza_badrashein", "giza_badrashein_saqqara"))
    }

    @Test
    fun egyptLocations_enforcesStrictParentChildHierarchy() {
        // Giza -> El Badrashein -> Saqqara is valid
        assertTrue(EgyptLocations.isValidHierarchy("giza", "giza_badrashein", "giza_badrashein_saqqara"))
        assertTrue(EgyptLocations.isValidHierarchy("giza", "giza_badrashein", null))
        assertTrue(EgyptLocations.isValidHierarchy("giza", null, null))

        // Cross-governorate mismatch MUST fail
        assertFalse(EgyptLocations.isValidHierarchy("giza", "cairo_nasr_city", null))
        assertFalse(EgyptLocations.isValidHierarchy("cairo", "giza_badrashein", "giza_badrashein_saqqara"))
        // Area without parent city MUST fail
        assertFalse(EgyptLocations.isValidHierarchy("giza", null, "giza_badrashein_saqqara"))
    }

    @Test
    fun egyptLocations_supportsArabicNormalizedAndEnglishSearch() {
        val saqqaraResults = EgyptLocations.search("سقاره") // normalized ة -> ه
        assertTrue(saqqaraResults.any { it.area?.id == "giza_badrashein_saqqara" })

        val badrasheinResults = EgyptLocations.search("البدرشين")
        assertTrue(badrasheinResults.any { it.city?.id == "giza_badrashein" })

        val fifthSettlement = EgyptLocations.search("التجمع الخامس")
        assertTrue(fifthSettlement.any { it.governorate.id == "cairo" })

        val englishSmouha = EgyptLocations.search("Smouha")
        assertTrue(englishSmouha.any { it.governorate.id == "alexandria" })
    }

    @Test
    fun egyptLocations_rejectsFakeAndDuplicateLocationProposals() {
        // Genuine unlisted ezba under Giza -> El Badrashein MUST pass
        val valid = EgyptLocations.validateNewAreaProposal("giza", "giza_badrashein", "عزبة أبو صير الجديدة")
        assertTrue(valid.valid)

        // Existing village (even with Arabic normalization variation ة -> ه) MUST be rejected as duplicate
        val duplicateStatic = EgyptLocations.validateNewAreaProposal("giza", "giza_badrashein", "سقاره")
        assertFalse(duplicateStatic.valid)

        // Fake / junk / digit-only / repeated-character inputs MUST be rejected
        assertFalse(EgyptLocations.validateNewAreaProposal("giza", "giza_badrashein", "تجربة").valid)
        assertFalse(EgyptLocations.validateNewAreaProposal("giza", "giza_badrashein", "test").valid)
        assertFalse(EgyptLocations.validateNewAreaProposal("giza", "giza_badrashein", "123456").valid)
        assertFalse(EgyptLocations.validateNewAreaProposal("giza", "giza_badrashein", "ااااااا").valid)

        // Mismatched governorate/city MUST be rejected
        assertFalse(EgyptLocations.validateNewAreaProposal("cairo", "giza_badrashein", "عزبة جديدة").valid)
    }

    @Test
    fun vehicleCatalog_andFilters_workAccurately() {
        assertTrue(EgyptianVehicleCatalog.brands.size >= 25)
        assertNotNull(EgyptianVehicleCatalog.findBrand("Toyota"))
        assertNotNull(EgyptianVehicleCatalog.findBrand("تويوتا"))
        assertTrue(EgyptianVehicleCatalog.isValidYear(2024))
        assertFalse(EgyptianVehicleCatalog.isValidYear(1950))
        assertTrue(EgyptianVehicleCatalog.isValidMileage(120_000))
        assertFalse(EgyptianVehicleCatalog.isValidMileage(-10))
        assertTrue(EgyptianVehicleCatalog.isValidEngineCc(1600))
        assertFalse(EgyptianVehicleCatalog.isValidEngineCc(25_000))

        val corolla = Listing(
            id = "car_1",
            category = "cars",
            title = "تويوتا كورولا 2021",
            condition = ItemCondition.LIKE_NEW.name,
            mode = ListingMode.BARTER_OR_PURCHASE.name,
            governorate = "cairo",
            cityId = "cairo_new_cairo",
            approximateValueEgp = 1_150_000.0,
            vehicleSubcategory = VehicleSubcategory.PASSENGER_CARS.name,
            vehicleBrand = "Toyota",
            vehicleModel = "Corolla",
            vehicleYear = 2021,
            vehicleMileageKm = 65_000,
            vehicleTransmission = VehicleTransmission.AUTOMATIC.name,
            vehicleFuelType = VehicleFuelType.PETROL.name,
            createdAt = Timestamp(1_700_000_100L, 0)
        )
        val elantra = Listing(
            id = "car_2",
            category = "cars",
            title = "هيونداي إلنترا 2019",
            condition = ItemCondition.GOOD.name,
            mode = ListingMode.PURCHASE_ONLY.name,
            governorate = "giza",
            cityId = "giza_sheikh_zayed",
            approximateValueEgp = 850_000.0,
            vehicleSubcategory = VehicleSubcategory.PASSENGER_CARS.name,
            vehicleBrand = "Hyundai",
            vehicleModel = "Elantra",
            vehicleYear = 2019,
            vehicleMileageKm = 110_000,
            vehicleTransmission = VehicleTransmission.AUTOMATIC.name,
            vehicleFuelType = VehicleFuelType.PETROL.name,
            createdAt = Timestamp(1_700_000_200L, 0)
        )
        val phone = Listing(id = "phone_1", category = "mobile_phones", title = "iPhone 15")

        val filter = VehicleFilterState(
            subcategory = VehicleSubcategory.PASSENGER_CARS,
            brand = "تويوتا",
            minYear = 2020,
            maxMileageKm = 80_000,
            transmission = VehicleTransmission.AUTOMATIC,
            fuelType = VehicleFuelType.PETROL,
            governorateId = "cairo"
        )
        assertTrue(filter.matches(corolla))
        assertFalse(filter.matches(elantra))
        assertFalse(filter.matches(phone))

        val sortedLowest = VehicleFilterState(sortBy = VehicleSortOption.LOWEST_PRICE)
            .applySort(listOf(corolla, elantra), userGovernorateId = "cairo", userCityId = null)
        assertEquals(listOf("car_2", "car_1"), sortedLowest.map { it.id })

        val sortedNearest = VehicleFilterState(sortBy = VehicleSortOption.NEAREST)
            .applySort(listOf(elantra, corolla), userGovernorateId = "cairo", userCityId = "cairo_new_cairo")
        assertEquals(listOf("car_1", "car_2"), sortedNearest.map { it.id })
    }

    @Test
    fun listingOfferRules_andLegalDisclaimer_behaveAsSpecified() {
        val barterNoCash = Listing(mode = ListingMode.BARTER_ONLY.name, allowPurchaseOffers = false)
        assertFalse(barterNoCash.canAcceptPurchaseOffers())

        val barterAllowCash = Listing(mode = ListingMode.BARTER_ONLY.name, allowPurchaseOffers = true)
        assertTrue(barterAllowCash.canAcceptPurchaseOffers())

        val donation = Listing(mode = ListingMode.FREE_DONATION.name, allowPurchaseOffers = true)
        assertFalse(donation.canAcceptPurchaseOffers())

        assertTrue(Listing(category = "cars").requiresLegalTransferDisclaimer())
        assertTrue(Listing(category = "real_estate").requiresLegalTransferDisclaimer())
        assertFalse(Listing(category = "books").requiresLegalTransferDisclaimer())
    }

    @Test
    fun superAdminPolicy_antiFraudGuard_andRemoteVersionGate_workCorrectly() {
        assertTrue(SuperAdminPolicy.isExclusiveSuperAdminEmail("mahmoudelbatal313@gmail.com", true))
        assertTrue(SuperAdminPolicy.isExclusiveSuperAdminEmail("  MAHMOUDELBATAL313@GMAIL.COM ", true))
        assertFalse(SuperAdminPolicy.isExclusiveSuperAdminEmail("mahmoudelbatal313@gmail.com", false))
        assertFalse(SuperAdminPolicy.isExclusiveSuperAdminEmail("other@gmail.com", true))

        val safeMsg = AntiFraudGuard.inspectText("ممكن نعاين السيارة في محطة بنزين شيل أوت التجمع الخامس؟")
        assertFalse(safeMsg.hasWarning)
        assertFalse(safeMsg.isBlocked)

        val fraudLinkMsg = AntiFraudGuard.inspectText("ادخل على الرابط ده https://bit.ly/fake وادفع تحويل عربون")
        assertTrue(fraudLinkMsg.hasSuspiciousLink)
        assertTrue(fraudLinkMsg.hasPaymentOrCardRisk)
        assertTrue(fraudLinkMsg.hasWarning)

        val prohibitedMsg = AntiFraudGuard.inspectText("سلاح للبيع بدون ترخيص")
        assertTrue(prohibitedMsg.isBlocked)

        val forceUpdateCfg = AppRemoteConfig(minSupportedVersionCode = 3, latestVersionCode = 4)
        assertTrue(forceUpdateCfg.requiresForceUpdate(2))
        assertFalse(forceUpdateCfg.hasOptionalUpdate(2))

        val optionalUpdateCfg = AppRemoteConfig(minSupportedVersionCode = 1, latestVersionCode = 3)
        assertFalse(optionalUpdateCfg.requiresForceUpdate(2))
        assertTrue(optionalUpdateCfg.hasOptionalUpdate(2))
    }
}
