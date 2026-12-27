package com.example.data

enum class AppLanguage(val code: String) {
    AR("ar"),
    FR("fr");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            if (code == "fr") FR else AR
    }
}

class HirfaStrings(val lang: AppLanguage) {
    private fun t(ar: String, fr: String): String = if (lang == AppLanguage.FR) fr else ar

    val appName get() = t("حِرفة البويرة", "Hirfa Bouira")
    val appTagline get() = t("سوق الحرفيين والخدمات — كل بلديات البويرة (45 بلدية)", "Artisans & services — 45 communes de Bouira")
    val freeForeverBadge get() = t("حساب مجاني مدى الحياة • ولاية البويرة", "Compte gratuit à vie • Wilaya de Bouira")
    val freeForeverDesc get() = t("التطبيق مجاني 100% دائماً لجميع الحرفيين والزبائن عبر الولاية دون أي رسوم أو اشتراكات.", "100% gratuit pour tous les artisans et clients de la wilaya, sans frais ni abonnement.")

    // Bottom navigation
    val navHome get() = t("الرئيسية", "Accueil")
    val navExplore get() = t("اكتشف", "Explorer")
    val navCreate get() = t("نشر", "Publier")
    val navMessages get() = t("الرسائل", "Messages")
    val navProfile get() = t("حسابي", "Profil")

    // Feed tabs
    val tabShowcases get() = t("أعمال الحرفيين", "Réalisations")
    val tabRequests get() = t("طلبات الزبائن", "Demandes")

    // Communes
    val allCommunes get() = t("كل بلديات البويرة", "Toutes les communes")
    val chooseCommuneTitle get() = t("اختر البلدية (ولاية البويرة)", "Choisir la commune (Bouira)")
    val chooseCommuneSubtitle get() = t("45 بلدية في ولاية البويرة — عرض الكل افتراضياً", "45 communes de la wilaya de Bouira — toutes affichées par défaut")
    val searchCommunePlaceholder get() = t("ابحث باسم البلدية...", "Rechercher une commune...")
    val noCommuneMatch get() = t("لم يتم العثور على بلدية مطابقة", "Aucune commune trouvée")
    val bouiraProvince get() = t("ولاية البويرة", "Wilaya de Bouira")
    val allCategories get() = t("كل الحرف", "Tous les métiers")

    // Sync states
    val syncSynced get() = t("متزامن", "Synchronisé")
    val syncPending get() = t("بانتظار الإرسال", "En attente")
    val syncFailed get() = t("فشلت المزامنة", "Échec sync")
    val syncOffline get() = t("وضع دون إنترنت", "Hors ligne")
    val syncNow get() = t("مزامنة الآن", "Synchroniser")
    val retryFailed get() = t("إعادة المحاولة", "Réessayer")
    val syncStatusTitle get() = t("حالة المزامنة السحابية", "État de synchronisation")

    // Auth
    val authWelcomeTitle get() = t("مرحباً بك في حِرفة البويرة", "Bienvenue sur Hirfa Bouira")
    val authWelcomeSub get() = t("تواصل مباشرة مع أفضل الحرفيين والزبائن عبر جميع بلديات البويرة الـ 45.", "Connectez-vous directement aux artisans et clients des 45 communes de Bouira.")
    val authTabLogin get() = t("تسجيل الدخول", "Connexion")
    val authTabRegister get() = t("حساب جديد", "Inscription")
    val authTabOtp get() = t("رمز البريد OTP", "Code OTP email")
    val emailLabel get() = t("البريد الإلكتروني (يدعم Gmail)", "Adresse e-mail (Gmail inclus)")
    val passwordLabel get() = t("كلمة المرور", "Mot de passe")
    val fullNameLabel get() = t("الاسم الكامل", "Nom complet")
    val phoneLabel get() = t("رقم الهاتف (+213)", "Téléphone (+213)")
    val otpCodeLabel get() = t("رمز التحقق (6 أرقام)", "Code OTP (6 chiffres)")
    val roleCustomer get() = t("زبون", "Client")
    val roleArtisan get() = t("حرفي", "Artisan")
    val signInBtn get() = t("دخول", "Se connecter")
    val registerBtn get() = t("إنشاء الحساب", "Créer un compte")
    val sendOtpBtn get() = t("إرسال رمز OTP للبريد", "Envoyer le code OTP")
    val verifyOtpBtn get() = t("تأكيد الرمز والدخول", "Vérifier et entrer")
    val resendConfirmBtn get() = t("إعادة إرسال رابط تأكيد البريد", "Renvoyer le lien de confirmation")
    val resendOtpBtn get() = t("إعادة إرسال الرمز", "Renvoyer le code")
    val changeEmailBtn get() = t("تغيير البريد", "Changer l'e-mail")
    val signOutBtn get() = t("تسجيل الخروج", "Déconnexion")
    val continueOfflineBtn get() = t("تصفح مؤقتاً دون إنترنت", "Parcourir hors ligne")

