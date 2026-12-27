package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import com.example.data.local.*
import com.example.data.remote.ApiResult
import com.example.data.remote.SupabaseApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Offline-first repository combining Room local cache, incremental Supabase sync
 * using updated_at timestamps, explicit sync states (synced / pending / failed),
 * and automatic queue flushing when connectivity returns.
 */
class HirfaRepository(
    private val context: Context,
    val db: HirfaDatabase = HirfaDatabase.getInstance(context),
    val prefs: PrefsStore = PrefsStore(context),
    val api: SupabaseApi = SupabaseApi()
) {
    private val dao = db.dao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _session = MutableStateFlow(prefs.loadSession())
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    private val _isOnline = MutableStateFlow(checkNetworkOnline())
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncError = MutableStateFlow("")
    private val _lastSyncTime = MutableStateFlow(prefs.lastSyncDisplayTime)

    val syncSummary: StateFlow<SyncSummary> = combine(
        combine(_isOnline, _isSyncing, _lastSyncTime, _lastSyncError) { online, syncing, time, err ->
            arrayOf<Any>(online, syncing, time, err)
        },
        dao.observePendingCount(),
        dao.observeFailedCount()
    ) { arr, pending, failed ->
        SyncSummary(
            isOnline = arr[0] as Boolean,
            isSyncing = arr[1] as Boolean,
            pendingCount = pending,
            failedCount = failed,
            lastSyncTime = arr[2] as String,
            lastError = arr[3] as String
        )
    }.stateIn(scope, SharingStarted.Eagerly, SyncSummary())

    val listings: Flow<List<Listing>> = dao.observeActiveListings().map { list ->
        list.map { it.toDomain() }
    }

    val artisans: Flow<List<UserProfile>> = dao.observeArtisans().map { list ->
        list.map { it.toDomain() }
    }

    val threads: Flow<List<ChatThread>> = dao.observeThreads().map { list ->
        list.map { it.toDomain() }
    }

    val blocks: Flow<List<BlockedUser>> = dao.observeBlocks().map { list ->
        list.map { it.toDomain() }
    }

    fun observeMyProfile(): Flow<UserProfile?> = _session.flatMapLatest { s ->
        if (s == null) flowOf(null)
        else dao.observeProfile(s.userId).map { it?.toDomain() }
    }

    fun observeProfile(id: String): Flow<UserProfile?> = dao.observeProfile(id).map { it?.toDomain() }
    fun observeComments(listingId: String): Flow<List<CommentItem>> = dao.observeComments(listingId).map { list -> list.map { it.toDomain() } }
    fun observeReviews(artisanId: String): Flow<List<ReviewItem>> = dao.observeReviews(artisanId).map { list -> list.map { it.toDomain() } }
    fun observeMessages(threadId: String): Flow<List<ChatMessage>> = dao.observeMessages(threadId).map { list -> list.map { it.toDomain() } }

    init {
        registerConnectivityListener()
    }

    private fun checkNetworkOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerConnectivityListener() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val req = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        try {
            cm.registerNetworkCallback(req, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isOnline.value = true
                    scope.launch { flushPendingQueueAndSync() }
                }

                override fun onLost(network: Network) {
                    _isOnline.value = false
                }
            })
        } catch (_: Exception) {
        }
    }

    // ---------- AUTH ----------

    suspend fun signInWithEmail(email: String, password: String): ApiResult<AuthSession> {
        val res = api.signInWithPassword(email, password)
        if (res is ApiResult.Success) {
            prefs.saveSession(res.data)
            _session.value = res.data
            ensureLocalProfileStub(res.data)
            scope.launch {
                setPresence(true)
                flushPendingQueueAndSync(fullRefresh = true)
            }
        }
        return res
    }

    suspend fun signUpWithEmail(
        email: String,
        password: String,
        fullName: String,
        role: UserRole,
        commune: String,
        craft: String,
        phone: String
    ): ApiResult<AuthSession?> {
        val res = api.signUpWithEmail(email, password, fullName, role, commune, craft, phone)
        if (res is ApiResult.Success && res.data != null) {
            val s = res.data
            prefs.saveSession(s)
            _session.value = s
            val profile = UserProfile(
                id = s.userId,
                fullName = fullName.trim(),
                email = s.email,
                phone = phone.trim(),
                role = role,
                commune = commune,
                craft = craft,
                isOnline = true,
                syncState = SyncState.PENDING
            )
            dao.upsertProfile(profile.toEntity())
            upsertProfile(profile)
            scope.launch { flushPendingQueueAndSync(fullRefresh = true) }
        }
        return res
    }

    suspend fun sendEmailOtp(email: String): ApiResult<Unit> = api.sendEmailOtp(email)

    suspend fun verifyEmailOtp(email: String, code: String): ApiResult<AuthSession> {
        val res = api.verifyEmailOtp(email, code)
        if (res is ApiResult.Success) {
            prefs.saveSession(res.data)
            _session.value = res.data
            ensureLocalProfileStub(res.data)
            scope.launch {
                setPresence(true)
                flushPendingQueueAndSync(fullRefresh = true)
            }
        }
        return res
    }

    suspend fun resendConfirmationEmail(email: String): ApiResult<Unit> = api.resendConfirmationEmail(email)

    suspend fun enterOfflineGuestMode() {
        val guest = AuthSession(
            userId = "local_guest",
            email = "",
            accessToken = "",
            refreshToken = "",
            expiresAtEpochSec = 0L,
            isOfflineGuest = true
        )
        prefs.saveSession(guest)
        _session.value = guest
        if (dao.getProfile("local_guest") == null) {
            dao.upsertProfile(
                ProfileEntity(
                    id = "local_guest",
                    fullName = "زائر محلي",
                    email = "",
                    phone = "",
                    role = UserRole.CUSTOMER.raw,
                    commune = "البويرة",
                    craft = "",
                    bio = "",
                    avatarUrl = "",
                    avatarVerificationStatus = "none",
                    avatarVerificationNote = "",
                    livenessVerified = false,
                    facebookUrl = "",
                    instagramUrl = "",
                    isOnline = false,
                    lastSeenAt = System.currentTimeMillis(),
                    ratingAvg = 0.0,
                    ratingCount = 0,
                    badReviewCount = 0,
                    defenseDeadlineAt = null,
                    defenseStatement = "",
                    banStatus = "active",
                    banUntil = null,
                    updatedAt = SupabaseApi.nowIsoUtc(),
                    syncState = SyncState.SYNCED.raw
                )
            )
        }
        scope.launch { flushPendingQueueAndSync() }
    }

    suspend fun signOut() {
        val current = _session.value
        if (current != null && !current.isOfflineGuest && current.accessToken.isNotBlank()) {
            setPresence(false)
            runCatching { api.signOut(current.accessToken) }
        }
        prefs.saveSession(null)
        _session.value = null
        dao.clearThreads()
        dao.clearMessages()
        dao.clearBlocks()
    }

    private suspend fun ensureLocalProfileStub(s: AuthSession) {
        if (dao.getProfile(s.userId) == null) {
            dao.upsertProfile(
                UserProfile(
                    id = s.userId,
                    fullName = s.email.substringBefore("@").ifBlank { "عضو" },
                    email = s.email,
                    commune = "البويرة",
                    isOnline = true,
                    syncState = SyncState.SYNCED
                ).toEntity()
            )
        }
    }

    private suspend fun getValidToken(): String? {
        val s = _session.value ?: return null
        if (s.isOfflineGuest || s.accessToken.isBlank()) return null
        val nowSec = System.currentTimeMillis() / 1000L
        if (nowSec >= s.expiresAtEpochSec - 60 && s.refreshToken.isNotBlank()) {
            val refreshed = api.refreshSession(s.refreshToken, s.email)
            if (refreshed is ApiResult.Success) {
                prefs.saveSession(refreshed.data)
                _session.value = refreshed.data
                return refreshed.data.accessToken
            }
        }
        return s.accessToken
    }

    // ---------- PRESENCE ----------

    suspend fun setPresence(online: Boolean) {
        val s = _session.value ?: return
        if (s.isOfflineGuest) return
        val existing = dao.getProfile(s.userId)
        if (existing != null) {
            dao.upsertProfile(existing.copy(isOnline = online, lastSeenAt = System.currentTimeMillis()))
        }
        val token = getValidToken() ?: return
        api.updatePresence(s.userId, online, token)
    }

    // ---------- INCREMENTAL SYNC & QUEUE FLUSH ----------

    suspend fun retryFailedQueue() {
        dao.resetFailedToPending()
        flushPendingQueueAndSync()
    }

    suspend fun flushPendingQueueAndSync(fullRefresh: Boolean = false) {
        if (_isSyncing.value) return
        _isSyncing.value = true
        _lastSyncError.value = ""
        try {
            val token = getValidToken()
            // 1) Push pending mutations first (local pending wins conflict resolution)
            if (token != null && _isOnline.value) {
                val pending = dao.getPendingOrFailedQueue()
                for (item in pending) {
                    val errMsg = processQueueItem(item, token)
                    if (errMsg == null) {
                        dao.updateQueueItem(item.id, SyncState.SYNCED.raw, item.retryCount, "", System.currentTimeMillis())
                    } else {
                        _lastSyncError.value = errMsg
                        dao.updateQueueItem(item.id, SyncState.FAILED.raw, item.retryCount + 1, errMsg, System.currentTimeMillis())
                    }
                }
                dao.pruneSyncedQueue()
            }

            // 2) Pull incremental updates for ALL 45 Bouira municipalities
            if (_isOnline.value) {
                val profilesSince = if (fullRefresh) "" else prefs.lastProfilesSyncIso
                when (val pr = api.fetchProfiles(profilesSince, token)) {
                    is ApiResult.Success -> {
                        if (pr.data.isNotEmpty()) {
                            val merged = pr.data.mapNotNull { remote ->
                                val local = dao.getProfile(remote.id)
                                // Conflict resolution: keep local PENDING edits; else latest updated_at millis wins
                                if (local != null && local.syncState == SyncState.PENDING.raw) null
                                else if (local != null && SupabaseApi.parseIsoMillis(local.updatedAt) > SupabaseApi.parseIsoMillis(remote.updatedAt)) null
                                else remote.toEntity()
                            }
                            if (merged.isNotEmpty()) dao.upsertProfiles(merged)
                            pr.data.maxByOrNull { SupabaseApi.parseIsoMillis(it.updatedAt) }?.updatedAt?.takeIf { it.isNotBlank() }?.let {
                                prefs.lastProfilesSyncIso = it
                            }
                        }
                    }
                    is ApiResult.Error -> {
                        _lastSyncError.value = pr.message
                    }
                }

                // Always pull ALL municipalities in Bouira (commune = null)!
                val listingsSince = if (fullRefresh) "" else prefs.lastListingsSyncIso
                when (val lr = api.fetchListings(sinceIso = listingsSince, commune = null, category = null, limit = 100, offset = 0, accessToken = token)) {
                    is ApiResult.Success -> {
                        if (lr.data.isNotEmpty()) {
                            val merged = lr.data.mapNotNull { remote ->
                                val local = dao.getListing(remote.id)
                                if (local != null && local.syncState == SyncState.PENDING.raw) null
                                else if (local != null && SupabaseApi.parseIsoMillis(local.updatedAt) > SupabaseApi.parseIsoMillis(remote.updatedAt)) null
                                else remote.copy(
                                    mediaLocalPath = local?.mediaLocalPath.orEmpty(),
                                    isLikedByMe = local?.isLikedByMe ?: false
                                ).toEntity()
                            }
                            if (merged.isNotEmpty()) dao.upsertListings(merged)
                            lr.data.maxByOrNull { SupabaseApi.parseIsoMillis(it.updatedAt) }?.updatedAt?.takeIf { it.isNotBlank() }?.let {
                                prefs.lastListingsSyncIso = it
                            }
                        }
                    }
                    is ApiResult.Error -> {
                        if (_lastSyncError.value.isBlank()) _lastSyncError.value = lr.message
                    }
                }

                // Pull authenticated threads & blocks
                val s = _session.value
                if (s != null && !s.isOfflineGuest && token != null) {
                    syncBlocksAndThreads(s.userId, token)
                }

                if (_lastSyncError.value.isBlank()) {
                    val nowLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                    prefs.lastSyncDisplayTime = nowLabel
                    _lastSyncTime.value = nowLabel
                }
            }
        } finally {
            _isSyncing.value = false
        }
    }

    private suspend fun syncBlocksAndThreads(myId: String, token: String) {
        var myBlockedIds = emptySet<String>()
        var blockedMeIds = emptySet<String>()
        when (val br = api.fetchBlocks(myId, token)) {
            is ApiResult.Success -> {
                myBlockedIds = br.data.filter { it.first == myId }.map { it.second }.toSet()
                blockedMeIds = br.data.filter { it.second == myId }.map { it.first }.toSet()
                for (bid in myBlockedIds) {
                    val p = dao.getProfile(bid)
                    dao.upsertBlock(BlockEntity(bid, p?.fullName ?: "مستخدم", p?.commune ?: "", SupabaseApi.nowIsoUtc(), SyncState.SYNCED.raw))
                }
            }
            is ApiResult.Error -> {
                if (_lastSyncError.value.isBlank()) _lastSyncError.value = br.message
            }
        }

        // Always fetch threads even if blocks request had a transient error
        when (val tr = api.fetchThreads(myId, token)) {
            is ApiResult.Success -> {
                val threadEntities = tr.data.map { o ->
                    val tid = o.optString("id")
                    val ua = o.optString("user_a")
                    val ub = o.optString("user_b")
                    val otherId = if (ua == myId) ub else ua
                    // Upgrade any stale non-UUID local fallback thread for the same peer
                    val localFallbackId = if (myId < otherId) "${myId}_$otherId" else "${otherId}_$myId"
                    if (localFallbackId != tid && dao.getThread(localFallbackId) != null) {
                        dao.migrateThreadMessages(localFallbackId, tid)
                        dao.deleteThread(localFallbackId)
                    }
                    var other = dao.getProfile(otherId)
                    if (other == null) {
                        val fetched = api.fetchProfileById(otherId, token)
                        if (fetched is ApiResult.Success && fetched.data != null) {
                            other = fetched.data.toEntity()
                            dao.upsertProfile(other)
                        }
                    }
                    ThreadEntity(
                        id = tid,
                        otherUserId = otherId,
                        otherUserName = other?.fullName ?: "عضو في البويرة",
                        otherUserAvatarUrl = other?.avatarUrl ?: "",
                        otherUserCommune = other?.commune ?: "البويرة",
                        otherUserCraft = other?.craft ?: "",
                        otherUserPhone = other?.phone ?: "",
                        otherUserIsOnline = other?.isOnline ?: false,
                        otherUserLastSeenAt = other?.lastSeenAt ?: 0L,
                        lastMessageText = o.optString("last_message_text"),
                        lastMessageAt = o.optString("last_message_at"),
                        isBlockedByMe = otherId in myBlockedIds,
                        isBlockedByOther = otherId in blockedMeIds,
                        updatedAt = o.optString("updated_at"),
                        syncState = SyncState.SYNCED.raw
                    )
                }
                if (threadEntities.isNotEmpty()) dao.upsertThreads(threadEntities)
            }
            is ApiResult.Error -> {
                if (_lastSyncError.value.isBlank()) _lastSyncError.value = tr.message
            }
        }
    }

    /** Returns null on success, or the real error message on failure. */
    private suspend fun processQueueItem(item: SyncQueueEntity, token: String): String? {
        return try {
            when (item.entityType) {
                "profile" -> {
                    val local = dao.getProfile(item.entityId) ?: return null
                    when (val res = api.upsertProfile(local.toDomain(), token)) {
                        is ApiResult.Success -> {
                            dao.upsertProfile(res.data.copy(syncState = SyncState.SYNCED).toEntity())
                            null
                        }
                        is ApiResult.Error -> res.message
                    }
                }
                "listing" -> {
                    if (item.operation == "delete") {
                        when (val r = api.deleteListing(item.entityId, token)) {
                            is ApiResult.Success -> null
                            is ApiResult.Error -> r.message
                        }
                    } else {
                        val local = dao.getListing(item.entityId) ?: return null
                        var remoteUrl = local.mediaUrl
                        if (remoteUrl.isBlank() && local.mediaLocalPath.isNotBlank()) {
                            val file = File(local.mediaLocalPath)
                            if (file.exists()) {
                                val ext = if (local.mediaType == MediaType.VIDEO.raw) "mp4" else "jpg"
                                val mime = if (local.mediaType == MediaType.VIDEO.raw) "video/mp4" else "image/jpeg"
                                when (val up = api.uploadBinary("listing-media", "${local.authorId}/${local.id}.$ext", file.readBytes(), mime, token)) {
                                    is ApiResult.Success -> remoteUrl = up.data
                                    is ApiResult.Error -> return up.message
                                }
                            }
                        }
                        val updated = local.toDomain().copy(mediaUrl = remoteUrl)
                        when (val res = api.upsertListing(updated, token)) {
                            is ApiResult.Success -> {
                                dao.upsertListing(res.data.copy(mediaUrl = remoteUrl, syncState = SyncState.SYNCED).toEntity())
                                null
                            }
                            is ApiResult.Error -> res.message
                        }
                    }
                }
                "like" -> {
                    val myId = _session.value?.userId ?: return "يجب تسجيل الدخول"
                    val liked = item.operation == "add"
                    when (val r = api.setListingLike(item.entityId, myId, liked, token)) {
                        is ApiResult.Success -> null
                        is ApiResult.Error -> r.message
                    }
                }
                "comment" -> {
                    if (item.operation == "delete") {
                        when (val r = api.deleteComment(item.entityId, token)) {
                            is ApiResult.Success -> null
                            is ApiResult.Error -> r.message
                        }
                    } else {
                        val o = JSONObject(item.payloadJson)
                        val c = CommentItem(
                            id = o.optString("id"),
                            listingId = o.optString("listingId"),
                            authorId = o.optString("authorId"),
                            authorName = o.optString("authorName"),
                            replyToCommentId = o.optString("replyToCommentId").takeIf { it.isNotBlank() },
                            body = o.optString("body")
                        )
                        when (val r = api.insertComment(c, token)) {
                            is ApiResult.Success -> null
                            is ApiResult.Error -> r.message
                        }
                    }
                }
                "review" -> {
                    val o = JSONObject(item.payloadJson)
                    if (item.operation == "reply") {
                        when (val r = api.updateReviewReply(item.entityId, o.optString("reply"), token)) {
                            is ApiResult.Success -> null
                            is ApiResult.Error -> r.message
                        }
                    } else {
                        val rv = ReviewItem(
                            id = item.entityId,
                            artisanId = o.optString("artisanId"),
                            reviewerId = o.optString("reviewerId"),
                            reviewerName = o.optString("reviewerName"),
                            rating = o.optInt("rating", 5),
                            reason = o.optString("reason"),
                            comment = o.optString("comment")
                        )
                        when (val r = api.upsertReview(rv, token)) {
                            is ApiResult.Success -> null
                            is ApiResult.Error -> r.message
                        }
                    }
                }
                "message" -> {
                    if (item.operation == "delete_everyone") {
                        when (val r = api.markMessageDeletedEveryone(item.entityId, token)) {
                            is ApiResult.Success -> null
                            is ApiResult.Error -> r.message
                        }
                    } else {
                        val local = dao.getMessage(item.entityId) ?: return null
                        var realThreadId = local.threadId
                        if (!realThreadId.matches(Regex("[0-9a-fA-F-]{36}"))) {
                            when (val ensured = api.ensureThread(local.senderId, local.receiverId, token)) {
                                is ApiResult.Success -> {
                                    realThreadId = ensured.data
                                    dao.migrateThreadMessages(local.threadId, realThreadId)
                                    dao.deleteThread(local.threadId)
                                }
                                is ApiResult.Error -> return ensured.message
                            }
                        }
                        var remoteAudio = local.audioUrl
                        if (remoteAudio.isBlank() && local.audioLocalPath.isNotBlank()) {
                            val file = File(local.audioLocalPath)
                            if (file.exists()) {
                                when (val up = api.uploadBinary("voice-notes", "${local.senderId}/${local.id}.m4a", file.readBytes(), "audio/mp4", token)) {
                                    is ApiResult.Success -> remoteAudio = up.data
                                    is ApiResult.Error -> return up.message
                                }
                            }
                        }
                        val domain = local.toDomain().copy(threadId = realThreadId, audioUrl = remoteAudio)
                        when (val res = api.insertMessage(domain, token)) {
                            is ApiResult.Success -> {
                                dao.upsertMessage(local.copy(threadId = realThreadId, audioUrl = remoteAudio, syncState = SyncState.SYNCED.raw))
                                null
                            }
                            is ApiResult.Error -> res.message
                        }
                    }
                }
                "block" -> {
                    val myId = _session.value?.userId ?: return "يجب تسجيل الدخول"
                    val r = if (item.operation == "unblock") {
                        api.deleteBlock(myId, item.entityId, token)
                    } else {
                        api.insertBlock(myId, item.entityId, token)
                    }
                    when (r) {
                        is ApiResult.Success -> null
                        is ApiResult.Error -> r.message
                    }
                }
                else -> null
            }
        } catch (e: Exception) {
            e.localizedMessage ?: "تعذرت المزامنة مع الخادم"
        }
    }

    // ---------- PROFILE & ANTI-AI AVATAR UPLOAD ----------

    suspend fun upsertProfile(profile: UserProfile) {
        val pending = profile.copy(updatedAt = SupabaseApi.nowIsoUtc(), syncState = SyncState.PENDING)
        dao.upsertProfile(pending.toEntity())
        val token = getValidToken()
        if (token != null && _isOnline.value) {
            val res = api.upsertProfile(pending, token)
            if (res is ApiResult.Success) {
                dao.upsertProfile(res.data.copy(syncState = SyncState.SYNCED).toEntity())
                return
            }
        }
        dao.enqueue(SyncQueueEntity(entityType = "profile", entityId = profile.id, operation = "upsert", payloadJson = "{}", status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    suspend fun uploadVerifiedAvatar(uri: Uri, isFreshCamera: Boolean): Result<PhotoVerificationResult> = runCatching {
        val myId = _session.value?.userId ?: error("يجب تسجيل الدخول أولاً")
        val compressed = PhotoVerificationEngine.compressAndVerify(context, uri, isFreshCameraCapture = isFreshCamera)
            ?: error("تعذر قراءة الصورة المختارة")

        var finalCheck = compressed.verification
        if (finalCheck.status == VerificationStatus.REJECTED_AI) {
            return@runCatching finalCheck
        }

        // Optional server-side Edge Function verification (graceful fallback if undeployed)
        val token = getValidToken()
        if (token != null && _isOnline.value) {
            val remoteCheck = api.invokeVerifyPhoto(
                imageUrl = null,
                width = compressed.width,
                height = compressed.height,
                exifSoftware = finalCheck.exifSoftware,
                hasCameraMetadata = finalCheck.hasCameraMetadata,
                edgeVariance = finalCheck.edgeVariance,
                smoothingRatio = finalCheck.smoothingRatio,
                accessToken = token
            )
            if (remoteCheck is ApiResult.Success) {
                finalCheck = remoteCheck.data
                if (finalCheck.status == VerificationStatus.REJECTED_AI) {
                    return@runCatching finalCheck
                }
            }
        }

        // Save local copy immediately for offline rendering
        val avatarDir = File(context.filesDir, "media").apply { mkdirs() }
        val localFile = File(avatarDir, "avatar_${myId}.jpg")
        localFile.writeBytes(compressed.bytes)
        var publicUrl = localFile.absolutePath

        if (token != null && _isOnline.value) {
            val up = api.uploadBinary(
                bucket = "avatars",
                objectPath = "$myId/avatar_${System.currentTimeMillis()}.jpg",
                bytes = compressed.bytes,
                contentType = "image/jpeg",
                accessToken = token
            )
            if (up is ApiResult.Success) publicUrl = up.data
        }

        val current = dao.getProfile(myId)?.toDomain() ?: UserProfile(id = myId, fullName = "", email = _session.value?.email ?: "")
        upsertProfile(
            current.copy(
                avatarUrl = publicUrl,
                avatarVerificationStatus = finalCheck.status,
                avatarVerificationNote = finalCheck.noteAr
            )
        )
        finalCheck
    }

    suspend fun markLivenessVerified(uri: Uri): Result<Boolean> = runCatching {
        val myId = _session.value?.userId ?: error("يجب تسجيل الدخول أولاً")
        val check = PhotoVerificationEngine.compressAndVerify(context, uri, isFreshCameraCapture = true)
            ?: error("تعذر التقاط صورة التحقق")
        if (check.verification.status == VerificationStatus.REJECTED_AI) return@runCatching false
        val current = dao.getProfile(myId)?.toDomain() ?: return@runCatching false
        upsertProfile(current.copy(livenessVerified = true, avatarVerificationStatus = VerificationStatus.VERIFIED))
        true
    }

    // ---------- LISTINGS ----------

    suspend fun saveListing(listing: Listing, localMediaUri: Uri? = null): ApiResult<Listing> {
        var finalLocalPath = listing.mediaLocalPath
        var finalMediaUrl = listing.mediaUrl
        var verifyStatus = listing.mediaVerificationStatus

        if (localMediaUri != null) {
            if (listing.mediaType == MediaType.PHOTO) {
                val compressed = PhotoVerificationEngine.compressAndVerify(context, localMediaUri, isFreshCameraCapture = false)
                if (compressed == null) return ApiResult.Error("تعذر معالجة الصورة")
                if (compressed.verification.status == VerificationStatus.REJECTED_AI) {
                    return ApiResult.Error(compressed.verification.noteAr)
                }
                verifyStatus = compressed.verification.status
                val dir = File(context.filesDir, "media").apply { mkdirs() }
                val f = File(dir, "listing_${listing.id}.jpg")
                f.writeBytes(compressed.bytes)
                finalLocalPath = f.absolutePath
            } else if (listing.mediaType == MediaType.VIDEO) {
                val copied = MediaAndIntents.copyUriToInternalMedia(context, localMediaUri, "mp4")
                    ?: return ApiResult.Error("تعذر قراءة الفيديو")
                finalLocalPath = copied.absolutePath
                verifyStatus = VerificationStatus.VERIFIED
            }
        }

        val now = SupabaseApi.nowIsoUtc()
        val pending = listing.copy(
            mediaLocalPath = finalLocalPath,
            mediaUrl = finalMediaUrl,
            mediaVerificationStatus = verifyStatus,
            createdAt = listing.createdAt.ifBlank { now },
            updatedAt = now,
            syncState = SyncState.PENDING
        )
        dao.upsertListing(pending.toEntity())

        val token = getValidToken()
        if (token != null && _isOnline.value) {
            if (finalMediaUrl.isBlank() && finalLocalPath.isNotBlank()) {
                val f = File(finalLocalPath)
                if (f.exists()) {
                    val ext = if (pending.mediaType == MediaType.VIDEO) "mp4" else "jpg"
                    val mime = if (pending.mediaType == MediaType.VIDEO) "video/mp4" else "image/jpeg"
                    val up = api.uploadBinary("listing-media", "${pending.authorId}/${pending.id}.$ext", f.readBytes(), mime, token)
                    if (up is ApiResult.Success) finalMediaUrl = up.data
                }
            }
            val res = api.upsertListing(pending.copy(mediaUrl = finalMediaUrl), token)
            if (res is ApiResult.Success) {
                dao.upsertListing(res.data.copy(mediaLocalPath = finalLocalPath, mediaUrl = finalMediaUrl, syncState = SyncState.SYNCED).toEntity())
                return ApiResult.Success(res.data)
            }
        }
        dao.enqueue(SyncQueueEntity(entityType = "listing", entityId = pending.id, operation = "upsert", payloadJson = "{}", status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
        return ApiResult.Success(pending)
    }

    suspend fun deleteListing(id: String) {
        dao.softDeleteListing(id, SyncState.PENDING.raw)
        val token = getValidToken()
        if (token != null && _isOnline.value) {
            if (api.deleteListing(id, token) is ApiResult.Success) {
                dao.softDeleteListing(id, SyncState.SYNCED.raw)
                return
            }
        }
        dao.enqueue(SyncQueueEntity(entityType = "listing", entityId = id, operation = "delete", payloadJson = "{}", status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleLike(listing: Listing) {
        val nextLiked = !listing.isLikedByMe
        val nextCount = (listing.likesCount + if (nextLiked) 1 else -1).coerceAtLeast(0)
        dao.upsertListing(listing.copy(isLikedByMe = nextLiked, likesCount = nextCount).toEntity())
        val s = _session.value ?: return
        if (s.isOfflineGuest) return
        val token = getValidToken()
        if (token != null && _isOnline.value) {
            if (api.setListingLike(listing.id, s.userId, nextLiked, token) is ApiResult.Success) return
        }
        dao.enqueue(
            SyncQueueEntity(
                entityType = "like",
                entityId = listing.id,
                operation = if (nextLiked) "add" else "remove",
                payloadJson = "{}",
                status = SyncState.PENDING.raw,
                retryCount = 0,
                lastError = "",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // ---------- COMMENTS ----------

    suspend fun refreshComments(listingId: String) {
        val token = getValidToken()
        val res = api.fetchComments(listingId, token)
        if (res is ApiResult.Success) {
            dao.upsertComments(
                res.data.map { c ->
                    CommentEntity(c.id, c.listingId, c.authorId, c.authorName, c.authorAvatarUrl, c.replyToCommentId, c.replyToAuthorName, c.body, c.likesCount, c.createdAt, c.updatedAt, SyncState.SYNCED.raw)
                }
            )
        }
    }

    suspend fun addComment(listingId: String, body: String, replyTo: CommentItem? = null) {
        val s = _session.value ?: return
        val me = dao.getProfile(s.userId)
        val cid = UUID.randomUUID().toString()
        val now = SupabaseApi.nowIsoUtc()
        val entity = CommentEntity(cid, listingId, s.userId, me?.fullName ?: "عضو", me?.avatarUrl ?: "", replyTo?.id, replyTo?.authorName, body.trim(), 0, now, now, SyncState.PENDING.raw)
        dao.upsertComment(entity)

        val token = getValidToken()
        val domain = entity.toDomain()
        if (token != null && _isOnline.value && api.insertComment(domain, token) is ApiResult.Success) {
            dao.upsertComment(entity.copy(syncState = SyncState.SYNCED.raw))
            return
        }
        val payload = JSONObject()
            .put("id", cid)
            .put("listingId", listingId)
            .put("authorId", s.userId)
            .put("authorName", entity.authorName)
            .put("replyToCommentId", replyTo?.id ?: "")
            .put("body", body.trim())
            .toString()
        dao.enqueue(SyncQueueEntity(entityType = "comment", entityId = cid, operation = "upsert", payloadJson = payload, status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteComment(id: String) {
        dao.deleteComment(id)
        val token = getValidToken()
        if (token != null && _isOnline.value && api.deleteComment(id, token) is ApiResult.Success) return
        dao.enqueue(SyncQueueEntity(entityType = "comment", entityId = id, operation = "delete", payloadJson = "{}", status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    // ---------- REVIEWS & AUTOMATIC FAIR BAN ----------

    suspend fun refreshReviews(artisanId: String) {
        val res = api.fetchReviews(artisanId, getValidToken())
        if (res is ApiResult.Success) {
            dao.upsertReviews(res.data.map { r -> ReviewEntity(r.id, r.artisanId, r.reviewerId, r.reviewerName, r.rating, r.reason, r.comment, r.artisanReply, r.createdAt, r.updatedAt, SyncState.SYNCED.raw) })
        }
    }

    suspend fun submitReview(artisanId: String, rating: Int, reason: String, comment: String) {
        val s = _session.value ?: return
        val me = dao.getProfile(s.userId)
        val rid = UUID.randomUUID().toString()
        val now = SupabaseApi.nowIsoUtc()
        val entity = ReviewEntity(rid, artisanId, s.userId, me?.fullName ?: "زبون", rating, reason, comment.trim(), "", now, now, SyncState.PENDING.raw)
        dao.upsertReview(entity)

        val token = getValidToken()
        if (token != null && _isOnline.value && api.upsertReview(entity.toDomain(), token) is ApiResult.Success) {
            dao.upsertReview(entity.copy(syncState = SyncState.SYNCED.raw))
            refreshReviews(artisanId)
            return
        }
        val payload = JSONObject()
            .put("artisanId", artisanId)
            .put("reviewerId", s.userId)
            .put("reviewerName", entity.reviewerName)
            .put("rating", rating)
            .put("reason", reason)
            .put("comment", comment.trim())
            .toString()
        dao.enqueue(SyncQueueEntity(entityType = "review", entityId = rid, operation = "upsert", payloadJson = payload, status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    suspend fun replyToReview(reviewId: String, reply: String) {
        val token = getValidToken()
        if (token != null && _isOnline.value && api.updateReviewReply(reviewId, reply, token) is ApiResult.Success) return
        val payload = JSONObject().put("reply", reply.trim()).toString()
        dao.enqueue(SyncQueueEntity(entityType = "review", entityId = reviewId, operation = "reply", payloadJson = payload, status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    // ---------- CHAT (cross-municipality threads, real voice, GPS, delete, block) ----------

    suspend fun openOrCreateThread(otherUserId: String, fallbackName: String, fallbackCommune: String, fallbackPhone: String): ChatThread? {
        val s = _session.value ?: return null
        var other = dao.getProfile(otherUserId)
        val token = getValidToken()
        if (other == null && token != null && _isOnline.value) {
            val fetched = api.fetchProfileById(otherUserId, token)
            if (fetched is ApiResult.Success && fetched.data != null) {
                other = fetched.data.toEntity()
                dao.upsertProfile(other)
            }
        }
        val localId = if (s.userId < otherUserId) "${s.userId}_$otherUserId" else "${otherUserId}_${s.userId}"
        var tid = dao.observeThreads().first().firstOrNull { it.otherUserId == otherUserId }?.id ?: localId
        if (token != null && _isOnline.value) {
            val res = api.ensureThread(s.userId, otherUserId, token)
            if (res is ApiResult.Success) {
                val serverTid = res.data
                if (tid != serverTid && dao.getThread(tid) != null) {
                    dao.migrateThreadMessages(tid, serverTid)
                    dao.deleteThread(tid)
                }
                tid = serverTid
            }
        }
        val blocks = dao.getBlocksOnce().map { it.blockedId }.toSet()
        val entity = ThreadEntity(
            id = tid,
            otherUserId = otherUserId,
            otherUserName = other?.fullName ?: fallbackName,
            otherUserAvatarUrl = other?.avatarUrl ?: "",
            otherUserCommune = other?.commune ?: fallbackCommune,
            otherUserCraft = other?.craft ?: "",
            otherUserPhone = other?.phone ?: fallbackPhone,
            otherUserIsOnline = other?.isOnline ?: false,
            otherUserLastSeenAt = other?.lastSeenAt ?: 0L,
            lastMessageText = dao.getThread(tid)?.lastMessageText ?: "",
            lastMessageAt = SupabaseApi.nowIsoUtc(),
            isBlockedByMe = otherUserId in blocks,
            isBlockedByOther = false,
            updatedAt = SupabaseApi.nowIsoUtc(),
            syncState = if (token != null) SyncState.SYNCED.raw else SyncState.PENDING.raw
        )
        dao.upsertThread(entity)
        return entity.toDomain()
    }

    suspend fun refreshActiveChat(threadId: String, otherUserId: String) {
        val token = getValidToken() ?: return
        if (!_isOnline.value) return
        refreshMessages(threadId)
        val peer = api.fetchProfileById(otherUserId, token)
        if (peer is ApiResult.Success && peer.data != null) {
            dao.upsertProfile(peer.data.toEntity())
            dao.getThread(threadId)?.let { t ->
                dao.upsertThread(
                    t.copy(
                        otherUserName = peer.data.fullName.ifBlank { t.otherUserName },
                        otherUserAvatarUrl = peer.data.avatarUrl,
                        otherUserCommune = peer.data.commune,
                        otherUserPhone = peer.data.phone,
                        otherUserIsOnline = peer.data.isOnline,
                        otherUserLastSeenAt = peer.data.lastSeenAt
                    )
                )
            }
        }
    }

    suspend fun refreshThreadsOnly() {
        val s = _session.value ?: return
        val token = getValidToken() ?: return
        if (!s.isOfflineGuest && _isOnline.value) {
            syncBlocksAndThreads(s.userId, token)
        }
    }

    suspend fun refreshMessages(threadId: String) {
        val token = getValidToken() ?: return
        val res = api.fetchMessages(threadId, token)
        if (res is ApiResult.Success) {
            val entities = res.data.mapNotNull { remote ->
                val local = dao.getMessage(remote.id)
                if (local != null && local.syncState == SyncState.PENDING.raw) null
                else MessageEntity(
                    id = remote.id, threadId = remote.threadId, senderId = remote.senderId, receiverId = remote.receiverId,
                    type = remote.type.raw, text = remote.text, audioLocalPath = local?.audioLocalPath ?: "",
                    audioUrl = remote.audioUrl, audioDurationMs = remote.audioDurationMs,
                    lat = remote.lat, lng = remote.lng, locationLabel = remote.locationLabel, imageUrl = remote.imageUrl,
                    deletedForMe = local?.deletedForMe ?: false, deletedForEveryone = remote.deletedForEveryone,
                    createdAt = remote.createdAt, updatedAt = remote.updatedAt, syncState = SyncState.SYNCED.raw
                )
            }
            if (entities.isNotEmpty()) dao.upsertMessages(entities)
        }
    }

    suspend fun sendMessage(
        threadId: String,
        receiverId: String,
        type: MessageType,
        text: String = "",
        audioFile: File? = null,
        audioDurationMs: Int = 0,
        lat: Double? = null,
        lng: Double? = null,
        locationLabel: String = ""
    ) {
        val s = _session.value ?: return
        val mid = UUID.randomUUID().toString()
        val now = SupabaseApi.nowIsoUtc()
        val entity = MessageEntity(
            id = mid, threadId = threadId, senderId = s.userId, receiverId = receiverId,
            type = type.raw, text = text.trim(), audioLocalPath = audioFile?.absolutePath ?: "",
            audioUrl = "", audioDurationMs = audioDurationMs, lat = lat, lng = lng, locationLabel = locationLabel,
            imageUrl = "", deletedForMe = false, deletedForEveryone = false,
            createdAt = now, updatedAt = now, syncState = SyncState.PENDING.raw
        )
        dao.upsertMessage(entity)
        val preview = when (type) {
            MessageType.VOICE -> "رسالة صوتية"
            MessageType.LOCATION -> "موقع جغرافي"
            MessageType.IMAGE -> "صورة"
            MessageType.TEXT -> text.trim().take(60)
        }
        dao.getThread(threadId)?.let { t ->
            dao.upsertThread(t.copy(lastMessageText = preview, lastMessageAt = now))
        }

        val token = getValidToken()
        if (token != null && _isOnline.value) {
            var remoteAudio = ""
            if (audioFile != null && audioFile.exists()) {
                val up = api.uploadBinary("voice-notes", "${s.userId}/$mid.m4a", audioFile.readBytes(), "audio/mp4", token)
                if (up is ApiResult.Success) remoteAudio = up.data
            }
            val domain = entity.toDomain().copy(audioUrl = remoteAudio)
            if (api.insertMessage(domain, token) is ApiResult.Success) {
                dao.upsertMessage(entity.copy(audioUrl = remoteAudio, syncState = SyncState.SYNCED.raw))
                return
            }
        }
        dao.enqueue(SyncQueueEntity(entityType = "message", entityId = mid, operation = "upsert", payloadJson = "{}", status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMessageForMe(id: String) = dao.markMessageDeletedForMe(id)

    suspend fun deleteMessageForEveryone(id: String) {
        dao.markMessageDeletedForEveryone(id, SyncState.PENDING.raw)
        val token = getValidToken()
        if (token != null && _isOnline.value && api.markMessageDeletedEveryone(id, token) is ApiResult.Success) {
            dao.markMessageDeletedForEveryone(id, SyncState.SYNCED.raw)
            return
        }
        dao.enqueue(SyncQueueEntity(entityType = "message", entityId = id, operation = "delete_everyone", payloadJson = "{}", status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    // ---------- BLOCKS ----------

    suspend fun blockUser(blockedId: String, name: String, commune: String) {
        dao.upsertBlock(BlockEntity(blockedId, name, commune, SupabaseApi.nowIsoUtc(), SyncState.PENDING.raw))
        val myId = _session.value?.userId ?: return
        val token = getValidToken()
        if (token != null && _isOnline.value && api.insertBlock(myId, blockedId, token) is ApiResult.Success) {
            dao.upsertBlock(BlockEntity(blockedId, name, commune, SupabaseApi.nowIsoUtc(), SyncState.SYNCED.raw))
            return
        }
        dao.enqueue(SyncQueueEntity(entityType = "block", entityId = blockedId, operation = "upsert", payloadJson = "{}", status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    suspend fun unblockUser(blockedId: String) {
        dao.deleteBlock(blockedId)
        val myId = _session.value?.userId ?: return
        val token = getValidToken()
        if (token != null && _isOnline.value && api.deleteBlock(myId, blockedId, token) is ApiResult.Success) return
        dao.enqueue(SyncQueueEntity(entityType = "block", entityId = blockedId, operation = "unblock", payloadJson = "{}", status = SyncState.PENDING.raw, retryCount = 0, lastError = "", updatedAt = System.currentTimeMillis()))
    }

    // ---------- DRAFTS & JSON BACKUP ----------

    suspend fun saveDraft(draft: PostDraft) {
        dao.upsertDraft(DraftEntity(draft.id, draft.type.raw, draft.title, draft.description, draft.category, draft.commune, draft.priceLabel, draft.facebookUrl, draft.instagramUrl, System.currentTimeMillis()))
    }

    suspend fun loadDraft(): PostDraft? = dao.getDraft()?.toDomain()
    suspend fun clearDraft() = dao.deleteDraft()

    suspend fun exportBackupJson(): String {
        return BackupManager.buildBackupJson(
            prefs = prefs,
            drafts = dao.getAllDraftsOnce(),
            listings = dao.getAllListingsOnce(),
            queue = dao.getRecentQueueOnce()
        )
    }

    suspend fun importBackupJson(rawJson: String): Result<BackupRestoreSummary> {
        return BackupManager.validateAndRestore(rawJson, prefs, dao)
    }
}
