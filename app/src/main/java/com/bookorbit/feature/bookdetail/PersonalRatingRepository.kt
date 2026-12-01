package com.bookorbit.feature.bookdetail

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.db.PendingPersonalRating
import com.bookorbit.core.db.PendingPersonalRatingDao
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.sync.SyncScheduler
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class PersonalRatingRepository
@Inject
constructor(
    private val api: ApiService,
    private val dao: PendingPersonalRatingDao,
    private val session: SessionManager,
    private val scheduler: SyncScheduler,
    private val capabilitiesStore: RatingCapabilitiesStore,
) {
    private val writes = Mutex()
    private val clock = AtomicLong()

    private fun owner(): Pair<String, Int>? {
        val server = session.serverUrl ?: return null
        val user = session.currentUser ?: return null
        return server to user.id
    }

    suspend fun capabilities(): AppInfo {
        val current = owner() ?: throw IllegalStateException("No signed-in account")
        return try {
            val info = api.getAppInfo()
            if (owner() != current) throw CancellationException("Account changed")
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                capabilitiesStore.save(current, info)
            }
            info
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (owner() != current) throw CancellationException("Account changed")
            val offline =
                e is java.io.IOException || e is retrofit2.HttpException && e.code() >= 500
            if (offline)
                capabilitiesStore.load(current)?.let {
                    return it
                }
            throw e
        }
    }

    suspend fun save(
        bookId: Int,
        rating: Double?,
        halfStars: Boolean,
        expectedOwner: Pair<String, Int>? = owner(),
    ) =
        writes.withLock {
            require(validPersonalRating(rating, halfStars))
            val current = owner() ?: return@withLock
            if (current != expectedOwner) throw CancellationException("Account changed")
            val entry =
                PendingPersonalRating(
                    current.first,
                    current.second,
                    bookId,
                    rating,
                    clock.updateAndGet { maxOf(System.currentTimeMillis(), it + 1) },
                )
            dao.upsert(entry)
            if (!upload(entry, true)) scheduler.schedule()
        }

    suspend fun overlay(book: BookDetail): BookDetail {
        val current = owner() ?: return book
        val pending = dao.get(current.first, current.second, book.id) ?: return book
        return book.copy(rating = pending.rating, ratingExact = pending.rating)
    }

    private suspend fun upload(
        entry: PendingPersonalRating,
        reportRejection: Boolean = false,
    ): Boolean {
        if (owner() != (entry.serverUrl to entry.userId)) return false
        return try {
            api.setPersonalRating(entry.bookId, PersonalRatingRequest(entry.rating))
            dao.acknowledge(entry.serverUrl, entry.userId, entry.bookId, entry.updatedAt)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            if (e.code() in 400..499 && e.code() !in listOf(401, 408, 429)) {
                dao.acknowledge(entry.serverUrl, entry.userId, entry.bookId, entry.updatedAt)
                if (reportRejection) throw e
                true
            } else false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun flushPending(): Boolean =
        writes.withLock {
            val current = owner() ?: return@withLock false
            repeat(8) {
                val batch = dao.batch(current.first, current.second)
                if (batch.isEmpty()) return@withLock false
                for (entry in batch) if (!upload(entry)) return@withLock true
            }
            dao.batch(current.first, current.second).isNotEmpty()
        }
}
