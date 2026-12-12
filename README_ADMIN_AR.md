# تاجر بلس إدارة 1.1.0

## ما الذي تغير
- حفظ access token وrefresh token محليًا في SharedPreferences واستعادة الجلسة عند فتح التطبيق.
- تجديد جلسة Supabase باستخدام refresh token عند رفض access token.
- إدارة الباقات: إضافة/تعديل حسب code، الاسم العربي والإنجليزي، السعر، المدة، وإعادة تحميل القائمة.
- تفعيل الاشتراك بكتابة بريد المستخدم؛ Edge Function تبحث عن الحساب على الخادم وتقرأ مدة الباقة من subscription_plans.
- رسائل عامة أو خاصة بالبريد الإلكتروني.
- نشر بيانات تحديث APK مع خيار force update.
- جميع عمليات الإدارة تمر عبر Edge Function وتتحقق من app_metadata.role = super_admin. لا يوجد service role داخل APK.

## رفع الملفات
ادمج محتويات هذه الحزمة في جذر مستودع tajer-plus مع عدم حذف الملفات الموجودة. شغّل GitHub Actions: Build Tajer Plus Admin APK.

## نشر Edge Function
انسخ `supabase/functions/admin-subscriptions/index.ts` إلى المسار نفسه في مشروعك، ثم انشر الدالة `admin-subscriptions` من Supabase Dashboard أو CLI. لا تضع service role في التطبيق أو GitHub أو أي ملف عام؛ تستخدم الدالة متغير الخادم `SUPABASE_SERVICE_ROLE_KEY` المتاح في بيئة Supabase.

## قاعدة البيانات
جدول subscription_plans وsubscriptions موجودان في schema الحالي. Migration `20261213_admin_messages.sql` تنشئ جداول الرسائل إذا لم تكن موجودة. شغّلها مرة واحدة في SQL Editor إن لم تكن شغّلتها سابقًا.

## ملاحظات مهمة
- تسجيل الدخول يتطلب اتصالًا بالإنترنت أول مرة. بعده تحفظ الجلسة وتجدد تلقائيًا طالما refresh token صالح.
- التفعيل بالبريد يبحث حتى 2000 حساب؛ لو حسابك بعد ذلك، وسّع pagination في Edge Function.
- التطبيق الأصلي يحتاج تحديثًا منفصلًا لقراءة `subscription_plans` من Supabase وعرضها ديناميكيًا؛ مجرد إضافة باقة في لوحة الإدارة لا يجعلها تظهر في APK قديم لا يقرأ الجدول. لا تستخدم هذه النسخة لتفعيل مدفوعات آلية؛ التفعيل يدوي من المدير.
- لم يتم تأكيد بناء APK داخل بيئة التحرير؛ GitHub Actions هو اختبار البناء المطلوب.
