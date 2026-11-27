package com.bookorbit.feature.browse

import com.bookorbit.core.model.BookQuery
import com.bookorbit.core.model.BooksPage
import com.bookorbit.core.model.Pagination
import com.bookorbit.core.network.CompatibleApiService
import com.bookorbit.core.network.ApiService
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertSame
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class BrowseRepositoryTest {
    private val api = mockk<ApiService>()
    private val repo = BrowseRepository(CompatibleApiService(api), Json, mockk())
    private val result = BooksPage(page = 2, size = 50)

    @Test
    fun `smart scope uses session query route preserving scope and pagination`() = runTest {
        coEvery { api.querySmartScopeBooks(7, BookQuery(pagination = Pagination(2, 50))) } returns result
        assertEquals(result, repo.smartScopeBooks(7, 2, 50))
        coVerify(exactly = 0) { api.getSmartScopeBooks(any(), any(), any(), any()) }
    }

    @Test
    fun `older servers use legacy scope route only when query is unavailable`() = runTest {
        for (code in listOf(404, 405)) {
            coEvery { api.querySmartScopeBooks(any(), any()) } throws httpError(code)
            coEvery { api.getSmartScopeBooks(7, 2, 50) } returns result
            assertEquals(result, repo.smartScopeBooks(7, 2, 50))
        }
    }

    @Test
    fun `scope permission errors are preserved without retrying guarded route`() = runTest {
        coEvery { api.querySmartScopeBooks(any(), any()) } throws httpError(403)
        try {
            repo.smartScopeBooks(7, 2, 50)
            fail("Expected 403")
        } catch (error: HttpException) {
            assertEquals(403, error.code())
        }
        coVerify(exactly = 0) { api.getSmartScopeBooks(any(), any(), any(), any()) }
    }

    @Test fun `badges use bounded batches without dropping page metadata`() = runTest {
        val books = (1..150).map { com.bookorbit.core.model.BookCard(it, addedAt = "2026-11-28") }
        coEvery { api.querySmartScopeBooks(any(), any()) } returns BooksPage(books, 10000, 2, 150)
        coEvery { api.serializationBadges(any()) } answers {
            firstArg<com.bookorbit.core.model.SerializationQuery>().bookIds.map {
                com.bookorbit.core.model.SerializationBadge(1, it, it, "ongoing", 1, "a".repeat(64), true)
            }
        }
        val page = repo.smartScopeBooks(7, 2, 150)
        assertEquals(10000, page.total)
        assertEquals(150, page.items.size)
        assertEquals(150, page.items.count { it.serializationBadge?.unreadUpdate == true })
        coVerify(exactly = 2) { api.serializationBadges(match { it.bookIds.size <= 100 }) }
    }

    private fun httpError(code: Int) = HttpException(Response.error<Any>(code, "{}".toResponseBody()))
}
