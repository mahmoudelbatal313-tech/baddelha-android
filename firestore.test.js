const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";
const ADMIN_UID = "admin_uid_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);
const futureDate = () => new Date(Date.now() + 60000);

function validPublicProfile(uid, displayName) {
  const now = pastDate();
  return {
    userId: uid,
    displayName,
    governorate: "cairo",
    district: "مدينة نصر",
    verified: false,
    ratingAvg: 0,
    ratingCount: 0,
    completedTrades: 0,
    completedDonations: 0,
    preferredCategories: ["mobile_phones", "books"],
    publicVisible: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validPrivateUser(uid, email) {
  const now = pastDate();
  return {
    userId: uid,
    email,
    showLocationDistrict: true,
    allowPurchaseOffers: true,
    notificationsEnabled: true,
    blockedUserIds: [],
    language: "ar",
    accountStatus: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  };
}

function validListing(ownerId, overrides = {}) {
  const now = pastDate();
  return {
    ownerId,
    ownerName: "أحمد محمود",
    title: "هاتف سامسونج بحالة ممتازة",
    description: "هاتف مستعمل استخدام خفيف مع العلبة والشاحن الأصلي للتبديل أو عرض سعر.",
    category: "mobile_phones",
    condition: "LIKE_NEW",
    mode: "BARTER_OR_PURCHASE",
    governorate: "cairo",
    district: "المعادي",
    approximateValueEgp: 8500,
    wantedInExchange: "لابتوب أو تابلت",
    photoUrls: [],
    serviceListing: false,
    status: "ACTIVE",
    reservedByOfferId: "",
    reservedByUserId: "",
    moderationStatus: "APPROVED",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validOffer(listingId, listingOwnerId, senderId, overrides = {}) {
  const now = pastDate();
  return {
    listingId,
    listingTitle: "هاتف سامسونج بحالة ممتازة",
    listingOwnerId,
    listingOwnerName: "أحمد محمود",
    senderId,
    senderName: "سارة علي",
    offerType: "BARTER",
    offeredListingIds: ["bob_item_1"],
    offeredItemsSummary: "تابلت لينوفو + سماعة بلوتوث",
    proposedPriceEgp: 0,
    message: "أرغب في التبديل، الجهاز بحالة ممتازة.",
    status: "PENDING",
    participantIds: [listingOwnerId, senderId],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("1. Unauthenticated access is denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("listings").where("moderationStatus", "==", "APPROVED").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("offers").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("chats").where("participantIds", "array-contains", ALICE_UID).get());
});

test("2. PII isolation: Private user docs are strictly owner-only; shadow updates blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validPrivateUser(ALICE_UID, "alice@example.com")));
  await assertSucceeds(aliceDb.collection("public_profiles").doc(ALICE_UID).set(validPublicProfile(ALICE_UID, "أحمد")));

  // Bob CANNOT read or update Alice's private PII doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ phone: "01000000000", updatedAt: pastDate(1000) }));

  // Bob CAN read Alice's non-PII public profile
  await assertSucceeds(bobDb.collection("public_profiles").doc(ALICE_UID).get());

  // Shadow Update Test: Alice cannot self-verify or add ghost fields
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      verified: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("3. Listing creation enforces feature flags, donation zero-value, and rejects @DocumentId id key", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid barter/purchase listing succeeds
  await assertSucceeds(aliceDb.collection("listings").doc("listing_1").set(validListing(ALICE_UID)));

  // Cars category is now enabled by default and accepts full structured vehicle fields
  await assertSucceeds(
    aliceDb.collection("listings").doc("listing_car").set(
      validListing(ALICE_UID, {
        category: "cars",
        title: "تويوتا كورولا 2021 أوتوماتيك فابريكا بالكامل",
        approximateValueEgp: 1150000,
        vehicleSubcategory: "PASSENGER_CARS",
        vehicleBrand: "Toyota",
        vehicleModel: "Corolla",
        vehicleYear: 2021,
        vehicleMileageKm: 65000,
        vehicleTransmission: "AUTOMATIC",
        vehicleFuelType: "PETROL",
        vehicleEngineCc: 1600,
        vehiclePaintCondition: "FACTORY_ORIGINAL",
        vehicleLicenseStatus: "VALID_PERSONAL",
        swapTargetType: "ANY_CAR",
      })
    )
  );
  // Invalid vehicle year (< 1970) MUST FAIL
  await assertFails(
    aliceDb.collection("listings").doc("listing_car_bad_year").set(
      validListing(ALICE_UID, {
        category: "cars",
        vehicleYear: 1940,
      })
    )
  );

  // Real estate category is now active and supports Sale, Rent, and Exchange with property specs
  await assertSucceeds(
    aliceDb.collection("listings").doc("listing_apt_sale").set(
      validListing(ALICE_UID, {
        category: "real_estate",
        title: "شقة 140م سوبر لوكس بالتجمع الخامس للتبديل أو البيع",
        approximateValueEgp: 4500000,
        realEstateDealType: "SALE",
        propertyType: "APARTMENT",
        areaSqm: 140,
        roomsCount: 3,
        bathroomsCount: 2,
        floorNumber: 4,
        finishingType: "SUPER_LUX",
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("listing_apt_rent").set(
      validListing(ALICE_UID, {
        category: "real_estate",
        title: "شقة مفروشة للإيجار الشهري أو تبادل سكن بالإسكندرية",
        approximateValueEgp: 12000,
        realEstateDealType: "RENT_MONTHLY",
        propertyType: "APARTMENT",
        areaSqm: 110,
        roomsCount: 2,
        bathroomsCount: 1,
        floorNumber: 0,
        finishingType: "FURNISHED",
      })
    )
  );
  // Invalid real estate enum or out-of-range area must fail
  await assertFails(
    aliceDb.collection("listings").doc("listing_apt_bad_deal").set(
      validListing(ALICE_UID, { category: "real_estate", realEstateDealType: "INVALID_DEAL" })
    )
  );
  await assertFails(
    aliceDb.collection("listings").doc("listing_apt_bad_area").set(
      validListing(ALICE_UID, { category: "real_estate", areaSqm: 0 })
    )
  );

  // Donation listing with non-zero approximate value fails; 0 succeeds
  await assertFails(
    aliceDb.collection("listings").doc("donation_bad").set(
      validListing(ALICE_UID, { mode: "FREE_DONATION", approximateValueEgp: 500 })
    )
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("donation_1").set(
      validListing(ALICE_UID, { mode: "FREE_DONATION", approximateValueEgp: 0, title: "كتب دراسية مجانية للطلبة" })
    )
  );

  // Reject extra @DocumentId 'id' key and future timestamps
  await assertFails(
    aliceDb.collection("listings").doc("listing_bad_id").set({ ...validListing(ALICE_UID), id: "listing_bad_id" })
  );
  await assertFails(
    aliceDb.collection("listings").doc("listing_future").set(validListing(ALICE_UID, { createdAt: futureDate() }))
  );
});

test("4. Strict mode enforcement: Donation listings NEVER accept purchase or barter offers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("listings").doc("donation_1").set(
      validListing(ALICE_UID, { mode: "FREE_DONATION", approximateValueEgp: 0 })
    )
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("barter_only_1").set(
      validListing(ALICE_UID, { mode: "BARTER_ONLY" })
    )
  );

  // Financial offer on donation listing MUST FAIL
  await assertFails(
    bobDb.collection("offers").doc("offer_bad_cash").set(
      validOffer("donation_1", ALICE_UID, BOB_UID, {
        offerType: "PURCHASE",
        offeredListingIds: [],
        offeredItemsSummary: "",
        proposedPriceEgp: 300,
      })
    )
  );

  // Barter offer on donation listing MUST FAIL
  await assertFails(
    bobDb.collection("offers").doc("offer_bad_barter").set(
      validOffer("donation_1", ALICE_UID, BOB_UID, {
        offerType: "BARTER",
        offeredListingIds: ["item_x"],
        proposedPriceEgp: 0,
      })
    )
  );

  // Valid donation request on donation listing SUCCEEDS
  await assertSucceeds(
    bobDb.collection("offers").doc("offer_good_donation").set(
      validOffer("donation_1", ALICE_UID, BOB_UID, {
        offerType: "DONATION_REQUEST",
        offeredListingIds: [],
        offeredItemsSummary: "",
        proposedPriceEgp: 0,
        message: "محتاج الكتب لأخي في الثانوية العامة، جزاكم الله خيراً",
      })
    )
  );

  // Purchase offer on BARTER_ONLY listing without allowPurchaseOffers MUST FAIL
  await assertFails(
    bobDb.collection("offers").doc("offer_cash_on_barter").set(
      validOffer("barter_only_1", ALICE_UID, BOB_UID, {
        offerType: "PURCHASE",
        offeredListingIds: [],
        offeredItemsSummary: "",
        proposedPriceEgp: 5000,
      })
    )
  );

  // Purchase offer on BARTER_ONLY listing WITH allowPurchaseOffers: true MUST SUCCEED
  await assertSucceeds(
    aliceDb.collection("listings").doc("barter_opt_cash_1").set(
      validListing(ALICE_UID, { mode: "BARTER_ONLY", allowPurchaseOffers: true })
    )
  );
  await assertSucceeds(
    bobDb.collection("offers").doc("offer_opt_cash_on_barter").set(
      validOffer("barter_opt_cash_1", ALICE_UID, BOB_UID, {
        offerType: "PURCHASE",
        offeredListingIds: [],
        offeredItemsSummary: "",
        proposedPriceEgp: 7200,
      })
    )
  );

  // Purchase offer on FREE_DONATION ALWAYS FAILS even if allowPurchaseOffers is true
  await assertSucceeds(
    aliceDb.collection("listings").doc("donation_guard_1").set(
      validListing(ALICE_UID, { mode: "FREE_DONATION", approximateValueEgp: 0, allowPurchaseOffers: true })
    )
  );
  await assertFails(
    bobDb.collection("offers").doc("offer_cash_on_donation_guard").set(
      validOffer("donation_guard_1", ALICE_UID, BOB_UID, {
        offerType: "PURCHASE",
        offeredListingIds: [],
        offeredItemsSummary: "",
        proposedPriceEgp: 200,
      })
    )
  );

  // Owner cannot submit offer on own listing
  await assertFails(
    aliceDb.collection("offers").doc("self_offer").set(
      validOffer("barter_only_1", ALICE_UID, ALICE_UID)
    )
  );
});

test("5. Double-reservation prevention & terminal COMPLETED state lock (Two competing accounts)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(aliceDb.collection("listings").doc("phone_1").set(validListing(ALICE_UID)));

  // Simultaneous offers from Bob (Barter) and Charlie (Purchase offer)
  await assertSucceeds(bobDb.collection("offers").doc("offer_bob").set(validOffer("phone_1", ALICE_UID, BOB_UID)));
  await assertSucceeds(
    charlieDb.collection("offers").doc("offer_charlie").set(
      validOffer("phone_1", ALICE_UID, CHARLIE_UID, {
        offerType: "PURCHASE",
        offeredListingIds: [],
        offeredItemsSummary: "",
        proposedPriceEgp: 7800,
        senderName: "كريم حسن",
      })
    )
  );

  // Alice atomically reserves phone_1 for Bob
  await assertSucceeds(
    aliceDb.collection("listings").doc("phone_1").update({
      status: "RESERVED",
      reservedByOfferId: "offer_bob",
      reservedByUserId: BOB_UID,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("offers").doc("offer_bob").update({
      status: "ACCEPTED",
      updatedAt: pastDate(2000),
    })
  );

  // Double reservation attempt for Charlie while RESERVED MUST FAIL!
  await assertFails(
    aliceDb.collection("listings").doc("phone_1").update({
      status: "RESERVED",
      reservedByOfferId: "offer_charlie",
      reservedByUserId: CHARLIE_UID,
      updatedAt: pastDate(1000),
    })
  );

  // New offers on RESERVED listing MUST FAIL!
  await assertFails(
    charlieDb.collection("offers").doc("offer_late").set(
      validOffer("phone_1", ALICE_UID, CHARLIE_UID, {
        offerType: "PURCHASE",
        offeredListingIds: [],
        offeredItemsSummary: "",
        proposedPriceEgp: 9000,
      })
    )
  );

  // Alice confirms handover -> terminal COMPLETED state
  await assertSucceeds(
    aliceDb.collection("listings").doc("phone_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("offers").doc("offer_bob").update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );

  // Terminal lock: Alice cannot edit or reopen COMPLETED listing
  await assertFails(
    aliceDb.collection("listings").doc("phone_1").update({
      status: "ACTIVE",
      reservedByOfferId: "",
      reservedByUserId: "",
      updatedAt: pastDate(100),
    })
  );

  // Bob can now leave a verified review on COMPLETED offer using deterministic ID (${offerId}_${reviewerUid})
  await assertSucceeds(
    bobDb.collection("reviews").doc(`offer_bob_${BOB_UID}`).set({
      offerId: "offer_bob",
      listingId: "phone_1",
      reviewerId: BOB_UID,
      reviewerName: "سارة علي",
      revieweeId: ALICE_UID,
      rating: 5,
      comment: "تعامل راقي وسريع، أنصح بالتعامل معه.",
      publicVisible: true,
      createdAt: pastDate(100),
    })
  );

  // Duplicate / arbitrary review ID MUST FAIL (enforces 1 review per offer per participant)
  await assertFails(
    bobDb.collection("reviews").doc("rev_dup_arbitrary").set({
      offerId: "offer_bob",
      listingId: "phone_1",
      reviewerId: BOB_UID,
      reviewerName: "سارة علي",
      revieweeId: ALICE_UID,
      rating: 5,
      comment: "Duplicate review attempt",
      publicVisible: true,
      createdAt: pastDate(50),
    })
  );

  // Charlie (non-participant) cannot review Alice for Bob's offer
  await assertFails(
    charlieDb.collection("reviews").doc(`offer_bob_${CHARLIE_UID}`).set({
      offerId: "offer_bob",
      listingId: "phone_1",
      reviewerId: CHARLIE_UID,
      reviewerName: "كريم",
      revieweeId: ALICE_UID,
      rating: 1,
      comment: "Fake review",
      publicVisible: true,
      createdAt: pastDate(100),
    })
  );
});

test("6. Participant-only chat & offers isolation; client queries align with rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").set({
      participantIds: [ALICE_UID, BOB_UID],
      ownerId: ALICE_UID,
      ownerName: "أحمد",
      buyerId: BOB_UID,
      buyerName: "سارة",
      listingId: "phone_1",
      listingTitle: "هاتف سامسونج",
      lastMessage: "أهلاً بك، متى يناسبك المعاينة؟",
      lastSenderId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").set({
      senderId: BOB_UID,
      senderName: "سارة",
      text: "غداً الساعة 5 مساءً في سيتي ستارز",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: pastDate(1000),
    })
  );

  // Filtered Kotlin queries succeed for participants
  await assertSucceeds(aliceDb.collection("chats").where("participantIds", "array-contains", ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").collection("messages").where("participantIds", "array-contains", ALICE_UID).get()
  );

  // Unfiltered queries MUST FAIL
  await assertFails(aliceDb.collection("chats").get());
  await assertFails(aliceDb.collection("offers").get());

  // Charlie CANNOT read or send messages in Alice & Bob's chat
  await assertFails(charlieDb.collection("chats").doc("chat_ab").get());
  await assertFails(
    charlieDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_hack").set({
      senderId: CHARLIE_UID,
      senderName: "كريم",
      text: "Intruder",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: pastDate(500),
    })
  );
});

test("7. Admin RBAC & Email Spoofing Test (unverified admin email rejected)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: false,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      reporterName: "أحمد",
      targetType: "LISTING",
      targetId: "listing_1",
      reason: "SCAM",
      details: "إعلان مشبوه يطلب تحويل مالي مسبق",
      status: "OPEN",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Unverified spoofed admin MUST FAIL
  await assertFails(
    spoofedAdminDb.collection("app_config").doc("feature_flags").set({
      carsEnabled: true,
      realEstateEnabled: false,
      multiPartyExchangeEnabled: false,
      aiAssistantEnabled: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    spoofedAdminDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      adminNote: "Spoofed",
      updatedAt: pastDate(1000),
    })
  );

  // Verified admin SUCCEEDS
  await assertSucceeds(
    verifiedAdminDb.collection("app_config").doc("feature_flags").set({
      carsEnabled: false,
      realEstateEnabled: false,
      multiPartyExchangeEnabled: false,
      aiAssistantEnabled: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      adminNote: "تمت مراجعة الإعلان وحذفه",
      updatedAt: pastDate(1000),
    })
  );
});

test("8. User-scoped subcollections (favorites, wishlist, notifications) work for owner & block others", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("listing_1").set({
      listingId: "listing_1",
      listingTitle: "هاتف سامسونج",
      listingMode: "BARTER_OR_PURCHASE",
      governorate: "cairo",
      createdAt: pastDate(),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("wish_1").set({
      title: "دراجة هوائية",
      category: "sports",
      governorate: "cairo",
      estimatedBudgetEgp: 4000,
      wantsDonation: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").get());

  // Bob sends notification to Alice (read=false), Alice marks read=true
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      type: "OFFER_RECEIVED",
      titleAr: "عرض تبادل جديد",
      titleEn: "New Barter Offer",
      bodyAr: "قدمت سارة عرض تبديل جديد على إعلانك",
      bodyEn: "Sara sent a barter offer on your listing",
      refId: "offer_bob",
      read: false,
      createdAt: pastDate(),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({ read: true })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
});

test("9. otp_challenges, account_recovery_requests, and rate_limits are 100% server-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("otp_challenges").doc("otp_1").set({
      challengeId: "otp_1",
      uid: ALICE_UID,
      email: "alice@example.com",
      purpose: "email_verification",
      otpHmac: "deadbeef",
      status: "ACTIVE",
      attemptsUsed: 0,
      maxAttempts: 5,
    });
    await ctx.firestore().collection("account_recovery_requests").doc("rec_1").set({
      uid: ALICE_UID,
      status: "PENDING_REVIEW",
    });
  });

  // Neither regular users nor admins can read/write otp_challenges or account_recovery_requests from clients
  await assertFails(aliceDb.collection("otp_challenges").doc("otp_1").get());
  await assertFails(aliceDb.collection("otp_challenges").doc("otp_2").set({ uid: ALICE_UID, otpHmac: "fake" }));
  await assertFails(verifiedAdminDb.collection("otp_challenges").doc("otp_1").get());
  await assertFails(aliceDb.collection("account_recovery_requests").doc("rec_1").get());
  await assertFails(aliceDb.collection("account_recovery_requests").doc("rec_2").set({ uid: ALICE_UID }));
  await assertFails(aliceDb.collection("rate_limits").doc("bucket_1").set({ count: 0 }));
});

test("10. users_private blocks self-verification, admin spoofing, and cross-user PII reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  const validUnverifiedPrivate = {
    userId: ALICE_UID,
    fullName: "أحمد محمود علي",
    email: "alice@example.com",
    phoneE164: "+201012345678",
    emailVerified: false,
    phoneVerified: false,
    termsAcceptedAt: now,
    ageConfirmed18Plus: true,
    trustLevel: "UNVERIFIED",
    adminMfaRequired: false,
    isAdmin: false,
    linkedProviders: ["password"],
    accountStatus: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  };

  // Alice cannot create users_private with forged emailVerified=true or phoneVerified=true or isAdmin=true
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).set({ ...validUnverifiedPrivate, emailVerified: true })
  );
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).set({ ...validUnverifiedPrivate, phoneVerified: true })
  );
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).set({ ...validUnverifiedPrivate, isAdmin: true })
  );
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).set({ ...validUnverifiedPrivate, trustLevel: "VERIFIED" })
  );

  // Valid unverified initialization succeeds
  await assertSucceeds(aliceDb.collection("users_private").doc(ALICE_UID).set(validUnverifiedPrivate));

  // Owner can read own record; Bob CANNOT read Alice's users_private
  await assertSucceeds(aliceDb.collection("users_private").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users_private").doc(ALICE_UID).get());

  // Alice CANNOT directly update users_private (only trusted backend Admin SDK marks verified)
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).update({ emailVerified: true, updatedAt: pastDate(500) })
  );
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).update({ phoneVerified: true, updatedAt: pastDate(500) })
  );
});

