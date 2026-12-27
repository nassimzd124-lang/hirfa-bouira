package com.example.data

enum class SyncState(val raw: String) {
    SYNCED("synced"),
    PENDING("pending"),
    FAILED("failed");

    companion object {
        fun fromRaw(raw: String?): SyncState = when (raw) {
            "pending" -> PENDING
            "failed" -> FAILED
            else -> SYNCED
        }
    }
}

enum class VerificationStatus(val raw: String) {
    NONE("none"),
    VERIFIED("verified"),
    NEEDS_REVIEW("needs_review"),
    REJECTED_AI("rejected_ai");

    companion object {
        fun fromRaw(raw: String?): VerificationStatus = when (raw) {
            "verified" -> VERIFIED
            "needs_review" -> NEEDS_REVIEW
            "rejected_ai" -> REJECTED_AI
            else -> NONE
        }
    }
}

enum class BanStatus(val raw: String) {
    ACTIVE("active"),
    UNDER_REVIEW("under_review"),
    TEMP_BANNED("temp_banned"),
    PERM_BANNED("perm_banned");

    companion object {
        fun fromRaw(raw: String?): BanStatus = when (raw) {
            "under_review" -> UNDER_REVIEW
            "temp_banned" -> TEMP_BANNED
            "perm_banned" -> PERM_BANNED
            else -> ACTIVE
        }
    }
}

enum class UserRole(val raw: String) {
    CUSTOMER("customer"),
    ARTISAN("artisan");

    companion object {
        fun fromRaw(raw: String?): UserRole = if (raw == "artisan") ARTISAN else CUSTOMER
    }
}

enum class ListingType(val raw: String) {
    SHOWCASE("showcase"),
    REQUEST("request");

    companion object {
        fun fromRaw(raw: String?): ListingType = if (raw == "request") REQUEST else SHOWCASE
    }
}

enum class MediaType(val raw: String) {
    NONE("none"),
    PHOTO("photo"),
    VIDEO("video");

    companion object {
        fun fromRaw(raw: String?): MediaType = when (raw) {
            "photo" -> PHOTO
            "video" -> VIDEO
            else -> NONE
        }
    }
}

enum class MessageType(val raw: String) {
    TEXT("text"),
    VOICE("voice"),
    LOCATION("location"),
    IMAGE("image");

    companion object {
        fun fromRaw(raw: String?): MessageType = when (raw) {
            "voice" -> VOICE
            "location" -> LOCATION
            "image" -> IMAGE
            else -> TEXT
        }
    }
}

data class AuthSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val isOfflineGuest: Boolean = false
)

data class UserProfile(
    val id: String,
    val fullName: String,
    val email: String,
    val phone: String = "",
    val role: UserRole = UserRole.CUSTOMER,
    val commune: String = "البويرة",
    val craft: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val avatarVerificationStatus: VerificationStatus = VerificationStatus.NONE,
    val avatarVerificationNote: String = "",
    val livenessVerified: Boolean = false,
    val facebookUrl: String = "",
    val instagramUrl: String = "",
    val isOnline: Boolean = false,
    val lastSeenAt: Long = System.currentTimeMillis(),
    val ratingAvg: Double = 0.0,
    val ratingCount: Int = 0,
    val badReviewCount: Int = 0,
    val defenseDeadlineAt: Long? = null,
    val defenseStatement: String = "",
    val banStatus: BanStatus = BanStatus.ACTIVE,
    val banUntil: Long? = null,
    val updatedAt: String = "",
    val syncState: SyncState = SyncState.SYNCED
)

