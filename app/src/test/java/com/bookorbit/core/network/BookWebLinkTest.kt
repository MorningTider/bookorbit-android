package com.bookorbit.core.network

import com.bookorbit.core.auth.SessionManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.*
import org.junit.Test

class BookWebLinkTest {
    @Test
    fun linkPreservesServerPrefixButExcludesCredentialsQueryAndFragment() {
        val session =
            mockk<SessionManager> {
                every { serverUrl } returns
                    "https://fixture:secret@example.test:8926/prefix/?token=private#fragment"
            }
        assertEquals("https://example.test:8926/prefix/books/12", ImageUrls(session).bookWebUrl(12))
    }

    @Test
    fun plainRootAndUnavailableServerAreHandled() {
        val session = mockk<SessionManager>()
        every { session.serverUrl } returns "https://example.test"
        assertEquals("https://example.test/books/1", ImageUrls(session).bookWebUrl(1))
        every { session.serverUrl } returns null
        assertNull(ImageUrls(session).bookWebUrl(1))
    }
}
