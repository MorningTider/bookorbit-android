package com.bookorbit.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.Library
import com.bookorbit.core.network.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

internal fun homeLibraryPatch(config: JsonObject?, ids: Set<Int>): JsonObject = buildJsonObject {
    putJsonObject("settings") {
        put(
            "dashboardConfig",
            JsonObject(
                config.orEmpty() + ("libraryIds" to JsonArray(ids.sorted().map(::JsonPrimitive)))
            ),
        )
    }
}

@HiltViewModel
class HomeLibrariesViewModel
@Inject
constructor(private val api: ApiService, private val session: SessionManager) : ViewModel() {
    data class State(
        val libraries: List<Library> = emptyList(),
        val selected: Set<Int> = emptySet(),
        val loading: Boolean = false,
        val busy: Boolean = false,
        val failed: Boolean = false,
        val saved: Boolean = false,
    )

    private val _ui = MutableStateFlow(State())
    val ui = _ui.asStateFlow()
    private var job: Job? = null
    private var generation = 0
    private var config: JsonObject? = null
    private var account: Pair<String?, Int?>? = null

    private fun owner() = session.serverUrl to session.currentUser?.id

    fun open() {
        close()
        val current = owner()
        if (current.first == null || current.second == null) return
        account = current
        val version = generation
        _ui.value = State(loading = true)
        job =
            viewModelScope.launch {
                try {
                    val user = api.getMe()
                    val libraries = api.getLibraries()
                    if (version != generation || owner() != current || user.id != current.second)
                        return@launch
                    config = user.settings.dashboardConfig
                    val selected =
                        (config?.get("libraryIds") as? JsonArray)
                            .orEmpty()
                            .mapNotNull { (it as? JsonPrimitive)?.intOrNull }
                            .toSet()
                    _ui.value =
                        State(libraries, selected.intersect(libraries.map { it.id }.toSet()))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (generation == version && owner() == current)
                        _ui.value = State(failed = true)
                }
            }
    }

    fun toggle(id: Int) {
        if (_ui.value.loading || _ui.value.busy || _ui.value.libraries.none { it.id == id }) return
        _ui.update {
            it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id)
        }
    }

    fun save() {
        val current = account ?: return
        if (owner() != current || _ui.value.loading || _ui.value.busy || _ui.value.failed) return
        val selected = _ui.value.selected
        val version = ++generation
        _ui.update { it.copy(busy = true) }
        job =
            viewModelScope.launch {
                try {
                    val latest = api.getMe()
                    if (owner() != current || version != generation || latest.id != current.second)
                        return@launch
                    api.updateHomeSettings(
                        homeLibraryPatch(latest.settings.dashboardConfig, selected)
                    )
                    if (owner() == current && version == generation)
                        _ui.update { it.copy(busy = false, saved = true) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (owner() == current && version == generation)
                        _ui.update { it.copy(busy = false, failed = true) }
                }
            }
    }

    fun close() {
        generation++
        job?.cancel()
    }
}
