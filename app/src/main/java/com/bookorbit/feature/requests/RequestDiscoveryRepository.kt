package com.bookorbit.feature.requests

import com.bookorbit.core.network.MainClient
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.serialization.json.Json
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl

sealed interface RequestDiscoveryEvent {
    data class Candidate(val value: RequestCandidate) : RequestDiscoveryEvent

    data object ProviderIncomplete : RequestDiscoveryEvent
}

/** One configured metadata provider and at most twenty candidates per search. */
@Singleton
class RequestDiscoveryRepository
@Inject
constructor(@MainClient private val client: OkHttpClient, private val json: Json) {
    fun search(query: String, provider: String, audio: Boolean, author: String = "") =
        callbackFlow {
            val term = query.trim().take(500)
            val authorTerm = author.trim().take(500)
            require((term.isNotBlank() || authorTerm.isNotBlank()) && provider.isNotBlank())
            val isbn = term.filterNot { it.isWhitespace() || it == '-' }
            val url =
                "http://localhost/metadata-fetch/stream"
                    .toHttpUrl()
                    .newBuilder()
                    .apply {
                        if (term.isNotBlank())
                            addQueryParameter(
                                if (isbn.isNotEmpty() && validRequestIsbn(isbn)) "isbn"
                                else "title",
                                term,
                            )
                        if (authorTerm.isNotBlank()) addQueryParameter("author", authorTerm)
                    }
                    .addQueryParameter("providers", provider)
                    .addQueryParameter("mediaKind", if (audio) "audiobook" else "ebook")
                    .addQueryParameter("resultsPerProvider", "20")
                    .build()
            val call =
                client.newCall(
                    Request.Builder().url(url).header("Accept", "text/event-stream").build()
                )
            call.timeout().timeout(90, java.util.concurrent.TimeUnit.SECONDS)
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        close(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        try {
                            response.use {
                                if (!it.isSuccessful) throw DiscoveryHttpException(it.code)
                                val source =
                                    it.body?.source() ?: throw IOException("Empty metadata stream")
                                var type = ""
                                val data = StringBuilder()
                                var count = 0
                                fun dispatch() {
                                    if (data.isEmpty()) return
                                    val payload = data.toString()
                                    data.clear()
                                    val event =
                                        when (type) {
                                            "provider-status" ->
                                                RequestDiscoveryEvent.ProviderIncomplete
                                            "",
                                            "message" -> {
                                                val candidate =
                                                    json.decodeFromString<RequestCandidate>(payload)
                                                if (
                                                    candidate.title.isBlank() ||
                                                        candidate.provider != provider ||
                                                        candidate.providerId.isBlank()
                                                )
                                                    return
                                                if (
                                                    candidate.provider.length > 50 ||
                                                        candidate.providerId.length > 255 ||
                                                        candidate.title.length > 500
                                                )
                                                    throw IOException(
                                                        "Metadata identity exceeds request limits"
                                                    )
                                                if (++count > 20)
                                                    throw IOException(
                                                        "Too many metadata candidates"
                                                    )
                                                RequestDiscoveryEvent.Candidate(candidate)
                                            }
                                            else -> return
                                        }
                                    if (trySend(event).isFailure)
                                        throw IOException("Metadata consumer unavailable")
                                }
                                while (!source.exhausted()) {
                                    val line = source.readUtf8LineStrict(524288)
                                    when {
                                        line.isEmpty() -> {
                                            dispatch()
                                            type = ""
                                        }
                                        line.startsWith("event:") ->
                                            type = line.substringAfter(':').trim()
                                        line.startsWith("data:") -> {
                                            data
                                                .append(line.substringAfter(':').trimStart())
                                                .append('\n')
                                            if (data.length > 1048576)
                                                throw IOException("Metadata event too large")
                                        }
                                    }
                                }
                                dispatch()
                            }
                            close()
                        } catch (e: Exception) {
                            close(e)
                        }
                    }
                }
            )
            awaitClose { call.cancel() }
        }
}

internal class DiscoveryHttpException(val code: Int) : IOException("Metadata HTTP $code")
