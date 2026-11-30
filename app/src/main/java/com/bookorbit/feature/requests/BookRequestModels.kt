package com.bookorbit.feature.requests

import com.bookorbit.core.model.AuthUser
import kotlinx.serialization.Serializable

fun AuthUser.canManageRequests() = isSuperuser || "manage_book_requests" in permissions

@Serializable data class DecideBookRequest(val decisionNote: String? = null)

fun AuthUser.canUseRequests() = isSuperuser || "book_request_access" in permissions

@Serializable
data class BookRequestDownload(
    val progressPercent: Double = 0.0,
    val releaseTitle: String = "",
    val errorMessage: String? = null,
    val alwaysDeletesRemote: Boolean = false,
)

@Serializable
data class BookRequestItem(
    val id: Int,
    val userId: Int,
    val title: String,
    val authors: List<String> = emptyList(),
    val mediaKind: String,
    val status: String,
    val note: String? = null,
    val decisionNote: String? = null,
    val statusReason: String? = null,
    val matchedBookId: Int? = null,
    val targetLibraryName: String? = null,
    val fulfillerUserId: Int? = null,
    val download: BookRequestDownload? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val decidedAt: String? = null,
    val decidedByName: String? = null,
    val requesterName: String = "",
    val isbn13: String? = null,
    val isbn10: String? = null,
    val language: String? = null,
    val providerKey: String? = null,
    val providerId: String? = null,
    val preferredFormats: List<String> = emptyList(),
    val dismissed: Boolean = false,
) {
    fun canHide(user: AuthUser) =
        user.canUseRequests() &&
            !dismissed &&
            status in setOf("rejected", "cancelled", "available", "failed")

    fun canCancel(user: AuthUser): Boolean {
        val canDrive =
            user.id == userId ||
                user.isSuperuser ||
                "manage_book_requests" in user.permissions ||
                (fulfillerUserId == user.id && "book_request_self_fulfill" in user.permissions)
        return user.canUseRequests() &&
            canDrive &&
            status in
                setOf(
                    "pending",
                    "approved",
                    "searching",
                    "grabbed",
                    "downloading",
                    "importing",
                    "needs_review",
                    "failed",
                )
    }
}

@Serializable data class BookRequestPage(val items: List<BookRequestItem>, val total: Int)

@Serializable
data class SubmitBookRequest(
    val title: String,
    val mediaKind: String,
    val authors: List<String> = emptyList(),
    val isbn13: String? = null,
    val isbn10: String? = null,
    val language: String? = null,
    val note: String? = null,
    val providerKey: String? = null,
    val providerId: String? = null,
    val coverUrl: String? = null,
    val subtitle: String? = null,
    val publishedYear: Int? = null,
)

@Serializable
data class BookRequestResult(val request: BookRequestItem, val subscribed: Boolean = false)

@Serializable data class CancelBookRequest(val deleteFiles: Boolean = false)

internal fun validRequestIsbn(value: String): Boolean {
    val isbn = value.filterNot { it.isWhitespace() || it == '-' }.uppercase()
    if (isbn.isEmpty()) return true
    return when {
        isbn.length == 13 && isbn.all { it in '0'..'9' } ->
            isbn.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum() % 10 == 0
        isbn.length == 10 &&
            isbn.take(9).all { it in '0'..'9' } &&
            (isbn.last() in '0'..'9' || isbn.last() == 'X') ->
            isbn.mapIndexed { i, c -> (if (c == 'X') 10 else c - '0') * (10 - i) }.sum() % 11 == 0
        else -> false
    }
}

enum class RequestListView(val wire: String?) {
    ALL(null),
    NEEDS_ACTION("needs_action"),
    IN_PROGRESS("in_progress"),
    FINISHED("finished"),
    CLOSED("closed"),
    HIDDEN("hidden"),
}

enum class RequestMedium(val wire: String?) {
    ALL(null),
    EBOOK("ebook"),
    AUDIOBOOK("audiobook"),
}
