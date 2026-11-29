# دليل إنشاء مفتاح التوقيع (`Upload Keystore`) وبناء حزمة الإصدار (`Release AAB`) — تطبيق بدّلها (Baddelha)

> **تنبيه أمني بالغ الأهمية:**
> - **لا تُنشئ** مفتاح التوقيع الإنتاجي (`Upload Keystore`) على أي خادم سحابي أو داخل بيئة التطوير المشتركة أو داخل مستودع Git.
> - **لا تشارك** كلمات مرور المفتاح أو ملف `.jks` مع أي طرف أو داخل الدردشة.
> - يُنشأ المفتاح **محليًا على جهازك الشخصي الآمن فقط**، وتُحفظ نسخة احتياطية مشفّرة منه في مكانين آمنين منفصلين.

---

## 1. بيانات الهوية الثابتة للتطبيق (يجب عدم تغييرها)

- **معرّف التطبيق (`applicationId`):** `com.aistudio.baddelha.egxmkp`
- **نطاق الموارد (`namespace`):** `com.example`
- **اسم المشروع:** `Baddelha`
- **قاعدة حاسمة:** تغيير `applicationId` بعد رفع أول نسخة على Google Play يمنع تحديث التطبيق نهائيًا ويُنشئ تطبيقًا مختلفًا، كما يكسر ربط Firebase App و`google-services.json`. حافظ على `com.aistudio.baddelha.egxmkp` كما هو تمامًا.

---

## 2. الخطوة الأولى: إنشاء مفتاح الرفع (`Upload Keystore`) محليًا على جهازك

يمكنك إنشاء المفتاح بأحد الأسلوبين التاليين (اختر الأسلوب الأسهل لك):

### الطريقة (أ) — عبر سطر الأوامر (`keytool`) على جهازك الشخصي
افتح الطرفية (Terminal / PowerShell) في مجلد آمن **خارج** مجلد المشروع، ثم نفّذ الأمر التالي (سيطلب منك `keytool` إدخال كلمات المرور بشكل تفاعلي آمن على جهازك):

```bash
keytool -genkeypair -v \
  -storetype PKCS12 \
  -keystore baddelha-upload-keystore.jks \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -alias upload
```

أجب عن الأسئلة الظاهرة (الاسم، المؤسسة، المدينة، رمز الدولة `EG`)، ثم احفظ ملف `baddelha-upload-keystore.jks` وكلمتي المرور (`Store Password` و`Key Password`) في مدير كلمات مرور موثوق.

### الطريقة (ب) — عبر Android Studio (واجهة رسومية)
1. افتح المشروع في **Android Studio**.
2. من القائمة العلوية اختر: **`Build` ← `Generate Signed App Bundle or APK...`**
3. اختر **`Android App Bundle`** ثم اضغط **`Next`**.
4. تحت `Key store path` اضغط **`Create new...`**.
5. اختر مسارًا آمنًا **خارج** مجلد الكود (مثل `~/secure-keys/baddelha-upload-keystore.jks`)، وحدد:
   - **Alias:** `upload`
   - **Validity (years):** `25` على الأقل
   - أدخل كلمات مرور قوية واحفظها بأمان.

---

## 3. الخطوة الثانية: تجهيز ملف `google-services.json` لبيئة الإنتاج

قبل بناء نسخة الإصدار (`Release AAB`) التي ستُرفع لاحقًا إلى Google Play (عند موافقتك على النشر):
1. استخرج بصمات **SHA-1** و**SHA-256** لمفتاح الرفع (`Upload Keystore`) بالأمر:
   ```bash
   keytool -list -v -keystore baddelha-upload-keystore.jks -alias upload
   ```
2. في **Firebase Console** (لمشروع الإنتاج المستقل) ← `Project Settings` ← تطبيق Android (`com.aistudio.baddelha.egxmkp`):
   - أضف بصمات **SHA-1** و**SHA-256** الخاصة بمفتاح الرفع.
   - *(مهم جدًا بعد أول رفع لـ Google Play)*: انسخ أيضًا بصمات **App Signing Key Certificate (SHA-1 وSHA-256)** من **Google Play Console ← `Setup` ← `App signing`** وأضفها إلى Firebase Console، لأن Google Play يُعيد توقيع النسخة النهائية للمستخدمين بمفتاح التوقيع الخاص به، وبدون إضافتها سيتعطل **Google Sign-In** و**App Check** على نسخة المتجر!
