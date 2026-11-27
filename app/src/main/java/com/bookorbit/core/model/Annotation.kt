package com.bookorbit.core.model

import kotlinx.serialization.Serializable

/**
 * A highlight/note on a book, as returned by `GET /books/{id}/annotations`. Shared with the web
 * client, KOReader and Kobo (three-way synced), so [origin] may be something other than "android".
 * [cfi] is null for PDF annotations, which carry page rectangles in PDF point coordinates.
 */
@Serializable
data class BookAnnotation(
    val id: Int,
    val bookId: Int,
    val cfi: String? = null,
    val text: String = "",
    val color: String = "yellow",
    val style: String = "highlight",
    val note: String? = null,
    val chapterTitle: String? = null,
    val origin: String = "web",
    val positionStatus: String? = null,
    val pdf: PdfAnnotationPosition? = null,
    val jumpFileId: Int? = null,
)

/** Body of `POST /books/{id}/annotations`. */
@Serializable
data class CreateAnnotation(
    val cfi: String?,
    val bookFileId: Int,
    val text: String,
    val color: String,
    val style: String,
    val note: String?,
    val chapterTitle: String?,
    val pdf: PdfAnnotationPosition? = null,
)

/**
 * One row of `GET /annotations` (the library-wide hub): an annotation plus the book it belongs to.
 */
@Serializable
data class HubAnnotation(
    val id: Int,
    val bookId: Int,
    val cfi: String? = null,
    val text: String = "",
    val color: String = "yellow",
    val style: String = "highlight",
    val note: String? = null,
    val chapterTitle: String? = null,
    val origin: String = "web",
    val highlightedAt: String? = null,
    val bookTitle: String? = null,
    val author: String? = null,
)

@Serializable
data class HubAnnotationPage(
    val items: List<HubAnnotation> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val pageSize: Int = 0,
)

/**
 * An ebook bookmark (`/books/{id}/bookmarks`). Audiobook bookmarks come back from the same call
 * with a null [cfi].
 */
@Serializable
data class BookBookmark(
    val id: Int,
    val bookId: Int,
    val cfi: String? = null,
    val title: String = "",
    val note: String? = null,
)

@Serializable
data class CreateBookBookmark(val cfi: String, val title: String, val bookFileId: Int? = null)

@Serializable
data class PdfAnnotationRect(val x: Double, val y: Double, val width: Double, val height: Double)

@Serializable
data class PdfAnnotationPosition(
    val page: Int,
    val rect: PdfAnnotationRect,
    val rects: List<PdfAnnotationRect>,
)
