package com.goldensystem.auris.presentation.components.external

import android.graphics.RuntimeShader
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.goldensystem.auris.presentation.components.OptimizedAlbumArt
import com.goldensystem.auris.presentation.components.WavyMusicSlider
import com.goldensystem.auris.presentation.components.player.AnimatedPlaybackControls
import com.goldensystem.auris.presentation.viewmodel.PlayerViewModel
import com.goldensystem.auris.utils.formatDuration
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

// ---------------------------------------------------------------------------
// Paleta da borda (a mesma usada no shader e no fallback)
// ---------------------------------------------------------------------------

private val GlowCyan = Color(0xFF22D3EE)
private val GlowBlue = Color(0xFF3B82F6)
private val GlowViolet = Color(0xFF8B5CF6)
private val GlowMagenta = Color(0xFFF24DC7)

/** Duração de um ciclo completo do shader. Tudo nele é periódico nesse valor, então não há "pulo" no reinício. */
private const val GLOW_LOOP_MS = 24_000

// ---------------------------------------------------------------------------
// SHADER AGSL (Android 13+)
//
// Camadas:
//  1. Fio neon fino colado na borda
//  2. Halo curto ao redor do fio
//  3. Bloom largo em "cortinas de aurora" que esticam para dentro onde a energia passa
//  4. Dois cometas de luz em sentidos opostos (cauda longa, ponta quente quase branca)
//  5. Faíscas que piscam perto da borda
//
// Todas as unidades de espessura são em dp (uniform density) e o raio do canto
// acompanha o canto físico da tela (uniform cornerRadius, em px).
// ---------------------------------------------------------------------------
private val EDGE_GLOW_SHADER = """
    uniform float2 resolution;
    uniform float phase;          // 0..1, ciclo que se repete sem emenda
    uniform float density;        // px por dp
    uniform float cornerRadius;   // px
    uniform float intensity;      // 1 = tocando, menor = pausado

    const float PI = 3.14159265359;
    const float TAU = 6.28318530718;

    float hash11(float n) {
        return fract(sin(n * 127.1) * 43758.5453);
    }

    // Distância assinada de um retângulo arredondado (negativo = dentro).
    float roundedBoxSdf(float2 p, float2 halfSize, float r) {
        float2 q = abs(p) - halfSize + r;
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    // Posição 0..1 ao longo do perímetro, começando no meio do topo, sentido horário.
    // Usa simetria por quadrante: não há emendas nem regiões "sem dono".
    float perimeterT(float2 p, float2 halfSize, float r) {
        float2 b = halfSize - r;
        float arc = r * PI * 0.5;
        float quarter = b.x + arc + b.y;

        float2 a = abs(p);
        float2 d = a - b;

        float s;
        if (d.x > 0.0 && d.y > 0.0) {
            // canto
            s = b.x + r * atan(d.x, d.y);
        } else if (d.x <= d.y) {
            // lado de cima/baixo
            s = min(a.x, b.x);
        } else {
            // lado esquerdo/direito
            s = b.x + arc + max(b.y - a.y, 0.0);
        }

        float pos;
        if (p.x >= 0.0) {
            pos = (p.y < 0.0) ? s : 2.0 * quarter - s;
        } else {
            pos = (p.y >= 0.0) ? 2.0 * quarter + s : 4.0 * quarter - s;
        }
        return pos / (4.0 * quarter);
    }

    // Ciano -> azul -> violeta -> magenta e volta (ida e volta, sem salto de cor).
    float3 palette(float t) {
        float3 cyan = float3(0.133, 0.827, 0.933);
        float3 blue = float3(0.231, 0.510, 0.965);
        float3 violet = float3(0.545, 0.361, 0.965);
        float3 magenta = float3(0.949, 0.302, 0.780);

        float u = 1.0 - abs(2.0 * fract(t) - 1.0);
        float x = u * 3.0;

        float3 c = mix(cyan, blue, smoothstep(0.0, 1.0, x));
        c = mix(c, violet, smoothstep(1.0, 2.0, x));
        c = mix(c, magenta, smoothstep(2.0, 3.0, x));
        return c;
    }

    // Cometa: frente curtíssima, cauda longa que some antes de dar a volta.
    // dir = 1 anda no sentido horário, dir = -1 no anti-horário.
    float comet(float t, float head, float dir, float tailLen, float frontLen) {
        float sd = fract(dir * (head - t) + 0.5) - 0.5;
        float tail = exp(-max(sd, 0.0) / tailLen) * (1.0 - smoothstep(0.22, 0.5, sd));
        float front = exp(min(sd, 0.0) / frontLen);
        return sd >= 0.0 ? tail : front;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = resolution * 0.5;
        float2 p = fragCoord - halfSize;
        float r = clamp(cornerRadius, 8.0, min(halfSize.x, halfSize.y) - 2.0);

        // Profundidade em dp a partir da borda da tela.
        float d = (-roundedBoxSdf(p, halfSize, r)) / density;
        if (d < 0.0 || d > 96.0) {
            return half4(0.0);
        }

        float ph = phase * TAU;
        float t = perimeterT(p, halfSize, r);

        // --- Energia: dois cometas em sentidos opostos --------------------
        float cA = comet(t, fract(phase * 3.0), 1.0, 0.16, 0.008);
        float cB = comet(t, fract(0.5 - phase * 2.0), -1.0, 0.11, 0.008);
        float energy = clamp((cA + cB * 0.8) * intensity, 0.0, 1.5);

        // --- Cortinas de aurora (raios que entram na tela) ------------------
        float rays = 0.5 + 0.5 * sin(t * TAU * 26.0 + sin(t * TAU * 5.0 + ph) * 2.2 - ph * 2.0);

        // --- Cor ---------------------------------------------------------
        float3 col = palette(t * 2.0 + phase + d * 0.004);
        float3 lineCol = mix(col, float3(0.95, 0.99, 1.0), clamp(energy, 0.0, 1.0) * 0.75);

        // --- Camadas --------------------------------------------------------
        float breathing = 0.9 + 0.1 * sin(ph * 6.0);

        float lineD = d - 1.8;
        float neon = exp(-(lineD * lineD) / 0.9);
        float halo = exp(-max(lineD, 0.0) / 7.0);

        float reach = 14.0 + 34.0 * rays * min(energy, 1.0);
        float bloom = exp(-d / reach);
        float ambient = exp(-d / 22.0) * (0.55 + 0.45 * rays);

        float neonI = neon * (0.40 + 0.95 * energy) * breathing;
        float haloI = halo * (0.10 + 0.50 * energy);
        float bloomI = bloom * (0.05 + 0.34 * energy) * (0.55 + 0.45 * rays);
        float ambientI = ambient * 0.10;

        // --- Faíscas ------------------------------------------------------
        float cells = 90.0;
        float ci = floor(t * cells);
        float cf = fract(t * cells) - 0.5;
        float h1 = hash11(ci);
        float h2 = hash11(ci + 31.7);
        float perimPx = 4.0 * (halfSize.x + halfSize.y - 2.0 * r) + TAU * r;
        float cellDp = perimPx / density / cells;
        float sx = cf * cellDp;
        float sy = d - (4.0 + h2 * 22.0);
        float twinkle = pow(max(sin(ph * (2.0 + floor(h1 * 4.0)) + h1 * TAU), 0.0), 8.0);
        float spark = exp(-(sx * sx + sy * sy) / 3.0) * twinkle * step(0.55, h1);

        // --- Composição (luz aditiva, saída premultiplicada) ------------------
        float3 rgb = col * (haloI + bloomI + ambientI)
                   + lineCol * neonI
                   + mix(col, float3(1.0), 0.7) * spark * (0.35 + energy) * 0.9;

        // Some suavemente no limite para não aparecer um corte seco.
        rgb *= 1.0 - smoothstep(60.0, 96.0, d);

        float a = clamp(max(rgb.x, max(rgb.y, rgb.z)), 0.0, 1.0);
        if (a < 0.002) {
            return half4(0.0);
        }
        rgb = min(rgb, float3(1.0));

        // Dither leve para evitar faixas (banding) nos gradientes largos.
        float dither = (fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
        a = clamp(a + dither, 0.0, 1.0);
        rgb = clamp(rgb + dither, 0.0, a);

        return half4(rgb, a);
    }
""".trimIndent()

