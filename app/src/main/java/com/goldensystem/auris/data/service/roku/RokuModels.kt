package com.goldensystem.auris.data.service.roku

/** Uma Roku encontrada na rede (via SSDP ou IP manual). */
data class RokuDevice(
    /** Serial (USN) quando conhecido; senão o próprio IP. Estável entre scans. */
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 8060,
    val modelName: String? = null,
    val isTv: Boolean = false
) {
    val baseUrl: String get() = "http://$host:$port"
}

/** Estados reportados por `GET /query/media-player` (atributo `state` de <player>). */
enum class RokuPlayerState {
    PLAY, PAUSE, BUFFER, STARTUP, STOP, CLOSE, NONE, ERROR;

    /** Tocando ou prestes a tocar. */
    val isPlayingOrLoading: Boolean get() = this == PLAY || this == BUFFER || this == STARTUP

    /** Player existe e ainda tem mídia carregada (tocando, carregando ou pausado). */
    val hasMedia: Boolean get() = isPlayingOrLoading || this == PAUSE

    companion object {
        fun parse(raw: String?): RokuPlayerState = when (raw?.trim()?.lowercase()) {
            "play" -> PLAY
            "pause" -> PAUSE
            "buffer" -> BUFFER
            "startup" -> STARTUP
            "stop" -> STOP
            "close" -> CLOSE
            "error" -> ERROR
            else -> NONE
        }
    }
}

data class RokuMediaStatus(
    val state: RokuPlayerState,
    val positionMs: Long,
    val durationMs: Long,
    val isLive: Boolean,
    val hasError: Boolean
)

data class RokuDeviceInfo(
    val name: String?,
    val modelName: String?,
    val serial: String?,
    val isTv: Boolean
)

/** Pedido de reprodução de áudio para o canal Media Assistant. */
data class RokuPlayRequest(
    val url: String,
    val songFormat: String?,
    val title: String?,
    val artist: String?,
    val album: String?,
    val albumArtUrl: String?,
    /** Duração em segundos só para a UI do canal. Null = não enviar. */
    val durationSec: Long?,
    val enqueue: Boolean
)

/** Eventos emitidos pelo [RokuPlayer] para o state holder. */
sealed interface RokuEvent {
    /** O Roku passou sozinho para a música [index] da fila. */
    data class TrackAdvanced(val index: Int) : RokuEvent

    /** Fila terminou (sem repeat). */
    data object QueueEnded : RokuEvent

    /** A pessoa saiu do canal pela TV (Back/Home) ou o Roku parou de tocar. */
    data object StoppedOnTv : RokuEvent

    /** Roku sumiu da rede (desligou / Wi-Fi caiu). */
    data object ConnectionLost : RokuEvent

    data class Error(val message: String) : RokuEvent
}

data class RokuSnapshot(
    val index: Int = -1,
    val songId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)
