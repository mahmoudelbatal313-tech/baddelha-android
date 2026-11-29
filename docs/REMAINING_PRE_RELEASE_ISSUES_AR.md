# قائمة المشكلات والعوائق المتبقية قبل النشر التجاري — تطبيق بدّلها (Baddelha)

> **الحالة الحالية للمشروع:** `READY FOR REAL-DEVICE USER ACCEPTANCE TESTING`
> **مبدأ الشفافية:** هذه القائمة تعرض بصدق كامل جميع البنود التي لم تُختبر بعد على جهاز فعلي أو تتطلب إجراءً خارجيًا من مالك المشروع قبل الموافقة على الإنتاج أو Google Play.

---

## 1. بنود لم تُختبر فعليًا بعد (`NOT TESTED` — تتطلب هاتف Android حقيقي + بيئة Staging)

1. **تسجيل الدخول الحقيقي عبر Google Sign-In (`Credential Manager`) والبريد الإلكتروني** على جهاز Android فعلي مرتبط بـ `baddelha-staging` بعد إضافة بصمات SHA-1/SHA-256.
2. **التحقق عبر البريد الإلكتروني وSMS OTP** (بأرقام اختبار مجانية في Staging أولاً).
3. **المصادقة متعددة العوامل (`MFA` — TOTP) لحساب السوبر أدمن** والتحقق الفعلي من تمرير `sign_in_second_factor` واستجابات لوحة التحكم في Staging.
4. **إشعارات Firebase Cloud Messaging (FCM)** في حالات `Foreground` و`Background` والإغلاق التام (`Killed`)، وفتح الشاشة المرتبطة بالضغط على الإشعار، وتعدد الأجهزة، وحذف توكن جهاز واحد عند تسجيل الخروج.
5. **وصول تقارير Firebase Crashlytics وFirebase Performance Monitoring** فعليًا إلى لوحة Firebase Staging Console مع التحقق من خلوها من البيانات الحساسة.
6. **القفل البيومتري (`BiometricPrompt`) وماسح رمز QR (`CameraX`) ومنتقي الصور (`Android Photo Picker`)** على هواتف حقيقية بمقاسات شاشات مختلفة وإصدارات Android متعددة (Android 10–15).
7. **اختبار الأداء الفعلي تحت شبكة 4G/Wi-Fi ضعيفة** (انقطاع الاتصال، إعادة المحاولة، ورفع صور متعددة).

---

## 2. متطلبات البنية التحتية والامتثال قبل الإنتاج وGoogle Play

1. **إنشاء مشروعي Firebase منفصلين (`Staging` أولاً، ثم `Production` لاحقًا بعد نجاح UAT):**
   - نشر `firestore.rules` و`firestore.indexes.json` و`storage.rules` و`backend/functions` (يتطلب خطة Blaze بموافقتك الصريحة).
   - ضبط متغير البريد `EMAIL_FROM_ADDRESS` وخدمة إرسال البريد إن تم تفعيل إشعارات البريد الإلكتروني.
   - ضبط `Cloud Quotas` وتنبيهات الميزانية *(مع تذكّر أن تنبيهات الميزانية لا توقف الإنفاق تلقائيًا)*.
2. **امتلاك وتوثيق نطاق الويب الخاص بك (`YOUR_VERIFIED_DOMAIN`):**
   - استضافة الصفحات الأربعة الجاهزة داخل `/public/` (`privacy-policy.html`, `terms-of-use.html`, `delete-account.html`, `support.html`) عبر HTTPS.
   - تحديث مستضيف رابط التطبيق HTTPS (`android:host`) في `app/src/main/AndroidManifest.xml` (سطر 48) و`app/src/main/java/com/example/MainActivity.kt` (سطر 115) لاستبدال `baddelha.app` بنطاقك الفعلي الموثق، ونشر ملف `.well-known/assetlinks.json`.
3. **توقيع الإصدار (`Upload Keystore` و`Release AAB`):**
   - إنشاء `Upload Keystore` محليًا على جهازك الشخصي فقط وفق `/docs/RELEASE_SIGNING_GUIDE_AR.md`.
   - تسجيل بصمات **SHA-1 / SHA-256** لمفتاح الرفع ولمفتاح **Google Play App Signing** في Firebase Production Console.
4. **البيانات الجغرافية المتبقية في القاعدة المدمجة:**
   - القاعدة المدمجة (`v2.2.0`) تضم **27 محافظة / 290 مركزًا ومدينة وقسمًا / 1,118 قرية وحيًا وعزبة** ولا تغطي جميع القرى والشياخات الـ 5,716 ولا آلاف العزب والنجوع الصغيرة ثابتًا (مغطاة عمليًا عبر آلية «منطقة أخرى غير مدرجة» + اعتماد الإدارة السحابي في `custom_locations` حتى استيراد جدول CAPMAS الكامل).
5. **متطلبات Google Play للحسابات الشخصية الجديدة:**
   - رسوم مطور Google Play Console (`$25` لمرة واحدة).
   - استيفاء اختبار مغلق (**Closed Testing**) بمشاركة **12 مختبرًا فعليًا على الأقل لمدة 14 يومًا متواصلة** قبل فتح مسار الإنتاج (Production).
   - استكمال نماذج **Data Safety** و**Content Rating** و**Target Audience (18+)** و**Delete Account URL** داخل Play Console.

---

## 3. ملاحظة تقنية طفيفة غير معطّلة (تحسين لاحق)
- يوجد تحذير ترجمة غير معطّل (`warning`) واحد فقط في `BaddelhaMessagingService.kt:41` متعلق بـ `onDeletedMessages` deprecated override — لا يؤثر على التشغيل أو البناء أو Lint.
