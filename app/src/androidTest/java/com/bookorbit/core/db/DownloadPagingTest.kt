package com.bookorbit.core.db

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DownloadPagingTest {
    @Test
    fun pagesExcludePayloadsAndSummaryIncludesEntireCatalog() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, BookOrbitDatabase::class.java).build()
        try {
            val dao = database.downloadDao()
            repeat(100) { id ->
                dao.upsert(
                    DownloadEntity(
                        id,
                        "Book $id",
                        "Author",
                        "",
                        false,
                        "epub",
                        10,
                        1,
                        null,
                        "x".repeat(10000),
                        "y".repeat(10000),
                        "COMPLETE",
                        1f,
                    )
                )
            }
            val first =
                dao.pagedList().load(PagingSource.LoadParams.Refresh(null, 32, false))
                    as PagingSource.LoadResult.Page
            assertEquals(32, first.data.size)
            assertEquals(99, first.data.first().bookId)
            assertEquals(68, first.data.last().bookId)
            val second =
                dao.pagedList().load(PagingSource.LoadParams.Append(first.nextKey!!, 32, false))
                    as PagingSource.LoadResult.Page
            assertEquals(67, second.data.first().bookId)
            assertEquals(100, dao.observeStorageSummary().first().count)
            assertEquals(1000L, dao.observeStorageSummary().first().totalBytes)
            dao.upsert(dao.get(99)!!.copy(isAudiobook = true, status = "FAILED"))
            val audio =
                dao.pagedList(2).load(PagingSource.LoadParams.Refresh(null, 32, false))
                    as PagingSource.LoadResult.Page
            assertEquals(listOf(99), audio.data.map { it.bookId })
            val failed =
                dao.pagedList(3).load(PagingSource.LoadParams.Refresh(null, 32, false))
                    as PagingSource.LoadResult.Page
            assertEquals(listOf(99), failed.data.map { it.bookId })
            val books =
                dao.pagedList(1).load(PagingSource.LoadParams.Refresh(null, 32, false))
                    as PagingSource.LoadResult.Page
            assertFalse(books.data.any { it.bookId == 99 })
            assertEquals(32, dao.deletionBatch().size)
            dao.delete(99)
            assertEquals(99, dao.observeStorageSummary().first().count)
        } finally {
            database.close()
        }
    }
}
