# يومي – Yawmi

تطبيق أندرويد (Kotlin + Jetpack Compose) لتنظيم الحياة اليومية: أدوية ومواعيد وفواتير ومصروفات وميزانية ومهام ومشتريات وعادات وشرب مياه، بالعربي والإنجليزي، من غير حساب ولا إنترنت ولا إعلانات.

> **مهم – اقرأ ده الأول**
> المشروع اتكتب من الصفر في بيئة مفيهاش Android SDK ولا إنترنت لمكتبات Google، فـ **ما اتبنيش ولا اتجرّب على جهاز**. الجزء اللي فيه المنطق (الداتا، الفواتير، الجرعات، الميزانية، جدولة التذكيرات…) اتعمله 15 اختبار ونجحوا كلهم. أما واجهة Compose والـ Android فاتراجعت بالقراءة بس. ممكن أول Build يطلع فيه أخطاء صغيرة في الـ compile — ابعتلي نص الخطأ وأصلحه.

## محتويات المجلد
| المسار | الوصف |
|---|---|
| `app/` | كود التطبيق والموارد (عربي + إنجليزي) والاختبارات |
| `store/` | كل اللي محتاجه للمتجر: الأيقونة 512، Feature graphic، نصوص الوصف (عربي/إنجليزي)، سياسة الخصوصية، وقائمة خطوات Play Console |
| `.github/workflows/build.yml` | بناء تلقائي على GitHub لإنتاج `.aab` و`.apk` |
| `gradlew`, `gradle/` | Gradle wrapper (الإصدار 8.14.3) |

## أسهل طريقة للبناء: GitHub Actions (من غير ما تثبّت أي حاجة)
1. اعمل Repository **Private** على GitHub وارفع محتويات المجلد ده (من غير `keystore.properties` ولا ملفات `.jks` — `.gitignore` بيمنعهم).
2. تبويب **Actions → Build Yawmi → Run workflow**.
3. بعد ما يخلص (10–15 دقيقة) نزّل الـ artifact اسمه `yawmi-release`: فيه `.aab` (للمتجر) و`.apk` (للتجربة) و`mapping.txt`.
4. **للتوقيع بمفتاح الرفع**: Settings → Secrets and variables → Actions، وأضف 4 secrets:
   - `KEYSTORE_BASE64` = ناتج الأمر `base64 -w0 yawmi-upload.jks`
   - `KEYSTORE_PASSWORD` و`KEY_ALIAS` (= `yawmi-upload`) و`KEY_PASSWORD` — القيم في ملف `keystore.properties` اللي في مجلد المفتاح.

   من غيرهم الـ `.apk` هيتوقّع بمفتاح debug (ينفع يتثبّت على موبايلك للتجربة) لكن الـ `.aab` **مش هينفع يترفع** على Play. وفيه كمان `app-debug.apk` في نفس الـ artifact.

## البناء من Android Studio
افتح المجلد في Android Studio (Narwhal أو أحدث، JDK 17)، سيب الـ Gradle sync يخلص، وبعدين:
- تجربة: Run ▶ على جهاز/محاكي.
- للمتجر: **Build → Generate Signed App Bundle** واختار `yawmi-upload.jks`.

أو من الـ terminal: ضع `keystore.properties` (انسخ `keystore.properties.example`) في جذر المشروع ثم `./gradlew bundleRelease`.

## مفتاح الرفع (Upload key)
اتعمل مفتاح في مجلد منفصل **خارج** المشروع (`Yawmi-upload-key/`) عشان ما يترفعش على GitHub بالغلط. خد منه نسخة في مكانين آمنين. ولو حابب تعمل مفتاحك بنفسك:
```
keytool -genkeypair -v -keystore yawmi-upload.jks -storetype PKCS12 -alias yawmi-upload -keyalg RSA -keysize 4096 -validity 10000
```
مع Play App Signing، لو ضاع مفتاح الرفع تقدر تطلب من Google استبداله.

## تغيير الاسم أو اسم الحزمة
- **اسم التطبيق الظاهر:** `app_name` في `app/src/main/res/values/strings.xml` و`values-ar/strings.xml`.
- **اسم الحزمة (`com.yawmi.app`) بيتثبّت للأبد بعد أول رفع على Play.** لو هتغيّره، غيّره قبل الرفع في 3 أماكن: `applicationId` و`namespace` في `app/build.gradle.kts`، وكل `package com.yawmi.app` في ملفات الكود (إعادة تسمية المجلدات)، وكمان `targetPackage` و`targetClass` في `app/src/main/res/xml/shortcuts.xml`. الأسهل في Android Studio: Refactor → Rename على الـ package.

## ملاحظات
- **بيانات تطبيق LifeWise القديم** مش بتنتقل: اسم الحزمة جديد فهو تطبيق منفصل.
- التذكيرات «غير دقيقة» عمدًا (`setAndAllowWhileIdle`) عشان ما نحتاجش إذن المنبّهات الدقيقة اللي بيحتاج تصريح خاص في Google Play.
- لقطات الشاشة لصفحة المتجر لازم تتاخد من التطبيق الشغّال (محاكي أو موبايل).
- الخطوات الكاملة للنشر في `store/PLAY-CHECKLIST.md`.
