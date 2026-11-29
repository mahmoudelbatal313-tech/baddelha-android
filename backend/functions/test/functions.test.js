const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");

// Point Admin SDK to the running Firestore Emulator before importing compiled functions
process.env.FIRESTORE_EMULATOR_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085";
process.env.GCLOUD_PROJECT = process.env.GCLOUD_PROJECT || "demo-no-project";
process.env.GOOGLE_CLOUD_PROJECT = process.env.GOOGLE_CLOUD_PROJECT || "demo-no-project";

const admin = require("firebase-admin");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

// Import compiled TypeScript output directly
const fns = require("../lib/index.js");

const DATABASE_ID = "ai-studio-android-8545a3a3-499a-4d2c-909f-3147d0559359";
const db = getFirestore(admin.app(), DATABASE_ID);

// In-memory auth & messaging test doubles (real Firestore Emulator handles all DB transactions!)
const mockUsers = new Map();
const revokedUids = [];
const sentMulticasts = [];
let mockMulticastHandler = null;

const realAuth = admin.auth();
const realMessaging = admin.messaging();
const origGetUser = realAuth.getUser.bind(realAuth);
const origRevokeRefreshTokens = realAuth.revokeRefreshTokens.bind(realAuth);
const origSetCustomUserClaims = realAuth.setCustomUserClaims.bind(realAuth);
const origSendEachForMulticast = realMessaging.sendEachForMulticast.bind(realMessaging);

async function clearNamedDatabase() {
  const collections = await db.listCollections();
  for (const col of collections) {
    const snap = await col.get();
    for (const doc of snap.docs) {
      const subCols = await doc.ref.listCollections();
      for (const sub of subCols) {
        const subSnap = await sub.get();
        for (const subDoc of subSnap.docs) {
          await subDoc.ref.delete();
        }
      }
      await doc.ref.delete();
    }
  }
}

before(() => {
  realAuth.getUser = async (uid) => {
    if (mockUsers.has(uid)) return mockUsers.get(uid);
    const err = new Error(`User not found: ${uid}`);
    err.code = "auth/user-not-found";
    throw err;
  };
  realAuth.revokeRefreshTokens = async (uid) => {
    revokedUids.push(uid);
  };
  realAuth.setCustomUserClaims = async (uid, claims) => {
    const u = mockUsers.get(uid);
    if (u) u.customClaims = claims;
  };
  realMessaging.sendEachForMulticast = async (payload) => {
    sentMulticasts.push(payload);
    if (mockMulticastHandler) return mockMulticastHandler(payload);
    return {
      successCount: payload.tokens.length,
      failureCount: 0,
      responses: payload.tokens.map(() => ({ success: true, messageId: "msg_mock_ok" })),
    };
  };
});

after(async () => {
  realAuth.getUser = origGetUser;
  realAuth.revokeRefreshTokens = origRevokeRefreshTokens;
  realAuth.setCustomUserClaims = origSetCustomUserClaims;
  realMessaging.sendEachForMulticast = origSendEachForMulticast;
  await clearNamedDatabase();
});

beforeEach(async () => {
  mockUsers.clear();
  revokedUids.length = 0;
  sentMulticasts.length = 0;
  mockMulticastHandler = null;
  await clearNamedDatabase();
});

function makeCallableRequest(uid, data, tokenOverrides = {}) {
  return {
    auth: uid
      ? {
          uid,
          token: {
            uid,
            email: mockUsers.get(uid)?.email || `${uid}@example.com`,
            email_verified: mockUsers.get(uid)?.emailVerified ?? true,
            auth_time: Math.floor(Date.now() / 1000),
            ...tokenOverrides,
          },
        }
      : undefined,
    data,
    rawRequest: { headers: {}, ip: "127.0.0.1" },
  };
}

