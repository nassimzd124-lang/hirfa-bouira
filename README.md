# حِرفة البويرة (Hirfa Bouira)

تطبيق أندرويد مجاني 100% يربط الحرفيين والزبائن عبر جميع **بلديات ولاية البويرة الـ 45** مع مزامنة سحابية عبر Supabase، ودردشة مباشرة (نص، صوت، وموقع GPS)، وعمل دون إنترنت (Room Offline-First).

## التشغيل والبناء (Android Studio)
1. افتح مجلد المشروع مباشرة في **Android Studio** (JDK 17).
2. تُقرأ إعدادات Supabase تلقائياً من `.env.example` (أو `.env` إن وُجد) عبر Secrets Gradle Plugin دون الحاجة إلى `local.properties`.
3. اضغط **Sync Project with Gradle Files** ثم **Run** أو **Build → Generate Signed Bundle / APK** لإنشاء نسخة Release موقعة.

## إعداد سيرفر Supabase (ضروري للمزامنة والدردشة عبر الإنترنت)
1. افتح لوحة تحكم مشروعك في Supabase → **SQL Editor**.
2. الصق وشغّل ملف `supabase/migrations/hirfa_bouira.sql` كاملاً.
   - هذا الملف آمن لإعادة التشغيل (idempotent)، وينشئ جميع الجداول (45 بلدية، 32 حرفة، الحسابات، المنشورات، الإعجابات، التعليقات، التقييمات، الحظر، المحادثات والرسائل)، ومجلدات التخزين (`avatars`, `listing-media`, `voice-notes`)، وسياسات الأمان RLS، وتفعيل Realtime، ومشغّل إنشاء `profiles` تلقائياً عند التسجيل.
3. من **Authentication → Providers → Email**:
   - فعّل **Email** (يعمل مع أي بريد `@gmail.com` أو غيره بكلمة مرور أو رمز OTP).
   - للاختبار السريع يمكنك تعطيل **Confirm email**.

## الإصدار التلقائي عبر GitHub Releases
يتضمن المشروع `.github/workflows/main.yml`:
- يبني `app-debug.apk` تلقائياً عند كل دفع (`push`) إلى `main`.
- عند إضافة أسرار التوقيع (`RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`) ودفع وسم إصدار مثل `v1.0.0`، يبني APK الإصدار الموقّع وينشره مباشرة داخل **GitHub Releases**.
