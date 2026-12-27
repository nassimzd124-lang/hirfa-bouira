package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.data.remote.ApiResult
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class MainTab { HOME, EXPLORE, CREATE, MESSAGES, PROFILE }

class HirfaViewModel(application: Application) : AndroidViewModel(application) {
    val repo = HirfaRepository(application)

    private val _language = MutableStateFlow(repo.prefs.language)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _darkMode = MutableStateFlow(repo.prefs.darkMode)
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    private val _activeTab = MutableStateFlow(MainTab.HOME)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    /** null = ALL 45 Bouira municipalities (NEVER hard-locked to El Asnam). */
    private val _selectedCommune = MutableStateFlow<String?>(repo.prefs.selectedCommuneFilter)
    val selectedCommune: StateFlow<String?> = _selectedCommune.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _exploreQuery = MutableStateFlow("")
    val exploreQuery: StateFlow<String> = _exploreQuery.asStateFlow()

    private val _feedType = MutableStateFlow(ListingType.SHOWCASE)
    val feedType: StateFlow<ListingType> = _feedType.asStateFlow()

    // Secondary navigation overlays (paired with BackHandler)
    private val _selectedArtisanId = MutableStateFlow<String?>(null)
    val selectedArtisanId: StateFlow<String?> = _selectedArtisanId.asStateFlow()

    private val _activeThread = MutableStateFlow<ChatThread?>(null)
    val activeThread: StateFlow<ChatThread?> = _activeThread.asStateFlow()

    private val _commentsListingId = MutableStateFlow<String?>(null)
    val commentsListingId: StateFlow<String?> = _commentsListingId.asStateFlow()

    private val _editingListing = MutableStateFlow<Listing?>(null)
    val editingListing: StateFlow<Listing?> = _editingListing.asStateFlow()

    // Auth UI feedback
    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()
    private val _authError = MutableStateFlow("")
    val authError: StateFlow<String> = _authError.asStateFlow()
    private val _authMessage = MutableStateFlow("")
    val authMessage: StateFlow<String> = _authMessage.asStateFlow()
    private val _otpSent = MutableStateFlow(false)
    val otpSent: StateFlow<Boolean> = _otpSent.asStateFlow()
    private val _showResendConfirmation = MutableStateFlow(false)
    val showResendConfirmation: StateFlow<Boolean> = _showResendConfirmation.asStateFlow()

    // Snackbar / toast messages
    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _avatarChecking = MutableStateFlow(false)
    val avatarChecking: StateFlow<Boolean> = _avatarChecking.asStateFlow()

    val session: StateFlow<AuthSession?> = repo.session
    val syncSummary: StateFlow<SyncSummary> = repo.syncSummary

