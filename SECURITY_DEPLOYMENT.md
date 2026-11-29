# BADDELHA (بدّلها) — Authentication & Security Deployment Guide

This document lists the server-side and Firebase Console setup steps required to activate every external production service used by BADDELHA's authentication and security architecture.

## 1. Firebase Authentication & Identity Platform Console
1. Open Firebase Console for project `gen-lang-client-0984431513` -> **Authentication** -> **Sign-in method**:
   - Enable **Email/Password**
   - Enable **Phone** (Firebase Phone Authentication)
   - Enable **Google** (already linked via `default_web_client_id`)
2. Register both **SHA-1** and **SHA-256** fingerprints for your debug and Play App Signing release keystores in **Project Settings -> Android app (`com.aistudio.baddelha.egxmkp`)** so Firebase Phone Auth and Play Integrity function without Play Store/SMS errors.
3. Upgrade Firebase Authentication to **Firebase Authentication with Identity Platform** and enable **Multi-Factor Authentication (TOTP & SMS)** so `TwoFactorAuthScreen` (`التحقق بخطوتين`) can enroll and enforce 2FA for admins and users.

## 2. Firebase App Check (Play Integrity)
1. In **Firebase Console -> App Check -> Apps**, register `com.aistudio.baddelha.egxmkp` with **Play Integrity** (using your Play Console SHA-256 certificate).
2. Enable enforcement on **Cloud Firestore** and **Cloud Functions**.
3. For debug builds, register your Android debug token in App Check Debug Tokens.

## 3. Cloud Functions & Secret Manager (Email OTP & Secure Phone Login)
Never place provider API keys or HMAC secrets in the Android APK or `.env`. Store them strictly in Google Cloud Secret Manager via Firebase CLI before deploying `/backend/functions`:

```bash
cd backend/functions
npm install
npm run build

# Configure server-only secrets in Secret Manager:
firebase functions:secrets:set EMAIL_PROVIDER_API_KEY
firebase functions:secrets:set OTP_HMAC_SECRET          # 32+ random hex/base64 bytes
firebase functions:secrets:set FIREBASE_WEB_API_KEY     # Project Web API key for server-side phone+password verification

# Optional environment parameters (resend | sendgrid | ses):
# EMAIL_PROVIDER=resend
# EMAIL_FROM_ADDRESS=no-reply@baddelha.app

# Deploy Cloud Functions, Firestore Rules, and Composite Indexes:
firebase deploy --only functions,firestore:rules,firestore:indexes
```

## 4. Database Security Collections Deployed
- `users_private/{uid}` — Owner/Admin read only; verification & trust flags controlled exclusively by trusted backend.
- `security_settings/{uid}` — Owner toggles notification preferences; backend controls `mfaEnrolled`, `mfaRequired`, `sessionVersion`, and lockout state.
- `otp_challenges/{challengeId}` — **100% server-only**; stores keyed HMAC-SHA256 only (never plaintext OTP), 5-min expiry, max 5 attempts, single-use atomic verify/consume, cleaned automatically every 15 minutes by `cleanupExpiredOtpChallenges`.
- `trusted_devices/{docId}` — Privacy-preserving random UUID device registry (never IMEI).
- `session_registry/{sessionId}` — Server-enforced active/revoked session registry.
- `security_events/{eventId}` — Owner-readable, server-appended security activity timeline.
- `account_recovery_requests/{requestId}` — **100% server-only**.
- `security_audit_logs/{logId}` — Immutable to ordinary users; Admin read-only, Admin SDK write-only.
