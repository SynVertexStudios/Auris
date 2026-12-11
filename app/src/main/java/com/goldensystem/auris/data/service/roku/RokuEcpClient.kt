package com.goldensystem.auris.data.service.roku

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import timber.log.Timber
import java.io.StringReader
import java.util.concurrent.TimeUnit

/**
 * Cliente HTTP do ECP (External Control Protocol) da Roku, porta 8060.
 *
 * A Roku NÃO fala Google Cast. O caminho usado aqui é o canal gratuito "Media Assistant"
 * (Channel Store, id 782875), que recebe a URL do áudio via deep link:
 *   POST /launch/782875?u=<url>&t=a&songFormat=...   (abre o canal e toca)
 *   POST /input?u=<url>&t=a&enqueue=true             (canal já aberto; enqueue = 1 item na fila)
 * O estado vem de GET /query/media-player.
 */
class RokuEcpClient(
    private val http: OkHttpClient = defaultClient()
) {
    companion object {
        const val MEDIA_ASSISTANT_APP_ID = "dev"
        const val MEDIA_ASSISTANT_STORE_URL =
            "https://channelstore.roku.com/details/625f8ef7740dff93df7d85fc510303b4/media-assistant"
        private const val TAG = "RokuEcp"
        private val EMPTY_BODY = ByteArray(0).toRequestBody(null)

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(3000, TimeUnit.MILLISECONDS)
            .callTimeout(5000, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    // ---------- consultas ----------

    suspend fun queryDeviceInfo(baseUrl: String): RokuDeviceInfo? =
        getXml("$baseUrl/query/device-info")?.let(::parseDeviceInfo)

    suspend fun queryMediaPlayer(baseUrl: String): RokuMediaStatus? =
        getXml("$baseUrl/query/media-player")?.let(::parseMediaPlayer)

    /** null = não deu para saber (rede/erro); true/false = resposta válida. */
    suspend fun isMediaAssistantInstalled(baseUrl: String): Boolean? {
        val xml = getXml("$baseUrl/query/apps") ?: return null
        val ids = parseAppIds(xml)
        if (ids.isEmpty()) return null // resposta vazia/restrita: não afirma que falta o canal
        return MEDIA_ASSISTANT_APP_ID in ids
    }

    suspend fun isMediaAssistantActive(baseUrl: String): Boolean {
        val xml = getXml("$baseUrl/query/active-app") ?: return false
        return parseAppIds(xml).firstOrNull() == MEDIA_ASSISTANT_APP_ID
    }

    // ---------- comandos ----------

    /** Equivale a apertar a tecla no controle. `Play` alterna play/pause. */
    suspend fun keypress(baseUrl: String, key: String): Boolean =
        post("$baseUrl/keypress/$key".toHttpUrl())

    suspend fun playAudio(baseUrl: String, request: RokuPlayRequest, viaInput: Boolean): Boolean {
    val root = if (viaInput) "$baseUrl/input" else "$baseUrl/launch/$MEDIA_ASSISTANT_APP_ID"
    val url = root.toHttpUrl().newBuilder().apply {
        addQueryParameter("u", request.url)
        addQueryParameter("t", "a")
        request.songFormat?.let { addQueryParameter("songFormat", it) }
        request.originalFormat?.let { addQueryParameter("origFormat", it) }
        request.lyricsUrl?.let { addQueryParameter("lyricsUrl", it) } // NOVO AQUI
        request.title?.takeIf { it.isNotBlank() }?.let { addQueryParameter("songName", it) }
        request.artist?.takeIf { it.isNotBlank() }?.let { addQueryParameter("artistName", it) }
        request.album?.takeIf { it.isNotBlank() }?.let { addQueryParameter("albumName", it) }
        request.albumArtUrl?.let { addQueryParameter("albumArt", it) }
        request.durationSec?.takeIf { it > 0 }?.let { addQueryParameter("duration", it.toString()) }
        if (request.enqueue) addQueryParameter("enqueue", "true")
    }.build()
    Timber.tag(TAG).d("POST %s", redact(url.toString()))
    return post(url)
}

    /** HEAD na nossa própria URL de música para descobrir o Content-Type real servido. */
    suspend fun headContentType(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url).head().build()
            http.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.header("Content-Type") else null
            }
        }.onFailure { Timber.tag(TAG).w(it, "HEAD falhou") }.getOrNull()
    }

    // ---------- internos ----------

    private suspend fun post(url: okhttp3.HttpUrl): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(Request.Builder().url(url).post(EMPTY_BODY).build()).execute().use { it.isSuccessful }
        }.onFailure { Timber.tag(TAG).w(it, "POST falhou: %s", url.encodedPath) }.getOrDefault(false)
    }

    private suspend fun getXml(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun redact(url: String) = url.replace(Regex("([?&]auth(?:%3D|=))[^&]+"), "$1<redacted>")

    private inline fun walkXml(xml: String, onEvent: (parser: XmlPullParser, event: Int) -> Unit) {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            onEvent(parser, event)
            event = parser.next()
        }
    }

    private fun parseMs(raw: String?): Long =
        raw?.let { Regex("(\\d+)").find(it)?.value?.toLongOrNull() } ?: 0L

    private fun parseMediaPlayer(xml: String): RokuMediaStatus? = runCatching {
        var state = RokuPlayerState.NONE
        var error = false
        var position = 0L
        var duration = 0L
        var live = false
        var tag: String? = null
        walkXml(xml) { p, event ->
            when (event) {
                XmlPullParser.START_TAG -> {
                    tag = p.name
                    if (p.name == "player") {
                        state = RokuPlayerState.parse(p.getAttributeValue(null, "state"))
                        error = p.getAttributeValue(null, "error") == "true"
                    }
                }
                XmlPullParser.TEXT -> when (tag) {
                    "position" -> position = parseMs(p.text)
                    "duration" -> duration = parseMs(p.text)
                    "is_live" -> live = p.text.trim() == "true"
                }
                XmlPullParser.END_TAG -> tag = null
            }
        }
        RokuMediaStatus(state, position, duration, live, error)
    }.getOrNull()

    private fun parseAppIds(xml: String): List<String> = runCatching {
        val ids = mutableListOf<String>()
        walkXml(xml) { p, event ->
            if (event == XmlPullParser.START_TAG && p.name == "app") {
                p.getAttributeValue(null, "id")?.let(ids::add)
            }
        }
        ids
    }.getOrDefault(emptyList())

    private fun parseDeviceInfo(xml: String): RokuDeviceInfo? = runCatching {
        var userName: String? = null
        var friendly: String? = null
        var model: String? = null
        var serial: String? = null
        var isTv = false
        var tag: String? = null
        walkXml(xml) { p, event ->
            when (event) {
                XmlPullParser.START_TAG -> tag = p.name
                XmlPullParser.TEXT -> when (tag) {
                    "user-device-name" -> userName = p.text.trim().ifEmpty { null }
                    "friendly-device-name" -> friendly = p.text.trim().ifEmpty { null }
                    "model-name" -> model = p.text.trim().ifEmpty { null }
                    "serial-number" -> serial = p.text.trim().ifEmpty { null }
                    "is-tv" -> isTv = p.text.trim() == "true"
                }
                XmlPullParser.END_TAG -> tag = null
            }
        }
        RokuDeviceInfo(userName ?: friendly, model, serial, isTv)
    }.getOrNull()
}
