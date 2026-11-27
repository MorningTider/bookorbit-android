package com.bookorbit.feature.reader

import org.junit.Assert.*
import org.junit.Test

class SpeechChunksTest {
    @Test
    fun `long text is preserved under server DTO limit without splitting surrogate pairs`() {
        val text = "中".repeat(4999) + "😀" + "文".repeat(5002)
        val chunks = speechChunks(text)
        assertEquals(text, chunks.joinToString(""))
        assertTrue(chunks.all { it.length <= 5000 && it.isNotEmpty() })
        assertTrue(
            chunks.none {
                Character.isHighSurrogate(it.last()) || Character.isLowSurrogate(it.first())
            }
        )
    }

    @Test
    fun `empty text has no synthetic utterance`() {
        assertTrue(speechChunks("").isEmpty())
    }
}
