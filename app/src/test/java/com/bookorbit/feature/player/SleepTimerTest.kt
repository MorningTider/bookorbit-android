package com.bookorbit.feature.player

import org.junit.Assert.*
import org.junit.Test

class SleepTimerTest {
    private val chapters =
        listOf(
            ResolvedChapter("One", 0.0),
            ResolvedChapter("Two", 3.0),
            ResolvedChapter("Three", 6.0),
        )

    @Test
    fun `custom duration uses elapsed time and does not expire a fractional second early`() {
        val timer = SleepTimer()
        assertTrue(timer.minutes(1, 1000))
        assertEquals(60L, timer.remaining(0.0, 4f, 1000))
        assertEquals(1L, timer.remaining(0.0, 4f, 60999))
        assertEquals(0L, timer.remaining(0.0, 4f, 61000))
        assertEquals(0L, timer.remaining(0.0, 4f, 62000))
    }

    @Test
    fun `selected chapter target stays fixed across boundaries and remaining time follows speed`() {
        val timer = SleepTimer()
        assertTrue(timer.chapter(1, chapters, 9.0, .2))
        assertEquals("Two", timer.chapterTitle)
        assertEquals(3L, timer.remaining(.2, 2f, 0))
        assertEquals(3L, timer.remaining(3.0, 1f, 0))
        assertEquals(1L, timer.remaining(5.99, 2f, 0))
        assertEquals(0L, timer.remaining(6.0, 2f, 0))
    }

    @Test
    fun `invalid choices preserve an existing timer and cancellation clears both modes`() {
        val timer = SleepTimer()
        assertTrue(timer.minutes(37, 0))
        assertFalse(timer.minutes(0, 0))
        assertFalse(timer.minutes(721, 0))
        assertFalse(timer.chapter(4, chapters, 9.0, 0.0))
        assertFalse(timer.chapter(0, chapters, 9.0, 3.0))
        assertEquals(2220L, timer.remaining(0.0, 1f, 0))
        assertFalse(timer.atChapterEnd)
        timer.chapter(2, chapters, 9.0, 0.0)
        assertTrue(timer.atChapterEnd)
        timer.cancel()
        assertFalse(timer.active)
        assertNull(timer.chapterTitle)
        assertNull(timer.remaining(0.0, 1f, 0))
    }

    @Test
    fun `unknown final duration and nonfinite positions cannot arm a chapter target`() {
        val timer = SleepTimer()
        assertFalse(timer.chapter(2, chapters, Double.NaN, 0.0))
        assertFalse(timer.chapter(2, chapters, 0.0, 0.0))
        assertFalse(timer.chapter(1, chapters, 9.0, Double.NaN))
        assertTrue(timer.chapter(0, chapters, 0.0, 0.0))
        assertEquals(3L, timer.remaining(0.0, Float.NaN, 0))
    }
}
