package com.bookorbit.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.settings.AppSettingsStore
import com.bookorbit.core.settings.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Exposes the persisted [ThemeMode] so MainActivity can resolve it to a darkTheme boolean for
 * BookOrbitTheme.
 */
@HiltViewModel
class ThemeViewModel @Inject constructor(settings: AppSettingsStore) : ViewModel() {
    val appFinish =
        settings.appFinish.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            com.bookorbit.core.settings.AppFinish.ORBIT,
        )

    val themeMode: StateFlow<ThemeMode> =
        settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val dynamicColor: StateFlow<Boolean> =
        settings.dynamicColor.stateIn(viewModelScope, SharingStarted.Eagerly, false)
}
