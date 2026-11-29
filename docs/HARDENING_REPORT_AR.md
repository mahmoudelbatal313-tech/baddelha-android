# تقرير إصلاحات واختبارات تطبيق بدّلها — 29 نوفمبر 2026

## ملخص التنفيذ
تم تعديل المصدر الأصلي المرفق، وليس إعادة كتابة التطبيق من الصفر. تم الاحتفاظ بالحزمة `com.aistudio.baddelha.egxmkp`، والصور والأصول والثيمات والملفات الجغرافية ووظائف السوق الموجودة. **هذه نسخة مرشحة للاختبار، وليست نسخة إنتاج مؤكدة.** لم يُشغّل APK ولم يتم النشر، ولا أدّعي عدم حدوث Regression قبل الاختبار الفعلي.

## الإصلاحات المنفذة

| المحور | التغيير البرمجي | حالة التحقق |
|---|---|---|
| التسجيل والمصادقة | إزالة استدعاءات Firebase Phone SMS وشاشات SMS وتسجيل الهاتف، الإبقاء على Email/Password وGoogle وTOTP والبصمة، توجيه الحساب غير مؤكد البريد إلى شاشة OTP، إبقاء الهاتف للتواصل فقط | فحص المصدر والنحو؛ لم يُجر اختبار جهاز |
| Email OTP | ربط رمز الإرسال بالـ UID والغرض والبريد الأصلي، قفل إرسال بمعاملة Firestore ورفض الرمز السابق، HMAC ورمز عشوائي، 5 دقائق و5 محاولات و60 ثانية، معالجة فشل المزود وحد إجمالي للإرسال | فحص مصدر؛ لم يتم إرسال بريد حقيقي. فشل Auth بعد استهلاك الرمز يتطلب رمزاً جديداً؛ التزامن عبر Auth وFirestore ليس معاملة موزعة |
| النشر | Firestore يشترط مستخدماً نشطاً وبريداً مؤكداً مطابقاً للرمز والملف، عمر 18+، ورقم اتصال صحيح للنشر؛ فحص إضافي في Repository؛ لا يشترط phoneVerified | فحص مصدر؛ اختبار emulator معدّ ولم يُشغّل |
| الإدارة | فرض claims وrole وTOTP ووجود UID binding؛ إزالة bootstrap الذاتي؛ تفعيل السوبر أدمن عبر CLI الموثوق؛ منع fallback الإداري الناجح ظاهرياً | فحص المصدر، يلزم تجربة حساب TOTP فعلي |
| المحادثات | قراءة رسائل بحسب عضوية المحادثة الأم، إنشاء محادثة مرتبطة بمالك إعلان صحيح، صور جديدة من Cloud Functions مع تحقق عضوية وApp Check؛ قواعد Storage تمنع القراءة والكتابة المباشرتين للمحادثات | فحص مصدر؛ الصور القديمة تحتاج ترحيلاً واختبار إبطال الروابط |
| تكاليف التشغيل | 5 maxInstances و0 minInstances؛ حد عالمي 500 محاولة إرسال بريد لكل 24 ساعة؛ حدود الصور والطلبات؛ سقف 1024 token لمخرجات Gemini واحتساب المراجعة في العداد المحلي | إعدادات مصدر فقط؛ لا يمثل سقف فوترة ولا ضمان تكلفة |
| النقل | قائمة معرفات Firebase صريحة تمنع بدء التشغيل حتى تهيئتها، قاعدة Firestore قابلة للتكوين، أداة configure-project ودليل نقل آمن | الأداة نجحت على نسخة مؤقتة؛ لا ترحيل فعلي |
| الاختبارات | إضافة 8 فحوص مصدر، 4 اختبارات قواعد emulator مخصصة، تعديل اختبار التحقق القديم واختبارات Kotlin المتأثرة | 8/8 فحوص مصدر ناجحة؛ المحاكي وGradle لم يُشغّلا |

## نتائج الاختبار الفعلي

- `node --test tests/hardening-static.test.cjs`: **8 passed / 0 failed**. اختبارات ثوابت وعقود المصدر وليست اختبار Firebase حياً.
- Kotlin PSI parser: **62 ملفاً، صفر أخطاء نحوية**. لا يشمل التحقق من الأنواع أو الربط مع Android SDK.
- TypeScript transpileModule: **0 syntax diagnostics**؛ تم تحديث `lib/index.js` وsource map من المصدر. `node --check` ناجح لملف JS ولأدوات الترحيل والتفعيل والاختبارات.
- أداة إعداد المشروع: تجربة محلية في مجلد مؤقت نجحت في تعديل database وإعدادات البيئة. لم تتصل بأي Firebase.
- `npm ci`: انتهت مهلة 18 ثانية (exit 124) ولم تكتمل التبعيات. `tsc --noEmit`: exit 2 بسبب تبعيات Firebase وNode المفقودة؛ لا توجد نتيجة typecheck مؤكدة. بيئة التنفيذ Node 22 بينما المشروع يستهدف Node 20.
- Android build / lint / APK / AAB: **لم يتم**؛ لا يوجد Gradle/Android SDK مهيأ، ولا ملفات توقيع صالحة متاحة.
- Firestore emulator، Storage emulator، الاختبارات التكاملية للـ OTP، وظائف Firebase والتجربة على الهاتف: **لم تُشغّل**. الرقم 77/77 الموجود في التقرير الأصلي تاريخي فقط، وبعض fixtures القديمة تحتاج تكييفاً للسياسة الجديدة.