test("CF-1. Compiled Cloud Functions bundle exports all 29 production functions", () => {
  const expectedExports = [
    "sendEmailOtp",
    "verifyEmailOtp",
    "syncPhoneVerification",
    "resolvePhonePasswordLogin",
    "registerDeviceSession",
    "validateSessionStatus",
    "revokeDeviceSession",
    "revokeAllUserSessions",
    "syncMfaStatus",
    "notifyPasswordChanged",
    "requestAccountRecovery",
    "prepareAccountDeletion",
    "cleanupExpiredOtpChallenges",
    "acceptOfferAtomically",
    "onReviewCreated",
    "onNotificationCreated",
    "releaseReservationAtomically",
    "confirmHandoverAtomically",
    "expireStaleReservations",
    "syncUserDisplayName",
    "getPublicCatalogPreview",
    "onListingCreatedMatchAlerts",
    "bootstrapSuperAdminClaims",
    "adminManageUser",
    "adminModerateListing",
    "adminSendPushNotification",
    "adminResolveSupportTicket",
    "adminReviewLocationRequest",
  ];
  for (const name of expectedExports) {
    assert.equal(typeof fns[name], "function", `Expected Cloud Function export '${name}'`);
  }
});

test("CF-2. acceptOfferAtomically prevents double-selling/double-accepting and supports safe idempotent retry", async () => {
  const ownerUid = "owner_01";
  const buyer1Uid = "buyer_01";
  const buyer2Uid = "buyer_02";
  mockUsers.set(ownerUid, { uid: ownerUid, email: "owner@example.com", emailVerified: true, disabled: false });

  await db.collection("users_private").doc(ownerUid).set({
    userId: ownerUid,
    emailVerified: true,
    phoneVerified: true,
    accountStatus: "ACTIVE",
  });
  await db.collection("listings").doc("target_car").set({
    ownerId: ownerUid,
    title: "تويوتا كورولا 2021",
    mode: "BARTER_OR_PURCHASE",
    status: "ACTIVE",
    reservedByOfferId: "",
    reservedByUserId: "",
  });
  await db.collection("listings").doc("buyer1_item").set({
    ownerId: buyer1Uid,
    title: "هيونداي إلنترا 2020",
    mode: "BARTER_OR_PURCHASE",
    status: "ACTIVE",
    reservedByOfferId: "",
    reservedByUserId: "",
  });
  await db.collection("offers").doc("offer_1").set({
    listingId: "target_car",
    listingOwnerId: ownerUid,
    senderId: buyer1Uid,
    offerType: "BARTER",
    offeredListingIds: ["buyer1_item"],
    status: "PENDING",
  });
  await db.collection("offers").doc("offer_2").set({
    listingId: "target_car",
    listingOwnerId: ownerUid,
    senderId: buyer2Uid,
    offerType: "PURCHASE",
    offeredListingIds: [],
    status: "PENDING",
  });

  // 1. First acceptance reserves BOTH target_car and buyer1_item atomically
  const firstRes = await fns.acceptOfferAtomically.run(
    makeCallableRequest(ownerUid, { offerId: "offer_1", listingId: "target_car" })
  );
  assert.equal(firstRes.success, true);
  assert.equal(firstRes.alreadyAccepted, false);
  assert.match(firstRes.handoverCode, /^\d{4}$/);

  const targetSnap = await db.collection("listings").doc("target_car").get();
  const barterSnap = await db.collection("listings").doc("buyer1_item").get();
  assert.equal(targetSnap.data().status, "RESERVED");
  assert.equal(targetSnap.data().reservedByOfferId, "offer_1");
  assert.equal(barterSnap.data().status, "RESERVED");
  assert.equal(barterSnap.data().reservedByOfferId, "offer_1");

  // 2. Idempotent retry of the SAME offer returns alreadyAccepted=true with identical handoverCode
  const retryRes = await fns.acceptOfferAtomically.run(
    makeCallableRequest(ownerUid, { offerId: "offer_1", listingId: "target_car" })
  );
  assert.equal(retryRes.success, true);
  assert.equal(retryRes.alreadyAccepted, true);
  assert.equal(retryRes.handoverCode, firstRes.handoverCode);

  // 3. Competing second offer (double-sell attempt) MUST FAIL with failed-precondition
  await assert.rejects(
    () => fns.acceptOfferAtomically.run(makeCallableRequest(ownerUid, { offerId: "offer_2", listingId: "target_car" })),
    (err) => err.code === "failed-precondition"
  );

  // 4. Non-owner attacker MUST FAIL with permission-denied
  mockUsers.set(buyer2Uid, { uid: buyer2Uid, email: "b2@example.com", emailVerified: true, disabled: false });
  await assert.rejects(
    () => fns.acceptOfferAtomically.run(makeCallableRequest(buyer2Uid, { offerId: "offer_2", listingId: "target_car" })),
    (err) => err.code === "permission-denied"
  );
});