data class Listing(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorAvatarUrl: String = "",
    val authorCommune: String = "البويرة",
    val authorCraft: String = "",
    val authorPhone: String = "",
    val authorFacebook: String = "",
    val authorInstagram: String = "",
    val authorIsOnline: Boolean = false,
    val authorLivenessVerified: Boolean = false,
    val authorRatingAvg: Double = 0.0,
    val type: ListingType = ListingType.SHOWCASE,
    val title: String,
    val description: String,
    val category: String,
    val commune: String,
    val priceLabel: String = "",
    val mediaLocalPath: String = "",
    val mediaUrl: String = "",
    val mediaType: MediaType = MediaType.NONE,
    val mediaVerificationStatus: VerificationStatus = VerificationStatus.NONE,
    val isRealMediaPledged: Boolean = false,
    val facebookUrl: String = "",
    val instagramUrl: String = "",
    val likesCount: Int = 0,
    val isLikedByMe: Boolean = false,
    val commentsCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
    val syncState: SyncState = SyncState.SYNCED
) {
    val displayMedia: String get() = mediaUrl.ifBlank { mediaLocalPath }
}

data class CommentItem(
    val id: String,
    val listingId: String,
    val authorId: String,
    val authorName: String,
    val authorAvatarUrl: String = "",
    val replyToCommentId: String? = null,
    val replyToAuthorName: String? = null,
    val body: String,
    val likesCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
    val syncState: SyncState = SyncState.SYNCED
)

data class ReviewItem(
    val id: String,
    val artisanId: String,
    val reviewerId: String,
    val reviewerName: String,
    val rating: Int,
    val reason: String = "",
    val comment: String = "",
    val artisanReply: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val syncState: SyncState = SyncState.SYNCED
)

data class ChatThread(
    val id: String,
    val otherUserId: String,
    val otherUserName: String,
    val otherUserAvatarUrl: String = "",
    val otherUserCommune: String = "البويرة",
    val otherUserCraft: String = "",
    val otherUserPhone: String = "",
    val otherUserIsOnline: Boolean = false,
    val otherUserLastSeenAt: Long = 0L,
    val lastMessageText: String = "",
    val lastMessageAt: String = "",
    val isBlockedByMe: Boolean = false,
    val isBlockedByOther: Boolean = false,
    val updatedAt: String = "",
    val syncState: SyncState = SyncState.SYNCED
)

data class ChatMessage(
    val id: String,
    val threadId: String,
    val senderId: String,
    val receiverId: String,
    val type: MessageType = MessageType.TEXT,
    val text: String = "",
    val audioLocalPath: String = "",
    val audioUrl: String = "",
    val audioDurationMs: Int = 0,
    val lat: Double? = null,
    val lng: Double? = null,
    val locationLabel: String = "",
    val imageUrl: String = "",
    val deletedForMe: Boolean = false,
    val deletedForEveryone: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = "",
    val syncState: SyncState = SyncState.SYNCED
) {
    val playableAudio: String get() = audioLocalPath.ifBlank { audioUrl }
}

data class BlockedUser(
    val blockedId: String,
    val blockedName: String,
    val blockedCommune: String = "",
    val createdAt: String = "",
    val syncState: SyncState = SyncState.SYNCED
)

data class PostDraft(
    val id: String = "default_draft",
    val type: ListingType = ListingType.SHOWCASE,
    val title: String = "",
    val description: String = "",
    val category: String = "plumbing",
    val commune: String = "البويرة",
    val priceLabel: String = "",
    val facebookUrl: String = "",
    val instagramUrl: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class SyncQueueItem(
    val id: Long,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payloadJson: String,
    val status: SyncState,
    val retryCount: Int,
    val lastError: String,
    val updatedAt: Long
)

data class SyncSummary(
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val lastSyncTime: String = "",
    val lastError: String = ""
)

data class PhotoVerificationResult(
    val status: VerificationStatus,
    val noteAr: String,
    val noteFr: String,
    val confidence: Double,
    val source: String, // "local" | "edge_function"
    val exifSoftware: String = "",
    val hasCameraMetadata: Boolean = false,
    val edgeVariance: Double = 0.0,
    val smoothingRatio: Double = 0.0
) {
    fun note(lang: AppLanguage): String = if (lang == AppLanguage.FR) noteFr else noteAr
}
