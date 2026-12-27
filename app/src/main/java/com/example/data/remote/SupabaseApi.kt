package com.example.data.remote

import com.example.BuildConfig
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int = -1) : ApiResult<Nothing>()
}

/**
 * Lean Supabase REST + Auth + Storage + Edge Function client built on OkHttp.
 * Reads SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY strictly from BuildConfig
 * (zero hardcoded keys in UI, zero SHA-1 or Google Sign-In dependencies, minimal APK size).
 */
class SupabaseApi(
    private val baseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/'),
    private val publishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") && publishableKey.isNotBlank()

    private fun Request.Builder.supabaseHeaders(accessToken: String? = null): Request.Builder {
        header("apikey", publishableKey)
        if (!accessToken.isNullOrBlank()) {
            header("Authorization", "Bearer $accessToken")
        } else {
            // Note: new sb_publishable_ keys work natively via apikey; send Bearer only for JWTs
            if (publishableKey.startsWith("eyJ")) {
                header("Authorization", "Bearer $publishableKey")
            }
        }
        return this
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private suspend fun executeJson(request: Request): ApiResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext ApiResult.Error("إعدادات Supabase غير مهيّأة.")
        }
        try {
            client.newCall(request).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (res.isSuccessful) {
                    ApiResult.Success(body)
                } else {
                    val friendly = parseErrorMessage(body, res.code)
                    ApiResult.Error(friendly, res.code)
                }
            }
        } catch (e: Exception) {
            ApiResult.Error(e.localizedMessage ?: "تعذر الاتصال بالخادم")
        }
    }

    private fun parseErrorMessage(raw: String, code: Int): String {
        return try {
            val obj = JSONObject(raw)
            val errCode = obj.optString("code")
            val msg = obj.optString("msg")
                .ifBlank { obj.optString("error_description") }
                .ifBlank { obj.optString("message") }
                .ifBlank { obj.optString("error") }
            val lower = msg.lowercase()
            when {
                errCode == "PGRST205" ->
                    "جداول قاعدة البيانات غير مُنشأة بعد في Supabase. شغّل الملف supabase/migrations/hirfa_bouira.sql داخل SQL Editor."
                errCode == "42501" ->
                    "ليست لديك صلاحية لتنفيذ هذه العملية (RLS). تأكد من تسجيل الدخول وتفعيل سياسات SQL."
                errCode == "23514" && lower.contains("showcase_requires_real_media") ->
                    "لنشر عمل حرفي يجب إرفاق صورة أو فيديو حقيقي والتعهد بذلك."
                lower.contains("nosuchbucket") || lower.contains("bucket not found") ->
                    "مجلدات التخزين غير موجودة في Supabase Storage. شغّل ملف hirfa_bouira.sql لإنشائها."
                lower.contains("invalid login credentials") ->
                    "البريد الإلكتروني أو كلمة المرور غير صحيحة."
                lower.contains("email not confirmed") ->
                    "البريد الإلكتروني غير مؤكد بعد. افتح رسالة التأكيد في Gmail أو اضغط إعادة الإرسال."
                lower.contains("user already registered") || lower.contains("already been registered") ->
                    "هذا البريد الإلكتروني مسجّل بالفعل. سجّل الدخول أو استخدم رمز OTP."
                lower.contains("password should be at least") ->
                    "كلمة المرور يجب أن تكون 6 أحرف على الأقل."
                lower.contains("unable to validate email") || lower.contains("invalid format") ->
                    "صيغة البريد الإلكتروني غير صحيحة."
                lower.contains("rate limit") || lower.contains("too many requests") || code == 429 ->
                    "تم إرسال طلبات كثيرة. انتظر دقيقة ثم حاول مجدداً."
                lower.contains("token has expired") || lower.contains("otp_expired") || lower.contains("invalid token") ->
                    "رمز التحقق غير صحيح أو منتهي الصلاحية."
                msg.isNotBlank() -> msg
                else -> "HTTP $code"
            }
        } catch (_: Exception) {
            if (raw.isNotBlank()) raw.take(180) else "HTTP $code"
        }
    }

    // ---------- AUTH (Email / Password + Email OTP — No SHA-1 / No Google Sign-In) ----------

    suspend fun signInWithPassword(email: String, password: String): ApiResult<AuthSession> {
        val payload = JSONObject()
            .put("email", email.trim())
            .put("password", password)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/token?grant_type=password")
            .supabaseHeaders()
            .post(payload.toRequestBody(jsonType))
            .build()
        return parseAuthSession(executeJson(req), email.trim())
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
        val meta = JSONObject()
            .put("full_name", fullName.trim())
            .put("role", role.raw)
            .put("commune", commune)
            .put("craft", craft)
            .put("phone", phone.trim())
        val payload = JSONObject()
            .put("email", email.trim())
            .put("password", password)
            .put("data", meta)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/signup")
            .supabaseHeaders()
            .post(payload.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val obj = JSONObject(r.data)
                val access = obj.optString("access_token")
                if (access.isBlank()) {
                    // Email confirmation required by Supabase project settings
                    ApiResult.Success(null)
                } else {
                    val user = obj.optJSONObject("user")
                    ApiResult.Success(
                        AuthSession(
                            userId = user?.optString("id").orEmpty(),
                            email = user?.optString("email").orEmpty().ifBlank { email.trim() },
                            accessToken = access,
                            refreshToken = obj.optString("refresh_token"),
                            expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + obj.optLong("expires_in", 3600L)
                        )
                    )
                }
            }
        }
    }

    suspend fun sendEmailOtp(email: String): ApiResult<Unit> {
        val payload = JSONObject()
            .put("email", email.trim())
            .put("create_user", true)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/otp")
            .supabaseHeaders()
            .post(payload.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    suspend fun verifyEmailOtp(email: String, code: String): ApiResult<AuthSession> {
        val payload = JSONObject()
            .put("email", email.trim())
            .put("token", code.trim())
            .put("type", "email")
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/verify")
            .supabaseHeaders()
            .post(payload.toRequestBody(jsonType))
            .build()
        return parseAuthSession(executeJson(req), email.trim())
    }

    suspend fun resendConfirmationEmail(email: String): ApiResult<Unit> {
        val payload = JSONObject()
            .put("type", "signup")
            .put("email", email.trim())
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/resend")
            .supabaseHeaders()
            .post(payload.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    suspend fun refreshSession(refreshToken: String, email: String): ApiResult<AuthSession> {
        val payload = JSONObject().put("refresh_token", refreshToken).toString()
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
            .supabaseHeaders()
            .post(payload.toRequestBody(jsonType))
            .build()
        return parseAuthSession(executeJson(req), email)
    }

    suspend fun signOut(accessToken: String): ApiResult<Unit> {
        val req = Request.Builder()
            .url("$baseUrl/auth/v1/logout")
            .supabaseHeaders(accessToken)
            .post("{}".toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    private fun parseAuthSession(res: ApiResult<String>, fallbackEmail: String): ApiResult<AuthSession> {
        return when (res) {
            is ApiResult.Error -> res
            is ApiResult.Success -> try {
                val obj = JSONObject(res.data)
                val access = obj.optString("access_token")
                val user = obj.optJSONObject("user")
                val uid = user?.optString("id").orEmpty()
                if (access.isBlank() || uid.isBlank()) {
                    ApiResult.Error("لم يتم استلام جلسة صالحة من الخادم.")
                } else {
                    ApiResult.Success(
                        AuthSession(
                            userId = uid,
                            email = user?.optString("email").orEmpty().ifBlank { fallbackEmail },
                            accessToken = access,
                            refreshToken = obj.optString("refresh_token"),
                            expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + obj.optLong("expires_in", 3600L)
                        )
                    )
                }
            } catch (e: Exception) {
                ApiResult.Error(e.localizedMessage ?: "خطأ في قراءة بيانات الدخول")
            }
        }
    }

    // ---------- PROFILES (All 45 Bouira municipalities readable) ----------

    suspend fun fetchProfiles(sinceIso: String = "", accessToken: String? = null): ApiResult<List<UserProfile>> {
        val sinceQuery = if (sinceIso.isNotBlank()) "&updated_at=gt.${enc(sinceIso)}" else ""
        val url = "$baseUrl/rest/v1/profiles?select=*&order=updated_at.asc&limit=200$sinceQuery"
        val req = Request.Builder().url(url).supabaseHeaders(accessToken).get().build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> ApiResult.Success(parseProfiles(r.data))
        }
    }

    suspend fun fetchProfileById(id: String, accessToken: String? = null): ApiResult<UserProfile?> {
        val url = "$baseUrl/rest/v1/profiles?select=*&id=eq.${enc(id)}&limit=1"
        val req = Request.Builder().url(url).supabaseHeaders(accessToken).get().build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> ApiResult.Success(parseProfiles(r.data).firstOrNull())
        }
    }

    suspend fun upsertProfile(profile: UserProfile, accessToken: String): ApiResult<UserProfile> {
        val body = JSONObject()
            .put("id", profile.id)
            .put("full_name", profile.fullName)
            .put("email", profile.email)
            .put("phone", profile.phone)
            .put("role", profile.role.raw)
            .put("commune", profile.commune)
            .put("craft", profile.craft)
            .put("bio", profile.bio)
            .put("avatar_url", profile.avatarUrl)
            .put("avatar_verification_status", profile.avatarVerificationStatus.raw)
            .put("avatar_verification_note", profile.avatarVerificationNote)
            .put("liveness_verified", profile.livenessVerified)
            .put("facebook_url", profile.facebookUrl)
            .put("instagram_url", profile.instagramUrl)
            .put("is_online", profile.isOnline)
            .put("defense_statement", profile.defenseStatement)
            .toString()

        val req = Request.Builder()
            .url("$baseUrl/rest/v1/profiles?on_conflict=id")
            .supabaseHeaders(accessToken)
            .header("Prefer", "resolution=merge-duplicates,return=representation")
            .post(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val parsed = parseProfiles(r.data)
                if (parsed.isNotEmpty()) ApiResult.Success(parsed.first())
                else ApiResult.Success(profile)
            }
        }
    }

    suspend fun updatePresence(userId: String, online: Boolean, accessToken: String): ApiResult<Unit> {
        val body = JSONObject()
            .put("is_online", online)
            .put("last_seen_at", nowIsoUtc())
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/profiles?id=eq.${enc(userId)}")
            .supabaseHeaders(accessToken)
            .patch(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    // ---------- LISTINGS (Default ALL municipalities — optional filter only) ----------

    suspend fun fetchListings(
        sinceIso: String = "",
        commune: String? = null,
        category: String? = null,
        limit: Int = 50,
        offset: Int = 0,
        accessToken: String? = null
    ): ApiResult<List<Listing>> {
        val sb = StringBuilder("$baseUrl/rest/v1/listings?select=*,author:profiles(full_name,avatar_url,commune,craft,phone,facebook_url,instagram_url,is_online,liveness_verified,rating_avg)")
        sb.append("&is_deleted=eq.false")
        if (!commune.isNullOrBlank()) sb.append("&commune=eq.${enc(commune)}")
        if (!category.isNullOrBlank()) sb.append("&category=eq.${enc(category)}")
        if (sinceIso.isNotBlank()) sb.append("&updated_at=gt.${enc(sinceIso)}")
        sb.append("&order=created_at.desc&limit=$limit&offset=$offset")
        val req = Request.Builder().url(sb.toString()).supabaseHeaders(accessToken).get().build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> ApiResult.Success(parseListings(r.data))
        }
    }

    suspend fun upsertListing(listing: Listing, accessToken: String): ApiResult<Listing> {
        val body = JSONObject()
            .put("id", listing.id)
            .put("author_id", listing.authorId)
            .put("type", listing.type.raw)
            .put("title", listing.title)
            .put("description", listing.description)
            .put("category", listing.category)
            .put("commune", listing.commune)
            .put("price_label", listing.priceLabel)
            .put("media_url", listing.mediaUrl)
            .put("media_type", listing.mediaType.raw)
            .put("media_verification_status", listing.mediaVerificationStatus.raw)
            .put("is_real_media_pledged", listing.isRealMediaPledged)
            .put("facebook_url", listing.facebookUrl)
            .put("instagram_url", listing.instagramUrl)
            .put("is_deleted", false)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/listings?on_conflict=id")
            .supabaseHeaders(accessToken)
            .header("Prefer", "resolution=merge-duplicates,return=representation")
            .post(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val arr = JSONArray(r.data)
                if (arr.length() > 0) {
                    val o = arr.getJSONObject(0)
                    ApiResult.Success(listing.copy(updatedAt = o.optString("updated_at", listing.updatedAt), syncState = SyncState.SYNCED))
                } else ApiResult.Success(listing.copy(syncState = SyncState.SYNCED))
            }
        }
    }

    suspend fun deleteListing(listingId: String, accessToken: String): ApiResult<Unit> {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/listings?id=eq.${enc(listingId)}")
            .supabaseHeaders(accessToken)
            .delete()
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    suspend fun setListingLike(listingId: String, userId: String, liked: Boolean, accessToken: String): ApiResult<Unit> {
        val req = if (liked) {
            val body = JSONObject()
                .put("listing_id", listingId)
                .put("user_id", userId)
                .toString()
            Request.Builder()
                .url("$baseUrl/rest/v1/listing_likes?on_conflict=listing_id,user_id")
                .supabaseHeaders(accessToken)
                .header("Prefer", "resolution=merge-duplicates")
                .post(body.toRequestBody(jsonType))
                .build()
        } else {
            Request.Builder()
                .url("$baseUrl/rest/v1/listing_likes?listing_id=eq.${enc(listingId)}&user_id=eq.${enc(userId)}")
                .supabaseHeaders(accessToken)
                .delete()
                .build()
        }
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    // ---------- COMMENTS ----------

    suspend fun fetchComments(listingId: String, accessToken: String? = null): ApiResult<List<CommentItem>> {
        val url = "$baseUrl/rest/v1/comments?select=*,author:profiles(full_name,avatar_url)&listing_id=eq.${enc(listingId)}&is_deleted=eq.false&order=created_at.asc"
        val req = Request.Builder().url(url).supabaseHeaders(accessToken).get().build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val arr = JSONArray(r.data)
                val out = mutableListOf<CommentItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val author = o.optJSONObject("author")
                    out.add(
                        CommentItem(
                            id = o.optString("id"),
                            listingId = o.optString("listing_id"),
                            authorId = o.optString("author_id"),
                            authorName = author?.optString("full_name").orEmpty().ifBlank { "مستخدم" },
                            authorAvatarUrl = author?.optString("avatar_url").orEmpty(),
                            replyToCommentId = o.optString("reply_to_comment_id").takeIf { it.isNotBlank() && it != "null" },
                            body = o.optString("body"),
                            likesCount = o.optInt("likes_count", 0),
                            createdAt = o.optString("created_at"),
                            updatedAt = o.optString("updated_at"),
                            syncState = SyncState.SYNCED
                        )
                    )
                }
                ApiResult.Success(out)
            }
        }
    }

    suspend fun insertComment(comment: CommentItem, accessToken: String): ApiResult<Unit> {
        val body = JSONObject()
            .put("id", comment.id)
            .put("listing_id", comment.listingId)
            .put("author_id", comment.authorId)
            .put("body", comment.body)
        if (!comment.replyToCommentId.isNullOrBlank()) {
            body.put("reply_to_comment_id", comment.replyToCommentId)
        }
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/comments?on_conflict=id")
            .supabaseHeaders(accessToken)
            .header("Prefer", "resolution=merge-duplicates")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    suspend fun deleteComment(commentId: String, accessToken: String): ApiResult<Unit> {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/comments?id=eq.${enc(commentId)}")
            .supabaseHeaders(accessToken)
            .delete()
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    // ---------- REVIEWS ----------

    suspend fun fetchReviews(artisanId: String, accessToken: String? = null): ApiResult<List<ReviewItem>> {
        val url = "$baseUrl/rest/v1/reviews?select=*,reviewer:profiles!reviews_reviewer_id_fkey(full_name)&artisan_id=eq.${enc(artisanId)}&order=created_at.desc"
        val req = Request.Builder().url(url).supabaseHeaders(accessToken).get().build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val arr = JSONArray(r.data)
                val out = mutableListOf<ReviewItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val rev = o.optJSONObject("reviewer")
                    out.add(
                        ReviewItem(
                            id = o.optString("id"),
                            artisanId = o.optString("artisan_id"),
                            reviewerId = o.optString("reviewer_id"),
                            reviewerName = rev?.optString("full_name").orEmpty().ifBlank { "زبون" },
                            rating = o.optInt("rating", 5),
                            reason = o.optString("reason"),
                            comment = o.optString("comment"),
                            artisanReply = o.optString("artisan_reply"),
                            createdAt = o.optString("created_at"),
                            updatedAt = o.optString("updated_at"),
                            syncState = SyncState.SYNCED
                        )
                    )
                }
                ApiResult.Success(out)
            }
        }
    }

    suspend fun upsertReview(review: ReviewItem, accessToken: String): ApiResult<Unit> {
        val body = JSONObject()
            .put("artisan_id", review.artisanId)
            .put("reviewer_id", review.reviewerId)
            .put("rating", review.rating)
            .put("reason", review.reason)
            .put("comment", review.comment)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/reviews?on_conflict=artisan_id,reviewer_id")
            .supabaseHeaders(accessToken)
            .header("Prefer", "resolution=merge-duplicates")
            .post(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    suspend fun updateReviewReply(reviewId: String, replyText: String, accessToken: String): ApiResult<Unit> {
        val body = JSONObject().put("artisan_reply", replyText.trim()).toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/reviews?id=eq.${enc(reviewId)}")
            .supabaseHeaders(accessToken)
            .patch(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    // ---------- BLOCKS ----------

    suspend fun fetchBlocks(userId: String, accessToken: String): ApiResult<List<Pair<String, String>>> {
        val url = "$baseUrl/rest/v1/blocks?select=blocker_id,blocked_id&or=(blocker_id.eq.${enc(userId)},blocked_id.eq.${enc(userId)})"
        val req = Request.Builder().url(url).supabaseHeaders(accessToken).get().build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val arr = JSONArray(r.data)
                val out = mutableListOf<Pair<String, String>>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out.add(o.optString("blocker_id") to o.optString("blocked_id"))
                }
                ApiResult.Success(out)
            }
        }
    }

    suspend fun insertBlock(blockerId: String, blockedId: String, accessToken: String): ApiResult<Unit> {
        val body = JSONObject().put("blocker_id", blockerId).put("blocked_id", blockedId).toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/blocks?on_conflict=blocker_id,blocked_id")
            .supabaseHeaders(accessToken)
            .header("Prefer", "resolution=merge-duplicates")
            .post(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    suspend fun deleteBlock(blockerId: String, blockedId: String, accessToken: String): ApiResult<Unit> {
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/blocks?blocker_id=eq.${enc(blockerId)}&blocked_id=eq.${enc(blockedId)}")
            .supabaseHeaders(accessToken)
            .delete()
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    // ---------- THREADS & MESSAGES ----------

    suspend fun fetchThreads(userId: String, accessToken: String): ApiResult<List<JSONObject>> {
        val url = "$baseUrl/rest/v1/threads?select=*&or=(user_a.eq.${enc(userId)},user_b.eq.${enc(userId)})&order=last_message_at.desc"
        val req = Request.Builder().url(url).supabaseHeaders(accessToken).get().build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val arr = JSONArray(r.data)
                ApiResult.Success(List(arr.length()) { arr.getJSONObject(it) })
            }
        }
    }

    suspend fun ensureThread(userOne: String, userTwo: String, accessToken: String): ApiResult<String> {
        val (a, b) = if (userOne < userTwo) userOne to userTwo else userTwo to userOne
        val body = JSONObject().put("user_a", a).put("user_b", b).toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/threads?on_conflict=user_a,user_b")
            .supabaseHeaders(accessToken)
            .header("Prefer", "resolution=merge-duplicates,return=representation")
            .post(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val arr = JSONArray(r.data)
                if (arr.length() > 0) ApiResult.Success(arr.getJSONObject(0).optString("id"))
                else ApiResult.Error("تعذر إنشاء المحادثة")
            }
        }
    }

    suspend fun fetchMessages(threadId: String, accessToken: String): ApiResult<List<ChatMessage>> {
        val url = "$baseUrl/rest/v1/messages?select=*&thread_id=eq.${enc(threadId)}&order=created_at.asc&limit=150"
        val req = Request.Builder().url(url).supabaseHeaders(accessToken).get().build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> {
                val arr = JSONArray(r.data)
                val out = mutableListOf<ChatMessage>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out.add(
                        ChatMessage(
                            id = o.optString("id"),
                            threadId = o.optString("thread_id"),
                            senderId = o.optString("sender_id"),
                            receiverId = o.optString("receiver_id"),
                            type = MessageType.fromRaw(o.optString("type")),
                            text = o.optString("text"),
                            audioUrl = o.optString("audio_url"),
                            audioDurationMs = o.optInt("audio_duration_ms", 0),
                            lat = if (o.isNull("lat")) null else o.optDouble("lat"),
                            lng = if (o.isNull("lng")) null else o.optDouble("lng"),
                            locationLabel = o.optString("location_label"),
                            imageUrl = o.optString("image_url"),
                            deletedForEveryone = o.optBoolean("deleted_for_everyone", false),
                            createdAt = o.optString("created_at"),
                            updatedAt = o.optString("updated_at"),
                            syncState = SyncState.SYNCED
                        )
                    )
                }
                ApiResult.Success(out)
            }
        }
    }

    suspend fun insertMessage(msg: ChatMessage, accessToken: String): ApiResult<Unit> {
        val body = JSONObject()
            .put("id", msg.id)
            .put("thread_id", msg.threadId)
            .put("sender_id", msg.senderId)
            .put("receiver_id", msg.receiverId)
            .put("type", msg.type.raw)
            .put("text", msg.text)
            .put("audio_url", msg.audioUrl)
            .put("audio_duration_ms", msg.audioDurationMs)
            .put("location_label", msg.locationLabel)
            .put("image_url", msg.imageUrl)
        if (msg.lat != null && msg.lng != null) {
            body.put("lat", msg.lat).put("lng", msg.lng)
        }
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/messages?on_conflict=id")
            .supabaseHeaders(accessToken)
            .header("Prefer", "resolution=merge-duplicates")
            .post(body.toString().toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> {
                val preview = when (msg.type) {
                    MessageType.VOICE -> "رسالة صوتية"
                    MessageType.LOCATION -> "موقع جغرافي"
                    MessageType.IMAGE -> "صورة"
                    MessageType.TEXT -> msg.text.take(80)
                }
                val tBody = JSONObject()
                    .put("last_message_text", preview)
                    .put("last_message_at", nowIsoUtc())
                    .toString()
                val tReq = Request.Builder()
                    .url("$baseUrl/rest/v1/threads?id=eq.${enc(msg.threadId)}")
                    .supabaseHeaders(accessToken)
                    .patch(tBody.toRequestBody(jsonType))
                    .build()
                executeJson(tReq)
                ApiResult.Success(Unit)
            }
            is ApiResult.Error -> r
        }
    }

    suspend fun markMessageDeletedEveryone(messageId: String, accessToken: String): ApiResult<Unit> {
        val body = JSONObject()
            .put("deleted_for_everyone", true)
            .put("text", "")
            .put("audio_url", "")
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/rest/v1/messages?id=eq.${enc(messageId)}")
            .supabaseHeaders(accessToken)
            .patch(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> r
        }
    }

    // ---------- STORAGE (avatars, listing-media, voice-notes) ----------

    suspend fun uploadBinary(
        bucket: String,
        objectPath: String,
        bytes: ByteArray,
        contentType: String,
        accessToken: String
    ): ApiResult<String> {
        val safePath = objectPath.trimStart('/')
        val req = Request.Builder()
            .url("$baseUrl/storage/v1/object/$bucket/$safePath")
            .supabaseHeaders(accessToken)
            .header("x-upsert", "true")
            .post(bytes.toRequestBody(contentType.toMediaType()))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> ApiResult.Success("$baseUrl/storage/v1/object/public/$bucket/$safePath")
        }
    }

    // ---------- OPTIONAL EDGE FUNCTION: verify-photo ----------

    suspend fun invokeVerifyPhoto(
        imageUrl: String?,
        width: Int,
        height: Int,
        exifSoftware: String,
        hasCameraMetadata: Boolean,
        edgeVariance: Double,
        smoothingRatio: Double,
        accessToken: String?
    ): ApiResult<PhotoVerificationResult> {
        val body = JSONObject()
            .put("imageUrl", imageUrl ?: "")
            .put("width", width)
            .put("height", height)
            .put("exifSoftware", exifSoftware)
            .put("hasCameraMetadata", hasCameraMetadata)
            .put("localEdgeVariance", edgeVariance)
            .put("localSmoothingRatio", smoothingRatio)
            .toString()
        val req = Request.Builder()
            .url("$baseUrl/functions/v1/verify-photo")
            .supabaseHeaders(accessToken)
            .post(body.toRequestBody(jsonType))
            .build()
        return when (val r = executeJson(req)) {
            is ApiResult.Error -> r
            is ApiResult.Success -> try {
                val o = JSONObject(r.data)
                val status = VerificationStatus.fromRaw(o.optString("status"))
                val reason = o.optString("reason")
                val confidence = o.optDouble("confidence", 0.5)
                ApiResult.Success(
                    PhotoVerificationResult(
                        status = status,
                        noteAr = reason.ifBlank { "تم الفحص الخادمي للصورة." },
                        noteFr = reason.ifBlank { "Vérification serveur terminée." },
                        confidence = confidence,
                        source = "edge_function",
                        exifSoftware = exifSoftware,
                        hasCameraMetadata = hasCameraMetadata,
                        edgeVariance = edgeVariance,
                        smoothingRatio = smoothingRatio
                    )
                )
            } catch (e: Exception) {
                ApiResult.Error("تعذر قراءة رد دالة التحقق")
            }
        }
    }

    // ---------- JSON parsers ----------

    private fun parseProfiles(raw: String): List<UserProfile> {
        val arr = JSONArray(raw)
        val out = mutableListOf<UserProfile>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                UserProfile(
                    id = o.optString("id"),
                    fullName = o.optString("full_name"),
                    email = o.optString("email"),
                    phone = o.optString("phone"),
                    role = UserRole.fromRaw(o.optString("role")),
                    commune = o.optString("commune", "البويرة"),
                    craft = o.optString("craft"),
                    bio = o.optString("bio"),
                    avatarUrl = o.optString("avatar_url"),
                    avatarVerificationStatus = VerificationStatus.fromRaw(o.optString("avatar_verification_status")),
                    avatarVerificationNote = o.optString("avatar_verification_note"),
                    livenessVerified = o.optBoolean("liveness_verified", false),
                    facebookUrl = o.optString("facebook_url"),
                    instagramUrl = o.optString("instagram_url"),
                    isOnline = o.optBoolean("is_online", false),
                    lastSeenAt = parseIsoMillis(o.optString("last_seen_at")),
                    ratingAvg = o.optDouble("rating_avg", 0.0),
                    ratingCount = o.optInt("rating_count", 0),
                    badReviewCount = o.optInt("bad_review_count", 0),
                    defenseDeadlineAt = o.optString("defense_deadline_at").takeIf { it.isNotBlank() && it != "null" }?.let { parseIsoMillis(it) },
                    defenseStatement = o.optString("defense_statement"),
                    banStatus = BanStatus.fromRaw(o.optString("ban_status")),
                    banUntil = o.optString("ban_until").takeIf { it.isNotBlank() && it != "null" }?.let { parseIsoMillis(it) },
                    updatedAt = o.optString("updated_at"),
                    syncState = SyncState.SYNCED
                )
            )
        }
        return out
    }

    private fun parseListings(raw: String): List<Listing> {
        val arr = JSONArray(raw)
        val out = mutableListOf<Listing>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val author = o.optJSONObject("author")
            out.add(
                Listing(
                    id = o.optString("id"),
                    authorId = o.optString("author_id"),
                    authorName = author?.optString("full_name").orEmpty().ifBlank { "حرفي" },
                    authorAvatarUrl = author?.optString("avatar_url").orEmpty(),
                    authorCommune = author?.optString("commune").orEmpty().ifBlank { o.optString("commune", "البويرة") },
                    authorCraft = author?.optString("craft").orEmpty().ifBlank { o.optString("category") },
                    authorPhone = author?.optString("phone").orEmpty(),
                    authorFacebook = author?.optString("facebook_url").orEmpty(),
                    authorInstagram = author?.optString("instagram_url").orEmpty(),
                    authorIsOnline = author?.optBoolean("is_online", false) ?: false,
                    authorLivenessVerified = author?.optBoolean("liveness_verified", false) ?: false,
                    authorRatingAvg = author?.optDouble("rating_avg", 0.0) ?: 0.0,
                    type = ListingType.fromRaw(o.optString("type")),
                    title = o.optString("title"),
                    description = o.optString("description"),
                    category = o.optString("category"),
                    commune = o.optString("commune", "البويرة"),
                    priceLabel = o.optString("price_label"),
                    mediaUrl = o.optString("media_url"),
                    mediaType = MediaType.fromRaw(o.optString("media_type")),
                    mediaVerificationStatus = VerificationStatus.fromRaw(o.optString("media_verification_status")),
                    isRealMediaPledged = o.optBoolean("is_real_media_pledged", false),
                    facebookUrl = o.optString("facebook_url"),
                    instagramUrl = o.optString("instagram_url"),
                    likesCount = o.optInt("likes_count", 0),
                    commentsCount = o.optInt("comments_count", 0),
                    createdAt = o.optString("created_at"),
                    updatedAt = o.optString("updated_at"),
                    syncState = SyncState.SYNCED
                )
            )
        }
        return out
    }

    companion object {
        fun nowIsoUtc(): String {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
            return sdf.format(java.util.Date())
        }

        fun parseIsoMillis(iso: String?): Long {
            if (iso.isNullOrBlank() || iso == "null") return 0L
            return try {
                val clean = iso.replace(Regex("\\.\\d+"), "").replace("+00:00", "Z")
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
                sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                sdf.parse(clean)?.time ?: 0L
            } catch (_: Exception) {
                0L
            }
        }
    }
}
