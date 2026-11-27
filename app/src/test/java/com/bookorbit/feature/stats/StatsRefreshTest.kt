package com.bookorbit.feature.stats

import com.bookorbit.core.model.*
import com.bookorbit.core.network.*
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StatsRefreshTest {
    @Test
    fun `refresh cancels the initial request and never lets stale results win`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val api = mockk<ApiService>()
            var count = 0
            var cancelled = false
            coEvery { api.getUserStatsSummary() } coAnswers
                {
                    count++
                    if (count == 1)
                        try {
                            awaitCancellation()
                        } finally {
                            cancelled = true
                        }
                    else UserStatsSummary(completedBooks = 2)
                }
            coEvery { api.getDashboardWidgets(any()) } returns DashboardWidgetList(emptyList())
            coEvery { api.getDailyReading(any()) } returns emptyList()
            coEvery { api.completionMonths(any()) } returns emptyList()
            coEvery { api.achievements(any()) } returns AchievementCatalogue()
            coEvery { api.getReadingSources(any()) } returns SourceDistribution(0, emptyList())
            val vm =
                StatsViewModel(
                    api,
                    ReadingWidgetsRepository(
                        api,
                        kotlinx.serialization.json.Json { ignoreUnknownKeys = true },
                    ),
                )
            vm.refresh()
            runCurrent()
            assertTrue(cancelled)
            assertFalse(vm.ui.value.loading)
            assertTrue(vm.ui.value.historyAvailable)
            assertEquals(2, vm.ui.value.summary!!.completedBooks)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
