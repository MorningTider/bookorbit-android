package com.bookorbit.feature.search

import com.bookorbit.feature.browse.BrowseRepository
import com.bookorbit.util.MainDispatcherRule
import io.mockk.*
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun failureIsDistinctFromEmptyAndRetryRepeatsSameBoundedQuery() = runTest {
        val repo = mockk<BrowseRepository>()
        var fail = true
        coEvery { repo.search("fixture", 20) } coAnswers
            {
                if (fail) throw IOException("fixture failure") else emptyList()
            }
        val vm = SearchViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect() }
        vm.onQueryChange("fixture")
        advanceTimeBy(350)
        runCurrent()
        assertTrue(vm.state.value.failed)
        fail = false
        vm.retry()
        runCurrent()
        assertFalse(vm.state.value.failed)
        assertFalse(vm.state.value.showHint)
        assertTrue(vm.state.value.results.isEmpty())
        coVerify(exactly = 2) { repo.search("fixture", 20) }
    }

    @Test
    fun scannedQueryTriggersDebouncedSearchAndCapsInput() = runTest {
        val repo = mockk<BrowseRepository>()
        coEvery { repo.search(any(), 20) } returns emptyList()
        val vm = SearchViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect() }
        vm.onQueryChange("9780306406157")
        advanceTimeBy(350)
        runCurrent()
        coVerify { repo.search("9780306406157", 20) }
        vm.onQueryChange("a".repeat(1000))
        assertEquals(200, vm.query.value.length)
    }
}
