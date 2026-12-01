package com.bookorbit.feature.bookdetail

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.db.*
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.sync.SyncScheduler
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PersonalRatingRepositoryTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun fractionalFailureRetainsScopedValueAndRetryAcknowledgesExactWrite() = runTest {
        val api = mockk<ApiService>()
        val dao = mockk<PendingPersonalRatingDao>(relaxed = true)
        val scheduler = mockk<SyncScheduler>(relaxed = true)
        var user: AuthUser? = AuthUser(3, "fixture")
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns "https://fixture.invalid"
                every { currentUser } answers { user }
            }
        val repo = PersonalRatingRepository(api, dao, session, scheduler)
        val saved = slot<PendingPersonalRating>()
        coEvery { dao.upsert(capture(saved)) } just Runs
        coEvery { api.setPersonalRating(any(), any()) } throws java.io.IOException("offline")
        repo.save(7, 3.5, true)
        assertEquals(3.5, saved.captured.rating)
        verify { scheduler.schedule() }
        coEvery { dao.get("https://fixture.invalid", 3, 7) } answers { saved.captured }
        val book = BookDetail(7, 1, "Fixture", "active", "now", rating = 1.0)
        assertEquals(3.5, repo.overlay(book).ratingExact)
        user = AuthUser(4, "other")
        coEvery { dao.get("https://fixture.invalid", 4, 7) } returns null
        assertEquals(1.0, repo.overlay(book).rating)
        user = null
        assertFalse(repo.flushPending())
        user = AuthUser(3, "fixture")
        coEvery { dao.batch("https://fixture.invalid", 3) } returnsMany
            listOf(listOf(saved.captured), emptyList())
        coEvery { api.setPersonalRating(7, PersonalRatingRequest(3.5)) } returns book
        assertFalse(repo.flushPending())
        coVerify { dao.acknowledge("https://fixture.invalid", 3, 7, saved.captured.updatedAt) }
        coVerify(exactly = 2) { api.setPersonalRating(7, PersonalRatingRequest(3.5)) }
    }
}
