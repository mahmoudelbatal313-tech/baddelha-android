# Security Summary

During the full technical and security audit of **BADDELHA / بدّلها**, all client source files, Gradle build configurations, Android manifest/deep-link entrypoints, Firestore security rules, and Cloud Functions backend handlers were reviewed and hardened without changing the application's branding, design, or core user features.

### Patched Security Issues

1. **Email OTP Brute-Force Bypass in Cloud Functions Transaction (Critical)**
   - **Risk:** In `backend/functions/src/index.ts` (`verifyEmailOtp`), throwing `HttpsError` inside `db.runTransaction(...)` caused Firestore to abort and roll back the entire transaction—so `attemptsUsed`, `LOCKED`, and `EXPIRED` status updates were never saved. An attacker could repeatedly submit invalid 6-digit OTP codes without ever triggering the 5-attempt lockout.
   - **Fix:** Refactored the transaction callback to return a typed discriminated result (`VerifyTxResult`) so failed-attempt increments and lockout/expiry transitions commit atomically, and `HttpsError` is thrown strictly outside `db.runTransaction(...)`.

2. **Cross-Offer Hijacking & Mismatched Reservation Takeover (Critical)**
   - **Risk:** In `acceptOfferAtomically`, `releaseReservationAtomically`, and `confirmHandoverAtomically` (both in Cloud Functions and the Android repository client fallback transactions), the handler trusted the caller-supplied `listingId` without verifying that `offer.listingId === listingId` and `listing.reservedByOfferId === offerId`. A malicious user could pair an arbitrary listing ID with a different offer ID to reserve, release, or complete another listing.
   - **Fix:** Enforced strict cross-document binding (`offer.listingId === listingId`, `offer.listingOwnerId === uid` on acceptance, `listing.reservedByOfferId === offerId` on release and handover completion) and deduplicated `offeredListingIds` while excluding `listingId`. Also restricted the Android client fallback path to trigger only when Cloud Functions returns `NOT_FOUND`, `UNIMPLEMENTED`, or `UNAVAILABLE`, preventing callers from bypassing server rejections.

3. **Cross-User Fake Review Injection in Firestore Rules (High)**
   - **Risk:** In `firestore.rules`, `/reviews/{reviewId}` creation validated schema fields and reviewer identity, but did not verify that `offerId` referred to a `COMPLETED` offer in which both `reviewerId` and `revieweeId` were actual participants and `listingId` matched the offer. Any verified user could inject fake reviews against unrelated users.
   - **Fix:** Added `isValidReviewForOffer(data)` in `firestore.rules` to verify via `get(...)` that the referenced offer exists, has `status == 'COMPLETED'`, includes both `request.auth.uid` and `data.revieweeId` in `participantIds`, and matches `data.listingId == offerData.listingId`. Deployed the updated rules and verified with automated emulator tests.

4. **Debug App Check Provider Bundled in Release Builds (High)**
   - **Risk:** `app/build.gradle.kts` declared `implementation(libs.firebase.appcheck.debug)`, shipping the debug App Check provider in release APKs/AABs.
   - **Fix:** Scoped the dependency to `debugImplementation(libs.firebase.appcheck.debug)` and updated `AppCheckConfig.kt` to load `DebugAppCheckProviderFactory` reflectively only under `if (BuildConfig.DEBUG)`, keeping release builds strictly on `PlayIntegrityAppCheckProviderFactory`.

5. **Deep Link Scheme, Host & Identifier Injection (Medium)**
   - **Risk:** `MainActivity.kt` accepted unvalidated `http://` links, arbitrary notification deep-link types, and unsanitized listing/reference IDs from external intents.
   - **Fix:** Added `DeepLinkValidator` enforcing `https`-only for web links (`https://baddelha.app/listing/{id}`), strict `^[a-zA-Z0-9_-]{1,128}$` ID matching, and a strict allowlist of notification deep-link types.

6. **MFA / Account Enumeration Oracle in Phone Password Login (Medium)**
   - **Risk:** `resolvePhonePasswordLogin` in `backend/functions/src/index.ts` checked and returned `MFA_REQUIRED` before verifying the user's password, leaking whether a phone number had an active account with MFA enabled.
   - **Fix:** Moved password verification via Identity Toolkit ahead of the MFA enrollment check so unauthenticated callers cannot probe phone numbers for MFA status.

7. **Fail-Open Session Validation & Missing Region Validation (Medium)**
   - **Risk:** `validateSessionStatus` returned `{ active: true }` when called with an empty `sessionId`; `sendTransactionalEmail` interpolated `SES_REGION` into the AWS SES endpoint URL without format validation.
   - **Fix:** Empty `sessionId` now fails closed with `{ active: false, reason: "SESSION_ID_MISSING" }`; `SES_REGION` is validated against `^[a-z]{2}-[a-z0-9-]+-\d$`.

