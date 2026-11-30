package com.bookorbit.feature.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.network.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoveredRequest(
    val candidate: RequestCandidate,
    val availability: RequestAvailability? = null,
)

@HiltViewModel
class RequestDiscoveryViewModel
@Inject
constructor(
    private val api: ApiService,
    private val discovery: RequestDiscoveryRepository,
    private val session: SessionManager,
) : ViewModel() {
    data class State(
        val providers: List<RequestMetadataProvider> = emptyList(),
        val provider: String? = null,
        val query: String = "",
        val audio: Boolean = false,
        val rows: List<DiscoveredRequest> = emptyList(),
        val loading: Boolean = false,
        val searched: Boolean = false,
        val failed: Boolean = false,
        val incomplete: Boolean = false,
        val availabilityFailed: Boolean = false,
    )

    private val _ui = MutableStateFlow(State())
    val ui = _ui.asStateFlow()
    private var job: Job? = null
    private var version = 0

    private var dataOwner: Pair<String, Int>? = null

    private fun owner(): Pair<String, Int>? {
        val user = session.currentUser ?: return null
        val server = session.serverUrl ?: return null
        return server to user.id
    }

    fun open() {
        val account = owner() ?: return
        if (session.currentUser?.canUseRequests() != true) return
        if (dataOwner != null && dataOwner != account) {
            close()
            _ui.value = State()
            dataOwner = account
        }
        dataOwner = account
        close()
        val generation = version
        _ui.update { it.copy(loading = true, failed = false) }
        job =
            viewModelScope.launch {
                try {
                    val providers = api.requestMetadataProviders()
                    if (account == owner() && generation == version)
                        _ui.update {
                            it.copy(
                                providers = providers,
                                provider =
                                    it.provider?.takeIf { key ->
                                        providers.any { p -> p.key == key }
                                    } ?: providers.firstOrNull()?.key,
                                loading = false,
                            )
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (account == owner() && generation == version)
                        _ui.update { it.copy(loading = false, failed = true) }
                }
            }
    }

    fun query(value: String) {
        if (value.take(500) == _ui.value.query) return
        if (_ui.value.searched) close()
        _ui.update {
            it.copy(
                query = value.take(500),
                rows = emptyList(),
                searched = false,
                incomplete = false,
                availabilityFailed = false,
            )
        }
    }

    fun provider(key: String) {
        if (_ui.value.providers.none { it.key == key }) return
        close()
        _ui.update {
            it.copy(
                provider = key,
                rows = emptyList(),
                searched = false,
                failed = false,
                incomplete = false,
                availabilityFailed = false,
            )
        }
    }

    fun audio(value: Boolean) {
        close()
        _ui.update {
            it.copy(
                audio = value,
                rows = emptyList(),
                searched = false,
                failed = false,
                incomplete = false,
                availabilityFailed = false,
            )
        }
    }

    fun search() {
        val state = _ui.value
        val provider = state.provider ?: return
        val account = owner() ?: return
        if (state.query.isBlank() || session.currentUser?.canUseRequests() != true) return
        close()
        val generation = version
        _ui.update {
            it.copy(
                rows = emptyList(),
                loading = true,
                searched = true,
                failed = false,
                incomplete = false,
                availabilityFailed = false,
            )
        }
        job =
            viewModelScope.launch {
                fun current() = account == owner() && generation == version
                try {
                    discovery.search(state.query, provider, state.audio).collect { event ->
                        if (current())
                            when (event) {
                                is RequestDiscoveryEvent.Candidate ->
                                    _ui.update { old ->
                                        if (
                                            old.rows.size >= 20 ||
                                                old.rows.any { it.candidate.key == event.value.key }
                                        )
                                            old
                                        else
                                            old.copy(
                                                rows = old.rows + DiscoveredRequest(event.value)
                                            )
                                    }
                                RequestDiscoveryEvent.ProviderIncomplete ->
                                    _ui.update { it.copy(incomplete = true) }
                            }
                    }
                    if (current()) {
                        val rows = _ui.value.rows
                        if (rows.isNotEmpty()) {
                            try {
                                val availability =
                                    api.checkRequestAvailability(
                                        CheckRequestAvailability(
                                            rows.map { it.candidate.availability(state.audio) }
                                        )
                                    )
                                if (availability.size != rows.size)
                                    throw java.io.IOException("Availability result count differs")
                                if (current())
                                    _ui.update {
                                        it.copy(
                                            rows =
                                                rows.mapIndexed { i, row ->
                                                    row.copy(availability = availability[i])
                                                }
                                        )
                                    }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                if (current()) _ui.update { it.copy(availabilityFailed = true) }
                            }
                        }
                        if (current()) _ui.update { it.copy(loading = false) }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (current()) _ui.update { it.copy(loading = false, failed = true) }
                }
            }
    }

    fun close() {
        version++
        job?.cancel()
        _ui.update { it.copy(loading = false) }
    }
}