test("CF-3. confirmHandoverAtomically validates handover PIN, completes atomically, and prevents double-counting on replay", async () => {
  const ownerUid = "owner_02";
  const buyerUid = "buyer_02";

  await db.collection("public_profiles").doc(ownerUid).set({ completedTrades: 0, completedDonations: 0 });
  await db.collection("public_profiles").doc(buyerUid).set({ completedTrades: 0, completedDonations: 0 });
  await db.collection("listings").doc("apt_1").set({
    ownerId: ownerUid,
    status: "RESERVED",
    reservedByOfferId: "offer_handover",
    reservedByUserId: buyerUid,
  });
  await db.collection("offers").doc("offer_handover").set({
    listingId: "apt_1",
    listingOwnerId: ownerUid,
    senderId: buyerUid,
    offerType: "PURCHASE",
    offeredListingIds: [],
    status: "ACCEPTED",
    handoverCode: "7391",
    ownerConfirmedHandover: false,
    senderConfirmedHandover: false,
  });

  // Wrong PIN from buyer MUST FAIL
  await assert.rejects(
    () =>
      fns.confirmHandoverAtomically.run(
        makeCallableRequest(buyerUid, { offerId: "offer_handover", listingId: "apt_1", enteredPin: "0000" })
      ),
    (err) => err.code === "invalid-argument"
  );

  // Correct PIN completes deal and increments BOTH completedTrades by exactly +1
  const res1 = await fns.confirmHandoverAtomically.run(
    makeCallableRequest(buyerUid, { offerId: "offer_handover", listingId: "apt_1", enteredPin: "7391" })
  );
  assert.equal(res1.completed, true);
  assert.equal(res1.alreadyCompleted, false);

  // Replay / retry MUST return alreadyCompleted=true and NEVER double-increment completedTrades!
  const res2 = await fns.confirmHandoverAtomically.run(
    makeCallableRequest(ownerUid, { offerId: "offer_handover", listingId: "apt_1" })
  );
  assert.equal(res2.completed, true);
  assert.equal(res2.alreadyCompleted, true);

  const ownerProf = await db.collection("public_profiles").doc(ownerUid).get();
  const buyerProf = await db.collection("public_profiles").doc(buyerUid).get();
  assert.equal(ownerProf.data().completedTrades, 1);
  assert.equal(buyerProf.data().completedTrades, 1);
});

test("CF-4. releaseReservationAtomically frees target + barter items and handles idempotent retry", async () => {
  const ownerUid = "owner_03";
  const buyerUid = "buyer_03";

  await db.collection("listings").doc("l_main").set({
    ownerId: ownerUid,
    status: "RESERVED",
    reservedByOfferId: "off_rel",
    reservedByUserId: buyerUid,
  });
  await db.collection("listings").doc("l_swap").set({
    ownerId: buyerUid,
    status: "RESERVED",
    reservedByOfferId: "off_rel",
    reservedByUserId: ownerUid,
  });
  await db.collection("offers").doc("off_rel").set({
    listingId: "l_main",
    listingOwnerId: ownerUid,
    senderId: buyerUid,
    offeredListingIds: ["l_swap"],
    status: "ACCEPTED",
  });

  const rel1 = await fns.releaseReservationAtomically.run(
    makeCallableRequest(ownerUid, { offerId: "off_rel", listingId: "l_main" })
  );
  assert.equal(rel1.released, true);
  assert.equal(rel1.alreadyReleased, false);

  const mainSnap = await db.collection("listings").doc("l_main").get();
  const swapSnap = await db.collection("listings").doc("l_swap").get();
  assert.equal(mainSnap.data().status, "ACTIVE");
  assert.equal(swapSnap.data().status, "ACTIVE");

  // Retry succeeds idempotently
  const rel2 = await fns.releaseReservationAtomically.run(
    makeCallableRequest(ownerUid, { offerId: "off_rel", listingId: "l_main" })
  );
  assert.equal(rel2.released, true);
  assert.equal(rel2.alreadyReleased, true);
});