8. **PII & Signed-Token Leakage in Production Logs (Medium)**
   - **Risk:** `FirestoreErrorHandler.kt` logged raw user email addresses and full diagnostic payloads even in release builds, and `BaddelhaStorageService.kt` logged full signed Storage URLs containing query tokens on deletion failures.
   - **Fix:** Restricted verbose diagnostics to `BuildConfig.DEBUG` with masked email addresses (`maskEmailForLog`), limited release logs to non-PII error codes and paths, and stripped URL query strings before logging storage deletion warnings.

9. **Arabic-Indic Phone Number Bypass in Listing Safety Precheck (Low)**
   - **Risk:** `GeminiAiService.runLocalSafetyPrecheck` checked for exposed Egyptian mobile numbers using ASCII digits only, allowing numbers written in Arabic-Indic digits (e.g., `٠١٠١٢٣٤٥٦٧٨`) to slip past the personal-contact safety warning.
   - **Fix:** Normalized text with `EgyptianPhoneValidator.normalizeDigits(text)` prior to running the phone-leak regex.

---

## PoC Verification

### 1. Email OTP Brute-Force Lockout (`backend/functions/src/index.ts`)
- **Pre-fix Trace:** Caller invokes `verifyEmailOtp` with wrong code `"000000"`. Inside `db.runTransaction`, handler calls `tx.update(ref, { attemptsUsed: 1 })` and immediately throws `HttpsError("invalid-argument")`. Firestore aborts the transaction; `attemptsUsed` remains `0` across unlimited retries.
- **Post-fix Verification:** Transaction callback writes `attemptsUsed: nextAttempts` (and `status: "LOCKED"` when `nextAttempts >= maxAttempts`) and returns `{ ok: false, errorCode: "invalid-argument", ... }` without throwing. Firestore commits the state update, and `HttpsError` is thrown after `db.runTransaction` resolves.

### 2. Cross-Offer Reservation & Handover Hijacking (`backend/functions/src/index.ts` & `BaddelhaRepository.kt`)
- **Pre-fix Trace:** Caller supplies `offerId = "offer_A"` (targeting `listing_A`) alongside `listingId = "listing_B"`. Server/client transaction updates `listing_B` to `RESERVED` or `COMPLETED` without checking `offer.listingId === listingId` or `listing.reservedByOfferId === offerId`.
- **Post-fix Verification:** All three Cloud Functions (`acceptOfferAtomically`, `releaseReservationAtomically`, `confirmHandoverAtomically`) and all three client fallback transactions verify `offer.listingId == listingId` and `listing.reservedByOfferId == offerId`, rejecting mismatched payloads immediately. In addition, `BaddelhaRepository.isFunctionUnavailable(...)` restricts fallback strictly to `NOT_FOUND` / `UNIMPLEMENTED` / `UNAVAILABLE`.

### 3. Cross-User Fake Review Injection (`firestore.rules` & `firestore.test.js` Test 20)
- **Pre-fix Trace:** Authenticated verified user Bob (`bob_uid_002`) has a completed offer `offer_completed_1` with Alice (`alice_uid_001`). Bob writes `/reviews/offer_completed_1_bob_uid_002` with `revieweeId: charlie_uid_003` (unrelated user) or mismatched `listingId: "other_listing_id"`. Prior rules allowed the write.
- **Post-fix Verification:** Executed against the live local Firestore Rules Emulator (`firebase emulators:exec --only firestore --project demo-no-project 'FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js'`):
  - Bob reviewing unrelated user Charlie using `offer_completed_1` -> **DENIED (`PERMISSION_DENIED`)**.
  - Bob reviewing Alice with mismatched `listingId` -> **DENIED (`PERMISSION_DENIED`)**.
  - Outsider Charlie reviewing Alice using Alice & Bob's completed offer -> **DENIED (`PERMISSION_DENIED`)**.
  - Bob reviewing Alice on a `PENDING` offer -> **DENIED (`PERMISSION_DENIED`)**.
  - Bob reviewing Alice on `offer_completed_1` (`COMPLETED`, matching `listingId` and participants) -> **ALLOWED**.
  - Overall emulator suite: **20/20 tests passed, 0 failures, 0 rule-expression warnings**.