// ---------------------------------------------------------------------------
// Overlay
// ---------------------------------------------------------------------------

@OptIn(UnstableApi::class)
@Composable
fun ExternalPlayerOverlay(
    playerViewModel: PlayerViewModel,
    onDismiss: () -> Unit,
    onOpenFullPlayer: () -> Unit
) {
    val stablePlayerState by playerViewModel.stablePlayerState.collectAsStateWithLifecycle()
    val playbackPosition by playerViewModel.currentPlaybackPosition.collectAsStateWithLifecycle()
    val remotePosition by playerViewModel.remotePosition.collectAsStateWithLifecycle()
    val isRemotePlaybackActive by playerViewModel.isRemotePlaybackActive.collectAsStateWithLifecycle()
    val currentSong = stablePlayerState.currentSong
    val externalError by playerViewModel.externalPlaybackError.collectAsStateWithLifecycle()

    var hasEverHadSong by remember { mutableStateOf(false) }

    LaunchedEffect(currentSong) {
        if (currentSong != null) {
            hasEverHadSong = true
        } else if (hasEverHadSong) {
            onDismiss()
        }
    }

    BackHandler {
        onDismiss()
    }

    val controlAnimationSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        )
    }

    // Entrada: a borda acende devagar e o card sobe com uma mola leve.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val glowIn by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
        label = "GlowIn"
    )
    val cardIn by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow
        ),
        label = "CardIn"
    )

    val safePadding = WindowInsets.safeDrawing.asPaddingValues()
    val bottomPadding = safePadding.calculateBottomPadding()

    Box(
        modifier = Modifier.fillMaxSize()
    ) {

        // Borda luminosa
        EdgeGlowBorder(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = glowIn },
            isPlaying = stablePlayerState.isPlaying
        )

        // Faixa de erro visível independente do estado do player
        if (externalError != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = safePadding.calculateTopPadding() + 24.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "ERRO:\n$externalError",
                    color = Color(0xFFFF5252),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Área externa → fecha
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    onDismiss()
                }
        )

        if (currentSong != null) {

            val totalDuration = stablePlayerState.totalDuration.coerceAtLeast(0L)

            val rawPosition =
                if (isRemotePlaybackActive) remotePosition else playbackPosition

            val position = rawPosition.coerceIn(0L, totalDuration)

            val progressFraction =
                if (totalDuration > 0L) position.toFloat() / totalDuration else 0f

            var sliderPosition by remember(currentSong.id) {
                mutableStateOf(progressFraction)
            }

            var isUserScrubbing by remember {
                mutableStateOf(false)
            }

            LaunchedEffect(progressFraction) {
                if (!isUserScrubbing) {
                    sliderPosition = progressFraction
                }
            }

            val cardShape = RoundedCornerShape(26.dp)

            /*
             * Card de vidro: translúcido, com um filete de luz no contorno
             * que conversa com a paleta da borda.
             */
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = bottomPadding + 14.dp)
                    .graphicsLayer {
                        alpha = cardIn.coerceIn(0f, 1f)
                        translationY = (1f - cardIn) * 72.dp.toPx()
                    }
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF071923).copy(alpha = 0.72f),
                                Color(0xFF0A1024).copy(alpha = 0.80f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.30f),
                                GlowCyan.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.04f),
                                GlowViolet.copy(alpha = 0.24f)
                            )
                        ),
                        shape = cardShape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        // Consome o clique.
                    }
                    .padding(
                        horizontal = 16.dp,
                        vertical = 14.dp
                    )
            ) {

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    // Capa + informações
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        OptimizedAlbumArt(
                            uri = currentSong.albumArtUriString,
                            title = currentSong.title,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {

                            Text(
                                text = currentSong.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color(0xFFE8FAFF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Text(
                                text = currentSong.displayArtist,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9DD9E8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Barra de progresso
                    WavyMusicSlider(
                        value = sliderPosition,
                        onValueChange = { newValue ->
                            isUserScrubbing = true
                            sliderPosition = newValue.coerceIn(0f, 1f)
                        },
                        onValueChangeFinished = {
                            val targetPosition =
                                (sliderPosition * totalDuration).roundToLong()

                            playerViewModel.seekTo(targetPosition)

                            isUserScrubbing = false
                        },
                        waveLength = 30.dp,
                        isPlaying = stablePlayerState.isPlaying,
                        isWaveEligible = true,
                        semanticsLabel = "Playback position"
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Tempos
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {

                        Text(
                            text = formatDuration(position),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8CCBD9)
                        )

                        Text(
                            text = formatDuration(totalDuration),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8CCBD9)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Controles
                    AnimatedPlaybackControls(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),

                        isPlayingProvider = { stablePlayerState.isPlaying },

                        onPrevious = playerViewModel::previousSong,

                        onPlayPause = playerViewModel::playPause,

                        onNext = playerViewModel::nextSong,

                        height = 60.dp,

                        pressAnimationSpec = controlAnimationSpec,

                        colorOtherButtons = Color(0xFF1D4E67).copy(alpha = 0.38f),

                        colorPlayPause = Color(0xFF16BFD4).copy(alpha = 0.30f),

                        tintPlayPauseIcon = Color(0xFFD9FAFF),

                        tintOtherIcons = Color(0xFF9DE8F5)
                    )

                    Spacer(modifier = Modifier.height(2.dp))
                }
            }

        } else {

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomPadding + 40.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color(0xFF35D5E8)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Borda luminosa
// ---------------------------------------------------------------------------

@Composable
private fun EdgeGlowBorder(
    modifier: Modifier = Modifier,
    isPlaying: Boolean
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        EdgeGlowBorderShader(modifier, isPlaying)
    } else {
        EdgeGlowBorderFallback(modifier, isPlaying)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun EdgeGlowBorderShader(
    modifier: Modifier = Modifier,
    isPlaying: Boolean
) {
    val transition = rememberInfiniteTransition(label = "EdgeGlowShader")

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = GLOW_LOOP_MS,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ShaderPhase"
    )

    // Pausou? A borda acalma. Tocando? Os cometas acendem.
    val intensity by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.4f,
        animationSpec = tween(durationMillis = 800),
        label = "GlowIntensity"
    )

    val cornerPx = rememberScreenCornerRadiusPx()

    val shader = remember { RuntimeShader(EDGE_GLOW_SHADER) }
    val shaderBrush = remember(shader) { ShaderBrush(shader) }

    Canvas(modifier = modifier) {
        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("phase", phase)
        shader.setFloatUniform("density", density)
        shader.setFloatUniform("cornerRadius", cornerPx)
        shader.setFloatUniform("intensity", intensity)

        drawRect(brush = shaderBrush)
    }
}

/**
 * Android 12 a 12L: sem AGSL, então desenhamos camadas de contorno com
 * gradiente cônico que gira. Fica bem mais vivo que um traço estático.
 */
@Composable
private fun EdgeGlowBorderFallback(
    modifier: Modifier = Modifier,
    isPlaying: Boolean
) {
    val transition = rememberInfiniteTransition(label = "EdgeGlowFallback")

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 12_000,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "FallbackPhase"
    )

    val intensity by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.5f,
        animationSpec = tween(durationMillis = 800),
        label = "FallbackIntensity"
    )

    val cornerPx = rememberScreenCornerRadiusPx()

    Canvas(modifier = modifier) {
        val stops = 12
        val colors = List(stops + 1) { i ->
            auroraColor(i / stops.toFloat() * 2f + phase)
        }
        val brush = Brush.sweepGradient(
            colors = colors,
            center = Offset(size.width / 2f, size.height / 2f)
        )

        val layers = listOf(
            56.dp to 0.05f,
            34.dp to 0.08f,
            20.dp to 0.13f,
            10.dp to 0.22f,
            4.dp to 0.50f,
            1.6.dp to 0.95f
        )

        layers.forEach { (strokeDp, layerAlpha) ->
            drawRoundRect(
                brush = brush,
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = strokeDp.toPx()),
                alpha = layerAlpha * intensity
            )
        }
    }
}