    val myProfile: StateFlow<UserProfile?> = repo.observeMyProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allListings: StateFlow<List<Listing>> = repo.listings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allArtisans: StateFlow<List<UserProfile>> = repo.artisans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val threads: StateFlow<List<ChatThread>> = repo.threads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedUsers: StateFlow<List<BlockedUser>> = repo.blocks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredFeedListings: StateFlow<List<Listing>> = combine(
        allListings, _feedType, _selectedCommune, _selectedCategory, blockedUsers
    ) { items, type, commune, cat, blocks ->
        val blockedSet = blocks.map { it.blockedId }.toSet()
        items.filter { item ->
            item.type == type &&
                item.authorId !in blockedSet &&
                (commune.isNullOrBlank() || BouiraData.normalize(item.commune) == BouiraData.normalize(commune)) &&
                (cat.isNullOrBlank() || item.category == cat)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredArtisans: StateFlow<List<UserProfile>> = combine(
        allArtisans, _selectedCommune, _selectedCategory, _exploreQuery, blockedUsers
    ) { list, commune, cat, q, blocks ->
        val blockedSet = blocks.map { it.blockedId }.toSet()
        val normQ = BouiraData.normalize(q)
        list.filter { p ->
            p.id !in blockedSet &&
                (commune.isNullOrBlank() || BouiraData.normalize(p.commune) == BouiraData.normalize(commune)) &&
                (cat.isNullOrBlank() || p.craft == cat) &&
                (normQ.isEmpty() ||
                    BouiraData.normalize(p.fullName).contains(normQ) ||
                    BouiraData.normalize(p.commune).contains(normQ) ||
                    BouiraData.normalize(BouiraData.findCategoryDisplay(p.craft, AppLanguage.AR)).contains(normQ) ||
                    BouiraData.normalize(BouiraData.findCategoryDisplay(p.craft, AppLanguage.FR)).contains(normQ))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repo.flushPendingQueueAndSync()
        }
    }

    fun clearToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }

    fun toggleLanguage() {
        val next = if (_language.value == AppLanguage.AR) AppLanguage.FR else AppLanguage.AR
        _language.value = next
        repo.prefs.language = next
    }

    fun setDarkMode(enabled: Boolean) {
        _darkMode.value = enabled
        repo.prefs.darkMode = enabled
    }

    fun selectTab(tab: MainTab) {
        _activeTab.value = tab
    }

    fun selectCommune(communeArOrNull: String?) {
        _selectedCommune.value = communeArOrNull?.takeIf { it.isNotBlank() }
        repo.prefs.selectedCommuneFilter = _selectedCommune.value
    }

    fun selectCategory(categoryIdOrNull: String?) {
        _selectedCategory.value = categoryIdOrNull?.takeIf { it.isNotBlank() }
    }

    fun updateExploreQuery(q: String) {
        _exploreQuery.value = q
    }

    fun setFeedType(type: ListingType) {
        _feedType.value = type
    }

    fun syncNow() {
        viewModelScope.launch {
            repo.flushPendingQueueAndSync()
            val err = syncSummary.value.lastError
            if (err.isNotBlank()) {
                showToast(err)
            } else {
                showToast(if (_language.value == AppLanguage.FR) "Synchronisation terminée" else "تمت المزامنة بنجاح")
            }
        }
    }

    fun retryFailedSync() {
        viewModelScope.launch {
            repo.retryFailedQueue()
            showToast(if (_language.value == AppLanguage.FR) "Nouvelle tentative lancée" else "تمت إعادة محاولة إرسال العناصر المتوقفة")
        }
    }

    fun setPresence(online: Boolean) {
        viewModelScope.launch { repo.setPresence(online) }
    }

    // ---------- Auth Actions ----------

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            _authError.value = if (_language.value == AppLanguage.FR) "E-mail et mot de passe (6+ car.) requis." else "أدخل بريداً إلكترونياً وكلمة مرور (6 أحرف على الأقل)."
            return
        }
        viewModelScope.launch {
            _authLoading.value = true; _authError.value = ""; _authMessage.value = ""; _showResendConfirmation.value = false
            when (val res = repo.signInWithEmail(email, password)) {
                is ApiResult.Success -> _authMessage.value = ""
                is ApiResult.Error -> {
                    _authError.value = res.message
                    if (res.message.contains("غير مؤكد") || res.message.lowercase().contains("not confirmed")) {
                        _showResendConfirmation.value = true
                    }
                }
            }
            _authLoading.value = false
        }
    }

    fun signUp(email: String, password: String, fullName: String, role: UserRole, commune: String, craft: String, phone: String) {
        if (fullName.trim().length < 2 || email.isBlank() || password.length < 6) {
            _authError.value = if (_language.value == AppLanguage.FR) "Complétez nom, e-mail et mot de passe (6+ car.)." else "أكمل الاسم والبريد وكلمة المرور (6 أحرف على الأقل)."
            return
        }
        viewModelScope.launch {
            _authLoading.value = true; _authError.value = ""; _authMessage.value = ""
            when (val res = repo.signUpWithEmail(email, password, fullName, role, commune, craft, phone)) {
                is ApiResult.Success -> {
                    if (res.data == null) {
                        _showResendConfirmation.value = true
                        _authMessage.value = if (_language.value == AppLanguage.FR) {
                            "Compte créé ! Vérifiez votre boîte e-mail pour confirmer avant de vous connecter."
                        } else {
                            "تم إنشاء الحساب! افحص بريدك الإلكتروني (Gmail) لتأكيد الحساب ثم سجّل الدخول."
                        }
                    }
                }
                is ApiResult.Error -> _authError.value = res.message
            }
            _authLoading.value = false
        }
    }

    fun resendConfirmation(email: String) {
        if (email.isBlank()) {
            _authError.value = if (_language.value == AppLanguage.FR) "Entrez votre adresse e-mail." else "أدخل بريدك الإلكتروني أولاً."
            return
        }
        viewModelScope.launch {
            _authLoading.value = true; _authError.value = ""; _authMessage.value = ""
            when (val res = repo.resendConfirmationEmail(email)) {
                is ApiResult.Success -> {
                    _authMessage.value = if (_language.value == AppLanguage.FR) {
                        "Lien de confirmation renvoyé à votre boîte e-mail."
                    } else {
                        "تمت إعادة إرسال رابط التأكيد إلى بريدك الإلكتروني."
                    }
                }
                is ApiResult.Error -> _authError.value = res.message
            }
            _authLoading.value = false
        }
    }

    fun resetOtpFlow() {
        _otpSent.value = false
        clearAuthFeedback()
    }

    fun sendOtp(email: String) {
        if (email.isBlank()) {
            _authError.value = if (_language.value == AppLanguage.FR) "Entrez votre adresse e-mail." else "أدخل بريدك الإلكتروني أولاً."
            return
        }
        viewModelScope.launch {
            _authLoading.value = true; _authError.value = ""; _authMessage.value = ""
            when (val res = repo.sendEmailOtp(email)) {
                is ApiResult.Success -> {
                    _otpSent.value = true
                    _authMessage.value = if (_language.value == AppLanguage.FR) "Code OTP envoyé à votre e-mail." else "تم إرسال رمز التحقق OTP إلى بريدك الإلكتروني."
                }
                is ApiResult.Error -> _authError.value = res.message
            }
            _authLoading.value = false
        }
    }

    fun verifyOtp(email: String, code: String) {
        if (email.isBlank() || code.trim().length < 4) {
            _authError.value = if (_language.value == AppLanguage.FR) "Entrez le code reçu par e-mail." else "أدخل رمز التحقق المرسل لبريدك."
            return
        }
        viewModelScope.launch {
            _authLoading.value = true; _authError.value = ""
            when (val res = repo.verifyEmailOtp(email, code)) {
                is ApiResult.Success -> _otpSent.value = false
                is ApiResult.Error -> _authError.value = res.message
            }
            _authLoading.value = false
        }
    }

    fun browseOffline() {
        viewModelScope.launch { repo.enterOfflineGuestMode() }
    }

    fun signOut() {
        viewModelScope.launch {
            _activeThread.value = null
            _selectedArtisanId.value = null
            _commentsListingId.value = null
            repo.signOut()
        }
    }

    fun clearAuthFeedback() {
        _authError.value = ""
        _authMessage.value = ""
        _showResendConfirmation.value = false
    }

    // ---------- Secondary Navigation ----------

    fun openArtisan(id: String) {
        _selectedArtisanId.value = id
        viewModelScope.launch { repo.refreshReviews(id) }
    }

    fun closeArtisan() { _selectedArtisanId.value = null }

    fun openComments(listingId: String) {
        _commentsListingId.value = listingId
        viewModelScope.launch { repo.refreshComments(listingId) }
    }

    fun closeComments() { _commentsListingId.value = null }

    fun openEditListing(listing: Listing) {
        _editingListing.value = listing
    }

    fun closeEditListing() { _editingListing.value = null }

    fun openChatWith(otherId: String, name: String, commune: String, phone: String) {
        val myId = session.value?.userId ?: return
        if (otherId == myId) return
        viewModelScope.launch {
            val thread = repo.openOrCreateThread(otherId, name, commune, phone)
            if (thread != null) {
                _activeThread.value = thread
                repo.refreshMessages(thread.id)
            }
        }
    }

    fun openThread(thread: ChatThread) {
        _activeThread.value = thread
        viewModelScope.launch { repo.refreshMessages(thread.id) }
    }

    fun closeThread() { _activeThread.value = null }

    fun refreshActiveChat(thread: ChatThread) {
        viewModelScope.launch {
            repo.refreshActiveChat(thread.id, thread.otherUserId)
        }
    }

    fun refreshThreads() {
        viewModelScope.launch {
            repo.refreshThreadsOnly()
        }
    }

    // ---------- Listings & Comments ----------

    fun publishListing(
        existingId: String? = null,
        type: ListingType,
        title: String,
        description: String,
        category: String,
        commune: String,
        priceLabel: String,
        fbRaw: String,
        igRaw: String,
        mediaUri: Uri?,
        mediaType: MediaType,
        existingMediaUrl: String = "",
        existingMediaLocalPath: String = "",
        pledgedReal: Boolean,
        onResult: (Boolean) -> Unit
    ) {
        val s = session.value
        val me = myProfile.value
        if (s == null || s.isOfflineGuest) {
            showToast(if (_language.value == AppLanguage.FR) "Connectez-vous pour publier." else "سجّل الدخول أولاً للنشر.")
            onResult(false)
            return
        }
        if (me?.banStatus == BanStatus.TEMP_BANNED || me?.banStatus == BanStatus.PERM_BANNED) {
            showToast(if (_language.value == AppLanguage.FR) "Votre compte est actuellement restreint." else "حسابك مقيّد حالياً ولا يمكنك النشر.")
            onResult(false)
            return
        }
        if (type == ListingType.SHOWCASE && !pledgedReal) {
            showToast(HirfaStrings(_language.value).realMediaRequiredError)
            onResult(false)
            return
        }
        val fb = MediaAndIntents.normalizeFacebookUrl(fbRaw)
        val ig = MediaAndIntents.normalizeInstagramUrl(igRaw)

        viewModelScope.launch {
            val listing = Listing(
                id = existingId ?: UUID.randomUUID().toString(),
                authorId = s.userId,
                authorName = me?.fullName.orEmpty().ifBlank { s.email.substringBefore("@") },
                authorAvatarUrl = me?.avatarUrl.orEmpty(),
                authorCommune = me?.commune.orEmpty().ifBlank { commune },
                authorCraft = me?.craft.orEmpty().ifBlank { category },
                authorPhone = me?.phone.orEmpty(),
                authorFacebook = fb.ifBlank { me?.facebookUrl.orEmpty() },
                authorInstagram = ig.ifBlank { me?.instagramUrl.orEmpty() },
                authorIsOnline = true,
                authorLivenessVerified = me?.livenessVerified ?: false,
                authorRatingAvg = me?.ratingAvg ?: 0.0,
                type = type,
                title = title.trim(),
                description = description.trim(),
                category = category,
                commune = commune,
                priceLabel = priceLabel.trim(),
                mediaLocalPath = existingMediaLocalPath,
                mediaUrl = existingMediaUrl,
                mediaType = mediaType,
                isRealMediaPledged = pledgedReal,
                facebookUrl = fb,
                instagramUrl = ig
            )
            when (val res = repo.saveListing(listing, mediaUri)) {
                is ApiResult.Success -> {
                    if (existingId == null) repo.clearDraft()
                    showToast(
                        if (_language.value == AppLanguage.FR) "Publication enregistrée !" else "تم حفظ ونشر الإعلان بنجاح!"
                    )
                    _activeTab.value = MainTab.HOME
                    _feedType.value = type
                    onResult(true)
                }
                is ApiResult.Error -> {
                    showToast(res.message)
                    onResult(false)
                }
            }
        }
    }

    fun deleteListing(id: String) {
        viewModelScope.launch {
            repo.deleteListing(id)
            showToast(if (_language.value == AppLanguage.FR) "Publication supprimée" else "تم حذف المنشور")
        }
    }

    fun toggleLike(listing: Listing) {
        viewModelScope.launch { repo.toggleLike(listing) }
    }

    fun addComment(listingId: String, body: String, replyTo: CommentItem?) {
        if (body.isBlank()) return
        viewModelScope.launch { repo.addComment(listingId, body, replyTo) }
    }

    fun deleteComment(id: String) {
        viewModelScope.launch { repo.deleteComment(id) }
    }

    // ---------- Profile, Avatar Anti-AI Gate & Liveness ----------

    fun updateMyProfile(fullName: String, phone: String, role: UserRole, commune: String, craft: String, bio: String, fbRaw: String, igRaw: String, defenseStatement: String? = null) {
        val current = myProfile.value ?: return
        viewModelScope.launch {
            repo.upsertProfile(
                current.copy(
                    fullName = fullName.trim().ifBlank { current.fullName },
                    phone = phone.trim(),
                    role = role,
                    commune = commune,
                    craft = craft,
                    bio = bio.trim(),
                    facebookUrl = MediaAndIntents.normalizeFacebookUrl(fbRaw),
                    instagramUrl = MediaAndIntents.normalizeInstagramUrl(igRaw),
                    defenseStatement = defenseStatement ?: current.defenseStatement
                )
            )
            showToast(if (_language.value == AppLanguage.FR) "Profil mis à jour" else "تم تحديث بيانات الحساب")
        }
    }

    fun uploadAvatar(uri: Uri, isFreshCamera: Boolean) {
        viewModelScope.launch {
            _avatarChecking.value = true
            val res = repo.uploadVerifiedAvatar(uri, isFreshCamera)
            _avatarChecking.value = false
            res.onSuccess { check ->
                showToast(check.note(_language.value))
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "تعذر رفع صورة الملف الشخصي")
            }
        }
    }

    fun submitLivenessSelfie(uri: Uri) {
        viewModelScope.launch {
            _avatarChecking.value = true
            val res = repo.markLivenessVerified(uri)
            _avatarChecking.value = false
            res.onSuccess { ok ->
                showToast(
                    if (ok) {
                        if (_language.value == AppLanguage.FR) "Badge selfie en direct activé !" else "تم توثيق حسابك بنجاح عبر السلفي المباشر!"
                    } else {
                        if (_language.value == AppLanguage.FR) "Selfie refusé (suspecté IA)." else "تعذر قبول الصورة؛ يرجى التقاط سلفي طبيعي بالكاميرا."
                    }
                )
            }.onFailure { showToast(it.localizedMessage ?: "حدث خطأ") }
        }
    }

    // ---------- Reviews, Chat & Blocks ----------

    fun submitReview(artisanId: String, rating: Int, reason: String, comment: String) {
        viewModelScope.launch {
            repo.submitReview(artisanId, rating, reason, comment)
            showToast(if (_language.value == AppLanguage.FR) "Merci pour votre avis !" else "تم إرسال تقييمك بنجاح")
        }
    }

    fun replyToReview(reviewId: String, artisanId: String, reply: String) {
        viewModelScope.launch {
            repo.replyToReview(reviewId, reply)
            repo.refreshReviews(artisanId)
            showToast(if (_language.value == AppLanguage.FR) "Réponse enregistrée" else "تم حفظ ردك")
        }
    }

    fun sendTextMessage(thread: ChatThread, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repo.sendMessage(thread.id, thread.otherUserId, MessageType.TEXT, text = text)
        }
    }

    fun sendVoiceMessage(thread: ChatThread, audioFile: File, durationMs: Int) {
        viewModelScope.launch {
            repo.sendMessage(thread.id, thread.otherUserId, MessageType.VOICE, audioFile = audioFile, audioDurationMs = durationMs)
        }
    }

    fun sendLocationMessage(thread: ChatThread, lat: Double, lng: Double, label: String) {
        viewModelScope.launch {
            repo.sendMessage(thread.id, thread.otherUserId, MessageType.LOCATION, lat = lat, lng = lng, locationLabel = label)
        }
    }

    fun deleteMessageForMe(id: String) {
        viewModelScope.launch { repo.deleteMessageForMe(id) }
    }

    fun deleteMessageForEveryone(id: String) {
        viewModelScope.launch { repo.deleteMessageForEveryone(id) }
    }

    fun blockUser(id: String, name: String, commune: String) {
        viewModelScope.launch {
            repo.blockUser(id, name, commune)
            showToast(if (_language.value == AppLanguage.FR) "Utilisateur bloqué" else "تم حظر المستخدم بنجاح")
        }
    }

    fun unblockUser(id: String) {
        viewModelScope.launch {
            repo.unblockUser(id)
            showToast(if (_language.value == AppLanguage.FR) "Utilisateur débloqué" else "تم إلغاء الحظر")
        }
    }

    fun saveDraft(draft: PostDraft) {
        viewModelScope.launch {
            repo.saveDraft(draft)
            showToast(if (_language.value == AppLanguage.FR) "Brouillon enregistré" else "تم حفظ المسودة محلياً")
        }
    }

    suspend fun loadDraft(): PostDraft? = repo.loadDraft()
    suspend fun exportBackupJson(): String = repo.exportBackupJson()

    fun importBackupJson(raw: String) {
        viewModelScope.launch {
            val res = repo.importBackupJson(raw)
            res.onSuccess { s ->
                _language.value = repo.prefs.language
                _darkMode.value = repo.prefs.darkMode
                _selectedCommune.value = repo.prefs.selectedCommuneFilter
                showToast(
                    if (_language.value == AppLanguage.FR) {
                        "Restauré : ${s.restoredDrafts} brouillons, ${s.restoredListings} annonces."
                    } else {
                        "تمت الاستعادة بنجاح: ${s.restoredDrafts} مسودة، ${s.restoredListings} منشور."
                    }
                )
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "ملف النسخ الاحتياطي غير صالح")
            }
        }
    }
}
