package com.bookorbit.feature.comments

import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.core.auth.SecureStorage
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.AuthUser
import java.io.File
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class CommentReadStoreTest {
    @Test
    fun markersAreMonotonicPersistentAndSeparateAccountsAndTargets() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "comment-read-${UUID.randomUUID()}"
        val session = SessionManager(SecureStorage(context, name, name, "$name-owner"), Json)
        val server = "https://$name.invalid"
        session.setServerUrl(server)
        session.signIn("fixture", AuthUser(1, "one"))
        val reads = CommentReadStore(context, session)
        val review = reads.snapshot(1, CommentTarget())!!
        try {
            (1..40).map { async { reads.markViewed(review, it) } }.awaitAll()
            assertEquals(40, reads.watermark(review))
            reads.markViewed(review, 2)
            assertEquals(40, CommentReadStore(context, session).watermark(review))
            val chapter = reads.snapshot(1, CommentTarget("chapter", 2, "one.xhtml"))!!
            assertEquals(0, reads.watermark(chapter))
            val thread = reads.snapshot(1, CommentTarget(), 2)!!
            assertEquals(0, reads.watermark(thread))
            session.signIn("fixture-two", AuthUser(2, "two"))
            assertEquals(0, reads.watermark(reads.snapshot(1, CommentTarget())!!))
            reads.markViewed(review, 100)
            session.setServerUrl("https://other-$name.invalid")
            session.signIn("fixture", AuthUser(1, "one"))
            assertEquals(0, reads.watermark(reads.snapshot(1, CommentTarget())!!))
            session.setServerUrl(server)
            session.signIn("fixture", AuthUser(1, "one"))
            assertEquals(40, reads.watermark(review))
        } finally {
            File(context.filesDir, "comment-reads/${review.owner}").deleteRecursively()
            session.signOut()
        }
    }
}
