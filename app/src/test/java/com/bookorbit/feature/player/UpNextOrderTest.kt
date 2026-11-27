package com.bookorbit.feature.player

import org.junit.Assert.*
import org.junit.Test

class UpNextOrderTest {
    @Test
    fun `reordering and deduplication preserve other queued books`() {
        val queue = listOf(UpNextBook(1, "one"), UpNextBook(2, "two"), UpNextBook(3, "three"))
        assertEquals(listOf(2, 1, 3), UpNextOrder.move(queue, 2, -1).map { it.id })
        assertEquals(
            listOf(1, 3, 2),
            UpNextOrder.add(queue, UpNextBook(2, "new title")).map { it.id },
        )
        assertEquals(queue, UpNextOrder.move(queue, 99, 1))
        assertEquals(listOf(2, 3, 1), UpNextOrder.move(queue, 1, 99).map { it.id })
    }
}