test("CF-5. Multi-device FCM onNotificationCreated delivers to multiple phones, deduplicates, prunes stale tokens, and prepareAccountDeletion clears ALL device tokens", async () => {
  const uid = "multi_phone_user";
  mockUsers.set(uid, { uid, email: "multi@example.com", emailVerified: true });

  await db.collection("users").doc(uid).set({
    userId: uid,
    notificationsEnabled: true,
    language: "ar",
    fcmToken: "token_phone_a_valid_1234567890", // duplicates phone_a -> should be deduplicated
  });
  await db.collection("users").doc(uid).collection("fcm_tokens").doc("phone_a").set({
    deviceId: "phone_a",
    token: "token_phone_a_valid_1234567890",
    platform: "android",
  });
  await db.collection("users").doc(uid).collection("fcm_tokens").doc("phone_b_stale").set({
    deviceId: "phone_b_stale",
    token: "token_phone_b_stale_9876543210",
    platform: "android",
  });

  // Simulate phone_a succeeding and phone_b returning unregistered error
  mockMulticastHandler = async (payload) => ({
    successCount: 1,
    failureCount: 1,
    responses: payload.tokens.map((t) =>
      t.includes("stale")
        ? { success: false, error: { code: "messaging/registration-token-not-registered" } }
        : { success: true, messageId: "ok_1" }
    ),
  });

  await fns.onNotificationCreated.run({
    params: { userId: uid, notificationId: "n_1" },
    data: {
      data: () => ({
        type: "OFFER_RECEIVED",
        refId: "offer_99",
        titleAr: "عرض جديد",
        bodyAr: "وصلك عرض تبادل جديد",
      }),
    },
  });

  // Should send to 2 unique tokens (not 3!)
  assert.equal(sentMulticasts.length, 1);
  assert.equal(sentMulticasts[0].tokens.length, 2);

  // Stale phone_b token MUST be pruned automatically while healthy phone_a remains
  const afterPrune = await db.collection("users").doc(uid).collection("fcm_tokens").get();
  assert.equal(afterPrune.size, 1);
  assert.equal(afterPrune.docs[0].id, "phone_a");

  // Now test prepareAccountDeletion -> MUST clear ALL remaining fcm_tokens docs & archive active listings
  await db.collection("listings").doc("user_active_1").set({
    ownerId: uid,
    status: "ACTIVE",
    moderationStatus: "APPROVED",
  });
  const delRes = await fns.prepareAccountDeletion.run(makeCallableRequest(uid, {}));
  assert.equal(delRes.ready, true);
  assert.equal(delRes.archivedListings, 1);
  assert.equal(delRes.clearedDeviceTokens, 1);

  const tokensAfterDelete = await db.collection("users").doc(uid).collection("fcm_tokens").get();
  assert.equal(tokensAfterDelete.size, 0);
  assert.ok(revokedUids.includes(uid));
});

