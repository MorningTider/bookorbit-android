package com.bookorbit.feature.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@HiltViewModel
class DownloadsViewModel @Inject constructor(private val repo: DownloadsRepository) : ViewModel() {
    private val _filter = MutableStateFlow(0)
    val filter = _filter.asStateFlow()
    @OptIn(ExperimentalCoroutinesApi::class)
    val downloads = filter.flatMapLatest { repo.pagedList(it) }.cachedIn(viewModelScope)

    fun filter(value: Int) {
        if (value in 0..3) _filter.value = value
    }

    fun delete(bookId: Int) {
        viewModelScope.launch { repo.delete(bookId) }
    }

    fun retry(bookId: Int) {
        viewModelScope.launch { repo.retryDownload(bookId) }
    }
}
