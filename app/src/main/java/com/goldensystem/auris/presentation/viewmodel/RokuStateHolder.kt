package com.goldensystem.auris.presentation.viewmodel

import android.content.Context
import android.content.Intent
import java.util.concurrent.atomic.AtomicBoolean
import androidx.media3.common.Player
import com.goldensystem.auris.data.model.Song
import com.goldensystem.auris.data.service.http.MediaFileHttpServerService
import com.goldensystem.auris.data.service.player.DualPlayerEngine
import com.goldensystem.auris.data.service.roku.RokuDevice
import com.goldensystem.auris.data.service.roku.RokuDiscovery
import com.goldensystem.auris.data.service.roku.RokuEcpClient
import com.goldensystem.auris.data.service.roku.RokuEvent
import com.goldensystem.auris.data.service.roku.RokuPlayer
import com.goldensystem.auris.data.service.roku.RokuSnapshot
import com.goldensystem.auris.utils.MediaItemBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Equivalente do CastStateHolder + CastTransferStateHolder, só que para Roku.
 *
 * Reaproveita do Cast: o servidor HTTP (MediaFileHttpServerService) com token + allowlist de IP,
 * e as flags `castStateHolder.isRemotePlaybackActive/isCastConnecting/remotePosition`, para que
 * o resto do app trate o Roku como "reprodução remota" sem mudanças.
 */