### 4. Release Build App Check Isolation (`app/build.gradle.kts` & `AppCheckConfig.kt`)
- **Pre-fix Trace:** `implementation(libs.firebase.appcheck.debug)` compiled the debug provider directly into release classes.
- **Post-fix Verification:** Changed to `debugImplementation(libs.firebase.appcheck.debug)` with reflective debug-only loading behind `if (BuildConfig.DEBUG)`. Executed `gradle :app:compileReleaseKotlin` -> **BUILD SUCCESSFUL**, proving release compilation succeeds with zero reference to the debug App Check artifact.

### 5. Deep Link & Arabic-Indic Safety Precheck (`MainActivity.kt`, `GeminiAiService.kt`, `SecurityArchitectureUnitTest.kt`)
- **Verification:** Executed `gradle :app:testDebugUnitTest --tests "com.example.ExampleUnitTest" --tests "com.example.SecurityArchitectureUnitTest"` -> **25/25 tests passed (9 + 16), 0 failures**:
  - `deepLinkValidator_acceptsValidLinksAndBlocksSchemeTraversalAndUnknownTypes`: Confirmed `http://baddelha.app/listing/item_42`, wrong hosts, `../admin` traversal, query-injected IDs, oversized IDs, and unknown notification types all return `null`, while valid `https://baddelha.app/listing/{id}` and `baddelha://listing/{id}` links succeed.
  - `localSafetyPrecheck_detectsArabicIndicPhoneNumbersAndNormalizesDigits`: Confirmed `"٠١٠١٢٣٤٥٦٧٨"` is normalized to `"01012345678"` and flagged with `containsPrivateContactInfo = true`.

---

## Pass 2 Independent QA Audit — Additional Fixes & Verification

10. **Non-Existent Document `get()` Failure Breaking New Chat Creation (`firestore.rules`, Critical)**
    - **Risk:** `allow get` on `chats/{chatId}`, `listings/{listingId}`, `offers/{offerId}`, `chats/{chatId}/messages/{messageId}`, `reviews/{reviewId}`, and `donation_requests/{requestId}` dereferenced `existing()` without checking `resource == null`. Because `BaddelhaRepository.ensureChatThread()` calls `chatRef.get().await()` before creating a new thread, every attempt to start a brand-new private chat failed with `PERMISSION_DENIED`, and opening a deleted listing deep link threw a permission error instead of not-found.
    - **Fix:** Added `resource == null || ...` on `allow get` for those marketplace collections while preserving strict participant/owner/moderation checks on existing documents and leaving `allow list` unchanged. Added regression tests #17 and #18 in `firestore.test.js` (22/22 passing in the local Firestore emulator) and re-deployed rules.

11. **Fail-Open Verification Bypass in `acceptOfferAtomically` (`backend/functions/src/index.ts`, High)**
    - **Risk:** When `users_private/{uid}` was missing, `acceptOfferAtomically` skipped verification completely instead of failing closed.
    - **Fix:** Enforced fail-closed verification matching `firestore.rules` (`isMarketplaceVerified()`), falling back to Firebase Auth `auth.getUser(uid)` requiring `emailVerified && !disabled` whenever `users_private/{uid}` does not exist.

12. **Unsafe Blind Batch Updates in `expireStaleReservations` (`backend/functions/src/index.ts`, High)**
    - **Risk:** Blind `batch.update` on referenced listings could fail the entire batch if a listing was deleted or accidentally reset an already `COMPLETED`/`REMOVED` listing back to `ACTIVE`.
    - **Fix:** Refactored each expired reservation release into a Firestore transaction verifying `status === "RESERVED" && reservedByOfferId === offerDoc.id` before unlocking each listing.

13. **SMS 2FA Sign-In Lockout, Phone+Password MFA Error Handling & Sign-Out Race (`SecurityAuthRepository.kt`, `SecurityViewModel.kt`, `AuthFlowScreens.kt`, `BaddelhaApp.kt`, Medium)**
    - **Fix:** Added `PhoneMultiFactorInfo` SMS challenge support to the sign-in MFA dialog alongside TOTP; mapped `FAILED_PRECONDITION` in `signInWithPhoneAndPassword` to a clear bilingual 2FA guidance message; cleared `_biometricLockRequired` and failed login attempts on instant phone verification and MFA sign-in; ensured `onUserSigningOut` completes local Keystore wipe before `signOutUser`; handled `NoCredentialException` in `AuthHelper.kt`; enabled `android:autoVerify="true"` on the HTTPS App Link filter; and aligned all notification/deep-link type allowlists (`LISTING`, `OFFER_COUNTERED`, `COUNTEROFFER`, `RESERVATION_RELEASED`) across Android, Firestore rules, and Cloud Functions.

