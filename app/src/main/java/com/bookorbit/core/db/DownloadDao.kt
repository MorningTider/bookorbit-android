package com.bookorbit.core.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class DownloadStorageSummary(val count: Int, val totalBytes: Long)

data class DownloadListItem(
    val bookId: Int,
    val title: String?,
    val authors: String,
    val format: String?,
    val coverLocalPath: String?,
    val status: String,
    val progress: Float,
    val lastError: String?,
)

@Dao
interface DownloadDao {
    @Query(
        "SELECT bookId, title, authors, format, coverLocalPath, status, progress, lastError FROM downloads WHERE (:kind = 0 OR (:kind = 1 AND isAudiobook = 0) OR (:kind = 2 AND isAudiobook = 1) OR (:kind = 3 AND status = 'FAILED')) ORDER BY downloadedAt DESC, bookId DESC"
    )
    fun pagedList(kind: Int = 0): androidx.paging.PagingSource<Int, DownloadListItem>

    @Query("SELECT COUNT(*) AS count, COALESCE(SUM(sizeBytes), 0) AS totalBytes FROM downloads")
    fun observeStorageSummary(): Flow<DownloadStorageSummary>

    @Query("SELECT bookId FROM downloads ORDER BY bookId LIMIT 32")
    suspend fun deletionBatch(): List<Int>

    @Query("SELECT * FROM downloads ORDER BY downloadedAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE bookId = :bookId")
    fun observe(bookId: Int): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE bookId = :bookId")
    suspend fun get(bookId: Int): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: DownloadEntity)

    @Query("UPDATE downloads SET progress = :progress WHERE bookId = :bookId")
    suspend fun updateProgress(bookId: Int, progress: Float)

    @Query("UPDATE downloads SET status = :status WHERE bookId = :bookId")
    suspend fun updateStatus(bookId: Int, status: String)

    /**
     * Terminal failure: records why, so the UI can show it instead of silently reverting to
     * "Download".
     */
    @Query("UPDATE downloads SET status = :status, lastError = :lastError WHERE bookId = :bookId")
    suspend fun updateFailure(bookId: Int, status: String, lastError: String)

    @Query("DELETE FROM downloads WHERE bookId = :bookId") suspend fun delete(bookId: Int)
}