test("11. Email OTP gate: verified email + stored contact permits listing without verified phone", async () => {
  const email = "alice@example.com";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {email, email_verified:false}).firestore();
  const verifiedDb = testEnv.authenticatedContext(ALICE_UID, {email, email_verified:true}).firestore();
  const now = pastDate();
  const ref = db => db.collection("users_private").doc(ALICE_UID);
  await assertSucceeds(ref(aliceDb).set({userId:ALICE_UID,fullName:"Alice Test",email,phoneE164:"+201012345678",emailVerified:false,phoneVerified:false,termsAcceptedAt:now,ageConfirmed18Plus:true,trustLevel:"UNVERIFIED",adminMfaRequired:false,isAdmin:false,linkedProviders:["password"],accountStatus:"ACTIVE",createdAt:now,updatedAt:now}));
  await assertFails(aliceDb.collection("listings").doc("unverified_item").set(validListing(ALICE_UID)));
  await testEnv.withSecurityRulesDisabled(async ctx=>ref(ctx.firestore()).update({emailVerified:true,trustLevel:"VERIFIED"}));
  await assertFails(aliceDb.collection("listings").doc("stale_token").set(validListing(ALICE_UID)));
  await assertSucceeds(verifiedDb.collection("listings").doc("verified_item").set(validListing(ALICE_UID)));
  await testEnv.withSecurityRulesDisabled(async ctx=>ref(ctx.firestore()).update({phoneE164:""}));
  await assertFails(verifiedDb.collection("listings").doc("no_contact").set(validListing(ALICE_UID)));
});

