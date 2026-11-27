package com.bookorbit.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.model.ReadingGoalWidget
import com.bookorbit.core.model.ReadingStreakWidget
import com.bookorbit.core.model.SourceDistribution
import com.bookorbit.core.model.UserDailyReading
import com.bookorbit.core.model.UserStatsSummary
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.network.ReadingWidgetsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Days of history behind the heatmap (twelve weeks) and the source split (a year). */
const val HEATMAP_DAYS = 84
private const val SOURCE_DAYS = 365

@HiltViewModel
class StatsViewModel
@Inject
constructor(private val api: ApiService, private val widgets: ReadingWidgetsRepository) :
    ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val summary: UserStatsSummary? = null,
        val streak: ReadingStreakWidget? = null,
        val goal: ReadingGoalWidget? = null,
        /** Seconds read per day over the last [HEATMAP_DAYS] days, keyed by date, zero-filled. */
        val daily: Map<LocalDate, Long> = emptyMap(),
        val sources: SourceDistribution? = null,
        val history: Map<LocalDate, Long> = emptyMap(),
        val completions: List<com.bookorbit.core.model.ReadingCompletionMonth>? = null,
        val historyAvailable: Boolean = false,
        val achievements: com.bookorbit.core.model.AchievementCatalogue? = null,

        /** True when nothing at all came back, so the screen can offer a retry. */
        val failed: Boolean = false,
    )

    private val _ui = MutableStateFlow(UiState())
    val ui = _ui.asStateFlow()

    private var refreshJob: kotlinx.coroutines.Job? = null

    init {
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        _ui.update { it.copy(loading = true, failed = false) }
        refreshJob =
            viewModelScope.launch {
                // Each section loads on its own: an older server may lack some, and that shouldn't
                // blank the rest.
                val summary = async { optional { api.getUserStatsSummary() } }
                val readingWidgets = async { optional { widgets.load() } }
                val historyDays =
                    java.time.temporal.ChronoUnit.DAYS.between(
                            LocalDate.of(LocalDate.now().year - 1, 1, 1),
                            LocalDate.now(),
                        )
                        .toInt() + 1
                val daily = async { optional { api.getDailyReading(historyDays) } }
                val completions = async { optional { api.completionMonths(historyDays) } }
                val achievements = async {
                    optional { api.achievements(java.util.Locale.getDefault().toLanguageTag()) }
                }
                val sources = async { optional { api.getReadingSources(SOURCE_DAYS) } }

                val s = summary.await()
                val dailyList = daily.await()
                val state =
                    UiState(
                        loading = false,
                        summary = s,
                        streak = readingWidgets.await()?.streak,
                        goal = readingWidgets.await()?.goal,
                        daily = dailyList?.let(::fillDays).orEmpty(),
                        sources = sources.await(),
                        historyAvailable = dailyList != null,
                        history = insightDays(dailyList.orEmpty(), LocalDate.now(), historyDays),
                        completions = completions.await(),
                        achievements = achievements.await(),
                    )
                _ui.value =
                    state.copy(
                        failed =
                            s == null &&
                                dailyList == null &&
                                state.streak == null &&
                                state.achievements == null
                    )
            }
    }

    private suspend fun <T> optional(block: suspend () -> T): T? =
        try {
            block()
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }

    /** Spread the sparse server rows over a continuous run of days ending today. */
    private fun fillDays(rows: List<UserDailyReading>): Map<LocalDate, Long> {
        val byDay =
            rows
                .mapNotNull { r ->
                    runCatching { LocalDate.parse(r.day.take(10)) }
                        .getOrNull()
                        ?.let { it to r.readingSeconds }
                }
                .toMap()
        val today = LocalDate.now()
        return (HEATMAP_DAYS - 1 downTo 0).associate { back ->
            val d = today.minusDays(back.toLong())
            d to (byDay[d] ?: 0L)
        }
    }
}
