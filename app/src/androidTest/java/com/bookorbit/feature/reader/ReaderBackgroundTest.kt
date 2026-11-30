package com.bookorbit.feature.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.bookorbit.core.auth.SecureStorage
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.AuthUser
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ReaderBackgroundTest {
    @Test
    fun importedImageIsBoundedDeduplicatedAndIsolatedByAccountAndServer() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "background-${UUID.randomUUID()}"
        val session = SessionManager(SecureStorage(context, name, name, "$name-owner"), Json)
        val server = "https://$name.invalid"
        session.setServerUrl(server)
        session.signIn("fixture", AuthUser(1, "one"))
        val repository = ReaderBackgroundRepository(context, session)
        val source = File(context.cacheDir, "$name.png")
        val directory = File(context.filesDir, "reader-backgrounds/${fontDigest("$server|1")}")
        try {
            val bitmap = Bitmap.createBitmap(4096, 1024, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.rgb(100, 150, 120))
            source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            val id = repository.importImage(Uri.fromFile(source))
            assertTrue(validReaderBackgroundId(id))
            repository.open(id)!!.use {
                val result = BitmapFactory.decodeStream(it)!!
                assertEquals(2048, result.width)
                assertEquals(512, result.height)
                result.recycle()
            }
            assertEquals(id, repository.importImage(Uri.fromFile(source)))
            assertEquals(1, directory.listFiles()!!.size)
            assertNull(repository.open("../$id"))
            session.signIn("fixture-two", AuthUser(2, "two"))
            assertNull(repository.open(id))
            session.setServerUrl("https://other-$name.invalid")
            session.signIn("fixture", AuthUser(1, "one"))
            assertNull(repository.open(id))
            session.setServerUrl(server)
            session.signIn("fixture", AuthUser(1, "one"))
            repository.open(id)!!.close()
            session.signOut()
            assertNull(repository.open(id))
        } finally {
            source.delete()
            directory.deleteRecursively()
            session.signOut()
        }
    }

    @Test
    fun rejectedInputLeavesNoPartialImageOrSourceBehind() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "background-${UUID.randomUUID()}"
        val session = SessionManager(SecureStorage(context, name, name, "$name-owner"), Json)
        val server = "https://$name.invalid"
        session.setServerUrl(server)
        session.signIn("fixture", AuthUser(1, "one"))
        val repository = ReaderBackgroundRepository(context, session)
        val source = File(context.cacheDir, "$name.bin")
        val directory = File(context.filesDir, "reader-backgrounds/${fontDigest("$server|1")}")
        try {
            source.writeText("not an image")
            assertTrue(runCatching { repository.importImage(Uri.fromFile(source)) }.isFailure)
            assertTrue(directory.listFiles().orEmpty().isEmpty())
            RandomAccessFile(source, "rw").use { it.setLength(32L * 1024 * 1024 + 1) }
            assertTrue(runCatching { repository.importImage(Uri.fromFile(source)) }.isFailure)
            assertTrue(directory.listFiles().orEmpty().isEmpty())
        } finally {
            source.delete()
            directory.deleteRecursively()
            session.signOut()
        }
    }
}
