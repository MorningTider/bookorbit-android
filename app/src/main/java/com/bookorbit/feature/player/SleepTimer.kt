package com.bookorbit.feature.player

import kotlin.math.ceil

internal class SleepTimer {
    private var deadlineMs: Long? = null
    private var chapterEndSec: Double? = null
    var chapterTitle: String? = null
        private set

    val active: Boolean
        get() = deadlineMs != null || chapterEndSec != null

    val atChapterEnd: Boolean
        get() = chapterEndSec != null

    fun minutes(value: Int, elapsedMs: Long): Boolean {
        if (value !in 1..720) return false
        cancel()
        deadlineMs = elapsedMs + value * 60000L
        return true
    }

    fun chapter(
        index: Int,
        chapters: List<ResolvedChapter>,
        totalSec: Double,
        positionSec: Double,
    ): Boolean {
        val selected = chapters.getOrNull(index) ?: return false
        val end = chapters.getOrNull(index + 1)?.startSec ?: totalSec
        if (
            !positionSec.isFinite() ||
                !end.isFinite() ||
                !selected.startSec.isFinite() ||
                end <= positionSec ||
                end <= selected.startSec
        )
            return false
        cancel()
        chapterEndSec = end
        chapterTitle = selected.title
        return true
    }

    fun remaining(positionSec: Double, speed: Float, elapsedMs: Long): Long? {
        deadlineMs?.let {
            return ceil((it - elapsedMs).coerceAtLeast(0).toDouble() / 1000).toLong()
        }
        val end = chapterEndSec ?: return null
        if (!positionSec.isFinite()) return null
        val rate = speed.takeIf { it.isFinite() && it > 0 } ?: 1f
        return ceil((end - positionSec).coerceAtLeast(0.0) / rate).toLong()
    }

    fun cancel() {
        deadlineMs = null
        chapterEndSec = null
        chapterTitle = null
    }
}
