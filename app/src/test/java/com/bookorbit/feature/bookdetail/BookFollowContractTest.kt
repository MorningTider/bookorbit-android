package com.bookorbit.feature.bookdetail

import com.bookorbit.core.model.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class BookFollowContractTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val completed = BookFollowState(1, 2, 3, "fanqie", "7667415571012520985",
        "completed", null, "completed", null, false, "2026-11-28", null, 405, 0)

    @Test fun completedTabRemainsUntilFinalChapterIsPresent() {
        val response = BookFollowResponse(true, completed)
        assertFalse(response.followVisible)
        assertTrue(response.copy(follow = completed.copy(availableChapters = 1)).followVisible)
        assertTrue(response.copy(follow = completed.copy(checkedAt = null)).followVisible)
        assertTrue(response.copy(follow = completed.copy(reviewReason = "chapter-changed")).followVisible)
        assertTrue(response.copy(job = FollowJob(1, "running", "catalog", 0)).followVisible)
    }

    @Test fun onlyBooksWithSourceShowFollow() {
        assertFalse(BookFollowResponse(true).followVisible)
        assertTrue(BookFollowResponse(true, candidates = listOf(FollowCandidate("7667415571012520985"))).followVisible)
    }

    @Test fun providerIdsRemainStringsBeyondJavascriptIntegerPrecision() {
        val response = json.decodeFromString<BookFollowResponse>(
            """{"downloadEnabled":true,"candidates":[{"sourceBookId":"7667415571012520985"}],"job":null}"""
        )
        assertEquals("7667415571012520985", response.candidates.single().sourceBookId)
    }

    @Test fun oldServersNeedNoEditionFieldsAndNewServersRetainEditionIdentity() {
        val old = json.decodeFromString<BookDetail>(
            """{"id":1,"libraryId":2,"libraryName":"Main","status":"active","addedAt":"2026-11-28"}"""
        )
        assertTrue(old.linkedBooks.isEmpty())
        val edition = json.decodeFromString<LinkedBookSummary>(
            """{"bookId":9,"libraryId":4,"libraryName":"Audio","editionName":"Full Cast","formats":["m4b"],"mediaKind":"audio","isLead":false}"""
        )
        assertEquals(9, edition.bookId)
        assertTrue(edition.label().contains("Full Cast"))
    }
}
