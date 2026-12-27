package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HirfaDao {

    // Profiles
    @Query("SELECT * FROM profiles WHERE banStatus IN ('active', 'under_review') OR id = :myId ORDER BY isOnline DESC, ratingAvg DESC, fullName ASC")
    fun observeAllProfiles(myId: String): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE role = 'artisan' AND banStatus IN ('active', 'under_review') ORDER BY isOnline DESC, ratingAvg DESC")
    fun observeArtisans(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    fun observeProfile(id: String): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    suspend fun getProfile(id: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(items: List<ProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(item: ProfileEntity)

    // Listings
    @Query("SELECT * FROM listings WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeActiveListings(): Flow<List<ListingEntity>>

    @Query("SELECT * FROM listings WHERE isDeleted = 0")
    suspend fun getAllListingsOnce(): List<ListingEntity>

    @Query("SELECT * FROM listings WHERE id = :id LIMIT 1")
    suspend fun getListing(id: String): ListingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertListings(items: List<ListingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertListing(item: ListingEntity)

    @Query("UPDATE listings SET isDeleted = 1, syncState = :syncState WHERE id = :id")
    suspend fun softDeleteListing(id: String, syncState: String)

    // Comments
    @Query("SELECT * FROM comments WHERE listingId = :listingId ORDER BY createdAt ASC")
    fun observeComments(listingId: String): Flow<List<CommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComments(items: List<CommentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComment(item: CommentEntity)

    @Query("DELETE FROM comments WHERE id = :id")
    suspend fun deleteComment(id: String)

    // Reviews
    @Query("SELECT * FROM reviews WHERE artisanId = :artisanId ORDER BY createdAt DESC")
    fun observeReviews(artisanId: String): Flow<List<ReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReviews(items: List<ReviewEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReview(item: ReviewEntity)

    // Threads
    @Query("SELECT * FROM threads ORDER BY lastMessageAt DESC")
    fun observeThreads(): Flow<List<ThreadEntity>>

    @Query("SELECT * FROM threads WHERE id = :id LIMIT 1")
    suspend fun getThread(id: String): ThreadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThreads(items: List<ThreadEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(item: ThreadEntity)

    @Query("DELETE FROM threads WHERE id = :id")
    suspend fun deleteThread(id: String)

    @Query("UPDATE messages SET threadId = :newThreadId WHERE threadId = :oldThreadId")
    suspend fun migrateThreadMessages(oldThreadId: String, newThreadId: String)

    // Messages
    @Query("SELECT * FROM messages WHERE threadId = :threadId AND deletedForMe = 0 ORDER BY createdAt ASC")
    fun observeMessages(threadId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :id LIMIT 1")
    suspend fun getMessage(id: String): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(items: List<MessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(item: MessageEntity)

    @Query("UPDATE messages SET deletedForMe = 1 WHERE id = :id")
    suspend fun markMessageDeletedForMe(id: String)

    @Query("UPDATE messages SET deletedForEveryone = 1, text = '', audioUrl = '', audioLocalPath = '', syncState = :syncState WHERE id = :id")
    suspend fun markMessageDeletedForEveryone(id: String, syncState: String)

    // Blocks
    @Query("SELECT * FROM blocks ORDER BY createdAt DESC")
    fun observeBlocks(): Flow<List<BlockEntity>>

    @Query("SELECT * FROM blocks")
    suspend fun getBlocksOnce(): List<BlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlock(item: BlockEntity)

    @Query("DELETE FROM blocks WHERE blockedId = :blockedId")
    suspend fun deleteBlock(blockedId: String)

    // Drafts
    @Query("SELECT * FROM drafts WHERE id = :id LIMIT 1")
    suspend fun getDraft(id: String = "default_draft"): DraftEntity?

    @Query("SELECT * FROM drafts ORDER BY updatedAt DESC")
    suspend fun getAllDraftsOnce(): List<DraftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDraft(item: DraftEntity)

    @Query("DELETE FROM drafts WHERE id = :id")
    suspend fun deleteDraft(id: String = "default_draft")

    // Sync Queue
    @Query("SELECT * FROM sync_queue WHERE status IN ('pending', 'failed') ORDER BY updatedAt ASC")
    suspend fun getPendingOrFailedQueue(): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'pending'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'failed'")
    fun observeFailedCount(): Flow<Int>

    @Query("SELECT * FROM sync_queue ORDER BY updatedAt DESC LIMIT 50")
    suspend fun getRecentQueueOnce(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncQueueEntity): Long

    @Query("UPDATE sync_queue SET status = :status, retryCount = :retryCount, lastError = :lastError, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateQueueItem(id: Long, status: String, retryCount: Int, lastError: String, updatedAt: Long)

    @Query("UPDATE sync_queue SET status = 'pending', lastError = '' WHERE status = 'failed'")
    suspend fun resetFailedToPending()

    @Query("DELETE FROM sync_queue WHERE status = 'synced'")
    suspend fun pruneSyncedQueue()

    @Query("DELETE FROM threads")
    suspend fun clearThreads()

    @Query("DELETE FROM messages")
    suspend fun clearMessages()

    @Query("DELETE FROM blocks")
    suspend fun clearBlocks()
}
