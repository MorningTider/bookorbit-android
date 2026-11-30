package com.bookorbit.feature.comments

import com.bookorbit.core.model.BookComment
import com.bookorbit.core.model.BookCommentPage
import com.bookorbit.core.network.ApiService
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CommentReadTest {
    @get:Rule val main = MainDispatcherRule()

    private fun row(id: Int, user: Int = 2, deleted: Boolean = false) =
        BookComment(
            id,
            1,
            user,
            "Reader",
            scope = "review",
            body = "Comment $id",
            createdAt = "now",
            updatedAt = "now",
            deleted = deleted,
        )

    @Test
    fun `read targets separate files chapters paragraphs threads and ambiguous boundaries`() {
        val targets =
            listOf(
                CommentTarget(),
                CommentTarget("chapter", 1, "one.xhtml"),
                CommentTarget("chapter", 1, "two.xhtml"),
                CommentTarget("chapter", 2, "one.xhtml"),
                CommentTarget("paragraph", 1, cfi = "epubcfi(/6/2)"),
                CommentTarget("paragraph", 1, cfi = "epubcfi(/6/4)"),
            )
        val keys =
            targets.flatMap {
                listOf(commentReadKey(it, null), commentReadKey(it, 1), commentReadKey(it, 2))
            }
        assertEquals(keys.size, keys.toSet().size)
        assertNotEquals(
            commentReadKey(CommentTarget("a", 12), null),
            commentReadKey(CommentTarget("a1", 2), null),
        )
        assertEquals(
            commentReadKey(CommentTarget("chapter", 1, "one", "old"), null),
            commentReadKey(CommentTarget("chapter", 1, "one", "new"), null),
        )
    }

    @Test
    fun `new means later than the last view and excludes own or deleted comments`() {
        assertEquals(
            setOf(3),
            newCommentIds(listOf(row(1), row(2, 1), row(3), row(4, deleted = true)), 1, 1),
        )
        assertEquals(emptySet<Int>(), newCommentIds(listOf(row(1)), 1, 1))
    }

    @Test
    fun `panel keeps new badges for this visit and marks only the loaded target viewed`() =
        runTest {
            val api = mockk<ApiService>()
            val reads = mockk<CommentReadStore>(relaxed = true)
            val snapshot = CommentReadStore.Snapshot("owner", 1, "review", 1)
            every { reads.snapshot(1, CommentTarget(), null) } returns snapshot
            every { reads.isCurrent(snapshot) } returns true
            coEvery { reads.watermark(snapshot) } returns 1
            coEvery { api.getBookComments(1, "review", null, null, null, null, null) } returns
                BookCommentPage(listOf(row(3), row(2, 1), row(1)))
            val vm = BookCommentsViewModel(api, reads)
            vm.open(1, CommentTarget())
            assertEquals(setOf(3), vm.ui.value.newIds)
            coVerify(exactly = 1) { reads.markViewed(snapshot, 3) }
            coEvery { reads.watermark(snapshot) } returns 3
            vm.open(1, CommentTarget())
            assertTrue(vm.ui.value.newIds.isEmpty())
        }

    @Test
    fun `closing panel discards late responses and never marks them viewed`() = runTest {
        val api = mockk<ApiService>()
        val reads = mockk<CommentReadStore>(relaxed = true)
        val snapshot = CommentReadStore.Snapshot("owner", 1, "review", 1)
        every { reads.snapshot(1, CommentTarget(), null) } returns snapshot
        every { reads.isCurrent(snapshot) } returns true
        coEvery { reads.watermark(snapshot) } returns 0
        val pending = CompletableDeferred<BookCommentPage>()
        coEvery { api.getBookComments(1, "review", null, null, null, null, null) } coAnswers
            {
                withContext(NonCancellable) { pending.await() }
            }
        val vm = BookCommentsViewModel(api, reads)
        vm.open(1, CommentTarget())
        vm.close()
        pending.complete(BookCommentPage(listOf(row(3))))
        assertTrue(vm.ui.value.items.isEmpty())
        coVerify(exactly = 0) { reads.markViewed(any(), any()) }
    }
}