test("12. security_settings, trusted_devices, session_registry, security_events & immutable security_audit_logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
  }).firestore();
  const now = pastDate();

  // Seed server-written security_events, session_registry, and security_audit_logs
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("security_events").doc("ev_1").set({
      userId: ALICE_UID,
      eventType: "NEW_DEVICE_LOGIN",
      titleAr: "تسجيل دخول من جهاز جديد",
      titleEn: "New device login",
      detailsAr: "Samsung Galaxy",
      detailsEn: "Samsung Galaxy",
      severity: "WARNING",
      createdAt: now,
    });
    await db.collection("session_registry").doc("sess_1").set({
      userId: ALICE_UID,
      deviceId: "dev_uuid_1234",
      deviceName: "Pixel 9",
      status: "ACTIVE",
      sessionVersion: 1,
      createdAt: now,
      lastActiveAt: now,
    });
    await db.collection("security_audit_logs").doc("audit_1").set({
      userId: ALICE_UID,
      eventType: "EMAIL_VERIFIED",
      severity: "INFO",
      createdAt: now,
    });
  });

  // security_settings: Alice can toggle safe prefs, CANNOT tamper with mfaEnrolled/sessionVersion
  await assertSucceeds(
    aliceDb.collection("security_settings").doc(ALICE_UID).set({
      userId: ALICE_UID,
      biometricEnabledOnAnyDevice: false,
      mfaEnrolled: false,
      mfaMethods: [],
      mfaRequired: false,
      newDeviceAlerts: true,
      loginNotifications: true,
      sessionVersion: 1,
      failedLoginAttempts: 0,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("security_settings").doc(ALICE_UID).update({
      newDeviceAlerts: false,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("security_settings").doc(ALICE_UID).update({
      mfaEnrolled: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("security_settings").doc(ALICE_UID).update({
      sessionVersion: 99,
      updatedAt: pastDate(500),
    })
  );

  // security_events & session_registry: Owner reads own, Bob denied, clients CANNOT write/delete
  await assertSucceeds(aliceDb.collection("security_events").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("security_events").doc("ev_1").get());
  await assertFails(aliceDb.collection("security_events").doc("ev_1").delete());
  await assertFails(aliceDb.collection("security_events").doc("ev_fake").set({ userId: ALICE_UID, eventType: "FAKE" }));

  await assertSucceeds(aliceDb.collection("session_registry").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("session_registry").doc("sess_1").get());
  await assertFails(aliceDb.collection("session_registry").doc("sess_1").update({ status: "ACTIVE" }));

  // security_audit_logs: Immutable to ordinary users (cannot read or write); admin can read ONLY, never mutate
  await assertFails(aliceDb.collection("security_audit_logs").doc("audit_1").get());
  await assertFails(aliceDb.collection("security_audit_logs").doc("audit_1").delete());
  await assertSucceeds(verifiedAdminDb.collection("security_audit_logs").doc("audit_1").get());
  await assertFails(verifiedAdminDb.collection("security_audit_logs").doc("audit_1").delete());
});

test("13. fcmToken update on users/{uid} & long avatarUrl on public_profiles/{uid}", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validPrivateUser(ALICE_UID, "alice@example.com")));
  await assertSucceeds(aliceDb.collection("public_profiles").doc(ALICE_UID).set(validPublicProfile(ALICE_UID, "أحمد")));

  // Valid fcmToken update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "fcm_token_example_1234567890",
      updatedAt: pastDate(500),
    })
  );

  // Oversized fcmToken (>512 chars) MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "x".repeat(520),
      updatedAt: pastDate(400),
    })
  );

  // Storage download URL (~1200 chars) on public_profiles.avatarUrl succeeds, >2048 fails
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      avatarUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/avatars%2Falice.jpg?alt=media&token=" + "a".repeat(500),
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      avatarUrl: "https://example.com/" + "a".repeat(2100),
      updatedAt: pastDate(200),
    })
  );
});

