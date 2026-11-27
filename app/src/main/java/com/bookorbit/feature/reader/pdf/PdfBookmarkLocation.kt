package com.bookorbit.feature.reader.pdf

object PdfBookmarkLocation {
    fun encode(fileId: Int, page: Int): String {
        require(fileId > 0 && page >= 0)
        return "pdf:$fileId:page=$page"
    }

    fun parse(value: String?, fileId: Int): Int? =
        value
            ?.removePrefix("pdf:$fileId:page=")
            ?.takeIf { value.startsWith("pdf:$fileId:page=") }
            ?.toIntOrNull()
            ?.takeIf { it >= 0 }
}
