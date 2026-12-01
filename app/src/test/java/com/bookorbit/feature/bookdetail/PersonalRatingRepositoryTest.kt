package com.bookorbit.feature.bookdetail

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.db.*
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.sync.SyncScheduler
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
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
        val repo = PersonalRatingRepository(api, dao, session, scheduler, mockk(relaxed = true))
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

    @Test
    fun expiredSessionRetainsQueueWhileForbiddenRatingIsReported() = runTest {
        for (code in listOf(401, 403)) {
            val api = mockk<ApiService>()
            val dao = mockk<PendingPersonalRatingDao>(relaxed = true)
            val scheduler = mockk<SyncScheduler>(relaxed = true)
            val session =
                mockk<SessionManager> {
                    every { serverUrl } returns "https://fixture.invalid"
                    every { currentUser } returns AuthUser(3, "fixture")
                }
            coEvery { api.setPersonalRating(any(), any()) } throws
                retrofit2.HttpException(
                    retrofit2.Response.error<BookDetail>(code, "rejected".toResponseBody())
                )
            val outcome = runCatching {
                PersonalRatingRepository(api, dao, session, scheduler, mockk(relaxed = true))
                    .save(7, 3.5, true)
            }
            if (code == 401) {
                assertTrue(outcome.isSuccess)
                coVerify(exactly = 0) { dao.acknowledge(any(), any(), any(), any()) }
                verify { scheduler.schedule() }
            } else {
                assertTrue(outcome.isFailure)
                coVerify(exactly = 1) { dao.acknowledge(any(), any(), any(), any()) }
                verify(exactly = 0) { scheduler.schedule() }
            }
        }
    }

    @Test
    fun offlineCapabilitiesStayWithinOriginalAccountAndFreshResponseReplacesThem() = runTest {
        val api = mockk<ApiService>()
        val store = mockk<RatingCapabilitiesStore>(relaxed = true)
        var user = AuthUser(3, "fixture")
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns "https://fixture.invalid"
                every { currentUser } answers { user }
            }
        val repo =
            PersonalRatingRepository(
                api,
                mockk(relaxed = true),
                session,
                mockk(relaxed = true),
                store,
            )
        val cached =
            AppInfo("3.11.0", features = listOf("personal-book-rating", "half-star-ratings"))
        every { store.load("https://fixture.invalid" to 3) } returns cached
        coEvery { api.getAppInfo() } throws java.io.IOException("offline")
        assertTrue(repo.capabilities().supportsHalfStarRatings())
        user = AuthUser(4, "other")
        every { store.load("https://fixture.invalid" to 4) } returns null
        assertTrue(runCatching { repo.capabilities() }.isFailure)
        coEvery { api.getAppInfo() } returns AppInfo("3.10.0")
        assertFalse(repo.capabilities().supportsPersonalRatings())
        verify { store.save("https://fixture.invalid" to 4, AppInfo("3.10.0")) }
    }
}