test("14. Dynamic feature flags & app_config/settings toggle cars category + showDistrict privacy flag", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();

  // Cars is enabled by default when no disabling flag exists
  await assertSucceeds(
    aliceDb.collection("listings").doc("car_default_allowed").set(
      validListing(ALICE_UID, {
        category: "cars",
        showDistrict: false,
        title: "سيارة مستعملة بحالة جيدة للتبديل",
      })
    )
  );

  // Super Admin disables carsEnabled via feature_flags -> new car listings are immediately blocked
  await assertSucceeds(
    verifiedAdminDb.collection("app_config").doc("feature_flags").set({
      carsEnabled: false,
      realEstateEnabled: true,
      multiPartyExchangeEnabled: false,
      aiAssistantEnabled: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("listings").doc("car_blocked_by_flag").set(validListing(ALICE_UID, { category: "cars" }))
  );

  // Super Admin re-enables carsEnabled -> car listings succeed again
  await assertSucceeds(
    verifiedAdminDb.collection("app_config").doc("feature_flags").set({
      carsEnabled: true,
      realEstateEnabled: true,
      multiPartyExchangeEnabled: false,
      aiAssistantEnabled: true,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("car_allowed").set(
      validListing(ALICE_UID, {
        category: "cars",
        showDistrict: false,
        title: "سيارة هيونداي إلنترا للتبديل أو البيع",
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("listings").doc("apt_allowed_active").set(
      validListing(ALICE_UID, {
        category: "real_estate",
        showDistrict: false,
        realEstateDealType: "EXCHANGE_ONLY",
        propertyType: "VILLA",
        areaSqm: 320,
      })
    )
  );
  await assertFails(
    aliceDb.collection("listings").doc("unknown_cat_blocked").set(
      validListing(ALICE_UID, { category: "unknown_category" })
    )
  );
});

test("15. Dual-handover confirmation: receiver PIN confirmation completes offer & reserved listing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(aliceDb.collection("listings").doc("watch_1").set(validListing(ALICE_UID)));
  await assertSucceeds(bobDb.collection("offers").doc("offer_watch").set(validOffer("watch_1", ALICE_UID, BOB_UID)));

  // Alice accepts offer with 4-digit handoverCode and reserves listing for Bob
  await assertSucceeds(
    aliceDb.collection("listings").doc("watch_1").update({
      status: "RESERVED",
      reservedByOfferId: "offer_watch",
      reservedByUserId: BOB_UID,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("offers").doc("offer_watch").update({
      status: "ACCEPTED",
      handoverCode: "4829",
      ownerConfirmedHandover: false,
      senderConfirmedHandover: false,
      updatedAt: pastDate(2000),
    })
  );

  // Non-participant Charlie CANNOT complete the reserved listing or offer
  await assertFails(
    charlieDb.collection("listings").doc("watch_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    charlieDb.collection("offers").doc("offer_watch").update({
      status: "COMPLETED",
      senderConfirmedHandover: true,
      updatedAt: pastDate(1000),
    })
  );

  // Reserved receiver Bob confirms handover via PIN -> completes offer & listing
  await assertSucceeds(
    bobDb.collection("offers").doc("offer_watch").update({
      status: "COMPLETED",
      senderConfirmedHandover: true,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("listings").doc("watch_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );
});

test("16. Chat photo (IMAGE) and meetup (MEETUP) messages validated for participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_media").set({
      participantIds: [ALICE_UID, BOB_UID],
      ownerId: ALICE_UID,
      ownerName: "أحمد",
      buyerId: BOB_UID,
      buyerName: "سارة",
      listingId: "phone_1",
      listingTitle: "هاتف سامسونج",
      lastMessage: "أهلاً",
      lastSenderId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid IMAGE message with imageUrl succeeds
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_media").collection("messages").doc("msg_img").set({
      senderId: ALICE_UID,
      senderName: "أحمد",
      text: "📷 صورة",
      imageUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/chats%2Fchat_media%2Fphoto.jpg?alt=media",
      messageType: "IMAGE",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: pastDate(1000),
    })
  );

  // Valid MEETUP proposal message succeeds
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_media").collection("messages").doc("msg_meetup").set({
      senderId: BOB_UID,
      senderName: "سارة",
      text: "📍 اقتراح مقابلة آمنة: مول سيتي ستارز - غداً 5 مساءً",
      messageType: "MEETUP",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: pastDate(500),
    })
  );

  // Invalid messageType MUST FAIL
  await assertFails(
    bobDb.collection("chats").doc("chat_media").collection("messages").doc("msg_bad_type").set({
      senderId: BOB_UID,
      senderName: "سارة",
      text: "Bad type",
      messageType: "EXECUTABLE",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: pastDate(200),
    })
  );
});

test("17. Chat read receipts: participant can update lastReadBy without altering message; outsider denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_read").set({
      participantIds: [ALICE_UID, BOB_UID],
      ownerId: ALICE_UID,
      ownerName: "أحمد",
      buyerId: BOB_UID,
      buyerName: "سارة",
      listingId: "phone_1",
      listingTitle: "هاتف سامسونج",
      lastMessage: "هل الجهاز متاح؟",
      lastSenderId: ALICE_UID,
      lastReadBy: { [ALICE_UID]: now },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob (recipient) marks chat read via lastReadBy update only -> SUCCEEDS
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_read").update({
      [`lastReadBy.${BOB_UID}`]: pastDate(1000),
    })
  );

  // Bob CANNOT spoof lastMessage while keeping lastSenderId as Alice
  await assertFails(
    bobDb.collection("chats").doc("chat_read").update({
      lastMessage: "Tampered message",
      [`lastReadBy.${BOB_UID}`]: pastDate(500),
    })
  );

  // Non-participant Charlie CANNOT update lastReadBy
  await assertFails(
    charlieDb.collection("chats").doc("chat_read").update({
      [`lastReadBy.${CHARLIE_UID}`]: pastDate(500),
    })
  );
});

test("18. Saved Search Alerts (saved_searches) are owner-only and require non-empty filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid saved search succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_searches").doc("alert_1").set({
      query: "آيفون",
      category: "mobile_phones",
      governorate: "cairo",
      mode: "BARTER_OR_PURCHASE",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_searches").get());

  // Empty query + category + governorate MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_searches").doc("alert_empty").set({
      query: "",
      category: "",
      governorate: "",
      createdAt: pastDate(500),
    })
  );

  // Cross-user read/write by Bob MUST FAIL
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_searches").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_searches").doc("alert_hack").set({
      query: "لابتوب",
      category: "computers",
      governorate: "giza",
      createdAt: pastDate(500),
    })
  );

  // Owner can delete own alert
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_searches").doc("alert_1").delete());
});

