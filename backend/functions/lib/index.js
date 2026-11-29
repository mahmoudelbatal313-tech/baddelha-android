"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
Object.defineProperty(exports, "__esModule", { value: true });
exports.readPrivateChatImage = exports.uploadPrivateChatImage = exports.adminReviewLocationRequest = exports.adminResolveSupportTicket = exports.adminSendPushNotification = exports.adminModerateListing = exports.adminManageUser = exports.bootstrapSuperAdminClaims = exports.onListingCreatedMatchAlerts = exports.getPublicCatalogPreview = exports.syncUserDisplayName = exports.expireStaleReservations = exports.confirmHandoverAtomically = exports.releaseReservationAtomically = exports.onNotificationCreated = exports.onReviewCreated = exports.acceptOfferAtomically = exports.cleanupExpiredOtpChallenges = exports.prepareAccountDeletion = exports.requestAccountRecovery = exports.notifyPasswordChanged = exports.syncMfaStatus = exports.revokeAllUserSessions = exports.revokeDeviceSession = exports.validateSessionStatus = exports.registerDeviceSession = exports.updateContactPhone = exports.resolvePhonePasswordLogin = exports.syncPhoneVerification = exports.verifyEmailOtp = exports.sendEmailOtp = void 0;
const crypto = __importStar(require("node:crypto"));
const admin = __importStar(require("firebase-admin"));
const firestore_1 = require("firebase-admin/firestore");
const https_1 = require("firebase-functions/v2/https");
const firestore_2 = require("firebase-functions/v2/firestore");
const scheduler_1 = require("firebase-functions/v2/scheduler");
const v2_1 = require("firebase-functions/v2");
const params_1 = require("firebase-functions/params");
(0, v2_1.setGlobalOptions)({ maxInstances: 5, minInstances: 0 });
admin.initializeApp();
const DATABASE_ID = process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-8545a3a3-499a-4d2c-909f-3147d0559359";
const db = (0, firestore_1.getFirestore)(admin.app(), DATABASE_ID);
const auth = admin.auth();
// ============================================================================
// SERVER-ONLY SECRET MANAGER CONFIGURATION (NEVER EXPOSED IN ANDROID APK)
// ============================================================================
const EMAIL_PROVIDER_API_KEY = (0, params_1.defineSecret)("EMAIL_PROVIDER_API_KEY");
const OTP_HMAC_SECRET = (0, params_1.defineSecret)("OTP_HMAC_SECRET");
// Supported providers: "resend" | "sendgrid" | "ses"
const EMAIL_PROVIDER = (0, params_1.defineString)("EMAIL_PROVIDER", { default: "resend" });
// Configure with your own verified sender domain via Firebase Functions env params before staging/production.
const EMAIL_FROM_ADDRESS = (0, params_1.defineString)("EMAIL_FROM_ADDRESS", {
    default: "no-reply@example.invalid",
});
const SES_REGION = (0, params_1.defineString)("SES_REGION", { default: "eu-west-1" });
const EGYPT_E164_REGEX = /^\+201[0125]\d{8}$/;
const EMAIL_REGEX = /^[a-z0-9._%+-]{1,64}@[a-z0-9.-]{1,190}\.[a-z]{2,24}$/;
const OTP_TTL_MS = 5 * 60 * 1000; // 5 minutes
const OTP_RESEND_COOLDOWN_MS = 60 * 1000; // 60 seconds
const OTP_MAX_ATTEMPTS = 5;
const FRESH_AUTH_MAX_AGE_SECONDS = 300; // 5 minutes for sensitive actions
const SESSION_TTL_MS = 30 * 24 * 60 * 60 * 1000; // 30 days
const DEFAULT_ADMIN_EMAIL = "mahmoudelbatal313@gmail.com";
// ============================================================================
// SECURITY PRIMITIVES: CRYPTO, RATE LIMITING, SESSION & AUDIT HELPERS
// ============================================================================
function computeOtpHmac(secret, challengeId, uid, email, purpose, otp) {
    const payload = `${challengeId}|${uid}|${email.toLowerCase()}|${purpose}|${otp}`;
    return crypto.createHmac("sha256", secret).update(payload).digest("hex");
}
function timingSafeHexEqual(a, b) {
    const bufA = Buffer.from(a, "hex");
    const bufB = Buffer.from(b, "hex");
    if (bufA.length === 0 || bufA.length !== bufB.length) {
        return false;
    }
    return crypto.timingSafeEqual(bufA, bufB);
}
function generateCryptoSixDigitOtp() {
    return crypto.randomInt(100000, 1000000).toString();
}
function maskEmail(email) {
    const [local, domain] = email.toLowerCase().split("@");
    if (!local || !domain)
        return "***";
    if (local.length <= 2)
        return `${local[0] || "*"}*@${domain}`;
    return `${local.slice(0, 2)}***${local.slice(-1)}@${domain}`;
}
function getCallerIpHash(request) {
    const forwarded = request.rawRequest?.headers?.["x-forwarded-for"];
    const rawIp = Array.isArray(forwarded)
        ? forwarded[0]
        : (forwarded || request.rawRequest?.ip || "unknown").split(",")[0].trim();
    return crypto.createHash("sha256").update(rawIp).digest("hex").slice(0, 24);
}
function requireAuth(request) {
    if (!request.auth?.uid) {
        throw new https_1.HttpsError("unauthenticated", "Authentication required.");
    }
    const firebase = request.auth.token.firebase;
    if (firebase?.sign_in_provider === "phone" || firebase?.sign_in_second_factor === "phone") {
        throw new https_1.HttpsError("permission-denied", "Phone sign-in is retired. Use email or TOTP.");
    }
    return { uid: request.auth.uid, token: request.auth.token };
}
const SES_REGION_REGEX = /^[a-z]{2}-[a-z]+-\d$/;
const SAFE_BATCH_LIMIT = 400;
async function commitBatchOps(ops) {
    for (let i = 0; i < ops.length; i += SAFE_BATCH_LIMIT) {
        const chunk = ops.slice(i, i + SAFE_BATCH_LIMIT);
        const batch = db.batch();
        for (const op of chunk) {
            op(batch);
        }
        await batch.commit();
    }
}
function requireFreshAuth(request) {
    const { token } = requireAuth(request);
    const authTime = typeof token.auth_time === "number" ? token.auth_time : 0;
    const ageSeconds = Math.floor(Date.now() / 1000) - authTime;
    if (ageSeconds > FRESH_AUTH_MAX_AGE_SECONDS) {
        throw new https_1.HttpsError("failed-precondition", "يتطلب هذا الإجراء الحساس إعادة تأكيد هويتك حديثاً.");
    }
}
async function enforceRateLimit(bucketKey, maxRequests, windowMs) {
    const safeKey = crypto.createHash("sha256").update(bucketKey).digest("hex");
    const ref = db.collection("rate_limits").doc(safeKey);
    const nowMs = Date.now();
    await db.runTransaction(async (tx) => {
        const snap = await tx.get(ref);
        const data = snap.data();
        const windowStartMs = typeof data?.windowStartMs === "number" ? data.windowStartMs : 0;
        const count = typeof data?.count === "number" ? data.count : 0;
        if (nowMs - windowStartMs > windowMs) {
            tx.set(ref, {
                windowStartMs: nowMs,
                count: 1,
                expiresAt: firestore_1.Timestamp.fromMillis(nowMs + windowMs),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            return;
        }
        if (count >= maxRequests) {
            throw new https_1.HttpsError("resource-exhausted", "تم تجاوز الحد المسموح من المحاولات. يُرجى الانتظار ثم المحاولة مرة أخرى.");
        }
        tx.update(ref, {
            count: count + 1,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
    });
}
async function writeSecurityEventAndAudit(params) {
    const batch = db.batch();
    const eventRef = db.collection("security_events").doc();
    batch.set(eventRef, {
        userId: params.userId,
        eventType: params.eventType,
        titleAr: params.titleAr,
        titleEn: params.titleEn,
        detailsAr: params.detailsAr,
        detailsEn: params.detailsEn,
        deviceModel: params.deviceModel || "BADDELHA Android",
        approximateRegion: params.approximateRegion || "Egypt",
        severity: params.severity || "INFO",
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    const auditRef = db.collection("security_audit_logs").doc();
    batch.set(auditRef, {
        userId: params.userId,
        eventType: params.eventType,
        severity: params.severity || "INFO",
        ipHash: params.ipHash || "",
        detailsEn: params.detailsEn,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    await batch.commit();
}
async function syncCustomClaimsAndTrust(uid) {
    const userRecord = await auth.getUser(uid);
    const emailVerified = Boolean(userRecord.emailVerified);
    const phoneVerified = Boolean(userRecord.phoneNumber && EGYPT_E164_REGEX.test(userRecord.phoneNumber));
    const privateRecord = (await db.collection("users_private").doc(uid).get()).data();
    if (!privateRecord)
        throw new https_1.HttpsError("failed-precondition", "Account profile missing.");
    const binding = (await db.collection("admins").doc(uid).get()).data();
    const isAdminUser = userRecord.email === DEFAULT_ADMIN_EMAIL && emailVerified &&
        userRecord.customClaims?.superAdmin === true && binding?.email === DEFAULT_ADMIN_EMAIL && binding?.role === "super_admin";
    const mfaFactors = userRecord.multiFactor?.enrolledFactors ?? [];
    const mfaEnrolled = mfaFactors.length > 0;
    const marketplaceVerified = emailVerified && privateRecord?.accountStatus === "ACTIVE" && !userRecord.disabled;
    const trustLevel = isAdminUser
        ? "ADMIN"
        : marketplaceVerified
            ? "VERIFIED"
            : emailVerified || phoneVerified
                ? "PARTIAL"
                : "UNVERIFIED";
    await auth.setCustomUserClaims(uid, {
        ...(userRecord.customClaims || {}),
        emailVerified,
        phoneVerified,
        marketplaceVerified,
        mfaEnrolled,
        admin: isAdminUser,
    });
    await db
        .collection("users_private")
        .doc(uid)
        .set({
        userId: uid,
        email: (userRecord.email || "").toLowerCase(),
        phoneE164: privateRecord?.phoneE164 || userRecord.phoneNumber || "",
        emailVerified,
        phoneVerified,
        trustLevel,
        isAdmin: isAdminUser,
        adminMfaRequired: isAdminUser,
        linkedProviders: userRecord.providerData.map((p) => p.providerId),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    await db
        .collection("security_settings")
        .doc(uid)
        .set({
        userId: uid,
        mfaEnrolled,
        mfaMethods: mfaFactors.map((f) => f.factorId),
        mfaRequired: isAdminUser,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    const publicRef = db.collection("public_profiles").doc(uid);
    if ((await publicRef.get()).exists)
        await publicRef.update({ verified: marketplaceVerified, updatedAt: firestore_1.FieldValue.serverTimestamp() });
    return { emailVerified, phoneVerified };
}
// ============================================================================
// REAL TRANSACTIONAL EMAIL DISPATCH (RESEND / SENDGRID / AMAZON SES)
// ============================================================================
async function sendTransactionalEmail(params) {
    const apiKey = EMAIL_PROVIDER_API_KEY.value();
    if (!apiKey || apiKey.trim().length < 8) {
        throw new https_1.HttpsError("failed-precondition", "مزود البريد الإلكتروني غير مهيّأ بعد في Secret Manager (EMAIL_PROVIDER_API_KEY).");
    }
    await enforceRateLimit("transactional_email_global", 500, 24 * 60 * 60 * 1000);
    const provider = EMAIL_PROVIDER.value().toLowerCase().trim();
    const from = EMAIL_FROM_ADDRESS.value().trim();
    if (provider === "sendgrid") {
        const resp = await fetch("https://api.sendgrid.com/v3/mail/send", {
            method: "POST",
            headers: {
                Authorization: `Bearer ${apiKey}`,
                "Content-Type": "application/json",
            },
            body: JSON.stringify({
                personalizations: [{ to: [{ email: params.to }] }],
                from: { email: from, name: "بدّلها | BADDELHA" },
                subject: params.subject,
                content: [{ type: "text/plain", value: params.textBody }],
            }),
        });
        if (!resp.ok) {
            throw new https_1.HttpsError("internal", "تعذّر إرسال البريد عبر SendGrid.");
        }
        return;
    }
    if (provider === "ses") {
        // Expects an HTTPS relay or AWS SES v2 endpoint token when configured for SES
        const region = SES_REGION.value().trim();
        if (!SES_REGION_REGEX.test(region)) {
            throw new https_1.HttpsError("failed-precondition", "Invalid SES_REGION configuration.");
        }
        const resp = await fetch(`https://email.${region}.amazonaws.com/v2/email/outbound-emails`, {
            method: "POST",
            headers: {
                Authorization: `Bearer ${apiKey}`,
                "Content-Type": "application/json",
            },
            body: JSON.stringify({
                FromEmailAddress: from,
                Destination: { ToAddresses: [params.to] },
                Content: {
                    Simple: {
                        Subject: { Data: params.subject, Charset: "UTF-8" },
                        Body: { Text: { Data: params.textBody, Charset: "UTF-8" } },
                    },
                },
            }),
        });
        if (!resp.ok) {
            throw new https_1.HttpsError("internal", "تعذّر إرسال البريد عبر Amazon SES.");
        }
        return;
    }
    // Default: Resend
    const resp = await fetch("https://api.resend.com/emails", {
        method: "POST",
        signal: AbortSignal.timeout(15000),
        headers: {
            Authorization: `Bearer ${apiKey}`,
            "Content-Type": "application/json",
        },
        body: JSON.stringify({
            from: `بدّلها BADDELHA <${from}>`,
            to: [params.to],
            subject: params.subject,
            text: params.textBody,
        }),
    });
    if (!resp.ok) {
        throw new https_1.HttpsError("internal", "تعذّر إرسال رسالة التحقق عبر مزود البريد الإلكتروني.");
    }
}
// ============================================================================
// 1. EMAIL OTP VERIFICATION (6 DIGITS, HMAC-SHA256, 5 MIN TTL, SINGLE-USE)
// ============================================================================
exports.sendEmailOtp = (0, https_1.onCall)({
    enforceAppCheck: true,
    secrets: [EMAIL_PROVIDER_API_KEY, OTP_HMAC_SECRET],
}, async (request) => {
    const { uid } = requireAuth(request);
    const data = (request.data ?? {});
    const purpose = data.purpose || "email_verification";
    if (!["email_verification", "account_recovery", "email_change"].includes(purpose)) {
        throw new https_1.HttpsError("invalid-argument", "Invalid OTP purpose.");
    }
    const deviceId = String(data.deviceId || "unknown").slice(0, 128);
    const ipHash = getCallerIpHash(request);
    // Per-account, per-device, and per-IP rate limiting
    await enforceRateLimit(`otp_send_uid_${uid}`, 6, 15 * 60 * 1000);
    await enforceRateLimit(`otp_send_dev_${deviceId}`, 10, 15 * 60 * 1000);
    await enforceRateLimit(`otp_send_ip_${ipHash}`, 20, 15 * 60 * 1000);
    const userRecord = await auth.getUser(uid);
    const profile = (await db.collection("users_private").doc(uid).get()).data();
    if (!profile || profile.accountStatus !== "ACTIVE")
        throw new https_1.HttpsError("failed-precondition", "Account profile is not ready.");
    if (userRecord.disabled)
        throw new https_1.HttpsError("permission-denied", "Inactive account.");
    if (purpose === "email_change" && !data.email)
        throw new https_1.HttpsError("invalid-argument", "New email required.");
    if (purpose === "email_change" && userRecord.email === DEFAULT_ADMIN_EMAIL)
        throw new https_1.HttpsError("permission-denied", "Admin email is immutable.");
    let targetEmail = (userRecord.email || "").toLowerCase();
    if (purpose === "email_change" && data.email) {
        requireFreshAuth(request);
        const requested = data.email.trim().toLowerCase();
        if (!EMAIL_REGEX.test(requested)) {
            throw new https_1.HttpsError("invalid-argument", "صيغة البريد الإلكتروني غير صالحة.");
        }
        targetEmail = requested;
    }
    if (!EMAIL_REGEX.test(targetEmail)) {
        throw new https_1.HttpsError("failed-precondition", "لا يوجد بريد إلكتروني صالح مرتبط بالحساب.");
    }
    // 60-second resend cooldown + invalidate all previous active challenges
    const nowMs = Date.now();
    const challengeId = `otp_${crypto.randomBytes(16).toString("hex")}`;
    const otpCode = generateCryptoSixDigitOtp(); // NEVER LOGGED
    const hmacSecret = OTP_HMAC_SECRET.value();
    if (!hmacSecret || hmacSecret.length < 16) {
        throw new https_1.HttpsError("failed-precondition", "مفتاح التوقيع OTP_HMAC_SECRET غير مهيّأ في Secret Manager.");
    }
    const otpHmac = computeOtpHmac(hmacSecret, challengeId, uid, targetEmail, purpose, otpCode);
    const expiresAtMillis = nowMs + OTP_TTL_MS;
    const resendAvailableAtMillis = nowMs + OTP_RESEND_COOLDOWN_MS;
    const lockRef = db.collection("otp_send_locks").doc(`${uid}_${purpose}`);
    const challengeRef = db.collection("otp_challenges").doc(challengeId);
    await db.runTransaction(async (tx) => {
        const lock = (await tx.get(lockRef)).data();
        if (Number(lock?.resendAt || 0) > Date.now())
            throw new https_1.HttpsError("resource-exhausted", "Wait 60 seconds before resending.");
        tx.set(lockRef, { challengeId, resendAt: resendAvailableAtMillis, expiresAt: firestore_1.Timestamp.fromMillis(expiresAtMillis) });
        tx.set(challengeRef, {
            challengeId, uid, email: targetEmail, sourceEmail: (userRecord.email || "").toLowerCase(), purpose, otpHmac, deviceId, ipHash,
            status: "ACTIVE", attemptsUsed: 0, maxAttempts: OTP_MAX_ATTEMPTS,
            expiresAt: firestore_1.Timestamp.fromMillis(expiresAtMillis), expiresAtMillis, resendAvailableAtMillis,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        });
    });
    // Send exact required Arabic OTP email; if provider fails, reset cooldown so user can retry
    const subject = "رمز التحقق من حسابك في بدّلها";
    const textBody = `رمز التحقق الخاص بحسابك هو: ${otpCode}\n\nالرمز صالح لمدة 5 دقائق.\nلا تشارك هذا الرمز مع أي شخص.`;
    try {
        await sendTransactionalEmail({ to: targetEmail, subject, textBody });
    }
    catch (err) {
        await db
            .collection("otp_challenges")
            .doc(challengeId)
            .update({
            status: "DELIVERY_FAILED",
            resendAvailableAtMillis: 0,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        })
            .catch(() => undefined);
        await db.runTransaction(async (tx) => {
            const lock = (await tx.get(lockRef)).data();
            if (lock?.challengeId === challengeId)
                tx.update(lockRef, { resendAt: 0 });
        }).catch(() => undefined);
        throw err;
    }
    await writeSecurityEventAndAudit({
        userId: uid,
        eventType: "EMAIL_OTP_SENT",
        titleAr: "إرسال رمز تحقق للبريد الإلكتروني",
        titleEn: "Email verification code sent",
        detailsAr: `تم إرسال رمز تحقق مكون من 6 أرقام إلى ${maskEmail(targetEmail)}.`,
        detailsEn: `6-digit verification code sent to ${maskEmail(targetEmail)}.`,
        ipHash,
    });
    return {
        challengeId,
        emailMasked: maskEmail(targetEmail),
        expiresAtMillis,
        resendAvailableAtMillis,
        attemptsRemaining: OTP_MAX_ATTEMPTS,
    };
});
exports.verifyEmailOtp = (0, https_1.onCall)({
    enforceAppCheck: true,
    secrets: [OTP_HMAC_SECRET, EMAIL_PROVIDER_API_KEY],
}, async (request) => {
    const { uid } = requireAuth(request);
    const data = (request.data ?? {});
    const challengeId = String(data.challengeId || "").trim();
    const otp = String(data.otp || "").replace(/\D/g, "");
    const purpose = String(data.purpose || "email_verification");
    const ipHash = getCallerIpHash(request);
    if (!/^otp_[a-f0-9]{32}$/.test(challengeId) || otp.length !== 6) {
        throw new https_1.HttpsError("invalid-argument", "أدخل رمز تحقق صحيح مكون من 6 أرقام.");
    }
    await enforceRateLimit(`otp_verify_uid_${uid}`, 15, 15 * 60 * 1000);
    await enforceRateLimit(`otp_verify_ip_${ipHash}`, 30, 15 * 60 * 1000);
    const hmacSecret = OTP_HMAC_SECRET.value();
    if (!["email_verification", "email_change", "account_recovery"].includes(purpose))
        throw new https_1.HttpsError("invalid-argument", "Invalid purpose.");
    if (purpose === "email_change")
        requireFreshAuth(request);
    const current = await auth.getUser(uid);
    if (current.disabled || (purpose === "email_change" && current.email === DEFAULT_ADMIN_EMAIL))
        throw new https_1.HttpsError("permission-denied", "Not allowed.");
    const currentEmail = (current.email || "").toLowerCase();
    const challengeRef = db.collection("otp_challenges").doc(challengeId);
    const lockRef = db.collection("otp_send_locks").doc(`${uid}_${purpose}`);
    const txResult = await db.runTransaction(async (tx) => {
        const snap = await tx.get(challengeRef);
        const lock = (await tx.get(lockRef)).data();
        if (!snap.exists) {
            return {
                ok: false,
                code: "failed-precondition",
                message: "رمز التحقق غير صالح أو منتهي الصلاحية.",
            };
        }
        const ch = snap.data();
        if (ch.uid !== uid || ch.purpose !== purpose || lock?.challengeId !== challengeId || ch.sourceEmail !== currentEmail || (purpose !== "email_change" && ch.email !== currentEmail)) {
            return {
                ok: false,
                code: "permission-denied",
                message: "رمز التحقق غير مرتبط بهذا الحساب.",
            };
        }
        if (ch.status !== "ACTIVE" || ch.consumedAt) {
            return {
                ok: false,
                code: "failed-precondition",
                message: "تم استخدام هذا الرمز مسبقاً أو تم إلغاؤه.",
            };
        }
        if (Date.now() > Number(ch.expiresAtMillis || 0)) {
            tx.update(challengeRef, { status: "EXPIRED" });
            return {
                ok: false,
                code: "deadline-exceeded",
                message: "انتهت صلاحية رمز التحقق (5 دقائق). اطلب رمزاً جديداً.",
            };
        }
        const attemptsUsed = Number(ch.attemptsUsed || 0);
        const maxAttempts = Number(ch.maxAttempts || OTP_MAX_ATTEMPTS);
        if (attemptsUsed >= maxAttempts) {
            tx.update(challengeRef, { status: "LOCKED" });
            return {
                ok: false,
                code: "resource-exhausted",
                message: "تم استنفاد الحد الأقصى لمحاولات التحقق (5 محاولات). اطلب رمزاً جديداً.",
            };
        }
        const expectedHmac = computeOtpHmac(hmacSecret, challengeId, uid, ch.email, purpose, otp);
        const isMatch = timingSafeHexEqual(expectedHmac, String(ch.otpHmac || ""));
        if (!isMatch) {
            const nextAttempts = attemptsUsed + 1;
            tx.update(challengeRef, {
                attemptsUsed: nextAttempts,
                status: nextAttempts >= maxAttempts ? "LOCKED" : "ACTIVE",
            });
            const remaining = Math.max(0, maxAttempts - nextAttempts);
            return {
                ok: false,
                code: "invalid-argument",
                message: `رمز التحقق غير صحيح. المحاولات المتبقية: ${remaining}`,
            };
        }
        // Single-use atomic consumption (prevents replay attacks)
        tx.update(challengeRef, {
            status: "CONSUMED",
            attemptsUsed: attemptsUsed + 1,
            consumedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        return { ok: true, verifiedEmail: String(ch.email) };
    });
    if (!txResult.ok) {
        throw new https_1.HttpsError(txResult.code, txResult.message);
    }
    const verifiedEmail = txResult.verifiedEmail;
    const latestUser = await auth.getUser(uid);
    if (latestUser.disabled || (latestUser.email || "").toLowerCase() !== currentEmail)
        throw new https_1.HttpsError("failed-precondition", "Email changed. Request a new code.");
    // Trusted backend marks email verified in Firebase Auth & Firestore
    let previousEmail = "";
    if (purpose === "email_change" && verifiedEmail) {
        const prevRecord = await auth.getUser(uid);
        previousEmail = (prevRecord.email || "").toLowerCase();
        await auth.updateUser(uid, { email: verifiedEmail, emailVerified: true });
        await db.collection("users").doc(uid).set({ email: verifiedEmail, updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true });
        if (previousEmail && previousEmail !== verifiedEmail && EMAIL_PROVIDER_API_KEY.value()) {
            await sendTransactionalEmail({
                to: previousEmail,
                subject: "تنبيه أمني: تم تغيير البريد الإلكتروني لحسابك في بدّلها",
                textBody: `تم تغيير البريد الإلكتروني المرتبط بحسابك في بدّلها إلى ${maskEmail(verifiedEmail)}.\n\nإذا لم تقم أنت بهذا التغيير، استخدم استعادة الحساب فوراً وأنهِ جميع الجلسات.`,
            }).catch(() => undefined);
        }
    }
    else {
        await auth.updateUser(uid, { email: verifiedEmail, emailVerified: true });
    }
    await syncCustomClaimsAndTrust(uid);
    await writeSecurityEventAndAudit({
        userId: uid,
        eventType: purpose === "email_change" ? "EMAIL_CHANGED" : "EMAIL_VERIFIED",
        titleAr: purpose === "email_change" ? "تم تغيير البريد الإلكتروني بنجاح" : "تم تأكيد البريد الإلكتروني بنجاح",
        titleEn: purpose === "email_change" ? "Email changed successfully" : "Email verified successfully",
        detailsAr: `تم التحقق من ${maskEmail(verifiedEmail)} بنجاح.`,
        detailsEn: `Verified ${maskEmail(verifiedEmail)} via single-use OTP.`,
        severity: purpose === "email_change" ? "WARNING" : "INFO",
        ipHash,
    });
    return { verified: true, emailMasked: maskEmail(verifiedEmail) };
});
// ============================================================================
// 2. PHONE VERIFICATION SYNC (BACKEND VERIFIES LINKED FIREBASE PHONE AUTH)
// ============================================================================
exports.syncPhoneVerification = (0, https_1.onCall)({ enforceAppCheck: true }, async () => {
    throw new https_1.HttpsError("failed-precondition", "Phone authentication is retired. Use email.");
});
exports.resolvePhonePasswordLogin = (0, https_1.onCall)({ enforceAppCheck: true }, async () => {
    throw new https_1.HttpsError("failed-precondition", "Sign in with your registered email instead.");
});
exports.updateContactPhone = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = requireAuth(request);
    requireFreshAuth(request);
    const user = await auth.getUser(uid);
    const phone = String(request.data?.phoneE164 || "");
    if (!EGYPT_E164_REGEX.test(phone))
        throw new https_1.HttpsError("invalid-argument", "Invalid Egyptian mobile number.");
    if (!user.emailVerified || user.disabled)
        throw new https_1.HttpsError("permission-denied", "Verify your email first.");
    await enforceRateLimit(`contact_${uid}`, 5, 60 * 60 * 1000);
    const ref = db.collection("users_private").doc(uid);
    await db.runTransaction(async (tx) => {
        const snap = await tx.get(ref);
        if (snap.data()?.accountStatus !== "ACTIVE")
            throw new https_1.HttpsError("permission-denied", "Inactive account.");
        tx.update(ref, { phoneE164: phone, phoneVerified: false, updatedAt: firestore_1.FieldValue.serverTimestamp() });
    });
    return { updated: true };
});
// ============================================================================
// 4. DEVICE REGISTRY, SESSION VALIDATION & REMOTE / GLOBAL REVOCATION
// ============================================================================
exports.registerDeviceSession = (0, https_1.onCall)({
    enforceAppCheck: true,
    secrets: [EMAIL_PROVIDER_API_KEY],
}, async (request) => {
    const { uid } = requireAuth(request);
    const data = (request.data ?? {});
    const deviceId = String(data.deviceId || "").trim().slice(0, 128);
    if (deviceId.length < 8) {
        throw new https_1.HttpsError("invalid-argument", "Invalid device installation ID.");
    }
    await enforceRateLimit(`session_register_${uid}`, 15, 60 * 60 * 1000);
    const deviceModel = String(data.deviceModel || "Android Device").slice(0, 80);
    const androidVersion = String(data.androidVersion || "Android").slice(0, 60);
    const approximateRegion = String(data.approximateRegion || "Egypt").slice(0, 60);
    const authMethod = String(data.authMethod || "password").slice(0, 40);
    const ipHash = getCallerIpHash(request);
    const deviceDocId = `${uid}_${deviceId}`;
    const deviceRef = db.collection("trusted_devices").doc(deviceDocId);
    const settingsSnap = await db.collection("security_settings").doc(uid).get();
    const sessionVersion = Number(settingsSnap.data()?.sessionVersion || 1);
    const newDeviceAlerts = settingsSnap.data()?.newDeviceAlerts !== false;
    const existingDevice = await deviceRef.get();
    const isNewDevice = !existingDevice.exists;
    await deviceRef.set({
        userId: uid,
        deviceId,
        deviceName: deviceModel,
        deviceModel,
        androidVersion,
        approximateRegion,
        biometricEnrolled: existingDevice.data()?.biometricEnrolled === true,
        trusted: true,
        status: "ACTIVE",
        firstSeenAt: existingDevice.exists
            ? existingDevice.data()?.firstSeenAt || firestore_1.FieldValue.serverTimestamp()
            : firestore_1.FieldValue.serverTimestamp(),
        lastActiveAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    const sessionId = `sess_${crypto.randomBytes(12).toString("hex")}`;
    await db.collection("session_registry").doc(sessionId).set({
        userId: uid,
        deviceId,
        deviceName: deviceModel,
        androidVersion,
        approximateRegion,
        authMethod,
        status: "ACTIVE",
        sessionVersion,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
        lastActiveAt: firestore_1.FieldValue.serverTimestamp(),
        expiresAt: firestore_1.Timestamp.fromMillis(Date.now() + SESSION_TTL_MS),
    });
    await writeSecurityEventAndAudit({
        userId: uid,
        eventType: isNewDevice ? "NEW_DEVICE_LOGIN" : "DEVICE_LOGIN",
        titleAr: isNewDevice ? "تنبيه: تسجيل دخول من جهاز جديد" : "تسجيل دخول ناجح",
        titleEn: isNewDevice ? "Alert: New device sign-in" : "Successful sign-in",
        detailsAr: `الجهاز: ${deviceModel} (${androidVersion}) - المنطقة: ${approximateRegion}`,
        detailsEn: `Device: ${deviceModel} (${androidVersion}) - Region: ${approximateRegion}`,
        deviceModel,
        approximateRegion,
        severity: isNewDevice ? "WARNING" : "INFO",
        ipHash,
    });
    // Notify user via email on new device login if configured
    if (isNewDevice && newDeviceAlerts) {
        const userRecord = await auth.getUser(uid);
        if (userRecord.email && EMAIL_PROVIDER_API_KEY.value()) {
            await sendTransactionalEmail({
                to: userRecord.email,
                subject: "تنبيه أمني: تسجيل دخول من جهاز جديد في بدّلها",
                textBody: `تم تسجيل الدخول إلى حسابك في بدّلها من جهاز جديد:\nالجهاز: ${deviceModel}\nالنظام: ${androidVersion}\nالمنطقة التقريبية: ${approximateRegion}\n\nإذا لم تكن أنت، افتح مركز الأمان واختر "تسجيل الخروج من جميع الأجهزة" وغيّر كلمة المرور فوراً.`,
            }).catch(() => undefined);
        }
    }
    return { sessionId, isNewDevice, sessionVersion };
});
exports.validateSessionStatus = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = requireAuth(request);
    const data = (request.data ?? {});
    const sessionId = String(data.sessionId || "").trim();
    if (!sessionId)
        return { active: false, reason: "SESSION_ID_MISSING" };
    const snap = await db.collection("session_registry").doc(sessionId).get();
    if (!snap.exists) {
        return { active: false, reason: "SESSION_NOT_FOUND" };
    }
    const session = snap.data();
    if (session.userId !== uid) {
        throw new https_1.HttpsError("permission-denied", "Session ownership mismatch.");
    }
    if (session.status !== "ACTIVE") {
        return { active: false, reason: "SESSION_REVOKED" };
    }
    const expiresAt = session.expiresAt;
    if (expiresAt && expiresAt.toMillis() < Date.now()) {
        await snap.ref.update({ status: "EXPIRED" });
        return { active: false, reason: "SESSION_EXPIRED" };
    }
    const settingsSnap = await db.collection("security_settings").doc(uid).get();
    const currentVersion = Number(settingsSnap.data()?.sessionVersion || 1);
    if (Number(session.sessionVersion || 1) < currentVersion) {
        await snap.ref.update({ status: "REVOKED", revokedAt: firestore_1.FieldValue.serverTimestamp() });
        return { active: false, reason: "GLOBAL_SESSION_REVOKED" };
    }
    await snap.ref.update({ lastActiveAt: firestore_1.FieldValue.serverTimestamp() });
    return { active: true };
});
exports.revokeDeviceSession = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = requireAuth(request);
    const ipHash = getCallerIpHash(request);
    const data = (request.data ?? {});
    const sessionId = String(data.sessionId || "").trim();
    const deviceId = String(data.deviceId || "").trim();
    if (!sessionId && !deviceId) {
        throw new https_1.HttpsError("invalid-argument", "sessionId or deviceId is required.");
    }
    const batch = db.batch();
    if (sessionId) {
        const sessRef = db.collection("session_registry").doc(sessionId);
        const sessSnap = await sessRef.get();
        if (sessSnap.exists && sessSnap.data()?.userId === uid) {
            batch.update(sessRef, {
                status: "REVOKED",
                revokedAt: firestore_1.FieldValue.serverTimestamp(),
            });
        }
    }
    if (deviceId) {
        const devRef = db.collection("trusted_devices").doc(`${uid}_${deviceId}`);
        const devSnap = await devRef.get();
        if (devSnap.exists && devSnap.data()?.userId === uid) {
            batch.update(devRef, {
                status: "REVOKED",
                trusted: false,
                biometricEnrolled: false,
                revokedAt: firestore_1.FieldValue.serverTimestamp(),
            });
        }
        const devSessions = await db
            .collection("session_registry")
            .where("userId", "==", uid)
            .where("deviceId", "==", deviceId)
            .where("status", "==", "ACTIVE")
            .get();
        for (const s of devSessions.docs) {
            batch.update(s.ref, { status: "REVOKED", revokedAt: firestore_1.FieldValue.serverTimestamp() });
        }
    }
    await batch.commit();
    await writeSecurityEventAndAudit({
        userId: uid,
        eventType: "SESSION_REVOKED_REMOTE",
        titleAr: "إنهاء جلسة جهاز عن بُعد",
        titleEn: "Remote device session revoked",
        detailsAr: "تم إنهاء جلسة الجهاز وإلغاء الثقة به من الخادم.",
        detailsEn: `Revoked session ${sessionId || deviceId} server-side.`,
        severity: "WARNING",
        ipHash,
    });
    return { revoked: true };
});
exports.revokeAllUserSessions = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = requireAuth(request);
    const ipHash = getCallerIpHash(request);
    // Authoritative global Firebase refresh token revocation
    await auth.revokeRefreshTokens(uid);
    const settingsRef = db.collection("security_settings").doc(uid);
    await settingsRef.set({
        userId: uid,
        sessionVersion: firestore_1.FieldValue.increment(1),
        biometricEnabledOnAnyDevice: false,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    const activeSessions = await db
        .collection("session_registry")
        .where("userId", "==", uid)
        .where("status", "==", "ACTIVE")
        .get();
    const activeDevices = await db
        .collection("trusted_devices")
        .where("userId", "==", uid)
        .where("status", "==", "ACTIVE")
        .get();
    const ops = [];
    for (const doc of activeSessions.docs) {
        ops.push((b) => b.update(doc.ref, { status: "REVOKED", revokedAt: firestore_1.FieldValue.serverTimestamp() }));
    }
    for (const doc of activeDevices.docs) {
        ops.push((b) => b.update(doc.ref, {
            status: "REVOKED",
            trusted: false,
            biometricEnrolled: false,
            revokedAt: firestore_1.FieldValue.serverTimestamp(),
        }));
    }
    await commitBatchOps(ops);
    await writeSecurityEventAndAudit({
        userId: uid,
        eventType: "GLOBAL_LOGOUT",
        titleAr: "تسجيل الخروج من جميع الأجهزة",
        titleEn: "Signed out of all devices",
        detailsAr: "تم إلغاء جميع رموز الجلسات وإيقاف الدخول بالبصمة على كل الأجهزة.",
        detailsEn: "Revoked all Firebase refresh tokens and active device sessions.",
        severity: "CRITICAL",
        ipHash,
    });
    return { revokedAll: true };
});
// ============================================================================
// 5. MFA SYNC, PASSWORD NOTIFICATION, ACCOUNT RECOVERY & DELETION
// ============================================================================
exports.syncMfaStatus = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = requireAuth(request);
    const ipHash = getCallerIpHash(request);
    const status = await syncCustomClaimsAndTrust(uid);
    await writeSecurityEventAndAudit({
        userId: uid,
        eventType: "MFA_STATUS_UPDATED",
        titleAr: "تحديث إعدادات التحقق بخطوتين",
        titleEn: "Two-factor authentication updated",
        detailsAr: "تمت مزامنة وسائل التحقق الثنائي مع حسابك.",
        detailsEn: "Synchronized Identity Platform MFA status.",
        ipHash,
    });
    return status;
});
exports.notifyPasswordChanged = (0, https_1.onCall)({
    enforceAppCheck: true,
    secrets: [EMAIL_PROVIDER_API_KEY],
}, async (request) => {
    const { uid } = requireAuth(request);
    requireFreshAuth(request);
    const ipHash = getCallerIpHash(request);
    const revokeOther = Boolean(request.data?.revokeOtherSessions);
    if (revokeOther) {
        await auth.revokeRefreshTokens(uid);
        await db.collection("security_settings").doc(uid).set({
            sessionVersion: firestore_1.FieldValue.increment(1),
            passwordUpdatedAt: firestore_1.FieldValue.serverTimestamp(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
    }
    else {
        await db.collection("security_settings").doc(uid).set({
            passwordUpdatedAt: firestore_1.FieldValue.serverTimestamp(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
    }
    const userRecord = await auth.getUser(uid);
    if (userRecord.email && EMAIL_PROVIDER_API_KEY.value()) {
        await sendTransactionalEmail({
            to: userRecord.email,
            subject: "تأكيد تغيير كلمة المرور في بدّلها",
            textBody: "تم تغيير كلمة المرور الخاصة بحسابك في بدّلها بنجاح.\n\nإذا لم تقم أنت بهذا التغيير، استخدم استعادة الحساب فوراً وأنهِ جميع الجلسات.",
        }).catch(() => undefined);
    }
    await writeSecurityEventAndAudit({
        userId: uid,
        eventType: "PASSWORD_CHANGED",
        titleAr: "تم تغيير كلمة المرور",
        titleEn: "Password changed",
        detailsAr: revokeOther
            ? "تم تغيير كلمة المرور وإنهاء جميع الجلسات الأخرى."
            : "تم تحديث كلمة المرور بنجاح بعد إعادة تأكيد الهوية.",
        detailsEn: "Password updated after fresh reauthentication.",
        severity: "WARNING",
        ipHash,
    });
    return { notified: true };
});
exports.requestAccountRecovery = (0, https_1.onCall)({
    enforceAppCheck: true,
    secrets: [EMAIL_PROVIDER_API_KEY],
}, async (request) => {
    const data = (request.data ?? {});
    const email = String(data.email || "").trim().toLowerCase();
    const deviceId = String(data.deviceId || "unknown").slice(0, 128);
    const ipHash = getCallerIpHash(request);
    await enforceRateLimit(`recovery_ip_${ipHash}`, 5, 60 * 60 * 1000);
    await enforceRateLimit(`recovery_dev_${deviceId}`, 5, 60 * 60 * 1000);
    if (!EMAIL_REGEX.test(email)) {
        return { accepted: true }; // Anti-enumeration
    }
    try {
        const userRecord = await auth.getUserByEmail(email);
        // Only revoke active sessions immediately if the caller is ALREADY authenticated as this user;
        // unauthenticated requests cannot force-logout arbitrary accounts (prevents DoS).
        const callerOwnsAccount = request.auth?.uid === userRecord.uid;
        if (callerOwnsAccount) {
            await auth.revokeRefreshTokens(userRecord.uid);
        }
        await db.collection("account_recovery_requests").add({
            uid: userRecord.uid,
            email,
            phoneE164: data.phoneE164 || "",
            reason: String(data.reason || "compromise_or_locked").slice(0, 300),
            status: callerOwnsAccount ? "SESSIONS_REVOKED" : "PENDING_EMAIL_VERIFICATION",
            ipHash,
            expiresAt: firestore_1.Timestamp.fromMillis(Date.now() + 24 * 60 * 60 * 1000),
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        });
        await writeSecurityEventAndAudit({
            userId: userRecord.uid,
            eventType: "ACCOUNT_RECOVERY_REQUESTED",
            titleAr: callerOwnsAccount ? "طلب استعادة الحساب وإيقاف الجلسات" : "استلام طلب استعادة للحساب",
            titleEn: callerOwnsAccount ? "Account recovery & sessions revoked" : "Account recovery requested",
            detailsAr: callerOwnsAccount
                ? "تم تسجيل طلب استعادة الحساب وإلغاء جميع الجلسات النشطة بناءً على طلبك الموثّق."
                : "تم تسجيل طلب استعادة للحساب وإرسال تعليمات التحقق إلى بريدك الإلكتروني.",
            detailsEn: callerOwnsAccount
                ? "Authenticated recovery logged and active tokens revoked."
                : "Unauthenticated recovery ticket logged; verification email sent without disrupting active sessions.",
            severity: callerOwnsAccount ? "CRITICAL" : "WARNING",
            ipHash,
        });
        if (EMAIL_PROVIDER_API_KEY.value()) {
            await sendTransactionalEmail({
                to: email,
                subject: "استلام طلب استعادة حسابك في بدّلها",
                textBody: callerOwnsAccount
                    ? "استلمنا طلب استعادة لحسابك في بدّلها وتم إيقاف الجلسات النشطة فوراً لحمايتك. استخدم رابط إعادة تعيين كلمة المرور الآمن لاستعادة الوصول."
                    : "تم تقديم طلب استعادة لحسابك في بدّلها. إذا كنت أنت من طلب ذلك، استخدم رابط إعادة تعيين كلمة المرور المرسل إليك، ثم اختر 'تسجيل الخروج من جميع الأجهزة' من مركز الأمان. إذا لم تكن أنت، يمكنك تجاهل هذه الرسالة بأمان.",
            }).catch(() => undefined);
        }
    }
    catch {
        // Never disclose account existence
    }
    return { accepted: true };
});
exports.prepareAccountDeletion = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = requireAuth(request);
    requireFreshAuth(request);
    const ipHash = getCallerIpHash(request);
    await auth.revokeRefreshTokens(uid);
    const ops = [
        (b) => b.set(db.collection("users_private").doc(uid), { accountStatus: "DELETED", updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true }),
        (b) => b.delete(db.collection("public_profiles").doc(uid)),
        (b) => b.delete(db.collection("users").doc(uid)),
    ];
    // Archive active listings so zero orphaned listings remain in marketplace
    const activeListingsSnap = await db
        .collection("listings")
        .where("ownerId", "==", uid)
        .where("status", "==", "ACTIVE")
        .limit(500)
        .get();
    for (const doc of activeListingsSnap.docs) {
        ops.push((b) => b.update(doc.ref, {
            status: "REMOVED",
            moderationStatus: "REMOVED",
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }));
    }
    // Delete ALL multi-device FCM tokens on account deletion so no device ever receives future pushes
    const [activeSessions, activeDevices, fcmTokensSnap] = await Promise.all([
        db.collection("session_registry").where("userId", "==", uid).where("status", "==", "ACTIVE").get(),
        db.collection("trusted_devices").where("userId", "==", uid).where("status", "==", "ACTIVE").get(),
        db.collection("users").doc(uid).collection("fcm_tokens").get(),
    ]);
    for (const doc of activeSessions.docs) {
        ops.push((b) => b.update(doc.ref, { status: "REVOKED", revokedAt: firestore_1.FieldValue.serverTimestamp() }));
    }
    for (const doc of activeDevices.docs) {
        ops.push((b) => b.update(doc.ref, { status: "REVOKED", trusted: false, biometricEnrolled: false }));
    }
    for (const doc of fcmTokensSnap.docs) {
        ops.push((b) => b.delete(doc.ref));
    }
    await commitBatchOps(ops);
    await writeSecurityEventAndAudit({
        userId: uid,
        eventType: "ACCOUNT_DELETION_INITIATED",
        titleAr: "حذف الحساب",
        titleEn: "Account deletion initiated",
        detailsAr: "تم التحقق من الهوية وأرشفة الإعلانات النشطة وحذف الملف الشخصي وإلغاء جميع الأجهزة والإشعارات.",
        detailsEn: "Account deletion verified, active listings archived, profile & all FCM tokens removed, and sessions revoked.",
        severity: "CRITICAL",
        ipHash,
    });
    return { ready: true, archivedListings: activeListingsSnap.size, clearedDeviceTokens: fcmTokensSnap.size };
});
// ============================================================================
// 6. SCHEDULED CLEANUP FOR EXPIRED OTP CHALLENGES, RECOVERY & RATE LIMITS
// ============================================================================
exports.cleanupExpiredOtpChallenges = (0, scheduler_1.onSchedule)("every 15 minutes", async () => {
    const now = firestore_1.Timestamp.now();
    const collections = ["otp_challenges", "otp_send_locks", "account_recovery_requests", "rate_limits"];
    for (const col of collections) {
        const expiredSnap = await db
            .collection(col)
            .where("expiresAt", "<=", now)
            .limit(200)
            .get();
        if (expiredSnap.empty)
            continue;
        const batch = db.batch();
        for (const doc of expiredSnap.docs) {
            batch.delete(doc.ref);
        }
        await batch.commit();
    }
});
async function collectUserFcmTokens(uid) {
    const [userSnap, tokensSnap] = await Promise.all([
        db.collection("users").doc(uid).get(),
        db.collection("users").doc(uid).collection("fcm_tokens").get(),
    ]);
    if (!userSnap.exists) {
        return { notificationsEnabled: false, isArabic: true, targets: [] };
    }
    const userData = userSnap.data() || {};
    const notificationsEnabled = userData.notificationsEnabled !== false;
    const isArabic = userData.language !== "en";
    if (!notificationsEnabled) {
        return { notificationsEnabled: false, isArabic, targets: [] };
    }
    const seenTokens = new Set();
    const targets = [];
    for (const doc of tokensSnap.docs) {
        const token = typeof doc.data()?.token === "string" ? doc.data().token.trim() : "";
        if (token.length >= 10 && !seenTokens.has(token)) {
            seenTokens.add(token);
            targets.push({ token, deviceDocId: doc.id });
        }
    }
    const legacyToken = typeof userData.fcmToken === "string" ? userData.fcmToken.trim() : "";
    if (legacyToken.length >= 10 && !seenTokens.has(legacyToken)) {
        seenTokens.add(legacyToken);
        targets.push({ token: legacyToken, deviceDocId: null });
    }
    return { notificationsEnabled: true, isArabic, targets };
}
function isPermanentFcmTokenError(code) {
    return (code === "messaging/registration-token-not-registered" ||
        code === "messaging/invalid-registration-token" ||
        code === "messaging/mismatched-credential");
}
async function pruneStaleFcmTokens(uid, staleTargets) {
    if (staleTargets.length === 0)
        return;
    const ops = [];
    let clearLegacy = false;
    for (const target of staleTargets) {
        if (target.deviceDocId) {
            ops.push((b) => b.delete(db.collection("users").doc(uid).collection("fcm_tokens").doc(target.deviceDocId)));
        }
        else {
            clearLegacy = true;
        }
    }
    if (clearLegacy) {
        ops.push((b) => b.update(db.collection("users").doc(uid), {
            fcmToken: "",
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }));
    }
    await commitBatchOps(ops).catch(() => undefined);
}
exports.acceptOfferAtomically = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = requireAuth(request);
    const { offerId, listingId } = (request.data ?? {});
    if (!offerId || !listingId) {
        throw new https_1.HttpsError("invalid-argument", "offerId and listingId are required.");
    }
    await enforceRateLimit(`accept_offer_${uid}`, 20, 5 * 60 * 1000);
    await requireActiveVerified(request);
    const listingRef = db.collection("listings").doc(listingId);
    const offerRef = db.collection("offers").doc(offerId);
    const generatedCode = crypto.randomInt(1000, 10000).toString();
    const txOutcome = await db.runTransaction(async (tx) => {
        const [listingSnap, offerSnap] = await Promise.all([tx.get(listingRef), tx.get(offerRef)]);
        if (!listingSnap.exists || !offerSnap.exists) {
            throw new https_1.HttpsError("not-found", "Listing or offer not found.");
        }
        const listing = listingSnap.data();
        const offer = offerSnap.data();
        if (listing.ownerId !== uid) {
            throw new https_1.HttpsError("permission-denied", "Only the listing owner can accept offers.");
        }
        if (offer.listingId !== listingId || offer.listingOwnerId !== uid) {
            throw new https_1.HttpsError("permission-denied", "Offer does not belong to this listing.");
        }
        // Idempotent retry protection: if this exact offer ALREADY reserved this listing, return safely
        if (listing.status === "RESERVED" &&
            listing.reservedByOfferId === offerId &&
            offer.status === "ACCEPTED") {
            return { alreadyAccepted: true, handoverCode: String(offer.handoverCode || "") };
        }
        if (listing.status !== "ACTIVE" || (listing.reservedByOfferId && listing.reservedByOfferId !== "")) {
            throw new https_1.HttpsError("failed-precondition", "Listing is already reserved or completed.");
        }
        if (!["PENDING", "COUNTERED"].includes(offer.status)) {
            throw new https_1.HttpsError("failed-precondition", "Offer is no longer pending.");
        }
        if (listing.mode === "FREE_DONATION" && offer.offerType !== "DONATION_REQUEST") {
            throw new https_1.HttpsError("failed-precondition", "Donation listings only accept donation requests.");
        }
        // Atomically validate and reserve offered barter listings from the sender as well
        const offeredIds = Array.from(new Set(Array.isArray(offer.offeredListingIds)
            ? offer.offeredListingIds.filter((id) => typeof id === "string" && id.length > 0 && id !== listingId)
            : []));
        const offeredRefs = offeredIds.map((id) => db.collection("listings").doc(id));
        const offeredSnaps = offeredRefs.length > 0 ? await Promise.all(offeredRefs.map((ref) => tx.get(ref))) : [];
        for (const oSnap of offeredSnaps) {
            if (!oSnap.exists) {
                throw new https_1.HttpsError("failed-precondition", "أحد المنتجات المعروضة في المقايضة لم يعد موجوداً.");
            }
            const oData = oSnap.data();
            if (oData.ownerId !== offer.senderId || oData.status !== "ACTIVE") {
                throw new https_1.HttpsError("failed-precondition", "أحد المنتجات المعروضة في المقايضة محجوز أو غير متاح حالياً.");
            }
        }
        tx.update(listingRef, {
            status: "RESERVED",
            reservedByOfferId: offerId,
            reservedByUserId: offer.senderId,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        for (const oRef of offeredRefs) {
            tx.update(oRef, {
                status: "RESERVED",
                reservedByOfferId: offerId,
                reservedByUserId: uid,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
        }
        tx.update(offerRef, {
            status: "ACCEPTED",
            handoverCode: generatedCode,
            ownerConfirmedHandover: false,
            senderConfirmedHandover: false,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        return { alreadyAccepted: false, handoverCode: generatedCode };
    });
    return {
        success: true,
        alreadyAccepted: txOutcome.alreadyAccepted,
        listingId,
        offerId,
        handoverCode: txOutcome.handoverCode,
    };
});
exports.onReviewCreated = (0, firestore_2.onDocumentCreated)({
    document: "reviews/{reviewId}",
    database: DATABASE_ID,
}, async (event) => {
    const review = event.data?.data();
    if (!review)
        return;
    const revieweeId = String(review.revieweeId || "").trim();
    const rating = Number(review.rating || 0);
    if (!revieweeId || rating < 1 || rating > 5)
        return;
    const profileRef = db.collection("public_profiles").doc(revieweeId);
    await db.runTransaction(async (tx) => {
        const snap = await tx.get(profileRef);
        if (!snap.exists)
            return;
        const data = snap.data();
        const prevCount = Number(data.ratingCount || 0);
        const prevAvg = Number(data.ratingAvg || 0);
        const nextCount = prevCount + 1;
        const nextAvg = Math.round(((prevAvg * prevCount + rating) / nextCount) * 100) / 100;
        tx.update(profileRef, {
            ratingCount: nextCount,
            ratingAvg: nextAvg,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
    });
});
exports.onNotificationCreated = (0, firestore_2.onDocumentCreated)({
    document: "users/{userId}/notifications/{notificationId}",
    database: DATABASE_ID,
}, async (event) => {
    const data = event.data?.data();
    const userId = event.params.userId;
    if (!data || !userId || data.skipAutoPush === true)
        return;
    const { notificationsEnabled, isArabic, targets } = await collectUserFcmTokens(userId);
    if (!notificationsEnabled || targets.length === 0)
        return;
    const notifType = String(data.type || "SYSTEM");
    const notifRefId = String(data.refId || "");
    const title = String(isArabic ? data.titleAr || "" : data.titleEn || data.titleAr || "").slice(0, 120);
    const body = String(isArabic ? data.bodyAr || "" : data.bodyEn || data.bodyAr || "").slice(0, 300);
    const response = await admin.messaging().sendEachForMulticast({
        tokens: targets.map((t) => t.token),
        notification: { title, body },
        android: {
            priority: "high",
            notification: {
                channelId: "baddelha_realtime",
            },
        },
        data: {
            type: notifType,
            refId: notifRefId,
            deep_link_type: notifType,
            deep_link_ref_id: notifRefId,
            titleAr: String(data.titleAr || ""),
            bodyAr: String(data.bodyAr || ""),
        },
    });
    const staleTargets = [];
    response.responses.forEach((resp, idx) => {
        if (!resp.success && isPermanentFcmTokenError(resp.error?.code || "")) {
            staleTargets.push(targets[idx]);
        }
    });
    if (staleTargets.length > 0) {
        await pruneStaleFcmTokens(userId, staleTargets);
    }
});
/**
 * Atomically releases a RESERVED listing AND all reserved barter listings in offer.offeredListingIds.
 */
exports.releaseReservationAtomically = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const uid = await requireActiveVerified(request);
    const { offerId, listingId } = (request.data ?? {});
    if (!offerId || !listingId) {
        throw new https_1.HttpsError("invalid-argument", "offerId and listingId are required.");
    }
    await enforceRateLimit(`release_res_${uid}`, 20, 5 * 60 * 1000);
    const listingRef = db.collection("listings").doc(listingId);
    const offerRef = db.collection("offers").doc(offerId);
    const txOutcome = await db.runTransaction(async (tx) => {
        const [listingSnap, offerSnap] = await Promise.all([tx.get(listingRef), tx.get(offerRef)]);
        if (!listingSnap.exists || !offerSnap.exists) {
            throw new https_1.HttpsError("not-found", "Listing or offer not found.");
        }
        const listing = listingSnap.data();
        const offer = offerSnap.data();
        if (listing.ownerId !== uid) {
            throw new https_1.HttpsError("permission-denied", "Only the listing owner can release a reservation.");
        }
        if (offer.listingId !== listingId || offer.listingOwnerId !== uid) {
            throw new https_1.HttpsError("permission-denied", "Offer does not match this listing.");
        }
        // Idempotent retry protection
        if (offer.status === "CANCELLED" && listing.status === "ACTIVE" && !listing.reservedByOfferId) {
            return { alreadyReleased: true };
        }
        if (listing.reservedByOfferId !== offerId) {
            throw new https_1.HttpsError("permission-denied", "Offer does not match this listing's reservation.");
        }
        if (listing.status !== "RESERVED" || offer.status !== "ACCEPTED") {
            throw new https_1.HttpsError("failed-precondition", "Listing is not currently reserved for this offer.");
        }
        const offeredIds = Array.isArray(offer.offeredListingIds)
            ? offer.offeredListingIds.filter((id) => typeof id === "string" && id.length > 0)
            : [];
        const offeredRefs = offeredIds.map((id) => db.collection("listings").doc(id));
        const offeredSnaps = offeredRefs.length > 0 ? await Promise.all(offeredRefs.map((ref) => tx.get(ref))) : [];
        tx.update(listingRef, {
            status: "ACTIVE",
            reservedByOfferId: "",
            reservedByUserId: "",
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        for (const oSnap of offeredSnaps) {
            if (oSnap.exists && oSnap.data()?.reservedByOfferId === offerId && oSnap.data()?.status === "RESERVED") {
                tx.update(oSnap.ref, {
                    status: "ACTIVE",
                    reservedByOfferId: "",
                    reservedByUserId: "",
                    updatedAt: firestore_1.FieldValue.serverTimestamp(),
                });
            }
        }
        tx.update(offerRef, {
            status: "CANCELLED",
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        return { alreadyReleased: false };
    });
    return { released: true, alreadyReleased: txOutcome.alreadyReleased, listingId, offerId };
});
/**
 * Atomically completes handover for target listing + all barter offeredListingIds
 * and increments completedTrades/completedDonations for BOTH participants exactly once (idempotent).
 */
exports.confirmHandoverAtomically = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const uid = await requireActiveVerified(request);
    const { offerId, listingId, enteredPin } = (request.data ?? {});
    if (!offerId || !listingId) {
        throw new https_1.HttpsError("invalid-argument", "offerId and listingId are required.");
    }
    await enforceRateLimit(`confirm_handover_${uid}`, 20, 5 * 60 * 1000);
    const listingRef = db.collection("listings").doc(listingId);
    const offerRef = db.collection("offers").doc(offerId);
    const txOutcome = await db.runTransaction(async (tx) => {
        const [listingSnap, offerSnap] = await Promise.all([tx.get(listingRef), tx.get(offerRef)]);
        if (!listingSnap.exists || !offerSnap.exists) {
            throw new https_1.HttpsError("not-found", "Listing or offer not found.");
        }
        const listing = listingSnap.data();
        const offer = offerSnap.data();
        const isOwner = offer.listingOwnerId === uid;
        const isSender = offer.senderId === uid;
        if (!isOwner && !isSender) {
            throw new https_1.HttpsError("permission-denied", "Not a participant in this offer.");
        }
        if (offer.listingId !== listingId || listing.reservedByOfferId !== offerId) {
            throw new https_1.HttpsError("permission-denied", "Offer does not match this listing's reservation.");
        }
        // Strict idempotency: retrying an already-completed handover NEVER double-increments completedTrades!
        if (listing.status === "COMPLETED" && offer.status === "COMPLETED") {
            return { alreadyCompleted: true };
        }
        if (listing.status !== "RESERVED" || offer.status !== "ACCEPTED") {
            throw new https_1.HttpsError("failed-precondition", "Listing must be RESERVED to confirm handover.");
        }
        if (isSender) {
            const expected = String(offer.handoverCode || "").trim();
            const provided = String(enteredPin || "").trim();
            if (expected.length === 4 && provided !== expected) {
                throw new https_1.HttpsError("invalid-argument", "كود الاستلام غير صحيح.");
            }
        }
        const offeredIds = Array.isArray(offer.offeredListingIds)
            ? offer.offeredListingIds.filter((id) => typeof id === "string" && id.length > 0)
            : [];
        const offeredRefs = offeredIds.map((id) => db.collection("listings").doc(id));
        const ownerProfileRef = db.collection("public_profiles").doc(String(offer.listingOwnerId));
        const senderProfileRef = db.collection("public_profiles").doc(String(offer.senderId));
        const [ownerProfSnap, senderProfSnap, ...offeredSnaps] = await Promise.all([
            tx.get(ownerProfileRef),
            tx.get(senderProfileRef),
            ...offeredRefs.map((ref) => tx.get(ref)),
        ]);
        tx.update(listingRef, {
            status: "COMPLETED",
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        for (const oSnap of offeredSnaps) {
            if (oSnap.exists && oSnap.data()?.reservedByOfferId === offerId && oSnap.data()?.status === "RESERVED") {
                tx.update(oSnap.ref, {
                    status: "COMPLETED",
                    updatedAt: firestore_1.FieldValue.serverTimestamp(),
                });
            }
        }
        tx.update(offerRef, {
            status: "COMPLETED",
            ownerConfirmedHandover: isOwner ? true : Boolean(offer.ownerConfirmedHandover),
            senderConfirmedHandover: isSender ? true : Boolean(offer.senderConfirmedHandover),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        const counterField = offer.offerType === "DONATION_REQUEST" ? "completedDonations" : "completedTrades";
        if (ownerProfSnap.exists) {
            tx.update(ownerProfileRef, {
                [counterField]: firestore_1.FieldValue.increment(1),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
        }
        if (senderProfSnap.exists) {
            tx.update(senderProfileRef, {
                [counterField]: firestore_1.FieldValue.increment(1),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
        }
        return { alreadyCompleted: false };
    });
    return { completed: true, alreadyCompleted: txOutcome.alreadyCompleted, listingId, offerId };
});
/**
 * Scheduled job: Releases RESERVED offers older than 72 hours so items never stay frozen forever.
 */
exports.expireStaleReservations = (0, scheduler_1.onSchedule)("every 60 minutes", async () => {
    const cutoff = firestore_1.Timestamp.fromMillis(Date.now() - 72 * 60 * 60 * 1000);
    const staleOffers = await db
        .collection("offers")
        .where("status", "==", "ACCEPTED")
        .where("updatedAt", "<=", cutoff)
        .limit(50)
        .get();
    for (const offerDoc of staleOffers.docs) {
        await db
            .runTransaction(async (tx) => {
            const freshOfferSnap = await tx.get(offerDoc.ref);
            if (!freshOfferSnap.exists)
                return;
            const freshOffer = freshOfferSnap.data();
            if (freshOffer.status !== "ACCEPTED")
                return;
            const targetListingRef = freshOffer.listingId
                ? db.collection("listings").doc(String(freshOffer.listingId))
                : null;
            const offeredIds = Array.isArray(freshOffer.offeredListingIds)
                ? freshOffer.offeredListingIds.filter((id) => typeof id === "string" && id.length > 0)
                : [];
            const offeredRefs = offeredIds.map((id) => db.collection("listings").doc(id));
            const targetSnap = targetListingRef ? await tx.get(targetListingRef) : null;
            const offeredSnaps = await Promise.all(offeredRefs.map((ref) => tx.get(ref)));
            tx.update(offerDoc.ref, { status: "CANCELLED", updatedAt: firestore_1.FieldValue.serverTimestamp() });
            if (targetSnap && targetSnap.exists) {
                const td = targetSnap.data();
                if (td.status === "RESERVED" && td.reservedByOfferId === offerDoc.id) {
                    tx.update(targetSnap.ref, {
                        status: "ACTIVE",
                        reservedByOfferId: "",
                        reservedByUserId: "",
                        updatedAt: firestore_1.FieldValue.serverTimestamp(),
                    });
                }
            }
            for (const snap of offeredSnaps) {
                if (snap.exists) {
                    const d = snap.data();
                    if (d.status === "RESERVED" && d.reservedByOfferId === offerDoc.id) {
                        tx.update(snap.ref, {
                            status: "ACTIVE",
                            reservedByOfferId: "",
                            reservedByUserId: "",
                            updatedAt: firestore_1.FieldValue.serverTimestamp(),
                        });
                    }
                }
            }
        })
            .catch(() => undefined);
    }
});
/**
 * Syncs updated profile displayName across user's active listings so ownerName never goes stale.
 */
exports.syncUserDisplayName = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = requireAuth(request);
    const displayName = String(request.data?.displayName || "").trim().slice(0, 60);
    if (displayName.length < 2) {
        throw new https_1.HttpsError("invalid-argument", "Display name must be at least 2 characters.");
    }
    const listingsSnap = await db
        .collection("listings")
        .where("ownerId", "==", uid)
        .where("status", "==", "ACTIVE")
        .limit(100)
        .get();
    if (!listingsSnap.empty) {
        const batch = db.batch();
        for (const doc of listingsSnap.docs) {
            batch.update(doc.ref, { ownerName: displayName, updatedAt: firestore_1.FieldValue.serverTimestamp() });
        }
        await batch.commit();
    }
    return { synced: listingsSnap.size };
});
/**
 * App-Check-protected, rate-limited sanitized public catalog preview for Guest Mode browsing
 * without weakening Firestore default-deny authentication rules.
 */
exports.getPublicCatalogPreview = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const ipHash = getCallerIpHash(request);
    await enforceRateLimit(`guest_catalog_${ipHash}`, 30, 5 * 60 * 1000);
    const snap = await db
        .collection("listings")
        .where("moderationStatus", "==", "APPROVED")
        .orderBy("createdAt", "desc")
        .limit(30)
        .get();
    const items = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .filter((d) => d.status === "ACTIVE")
        .map((d) => ({
        id: String(d.id || ""),
        title: String(d.title || ""),
        category: String(d.category || "mobile_phones"),
        condition: String(d.condition || "GOOD"),
        mode: String(d.mode || "BARTER_OR_PURCHASE"),
        governorate: String(d.governorate || "cairo"),
        approximateValueEgp: Number(d.approximateValueEgp || 0),
        wantedInExchange: typeof d.wantedInExchange === "string" ? d.wantedInExchange : "",
        photoUrl: Array.isArray(d.photoUrls) && typeof d.photoUrls[0] === "string" ? d.photoUrls[0] : "",
    }));
    return { items };
});
/**
 * Real-time Saved Search Alerts: notifies users when a new APPROVED listing matches
 * their saved search criteria (category/governorate/query).
 */
exports.onListingCreatedMatchAlerts = (0, firestore_2.onDocumentCreated)({
    document: "listings/{listingId}",
    database: DATABASE_ID,
}, async (event) => {
    const listing = event.data?.data();
    const listingId = event.params.listingId;
    if (!listing || listing.moderationStatus !== "APPROVED" || listing.status !== "ACTIVE")
        return;
    const searchesSnap = await db
        .collectionGroup("saved_searches")
        .where("category", "==", String(listing.category || ""))
        .limit(40)
        .get()
        .catch(() => null);
    if (!searchesSnap || searchesSnap.empty)
        return;
    const titleLower = String(listing.title || "").toLowerCase();
    const descLower = String(listing.description || "").toLowerCase();
    const notified = new Set();
    for (const sDoc of searchesSnap.docs) {
        const sData = sDoc.data();
        const targetUid = sDoc.ref.parent.parent?.id;
        if (!targetUid || targetUid === listing.ownerId || notified.has(targetUid))
            continue;
        if (sData.governorate && sData.governorate !== listing.governorate)
            continue;
        const q = String(sData.query || "").trim().toLowerCase();
        if (q && !titleLower.includes(q) && !descLower.includes(q))
            continue;
        notified.add(targetUid);
        await db.collection("users").doc(targetUid).collection("notifications").add({
            recipientId: targetUid,
            senderId: String(listing.ownerId || "system"),
            type: "LISTING",
            titleAr: "إعلان جديد يطابق بحثك المحفوظ!",
            titleEn: "New listing matches your saved search!",
            bodyAr: `${String(listing.title || "")} متاح الآن في بدّلها`,
            bodyEn: `${String(listing.title || "")} is now available on Baddelha`,
            refId: listingId,
            read: false,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        });
    }
});
// ============================================================================
// SUPER ADMIN SECURITY & COMPLETE ADMIN MANAGEMENT CLOUD FUNCTIONS
// Exclusive Super Admin Account: mahmoudelbatal313@gmail.com
// ============================================================================
async function recordAdminAudit(adminUid, action, targetType, targetId, details) {
    await db.collection("admin_audit_logs").add({
        adminUid,
        adminEmail: DEFAULT_ADMIN_EMAIL,
        action: action.slice(0, 80),
        targetType: targetType.slice(0, 60),
        targetId: targetId.slice(0, 128),
        details: details.slice(0, 600),
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
}
async function requireSuperAdmin(request, requireMfa = true) {
    const { uid } = requireAuth(request);
    const userRecord = await auth.getUser(uid);
    const normalizedEmail = (userRecord.email || "").trim().toLowerCase();
    if (userRecord.disabled || normalizedEmail !== DEFAULT_ADMIN_EMAIL || !userRecord.emailVerified) {
        throw new https_1.HttpsError("permission-denied", "Super Admin privileges are restricted exclusively to the verified primary admin account.");
    }
    const claims = (userRecord.customClaims || {});
    if (claims.superAdmin !== true || claims.role !== "super_admin" || request.auth?.token.superAdmin !== true || request.auth?.token.role !== "super_admin") {
        throw new https_1.HttpsError("permission-denied", "Super Admin custom claim is not provisioned. Complete Super Admin bootstrap first.");
    }
    // Fixed server UID binding verification: admins/{uid} must match the bound Super Admin UID
    const bound = await db.collection("admins").doc(uid).get();
    {
        const boundDoc = bound.exists && bound.data()?.email === DEFAULT_ADMIN_EMAIL && bound.data()?.role === "super_admin";
        if (!boundDoc) {
            throw new https_1.HttpsError("permission-denied", "Super Admin UID does not match the server-bound exclusive administrator record.");
        }
    }
    if (requireMfa) {
        const enrolledFactors = userRecord.multiFactor?.enrolledFactors || [];
        const tokenSignInSecondFactor = request.auth?.token?.firebase &&
            ((request.auth?.token).firebase
                ?.sign_in_second_factor);
        if (!enrolledFactors.some(f => f.factorId === "totp") || tokenSignInSecondFactor !== "totp") {
            throw new https_1.HttpsError("failed-precondition", "Multi-Factor Authentication (MFA) second-factor verification is mandatory for sensitive Super Admin operations.");
        }
    }
    return { uid, email: normalizedEmail };
}
/**
 * Bootstraps and binds the exclusive Super Admin account (mahmoudelbatal313@gmail.com):
 * - Verifies email & emailVerified via Firebase Auth Admin SDK.
 * - Sets Custom Claims { superAdmin: true, role: "super_admin", marketplaceVerified: true }.
 * - Binds UID in admins/{uid} and revokes any unauthorized rogue /admins entries.
 */
exports.bootstrapSuperAdminClaims = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid } = await requireSuperAdmin(request, true);
    return { superAdmin: true, role: "super_admin", mfaEnrolled: true, uid };
});
/**
 * Super Admin User Management: verify, unverify, temp/perm ban, unban, warn, process deletion.
 */
exports.adminManageUser = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid: adminUid } = await requireSuperAdmin(request, true);
    const data = (request.data || {});
    const targetUid = String(data.targetUid || "").trim();
    const action = String(data.action || "").trim().toUpperCase();
    const reason = String(data.reason || "").trim().slice(0, 500);
    if (!targetUid || targetUid === adminUid) {
        throw new https_1.HttpsError("invalid-argument", "Invalid target user ID.");
    }
    const profileRef = db.collection("public_profiles").doc(targetUid);
    const userRef = db.collection("users").doc(targetUid);
    const privRef = db.collection("users_private").doc(targetUid);
    switch (action) {
        case "VERIFY":
            await profileRef.set({ verified: true, updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true });
            await privRef.set({ trustLevel: "VERIFIED", updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true });
            break;
        case "UNVERIFY":
            await profileRef.set({ verified: false, updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true });
            break;
        case "TEMP_BAN":
        case "PERM_BAN": {
            const banUntil = action === "TEMP_BAN"
                ? firestore_1.Timestamp.fromMillis(Date.now() + Math.max(1, Math.min(365, Number(data.banDays || 7))) * 86400000)
                : null;
            await auth.updateUser(targetUid, { disabled: true });
            await auth.revokeRefreshTokens(targetUid);
            await userRef.set({ accountStatus: "SUSPENDED", banUntil, banReason: reason, updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true });
            await privRef.set({ accountStatus: "LOCKED", updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true });
            break;
        }
        case "UNBAN":
            await auth.updateUser(targetUid, { disabled: false });
            await userRef.set({ accountStatus: "ACTIVE", banUntil: null, banReason: "", updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true });
            await privRef.set({ accountStatus: "ACTIVE", updatedAt: firestore_1.FieldValue.serverTimestamp() }, { merge: true });
            break;
        case "WARN":
            if (reason.length < 3) {
                throw new https_1.HttpsError("invalid-argument", "Warning reason is required.");
            }
            await db.collection("user_warnings").add({
                userId: targetUid,
                adminUid,
                reason: "ADMIN_WARNING",
                message: reason,
                acknowledged: false,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
            await db.collection("users").doc(targetUid).collection("notifications").add({
                recipientId: targetUid,
                senderId: adminUid,
                type: "SYSTEM",
                titleAr: "تنبيه إداري من بدّلها",
                titleEn: "Administrative Warning from Baddelha",
                bodyAr: reason.slice(0, 280),
                bodyEn: reason.slice(0, 280),
                refId: "",
                read: false,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
            break;
        default:
            throw new https_1.HttpsError("invalid-argument", "Unsupported user management action.");
    }
    await recordAdminAudit(adminUid, `USER_${action}`, "USER", targetUid, reason || action);
    return { ok: true, targetUid, action };
});
/**
 * Super Admin Listing Moderation: approve, reject (with reason), request edits, hide, remove, feature.
 */
exports.adminModerateListing = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid: adminUid } = await requireSuperAdmin(request, true);
    const data = (request.data || {});
    const listingId = String(data.listingId || "").trim();
    const action = String(data.action || "").trim().toUpperCase();
    const reason = String(data.reason || "").trim().slice(0, 400);
    if (!listingId) {
        throw new https_1.HttpsError("invalid-argument", "listingId is required.");
    }
    const listingRef = db.collection("listings").doc(listingId);
    const snap = await listingRef.get();
    if (!snap.exists) {
        throw new https_1.HttpsError("not-found", "Listing not found.");
    }
    const listing = snap.data();
    const ownerId = String(listing.ownerId || "");
    const title = String(listing.title || "");
    const updates = { updatedAt: firestore_1.FieldValue.serverTimestamp() };
    let notifyAr = "";
    let notifyEn = "";
    switch (action) {
        case "APPROVE":
            updates.status = "ACTIVE";
            updates.moderationStatus = "APPROVED";
            updates.rejectionReason = "";
            notifyAr = `تمت الموافقة على نشر إعلانك: ${title}`;
            notifyEn = `Your listing has been approved: ${title}`;
            break;
        case "REJECT":
            updates.status = "REJECTED";
            updates.moderationStatus = "REJECTED";
            updates.rejectionReason = reason || "مخالفة سياسة النشر";
            notifyAr = `تم رفض إعلانك (${title}): ${updates.rejectionReason}`;
            notifyEn = `Your listing (${title}) was rejected: ${updates.rejectionReason}`;
            break;
        case "REQUEST_EDIT":
            updates.status = "PENDING_REVIEW";
            updates.moderationStatus = "EDIT_REQUESTED";
            updates.moderationNote = reason || "يرجى تعديل تفاصيل الإعلان";
            notifyAr = `مطلوب تعديل على إعلانك (${title}): ${updates.moderationNote}`;
            notifyEn = `Edits requested for (${title}): ${updates.moderationNote}`;
            break;
        case "HIDE":
            updates.moderationStatus = "FLAGGED";
            updates.moderationNote = reason;
            break;
        case "REMOVE":
            updates.status = "REMOVED";
            updates.moderationStatus = "REMOVED";
            updates.rejectionReason = reason;
            break;
        case "FEATURE":
            updates.featured = true;
            break;
        case "UNFEATURE":
            updates.featured = false;
            break;
        default:
            throw new https_1.HttpsError("invalid-argument", "Unsupported listing moderation action.");
    }
    await listingRef.update(updates);
    if (ownerId && notifyAr) {
        await db.collection("users").doc(ownerId).collection("notifications").add({
            recipientId: ownerId,
            senderId: adminUid,
            type: "LISTING",
            titleAr: "تحديث حالة الإعلان",
            titleEn: "Listing Status Update",
            bodyAr: notifyAr.slice(0, 290),
            bodyEn: notifyEn.slice(0, 290),
            refId: listingId,
            read: false,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        });
    }
    await recordAdminAudit(adminUid, `LISTING_${action}`, "LISTING", listingId, reason || action);
    return { ok: true, listingId, action };
});
/**
 * Super Admin Targeted Push & In-App Notification Broadcast (FCM + Firestore notifications).
 */
exports.adminSendPushNotification = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid: adminUid } = await requireSuperAdmin(request, true);
    const data = (request.data || {});
    const targetType = String(data.targetType || "ALL_USERS").toUpperCase();
    const targetValue = String(data.targetValue || "").trim();
    const titleAr = String(data.titleAr || "").trim().slice(0, 120);
    const titleEn = String(data.titleEn || titleAr).trim().slice(0, 120);
    const bodyAr = String(data.bodyAr || "").trim().slice(0, 300);
    const bodyEn = String(data.bodyEn || bodyAr).trim().slice(0, 300);
    const imageUrl = String(data.imageUrl || "").trim().slice(0, 500);
    const deepLinkRoute = String(data.deepLinkRoute || "").trim().slice(0, 120);
    if (titleAr.length < 2 || bodyAr.length < 2) {
        throw new https_1.HttpsError("invalid-argument", "Notification title and body are required.");
    }
    let recipientUids = [];
    if (targetType === "SPECIFIC_USER" && targetValue) {
        recipientUids = [targetValue];
    }
    else if (targetType === "GOVERNORATE" && targetValue) {
        const profSnap = await db.collection("public_profiles").where("governorate", "==", targetValue).limit(500).get();
        recipientUids = profSnap.docs.map((d) => d.id);
    }
    else if (targetType === "CATEGORY_USERS" && targetValue) {
        const listSnap = await db.collection("listings").where("category", "==", targetValue).limit(500).get();
        recipientUids = Array.from(new Set(listSnap.docs.map((d) => String(d.data().ownerId || "")).filter(Boolean)));
    }
    else {
        const usersSnap = await db.collection("users").limit(500).get();
        const cutoff = Date.now() - 14 * 24 * 60 * 60 * 1000;
        recipientUids = usersSnap.docs
            .filter((doc) => {
            const d = doc.data();
            if (d.accountStatus === "SUSPENDED")
                return false;
            const updatedMs = d.updatedAt?.toMillis?.() || 0;
            if (targetType === "ACTIVE_USERS")
                return updatedMs >= cutoff;
            if (targetType === "INACTIVE_USERS")
                return updatedMs < cutoff;
            return true;
        })
            .map((doc) => doc.id);
    }
    const broadcastTargets = [];
    const globalSeenTokens = new Set();
    for (const uid of recipientUids) {
        const { notificationsEnabled, targets } = await collectUserFcmTokens(uid);
        if (!notificationsEnabled)
            continue;
        for (const target of targets) {
            if (!globalSeenTokens.has(target.token)) {
                globalSeenTokens.add(target.token);
                broadcastTargets.push({ ...target, uid });
            }
        }
        await db.collection("users").doc(uid).collection("notifications").add({
            recipientId: uid,
            senderId: adminUid,
            type: "SYSTEM",
            titleAr,
            titleEn,
            bodyAr,
            bodyEn,
            refId: deepLinkRoute,
            read: false,
            skipAutoPush: true,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        });
    }
    let pushDeliveredCount = 0;
    if (broadcastTargets.length > 0) {
        const staleByUid = new Map();
        for (let i = 0; i < broadcastTargets.length; i += 500) {
            const chunk = broadcastTargets.slice(i, i + 500);
            const resp = await admin.messaging().sendEachForMulticast({
                tokens: chunk.map((c) => c.token),
                notification: {
                    title: titleAr,
                    body: bodyAr,
                    ...(imageUrl ? { imageUrl } : {}),
                },
                android: {
                    priority: "high",
                    notification: {
                        channelId: "baddelha_realtime",
                    },
                },
                data: {
                    type: "SYSTEM",
                    refId: deepLinkRoute,
                    deep_link_type: "SYSTEM",
                    deep_link_ref_id: deepLinkRoute,
                    titleAr,
                    bodyAr,
                },
            });
            pushDeliveredCount += resp.successCount;
            resp.responses.forEach((r, idx) => {
                if (!r.success && isPermanentFcmTokenError(r.error?.code || "")) {
                    const entry = chunk[idx];
                    const list = staleByUid.get(entry.uid) || [];
                    list.push({ token: entry.token, deviceDocId: entry.deviceDocId });
                    staleByUid.set(entry.uid, list);
                }
            });
        }
        for (const [staleUid, staleList] of staleByUid.entries()) {
            await pruneStaleFcmTokens(staleUid, staleList);
        }
    }
    const campaignRef = await db.collection("admin_notifications").add({
        adminUid,
        targetType,
        targetValue,
        titleAr,
        titleEn,
        bodyAr,
        bodyEn,
        imageUrl,
        deepLinkRoute,
        recipientCount: recipientUids.length,
        pushDeliveredCount,
        status: "SENT",
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    await recordAdminAudit(adminUid, "SEND_ADMIN_NOTIFICATION", "NOTIFICATION_CAMPAIGN", campaignRef.id, `Target=${targetType}(${targetValue}) recipients=${recipientUids.length} fcmDelivered=${pushDeliveredCount}`);
    return {
        ok: true,
        campaignId: campaignRef.id,
        recipientCount: recipientUids.length,
        pushDeliveredCount,
    };
});
/**
 * Super Admin Support Ticket Resolution + user notification + immutable audit entry.
 */
exports.adminResolveSupportTicket = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid: adminUid } = await requireSuperAdmin(request, true);
    const data = (request.data || {});
    const ticketId = String(data.ticketId || "").trim();
    const status = String(data.status || "RESOLVED").toUpperCase();
    const adminReply = String(data.adminReply || "").trim().slice(0, 1500);
    if (!ticketId || !["OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED"].includes(status)) {
        throw new https_1.HttpsError("invalid-argument", "Invalid ticketId or status.");
    }
    const ref = db.collection("support_tickets").doc(ticketId);
    const snap = await ref.get();
    if (!snap.exists) {
        throw new https_1.HttpsError("not-found", "Support ticket not found.");
    }
    const ticket = snap.data();
    await ref.update({
        status,
        adminReply,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    if (ticket.userId) {
        await db.collection("users").doc(String(ticket.userId)).collection("notifications").add({
            recipientId: String(ticket.userId),
            senderId: adminUid,
            type: "SYSTEM",
            titleAr: "رد من فريق دعم بدّلها",
            titleEn: "Reply from Baddelha Support",
            bodyAr: adminReply.slice(0, 280) || "تم تحديث حالة تذكرة الدعم الخاصة بك",
            bodyEn: adminReply.slice(0, 280) || "Your support ticket status has been updated",
            refId: ticketId,
            read: false,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        });
    }
    await recordAdminAudit(adminUid, "RESOLVE_SUPPORT_TICKET", "SUPPORT_TICKET", ticketId, `status=${status}`);
    return { ok: true, ticketId, status };
});
/**
 * Super Admin Egypt Location Request Review:
 * Approves or rejects user-submitted unlisted villages/ezbas/nagas and atomically publishes
 * approved entries to `custom_locations` so all apps receive the new area without an APK update.
 */
exports.adminReviewLocationRequest = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const { uid: adminUid } = await requireSuperAdmin(request, true);
    const data = (request.data || {});
    const requestId = String(data.requestId || "").trim();
    const decision = String(data.decision || "").trim().toUpperCase();
    const adminNote = String(data.adminNote || "").trim().slice(0, 300);
    if (!requestId || !["APPROVE", "REJECT"].includes(decision)) {
        throw new https_1.HttpsError("invalid-argument", "Valid requestId and decision (APPROVE|REJECT) are required.");
    }
    const reqRef = db.collection("location_requests").doc(requestId);
    const snap = await reqRef.get();
    if (!snap.exists) {
        throw new https_1.HttpsError("not-found", "Location request not found.");
    }
    const reqData = snap.data();
    const finalAr = String(data.areaNameAr || reqData.areaNameAr || "").trim().slice(0, 60);
    const finalEn = String(data.areaNameEn || reqData.areaNameEn || finalAr).trim().slice(0, 60);
    const areaType = String(reqData.areaType || "OTHER");
    const governorateId = String(reqData.governorateId || "");
    const cityId = String(reqData.cityId || "");
    const requesterId = String(reqData.requesterId || "");
    if (finalAr.length < 2) {
        throw new https_1.HttpsError("invalid-argument", "areaNameAr must be at least 2 characters.");
    }
    const normalizeArabicArea = (value) => value
        .trim()
        .toLowerCase()
        .replace(/[\u064B-\u065F\u0670]/g, "")
        .replace(/[أإآ]/g, "ا")
        .replace(/ى/g, "ي")
        .replace(/ة/g, "ه")
        .replace(/\s+/g, " ");
    const normalizedAr = normalizeArabicArea(finalAr);
    const blockedFakeTerms = new Set([
        "test", "testing", "fake", "asdf", "qwerty", "xxx", "aaa", "تجربه", "تست", "اختبار", "وهمي", "بدون", "غير معروف",
    ]);
    const hasLetters = /[a-z\u0621-\u064A]{2,}/i.test(normalizedAr);
    const hasRepeatedJunk = /(.)\1{3,}/.test(normalizedAr);
    const batch = db.batch();
    let publishedLocationId = "";
    if (decision === "APPROVE") {
        if (!hasLetters || hasRepeatedJunk || blockedFakeTerms.has(normalizedAr)) {
            throw new https_1.HttpsError("invalid-argument", "لا يمكن اعتماد اسم منطقة وهمي أو غير صالح.");
        }
        const existingCustomSnap = await db
            .collection("custom_locations")
            .where("governorateId", "==", governorateId)
            .where("cityId", "==", cityId)
            .where("active", "==", true)
            .limit(200)
            .get();
        const isDuplicateCustom = existingCustomSnap.docs.some((doc) => {
            const existingAr = normalizeArabicArea(String(doc.data()?.areaNameAr || ""));
            return existingAr.length > 0 && existingAr === normalizedAr;
        });
        if (isDuplicateCustom) {
            throw new https_1.HttpsError("already-exists", "هذه المنطقة مسجلة بالفعل ضمن نفس المركز أو المدينة.");
        }
        publishedLocationId = `custom_${requestId}`;
        batch.update(reqRef, {
            status: "APPROVED",
            areaNameAr: finalAr,
            areaNameEn: finalEn,
            adminNote,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        batch.set(db.collection("custom_locations").doc(publishedLocationId), {
            governorateId,
            cityId,
            areaNameAr: finalAr,
            areaNameEn: finalEn,
            areaType,
            active: true,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
    }
    else {
        batch.update(reqRef, {
            status: "REJECTED",
            adminNote: adminNote || "المنطقة مكررة أو غير تابعة لهذا المركز",
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
    }
    await batch.commit();
    if (requesterId) {
        await db.collection("users").doc(requesterId).collection("notifications").add({
            recipientId: requesterId,
            senderId: adminUid,
            type: "SYSTEM",
            titleAr: decision === "APPROVE" ? "تمت إضافة منطقتك المقترحة" : "تحديث على اقتراح المنطقة",
            titleEn: decision === "APPROVE" ? "Your suggested area was added" : "Area suggestion update",
            bodyAr: decision === "APPROVE"
                ? `تمت الموافقة على إضافة "${finalAr}" إلى دليل مناطق مصر في بدّلها.`
                : `تعذّر إضافة "${finalAr}": ${adminNote || "مكررة أو غير مطابقة للتبعية الإدارية"}.`,
            bodyEn: decision === "APPROVE"
                ? `"${finalEn}" has been approved and added to the Egypt directory.`
                : `"${finalEn}" could not be added: ${adminNote || "duplicate or mismatched district"}.`,
            refId: requestId,
            read: false,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        });
    }
    await recordAdminAudit(adminUid, `LOCATION_REQUEST_${decision}`, "LOCATION_REQUEST", requestId, `${governorateId}/${cityId}/${finalAr} ${adminNote}`);
    return { ok: true, requestId, decision, publishedLocationId };
});
async function requireActiveVerified(request) {
    const { uid, token } = requireAuth(request);
    const [user, priv, profile] = await Promise.all([auth.getUser(uid), db.collection("users_private").doc(uid).get(), db.collection("users").doc(uid).get()]);
    const p = priv.data();
    if (user.disabled || !user.emailVerified || token.email_verified !== true || token.email?.toLowerCase() !== user.email?.toLowerCase() || p?.emailVerified !== true || p.email !== user.email?.toLowerCase() || p.accountStatus !== "ACTIVE" || p.ageConfirmed18Plus !== true || (profile.exists && profile.data()?.accountStatus !== "ACTIVE")) {
        throw new https_1.HttpsError("permission-denied", "Active email-verified account required.");
    }
    return uid;
}
async function requireChatMember(chatId, uid) {
    if (!/^[a-zA-Z0-9_-]{1,128}$/.test(chatId))
        throw new https_1.HttpsError("invalid-argument", "Invalid chat ID.");
    const chat = (await db.collection("chats").doc(chatId).get()).data();
    if (!Array.isArray(chat?.participantIds) || !chat.participantIds.includes(uid))
        throw new https_1.HttpsError("permission-denied", "Not a chat member.");
}
exports.uploadPrivateChatImage = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const uid = await requireActiveVerified(request);
    const chatId = String(request.data?.chatId || "");
    await requireChatMember(chatId, uid);
    await enforceRateLimit(`chat_upload_${uid}`, 30, 60 * 60 * 1000);
    const encoded = String(request.data?.base64 || "");
    if (encoded.length > 700000 || !/^[A-Za-z0-9+/]+={0,2}$/.test(encoded))
        throw new https_1.HttpsError("invalid-argument", "Invalid image.");
    const bytes = Buffer.from(encoded, "base64");
    if (bytes.length > 512000 || bytes.length < 4 || bytes[0] !== 255 || bytes[1] !== 216 || bytes[2] !== 255)
        throw new https_1.HttpsError("invalid-argument", "JPEG only, maximum 500 KiB.");
    const path = `chats/${chatId}/${uid}/${crypto.randomUUID()}.jpg`;
    await admin.storage().bucket().file(path).save(bytes, { resumable: false, metadata: { contentType: "image/jpeg", cacheControl: "private, no-store" } });
    return { imageUrl: `chat-private://${path}` };
});
exports.readPrivateChatImage = (0, https_1.onCall)({ enforceAppCheck: true }, async (request) => {
    const uid = await requireActiveVerified(request);
    const path = String(request.data?.path || "");
    const match = /^chats\/([a-zA-Z0-9_-]{1,128})\/([a-zA-Z0-9_-]{1,128})\/([a-zA-Z0-9_-]{1,128}\.jpg)$/.exec(path);
    if (!match)
        throw new https_1.HttpsError("invalid-argument", "Invalid image path.");
    await requireChatMember(match[1], uid);
    await enforceRateLimit(`chat_read_${uid}`, 180, 60 * 60 * 1000);
    const file = admin.storage().bucket().file(path);
    const [metadata] = await file.getMetadata();
    if (Number(metadata.size) > 5 * 1024 * 1024 || metadata.contentType !== "image/jpeg")
        throw new https_1.HttpsError("failed-precondition", "Unsupported image.");
    const [bytes] = await file.download();
    return { base64: bytes.toString("base64") };
});
//# sourceMappingURL=index.js.map