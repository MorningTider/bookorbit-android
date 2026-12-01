package com.bookorbit.core.db

import androidx.room.*

@Entity(tableName = "pending_personal_ratings", primaryKeys = ["serverUrl", "userId", "bookId"])
data class PendingPersonalRating(
    val serverUrl: String,
    val userId: Int,
    val bookId: Int,
    val rating: Double?,
    val updatedAt: Long,
)

@Dao
interface PendingPersonalRatingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(value: PendingPersonalRating)

    @Query(
        "SELECT * FROM pending_personal_ratings WHERE serverUrl = :server AND userId = :user AND bookId = :book"
    )
    suspend fun get(server: String, user: Int, book: Int): PendingPersonalRating?

    @Query(
        "SELECT * FROM pending_personal_ratings WHERE serverUrl = :server AND userId = :user ORDER BY updatedAt LIMIT 32"
    )
    suspend fun batch(server: String, user: Int): List<PendingPersonalRating>

    @Query(
        "DELETE FROM pending_personal_ratings WHERE serverUrl = :server AND userId = :user AND bookId = :book AND updatedAt = :stamp"
    )
    suspend fun acknowledge(server: String, user: Int, book: Int, stamp: Long)
}