test("19. Listing ownerName update on ACTIVE listing succeeds for profile display-name sync", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("listings").doc("sync_item").set(validListing(ALICE_UID)));

  // Owner updates ownerName on ACTIVE listing -> SUCCEEDS
  await assertSucceeds(
    aliceDb.collection("listings").doc("sync_item").update({
      ownerName: "أحمد محمود المحدث",
      updatedAt: pastDate(1000),
    })
  );

  // Another user CANNOT update Alice's listing ownerName
  await assertFails(
    bobDb.collection("listings").doc("sync_item").update({
      ownerName: "Bob Hijack",
      updatedAt: pastDate(500),
    })
  );
});

test("20. Reviews enforce COMPLETED offer participant binding and block cross-user fake review injection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(2000);

  // Seed a COMPLETED offer between Alice (owner) and Bob (sender) for listing "completed_item"
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("offers").doc("offer_completed_1").set({
      listingId: "completed_item",
      listingTitle: "كاميرا سوني",
      listingOwnerId: ALICE_UID,
      listingOwnerName: "أحمد",
      senderId: BOB_UID,
      senderName: "سارة",
      participantIds: [ALICE_UID, BOB_UID],
      type: "BARTER",
      status: "COMPLETED",
      createdAt: now,
      updatedAt: now,
    });
    await ctx.firestore().collection("offers").doc("offer_pending_1").set({
      listingId: "pending_item",
      listingTitle: "سماعة",
      listingOwnerId: ALICE_UID,
      listingOwnerName: "أحمد",
      senderId: BOB_UID,
      senderName: "سارة",
      participantIds: [ALICE_UID, BOB_UID],
      type: "BARTER",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    });
  });

  // 1. Bob CANNOT inject a review targeting unrelated user Charlie using his completed offer with Alice
  await assertFails(
    bobDb.collection("reviews").doc(`offer_completed_1_${BOB_UID}`).set({
      offerId: "offer_completed_1",
      listingId: "completed_item",
      reviewerId: BOB_UID,
      reviewerName: "سارة",
      revieweeId: CHARLIE_UID,
      rating: 1,
      comment: "Fake negative review against innocent user",
      publicVisible: true,
      createdAt: pastDate(500),
    })
  );

  // 2. Bob CANNOT inject a review with a mismatched listingId
  await assertFails(
    bobDb.collection("reviews").doc(`offer_completed_1_${BOB_UID}`).set({
      offerId: "offer_completed_1",
      listingId: "other_listing_id",
      reviewerId: BOB_UID,
      reviewerName: "سارة",
      revieweeId: ALICE_UID,
      rating: 5,
      comment: "Mismatched listing",
      publicVisible: true,
      createdAt: pastDate(500),
    })
  );

  // 3. Outsider Charlie CANNOT submit a review against Alice using Alice & Bob's completed offer
  await assertFails(
    charlieDb.collection("reviews").doc(`offer_completed_1_${CHARLIE_UID}`).set({
      offerId: "offer_completed_1",
      listingId: "completed_item",
      reviewerId: CHARLIE_UID,
      reviewerName: "كريم",
      revieweeId: ALICE_UID,
      rating: 1,
      comment: "Outsider fake review",
      publicVisible: true,
      createdAt: pastDate(500),
    })
  );

  // 4. Bob CANNOT review Alice for a PENDING (uncompleted) offer
  await assertFails(
    bobDb.collection("reviews").doc(`offer_pending_1_${BOB_UID}`).set({
      offerId: "offer_pending_1",
      listingId: "pending_item",
      reviewerId: BOB_UID,
      reviewerName: "سارة",
      revieweeId: ALICE_UID,
      rating: 5,
      comment: "Too early",
      publicVisible: true,
      createdAt: pastDate(500),
    })
  );

  // 5. Legitimate review by Bob for Alice on the COMPLETED offer with matching listingId SUCCEEDS
  await assertSucceeds(
    bobDb.collection("reviews").doc(`offer_completed_1_${BOB_UID}`).set({
      offerId: "offer_completed_1",
      listingId: "completed_item",
      reviewerId: BOB_UID,
      reviewerName: "سارة",
      revieweeId: ALICE_UID,
      rating: 5,
      comment: "تعامل ممتاز وسريع",
      publicVisible: true,
      createdAt: pastDate(500),
    })
  );
});

