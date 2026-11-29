# دليل إعداد Firebase، التوقيع الآمن (Release AAB)، والاختبار الميداني — Baddelha (بدّلها)

> **تنبيه أمان إلزامي:** لا تقم أبدًا بحفظ ملف Keystore (`*.jks` / `*.keystore`) أو كلمات المرور (`STORE_PASSWORD`, `KEY_PASSWORD`) أو مفاتيح API داخل الكود المصدري أو مستودع Git.

---

## 1. إنشاء وحفظ مفتاح التوقيع الآمن (Upload Keystore) لبناء Release AAB / APK

### الخطوة 1: إنشاء Upload Keystore على جهازك الشخصي الآمن
نفّذ الأمر التالي محليًا على جهازك (خارج مجلد المستودع العام، مع الاحتفاظ بنسخة مشفرة آمنة في Password Manager):

```bash
keytool -genkeypair -v \
  -storetype PKCS12 \
  -keystore ~/secure-keys/baddelha-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

> ملاحظة: إعداد `app/build.gradle.kts` جاهز مسبقًا لقراءة المتغيرات البيئية (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) مع `keyAlias = "upload"` دون تعديل أي سطر في ملفات Gradle!

### الخطوة 2: بناء حزمة Google Play (`Release AAB`) وحزمة (`Release APK`)
```bash
export KEYSTORE_PATH="$HOME/secure-keys/baddelha-upload-key.jks"
export STORE_PASSWORD="ضع_كلمة_سر_المخزن_هنا"
export KEY_PASSWORD="ضع_كلمة_سر_المفتاح_هنا"

# بناء Google Play App Bundle (المطلوب لمتجر Google Play)
gradle :app:bundleRelease

