#!/usr/bin/env node
/**
 * Safe, zero-bypass, passwordless server-side CLI script to bind and activate the
 * EXCLUSIVE Super Admin account (mahmoudelbatal313@gmail.com) in a Firebase project.
 *
 * Security Guarantees:
 * - Never creates a default password or bypasses authentication.
 * - Refuses activation unless the account already exists in Firebase Auth.
 * - Refuses activation unless `emailVerified === true`.
 * - Refuses activation unless at least one MFA factor (TOTP) is enrolled.
 * - Removes any unauthorized/rogue documents in `admins/` and binds ONLY the verified UID.
 * - Writes an immutable record into `admin_audit_logs`.
 *
 * Usage (run locally by the project owner with Google Cloud Application Default Credentials
 * or GOOGLE_APPLICATION_CREDENTIALS pointing to the target Staging/Production service account):
 *
 *   GOOGLE_APPLICATION_CREDENTIALS=/secure/path/staging-sa.json \
 *   FIREBASE_PROJECT_ID=baddelha-staging \
 *   FIRESTORE_DATABASE_ID=ai-studio-android-8545a3a3-499a-4d2c-909f-3147d0559359 \
 *   node backend/functions/scripts/activate-super-admin.mjs
 */

import admin from "firebase-admin";
import { getFirestore, FieldValue } from "firebase-admin/firestore";

const EXCLUSIVE_SUPER_ADMIN_EMAIL = "mahmoudelbatal313@gmail.com";
const DEFAULT_DATABASE_ID = "ai-studio-android-8545a3a3-499a-4d2c-909f-3147d0559359";

async function main() {
  const projectId = (process.env.FIREBASE_PROJECT_ID || process.env.GCLOUD_PROJECT || "").trim();
  const databaseId = (process.env.FIRESTORE_DATABASE_ID || DEFAULT_DATABASE_ID).trim();

  if (!projectId) {
    console.error("ERROR: Set FIREBASE_PROJECT_ID explicitly (e.g. baddelha-staging) before running.");
    process.exit(1);
  }

  admin.initializeApp({ projectId });
  const auth = admin.auth();
  const db = databaseId === "(default)"
    ? getFirestore(admin.app())
    : getFirestore(admin.app(), databaseId);

  console.log(`[SuperAdmin Activation] Target Project: ${projectId} | Database: ${databaseId}`);

  // 1. Fetch existing user (never auto-create with a default password)
  let userRecord;
  try {
    userRecord = await auth.getUserByEmail(EXCLUSIVE_SUPER_ADMIN_EMAIL);
  } catch (err) {
    console.error(
      `DENIED: Account '${EXCLUSIVE_SUPER_ADMIN_EMAIL}' does not exist in Firebase Auth for project '${projectId}'.\n` +
      `Create the account first via Sign-In/Sign-Up in the app and verify the email.`
    );
    process.exit(1);
  }

  // 2. Verify emailVerified === true
  if (!userRecord.emailVerified) {
    console.error(
      `DENIED: Account '${EXCLUSIVE_SUPER_ADMIN_EMAIL}' (UID: ${userRecord.uid}) has NOT verified its email yet.\n` +
      `Complete email verification first, then re-run this script.`
    );
    process.exit(1);
  }

  // 3. Verify MFA is actually enrolled (TOTP recommended — zero SMS cost)
  const enrolledFactors = userRecord.multiFactor?.enrolledFactors || [];
  if (!enrolledFactors.some(f => f.factorId === "totp")) {
    console.error(
      `DENIED: Account '${EXCLUSIVE_SUPER_ADMIN_EMAIL}' (UID: ${userRecord.uid}) has NO enrolled MFA factors.\n` +
      `Enroll TOTP Authenticator from the app's Security Center first, then re-run this script.`
    );
    process.exit(1);
  }

  // 4. Set strict Custom Claims on Firebase Auth
  const existingClaims = userRecord.customClaims || {};
  await auth.setCustomUserClaims(userRecord.uid, {
    ...existingClaims,
    superAdmin: true,
    role: "super_admin",
    
  });

  // 5. Bind fixed UID in `admins/{uid}` and delete any unauthorized entries
  const adminsSnap = await db.collection("admins").get();
  const batch = db.batch();
  for (const doc of adminsSnap.docs) {
    if (doc.id !== userRecord.uid) {
      batch.delete(doc.ref);
    }
  }
  batch.set(
    db.collection("admins").doc(userRecord.uid),
    {
      uid: userRecord.uid,
      email: EXCLUSIVE_SUPER_ADMIN_EMAIL,
      role: "super_admin",
      mfaFactorCount: enrolledFactors.length,
      boundAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true }
  );
  batch.set(
    db.collection("admin_audit_logs").doc(),
    {
      adminUid: userRecord.uid,
      adminEmail: EXCLUSIVE_SUPER_ADMIN_EMAIL,
      action: "SERVER_CLI_ACTIVATE_SUPER_ADMIN",
      targetType: "ADMIN",
      targetId: userRecord.uid,
      details: `Bound exclusive Super Admin UID with ${enrolledFactors.length} MFA factor(s) on project ${projectId}.`,
      createdAt: FieldValue.serverTimestamp(),
    }
  );
  await batch.commit();

  // 6. Force refresh tokens so the admin must sign in fresh (with second factor) to receive claims
  await auth.revokeRefreshTokens(userRecord.uid);

  console.log("SUCCESS: Exclusive Super Admin activated and UID-bound cleanly.");
  console.log(`  Email:   ${EXCLUSIVE_SUPER_ADMIN_EMAIL}`);
  console.log(`  UID:     ${userRecord.uid}`);
  console.log(`  MFA:     ${enrolledFactors.map((f) => f.factorId).join(", ")}`);
  console.log("  Next:    Sign out and sign back in on the app (completing your second factor) to access Admin Panel.");
}

main().catch((err) => {
  console.error("Activation failed:", err);
  process.exit(1);
});
