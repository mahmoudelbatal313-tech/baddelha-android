# دليل إعداد بيئة Firebase Staging المستقلة خطوة بخطوة — تطبيق بدّلها (Baddelha)

> **الغرض:** تجهيز بيئة اختبار حقيقية (**Staging**) معزولة بالكامل عن الإنتاج (**Production**) لاختبار التطبيق على هواتف Android حقيقية قبل الإطلاق التجاري.
> **ملاحظة حاسمة:** لم نقم بإنشاء أو نشر أي مشروع Firebase أو تفعيل أي خطة مدفوعة دون موافقتك. جميع الخطوات التالية تُنفَّذ بمعرفتك داخل **Firebase Console** وعلى جهازك الشخصي.

---

## 1. آلية الحماية المدمجة ضد الاتصال الخاطئ ببيئة الإنتاج

تم تزويد التطبيق بحماية **عزل البيئات (`AppEnvironment.validateProjectIsolation`)** داخل الكود:
- إذا تم بناء نسخة الاختبار (`Debug APK`) بملف `app/google-services.json` يشير عن طريق الخطأ إلى مشروع إنتاجي يحتوي اسمه على `prod` أو `production` (مثل `baddelha-prod`)، **يُغلق التطبيق الاتصال تلقائيًا** ويعرض شاشة تحذير أمنية تمنع لمس بيانات الإنتاج.
- تأكد عند إنشاء مشروع الاختبار أن يكون اسمه ومعرّفه صريحًا لبيئة الاختبار، مثل: **`baddelha-staging`**.

---

## 2. الخطوات المطلوبة منك داخل Firebase Console (لمشروع Staging فقط)