3. حمّل ملف `google-services.json` الخاص بمشروع الإنتاج وضعه في المسار `app/google-services.json` على جهازك المحلي أثناء بناء حزمة الإنتاج.

---

## 4. الخطوة الثالثة: بناء حزمة `Release AAB` الموقّعة

### الخيار 1 — عبر Android Studio (موصى به لأنه لا يكتب كلمات المرور في ملفات المشروع)
1. تأكد من أن `app/build.gradle.kts` يحتفظ بنفس `applicationId = "com.aistudio.baddelha.egxmkp"` ورفع `versionCode` و`versionName` عند كل إصدار جديد.
2. اختر **`Build` ← `Generate Signed App Bundle or APK...`** ← **`Android App Bundle`**.
3. اختر ملف `baddelha-upload-keystore.jks` وأدخل `Alias` وكلمات المرور.
4. اختر البناء **`release`** واضغط **`Create`**.
5. ستجد الملف النهائي الجاهز للرفع لاحقًا في:
   ```text
   app/release/app-release.aab
   ```

### الخيار 2 — عبر Gradle CLI (باستخدام متغيرات بيئة مؤقتة دون حفظ أسرار في Git)
1. تأكد أن `.gitignore` يستبعد `*.jks` و`*.keystore` و`keystore.properties` (لا ترفع أي مفتاح إلى Git أبدًا).
2. عند التجهيز النهائي على جهازك المحلي فقط، مرّر بيانات التوقيع عبر خصائص بيئة محلية ثم نفّذ:
   ```bash
   ./gradlew :app:bundleRelease
   ```
   *(ملاحظة: داخل بيئة AI Studio السحابية لا نُعدّل `signingConfigs` أو `debug.keystore` نهائيًا؛ يُنفّذ توقيع الإنتاج على جهازك الشخصي أو في CI آمن بأسرار مشفّرة فقط).*
3. تحقق من صحة توقيع الحزمة قبل أي رفع:
   ```bash
   jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
   ```

---

## 5. تفعيل Google Play App Signing والنسخ الاحتياطي الآمن

1. عند إنشاء التطبيق في **Google Play Console**، فعّل **Play App Signing** (إلزامي لحزم AAB الجديدة).
2. احتفظ بنسختين احتياطيتين مشفرتين من `baddelha-upload-keystore.jks` (مثلاً: وحدة تخزين خارجية مشفرة + خزينة كلمات مرور مشفرة).
3. في حال فقدان مفتاح الرفع (`Upload Key`) لا قدّر الله، يتيح لك **Play App Signing** طلب إعادة تعيين مفتاح الرفع من دعم Google Play دون فقدان التطبيق أو المستخدمين، بشرط تفعيل Play App Signing من البداية.
4. تحقق من ملفات R8 Mapping (`app/build/outputs/mapping/release/mapping.txt`)؛ مكون Crashlytics Gradle Plugin يرفعها تلقائيًا أو يمكنك رفعها في Play Console لقراءة تقارير الأعطال بوضوح.

---

## 6. قائمة تحقق سريعة قبل رفع أي Release AAB لاحقًا

- [ ] `applicationId` ما زال `com.aistudio.baddelha.egxmkp`.
- [ ] `minifyEnabled = true` و`shrinkResources = true` مفعلان في بناء `release`.
- [ ] ملف `google-services.json` المدمج يخص مشروع **Production** وليس Staging أو Development.
- [ ] بصمات SHA-1 وSHA-256 لكل من **Upload Key** و**Play App Signing Key** مسجلة في Firebase Console.
- [ ] روابط السياسات (`/public/privacy-policy.html`, `terms-of-use.html`, `delete-account.html`, `support.html`) مستضافة فعليًا على نطاقك الموثق وتعمل عبر HTTPS بدون أخطاء.
- [ ] اجتياز قائمة الاختبار اليدوي على جهاز Android حقيقي (`/docs/REAL_DEVICE_QA_CHECKLIST_AR.md`).