/** Mesma lógica da função palette() do shader: ciano → azul → violeta → magenta e volta. */
private fun auroraColor(t: Float): Color {
    val u = 1f - abs(2f * (t - floor(t)) - 1f)
    val x = u * 3f
    return when {
        x < 1f -> lerp(GlowCyan, GlowBlue, x)
        x < 2f -> lerp(GlowBlue, GlowViolet, x - 1f)
        else -> lerp(GlowViolet, GlowMagenta, x - 2f)
    }
}

/**
 * Raio do canto físico da tela (Android 12+). Assim a luz contorna o aparelho
 * de verdade em vez de um canto genérico. Sem informação, usa 40dp.
 */
@Composable
private fun rememberScreenCornerRadiusPx(): Float {
    val view = LocalView.current
    val density = LocalDensity.current

    return remember(view, density) {
        val fromDevice =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                readDeviceCornerRadiusPx(view)
            } else {
                0f
            }

        if (fromDevice > 0f) fromDevice else with(density) { 40.dp.toPx() }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun readDeviceCornerRadiusPx(view: View): Float {
    val insets = view.rootWindowInsets ?: return 0f

    val positions = intArrayOf(
        RoundedCorner.POSITION_TOP_LEFT,
        RoundedCorner.POSITION_TOP_RIGHT,
        RoundedCorner.POSITION_BOTTOM_LEFT,
        RoundedCorner.POSITION_BOTTOM_RIGHT
    )

    var largest = 0
    for (position in positions) {
        val radius = insets.getRoundedCorner(position)?.radius ?: 0
        if (radius > largest) largest = radius
    }
    return largest.toFloat()
}
