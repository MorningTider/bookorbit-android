package com.bookorbit.feature.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.bookorbit.core.auth.SessionManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Singleton
class ReaderBackgroundRepository
@Inject
constructor(@ApplicationContext private val context: Context, private val session: SessionManager) {
    private fun owner(): String? =
        session.currentUser?.let {
            session.serverUrl?.let { server -> fontDigest("$server|${it.id}") }
        }

    private fun directory(owner: String) = File(context.filesDir, "reader-backgrounds/$owner")

    fun open(id: String): InputStream? {
        if (!validReaderBackgroundId(id)) return null
        val owner = owner() ?: return null
        return runCatching { File(directory(owner), id).inputStream() }.getOrNull()
    }

    suspend fun importImage(uri: Uri): String =
        withContext(Dispatchers.IO) {
            val owner = checkNotNull(owner())
            val folder = directory(owner).apply { check(mkdirs() || isDirectory) }
            val nonce = UUID.randomUUID().toString()
            val source = File(folder, ".$nonce.source")
            val encoded = File(folder, ".$nonce.jpg")
            try {
                checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    source.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count == -1) break
                            total += count
                            require(total <= MAX_SOURCE_BYTES)
                            output.write(buffer, 0, count)
                        }
                    }
                }
                val bitmap = decode(source)
                try {
                    val opaque =
                        Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                    try {
                        Canvas(opaque).apply {
                            drawColor(Color.WHITE)
                            drawBitmap(bitmap, 0f, 0f, null)
                        }
                        encoded.outputStream().use {
                            check(opaque.compress(Bitmap.CompressFormat.JPEG, 85, it))
                        }
                    } finally {
                        opaque.recycle()
                    }
                } finally {
                    bitmap.recycle()
                }
                currentCoroutineContext().ensureActive()
                check(owner == owner())
                val digest = MessageDigest.getInstance("SHA-256")
                encoded.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n == -1) break
                        digest.update(buffer, 0, n)
                    }
                }
                val id = digest.digest().joinToString("") { "%02x".format(it) } + ".jpg"
                val destination = File(folder, id)
                if (!destination.exists()) check(encoded.renameTo(destination))
                id
            } finally {
                source.delete()
                encoded.delete()
            }
        }

    private fun decode(source: File): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _
                ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale =
                    minOf(1.0, MAX_EDGE.toDouble() / maxOf(info.size.width, info.size.height))
                decoder.setTargetSize(
                    maxOf(1, (info.size.width * scale).toInt()),
                    maxOf(1, (info.size.height * scale).toInt()),
                )
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.path, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_EDGE) sample *= 2
        return checkNotNull(
            BitmapFactory.decodeFile(
                source.path,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            )
        )
    }

    companion object {
        private const val MAX_EDGE = 2048
        private const val MAX_SOURCE_BYTES = 32L * 1024 * 1024
    }
}

internal fun validReaderBackgroundId(id: String): Boolean = Regex("[a-f0-9]{64}\\.jpg").matches(id)