### الخطوة 1 — إنشاء مشروع Staging مستقل وربط تطبيق Android
1. افتح [Firebase Console](https://console.firebase.google.com/) واضغط **Add project**.
2. سمِّ المشروع مثلاً: **`baddelha-staging`** (تجنب كلمة `prod` أو `production` نهائيًا).
3. داخل المشروع اختر **Add app ← Android** وأدخل:
   - **Android package name (`applicationId`):** `com.aistudio.baddelha.egxmkp` *(لا تغيّره أبدًا)*.
   - **App nickname:** `Baddelha Staging`.
   - **Debug signing certificate SHA-1** (وشهادة SHA-256 أيضًا من Project Settings): استخرجها من `debug.keystore` على جهازك أو Android Studio عبر:
     ```bash
     keytool -list -v -keystore debug.keystore -alias androiddebugkey -storepass android -keypass android
     ```
4. حمّل ملف **`google-services.json`** الخاص بـ `baddelha-staging`، وضعه في مسار المشروع `app/google-services.json` عند بناء نسخة الـ Staging على جهازك.

### الخطوة 2 — إعداد Firebase Authentication وGoogle Sign-In وEmail Verification وSMS OTP
1. من القائمة الجانبية اختر **Build ← Authentication ← Get started**.
2. من تبويب **Sign-in method** فعّل:
   - **Email/Password:** فعّل الخيار الأساسي (التسجيل بالبريد وكلمة المرور).
   - **Google:** فعّل Google Sign-In وأدخل بريد الدعم (`mahmoudelbatal313@gmail.com`)؛ ثم تأكد من إضافة بصمات **SHA-1** و**SHA-256** في إعدادات التطبيق وإعادة تنزيل `google-services.json` (تضمين `oauth_client` و`default_web_client_id`).
   - **Email Verification (`Templates`):** راجع قالب رسالة **Email address verification** و**Password reset** وتأكد من اللغة العربية/الإنجليزية الصحيحة.
   - **Phone (SMS OTP — اختياري فقط):**
     - **لتقليل التكاليف:** اترك `smsOtpEnabled = false` في إعدادات الإدارة داخل التطبيق للمستخدمين العاديين (بحيث يكون الدخول بالبريد الإلكتروني وGoogle هو الأساسي).
     - إن أردت اختبار SMS OTP في Staging بدون تكلفة، أضف أرقام اختبار وهمية داخل **Authentication ← Sign-in method ← Phone ← Phone numbers for testing** (مثل `+201000000001` بكود `123456`) — أرقام الاختبار مجانية 100% ولا تستهلك رسائل SMS!
     - وعند التفعيل الفعلي لاحقًا، فعّل **SMS Region Policy** لقصر الإرسال على **مصر (`+20`) فقط** لمنع استغلال الرسائل الدولية.
3. **المصادقة متعددة العوامل (MFA) لحساب الإدارة:**
   - افتح **Authentication ← Settings ← Multi-factor authentication** وفعّل **TOTP (تطبيق المصادقة مثل Google Authenticator — مجاني 100% بدون تكلفة SMS)** (مع إمكانية تفعيل SMS كخيار احتياطي).

### الخطوة 3 — إعداد Cloud Firestore
1. من القائمة الجانبية اختر **Build ← Firestore Database ← Create database**.
2. أنشئ قاعدة البيانات بالمعرّف المعتمد في التطبيق (أو حدّث `firestore_database_id` في `app/src/main/res/values/firebase_applet_config.xml` ليطابق معرّف قاعدة البيانات التي أنشأتها في Staging؛ القيمة الحالية هي `ai-studio-android-8545a3a3-499a-4d2c-909f-3147d0559359`).
3. اختر المنطقة الأقرب لمصر (مثل **`europe-west1`** أو **`me-central1`** أو **`europe-west3`**) وابدأ بوضع **Production mode** (قواعدنا الصارمة `firestore.rules` جاهزة تمامًا).
4. لا تنشر القواعد إلا بعد ربط Firebase CLI بمشروع Staging (انظر الخطوة 5).

### الخطوة 4 — إعداد Firebase Storage
1. من القائمة الجانبية اختر **Build ← Storage ← Get started**.
2. *(ملاحظة تكلفة)*: تفعيل **Firebase Storage** و**Cloud Functions** في المشاريع الحديثة يتطلب ربط المشروع بخطة **Blaze (Pay-as-you-go)**. لا ترقِّ الخطة إلا بعد قرارك وموافقتك.
3. ستُنشر قواعد `storage.rules` الجاهزة في المشروع مع خطوة النشر لـ Staging.

### الخطوة 5 — نشر القواعد والفهارس وCloud Functions إلى مشروع Staging (بموافقتك فقط)
من جهازك المحلي بعد تثبيت `firebase-tools` وتسجيل الدخول (`firebase login`):
1. انسخ `.firebaserc.example` إلى `.firebaserc` واضبط اسم مشروع Staging فقط (`"staging": "baddelha-staging"`).
2. اختر بيئة Staging صراحةً:
   ```bash
   firebase use staging
   ```
3. اضبط عنوان البريد المرسل للإشعارات البريدية (اختياري؛ إذا لم يُضبط لن يتعطل البناء):
   ```bash
   firebase functions:secrets:set EMAIL_FROM_ADDRESS
   ```
4. ابنِ الدوال وتأكد من خلوها من الأخطاء:
   ```bash
   npm --prefix backend/functions run build
   ```
5. انشر إلى **Staging فقط** (بعد موافقتك):
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes,storage,functions --project baddelha-staging
   ```

### الخطوة 6 — إعداد Firebase Cloud Messaging (FCM)
1. تأكد من تفعيل **Firebase Cloud Messaging API (V1)** في Google Cloud Console لمشروع `baddelha-staging`.
2. لا تحتاج إلى Server Key قديم (Legacy) — دوال `backend/functions` تستخدم **Admin SDK v12 (HTTP v1)** الحديث تلقائيًا.
3. تأكد من قبول إذن الإشعارات (`POST_NOTIFICATIONS`) عند فتح التطبيق على Android 13+.

### الخطوة 7 — إعداد Crashlytics وPerformance Monitoring
1. **Crashlytics:** من القائمة الجانبية اختر **Run ← Crashlytics ← Enable Crashlytics**. عند تشغيل نسخة Staging على هاتف حقيقي ستبدأ الجلسات والتقارير بالظهور تلقائيًا خلال دقائق (مع تنقيح كامل لأي بريد أو هاتف أو OTP أو JWT أو شات).
2. **Performance Monitoring:** من القائمة الجانبية اختر **Run ← Performance ← Get started**؛ الـ SDK مدمج مسبقًا في التطبيق (`firebase-perf` و`BaddelhaPerformanceMonitor`).

### الخطوة 8 — إعداد Firebase App Check
1. من القائمة الجانبية اختر **Build ← App Check ← Apps** واختر تطبيق `com.aistudio.baddelha.egxmkp`.
2. لبيئة **Staging (Debug APK):**
   - شغّل التطبيق على هاتفك الحقيقي وراقب `Logcat` للبحث عن السطر:
     `DebugAppCheckProvider: Enter this debug secret into the allow list in the Firebase Console: XXXXXXXX-XXXX-XXXX-XXXX-XXXXXXXXXXXX`
   - انسخ هذا الرمز واضغط القائمة (`⋮`) بجانب التطبيق في App Check ← **Manage debug tokens** ← **Add debug token** والصقه.
3. لبيئة **Production (Release AAB لاحقًا):** اختر مزود **Play Integrity** وفعّل التطبيق بعد إضافة بصمة SHA-256 لمفتاح Google Play App Signing.
4. *(توصية UAT)*: ابدأ App Check في وضع **Monitoring** أثناء أول يوم اختبار في Staging للتأكد من قبول 100% من طلبات جهاز الاختبار، ثم فعّل **Enforcement** على Firestore وFunctions وStorage.

---

## 3. ملخص الإجراءات التي تتطلب تنفيذك الشخصي في Console

| الإجراء | هل يتطلب خطة مدفوعة (Blaze)؟ | ملاحظة |
|---|---|---|
| إنشاء مشروع `baddelha-staging` وتنزيل `google-services.json` | لا (مجاني) | ضروري قبل تثبيت نسخة Staging |
| تفعيل Auth (Email + Google + Email Verification + MFA TOTP) | لا (مجاني حتى 50K MAU) | إضافة SHA-1 / SHA-256 إلزامية لـ Google Sign-In |
| تفعيل Cloud Firestore ونشر `firestore.rules` | لا (Spark مجاني للحدود اليومية) | قاعدة بيانات Staging مستقلة |
| تفعيل Crashlytics + Performance + FCM + App Check | لا (مجاني بالكامل) | تسجيل Debug Token لجهاز الاختبار |
| نشر `Cloud Functions` + تفعيل `Storage` | **نعم (يتطلب Blaze)** | توجد حصة مجانية شهرية كبيرة؛ ضع Budget Alert فورًا (مع تذكّر أن التنبيهات لا توقف الإنفاق تلقائيًا) |
| تفعيل SMS OTP لأرقام حقيقية | **نعم (يتطلب Blaze)** | استخدم **أرقام الاختبار المجانية** في Staging، واترك `smsOtpEnabled = false` للمستخدمين العاديين افتراضيًا |
