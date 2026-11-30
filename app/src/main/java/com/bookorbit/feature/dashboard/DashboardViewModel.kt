package com.bookorbit.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import com.bookorbit.core.network.ReadingWidgetsRepository
import com.bookorbit.core.settings.*
import com.bookorbit.feature.browse.BrowseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

internal fun homeWeekSeconds(rows: List<UserDailyReading>, today: LocalDate): Long {
    val start = today.minusDays(today.dayOfWeek.value.toLong() - 1)
    return rows
        .mapNotNull { row ->
            val date =
                runCatching { LocalDate.parse(row.day.take(10)) }.getOrNull()
                    ?: return@mapNotNull null
            row.readingSeconds.coerceAtLeast(0).takeIf { date >= start && date <= today }
        }
        .fold(0L) { sum, next -> sum + next.coerceAtMost(Long.MAX_VALUE - sum) }
}

data class HomeOptions(
    val shelfOrder: List<HomeShelf> = HomeShelf.entries,
    val hiddenShelves: Set<HomeShelf> = emptySet(),
    val shortcuts: Boolean = false,
    val figures: Boolean = true,
    val heroStyle: HomeHeroStyle = HomeHeroStyle.ORBIT,
    val figureStyle: HomeFigureStyle = HomeFigureStyle.WEEK,
    val captionStyle: HomeCaptionStyle = HomeCaptionStyle.NONE,
)

@HiltViewModel
class DashboardViewModel
@Inject
constructor(
    private val repo: BrowseRepository,
    private val widgets: ReadingWidgetsRepository,
    private val api: ApiService,
    private val settings: AppSettingsStore,
) : ViewModel() {
    data class UiState(
        val continueReading: List<BookCard> = emptyList(),
        val continueListening: List<BookCard> = emptyList(),
        val recentlyAdded: List<BookCard> = emptyList(),
        val loading: Boolean = true,
        val error: Boolean = false,
        val streak: ReadingStreakWidget? = null,
        val goal: ReadingGoalWidget? = null,
        val current: List<CurrentlyReadingBook> = emptyList(),
        val weekSeconds: Long? = null,
        val weekDays: List<Long>? = null,
    )

    private val styleOptions =
        combine(
                settings.homeShortcuts,
                settings.homeFigures,
                settings.homeHeroStyle,
                settings.homeFigureStyle,
                settings.homeCaptionStyle,
            ) { shortcuts, figures, hero, figure, caption ->
                HomeOptions(
                    shortcuts = shortcuts,
                    figures = figures,
                    heroStyle = hero,
                    figureStyle = figure,
                    captionStyle = caption,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeOptions())
    val options =
        combine(styleOptions, settings.homeShelfOrder, settings.homeHiddenShelves) {
                styles,
                order,
                hidden ->
                styles.copy(shelfOrder = order, hiddenShelves = hidden)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeOptions())

    fun setShelfVisible(shelf: HomeShelf, visible: Boolean) {
        viewModelScope.launch { settings.setHomeShelfVisible(shelf, visible) }
    }

    fun moveShelf(shelf: HomeShelf, direction: Int) {
        val order = options.value.shelfOrder.toMutableList()
        val from = order.indexOf(shelf)
        val to = from + direction
        if (from < 0 || to !in order.indices) return
        order.removeAt(from)
        order.add(to, shelf)
        viewModelScope.launch { settings.setHomeShelfOrder(order) }
    }

    private val _ui = MutableStateFlow(UiState())
    val ui = _ui.asStateFlow()
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    fun setShortcuts(value: Boolean) {
        viewModelScope.launch { settings.setHomeShortcuts(value) }
    }

    fun setFigures(value: Boolean) {
        viewModelScope.launch { settings.setHomeFigures(value) }
    }

    fun setHeroStyle(value: HomeHeroStyle) {
        viewModelScope.launch { settings.setHomeHeroStyle(value) }
    }

    fun setFigureStyle(value: HomeFigureStyle) {
        viewModelScope.launch { settings.setHomeFigureStyle(value) }
    }

    fun setCaptionStyle(value: HomeCaptionStyle) {
        viewModelScope.launch { settings.setHomeCaptionStyle(value) }
    }

    private suspend fun <T> optional(load: suspend () -> T): T? =
        try {
            load()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }

    fun refresh() {
        refreshJob?.cancel()
        _ui.update { it.copy(loading = true) }
        refreshJob =
            viewModelScope.launch {
                val readingWidgets = async { optional { widgets.load(includeCurrent = true) } }
                val reading = async { optional { repo.scroller(ScrollerType.CONTINUE_READING) } }
                val listening = async {
                    optional { repo.scroller(ScrollerType.CONTINUE_LISTENING) }
                }
                val recent = async { optional { repo.scroller(ScrollerType.RECENTLY_ADDED) } }
                val weekly = async { optional { api.getDailyReading(7) } }
                val r = reading.await()
                val l = listening.await()
                val a = recent.await()
                val w = readingWidgets.await()
                val days = weekly.await()
                _ui.value =
                    UiState(
                        r.orEmpty(),
                        l.orEmpty(),
                        a.orEmpty(),
                        false,
                        r == null && l == null && a == null && w?.current.isNullOrEmpty(),
                        w?.streak,
                        w?.goal,
                        w?.current.orEmpty(),
                        days?.let { homeWeekSeconds(it, LocalDate.now()) },
                        days?.let { homeWeekDays(it, LocalDate.now()) },
                    )
            }
    }
}

internal fun homeWeekDays(rows: List<UserDailyReading>, today: LocalDate): List<Long> {
    val start = today.minusDays(today.dayOfWeek.value.toLong() - 1)
    return (0L..6L).map { offset ->
        val date = start.plusDays(offset)
        if (date > today) 0L
        else
            rows
                .asSequence()
                .filter { it.day.take(10) == date.toString() }
                .fold(0L) { sum, row ->
                    sum + row.readingSeconds.coerceIn(0L, Long.MAX_VALUE - sum)
                }
    }
}