@Singleton
class RokuStateHolder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val castStateHolder: CastStateHolder,
    private val castTransferStateHolder: CastTransferStateHolder,
    private val playbackStateHolder: PlaybackStateHolder,
    private val dualPlayerEngine: DualPlayerEngine,
    private val listeningStatsTracker: ListeningStatsTracker
) {
    private companion object {
        const val TAG = "RokuStateHolder"
    }

    /** O canal Media Assistant não aceita seek absoluto: desabilite/oculte o slider no modo Roku. */
    val supportsSeek: Boolean = RokuPlayer.SUPPORTS_SEEK

    private val ecp = RokuEcpClient()
    private val discovery = RokuDiscovery(context, ecp)
    private val sessionMutex = Mutex()
    private val connectInProgress = AtomicBoolean(false)

    @Volatile
    var lastConnectError: String? = null
    private set

    private var scope: CoroutineScope? = null
    private var getCurrentQueue: (() -> List<Song>)? = null
    private var updateQueue: ((List<Song>) -> Unit)? = null
    private var onSheetVisible: (() -> Unit)? = null
    private var onTransferBackComplete: (() -> Unit)? = null
    private var onCastError: ((String) -> Unit)? = null
    private var onSongChanged: ((String?) -> Unit)? = null

    private val _devices = MutableStateFlow<List<RokuDevice>>(emptyList())
    val devices: StateFlow<List<RokuDevice>> = _devices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _activeDevice = MutableStateFlow<RokuDevice?>(null)
    val activeDevice: StateFlow<RokuDevice?> = _activeDevice.asStateFlow()

    private val _isConnecting = MutableStateFlow(false)
    val isConnecting: StateFlow<Boolean> = _isConnecting.asStateFlow()

    private val _isSessionActive = MutableStateFlow(false)
    val isSessionActive: StateFlow<Boolean> = _isSessionActive.asStateFlow()
    val sessionActive: Boolean get() = _isSessionActive.value

    /** Preenchido quando a Roku escolhida não tem o canal Media Assistant instalado. */
    private val _needsMediaAssistant = MutableStateFlow<RokuDevice?>(null)
    val needsMediaAssistant: StateFlow<RokuDevice?> = _needsMediaAssistant.asStateFlow()
    val mediaAssistantStoreUrl: String = RokuEcpClient.MEDIA_ASSISTANT_STORE_URL

    private var player: RokuPlayer? = null
    private var snapshotJob: Job? = null
    private var eventsJob: Job? = null
    private var originalQueue: List<Song> = emptyList()
    private var wasShuffle = false

    fun initialize(
        scope: CoroutineScope,
        getCurrentQueue: () -> List<Song>,
        updateQueue: (List<Song>) -> Unit,
        onSheetVisible: () -> Unit,
        onTransferBackComplete: () -> Unit,
        onCastError: (String) -> Unit,
        onSongChanged: (String?) -> Unit
    ) {
        this.scope = scope
        this.getCurrentQueue = getCurrentQueue
        this.updateQueue = updateQueue
        this.onSheetVisible = onSheetVisible
        this.onTransferBackComplete = onTransferBackComplete
        this.onCastError = onCastError
        this.onSongChanged = onSongChanged
        refresh()
    }

    // ------------------------------------------------------------ descoberta

fun refresh() {
    val s = scope ?: return
    if (_isScanning.value) return
    s.launch {
        _isScanning.value = true
        try {
            val found = discovery.scan()
            if (found.isNotEmpty()) {
                val active = _activeDevice.value
                val previousDevices = _devices.value

                // Mescla os novos resultados com os antigos para não perder o nome bom
                val merged = found.map { newDevice ->
                    val oldDevice = previousDevices.firstOrNull { it.id == newDevice.id }
                    
                    // Se a nova varredura falhou em pegar o nome (caiu no fallback "Roku (IP)")
                    // mas nós já conhecíamos o nome verdadeiro da varredura anterior, mantemos o antigo.
                    if (oldDevice != null && 
                        newDevice.name.startsWith("Roku (") && 
                        !oldDevice.name.startsWith("Roku (")
                    ) {
                        newDevice.copy(name = oldDevice.name)
                    } else {
                        newDevice
                    }
                }

                // Atualiza a lista final
                _devices.value = (merged + listOfNotNull(active?.takeIf { a -> merged.none { it.id == a.id } }))
                    .distinctBy { it.id }
            }
        } finally {
            _isScanning.value = false
        }
    }
}
    /** Fallback para roteadores que bloqueiam multicast. */
    fun addManual(host: String) {
        scope?.launch {
            val device = discovery.probe(host)
            if (device == null) {
                emitError("Não encontrei uma Roku em $host.")
            } else {
                _devices.value = (_devices.value + device).distinctBy { it.id }
            }
        }
    }

    // ------------------------------------------------------------ sessão

    fun connect(device: RokuDevice) {
    val s = scope ?: return

    // Guard atômico: só uma tentativa por vez, sem race condition
    if (!connectInProgress.compareAndSet(false, true)) return

    // Seta SÍNCRONO antes da coroutine pra UI mostrar "Conectando" na hora do clique
    _isConnecting.value = true
    _activeDevice.value = device
    lastConnectError = null

    s.launch {
        try {
            sessionMutex.withLock {
                if (_isSessionActive.value) {
                    endSession(transferBack = false, stopTv = true, stopServer = false)
                }

                castStateHolder.setCastConnecting(true)

                when (ecp.isMediaAssistantInstalled(device.baseUrl)) {
                    null -> {
                        lastConnectError =
                            "Não consegui falar com a ${device.name}. Confira o Wi-Fi e ative " +
                                "\"Controle por apps móveis\" (Configurações > Sistema > Config. avançadas)."
                        _isConnecting.value = false
                        _activeDevice.value = null
                        castStateHolder.setCastConnecting(false)
                        return@withLock
                    }
                    false -> {
                        _needsMediaAssistant.value = device
                        lastConnectError =
                            "Instale o canal gratuito \"Media Assistant\" na ${device.name} para tocar música."
                        _isConnecting.value = false
                        _activeDevice.value = null
                        castStateHolder.setCastConnecting(false)
                        return@withLock
                    }
                    true -> Unit
                }

                if (!castTransferStateHolder.ensureHttpServerRunning(device.host)) {
                    lastConnectError = "Não consegui iniciar o servidor de mídia para a Roku."
                    _isConnecting.value = false
                    _activeDevice.value = null
                    castStateHolder.setCastConnecting(false)
                    return@withLock
                }

                _isSessionActive.value = true
                castStateHolder.setRemotePlaybackActive(true)
                castStateHolder.setCastConnecting(false)
                onSheetVisible?.invoke()

                // Transferência da música ANTES de marcar isConnecting=false
                val local = dualPlayerEngine.masterPlayer
                val queue = getCurrentQueue?.invoke().orEmpty()
                val current = playbackStateHolder.stablePlayerState.value.currentSong
                if (local.isPlaying && queue.isNotEmpty() && current != null) {
                    local.pause()
                    playbackStateHolder.stopProgressUpdates()
                    if (!playQueueInternal(
                            queue, current,
                            playbackStateHolder.stablePlayerState.value.isShuffleEnabled
                        )
                    ) {
                        lastConnectError = "Não consegui transferir a música pra Roku."
                        endSession(transferBack = true, stopTv = true, stopServer = true)
                        _isConnecting.value = false
                        return@withLock
                    }
                }

                _isConnecting.value = false
            }
        } finally {
            connectInProgress.set(false)
            _isConnecting.value = false
        }
    }
}

    fun dismissMediaAssistantPrompt() {
        _needsMediaAssistant.value = null
    }

    fun disconnect(transferBack: Boolean = true, stopServer: Boolean = true) {
        val s = scope ?: return
        s.launch {
            sessionMutex.withLock {
                endSession(transferBack = transferBack, stopTv = true, stopServer = stopServer)
            }
        }
    }
    
    suspend fun disconnectBlocking(transferBack: Boolean = true, stopServer: Boolean = true) {
    sessionMutex.withLock {
        endSession(transferBack = transferBack, stopTv = true, stopServer = stopServer)
    }
}

    // ------------------------------------------------------------ reprodução

    suspend fun playQueue(songs: List<Song>, startSong: Song, shuffle: Boolean): Boolean =
        sessionMutex.withLock { playQueueInternal(songs, startSong, shuffle) }

    private suspend fun playQueueInternal(songs: List<Song>, startSong: Song, shuffle: Boolean): Boolean {
        val device = _activeDevice.value ?: return false
        if (songs.isEmpty()) return false
        if (!castTransferStateHolder.ensureHttpServerRunning(device.host)) return false
        val serverAddress = MediaFileHttpServerService.serverAddress ?: return false

        originalQueue = songs
        wasShuffle = shuffle
        val order = if (shuffle) {
            listOf(startSong) + songs.filter { it.id != startSong.id }.shuffled()
        } else {
            songs
        }
        val startIndex = order.indexOfFirst { it.id == startSong.id }.coerceAtLeast(0)
        val policy = MediaFileHttpServerService.configureCastSessionAccess(
            allowedSongIds = order.map(Song::id),
            castDeviceIpHint = device.host
        )

        val p = player ?: createPlayer(device)
        val repeat = playbackStateHolder.stablePlayerState.value.repeatMode
        val ok = p.load(order, startIndex, repeat, serverAddress, policy.authToken)
        if (!ok) {
            emitError("Não consegui tocar na Roku. Confira se o canal Media Assistant abre na TV.")
            return false
        }
        updateQueue?.invoke(order)
        return true
    }

    private fun createPlayer(device: RokuDevice): RokuPlayer {
        val s = requireNotNull(scope) { "RokuStateHolder.initialize() não foi chamado" }
        val p = RokuPlayer(device, ecp, s)
        player = p
        snapshotJob = s.launch { p.snapshot.collect { snap -> applySnapshot(p, snap) } }
        eventsJob = s.launch { p.events.collect { event -> handleEvent(event) } }
        return p
    }

    /** Pula para uma música da fila atual. Retorna false se ela não está na fila da Roku. */
    fun jumpToSong(song: Song): Boolean {
        val p = player ?: return false
        if (p.currentQueue.none { it.id == song.id }) return false
        p.jumpTo(song.id)
        return true
    }

    fun hasQueueLoaded(): Boolean = player?.currentQueue?.isNotEmpty() == true

    fun queueMatches(songs: List<Song>): Boolean {
        val loaded = originalQueue
        return loaded.size == songs.size && loaded.zip(songs).all { (a, b) -> a.id == b.id }
    }

    fun togglePlayPause() {
        val p = player
        if (p == null) {
            // Sessão escolhida, mas nada enviado ainda: manda a fila atual.
            scope?.launch {
                val queue = getCurrentQueue?.invoke().orEmpty()
                val start = playbackStateHolder.stablePlayerState.value.currentSong ?: queue.firstOrNull()
                if (start != null) {
                    playQueue(queue, start, playbackStateHolder.stablePlayerState.value.isShuffleEnabled)
                }
            }
            return
        }
        if (p.snapshot.value.isPlaying) p.pause() else p.play()
    }

    fun next() = player?.next()
    fun previous() = player?.previous()
    fun seekTo(positionMs: Long): Boolean = player?.seek(positionMs) ?: false
    fun setRepeatMode(mode: Int) = player?.setRepeatMode(mode)
    fun volumeUp() = player?.volumeUp()
    fun volumeDown() = player?.volumeDown()
    fun toggleMute() = player?.toggleMute()

    // ------------------------------------------------------------ sincronização com a UI

    private fun applySnapshot(p: RokuPlayer, snap: RokuSnapshot) {
    val song = p.currentQueue.getOrNull(snap.index) ?: return
    val previousId = playbackStateHolder.stablePlayerState.value.currentSong?.id
    val songChanged = previousId != song.id

    castStateHolder.setRemotePosition(snap.positionMs)
    playbackStateHolder.setCurrentPosition(snap.positionMs)
    listeningStatsTracker.onProgress(snap.positionMs, snap.isPlaying)

    // Prioriza song.duration (exato, do banco). Só usa snap.durationMs se song.duration for 0.
    // Roku reporta duration errado em AAC ADTS (8s, 15s) que faz a UI achar que a música acabou.
    val totalDuration = song.duration.takeIf { it > 0L }
        ?: snap.durationMs.coerceAtLeast(0L)

    playbackStateHolder.updateStablePlayerState {
        it.copy(
            totalDuration = totalDuration,
            currentSong = song,
            lyrics = if (songChanged) null else it.lyrics,
            isLoadingLyrics = if (songChanged) true else it.isLoadingLyrics,
            isPlaying = snap.isPlaying,
            playWhenReady = snap.isPlaying
        )
    }
    if (songChanged) onSongChanged?.invoke(song.albumArtUriString)
}

    private fun handleEvent(event: RokuEvent) {
        when (event) {
            is RokuEvent.TrackAdvanced -> Unit // a UI já acompanha pelo snapshot
            RokuEvent.QueueEnded, RokuEvent.StoppedOnTv -> {
                playbackStateHolder.updateStablePlayerState { it.copy(isPlaying = false, playWhenReady = false) }
            }
            RokuEvent.ConnectionLost -> {
                emitError("Perdi a conexão com a Roku. Voltando a tocar neste celular.")
                disconnect(transferBack = true, stopServer = true)
            }
            is RokuEvent.Error -> emitError(event.message)
        }
    }

    // ------------------------------------------------------------ encerramento

    private suspend fun endSession(transferBack: Boolean, stopTv: Boolean, stopServer: Boolean) {
        val p = player
        val snap = p?.snapshot?.value
        val queueAtEnd = p?.currentQueue.orEmpty()
        val currentSong = queueAtEnd.getOrNull(snap?.index ?: -1)
        val wasPlaying = snap?.isPlaying == true
        val position = snap?.positionMs ?: 0L

        snapshotJob?.cancel(); snapshotJob = null
        eventsJob?.cancel(); eventsJob = null
        p?.release(stopPlayback = stopTv)
        player = null

        _activeDevice.value = null
        _isSessionActive.value = false
        _isConnecting.value = false
        castStateHolder.setRemotePlaybackActive(false)
        castStateHolder.setCastConnecting(false)

        if (stopServer) {
            MediaFileHttpServerService.clearCastSessionAccess()
            context.stopService(Intent(context, MediaFileHttpServerService::class.java))
        }

        if (transferBack && currentSong != null) restoreLocalPlayback(currentSong, position, wasPlaying)
        onTransferBackComplete?.invoke()
    }

    private suspend fun restoreLocalPlayback(current: Song, position: Long, wasPlaying: Boolean) {
        val queue = originalQueue.takeIf { q -> q.any { it.id == current.id } } ?: return
        val startIndex = queue.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
        val repeat = playbackStateHolder.stablePlayerState.value.repeatMode
        val items = withContext(Dispatchers.Default) { queue.map { MediaItemBuilder.build(it) } }

        val local = dualPlayerEngine.masterPlayer
        local.shuffleModeEnabled = wasShuffle
        local.repeatMode = repeat
        local.setMediaItems(items, startIndex, position)
        local.prepare()
        if (wasPlaying) local.play() else local.pause()

        updateQueue?.invoke(queue)
        playbackStateHolder.updateStablePlayerState {
            it.copy(
                currentSong = current,
                isPlaying = wasPlaying,
                playWhenReady = wasPlaying,
                totalDuration = current.duration.coerceAtLeast(0L),
                repeatMode = repeat,
                isShuffleEnabled = wasShuffle
            )
        }
        if (wasPlaying) playbackStateHolder.startProgressUpdates() else playbackStateHolder.setCurrentPosition(position)
    }

    private fun failConnect(message: String) {
    lastConnectError = message
    _isConnecting.value = false
    _activeDevice.value = null
    castStateHolder.setCastConnecting(false)
    // SEM emitError — o ViewModel trata via retry loop + popup
}

    private fun emitError(message: String) {
        Timber.tag(TAG).w(message)
        runCatching { onCastError?.invoke(message) }
    }

    fun onCleared() {
        snapshotJob?.cancel()
        eventsJob?.cancel()
        player?.release(stopPlayback = false)
        player = null
    }
}