test("CF-6. Exclusive Super Admin RBAC & Fixed UID Binding + adminReviewLocationRequest workflow", async () => {
  const realAdminUid = "bound_super_admin_uid";
  const rogueSameEmailUid = "rogue_uid_same_email";
  const regularUid = "regular_user_uid";

  mockUsers.set(realAdminUid, {
    uid: realAdminUid,
    email: "mahmoudelbatal313@gmail.com",
    emailVerified: true,
    customClaims: { superAdmin: true, role: "super_admin" },
    multiFactor: { enrolledFactors: [{ factorId: "phone" }] },
  });
  mockUsers.set(rogueSameEmailUid, {
    uid: rogueSameEmailUid,
    email: "mahmoudelbatal313@gmail.com",
    emailVerified: true,
    customClaims: { superAdmin: true, role: "super_admin" },
    multiFactor: { enrolledFactors: [{ factorId: "phone" }] },
  });
  mockUsers.set(regularUid, {
    uid: regularUid,
    email: "mahmoudelbatal313+fake@gmail.com",
    emailVerified: true,
    customClaims: { superAdmin: true, role: "super_admin" },
    multiFactor: { enrolledFactors: [{ factorId: "phone" }] },
  });

  // Bind the exclusive Super Admin UID on server
  await db.collection("admins").doc(realAdminUid).set({
    uid: realAdminUid,
    email: "mahmoudelbatal313@gmail.com",
    role: "super_admin",
  });

  // Seed pending location request
  await db.collection("location_requests").doc("req_ezba_1").set({
    requesterId: regularUid,
    governorateId: "sharqia",
    cityId: "shr_zagazig",
    areaNameAr: "عزبة أبو شلبي",
    areaNameEn: "Ezbet Abu Shalaby",
    areaType: "EZBA",
    status: "PENDING",
  });

  // 1. Lookalike email attacker MUST FAIL
  await assert.rejects(
    () =>
      fns.adminReviewLocationRequest.run(
        makeCallableRequest(regularUid, { requestId: "req_ezba_1", decision: "APPROVE" })
      ),
    (err) => err.code === "permission-denied"
  );

  // 2. Rogue UID (even if email matches) MUST FAIL fixed server UID check
  await assert.rejects(
    () =>
      fns.adminReviewLocationRequest.run(
        makeCallableRequest(rogueSameEmailUid, { requestId: "req_ezba_1", decision: "APPROVE" })
      ),
    (err) => err.code === "permission-denied"
  );

  // 2b. Genuine bound Super Admin WITHOUT completed second factor in current ID token MUST FAIL
  await assert.rejects(
    () =>
      fns.adminReviewLocationRequest.run(
        makeCallableRequest(realAdminUid, {
          requestId: "req_ezba_1",
          decision: "APPROVE",
        })
      ),
    (err) => err.code === "failed-precondition"
  );

  // 3. Genuine bound Super Admin WITH verified second factor approves & publishes to custom_locations + writes audit log
  const mfaToken = { firebase: { sign_in_second_factor: "totp" } };
  const approveRes = await fns.adminReviewLocationRequest.run(
    makeCallableRequest(
      realAdminUid,
      {
        requestId: "req_ezba_1",
        decision: "APPROVE",
        adminNote: "تم التحقق من التبعية لمركز الزقازيق",
      },
      mfaToken
    )
  );
  assert.equal(approveRes.ok, true);
  assert.equal(approveRes.publishedLocationId, "custom_req_ezba_1");

  const publishedSnap = await db.collection("custom_locations").doc("custom_req_ezba_1").get();
  assert.equal(publishedSnap.exists, true);
  assert.equal(publishedSnap.data().areaNameAr, "عزبة أبو شلبي");
  assert.equal(publishedSnap.data().active, true);

  // 4. Duplicate area approval in the same governorate/city MUST FAIL with already-exists
  await db.collection("location_requests").doc("req_ezba_dup").set({
    requesterId: regularUid,
    governorateId: "sharqia",
    cityId: "shr_zagazig",
    areaNameAr: "عزبه ابو شلبي",
    areaType: "EZBA",
    status: "PENDING",
  });
  await assert.rejects(
    () =>
      fns.adminReviewLocationRequest.run(
        makeCallableRequest(realAdminUid, { requestId: "req_ezba_dup", decision: "APPROVE" }, mfaToken)
      ),
    (err) => err.code === "already-exists"
  );

  // 5. Fake/test area name approval MUST FAIL with invalid-argument
  await db.collection("location_requests").doc("req_ezba_fake").set({
    requesterId: regularUid,
    governorateId: "sharqia",
    cityId: "shr_zagazig",
    areaNameAr: "تجربة",
    areaType: "OTHER",
    status: "PENDING",
  });
  await assert.rejects(
    () =>
      fns.adminReviewLocationRequest.run(
        makeCallableRequest(realAdminUid, { requestId: "req_ezba_fake", decision: "APPROVE" }, mfaToken)
      ),
    (err) => err.code === "invalid-argument"
  );

  const auditSnap = await db.collection("admin_audit_logs").get();
  assert.equal(auditSnap.size, 1);
  assert.equal(auditSnap.docs[0].data().action, "LOCATION_REQUEST_APPROVE");
});

