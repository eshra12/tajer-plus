# تاجر بلس — النسخة التأسيسية

هذه بداية منظمة للمشروع وليست النسخة التجارية المكتملة بعد.

## الموجود حاليًا
- مشروع Android باستخدام Kotlin وJetpack Compose.
- واجهة عربية أولية للوحة المحل.
- قاعدة بيانات أولية متعددة المحلات في `supabase/schema.sql`.
- فصل العضويات والأدوار الأساسية.
- جدول إصدارات التطبيق تمهيدًا للتحديثات الإلزامية.
- GitHub Actions لبناء APK تجريبي.

## بناء APK
ارفع الملفات إلى مستودع GitHub جديد، ثم افتح:
Actions → Build Tajer Plus APK → Run workflow
وبعد نجاح البناء نزّل artifact باسم `tajer-plus-debug-apk`.

## مهم للأمان
- لا تضع مفتاح Supabase `service_role` داخل التطبيق.
- لا تمنح نفسك صلاحية المدير الأعلى من واجهة التطبيق.
- صلاحية `super_admin` يجب ضبطها من جهة موثوقة فقط.
- شاشة التحديث الإجباري ستُربط بجدول `app_releases` في مرحلة التحديثات.
- APK التجريبي الحالي لا يتصل بقاعدة البيانات بعد، وأزرار الأقسام واجهات أولية فقط.

## بيانات التطبيق
- الاسم: تاجر بلس
- package: `com.tajerplus.app`
- versionCode: 1
- versionName: 1.0.0

## إعداد Supabase وتسجيل الدخول (الإصدار 1.4.0)
- عنوان المشروع المضمن في التطبيق: `https://yuhbpcewusemzgvymbnd.supabase.co`.
- يستخدم التطبيق Publishable key فقط. لا تضع `service_role` أو أي سر إداري داخل التطبيق أو صفحة الويب.
- شاشة الدخول تدعم تسجيل الحساب، تسجيل الدخول، وطلب رابط استعادة كلمة المرور بالبريد.
- صفحة استعادة كلمة المرور موجودة في `web/recovery.html` وتُنشر عبر GitHub Pages workflow.

### خطوات إعداد الاستعادة
1. ارفع الملفات إلى مستودع `eshra12/tajer-plus` على فرع `main`.
2. من GitHub افتح Settings > Pages واجعل Source = GitHub Actions.
3. افتح Actions وشغّل `Deploy Tajer Plus recovery page` أو انتظر تشغيله بعد رفع الملفات، حتى تصبح الصفحة متاحة على `https://eshra12.github.io/tajer-plus/recovery.html`.
4. في Supabase افتح Authentication > URL Configuration، واجعل Site URL هو `https://eshra12.github.io/tajer-plus/` وأضف `https://eshra12.github.io/tajer-plus/recovery.html` إلى Redirect URLs.
5. في Supabase Authentication > Providers > Email، فعّل تأكيد البريد الإلكتروني إذا أردت إلزام المستخدم بتأكيد بريده قبل الدخول.
6. جرّب إنشاء حساب، ثم تسجيل الدخول، ثم «نسيت كلمة المرور؟» وافتح الرابط الذي يصل إلى البريد.

### حدود هذا الإصدار
هذا تحديث لبوابة الحسابات واستعادة كلمة المرور فقط. بيانات المخزون والمبيعات والمصروفات وغيرها ما زالت محلية على الجهاز في هذا الإصدار؛ لم يتم بعد ترحيلها إلى جداول Supabase أو تشغيل مزامنة متعددة الأجهزة أو الاشتراكات أو لوحة Super Admin. البريد المحدد كمالك لا يمنح صلاحيات إدارية تلقائيًا؛ صلاحية Super Admin يجب منحها من جهة خادمية موثوقة.