    // Actions
    val call get() = t("اتصال", "Appeler")
    val chat get() = t("دردشة", "Discuter")
    val like get() = t("إعجاب", "J'aime")
    val comments get() = t("التعليقات", "Commentaires")
    val reply get() = t("رد", "Répondre")
    val edit get() = t("تعديل", "Modifier")
    val delete get() = t("حذف", "Supprimer")
    val save get() = t("حفظ", "Enregistrer")
    val cancel get() = t("إلغاء", "Annuler")
    val close get() = t("إغلاق", "Fermer")
    val confirm get() = t("تأكيد", "Confirmer")
    val send get() = t("إرسال", "Envoyer")
    val publish get() = t("نشر الآن", "Publier")
    val retry get() = t("إعادة", "Réessayer")

    // Presence
    val onlineNow get() = t("نشط الآن", "En ligne")
    val offlineNow get() = t("غير نشط", "Hors ligne")

    // Post creation & real media
    val createPostTitle get() = t("نشر عمل أو طلب خدمة", "Publier un travail ou une demande")
    val postTitleLabel get() = t("عنوان المنشور", "Titre")
    val postDescLabel get() = t("وصف الخدمة أو الطلب", "Description détaillée")
    val postPriceLabel get() = t("السعر أو الميزانية (دج - اختياري)", "Prix / Budget (DA - optionnel)")
    val pickPhoto get() = t("صورة من المعرض", "Photo galerie")
    val capturePhoto get() = t("تصوير بالكاميرا", "Prendre une photo")
    val pickVideo get() = t("فيديو قصير", "Vidéo courte")
    val realMediaPledge get() = t("أتعهد أن هذه الصورة/الفيديو حقيقية من هاتفي وليست مولّدة بالذكاء الاصطناعي.", "Je certifie que cette photo/vidéo est réelle (prise par téléphone) et non générée par IA.")
    val realMediaBadge get() = t("صورة حقيقية موثقة", "Photo réelle vérifiée")
    val needsReviewBadge get() = t("قيد المراجعة البصرية", "Vérification visuelle")
    val rejectedAiBadge get() = t("مرفوضة: مشتبه بأنها AI", "Refusée : suspectée IA")
    val realMediaRequiredError get() = t("لنشر عمل حرفي يجب إرفاق صورة أو فيديو حقيقي والتعهد بذلك.", "Une vraie photo/vidéo et la certification sont obligatoires pour une réalisation.")
    val fbLinkLabel get() = t("رابط فيسبوك أو @username (اختياري)", "Lien Facebook ou @username (optionnel)")
    val igLinkLabel get() = t("رابط إنستغرام أو @username (اختياري)", "Lien Instagram ou @username (optionnel)")
    val openFacebook get() = t("فيسبوك", "Facebook")
    val openInstagram get() = t("إنستغرام", "Instagram")
    val saveDraft get() = t("حفظ مسودة", "Enregistrer brouillon")
    val loadDraft get() = t("استرجاع المسودة", "Charger brouillon")

    // Profile photo & anti-AI gate
    val changeAvatar get() = t("تحديث صورة الملف الشخصي", "Changer la photo de profil")
    val livenessBadge get() = t("حرفي موثق بالسلفي المباشر", "Artisan vérifié (selfie en direct)")
    val verifySelfieBtn get() = t("التحقق بالسلفي المباشر (كاميرا)", "Vérification selfie en direct")
    val avatarChecking get() = t("جاري فحص الصورة محلياً وخادمياً...", "Analyse anti-IA de la photo...")
    val backupSectionTitle get() = t("النسخ الاحتياطي المحلي (JSON)", "Sauvegarde locale (JSON)")
    val backupDesc get() = t("حفظ أو استعادة الإعدادات، المسودات، المنشورات المخزّنة وحالة المزامنة فقط (دون كلمات مرور أو مفاتيح سرية).", "Exporte/importe uniquement préférences, brouillons, cache et file de sync (sans tokens ni mots de passe).")
    val exportBackup get() = t("تصدير JSON", "Exporter JSON")
    val importBackup get() = t("استيراد JSON", "Importer JSON")

