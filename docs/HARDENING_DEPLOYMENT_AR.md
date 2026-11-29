# بدّلها — دليل تشغيل نسخة التقوية الأمنية ونقل المشروع

**حالة النسخة: مرشح اختبار Staging فقط، وليس إصدار إنتاج معتمداً.** لم يُنشر أي ملف ولم تُستخدم بيانات اعتماد أو خدمات مدفوعة. احتفظ بالنسخة الأصلية ونسخة احتياطية من بيانات Firebase قبل العمل.

## 1. الحساب الجديد

تغيير حساب Google AI Studio لا ينقل Firebase تلقائياً. إذا كان الهدف الحفاظ على البيانات، الأسهل منح الحساب الجديد الصلاحيات الضرورية في مشروع Firebase القائم دون نقل البيانات. إذا أنشأت مشروعاً جديداً، انقل Auth (مع الاحتفاظ بـ UID ومعلمات تجزئة كلمات المرور)، Firestore وStorage والإعدادات والفهارس، ثم راجع ملكية الصور وتسجيل Google وتوقيع Android وإشعارات FCM وApp Check. لا تحذف المشروع القديم. لا تنسخ مفاتيح الخدمة أو مفاتيح التوقيع إلى دردشة أو مستودع عام. اختبر الترحيل في Staging.

1. استورد مصدر ZIP عبر بيئة Android/Kotlin تدعم المشروع الأصلي؛ قد يلزم GitHub الخاص أو فتح المشروع في Android Studio. لا تعيد إنشاء التطبيق كويب.
2. جهز مشروع Staging مع تطبيق Android بالحزمة `com.aistudio.baddelha.egxmkp`. نزّل `google-services.json` الجديد. سجّل SHA-1 وSHA-256 الخاصة بتوقيعك لتسجيل Google وApp Check.
3. من جذر المشروع نفذ (غيّر المسار والقاعدة بحسب المشروع):
   ```bash
   node tests/configure-project.cjs staging /secure/path/google-services.json '(default)'
   ```
   هذه الأداة تضبط ملف Android XML، ملف google-services، Firebase CLI database، وملف بيئة Functions. لا تقوم بالنشر. إذا احتفظت بالقاعدة المسماة القديمة، أدخل اسمها بدلاً من `(default)`. راجع `firebase-blueprint.json` و`.firebaserc.example` وأدوات الاختبارات القديمة والـ reCAPTCHA/OAuth المرتبطة بالمشروع الجديد يدوياً. املأ allowlist بمعرفات مستقلة. المعرفات فارغة افتراضياً لمنع الاتصال الخطأ؛ التطبيق سيعرض رسالة حظر حتى تكمل هذا الإعداد.
4. تحقق من عدم وجود حسابات تعتمد على Phone Auth فقط أو SMS MFA قبل تعطيلهما. اطلب من أصحاب الحسابات إثبات الملكية من خلال الدعم، واربط بريداً موثوقاً وأعد تعيين كلمة المرور مع الاحتفاظ بـ UID. لا تزل عوامل التحقق تلقائياً. بعد نجاح الترحيل عطّل Phone provider وSMS MFA في Firebase Console / Identity Platform. احتفظ بـ TOTP MFA إن كانت خطتك تدعمه.
5. فعّل Email/Password وGoogle. فعّل App Check لعمليات Functions وFirestore وStorage وFirebase AI Logic بعد تسجيل تطبيق الاختبار. لا تستخدم debug token في نسخة الإنتاج.

## 2. البريد الإلكتروني والسوبر أدمن

استخدم Resend أو SendGrid. تحقق من نطاق الإرسال وSPF/DKIM وDMARC. اضبط `EMAIL_PROVIDER=resend` و`EMAIL_FROM_ADDRESS` في بيئة Cloud Functions. لا تستخدم العنوان الافتراضي غير الحقيقي. أنشئ مفتاح HMAC عشوائياً قوياً (32 بايت على الأقل). أضف السرّين باستخدام Firebase CLI مع تحديد المشروع صراحة:

```bash
firebase functions:secrets:set EMAIL_PROVIDER_API_KEY --project YOUR_STAGING_PROJECT
firebase functions:secrets:set OTP_HMAC_SECRET --project YOUR_STAGING_PROJECT
```

`FIREBASE_WEB_API_KEY` لم يعد مطلوباً لوظائف تسجيل الدخول القديمة. تحقق من إعدادات الفوترة وخطة Firebase قبل استخدام Functions/Storage. اختبر إرسالاً حقيقياً إلى بريد تملكه. لا تُسجّل OTP في التقارير.

السوبر أدمن: سجل بالحساب الأصلي، أكد بريده، فعّل TOTP، ثم قم بالتفعيل من الطرف الموثوق وليس من التطبيق. استخدم Application Default Credentials أو خدمة مخصصة بصلاحيات محدودة؛ لا ترفع مفاتيحها إلى التطبيق:

```bash
FIREBASE_PROJECT_ID=YOUR_STAGING_PROJECT FIRESTORE_DATABASE_ID='(default)' node backend/functions/scripts/activate-super-admin.mjs
```

أعد تسجيل الدخول باستخدام TOTP لتحديث الرمز. البريد وحده غير كافٍ. تحقق من الوثيقة admins/{uid} ومن claims. إزالة الحساب الإداري أو تغييره تحتاج إجراءً إدارياً خارج التطبيق. إذا تعذر التفعيل، لا تضع استثناء في Security Rules.

## 3. ترحيل صور المحادثات القديمة

قواعد Storage لا تقرأ Firestore غير الافتراضي؛ لذلك النسخة الجديدة تستخدم Cloud Functions للتحقق من العضوية وتمنع الوصول المباشر إلى مسار chats. روابط Firebase Storage القديمة ذات download token قد تعمل خارج القواعد حتى إبطالها. امنع وصول الإصدارات القديمة أثناء نافذة الترحيل، وخذ نسخة احتياطية من الصور والوثائق. نفذ الفحص على Staging أولاً:

```bash
FIREBASE_PROJECT_ID=YOUR_STAGING_PROJECT FIRESTORE_DATABASE_ID='(default)' FIREBASE_STORAGE_BUCKET=YOUR_BUCKET node backend/functions/scripts/migrate-private-chat-media.mjs
```

افحص skipped. بعد التأكد من صحة النسخة الاحتياطية والنتائج، أضف `--apply` و`CONFIRM_PROJECT=YOUR_STAGING_PROJECT`. الأداة تحوّل روابط JPEG القديمة المعروفة إلى مرجع خاص وتطلب حذف metadata الخاصة برمز التنزيل؛ تحقق عملياً من رفض الروابط القديمة. الصور غير المطابقة وملفات orphaned تحتاج مراجعة يدوية، ولا تُحذف تلقائياً. الصور المضمنة القديمة تظل تحت قواعد قراءة المحادثة. لم تُنفذ الأداة على أي مشروع حي.

## 4. الاختبارات والتكلفة

من الجذر: `node --test tests/hardening-static.test.cjs`؛ هذه فحوص مصدر فقط. في بيئة تتوفر فيها Node 20 وFirebase CLI وJava وAndroid SDK/Gradle:

```bash
cd backend/functions
npm ci
npm run build
cd ../..
npm install --no-save firebase @firebase/rules-unit-testing
# شغّل المحاكي على مشروع demo فقط
firebase emulators:start --only firestore --project demo-baddelha-hardening
# في نافذة أخرى
FIRESTORE_EMULATOR_HOST=127.0.0.1:8085 node --test tests/hardening-emulator.test.cjs
```

أعد تشغيل suite الأصلية بعد تحديث بياناتها الوهمية (تحتاج حسابات email_verified وusers_private نشطة، وclaims + TOTP + admins binding للإدارة). لا تعتمد على 77 PASS القديمة. نفّذ Gradle assembleDebug، lint وtest على بيئة Android كاملة، واختبار حقيقي على هاتفين. لا تعتمد JS المترجم بدون typecheck ناجح.

الحدود الجديدة: 5 instances و0 minInstances لكل Function بحسب global options؛ 500 محاولة إرسال بريد/24 ساعة على الخادم، وحدود OTP الحالية بالإضافة إلى cooldown؛ 30 رفع صورة/ساعة للحساب و180 قراءة/ساعة، وحد رفع 500 KiB. حد AI للمخرجات 1024 tokens وضبط استدعاءات المراجعة ضمن العداد المحلي. هذه ليست سقفاً للفوترة: حد Gemini المحلي قابل لإعادة الضبط، والإصدارات المعدلة قد تتجاوزه. اضبط quotas على Firebase AI Logic / Google Cloud، ميزانيات وتنبيهات فوترة، حدود مزود البريد، TTL للمجموعات المؤقتة، ومراجعة استهلاك Storage وFunctions. في الإنتاج يلزم proxy خادم إذا أردت حصص AI غير قابلة للتجاوز من العميل. اختر حدوداً تناسب عدد المستخدمين قبل النشر.

لا تنشر حتى تُختبر: OTP (إعادة إرسال، رمز خاطئ، انتهاء، سباق، فشل إرسال، تغيير بريد)، الدخول Google/TOTP والبصمة، نشر بيع وبدل وتبرع وسيارات، حالات الحظر، الإدارة ورفض غير المدير، الصور والمحادثات من عضو وغير عضو، إتمام المعاملة والإشعارات والبيانات القديمة. استعمل مشروع Staging صراحة في أوامر النشر بعد نجاح الاختبارات، ولا تستخدم `firebase deploy` بلا تحديد مشروع.