test("17. Pass 2 regression: get() on non-existent chat/listing succeeds cleanly while existing unauthorized reads remain denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email_verified: true }).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID, { email_verified: true }).firestore();

  // Simulates BaddelhaRepository.ensureChatThread(): reading non-existent deterministic chatId before creating it
  const preCheck = await assertSucceeds(bobDb.collection("chats").doc("new_chat_listing1_alice_bob").get());
  if (preCheck.exists) throw new Error("Expected non-existent chat doc before creation");

  // Create the chat thread as Bob (participant)
  const now = pastDate(1000);
  await assertSucceeds(
    bobDb.collection("chats").doc("new_chat_listing1_alice_bob").set({
      participantIds: [ALICE_UID, BOB_UID],
      ownerId: ALICE_UID,
      ownerName: "أحمد",
      buyerId: BOB_UID,
      buyerName: "سارة",
      listingId: "listing_1",
      listingTitle: "هاتف سامسونج",
      lastMessage: "مرحباً! بخصوص الإعلان",
      lastSenderId: BOB_UID,
      lastReadBy: { [BOB_UID]: Date.now() },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Once chat exists, participant Alice CAN read it, while outsider Charlie is strictly DENIED
  await assertSucceeds(aliceDb.collection("chats").doc("new_chat_listing1_alice_bob").get());
  await assertFails(charlieDb.collection("chats").doc("new_chat_listing1_alice_bob").get());

  // Reading a non-existent listingId (e.g., deleted deep link) succeeds cleanly with exists === false
  const missingListing = await assertSucceeds(bobDb.collection("listings").doc("deleted_listing_404").get());
  if (missingListing.exists) throw new Error("Expected non-existent listing");

  // Reading an existing unapproved/pending listing by a non-owner remains strictly DENIED
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("listings").doc("hidden_listing_1").set(
      validListing(ALICE_UID, { moderationStatus: "PENDING" })
    );
  });
  await assertFails(bobDb.collection("listings").doc("hidden_listing_1").get());
  await assertSucceeds(aliceDb.collection("listings").doc("hidden_listing_1").get());
});

test("18. Pass 2 regression: LISTING, OFFER_COUNTERED, COUNTEROFFER, and RESERVATION_RELEASED notifications are accepted", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();
  const now = pastDate(1000);

  for (const type of ["LISTING", "OFFER_COUNTERED", "COUNTEROFFER", "RESERVATION_RELEASED"]) {
    await assertSucceeds(
      aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc(`notif_${type}`).set({
        recipientId: BOB_UID,
        senderId: ALICE_UID,
        type,
        titleAr: "إشعار بدّلها",
        titleEn: "Baddelha Alert",
        bodyAr: "تفاصيل الإشعار الجديد",
        bodyEn: "Notification details",
        refId: "ref_123",
        read: false,
        createdAt: now,
      })
    );
  }
});test("19. Exclusive Super Admin RBAC: only verified mahmoudelbatal313@gmail.com holds admin power (no /admins bypass)", async () => {
  const superAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: false,
  }).firestore();
  const spoofedEmailDb = testEnv.authenticatedContext(BOB_UID, {
    email: "attacker@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();
  const revokedClaimAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: false,
  }).firestore();

  // Even if a rogue /admins/{uid} document exists in Firestore, Bob STILL CANNOT gain admin rights
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(BOB_UID).set({ role: "super_admin", active: true });
  });

  const validSettings = {
    saleEnabled: true,
    barterEnabled: true,
    donationsEnabled: true,
    carsEnabled: true,
    realEstateEnabled: true,
    maxPhotosPerListing: 6,
    maxListingsPerUser: 30,
    listingExpiryDays: 60,
    requirePreModeration: false,
    maintenanceMode: false,
    minSupportedVersionCode: 1,
    latestVersionCode: 2,
    updatedAt: pastDate(1000),
  };

  // Unverified email, spoofed email with rogue /admins doc, and superAdmin:false MUST ALL FAIL
  await assertFails(unverifiedAdminDb.collection("app_config").doc("settings").set(validSettings));
  await assertFails(spoofedEmailDb.collection("app_config").doc("settings").set(validSettings));
  await assertFails(revokedClaimAdminDb.collection("app_config").doc("settings").set(validSettings));

  // Verified exclusive Super Admin SUCCEEDS updating settings & policies
  await assertSucceeds(superAdminDb.collection("app_config").doc("settings").set(validSettings));
  await assertSucceeds(
    superAdminDb.collection("app_config").doc("policies").set({
      privacyPolicyAr: "سياسة الخصوصية الرسمية لتطبيق بدّلها",
      termsOfUseAr: "شروط الاستخدام الرسمية",
      updatedAt: pastDate(1000),
    })
  );

  // Regular signed-in user CAN read settings & policies, CANNOT delete or modify them
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();
  await assertSucceeds(aliceDb.collection("app_config").doc("settings").get());
  await assertSucceeds(aliceDb.collection("app_config").doc("policies").get());
  await assertFails(aliceDb.collection("app_config").doc("settings").delete());
  await assertFails(superAdminDb.collection("app_config").doc("settings").delete());
});

test("20. Immutable admin_audit_logs: Super Admin can append & read, NOBODY can update or delete", async () => {
  const superAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();

  const auditPayload = {
    adminUid: ADMIN_UID,
    adminEmail: "mahmoudelbatal313@gmail.com",
    action: "USER_SUSPENDED",
    targetType: "USER",
    targetId: BOB_UID,
    details: "Suspended after verified fraud report",
    createdAt: pastDate(1000),
  };

  // Regular user cannot create or read audit logs
  await assertFails(aliceDb.collection("admin_audit_logs").doc("log_alice").set(auditPayload));

  // Super Admin can create and read audit logs
  await assertSucceeds(superAdminDb.collection("admin_audit_logs").doc("log_1").set(auditPayload));
  await assertSucceeds(superAdminDb.collection("admin_audit_logs").doc("log_1").get());
  await assertFails(aliceDb.collection("admin_audit_logs").doc("log_1").get());

  // Audit logs are strictly immutable: even Super Admin CANNOT edit or delete them
  await assertFails(
    superAdminDb.collection("admin_audit_logs").doc("log_1").update({ details: "tampered" })
  );
  await assertFails(superAdminDb.collection("admin_audit_logs").doc("log_1").delete());
});

