package com.example.data

import com.example.data.local.*
import org.json.JSONArray
import org.json.JSONObject

data class BackupRestoreSummary(
    val restoredPrefs: Boolean,
    val restoredDrafts: Int,
    val restoredListings: Int,
    val schemaVersion: Int
)

/**
 * Local JSON Backup & Restore engine.
 * STRICT SECURITY GUARANTEE:
 * - Exports ONLY non-sensitive data: preferences, drafts, cached listings metadata, and sync queue stats.
 * - NEVER exports access tokens, refresh tokens, passwords, emails, or service_role keys.
 * - Validates schemaVersion and rejects payloads containing forbidden secret keys before restoring.
 */
object BackupManager {
    const val SCHEMA_VERSION = 1

    private val FORBIDDEN_KEYS = setOf(
        "password", "access_token", "refresh_token", "accesstoken", "refreshtoken",
        "service_role", "service_role_key", "apikey", "supabase_publishable_key",
        "secret", "authorization", "bearer", "jwt"
    )

    fun buildBackupJson(
        prefs: PrefsStore,
        drafts: List<DraftEntity>,
        listings: List<ListingEntity>,
        queue: List<SyncQueueEntity>
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("app", "hirfa_bouira")
        root.put("exportedAt", System.currentTimeMillis())

        val prefsObj = JSONObject()
            .put("language", prefs.language.code)
            .put("darkMode", prefs.darkMode)
            .put("selectedCommuneFilter", prefs.selectedCommuneFilter ?: "")
        root.put("preferences", prefsObj)

        val draftsArr = JSONArray()
        drafts.forEach { d ->
            draftsArr.put(
                JSONObject()
                    .put("id", d.id)
                    .put("type", d.type)
                    .put("title", d.title)
                    .put("description", d.description)
                    .put("category", d.category)
                    .put("commune", d.commune)
                    .put("priceLabel", d.priceLabel)
                    .put("facebookUrl", d.facebookUrl)
                    .put("instagramUrl", d.instagramUrl)
                    .put("updatedAt", d.updatedAt)
            )
        }
        root.put("drafts", draftsArr)

        val listingsArr = JSONArray()
        listings.take(150).forEach { l ->
            listingsArr.put(
                JSONObject()
                    .put("id", l.id)
                    .put("authorId", l.authorId)
                    .put("authorName", l.authorName)
                    .put("authorCommune", l.authorCommune)
                    .put("type", l.type)
                    .put("title", l.title)
                    .put("description", l.description)
                    .put("category", l.category)
                    .put("commune", l.commune)
                    .put("priceLabel", l.priceLabel)
                    .put("mediaType", l.mediaType)
                    .put("mediaVerificationStatus", l.mediaVerificationStatus)
                    .put("createdAt", l.createdAt)
                    .put("updatedAt", l.updatedAt)
                    .put("syncState", l.syncState)
            )
        }
        root.put("cachedListings", listingsArr)

        val queueMeta = JSONObject()
            .put("pendingCount", queue.count { it.status == "pending" })
            .put("failedCount", queue.count { it.status == "failed" })
            .put("syncedCount", queue.count { it.status == "synced" })
        root.put("syncQueueMetadata", queueMeta)

        return root.toString(2)
    }

    suspend fun validateAndRestore(
        rawJson: String,
        prefs: PrefsStore,
        dao: HirfaDao
    ): Result<BackupRestoreSummary> = runCatching {
        val root = JSONObject(rawJson)
        if (containsForbiddenKey(root)) {
            throw SecurityException("الملف يحتوي على مفاتيح حساسة غير مسموح باستيرادها.")
        }
        val app = root.optString("app")
        val version = root.optInt("schemaVersion", -1)
        if (app != "hirfa_bouira" || version != SCHEMA_VERSION) {
            throw IllegalArgumentException("صيغة أو إصدار ملف النسخ الاحتياطي غير متوافق.")
        }

        var restoredPrefs = false
        root.optJSONObject("preferences")?.let { p ->
            prefs.language = AppLanguage.fromCode(p.optString("language", "ar"))
            prefs.darkMode = p.optBoolean("darkMode", false)
            prefs.selectedCommuneFilter = p.optString("selectedCommuneFilter").takeIf { it.isNotBlank() }
            restoredPrefs = true
        }

        var restoredDrafts = 0
        root.optJSONArray("drafts")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                dao.upsertDraft(
                    DraftEntity(
                        id = o.optString("id", "default_draft"),
                        type = o.optString("type", "showcase"),
                        title = o.optString("title"),
                        description = o.optString("description"),
                        category = o.optString("category", "plumbing"),
                        commune = o.optString("commune", "البويرة"),
                        priceLabel = o.optString("priceLabel"),
                        facebookUrl = o.optString("facebookUrl"),
                        instagramUrl = o.optString("instagramUrl"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                restoredDrafts++
            }
        }

        var restoredListings = 0
        root.optJSONArray("cachedListings")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.optString("id")
                if (id.isNotBlank() && dao.getListing(id) == null) {
                    dao.upsertListing(
                        ListingEntity(
                            id = id,
                            authorId = o.optString("authorId"),
                            authorName = o.optString("authorName"),
                            authorAvatarUrl = "",
                            authorCommune = o.optString("authorCommune", "البويرة"),
                            authorCraft = o.optString("category"),
                            authorPhone = "",
                            authorFacebook = "",
                            authorInstagram = "",
                            authorIsOnline = false,
                            authorLivenessVerified = false,
                            authorRatingAvg = 0.0,
                            type = o.optString("type", "showcase"),
                            title = o.optString("title"),
                            description = o.optString("description"),
                            category = o.optString("category"),
                            commune = o.optString("commune", "البويرة"),
                            priceLabel = o.optString("priceLabel"),
                            mediaLocalPath = "",
                            mediaUrl = "",
                            mediaType = o.optString("mediaType", "none"),
                            mediaVerificationStatus = o.optString("mediaVerificationStatus", "none"),
                            isRealMediaPledged = false,
                            facebookUrl = "",
                            instagramUrl = "",
                            likesCount = 0,
                            isLikedByMe = false,
                            commentsCount = 0,
                            createdAt = o.optString("createdAt"),
                            updatedAt = o.optString("updatedAt"),
                            syncState = o.optString("syncState", "synced"),
                            isDeleted = false
                        )
                    )
                    restoredListings++
                }
            }
        }

        BackupRestoreSummary(restoredPrefs, restoredDrafts, restoredListings, version)
    }

    private fun containsForbiddenKey(node: Any?): Boolean {
        return when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (FORBIDDEN_KEYS.contains(k.lowercase())) return true
                    if (containsForbiddenKey(node.opt(k))) return true
                }
                false
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (containsForbiddenKey(node.opt(i))) return true
                }
                false
            }
            else -> false
        }
    }
}
