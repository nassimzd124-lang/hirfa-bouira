# قائمة إعداد حِرفة البويرة مع Supabase (Setup Checklist)

## 1. تشغيل مخطط قاعدة البيانات وStorage وRLS
1. افتح لوحة تحكم مشروع Supabase: `https://supabase.com/dashboard/project/ubpqxlrqavvonczuxblc`
2. اذهب إلى **SQL Editor** → **New query**.
3. انسخ محتوى الملف `supabase/migrations/hirfa_bouira.sql` كاملاً واضغط **Run**.
4. ستحصل تلقائياً على:
   - جميع بلديات ولاية البويرة الـ 45 (`municipalities`) بما فيها البويرة، الأسنام (El Asnam)، سور الغزلان، الأخضرية، عين بسام، بشلول، إلخ.
   - جميع الحرف والمهن الـ 32 (`categories`).
   - الجداول: `profiles`, `listings`, `listing_likes`, `comments`, `reviews`, `threads`, `messages`, `blocks`.
   - فهارس الأداء ومُشغّلات `updated_at` للمزامنة التدريجية دون إنترنت.
   - تقييم عادل وتلقائي للحرفيين (دون لوحة إدارة) مبني على معايير الأخلاق وجودة العمل مع مهلة دفاع 48 ساعة.
   - حاويات التخزين (`avatars`, `listing-media`, `voice-notes`) وسياسات **RLS** لقراءة عامة عبر كل البلديات وتعديل خاص بكل مستخدم فقط.

## 2. إعداد المصادقة (Email / Password & OTP — بدون SHA-1 أو Google Sign-In)
1. من لوحة Supabase: **Authentication → Providers → Email**.
2. فعّل **Email** (كلمة المرور + رمز OTP عبر البريد الإلكتروني).
3. للاختبار السريع، يمكنك تعطيل **Confirm email** مؤقتاً أو إبقاء التحقق عبر رمز OTP مفعلاً.

## 3. (اختياري) دالة الفحص الخادمي للصور (Anti-AI Edge Function)
- لا توجد أي مفاتيح سرية لطرف ثالث داخل تطبيق الأندرويد.
- لنشر الدالة الاختيارية `verify-photo`:
  ```bash
  supabase functions deploy verify-photo
  ```
- إذا لم تُنشر الدالة بعد، يعمل التطبيق بسلاسة باستخدام طبقة الفحص المحلي (`EXIF + texture/sharpness heuristics`) وتصنيف الحالات الحدية كـ `needs_review` برسالة عربية واضحة.

## 4. إعداد المتغيرات داخل المشروع
- تُقرأ الإعدادات العامة عبر **Secrets Gradle Plugin** من ملف `.env` (أو `.env.example` كافتراضي) وتُحقن داخل `BuildConfig`:
  - `SUPABASE_URL=https://ubpqxlrqavvonczuxblc.supabase.co`
  - `SUPABASE_PUBLISHABLE_KEY=sb_publishable__djChxEez_0-UEv_WvJ2BA_H4MN8pfg`
- لا تضع أبداً مفتاح `service_role` داخل تطبيق الأندرويد أو داخل النسخ الاحتياطي المحلي بصيغة JSON.
- (عند العمل محلياً في Android Studio على جهازك الخاص يمكنك أيضاً استخدام `.env` أو `gradle.properties` حسب رغبتك.)