test("21. Categories, Support Tickets, Admin Notifications & User Warnings RBAC", async () => {
  const superAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email_verified: true }).firestore();
  const now = pastDate(1000);

  // 1. Dynamic Categories: Super Admin manages, users read
  await assertFails(
    aliceDb.collection("categories").doc("musical_instruments").set({
      nameAr: "آلات موسيقية",
      nameEn: "Musical Instruments",
      enabled: true,
      sortOrder: 20,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    superAdminDb.collection("categories").doc("musical_instruments").set({
      nameAr: "آلات موسيقية",
      nameEn: "Musical Instruments",
      enabled: true,
      sortOrder: 20,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("categories").doc("musical_instruments").get());

  // 2. Support Tickets: Alice creates & reads own; Bob cannot read; Alice cannot self-resolve; Admin resolves
  const ticket = {
    userId: ALICE_UID,
    userName: "أحمد",
    userEmail: "alice@example.com",
    type: "TECHNICAL_ISSUE",
    subject: "مشكلة في رفع صورة السيارة",
    message: "تظهر رسالة بطء عند رفع الصورة الثالثة.",
    status: "OPEN",
    adminReply: "",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection("support_tickets").doc("ticket_1").set(ticket));
  await assertSucceeds(aliceDb.collection("support_tickets").doc("ticket_1").get());
  await assertFails(bobDb.collection("support_tickets").doc("ticket_1").get());
  await assertFails(
    aliceDb.collection("support_tickets").doc("ticket_1").update({
      status: "RESOLVED",
      adminReply: "Fake self reply",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    superAdminDb.collection("support_tickets").doc("ticket_1").update({
      status: "RESOLVED",
      adminReply: "تم تحسين ضغط الصور، يمكنك التجربة الآن.",
      updatedAt: pastDate(500),
    })
  );

  // 3. User Warnings: Super Admin issues, target user reads & acknowledges only
  await assertFails(
    aliceDb.collection("user_warnings").doc("warn_fake").set({
      userId: BOB_UID,
      adminUid: ALICE_UID,
      reason: "Fake",
      message: "Fake warning",
      acknowledged: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    superAdminDb.collection("user_warnings").doc("warn_1").set({
      userId: BOB_UID,
      adminUid: ADMIN_UID,
      reason: "الالتزام بقواعد النشر",
      message: "يرجى عدم تكرار نفس الإعلان أكثر من مرة.",
      acknowledged: false,
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("user_warnings").doc("warn_1").get());
  await assertSucceeds(bobDb.collection("user_warnings").doc("warn_1").get());
  await assertSucceeds(bobDb.collection("user_warnings").doc("warn_1").update({ acknowledged: true }));
  await assertFails(bobDb.collection("user_warnings").doc("warn_1").delete());

  // 4. Admin Notification Campaigns: Super Admin only
  await assertFails(
    aliceDb.collection("admin_notifications").doc("camp_fake").set({
      adminUid: ALICE_UID,
      titleAr: "إعلان",
      createdAt: now,
    })
  );
  await assertSucceeds(
    superAdminDb.collection("admin_notifications").doc("camp_1").set({
      adminUid: ADMIN_UID,
      targetType: "ALL_USERS",
      titleAr: "تحديث جديد في بدّلها",
      bodyAr: "أضفنا قسم السيارات والمركبات وجميع محافظات ومراكز مصر.",
      createdAt: now,
    })
  );
});

test("22. Strict Private Chat Privacy: even Super Admin is DENIED reading private user chats, and hiddenBy works for participants", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email_verified: true }).firestore();
  const superAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();
  const now = pastDate(1000);

  await assertSucceeds(
    bobDb.collection("chats").doc("private_chat_1").set({
      participantIds: [ALICE_UID, BOB_UID],
      ownerId: ALICE_UID,
      ownerName: "أحمد",
      buyerId: BOB_UID,
      buyerName: "سارة",
      listingId: "listing_priv_1",
      listingTitle: "لابتوب ديل",
      lastMessage: "نتقابل عند المترو الساعة 5؟",
      lastSenderId: BOB_UID,
      lastReadBy: { [BOB_UID]: Date.now() },
      hiddenBy: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("private_chat_1").collection("messages").doc("msg_1").set({
      senderId: BOB_UID,
      senderName: "سارة",
      text: "نتقابل عند المترو الساعة 5؟",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: now,
    })
  );

  // Even verified Super Admin CANNOT read private chats or messages where admin is not a participant!
  await assertFails(superAdminDb.collection("chats").doc("private_chat_1").get());
  await assertFails(
    superAdminDb.collection("chats").doc("private_chat_1").collection("messages").doc("msg_1").get()
  );

  // Participant Alice CAN hide chat from her inbox using hiddenBy without deleting it for Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc("private_chat_1").update({
      hiddenBy: [ALICE_UID],
    })
  );
  await assertSucceeds(bobDb.collection("chats").doc("private_chat_1").get());
});

test("23. Review sub-ratings (responseSpeedRating, commitmentRating, accuracyRating) validated in 1..5", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email_verified: true }).firestore();
  const now = pastDate(1000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("offers").doc("offer_subrating_1").set({
      listingId: "car_listing_1",
      listingTitle: "تويوتا كورولا 2021",
      listingOwnerId: ALICE_UID,
      listingOwnerName: "أحمد",
      senderId: BOB_UID,
      senderName: "سارة",
      offerType: "BARTER",
      offeredListingIds: ["bob_car_1"],
      offeredItemsSummary: "كيا سيراتو 2020",
      proposedPriceEgp: 0,
      message: "تم التبادل",
      status: "COMPLETED",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    });
  });

  // Out-of-range sub-rating (6) MUST FAIL
  await assertFails(
    bobDb.collection("reviews").doc(`offer_subrating_1_${BOB_UID}`).set({
      offerId: "offer_subrating_1",
      listingId: "car_listing_1",
      reviewerId: BOB_UID,
      reviewerName: "سارة",
      revieweeId: ALICE_UID,
      rating: 5,
      responseSpeedRating: 6,
      commitmentRating: 5,
      accuracyRating: 5,
      comment: "Out of bounds",
      publicVisible: true,
      createdAt: pastDate(500),
    })
  );

  // Valid sub-ratings (1..5) SUCCEED
  await assertSucceeds(
    bobDb.collection("reviews").doc(`offer_subrating_1_${BOB_UID}`).set({
      offerId: "offer_subrating_1",
      listingId: "car_listing_1",
      reviewerId: BOB_UID,
      reviewerName: "سارة",
      revieweeId: ALICE_UID,
      rating: 5,
      responseSpeedRating: 5,
      commitmentRating: 4,
      accuracyRating: 5,
      comment: "مصداقية عالية وسرعة استجابة ممتازة",
      publicVisible: true,
      createdAt: pastDate(500),
    })
  );
});

test("24. Barter with cash difference (e.g. car-for-property swap + EGP diff) & barter counteroffer succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email_verified: true }).firestore();

  // Alice lists a property for exchange/sale
  await assertSucceeds(
    aliceDb.collection("listings").doc("villa_swap_1").set(
      validListing(ALICE_UID, {
        category: "real_estate",
        mode: "BARTER_OR_PURCHASE",
        title: "شقة 150م بالتجمع الخامس للتبديل بسيارة وفرق",
        approximateValueEgp: 3500000,
        realEstateDealType: "EXCHANGE_ONLY",
        propertyType: "APARTMENT",
        areaSqm: 150,
      })
    )
  );

  // Bob proposes a BARTER (car) + cash difference (1,500,000 EGP) -> MUST SUCCEED
  await assertSucceeds(
    bobDb.collection("offers").doc("offer_car_for_apt").set(
      validOffer("villa_swap_1", ALICE_UID, BOB_UID, {
        offerType: "BARTER",
        offeredListingIds: ["bob_car_corolla"],
        offeredItemsSummary: "تويوتا كورولا 2022 فابريكا + فرق نقدي",
        proposedPriceEgp: 1500000,
        message: "أعرض سيارتي الكورولا مع دفع فرق 1.5 مليون ج.م",
      })
    )
  );

  // Alice sends a COUNTERED cash difference (1,700,000 EGP) -> MUST SUCCEED
  await assertSucceeds(
    aliceDb.collection("offers").doc("offer_car_for_apt").update({
      status: "COUNTERED",
      counterPriceEgp: 1700000,
      message: "موافق على التبديل بفرق 1.7 مليون ج.م",
      updatedAt: pastDate(500),
    })
  );

  // Bob revises cash difference to 1,650,000 EGP -> MUST SUCCEED
  await assertSucceeds(
    bobDb.collection("offers").doc("offer_car_for_apt").update({
      status: "PENDING",
      proposedPriceEgp: 1650000,
      message: "تم الاتفاق على فرق 1.65 مليون ج.م",
      updatedAt: pastDate(200),
    })
  );
});

