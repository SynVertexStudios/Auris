package com.goldensystem.auris.presentation.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.goldensystem.auris.presentation.components.WavySliderExpressive
import com.goldensystem.auris.presentation.components.player.AnimatedPlaybackControls
import com.goldensystem.auris.presentation.viewmodel.PlayerState
import com.goldensystem.auris.presentation.viewmodel.VideoPlayerViewModel
import com.goldensystem.auris.ui.theme.GoogleSansRounded
import com.goldensystem.auris.utils.VideoUtils
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class AdjustmentType { BRIGHTNESS, VOLUME }

private data class SeekFeedback(val forward: Boolean, val totalSeconds: Int, val id: Long)

private val PlaybackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

private const val SeekStepMs = 10_000L
private const val BoostSpeed = 2f

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun speedLabel(speed: Float): String =
    if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed}x"

// ============================================================
// TELA
// ============================================================

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VideoPlayerScreen(
    onBack: () -> Unit,
    viewModel: VideoPlayerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val configuration = LocalConfiguration.current
    val exoPlayer = viewModel.exoPlayer
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    // ---------- Estado de interface ----------
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    var optimisticPositionMs by remember { mutableStateOf<Long?>(null) }

    var speedMenuOpen by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var isBoosting by remember { mutableStateOf(false) }

    var seekFeedback by remember { mutableStateOf<SeekFeedback?>(null) }
    var lastSeekForward by remember { mutableStateOf(true) }
    var lastSeekSeconds by remember { mutableIntStateOf(10) }

    var adjustVisible by remember { mutableStateOf(false) }
    var adjustTick by remember { mutableIntStateOf(0) }
    var adjustType by remember { mutableStateOf(AdjustmentType.VOLUME) }
    var adjustLevel by remember { mutableFloatStateOf(0f) }

    val touch = { interactionTick++ }

    fun leave() {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onBack()
    }

    fun setSpeed(speed: Float) {
        playbackSpeed = speed
        exoPlayer?.setPlaybackSpeed(speed)
    }

    fun currentBrightness(): Float {
        val fromWindow = activity?.window?.attributes?.screenBrightness ?: -1f
        if (fromWindow >= 0f) return fromWindow
        return try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        } catch (_: Exception) {
            0.5f
        }
    }

    fun currentVolume(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    // ---------- Controles somem sozinhos (só tocando e sem interação) ----------
    LaunchedEffect(controlsVisible, state.isPlaying, isScrubbing, speedMenuOpen, interactionTick) {
        if (controlsVisible && state.isPlaying && !isScrubbing && !speedMenuOpen) {
            delay(3000)
            controlsVisible = false
        }
    }

    // Pausou: os controles ficam visíveis
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) controlsVisible = true
    }

    LaunchedEffect(optimisticPositionMs) {
        if (optimisticPositionMs != null) {
            delay(500)
            optimisticPositionMs = null
        }
    }

    LaunchedEffect(seekFeedback?.id) {
        if (seekFeedback != null) {
            delay(700)
            seekFeedback = null
        }
    }

    LaunchedEffect(adjustTick) {
        if (adjustVisible) {
            delay(700)
            adjustVisible = false
        }
    }

    // ---------- Orientação automática pelo tamanho do vídeo (sem bloquear a UI) ----------
    DisposableEffect(exoPlayer, activity) {
        fun applyOrientation(size: VideoSize) {
            if (size.width <= 0 || size.height <= 0) return
            activity?.requestedOrientation = if (size.width > size.height) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            }
        }

        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                applyOrientation(videoSize)
            }
        }

        if (exoPlayer != null) {
            playbackSpeed = exoPlayer.playbackParameters.speed
            exoPlayer.addListener(listener)
            applyOrientation(exoPlayer.videoSize)
        }

        onDispose {
            exoPlayer?.removeListener(listener)
            try {
                exoPlayer?.setPlaybackSpeed(1f)
            } catch (_: Exception) {
            }
        }
    }

    // ---------- Tela cheia (só esconde as barras; não mexe no edge-to-edge do app) ----------
    DisposableEffect(activity) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val originalCutoutMode = if (Build.VERSION.SDK_INT >= 28) {
            window?.attributes?.layoutInDisplayCutoutMode
        } else {
            null
        }

        if (window != null) {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

            if (Build.VERSION.SDK_INT >= 28) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (window != null) {
                WindowInsetsControllerCompat(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())

                // Devolve o brilho original (antes ficava alterado no app inteiro)
                window.attributes = window.attributes.apply {
                    screenBrightness = originalBrightness
                    if (Build.VERSION.SDK_INT >= 28 && originalCutoutMode != null) {
                        layoutInDisplayCutoutMode = originalCutoutMode
                    }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                Lifecycle.Event.ON_RESUME -> viewModel.onResume()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler {
        if (speedMenuOpen) speedMenuOpen = false else leave()
    }

    // A miniatura só cobre o vídeo até o primeiro frame (antes aparecia de novo a cada buffering)
    var firstFrameReady by remember(state.currentVideo.path) { mutableStateOf(false) }
    LaunchedEffect(state.playerState, state.currentVideo.path) {
        if (state.playerState == PlayerState.READY) firstFrameReady = true
    }

    val pressSpec = remember { tween<Float>(durationMillis = 240, easing = FastOutSlowInEasing) }
    val sliderInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // ---------- Vídeo ----------
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = exoPlayer
                    useController = false
                    controllerAutoShow = false
                    controllerHideOnTouch = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setKeepContentOnPlayerReset(true)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) view.player = exoPlayer
                view.keepScreenOn = state.isPlaying
            },
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = !firstFrameReady,
            enter = fadeIn(),
            exit = fadeOut(tween(300))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(state.currentVideo.path)
                    .videoFrameMillis(1000)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // ---------- Gestos ----------
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            tryAwaitRelease()
                            if (isBoosting) {
                                isBoosting = false
                                exoPlayer?.setPlaybackSpeed(playbackSpeed)
                            }
                        },
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            val forward = offset.x >= size.width / 2f
                            viewModel.seekBy(if (forward) SeekStepMs else -SeekStepMs)

                            val previous = seekFeedback
                            val total = if (previous != null && previous.forward == forward) {
                                previous.totalSeconds + 10
                            } else {
                                10
                            }
                            lastSeekForward = forward
                            lastSeekSeconds = total
                            seekFeedback = SeekFeedback(forward, total, System.nanoTime())
                        },
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            isBoosting = true
                            exoPlayer?.setPlaybackSpeed(BoostSpeed)
                        }
                    )
                }
                .pointerInput(Unit) {
                    var type = AdjustmentType.VOLUME
                    var startLevel = 0f
                    var accumulated = 0f

                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            type = if (offset.x < size.width / 2f) {
                                AdjustmentType.BRIGHTNESS
                            } else {
                                AdjustmentType.VOLUME
                            }
                            accumulated = 0f
                            startLevel = if (type == AdjustmentType.BRIGHTNESS) {
                                currentBrightness()
                            } else {
                                currentVolume()
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            // Acumula o arrasto (antes cada evento era pequeno demais e nada mudava)
                            accumulated += -dragAmount / (size.height * 0.7f)
                            val level = (startLevel + accumulated).coerceIn(0f, 1f)

                            if (type == AdjustmentType.BRIGHTNESS) {
                                val window = activity?.window
                                if (window != null) {
                                    window.attributes = window.attributes.apply {
                                        screenBrightness = level.coerceAtLeast(0.01f)
                                    }
                                }
                            } else {
                                val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                val target = (level * max).roundToInt()
                                if (target != audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                                }
                            }

                            adjustType = type
                            adjustLevel = level
                            adjustVisible = true
                            adjustTick++
                        }
                    )
                }
        )

        // ---------- Feedback do toque duplo ----------
        AnimatedVisibility(
            visible = seekFeedback?.forward == false,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(260)),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            VideoPlayerSeekFeedback(forward = false, seconds = lastSeekSeconds)
        }
        AnimatedVisibility(
            visible = seekFeedback?.forward == true,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(260)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            VideoPlayerSeekFeedback(forward = true, seconds = lastSeekSeconds)
        }

        // ---------- Indicador de brilho / volume ----------
        AnimatedVisibility(
            visible = adjustVisible,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(250)),
            modifier = Modifier
                .align(if (adjustType == AdjustmentType.BRIGHTNESS) Alignment.CenterStart else Alignment.CenterEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = 28.dp)
        ) {
            VideoPlayerLevelIndicator(type = adjustType, level = adjustLevel)
        }

        // ---------- Aviso de 2x (segurando a tela) ----------
        AnimatedVisibility(
            visible = isBoosting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(top = 20.dp)
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.FastForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = speedLabel(BoostSpeed),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // ---------- Buffering ----------
        AnimatedVisibility(
            visible = state.playerState == PlayerState.BUFFERING,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                LoadingIndicator(modifier = Modifier
                    .size(72.dp)
                    .padding(10.dp))
            }
        }

        // ---------- Degradês (só aparecem junto com os controles) ----------
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))
                    )
            )
        }
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))
                    )
            )
        }

        // ---------- Topo ----------
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { -it / 3 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VideoPlayerGlassButton(onClick = { leave() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.currentVideo.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = GoogleSansRounded),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.currentVideo.folderName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    Surface(
                        onClick = {
                            touch()
                            speedMenuOpen = true
                        },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.38f),
                        contentColor = Color.White
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = speedLabel(playbackSpeed),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = speedMenuOpen,
                        onDismissRequest = { speedMenuOpen = false }
                    ) {
                        PlaybackSpeeds.forEach { speed ->
                            val selected = speed == playbackSpeed
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = speedLabel(speed),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null)
                                    } else {
                                        Spacer(Modifier.size(24.dp))
                                    }
                                },
                                onClick = {
                                    setSpeed(speed)
                                    speedMenuOpen = false
                                }
                            )
                        }
                    }
                }

                VideoPlayerGlassButton(
                    onClick = {
                        touch()
                        activity?.requestedOrientation =
                            if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ScreenRotation,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // ---------- Base (progresso + controles no estilo do player de música) ----------
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val duration = state.durationMs
            val positionMs = optimisticPositionMs ?: state.currentPositionMs
            val progress = when {
                isScrubbing -> scrubValue
                duration > 0 -> (positionMs.toFloat() / duration).coerceIn(0f, 1f)
                else -> 0f
            }
            val displayedPosition = if (isScrubbing) (scrubValue * duration).toLong() else positionMs

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp)
            ) {
                WavySliderExpressive(
                    value = progress,
                    onValueChange = { value ->
                        isScrubbing = true
                        scrubValue = value
                    },
                    onValueChangeFinished = {
                        val target = (scrubValue * duration).toLong()
                        viewModel.seekTo(target)
                        optimisticPositionMs = target
                        isScrubbing = false
                    },
                    interactionSource = sliderInteraction,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                    thumbColor = Color.White,
                    isPlaying = state.isPlaying,
                    trackEdgePadding = 4.dp,
                    semanticsLabel = "Video position",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = VideoUtils.formatDuration(displayedPosition),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = VideoUtils.formatDuration(duration),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                Spacer(Modifier.height(10.dp))

                val glass = Color.White.copy(alpha = 0.16f)
                val glassDisabled = Color.White.copy(alpha = 0.06f)
                val hasPrevious = state.queue.hasPrevious
                val hasNext = state.queue.hasNext

                Row(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VideoPlayerGlassButton(
                        onClick = {
                            touch()
                            viewModel.seekBy(-SeekStepMs)
                        },
                        size = 52.dp
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", modifier = Modifier.size(26.dp))
                    }

                    AnimatedPlaybackControls(
                        modifier = Modifier.weight(1f),
                        isPlayingProvider = { state.isPlaying },
                        onPrevious = {
                            touch()
                            if (hasPrevious) viewModel.goToPrevious()
                        },
                        onPlayPause = {
                            touch()
                            viewModel.playPause()
                        },
                        onNext = {
                            touch()
                            if (hasNext) viewModel.advanceToNext()
                        },
                        height = 68.dp,
                        pressAnimationSpec = pressSpec,
                        releaseDelay = 220L,
                        colorOtherButtons = glass,
                        colorPlayPause = MaterialTheme.colorScheme.primary,
                        tintPlayPauseIcon = MaterialTheme.colorScheme.onPrimary,
                        tintOtherIcons = Color.White,
                        colorPreviousButton = if (hasPrevious) glass else glassDisabled,
                        colorNextButton = if (hasNext) glass else glassDisabled,
                        tintPreviousIcon = Color.White.copy(alpha = if (hasPrevious) 1f else 0.35f),
                        tintNextIcon = Color.White.copy(alpha = if (hasNext) 1f else 0.35f),
                        playPauseIconSize = 32.dp,
                        iconSize = 28.dp
                    )

                    VideoPlayerGlassButton(
                        onClick = {
                            touch()
                            viewModel.seekBy(SeekStepMs)
                        },
                        size = 52.dp
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", modifier = Modifier.size(26.dp))
                    }
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = state.queue.positionDescription,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

// ============================================================
// COMPONENTES
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoPlayerGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.38f),
        contentColor = Color.White
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun VideoPlayerSeekFeedback(forward: Boolean, seconds: Int) {
    val shape = if (forward) {
        RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50)
    } else {
        RoundedCornerShape(topEndPercent = 50, bottomEndPercent = 50)
    }

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.4f)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (forward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = "${if (forward) "+" else "-"}${seconds}s",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun VideoPlayerLevelIndicator(type: AdjustmentType, level: Float) {
    val icon = when {
        type == AdjustmentType.BRIGHTNESS -> Icons.Rounded.BrightnessHigh
        level <= 0.001f -> Icons.Rounded.VolumeOff
        level < 0.5f -> Icons.Rounded.VolumeDown
        else -> Icons.Rounded.VolumeUp
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Black.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )

            Box(
                modifier = Modifier
                    .height(120.dp)
                    .width(8.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(level.coerceIn(0.03f, 1f))
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }

            Text(
                text = "${(level * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}
