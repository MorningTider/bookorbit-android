package com.bookorbit.feature.requests

import kotlinx.serialization.Serializable

@Serializable data class RequestMetadataProvider(val key: String, val label: String)

@Serializable
data class RequestCandidate(
    val provider: String,
    val providerId: String,
    val title: String = "",
    val authors: List<String> = emptyList(),
    val subtitle: String? = null,
    val coverUrl: String? = null,
    val isbn13: String? = null,
    val isbn10: String? = null,
    val publishedYear: Int? = null,
    val language: String? = null,
    val publisher: String? = null,
) {
    val key: String
        get() = "$provider:$providerId"

    fun availability(audio: Boolean) =
        RequestAvailabilityQuery(
            title.take(500),
            if (audio) "audiobook" else "ebook",
            authors.firstOrNull()?.take(255),
            isbn13?.takeIf { it.length <= 20 },
            provider,
            providerId,
        )
}

@Serializable
data class RequestAvailabilityQuery(
    val title: String,
    val mediaKind: String,
    val author: String? = null,
    val isbn13: String? = null,
    val providerKey: String? = null,
    val providerId: String? = null,
)

@Serializable data class CheckRequestAvailability(val items: List<RequestAvailabilityQuery>)

@Serializable
data class RequestAvailability(
    val ownedBookId: Int? = null,
    val existingRequestId: Int? = null,
    val existingRequestStatus: String? = null,
    val alreadySubscribed: Boolean = false,
)
