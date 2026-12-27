# حرفة البويرة (Hirfa Bouira)

تطبيق أندرويد مجاني 100% يربط الحرفيين والزبائن عبر جميع **بلديات ولاية البويرة الـ 45**[span_31](start_span)[span_31](end_span)[span_32](start_span)[span_32](end_span)[span_33](start_span)[span_33](end_span)[span_34](start_span)[span_34](end_span)، مع دعم العمل دون إنترنت (Offline-First)، ومزامنة سحابية عبر Supabase[span_35](start_span)[span_35](end_span)[span_36](start_span)[span_36](end_span)، ودردشة مباشرة (نص، صوت، وموقع GPS)[span_37](start_span)[span_37](end_span).

## أبرز المميزات
- **واجهة ثنائية اللغة (العربية والفرنسية)** مع إمكانية التبديل السريع من شاشة الدخول أو الإعدادات[span_38](start_span)[span_38](end_span)[span_39](start_span)[span_39](end_span)[span_40](start_span)[span_40](end_span).
- **حسابات مخصصة للحرفيين والزبائن** مع دعم البريد الإلكتروني ورموز OTP، وتحديد الحرفة (مثل السباكة والترصيص) والبلدية[span_41](start_span)[span_41](end_span)[span_42](start_span)[span_42](end_span)[span_43](start_span)[span_43](end_span)[span_44](start_span)[span_44](end_span).
- **تصفية دقيقة وسريعة** بين *أعمال الحرفيين* و*طلبات الزبائن* عبر **45 بلدية** و**32 حرفة** في ولاية البويرة[span_45](start_span)[span_45](end_span)[span_46](start_span)[span_46](end_span)[span_47](start_span)[span_47](end_span)[span_48](start_span)[span_48](end_span).
- **نشر منظم مع تحقق من المحتوى** يشمل العنوان، الوصف، السعر الاختياري، حفظ واسترجاع المسودات، روابط التواصل الاختيارية، وإلزامية إرفاق صورة أو فيديو حقيقي مع تعهد بعدم التوليد بالذكاء الاصطناعي[span_49](start_span)[span_49](end_span).
- **إدارة الحساب والمزامنة** تتضمن حالة المزامنة السحابية، تصدير واستيراد نسخة احتياطية محلية بصيغة **JSON**، الوضع الليلي، وقائمة المحظورين[span_50](start_span)[span_50](end_span).

## لقطات من التطبيق
| الدخول (عربي / فرنسي) | التسجيل (زبون / حرفي) | الرئيسية والفلترة |
| :---: | :---: | :---: |
| ![دخول عربي](docs/screenshots/01-login-ar.png)[span_51](start_span)[span_51](end_span) | ![حساب زبون](docs/screenshots/03-signup-client.png)[span_52](start_span)[span_52](end_span) | ![الرئيسية](docs/screenshots/05-home.png)[span_53](start_span)[span_53](end_span) |
| ![دخول فرنسي](docs/screenshots/02-login-fr.png)[span_54](start_span)[span_54](end_span) | ![حساب حرفي](docs/screenshots/04-signup-craftsman.png)[span_55](start_span)[span_55](end_span) | ![32 حرفة](docs/screenshots/06-filter-crafts.png)[span_56](start_span)[span_56](end_span) |

| البلديات والنشر | الرسائل والحساب | النسخ والوضع الليلي |
| :---: | :---: | :---: |
| ![45 بلدية](docs/screenshots/07-filter-municipalities.png)[span_57](start_span)[span_57](end_span) | ![الرسائل](docs/screenshots/09-messages.png)[span_58](start_span)[span_58](end_span) | ![حسابي](docs/screenshots/10-account.png)[span_59](start_span)[span_59](end_span) |
| ![النشر](docs/screenshots/08-publish.png)[span_60](start_span)[span_60](end_span) | — | — |

## التحميل والتثبيت (حرفة البويرة)
1. انتقل إلى صفحة **Releases** في مستودع `hirfa-bouira` على GitHub[span_61](start_span)[span_61](end_span).
2. حمّل ملف APK الخاص بالإصدار النهائي (مثل `hirfa-bouira-v1.0.0.apk` أو `app-release.apk`).
3. فعّل خيار التثبيت من مصدر موثوق/المتصفح على هاتفك إذا طُلب ذلك، ثم ثبّت التطبيق.
4. عند الفتح لأول مرة، راجع حالة المزامنة وتأكد من وجود اتصال بالإنترنت لاختبار المزامنة السحابية والدردشة[span_62](start_span)[span_62](end_span)[span_63](start_span)[span_63](end_span).

## إعداد سيرفر Supabase
1. افتح **Supabase ← SQL Editor** وشغّل ملف `supabase/migrations/hirfa_bouira.sql`[span_64](start_span)[span_64](end_span).
2. طبّق صلاحيات `GRANT` للدورين `anon` و`authenticated` على مخطط `public` (الجداول، التسلسلات، الدوال) ثم نفّذ `NOTIFY pgrst, 'reload schema';`.
3. من **Authentication ← Providers ← Email** فعّل البريد الإلكتروني (ويمكن تعطيل تأكيد البريد للاختبار السريع)[span_65](start_span)[span_65](end_span).

## البناء عبر Android Studio وGitHub Actions
- افتح المشروع في **Android Studio** (JDK 17)، واضبط مفاتيح Supabase في `local.properties`، ثم نفّذ **Sync** و**Build**[span_66](start_span)[span_66](end_span).
- يتضمن المستودع ملف `.github/workflows/main.yml` لبناء الإصدارات تلقائياً عند الدفع أو إنشاء وسم إصدار[span_67](start_span)[span_67](end_span).
