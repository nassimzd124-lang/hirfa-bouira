package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.*

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val role: String,
    val commune: String,
    val craft: String,
    val bio: String,
    val avatarUrl: String,
    val avatarVerificationStatus: String,
    val avatarVerificationNote: String,
    val livenessVerified: Boolean,
    val facebookUrl: String,
    val instagramUrl: String,
    val isOnline: Boolean,
    val lastSeenAt: Long,
    val ratingAvg: Double,
    val ratingCount: Int,
    val badReviewCount: Int,
    val defenseDeadlineAt: Long?,
    val defenseStatement: String,
    val banStatus: String,
    val banUntil: Long?,
    val updatedAt: String,
    val syncState: String
) {
    fun toDomain() = UserProfile(
        id = id,
        fullName = fullName,
        email = email,
        phone = phone,
        role = UserRole.fromRaw(role),
        commune = commune,
        craft = craft,
        bio = bio,
        avatarUrl = avatarUrl,
        avatarVerificationStatus = VerificationStatus.fromRaw(avatarVerificationStatus),
        avatarVerificationNote = avatarVerificationNote,
        livenessVerified = livenessVerified,
        facebookUrl = facebookUrl,
        instagramUrl = instagramUrl,
        isOnline = isOnline,
        lastSeenAt = lastSeenAt,
        ratingAvg = ratingAvg,
        ratingCount = ratingCount,
        badReviewCount = badReviewCount,
        defenseDeadlineAt = defenseDeadlineAt,
        defenseStatement = defenseStatement,
        banStatus = BanStatus.fromRaw(banStatus),
        banUntil = banUntil,
        updatedAt = updatedAt,
        syncState = SyncState.fromRaw(syncState)
    )
}

fun UserProfile.toEntity() = ProfileEntity(
    id = id,
    fullName = fullName,
    email = email,
    phone = phone,
    role = role.raw,
    commune = commune,
    craft = craft,
    bio = bio,
    avatarUrl = avatarUrl,
    avatarVerificationStatus = avatarVerificationStatus.raw,
    avatarVerificationNote = avatarVerificationNote,
    livenessVerified = livenessVerified,
    facebookUrl = facebookUrl,
    instagramUrl = instagramUrl,
    isOnline = isOnline,
    lastSeenAt = lastSeenAt,
    ratingAvg = ratingAvg,
    ratingCount = ratingCount,
    badReviewCount = badReviewCount,
    defenseDeadlineAt = defenseDeadlineAt,
    defenseStatement = defenseStatement,
    banStatus = banStatus.raw,
    banUntil = banUntil,
    updatedAt = updatedAt,
    syncState = syncState.raw
)

@Entity(tableName = "listings")
data class ListingEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val authorCommune: String,
    val authorCraft: String,
    val authorPhone: String,
    val authorFacebook: String,
    val authorInstagram: String,
    val authorIsOnline: Boolean,
    val authorLivenessVerified: Boolean,
    val authorRatingAvg: Double,
    val type: String,
    val title: String,
    val description: String,
    val category: String,
    val commune: String,
    val priceLabel: String,
    val mediaLocalPath: String,
    val mediaUrl: String,
    val mediaType: String,
    val mediaVerificationStatus: String,
    val isRealMediaPledged: Boolean,
    val facebookUrl: String,
    val instagramUrl: String,
    val likesCount: Int,
    val isLikedByMe: Boolean,
    val commentsCount: Int,
    val createdAt: String,
    val updatedAt: String,
    val syncState: String,
    val isDeleted: Boolean
) {
    fun toDomain() = Listing(
        id = id,
        authorId = authorId,
        authorName = authorName,
        authorAvatarUrl = authorAvatarUrl,
        authorCommune = authorCommune,
        authorCraft = authorCraft,
        authorPhone = authorPhone,
        authorFacebook = authorFacebook,
        authorInstagram = authorInstagram,
        authorIsOnline = authorIsOnline,
        authorLivenessVerified = authorLivenessVerified,
        authorRatingAvg = authorRatingAvg,
        type = ListingType.fromRaw(type),
        title = title,
        description = description,
        category = category,
        commune = commune,
        priceLabel = priceLabel,
        mediaLocalPath = mediaLocalPath,
        mediaUrl = mediaUrl,
        mediaType = MediaType.fromRaw(mediaType),
        mediaVerificationStatus = VerificationStatus.fromRaw(mediaVerificationStatus),
        isRealMediaPledged = isRealMediaPledged,
        facebookUrl = facebookUrl,
        instagramUrl = instagramUrl,
        likesCount = likesCount,
        isLikedByMe = isLikedByMe,
        commentsCount = commentsCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncState = SyncState.fromRaw(syncState)
    )
}

fun Listing.toEntity(isDeleted: Boolean = false) = ListingEntity(
    id = id,
    authorId = authorId,
    authorName = authorName,
    authorAvatarUrl = authorAvatarUrl,
    authorCommune = authorCommune,
    authorCraft = authorCraft,
    authorPhone = authorPhone,
    authorFacebook = authorFacebook,
    authorInstagram = authorInstagram,
    authorIsOnline = authorIsOnline,
    authorLivenessVerified = authorLivenessVerified,
    authorRatingAvg = authorRatingAvg,
    type = type.raw,
    title = title,
    description = description,
    category = category,
    commune = commune,
    priceLabel = priceLabel,
    mediaLocalPath = mediaLocalPath,
    mediaUrl = mediaUrl,
    mediaType = mediaType.raw,
    mediaVerificationStatus = mediaVerificationStatus.raw,
    isRealMediaPledged = isRealMediaPledged,
    facebookUrl = facebookUrl,
    instagramUrl = instagramUrl,
    likesCount = likesCount,
    isLikedByMe = isLikedByMe,
    commentsCount = commentsCount,
    createdAt = createdAt,
    updatedAt = updatedAt,
    syncState = syncState.raw,
    isDeleted = isDeleted
)

