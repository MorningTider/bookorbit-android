package com.bookorbit.feature.search

import kotlinx.serialization.Serializable

@Serializable data class SearchGenre(val id: Int, val name: String, val bookCount: Int)

@Serializable
data class SearchGenrePage(
    val items: List<SearchGenre> = emptyList(),
    val total: Int = 0,
    val page: Int = 0,
)
