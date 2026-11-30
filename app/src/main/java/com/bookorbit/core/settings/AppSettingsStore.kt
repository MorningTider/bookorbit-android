package com.bookorbit.core.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.map

enum class HomeShelf {
    READING,
    LISTENING,
    RECENT,
}

enum class HomeHeroStyle {
    GLASS,
    BOOKSHELF,
    FAN,
    ORBIT,
}

enum class HomeFigureStyle {
    WEEK,
    PAGES,
    TILES,
}

enum class HomeCaptionStyle {
    NONE,
    TITLE,
    TITLE_AUTHOR,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class SeriesViewMode {
    LIST,
    GRID,
}

enum class ReadingOrientation {
    SYSTEM,
    PORTRAIT,
    LANDSCAPE,
}

enum class ReaderInterface {
    APP,
    SERVER_WEB,
}

private val Context.appSettingsDataStore by preferencesDataStore("app_settings")

/**
 * App-level preferences (as opposed to the per-feature stores like ReaderSettingsStore /
 * AudioSettingsStore): appearance and download behavior configured from the Settings screen.
 * Exposed as Flows (rather than one-shot load()) since the Settings screen and theme root need to
 * react live as the user changes them.
 */
@Singleton
class AppSettingsStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val finishKey = stringPreferencesKey("app_finish")
    val appFinish =
        context.appSettingsDataStore.data.map { p ->
            p[finishKey]?.let { runCatching { AppFinish.valueOf(it) }.getOrNull() }
                ?: AppFinish.BRASS
        }

    suspend fun setAppFinish(finish: AppFinish) {
        context.appSettingsDataStore.edit { it[finishKey] = finish.name }
    }

    private val homeShelfOrderKey = stringPreferencesKey("homeShelfOrder")
    private val homeHiddenShelvesKey = stringPreferencesKey("homeHiddenShelves")
    val homeShelfOrder =
        context.appSettingsDataStore.data.map { prefs ->
            val saved =
                prefs[homeShelfOrderKey]
                    .orEmpty()
                    .split(',')
                    .mapNotNull { name -> HomeShelf.entries.firstOrNull { it.name == name } }
                    .distinct()
            saved + HomeShelf.entries.filterNot { it in saved }
        }
    val homeHiddenShelves =
        context.appSettingsDataStore.data.map { prefs ->
            prefs[homeHiddenShelvesKey]
                .orEmpty()
                .split(',')
                .mapNotNull { name -> HomeShelf.entries.firstOrNull { it.name == name } }
                .toSet()
        }

    suspend fun setHomeShelfOrder(order: List<HomeShelf>) {
        context.appSettingsDataStore.edit {
            it[homeShelfOrderKey] =
                (order.distinct() + HomeShelf.entries.filterNot { shelf -> shelf in order })
                    .joinToString(",") { shelf -> shelf.name }
        }
    }

    suspend fun setHomeShelfVisible(shelf: HomeShelf, visible: Boolean) {
        context.appSettingsDataStore.edit { prefs ->
            val hidden =
                prefs[homeHiddenShelvesKey]
                    .orEmpty()
                    .split(',')
                    .filter { it.isNotBlank() }
                    .toMutableSet()
            if (visible) hidden.remove(shelf.name) else hidden.add(shelf.name)
            prefs[homeHiddenShelvesKey] = hidden.joinToString(",")
        }
    }

    private val homeHeroStyleKey = stringPreferencesKey("homeHeroStyle")
    val homeHeroStyle =
        context.appSettingsDataStore.data.map { prefs ->
            prefs[homeHeroStyleKey]?.let { runCatching { HomeHeroStyle.valueOf(it) }.getOrNull() }
                ?: HomeHeroStyle.ORBIT
        }

    suspend fun setHomeHeroStyle(value: HomeHeroStyle) {
        context.appSettingsDataStore.edit { it[homeHeroStyleKey] = value.name }
    }

    private val homeFigureStyleKey = stringPreferencesKey("homeFigureStyle")
    val homeFigureStyle =
        context.appSettingsDataStore.data.map { prefs ->
            prefs[homeFigureStyleKey]?.let {
                runCatching { HomeFigureStyle.valueOf(it) }.getOrNull()
            } ?: HomeFigureStyle.WEEK
        }

    suspend fun setHomeFigureStyle(value: HomeFigureStyle) {
        context.appSettingsDataStore.edit { it[homeFigureStyleKey] = value.name }
    }

    private val homeCaptionStyleKey = stringPreferencesKey("homeCaptionStyle")
    val homeCaptionStyle =
        context.appSettingsDataStore.data.map { prefs ->
            prefs[homeCaptionStyleKey]?.let {
                runCatching { HomeCaptionStyle.valueOf(it) }.getOrNull()
            } ?: HomeCaptionStyle.NONE
        }