@Entity(tableName = "comments")
data class CommentEntity(
    @PrimaryKey val id: String,
    val listingId: String,
    val authorId: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val replyToCommentId: String?,
    val replyToAuthorName: String?,
    val body: String,
    val likesCount: Int,
    val createdAt: String,
    val updatedAt: String,
    val syncState: String
) {
    fun toDomain() = CommentItem(
        id = id,
        listingId = listingId,
        authorId = authorId,
        authorName = authorName,
        authorAvatarUrl = authorAvatarUrl,
        replyToCommentId = replyToCommentId,
        replyToAuthorName = replyToAuthorName,
        body = body,
        likesCount = likesCount,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncState = SyncState.fromRaw(syncState)
    )
}

@Entity(tableName = "reviews")
data class ReviewEntity(
    @PrimaryKey val id: String,
    val artisanId: String,
    val reviewerId: String,
    val reviewerName: String,
    val rating: Int,
    val reason: String,
    val comment: String,
    val artisanReply: String,
    val createdAt: String,
    val updatedAt: String,
    val syncState: String
) {
    fun toDomain() = ReviewItem(
        id = id,
        artisanId = artisanId,
        reviewerId = reviewerId,
        reviewerName = reviewerName,
        rating = rating,
        reason = reason,
        comment = comment,
        artisanReply = artisanReply,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncState = SyncState.fromRaw(syncState)
    )
}

@Entity(tableName = "threads")
data class ThreadEntity(
    @PrimaryKey val id: String,
    val otherUserId: String,
    val otherUserName: String,
    val otherUserAvatarUrl: String,
    val otherUserCommune: String,
    val otherUserCraft: String,
    val otherUserPhone: String,
    val otherUserIsOnline: Boolean,
    val otherUserLastSeenAt: Long,
    val lastMessageText: String,
    val lastMessageAt: String,
    val isBlockedByMe: Boolean,
    val isBlockedByOther: Boolean,
    val updatedAt: String,
    val syncState: String
) {
    fun toDomain() = ChatThread(
        id = id,
        otherUserId = otherUserId,
        otherUserName = otherUserName,
        otherUserAvatarUrl = otherUserAvatarUrl,
        otherUserCommune = otherUserCommune,
        otherUserCraft = otherUserCraft,
        otherUserPhone = otherUserPhone,
        otherUserIsOnline = otherUserIsOnline,
        otherUserLastSeenAt = otherUserLastSeenAt,
        lastMessageText = lastMessageText,
        lastMessageAt = lastMessageAt,
        isBlockedByMe = isBlockedByMe,
        isBlockedByOther = isBlockedByOther,
        updatedAt = updatedAt,
        syncState = SyncState.fromRaw(syncState)
    )
}

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val senderId: String,
    val receiverId: String,
    val type: String,
    val text: String,
    val audioLocalPath: String,
    val audioUrl: String,
    val audioDurationMs: Int,
    val lat: Double?,
    val lng: Double?,
    val locationLabel: String,
    val imageUrl: String,
    val deletedForMe: Boolean,
    val deletedForEveryone: Boolean,
    val createdAt: String,
    val updatedAt: String,
    val syncState: String
) {
    fun toDomain() = ChatMessage(
        id = id,
        threadId = threadId,
        senderId = senderId,
        receiverId = receiverId,
        type = MessageType.fromRaw(type),
        text = text,
        audioLocalPath = audioLocalPath,
        audioUrl = audioUrl,
        audioDurationMs = audioDurationMs,
        lat = lat,
        lng = lng,
        locationLabel = locationLabel,
        imageUrl = imageUrl,
        deletedForMe = deletedForMe,
        deletedForEveryone = deletedForEveryone,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncState = SyncState.fromRaw(syncState)
    )
}

@Entity(tableName = "blocks")
data class BlockEntity(
    @PrimaryKey val blockedId: String,
    val blockedName: String,
    val blockedCommune: String,
    val createdAt: String,
    val syncState: String
) {
    fun toDomain() = BlockedUser(
        blockedId = blockedId,
        blockedName = blockedName,
        blockedCommune = blockedCommune,
        createdAt = createdAt,
        syncState = SyncState.fromRaw(syncState)
    )
}

@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val description: String,
    val category: String,
    val commune: String,
    val priceLabel: String,
    val facebookUrl: String,
    val instagramUrl: String,
    val updatedAt: Long
) {
    fun toDomain() = PostDraft(
        id = id,
        type = ListingType.fromRaw(type),
        title = title,
        description = description,
        category = category,
        commune = commune,
        priceLabel = priceLabel,
        facebookUrl = facebookUrl,
        instagramUrl = instagramUrl,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String, // "profile" | "listing" | "comment" | "review" | "message" | "block"
    val entityId: String,
    val operation: String,  // "upsert" | "delete" | "reply" | "delete_everyone" | "unblock"
    val payloadJson: String,
    val status: String,     // "pending" | "failed" | "synced"
    val retryCount: Int,
    val lastError: String,
    val updatedAt: Long
) {
    fun toDomain() = SyncQueueItem(
        id = id,
        entityType = entityType,
        entityId = entityId,
        operation = operation,
        payloadJson = payloadJson,
        status = SyncState.fromRaw(status),
        retryCount = retryCount,
        lastError = lastError,
        updatedAt = updatedAt
    )
}
