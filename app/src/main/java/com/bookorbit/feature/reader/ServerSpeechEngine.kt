package com.bookorbit.feature.reader

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.bookorbit.core.auth.SessionManager
import com.bookorbit.core.model.*
import com.bookorbit.core.network.ApiService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.*

internal fun speechChunks(text: String, limit: Int = 5000): List<String> {
    require(limit >= 2)
    val parts = mutableListOf<String>()
    var start = 0
    while (start < text.length) {
        var end = minOf(start + limit, text.length)
        if (end < text.length && Character.isHighSurrogate(text[end - 1])) end--
        parts.add(text.substring(start, end))
        start = end
    }
    return parts
}

/** Downloads one bounded utterance at a time through the authenticated server API. */
internal class ServerSpeechEngine
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val session: SessionManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val ownerKey: String
        get() =
            java.security.MessageDigest.getInstance("SHA-256")
                .digest("${session.serverUrl}|${session.currentUser?.id}".toByteArray())
                .joinToString("") { "%02x".format(it) }

    var onOwnerChanged: (() -> Unit)? = null
    private var generation = 0L
    private var job: Job? = null
    private var player: MediaPlayer? = null
    private var audioFile: File? = null

    init {
        scope.launch {
            var previous = ownerKey
            session.state.collect {
                val current = ownerKey
                if (current != previous) {
                    stop()
                    onOwnerChanged?.invoke()
                }
                previous = current
            }
        }
    }

    suspend fun voices(): List<ServerVoice> =
        if (session.currentUser == null) emptyList() else api.speechVoices()

    fun stop() {
        generation++
        job?.cancel()
        job = null
        player?.release()
        player = null
        audioFile?.delete()
        audioFile = null
    }

    fun play(
        text: String,
        voice: ServerVoice,
        speed: Float,
        preview: Boolean = false,
        advanced: (Int) -> Unit = {},
        done: () -> Unit,
        failed: () -> Unit,
    ) {
        stop()
        val token = generation
        val owner = ownerKey
        val chunks = if (preview) listOf("") else speechChunks(text)
        fun next(index: Int) {
            if (token != generation || owner != ownerKey) {
                stop()
                return
            }
            if (index == chunks.size) {
                done()
                return
            }
            job =
                scope.launch {
                    var file: File? = null
                    try {
                        val response =
                            if (preview)
                                api.previewSpeech(VoicePreviewRequest(voice.providerId, voice.id))
                            else
                                api.synthesizeSpeech(
                                    SpeechRequest(chunks[index], voice.id, voice.providerId, speed)
                                )
                        try {
                            file =
                                withContext(Dispatchers.IO) {
                                    val temporary =
                                        File.createTempFile("speech-", ".audio", context.cacheDir)
                                    file = temporary
                                    try {
                                        response.use { body ->
                                            require(body.contentLength() <= 32L * 1024 * 1024)
                                            body.byteStream().use { input ->
                                                temporary.outputStream().use { output ->
                                                    val buffer = ByteArray(65536)
                                                    var bytes = 0L
                                                    while (true) {
                                                        ensureActive()
                                                        val count = input.read(buffer)
                                                        if (count < 0) break
                                                        bytes += count
                                                        require(bytes <= 32L * 1024 * 1024)
                                                        output.write(buffer, 0, count)
                                                    }
                                                    require(bytes > 0)
                                                }
                                            }
                                        }
                                        temporary
                                    } catch (error: Throwable) {
                                        temporary.delete()
                                        throw error
                                    }
                                }
                        } finally {
                            response.close()
                        }
                        ensureActive()
                        if (token != generation || owner != ownerKey) {
                            file.delete()
                            return@launch
                        }
                        player?.release()
                        audioFile?.delete()
                        audioFile = file
                        player =
                            MediaPlayer().apply {
                                setWakeMode(context, android.os.PowerManager.PARTIAL_WAKE_LOCK)
                                setAudioAttributes(
                                    AudioAttributes.Builder()
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                        .build()
                                )
                                setDataSource(file.absolutePath)
                                setOnPreparedListener {
                                    if (token == generation && owner == ownerKey) it.start()
                                    else stop()
                                }
                                setOnCompletionListener {
                                    if (token == generation && owner == ownerKey) {
                                        advanced(
                                            chunks.take(index + 1).sumOf { part -> part.length }
                                        )
                                        next(index + 1)
                                    } else stop()
                                }
                                setOnErrorListener { _, _, _ ->
                                    if (token == generation && owner == ownerKey) {
                                        stop()
                                        failed()
                                    }
                                    true
                                }
                                prepareAsync()
                            }
                    } catch (error: CancellationException) {
                        if (audioFile != file) file?.delete()
                        throw error
                    } catch (_: Exception) {
                        if (audioFile != file) file?.delete()
                        if (token == generation && owner == ownerKey) {
                            stop()
                            failed()
                        }
                    }
                }
        }
        next(0)
    }
}