test("25. FCM Token Security: owner can set, rotate, and clear fcmToken; other users DENIED read/write; >512 chars rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validPrivateUser(ALICE_UID, "alice@baddelha.eg"))
  );

  // Owner updates FCM token -> MUST SUCCEED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "fcm_token_valid_device_abc1234567890",
      updatedAt: pastDate(800),
    })
  );

  // Other user CANNOT read Alice's private user doc / FCM token -> MUST FAIL
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Other user CANNOT overwrite Alice's FCM token -> MUST FAIL
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "attacker_hijacked_token",
      updatedAt: pastDate(700),
    })
  );

  // Oversized FCM token (>512 chars) -> MUST FAIL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "x".repeat(513),
      updatedAt: pastDate(600),
    })
  );

  // Owner clears FCM token on sign-out ("") -> MUST SUCCEED
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fcmToken: "",
      updatedAt: pastDate(500),
    })
  );
});

test("26. Multi-device FCM Tokens (users/{uid}/fcm_tokens/{deviceId}): independent device lifecycle, zero cross-user access, never in public_profiles", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(1000);

  // Alice registers Phone A and Phone B under her account
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("device_phone_a").set({
      deviceId: "device_phone_a",
      token: "fcm_token_phone_a_abcdef1234567890",
      platform: "android",
      appVersion: "1.0.0",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("device_phone_b").set({
      deviceId: "device_phone_b",
      token: "fcm_token_phone_b_xyz9876543210",
      platform: "android",
      appVersion: "1.0.0",
      updatedAt: now,
    })
  );

  // Owner lists both tokens
  const snap = await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").get());
  if (snap.size !== 2) throw new Error(`Expected 2 device tokens, got ${snap.size}`);

  // Attacker Bob CANNOT read, list, create, update, or delete Alice's device tokens
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("device_phone_a").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("device_phone_a").set({
      deviceId: "device_phone_a",
      token: "hijacked_token_1234567890",
      platform: "android",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("device_phone_a").delete());

  // Mismatched deviceId or short token rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("device_phone_c").set({
      deviceId: "wrong_id",
      token: "fcm_token_valid_1234567890",
      platform: "android",
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("device_phone_c").set({
      deviceId: "device_phone_c",
      token: "short",
      platform: "android",
      updatedAt: now,
    })
  );

  // public_profiles strictly REJECTS fcmToken field (zero token leakage in public docs)
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      ...validPublicProfile(ALICE_UID, "أحمد"),
      fcmToken: "leaked_token_1234567890",
    })
  );

  // Sign-out on Phone A deletes ONLY Phone A's token while Phone B remains registered
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").doc("device_phone_a").delete());
  const remaining = await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("fcm_tokens").get());
  if (remaining.size !== 1 || remaining.docs[0].id !== "device_phone_b") {
    throw new Error("Expected only device_phone_b to remain after Phone A logout");
  }
});

test("27. Exclusive Super Admin Attack Matrix: regular, unverified, lookalike emails & direct escalation ALL DENIED", async () => {
  const regularDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const unverifiedDb = testEnv.authenticatedContext("unverified_admin", {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: false,
    superAdmin: true,
  }).firestore();
  const lookalikePlusDb = testEnv.authenticatedContext("lookalike_1", {
    email: "mahmoudelbatal313+1@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();
  const lookalikeDomainDb = testEnv.authenticatedContext("lookalike_2", {
    email: "mahmoudelbatal313@gmail.co",
    email_verified: true,
    superAdmin: true,
  }).firestore();
  const revokedClaimDb = testEnv.authenticatedContext("revoked_admin", {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: false,
  }).firestore();
  const genuineSuperAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();

  const now = pastDate(1000);
  const flagPayload = {
    carsEnabled: true,
    realEstateEnabled: true,
    multiPartyExchangeEnabled: false,
    aiAssistantEnabled: true,
    updatedAt: now,
  };

  for (const attackerDb of [regularDb, unverifiedDb, lookalikePlusDb, lookalikeDomainDb, revokedClaimDb]) {
    await assertFails(attackerDb.collection("app_config").doc("feature_flags").set(flagPayload));
    await assertFails(attackerDb.collection("admin_audit_logs").get());
    await assertFails(attackerDb.collection("admins").doc("attacker_uid").set({ role: "super_admin" }));
    await assertFails(
      attackerDb.collection("admin_notifications").doc("fake_camp").set({
        adminUid: "attacker",
        titleAr: "Fake",
        createdAt: now,
      })
    );
  }

  // Genuine exclusive Super Admin succeeds
  await assertSucceeds(genuineSuperAdminDb.collection("app_config").doc("feature_flags").set(flagPayload));
});

test("28. Custom Egypt Location Requests & Approved Custom Locations workflow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email_verified: true }).firestore();
  const superAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mahmoudelbatal313@gmail.com",
    email_verified: true,
    superAdmin: true,
  }).firestore();
  const now = pastDate(1000);

  // Alice submits a PENDING request for an unlisted ezba under Sharqia -> Zagazig
  await assertSucceeds(
    aliceDb.collection("location_requests").doc("loc_req_1").set({
      requesterId: ALICE_UID,
      governorateId: "sharqia",
      cityId: "shr_zagazig",
      areaNameAr: "عزبة أبو شلبي",
      areaNameEn: "Ezbet Abu Shalaby",
      areaType: "EZBA",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot self-approve her request or create APPROVED directly
  await assertFails(
    aliceDb.collection("location_requests").doc("loc_req_1").update({
      status: "APPROVED",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("location_requests").doc("loc_req_2").set({
      requesterId: ALICE_UID,
      governorateId: "sharqia",
      cityId: "shr_zagazig",
      areaNameAr: "عزبة وهمية",
      areaType: "EZBA",
      status: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's location request or write custom_locations
  await assertFails(bobDb.collection("location_requests").doc("loc_req_1").get());
  await assertFails(
    bobDb.collection("custom_locations").doc("cust_1").set({
      governorateId: "sharqia",
      cityId: "shr_zagazig",
      areaNameAr: "عزبة أبو شلبي",
      areaNameEn: "Ezbet Abu Shalaby",
      areaType: "EZBA",
      active: true,
      updatedAt: now,
    })
  );

  // Super Admin reviews, approves, and publishes to custom_locations
  await assertSucceeds(
    superAdminDb.collection("location_requests").doc("loc_req_1").update({
      status: "APPROVED",
      adminNote: "تم التحقق من التبعية لمركز الزقازيق",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    superAdminDb.collection("custom_locations").doc("cust_abu_shalaby").set({
      governorateId: "sharqia",
      cityId: "shr_zagazig",
      areaNameAr: "عزبة أبو شلبي",
      areaNameEn: "Ezbet Abu Shalaby",
      areaType: "EZBA",
      active: true,
      updatedAt: pastDate(300),
    })
  );

  // Any signed-in user can read approved custom_locations for instant catalog merge
  await assertSucceeds(bobDb.collection("custom_locations").doc("cust_abu_shalaby").get());
});



