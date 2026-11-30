package com.bookorbit.feature.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class DownloadsViewModel @Inject constructor(private val repo: DownloadsRepository) : ViewModel() {
    val downloads = repo.pagedList().cachedIn(viewModelScope)

    fun delete(bookId: Int) {
        viewModelScope.launch { repo.delete(bookId) }
    }

    fun retry(bookId: Int) {
        viewModelScope.launch { repo.retryDownload(bookId) }
    }
}