    suspend fun setHomeCaptionStyle(value: HomeCaptionStyle) {
        context.appSettingsDataStore.edit { it[homeCaptionStyleKey] = value.name }
    }

    private val homeShortcutsKey = booleanPreferencesKey("home_shortcuts")
    private val homeFiguresKey = booleanPreferencesKey("home_figures")
    val homeShortcuts = context.appSettingsDataStore.data.map { it[homeShortcutsKey] ?: false }
    val homeFigures = context.appSettingsDataStore.data.map { it[homeFiguresKey] ?: true }

    suspend fun setHomeShortcuts(value: Boolean) {
        context.appSettingsDataStore.edit { it[homeShortcutsKey] = value }
    }

    suspend fun setHomeFigures(value: Boolean) {
        context.appSettingsDataStore.edit { it[homeFiguresKey] = value }
    }

    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val wifiOnlyDownloadsKey = booleanPreferencesKey("wifi_only_downloads")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")
    private val comicRtlKey = booleanPreferencesKey("comic_rtl")
    private val seriesViewModeKey = stringPreferencesKey("series_view_mode")
    private val navItemsKey = stringPreferencesKey("nav_items")
    private val readerInterfaceKey = stringPreferencesKey("reader_interface")
    private val readingFullscreenKey = booleanPreferencesKey("reading_fullscreen")
    private val readingOrientationKey = stringPreferencesKey("reading_orientation")
    val readingOrientation =
        context.appSettingsDataStore.data.map { prefs ->
            prefs[readingOrientationKey]?.let {
                runCatching { ReadingOrientation.valueOf(it) }.getOrNull()
            } ?: ReadingOrientation.SYSTEM
        }

    suspend fun setReadingOrientation(value: ReadingOrientation) {
        context.appSettingsDataStore.edit { it[readingOrientationKey] = value.name }
    }

    val readerInterface =
        context.appSettingsDataStore.data.map { prefs ->
            prefs[readerInterfaceKey]?.let {
                runCatching { ReaderInterface.valueOf(it) }.getOrNull()
            } ?: ReaderInterface.APP
        }

    val readingFullscreen =
        context.appSettingsDataStore.data.map { it[readingFullscreenKey] ?: true }

    suspend fun setReaderInterface(value: ReaderInterface) {
        context.appSettingsDataStore.edit { it[readerInterfaceKey] = value.name }
    }

    suspend fun setReadingFullscreen(enabled: Boolean) {
        context.appSettingsDataStore.edit { it[readingFullscreenKey] = enabled }
    }

    val themeMode =
        context.appSettingsDataStore.data.map { prefs ->
            prefs[themeModeKey]?.let { raw -> runCatching { ThemeMode.valueOf(raw) }.getOrNull() }
                ?: ThemeMode.SYSTEM
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appSettingsDataStore.edit { it[themeModeKey] = mode.name }
    }

    /** Comic reading direction: true pages right-to-left (manga). */
    val comicRtl = context.appSettingsDataStore.data.map { it[comicRtlKey] ?: false }

    suspend fun setComicRtl(enabled: Boolean) {
        context.appSettingsDataStore.edit { it[comicRtlKey] = enabled }
    }

    /**
     * Use the wallpaper-derived Material You palette (Android 12+). Off by default: BookOrbit blue.
     */
    val dynamicColor = context.appSettingsDataStore.data.map { it[dynamicColorKey] ?: false }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.appSettingsDataStore.edit { it[dynamicColorKey] = enabled }
    }

    val wifiOnlyDownloads =
        context.appSettingsDataStore.data.map { it[wifiOnlyDownloadsKey] ?: false }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.appSettingsDataStore.edit { it[wifiOnlyDownloadsKey] = enabled }
    }

    val seriesViewMode =
        context.appSettingsDataStore.data.map { prefs ->
            prefs[seriesViewModeKey]?.let { raw ->
                runCatching { SeriesViewMode.valueOf(raw) }.getOrNull()
            } ?: SeriesViewMode.LIST
        }

    /**
     * Bottom-bar buttons as saved ids in order; null until stored (callers fall back to the
     * default).
     */
    val navItems = context.appSettingsDataStore.data.map { it[navItemsKey] }

    suspend fun setNavItems(serialized: String) {
        context.appSettingsDataStore.edit { it[navItemsKey] = serialized }
    }

    suspend fun setSeriesViewMode(mode: SeriesViewMode) {
        context.appSettingsDataStore.edit { it[seriesViewModeKey] = mode.name }
    }
}