## حدود ومخاطر متبقية يجب معالجتها قبل الإنتاج

1. تعطيل Phone Auth وSMS MFA في Firebase Console ضروري بعد ترحيل الحسابات القديمة بأمان. ملفات المشروع لا تستطيع تنفيذ ذلك بدون صلاحية الحساب. لم تُحذف حسابات أو بيانات.
2. متطلبات نقل Firebase وGoogle Sign-In وApp Check وTOTP وإرسال البريد ومفاتيح التوقيع لا تزال تحتاج تهيئة. قائمة المشاريع فارغة عمداً؛ التطبيق سيمنع الاتصال حتى تضبطها. ملف google-services الأصلي محفوظ للتوافق لكنه ليس تصريحاً بالنشر عليه.
3. صور المحادثات القديمة قد تحتفظ بروابط تحميل خارج Security Rules. يوجد سكربت dry-run وترحيل اختياري، ولم يتم تشغيله على قاعدة حية. لا تعتبر الخصوصية القديمة مكتملة حتى تُبطل كل الروابط وتختبرها. الملفات غير المطابقة وorphaned تحتاج معالجة مستقلة.
4. الحصص المحلية لـ Gemini لا تمنع كل عميل معدّل، ولا يوجد سقف مالي كلي. تحتاج حصص المنصة وميزانيات وتنبيهات، وخادم وسيط إذا لزم حد غير قابل للتجاوز. الحد العالمي للبريد افتراض اختباري قابل للتعديل، وكذلك حدود الصور والـ instances.
5. لم يُجر تدقيق اختراق شامل لكل وظيفة؛ بعض المسارات التاريخية والتعليقات وحقول phoneVerified وsmsOtpEnabled باقية للتوافق مع البيانات، ولا تستدعي SMS في المصدر الجديد. لا تزال إدارة الجلسات القديمة وfallbacks القديمة وFirestore transitions بحاجة لمراجعة أوسع واختبار. تغييرات قواعد الإدارة قد تتطلب تعديل وظائف UI التي كانت تعتمد على صلاحيات ضمنية. اختبار عدم فقد الوظائف إلزامي.
6. رقم الهاتف هنا غير مُثبت الملكية؛ أي رقم صحيح الصيغة يمكن تسجيله. لا تعرضه كرقم موثق. تحقق من سياسات الخصوصية وإظهار الأرقام.

## الملفات

الملفات الأصلية المعدلة (27):
- `app/src/main/java/com/example/MainActivity.kt`
- `app/src/main/java/com/example/data/AdminAndSupportModels.kt`
- `app/src/main/java/com/example/data/AdminRepository.kt`
- `app/src/main/java/com/example/data/AppEnvironment.kt`
- `app/src/main/java/com/example/data/BaddelhaRepository.kt`
- `app/src/main/java/com/example/data/BaddelhaStorageService.kt`
- `app/src/main/java/com/example/data/GeminiAiService.kt`
- `app/src/main/java/com/example/security/SecurityAuthRepository.kt`
- `app/src/main/java/com/example/security/SecurityModels.kt`
- `app/src/main/java/com/example/ui/BaddelhaApp.kt`
- `app/src/main/java/com/example/ui/BaddelhaViewModel.kt`
- `app/src/main/java/com/example/ui/SecurityViewModel.kt`
- `app/src/main/java/com/example/ui/components/BaddelhaComponents.kt`
- `app/src/main/java/com/example/ui/screens/AdminSecondaryTabs.kt`
- `app/src/main/java/com/example/ui/screens/AuthFlowScreens.kt`
- `app/src/main/java/com/example/ui/screens/SecurityAccountScreens.kt`
- `app/src/main/java/com/example/ui/screens/SecurityCenterScreens.kt`
- `app/src/main/res/values/firebase_applet_config.xml`
- `app/src/test/java/com/example/NotificationsAndTelemetryUnitTest.kt`
- `app/src/test/java/com/example/SecurityArchitectureUnitTest.kt`
- `backend/functions/lib/index.js`
- `backend/functions/lib/index.js.map`
- `backend/functions/scripts/activate-super-admin.mjs`
- `backend/functions/src/index.ts`
- `firestore.rules`
- `firestore.test.js`
- `storage.rules`

ملفات مضافة قبل التقرير (7):
- `backend/functions/scripts/migrate-private-chat-media.mjs`
- `docs/HARDENING_DEPLOYMENT_AR.md`
- `docs/HARDENING_KOTLIN_SYNTAX.txt`
- `docs/HARDENING_STATIC_TEST_RESULTS.txt`
- `tests/configure-project.cjs`
- `tests/hardening-emulator.test.cjs`
- `tests/hardening-static.test.cjs`

ملفات أصلية محذوفة: 0.

دليل التشغيل والنقل: `docs/HARDENING_DEPLOYMENT_AR.md`. سجل الفحوص: `docs/HARDENING_STATIC_TEST_RESULTS.txt` و`docs/HARDENING_KOTLIN_SYNTAX.txt`.
