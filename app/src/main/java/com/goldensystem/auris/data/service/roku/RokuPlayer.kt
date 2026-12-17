package com.goldensystem.auris.data.service.roku

import android.os.SystemClock
import androidx.media3.common.Player
import com.goldensystem.auris.data.model.Song
import com.goldensystem.auris.data.service.http.CastSessionSecurity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/**
 * Equivalente do CastPlayer para Roku.
 *
 * Diferença de modelo: no Cast o receiver guarda a fila. Aqui a FILA FICA NO CELULAR:
 * mandamos a música atual e deixamos a próxima pré-enfileirada no Media Assistant
 * (`enqueue=true`, ele aceita só 1 item). Um poll de `/query/media-player` a cada 1 s
 * detecta a troca de faixa, o fim da fila e a saída pela TV.
 *
 * Limitações vindas da API do canal: sem seek absoluto, sem volume absoluto.
 *
 * ⚠️ As heurísticas de troca/fim de faixa (handleStatus) foram escritas a partir da
 * documentação, sem Roku em mãos: valide em um aparelho e ajuste usando os logs "RokuPlayer".
 */
class RokuPlayer(
    private val device: RokuDevice,
    private val ecp: RokuEcpClient,
    private val scope: CoroutineScope
) {
    companion object {
        private const val TAG = "RokuPlayer"
        private const val POLL_MS = 1000L
        private const val SETTLE_MS = 4000L
        private const val START_TIMEOUT_MS = 12_000L
        private const val MAX_POLL_MISSES = 8
        private const val MAX_CONSECUTIVE_FAILURES = 3
        const val SUPPORTS_SEEK = false
    }

    private val baseUrl = device.baseUrl
    private val fireAndForget = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow(RokuSnapshot())
    val snapshot: StateFlow<RokuSnapshot> = _snapshot.asStateFlow()

    private val _events = MutableSharedFlow<RokuEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<RokuEvent> = _events.asSharedFlow()

    private val commandMutex = Mutex()
    private var queue: List<Song> = emptyList()
    private var index = -1
    private var repeatMode = Player.REPEAT_MODE_OFF
    private var serverAddress = ""
    private var authToken: String? = null
    private val revisionNonce = SystemClock.elapsedRealtime().toString(36)
    private val formatCache = HashMap<String, String?>()

    private var channelOpened = false
    private var enqueuedIndex: Int? = null
    private var lastCommandAt = 0L
    private var awaitingStartSince = 0L
    private var statusAtCommand: RokuMediaStatus? = null
    private var pollStartAt = 0L
    private var playStateLockUntil = 0L
    private var consecutiveFailures = 0
    private var idleStreak = 0
    private var hadMedia = false
    private var lastActivePosition = 0L
    private var lastActiveDuration = 0L
    private var lastStatus: RokuMediaStatus? = null
    private var pollJob: Job? = null

    val currentIndex: Int get() = index
    val currentQueue: List<Song> get() = queue

    // ---------------------------------------------------------------- API pública

suspend fun load(
    songs: List<Song>,
    startIndex: Int,
    repeatMode: Int,
    serverAddress: String,
    authToken: String?
): Boolean {
    if (songs.isEmpty()) return false
    this.queue = songs
    this.repeatMode = repeatMode
    this.serverAddress = serverAddress
    this.authToken = authToken
    consecutiveFailures = 0
    
    // Deixamos false para tentar reaproveitar o canal se ele já estiver aberto
    val ok = playIndex(startIndex.coerceIn(0, songs.lastIndex), forceLaunch = false)
    
    if (ok) startPolling()
    return ok
}

    fun play() {
        if (lastStatus?.state?.hasMedia != true) {
            scope.launch { playIndex(index.coerceAtLeast(0)) }
            return
        }
        if (!_snapshot.value.isPlaying) scope.launch { sendPlayPauseKey(nowPlaying = true) }
    }

    fun pause() {
        if (_snapshot.value.isPlaying) scope.launch { sendPlayPauseKey(nowPlaying = false) }
    }

    fun next() {
        val target = when {
            index + 1 < queue.size -> index + 1
            repeatMode != Player.REPEAT_MODE_OFF && queue.isNotEmpty() -> 0
            else -> return
        }
        scope.launch { playIndex(target) }
    }

    fun previous() {
        val restart = _snapshot.value.positionMs > 3000L || index <= 0
        scope.launch { playIndex(if (restart) index.coerceAtLeast(0) else index - 1) }
    }

    fun jumpTo(songId: String) {
        val target = queue.indexOfFirst { it.id == songId }
        if (target >= 0) scope.launch { playIndex(target) }
    }

    /** O canal não aceita posição inicial nem seek absoluto. Mantido para a UI não quebrar. */
    @Suppress("UNUSED_PARAMETER")
    fun seek(positionMs: Long): Boolean {
        Timber.tag(TAG).i("seek ignorado: Media Assistant não expõe seek absoluto")
        return false
    }

    fun setRepeatMode(mode: Int) {
        repeatMode = mode
        scope.launch { enqueueNext() } // um novo enqueue substitui o anterior no canal
    }

    fun volumeUp() = fireAndForget.launch { ecp.keypress(baseUrl, "VolumeUp") }
    fun volumeDown() = fireAndForget.launch { ecp.keypress(baseUrl, "VolumeDown") }
    fun toggleMute() = fireAndForget.launch { ecp.keypress(baseUrl, "VolumeMute") }

    fun release(stopPlayback: Boolean) {
        pollJob?.cancel()
        pollJob = null
        val shouldStop = stopPlayback && (lastStatus?.state?.hasMedia == true)
        if (shouldStop) {
            // "Home" tira a Roku do canal e para o áudio.
            fireAndForget.launch { ecp.keypress(baseUrl, "Home") }
        }
    }

    // ---------------------------------------------------------------- envio de faixas

    private suspend fun playIndex(target: Int, forceLaunch: Boolean = false): Boolean =
    commandMutex.withLock {
        val song = queue.getOrNull(target) ?: return@withLock false
        index = target
        enqueuedIndex = null
        idleStreak = 0
        hadMedia = false
        lastCommandAt = SystemClock.elapsedRealtime()
        awaitingStartSince = lastCommandAt
        statusAtCommand = lastStatus

        val request = buildRequest(song, enqueue = false)
        
        var viaInput = false
        var ok = false

        // A CHECAGEM SALVADORA: Só manda /input se o canal REALMENTE estiver aberto na TV.
        // Se a TV estiver no menu inicial, pular para o /launch.
        val isActive = channelOpened && ecp.isMediaAssistantActive(baseUrl)
        
        if (!forceLaunch && isActive) {
            viaInput = true
            ok = ecp.playAudio(baseUrl, request, viaInput = true)
            if (!ok) {
                Timber.tag(TAG).w("Falha no /input, caindo para /launch...")
            }
        }

        // Se o /input falhou ou se o canal estava fechado, manda o /launch
        if (!ok) {
            viaInput = false
            ok = ecp.playAudio(baseUrl, request, viaInput = false)
        }
        
        if (ok) {
            channelOpened = true
        } else {
            awaitingStartSince = 0L
        }
        
        Timber.tag(TAG).i("playIndex(%d) songId=%s viaInput=%s ok=%s", target, song.id, viaInput, ok)

        publish(song, isPlaying = ok, isBuffering = ok, positionMs = 0L, durationMs = 0L)
        if (!ok) _events.tryEmit(RokuEvent.Error("A Roku não respondeu. Verifique se ela está ligada e na mesma rede."))
        ok
    }

    private suspend fun enqueueNext() = commandMutex.withLock {
        val next = nextIndexAfter(index) ?: return@withLock
        val song = queue.getOrNull(next) ?: return@withLock
        val ok = ecp.playAudio(baseUrl, buildRequest(song, enqueue = true), viaInput = true)
        if (ok) enqueuedIndex = next
        Timber.tag(TAG).d("enqueueNext(%d) songId=%s ok=%s", next, song.id, ok)
    }

    private suspend fun buildRequest(song: Song, enqueue: Boolean, startPositionMs: Long = 0L): RokuPlayRequest {
    val revision = "r$revisionNonce"
    
    val mime = song.mimeType?.lowercase() ?: ""
    val path = song.path.lowercase()
    val origFormat = when {
        mime.contains("mpeg") || path.endsWith(".mp3") -> "mp3"
        mime.contains("flac") || path.endsWith(".flac") -> "flac"
        mime.contains("mp4") || mime.contains("m4a") || path.endsWith(".m4a") -> "m4a"
        mime.contains("wav") || path.endsWith(".wav") -> "wav"
        mime.contains("ogg") || path.endsWith(".ogg") -> "ogg"
        mime.contains("aiff") || path.endsWith(".aiff") -> "aiff"
        else -> null
    }

    val startParam = if (startPositionMs > 0) "&start=${startPositionMs / 1000}" else ""
    val songUrl = CastSessionSecurity.buildSongUrl(serverAddress, song.id, revision, authToken) + "&rokutx=1$startParam"
    val artUrl = CastSessionSecurity.buildArtUrl(serverAddress, song.id, revision, authToken)
    
    // Monta a URL da letra
    val lyricsUrl = CastSessionSecurity.buildSongUrl(serverAddress, song.id, revision, authToken).replace("/song/", "/lyrics/")
    
    return RokuPlayRequest(
        url = songUrl,
        songFormat = "aac", 
        originalFormat = origFormat,
        title = song.title,
        artist = song.displayArtist,
        album = song.album.takeIf { it.isNotBlank() },
        albumArtUrl = artUrl,
        lyricsUrl = lyricsUrl, // Passa a URL da letra
        durationSec = (song.duration / 1000L).takeIf { it > 0 },
        enqueue = enqueue
    )
}

    private fun String?.toSongFormat(): String? = when (this?.substringBefore(';')?.trim()?.lowercase()) {
        "audio/mpeg", "audio/mp3" -> "mp3"
        "audio/aac", "audio/aacp", "audio/x-aac", "audio/adts", "audio/vnd.dlna.adts" -> "aac"
        "audio/flac", "audio/x-flac" -> "flac"
        "audio/mp4", "audio/x-m4a", "audio/m4a" -> "mp4"
        "audio/wav", "audio/x-wav", "audio/wave" -> "wav"
        else -> null // ogg/opus/webm etc.: deixa o canal tentar sem dica de formato
    }

    private fun nextIndexAfter(i: Int): Int? = when {
        queue.isEmpty() -> null
        repeatMode == Player.REPEAT_MODE_ONE -> i
        i + 1 < queue.size -> i + 1
        repeatMode == Player.REPEAT_MODE_ALL -> 0
        else -> null
    }

    private suspend fun sendPlayPauseKey(nowPlaying: Boolean) {
        playStateLockUntil = SystemClock.elapsedRealtime() + 1800L
        val song = queue.getOrNull(index)
        _snapshot.value = _snapshot.value.copy(isPlaying = nowPlaying, songId = song?.id)
        if (!ecp.keypress(baseUrl, "Play")) {
            playStateLockUntil = 0L
            _events.tryEmit(RokuEvent.Error("Não consegui controlar a Roku. Ative \"Controle por apps móveis\" nas configurações dela."))
        }
    }

    // ---------------------------------------------------------------- poll

    private fun startPolling() {
    pollJob?.cancel()
    pollStartAt = SystemClock.elapsedRealtime()
    pollJob = scope.launch {
        var prev: RokuMediaStatus? = null
        var misses = 0
        while (isActive) {
            val status = ecp.queryMediaPlayer(baseUrl)
            if (status == null) {
                val sinceStart = SystemClock.elapsedRealtime() - pollStartAt
                // Carência de 15s: durante startup do canal, não conta como falha
                if (sinceStart > 15_000L) {
                    misses++
                    if (misses >= MAX_POLL_MISSES) {
                        _events.tryEmit(RokuEvent.ConnectionLost)
                        break
                    }
                }
            } else {
                misses = 0
                handleStatus(prev, status)
                prev = status
                lastStatus = status
            }
            delay(POLL_MS)
        }
    }
}

    private suspend fun handleStatus(prev: RokuMediaStatus?, st: RokuMediaStatus) {
        val now = SystemClock.elapsedRealtime()
        val song = queue.getOrNull(index) ?: return
        val settling = now - lastCommandAt < SETTLE_MS

        if (st.state.hasMedia) {
            hadMedia = true
            idleStreak = 0
        } else {
            idleStreak++
        }

        // 1) Esperando a faixa que acabamos de mandar começar
        if (awaitingStartSince != 0L) {
            val before = statusAtCommand
            val looksNew = st.state == RokuPlayerState.PLAY &&
                (st.positionMs < 4000L || before == null || st.positionMs + 1500L < before.positionMs)
            when {
                looksNew -> {
                    awaitingStartSince = 0L
                    consecutiveFailures = 0
                    enqueueNext()
                }
                st.hasError || now - awaitingStartSince > START_TIMEOUT_MS -> {
                    awaitingStartSince = 0L
                    onTrackFailed(song)
                    return
                }
                else -> {
                    publish(song, isPlaying = true, isBuffering = true, positionMs = 0L, durationMs = 0L)
                    return
                }
            }
        }

        // 2) Troca automática para a faixa pré-enfileirada (posição "voltou")
        val enq = enqueuedIndex
        if (enq != null && !settling && prev != null && st.state.isPlayingOrLoading &&
            prev.positionMs > 2000L && st.positionMs + 2500L < prev.positionMs
        ) {
            Timber.tag(TAG).i("troca automática %d -> %d", index, enq)
            index = enq
            enqueuedIndex = null
            _events.tryEmit(RokuEvent.TrackAdvanced(enq))
            enqueueNext()
        }

        // 3) Parou: fim natural, fila acabou ou a pessoa saiu pela TV
        if (!settling && hadMedia && idleStreak >= 2) {
            hadMedia = false
            val nearEnd = lastActiveDuration > 0 && lastActivePosition >= lastActiveDuration - 4000L
            val next = nextIndexAfter(index)
            when {
                (nearEnd || enqueuedIndex != null) && next != null -> {
                    Timber.tag(TAG).i("fim de faixa sem troca do canal; enviando %d manualmente", next)
                    _events.tryEmit(RokuEvent.TrackAdvanced(next))
                    playIndex(next)
                }
                nearEnd -> {
                    publish(song, isPlaying = false, isBuffering = false, positionMs = 0L, durationMs = 0L)
                    _events.tryEmit(RokuEvent.QueueEnded)
                }
                else -> {
                    publish(song, isPlaying = false, isBuffering = false, positionMs = lastActivePosition, durationMs = lastActiveDuration)
                    _events.tryEmit(RokuEvent.StoppedOnTv)
                }
            }
            return
        }

        if (st.state.hasMedia) {
    lastActivePosition = st.positionMs
    // Prioriza song.duration: Roku reporta duration errado em AAC ADTS (8s, 15s)
    lastActiveDuration = song.duration.takeIf { it > 0L } ?: st.durationMs
}
        val reportedPlaying = st.state == RokuPlayerState.PLAY || st.state == RokuPlayerState.BUFFER
        val isPlaying = if (now < playStateLockUntil) _snapshot.value.isPlaying else reportedPlaying
        publish(
            song,
            isPlaying = isPlaying,
            isBuffering = st.state == RokuPlayerState.BUFFER || st.state == RokuPlayerState.STARTUP,
            positionMs = st.positionMs,
            durationMs = st.durationMs
        )
    }

    private suspend fun onTrackFailed(song: Song) {
        consecutiveFailures++
        Timber.tag(TAG).w("falha ao tocar songId=%s (seguidas=%d)", song.id, consecutiveFailures)
        if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
            _events.tryEmit(RokuEvent.Error("A Roku não conseguiu tocar essas músicas (formato não suportado?)."))
            _events.tryEmit(RokuEvent.StoppedOnTv)
            return
        }
        _events.tryEmit(RokuEvent.Error("A Roku não conseguiu tocar \"${song.title}\". Pulando."))
        val next = nextIndexAfter(index)?.takeIf { it != index }
        if (next != null) playIndex(next) else _events.tryEmit(RokuEvent.QueueEnded)
    }

    private fun publish(
    song: Song?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long
) {
    // Prioriza song.duration (exato, do banco) e só usa o reportado do Roku como fallback.
    // O Roku reporta duration errado (8s, 15s) em AAC ADTS transcodificado.
    val realDuration = song?.duration?.takeIf { it > 0L } ?: durationMs.coerceAtLeast(0L)
    _snapshot.value = RokuSnapshot(
        index = index,
        songId = song?.id,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        positionMs = positionMs.coerceAtLeast(0L),
        durationMs = realDuration
    )
}
}
