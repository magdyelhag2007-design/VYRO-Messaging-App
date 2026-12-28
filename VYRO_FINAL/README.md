# VYRO — النسخة النهائية للتسليم

- **اسم التطبيق**: `VYRO`
- **Package Name**: `com.aistudio.vyro.kxmzqr`
- **الإصدار**: `1.0` (`versionCode = 1`)
- **Min SDK / Target SDK / Compile SDK**: `24` / `37` / `37` (يدعم Android 7.0+ بما فيها Android 10 وما بعده)
- **نوع النسخة**: **Debug APK** (موقّع بمفتاح `debug.keystore` الحالي في المشروع، لعدم توفر مفتاح `Release`)
- **مشروع Firebase**: `gen-lang-client-0018254762`
- **قاعدة Firestore**: `ai-studio-android-vyro-67c488d2-9f96-4e06-be9b-cbcebd9c335d`
- **حساب المالك الوحيد**: `magdyelhajj@gmail.com`

## محتويات `VYRO_FINAL`
- `VYRO.apk` — ملف التثبيت المباشر (73,407,399 بايت).
- `SHA256.txt` — بصمة SHA-256 لملف `VYRO.apk`.
- `BUILD_REPORT.txt` — أدلة البناء والتوقيع وفحص 16 KB.
- `TEST_REPORT.txt` — نتائج الاختبارات الفعلية والاختبارات التي تعذر تنفيذها.
- `design/icon/` — الملفات الأصلية للأيقونة الخضراء والبيضاء النهائية (`#069A68` / `#FFFFFF`).
- `source/` — نسخة من كود المشروع وملفات البناء لإعادة البناء (بدون كاش أو مفاتيح سرية أو `debug.keystore`).

## ملاحظة هامة عند عدم ظهور APK داخل مستعرض الملفات أو عند تصدير المشروع
بعض واجهات الويب وتصدير المشاريع تقوم بتصفية أو إخفاء الملفات الثنائية الكبيرة (`*.apk` بحجم ~73 MB) عند التصفح أو التصدير العام للمشروع.
إذا لم يظهر لك `VYRO.apk` داخل `VYRO_FINAL` عند التصدير من المتصفح، يمكنك تنزيل ملف APK الموقّع من قائمة **الإعدادات ← Build / Generate APK** داخل AI Studio، مع ملاحظة أن النسخة الفعلية موجودة ومُتحقَّق منها في `/app/applet/VYRO.apk` و`/app/applet/VYRO_FINAL/VYRO.apk` وداخل `/app/applet/VYRO_FINAL.zip`.