    // Chat
    val searchArtisansPlaceholder get() = t("ابحث عن حرفي أو مهنة...", "Rechercher un artisan ou métier...")
    val typeMessagePlaceholder get() = t("اكتب رسالة...", "Écrire un message...")
    val deleteForMe get() = t("حذف لدي فقط", "Supprimer pour moi")
    val deleteForEveryone get() = t("حذف لدى الجميع", "Supprimer pour tous")
    val deletedMessageText get() = t("تم حذف هذه الرسالة", "Ce message a été supprimé")
    val sendLocation get() = t("الموقع الحالي", "Ma position")
    val openInMaps get() = t("فتح في خرائط جوجل", "Ouvrir dans Google Maps")
    val recordingVoice get() = t("جاري التسجيل الصوتي...", "Enregistrement vocal...")
    val volumeMutedWarning get() = t("صوت الوسائط مكتوم في هاتفك، ارفع الصوت للاستماع.", "Le volume média est coupé, augmentez-le pour écouter.")
    val blockUser get() = t("حظر المستخدم", "Bloquer l'utilisateur")
    val unblockUser get() = t("إلغاء الحظر", "Débloquer")
    val blockedUsersTitle get() = t("المستخدمون المحظورون", "Utilisateurs bloqués")
    val blockedChatBanner get() = t("تم حظر التواصل بين هذا الحسابين.", "La communication entre ces deux comptes est bloquée.")

    // Reviews & fair auto-ban
    val reviewsTitle get() = t("تقييمات الزبائن", "Avis des clients")
    val addReviewBtn get() = t("إضافة تقييم", "Laisser un avis")
    val reviewReasonLabel get() = t("اختر معيار التقييم (مطلوب للتقييم المنخفض)", "Choisir le motif (requis pour 1-2 étoiles)")
    val reviewCommentLabel get() = t("اكتب توضيحك (إلزامي لـ 1-2 نجوم)", "Expliquez votre avis (requis pour 1-2 étoiles)")
    val defenseWindowTitle get() = t("مهلة دفاع خاصة (48 ساعة)", "Délai de défense privé (48h)")
    val defenseWindowDesc get() = t("لديك 3 تقييمات منخفضة من حسابات مستقلة. هذا التنبيه خاص بك فقط؛ يمكنك الرد على كل تقييم ونشر بيان دفاع للزبائن.", "Vous avez 3 avis négatifs indépendants. Cet avertissement est privé : répondez aux avis et publiez votre droit de réponse.")
    val defenseStatementLabel get() = t("بيان الدفاع للزبائن", "Votre droit de réponse public")
    val tempBannedMsg get() = t("تم تقييد هذا الحساب تلقائياً لمدة 30 يوماً بناءً على تقييمات أخلاقية متكررة.", "Compte restreint automatiquement pour 30 jours suite aux signalements éthiques répétés.")
    val permBannedMsg get() = t("تم حظر هذا الحساب دائماً تلقائياً بناءً على تقييمات أخلاقية متكررة.", "Compte banni définitivement automatiquement suite aux signalements répétés.")
    val myPostsTitle get() = t("منشوراتي", "Mes publications")
    val editProfileTitle get() = t("تعديل بيانات حسابي", "Modifier mon profil")
    val darkModeLabel get() = t("الوضع الليلي", "Mode sombre")
    val languageLabel get() = t("اللغة / Langue", "Langue / اللغة")
    val emptyFeedTitle get() = t("لا توجد منشورات حالياً", "Aucune publication pour le moment")
    val emptyFeedSub get() = t("كن أول من ينشر عمله الحقيقي أو طلب خدمة في ولاية البويرة.", "Soyez le premier à publier une réalisation réelle ou une demande à Bouira.")
    val emptyExploreTitle get() = t("لا يوجد حرفيون مطابقون", "Aucun artisan trouvé")
    val emptyExploreSub get() = t("جرّب تغيير البلدية إلى «كل بلديات البويرة» أو توسيع البحث.", "Essayez «Toutes les communes» ou élargissez votre recherche.")
}
