package com.bookorbit.feature.notes

import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class NotesViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val session =
        mockk<SessionManager> {
            every { serverUrl } returns "https://fixture"
            every { currentUser } returns AuthUser(1, "fixture")
        }

    @Test
    fun paginationReplacesRowsAndSortingIsServerSide() = runTest {
        val api = mockk<ApiService>()
        coEvery { api.getAnnotationHub(any(), 30, any(), any(), any(), any(), any()) } answers
            {
                val page = firstArg<Int>()
                HubAnnotationPage(
                    listOf(HubAnnotation(page, 3, text = "Page $page")),
                    10000,
                    page,
                    30,
                )
            }
        val vm = NotesViewModel(api, session)
        vm.refresh()
        vm.loadMore()
        assertEquals(listOf(2), vm.ui.value.items.map { it.id })
        assertEquals(2, vm.ui.value.page)
        vm.setOldestFirst(true)
        coVerify { api.getAnnotationHub(1, 30, null, null, "active", "createdAt", "asc") }
        assertEquals(listOf(1), vm.ui.value.items.map { it.id })
    }

    @Test
    fun lateCancelledQueryCannotOverwriteNewFilter() = runTest {
        val api = mockk<ApiService>()
        val old = CompletableDeferred<HubAnnotationPage>()
        coEvery { api.getAnnotationHub(1, 30, null, null, any(), any(), any()) } coAnswers
            {
                withContext(NonCancellable) { old.await() }
            }
        coEvery { api.getAnnotationHub(1, 30, null, true, any(), any(), any()) } returns
            HubAnnotationPage(listOf(HubAnnotation(2, 3)), 1, 1, 30)
        val vm = NotesViewModel(api, session)
        vm.refresh()
        vm.setOnlyWithNotes(true)
        old.complete(HubAnnotationPage(listOf(HubAnnotation(1, 3)), 1, 1, 30))
        testScheduler.runCurrent()
        assertEquals(listOf(2), vm.ui.value.items.map { it.id })
        assertFalse(vm.ui.value.error)
    }
}