# بناء Release APK (للاختبار المباشر)
gradle :app:assembleRelease
```
المخرجات المتوقعة:
* **Release AAB:** `app/build/outputs/bundle/release/app-release.aab`
* **Release APK:** `app/build/outputs/apk/release/app-release.apk`

### الخطوة 3: استخراج بصمات SHA-1 وSHA-256 لتسجيلها في Firebase & Google Play App Signing
```bash
keytool -list -v -keystore ~/secure-keys/baddelha-upload-key.jks -alias upload
```
* أضف بصمتَي **SHA-1** و**SHA-256** لكلٍ من:
  1. مفتاح الرفع (`Upload Key`) للاختبار المحلي.
  2. مفتاح توقيع Google Play (`App Signing Key` من Play Console ← Setup ← App signing) لعمل Google Sign-In وApp Check (Play Integrity) على النسخة المنشورة.

---

## 2. قائمة إعدادات Firebase Console المطلوبة قبل النشر التجاري

1. **Firebase Authentication:**
   * تفعيل: `Email/Password`، `Google Sign-In` (مع SHA-1/SHA-256)، و`Phone` (SMS OTP).
   * تفعيل **Multi-Factor Authentication (TOTP + SMS)** عبر Identity Platform إن أردت تفعيل التحقق الثنائي الإجباري.
2. **Cloud Firestore & Storage & Functions (لا تنشر إلا بعد قرارك النهائي):**
   * `cd backend/functions && npm install && npm run build`
   * التحقق من وجود متغيرات البريد الإلكتروني (SMTP/SendGrid/Resend) كـ Firebase Secrets (`firebase functions:secrets:set`).
   * النشر الموحد بعد موافقتك:
     `firebase deploy --only firestore:rules,firestore:indexes,storage,functions`
   * منح صلاحية `superAdmin: true` لمرة واحدة لحساب `mahmoudelbatal313@gmail.com` بعد التحقق من الـ UID الحقيقي.
3. **Firebase App Check:**
   * تفعيل **Play Integrity API** لتطبيق Android (`com.aistudio.baddelha.egxmkp`) وربط SHA-256 من Google Play App Signing.
   * تسجيل Debug Token لأجهزة الاختبار الداخلية فقط.
4. **Firebase Cloud Messaging (FCM):**
   * التأكد من تفعيل Firebase Cloud Messaging API (V1) في Google Cloud Console للمشروع.
5. **Firebase Crashlytics & Performance Monitoring:**
   * فتح قسم **Crashlytics** و**Performance** في Firebase Console والضغط على "Enable" لاستقبال التقارير تلقائيًا بمجرد تثبيت التطبيق على جهاز فعلي.

---

## 3. الخدمات التي تتطلب خطة مدفوعة أو تكاليف مالية

| الخدمة | التكلفة / الخطة | متى تصبح مطلوبة؟ |
| :--- | :--- | :--- |
| **Firebase Blaze Plan (Pay-as-you-go)** | دفع حسب الاستخدام (مع حصة مجانية شهرية) | إلزامية لنشر Cloud Functions وFirebase Storage وCloud Scheduler |
| **Firebase Phone Auth / SMS OTP (مصر +20)** | بعد الحصة المجانية المحدودة تُحتسب تكلفة لكل رسالة SMS | عند تفعيل تسجيل الدخول أو التحقق عبر رسائل SMS في الإنتاج |
| **مزود بريد إلكتروني (SendGrid / Resend / SMTP)** | مجاني لحد شهري ثم خطة مدفوعة حسب الحجم | لإرسال رموز Email OTP وإشعارات الأمان من Cloud Functions |
| **حساب مطور Google Play Console** | 25 دولارًا لمرة واحدة | إلزامي لرفع AAB والاختبار الداخلي/المغلق/الإنتاجي على Google Play |
| **استضافة النطاق الخاص بك (`YOUR_VERIFIED_DOMAIN`)** | رسوم النطاق (~10–15 دولارًا سنويًا) + Firebase Hosting مجاني للحد الأساسي | لاستضافة `assetlinks.json` وصفحات السياسة الجاهزة داخل `/public/` |

---

## 4. خطة الاختبار اليدوي على هاتف Android حقيقي (باستخدام `app-debug.apk`)

> ملاحظة: البيئة السحابية لا تحتوي على هاتف Android فعلي أو ADB، لذا لم تُنفَّذ هذه البنود على جهاز حقيقي ويجب اختبارها قبل الانتقال إلى Closed Testing:

- [ ] إنشاء حساب جديد بالبريد وكلمة مرور + التحقق من البريد الإلكتروني.
- [ ] تسجيل الدخول عبر Google Sign-In.
- [ ] التحقق من رقم الهاتف المصري (`+201...`) عبر SMS OTP.
- [ ] تفعيل وتسجيل الدخول بالبصمة (`BiometricPrompt`) ثم اختبار قفل/فتح التطبيق.
- [ ] تسجيل الدخول بحساب السوبر أدمن (`mahmoudelbatal313@gmail.com`) والتحقق من ظهور لوحة الإدارة، ثم اختبار حساب آخر والتأكد من اختفاء ومنع اللوحة تمامًا.
- [ ] إضافة إعلان عادي + إعلان سيارة + إعلان عقار مع رفع صور عبر Android Photo Picker ثم تعديل الإعلان.
- [ ] إرسال عرض تبديل مباشر + عرض تبديل بفرق سعر + عرض شراء + عرض مقابل (Counteroffer) + طلب تبرع مجاني.
- [ ] اختبار المحادثة المباشرة، مشاركة بطاقة إعلان، الإبلاغ عن المحادثة، وحظر/فك حظر مستخدم.
- [ ] اختبار استقبال إشعارات FCM في حالتي **Foreground** و**Background** والضغط عليها للتحقق من فتح الشاشة المرتبطة مباشرة (المحادثة / التبادلات / تفاصيل الإعلان).
- [ ] اختبار البحث والفلاتر (المحافظة ← المركز/المدينة ← القرية/الحي، السيارات، العقارات).
- [ ] قطع الإنترنت أثناء الاستخدام وإعادة الاتصال (التأكد من شريط التنبيه وعدم الانهيار).
- [ ] تسجيل الخروج والتأكد من مسح `fcmToken` وتوقف الإشعارات، ثم اختبار طلب حذف الحساب.
- [ ] التحقق من ظهور أول تقرير/حدث في **Firebase Crashlytics** و**Performance** داخل Firebase Console.
