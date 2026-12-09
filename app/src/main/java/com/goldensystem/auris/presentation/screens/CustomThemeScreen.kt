// presentation/screens/CustomThemeScreen.kt

package com.goldensystem.auris.presentation.screens

import androidx.annotation.StringRes
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.goldensystem.auris.R
import com.goldensystem.auris.data.preferences.CustomThemeConfig
import com.goldensystem.auris.presentation.viewmodel.CustomThemeViewModel
import com.goldensystem.auris.ui.theme.GoogleSansRounded
import com.goldensystem.auris.ui.theme.customColorScheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ==================== TELA ====================

/** Uma cor editável do tema: como ler do config e como gravar no ViewModel. */
private class ColorSlot(
    @StringRes val labelRes: Int,
    val read: (CustomThemeConfig) -> Int,
    val write: (Int) -> Unit
)

private fun colorSlots(vm: CustomThemeViewModel): List<ColorSlot> = listOf(
    ColorSlot(R.string.custom_theme_primary, { it.primaryColor }, vm::updatePrimaryColor),
    ColorSlot(R.string.custom_theme_secondary, { it.secondaryColor }, vm::updateSecondaryColor),
    ColorSlot(R.string.custom_theme_background, { it.backgroundColor }, vm::updateBackgroundColor),
    ColorSlot(R.string.custom_theme_on_primary, { it.onPrimaryColor }, vm::updateOnPrimaryColor),
    ColorSlot(R.string.custom_theme_on_surface, { it.onSurfaceColor }, vm::updateOnSurfaceColor),
    ColorSlot(R.string.custom_theme_accent, { it.accentColor }, vm::updateAccentColor),
    ColorSlot(R.string.custom_theme_surface_container, { it.surfaceContainerColor }, vm::updateSurfaceContainerColor),
    ColorSlot(R.string.custom_theme_surface_container_low, { it.surfaceContainerLowColor }, vm::updateSurfaceContainerLowColor),
    ColorSlot(R.string.custom_theme_surface_container_high, { it.surfaceContainerHighColor }, vm::updateSurfaceContainerHighColor),
    ColorSlot(R.string.custom_theme_surface_container_lowest, { it.surfaceContainerLowestColor }, vm::updateSurfaceContainerLowestColor)
    // Para reativar as cores avançadas que estavam comentadas, é só adicionar linhas iguais a estas:
    // ColorSlot(R.string.custom_theme_tertiary, { it.tertiaryColor }, vm::updateTertiaryColor),
    // ColorSlot(R.string.custom_theme_on_secondary, { it.onSecondaryColor }, vm::updateOnSecondaryColor),
    // ColorSlot(R.string.custom_theme_secondary_container, { it.secondaryContainerColor }, vm::updateSecondaryContainerColor),
    // ColorSlot(R.string.custom_theme_on_secondary_container, { it.onSecondaryContainerColor }, vm::updateOnSecondaryContainerColor),
    // ColorSlot(R.string.custom_theme_tertiary_container, { it.tertiaryContainerColor }, vm::updateTertiaryContainerColor),
    // ColorSlot(R.string.custom_theme_on_tertiary_container, { it.onTertiaryContainerColor }, vm::updateOnTertiaryContainerColor),
    // ColorSlot(R.string.custom_theme_on_background, { it.onBackgroundColor }, vm::updateOnBackgroundColor),
    // ColorSlot(R.string.custom_theme_surface, { it.surfaceColor }, vm::updateSurfaceColor),
    // ColorSlot(R.string.custom_theme_surface_variant, { it.surfaceVariantColor }, vm::updateSurfaceVariantColor),
    // ColorSlot(R.string.custom_theme_on_surface_variant, { it.onSurfaceVariantColor }, vm::updateOnSurfaceVariantColor),
    // ColorSlot(R.string.custom_theme_error, { it.errorColor }, vm::updateErrorColor),
    // ColorSlot(R.string.custom_theme_on_error, { it.onErrorColor }, vm::updateOnErrorColor),
    // ColorSlot(R.string.custom_theme_error_container, { it.errorContainerColor }, vm::updateErrorContainerColor),
    // ColorSlot(R.string.custom_theme_on_error_container, { it.onErrorContainerColor }, vm::updateOnErrorContainerColor),
    // ColorSlot(R.string.custom_theme_outline, { it.outlineColor }, vm::updateOutlineColor),
    // ColorSlot(R.string.custom_theme_outline_variant, { it.outlineVariantColor }, vm::updateOutlineVariantColor),
    // ColorSlot(R.string.custom_theme_surface_tint, { it.surfaceTintColor }, vm::updateSurfaceTintColor),
    // ColorSlot(R.string.custom_theme_inverse_primary, { it.inversePrimaryColor }, vm::updateInversePrimaryColor),
    // ColorSlot(R.string.custom_theme_inverse_surface, { it.inverseSurfaceColor }, vm::updateInverseSurfaceColor),
    // ColorSlot(R.string.custom_theme_inverse_on_surface, { it.inverseOnSurfaceColor }, vm::updateInverseOnSurfaceColor),
    // ColorSlot(R.string.custom_theme_scrim, { it.scrimColor }, vm::updateScrimColor),
    // ColorSlot(R.string.custom_theme_primary_container, { it.primaryContainerColor }, vm::updatePrimaryContainerColor),
    // ColorSlot(R.string.custom_theme_on_primary_container, { it.onPrimaryContainerColor }, vm::updateOnPrimaryContainerColor),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomThemeScreen(
    navController: NavController,
    viewModel: CustomThemeViewModel = hiltViewModel()
) {
    val config by viewModel.customThemeConfig.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val liveColorScheme = remember(config) { customColorScheme(config, true) }
    val slots = remember(viewModel) { colorSlots(viewModel) }

    var pickerSlot by remember { mutableStateOf<ColorSlot?>(null) }
    var expandedSlot by remember { mutableIntStateOf(0) } // -1 = todas fechadas
    var showResetDialog by remember { mutableStateOf(false) }
    var saveJob by remember { mutableStateOf<Job?>(null) }

    // Salvamento automático com debounce
    LaunchedEffect(config) {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(800)
            viewModel.saveCustomTheme()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            saveJob?.cancel()
            saveJob = scope.launch {
                viewModel.saveCustomTheme()
            }
        }
    }

    LiveThemeScope(colorScheme = liveColorScheme) {
        ThemeEditorScaffold(
            title = stringResource(R.string.custom_theme_title),
            onBackClick = {
                saveJob?.cancel()
                saveJob = scope.launch { viewModel.saveCustomTheme() }
                navController.popBackStack()
            }
        ) {
            item(key = "preview") {
                ThemeLivePreview(
                    config = config,
                    label = stringResource(R.string.custom_theme_current_theme)
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            item(key = "hint") {
                ThemeEditorInfoCard(
                    icon = Icons.Outlined.Palette,
                    body = stringResource(R.string.custom_theme_colors_subtitle)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            item(key = "colors") {
                ThemeEditorGroup(title = stringResource(R.string.custom_theme_custom_colors)) {
                    slots.forEachIndexed { index, slot ->
                        ColorSlotRow(
                            label = stringResource(slot.labelRes),
                            currentColor = slot.read(config),
                            expanded = expandedSlot == index,
                            onToggle = { expandedSlot = if (expandedSlot == index) -1 else index },
                            onColorSelected = slot.write,
                            onCustomColorClick = { pickerSlot = slot }
                        )
                    }
                }
            }

            item(key = "reset") {
                ThemeResetButton(onClick = { showResetDialog = true })
            }
        }

        pickerSlot?.let { slot ->
            ThemeColorPickerDialog(
                initialColor = slot.read(config),
                onColorSelected = { slot.write(it) },
                onDismiss = { pickerSlot = null }
            )
        }

        if (showResetDialog) {
            ThemeResetDialog(
                onConfirm = {
                    showResetDialog = false
                    scope.launch { viewModel.resetToDefault() }
                },
                onDismiss = { showResetDialog = false }
            )
        }
    }
}

// ==================== LINHA DE COR ====================

@Composable
private fun ColorSlotRow(
    label: String,
    currentColor: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onColorSelected: (Int) -> Unit,
    onCustomColorClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "slot_arrow"
    )

    ThemeEditorCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(currentColor))
                    .border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = GoogleSansRounded),
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface
                )
                Text(
                    text = currentColor.toThemeHex(),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.rotate(arrowRotation)
            )
        }

        AnimatedVisibility(visible = expanded) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 14.dp)
            ) {
                items(MAIN_COLORS) { color ->
                    ThemeColorSwatch(
                        color = color,
                        selected = color == currentColor,
                        onClick = { onColorSelected(color) }
                    )
                }
                item {
                    CustomColorButton(onClick = onCustomColorClick)
                }
            }
        }
    }
}

@Composable
private fun CustomColorButton(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier
            .padding(4.dp)
            .size(40.dp),
        shape = RoundedCornerShape(10.dp),
        color = scheme.surfaceContainerHighest,
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.custom_theme_custom_color),
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

// ==================== SELETOR DE COR PERSONALIZADA ====================

private fun parseHexColor(input: String): Color? {
    val normalized = if (input.startsWith("#")) input else "#$input"
    if (normalized.length != 7) return null
    return runCatching { Color(android.graphics.Color.parseColor(normalized)) }.getOrNull()
}

@Composable
private fun ThemeColorPickerDialog(
    initialColor: Int,
    onColorSelected: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var hue by remember { mutableFloatStateOf(Color(initialColor).hue) }
    var saturation by remember { mutableFloatStateOf(Color(initialColor).saturation) }
    var brightness by remember { mutableFloatStateOf(Color(initialColor).brightness) }
    // Texto digitado no campo HEX. Quando for null, o campo acompanha os sliders.
    var hexDraft by remember { mutableStateOf<String?>(null) }

    val selectedColor = remember(hue, saturation, brightness) {
        Color.hsv(hue, saturation, brightness)
    }
    val hexText = hexDraft ?: selectedColor.toArgb().toThemeHex()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.ColorLens,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(stringResource(R.string.custom_theme_custom_color_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Preview da cor escolhida
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(selectedColor)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = selectedColor.toArgb().toThemeHex(),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = GoogleSansRounded),
                        fontWeight = FontWeight.Bold,
                        color = selectedColor.contrastTextColor()
                    )
                }

                HsvSlider(
                    label = stringResource(R.string.custom_theme_hue),
                    valueText = "${hue.toInt()}°",
                    value = hue,
                    onValueChange = {
                        hue = it
                        hexDraft = null
                    },
                    valueRange = 0f..360f,
                    colors = listOf(
                        Color.Red, Color.Yellow, Color.Green,
                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                    )
                )

                HsvSlider(
                    label = stringResource(R.string.custom_theme_saturation),
                    valueText = "${(saturation * 100).toInt()}%",
                    value = saturation,
                    onValueChange = {
                        saturation = it
                        hexDraft = null
                    },
                    valueRange = 0f..1f,
                    colors = listOf(
                        Color.hsv(hue, 0f, brightness),
                        Color.hsv(hue, 1f, brightness)
                    )
                )

                HsvSlider(
                    label = stringResource(R.string.custom_theme_brightness),
                    valueText = "${(brightness * 100).toInt()}%",
                    value = brightness,
                    onValueChange = {
                        brightness = it
                        hexDraft = null
                    },
                    valueRange = 0f..1f,
                    colors = listOf(
                        Color.Black,
                        Color.hsv(hue, saturation, 1f)
                    )
                )

                OutlinedTextField(
                    value = hexText,
                    onValueChange = { input ->
                        hexDraft = input
                        parseHexColor(input)?.let { parsed ->
                            hue = parsed.hue
                            saturation = parsed.saturation
                            brightness = parsed.brightness
                        }
                    },
                    label = { Text("HEX") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = hexDraft != null && parseHexColor(hexDraft ?: "") == null,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onColorSelected(selectedColor.toArgb())
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.custom_theme_apply_color))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.custom_theme_cancel))
            }
        }
    )
}

@Composable
private fun HsvSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    colors: List<Color>
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Text(
                    text = valueText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(colors)),
            contentAlignment = Alignment.Center
        ) {
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                )
            )
        }
    }
}

// ==================== UTILITÁRIOS ====================

fun Color.contrastTextColor(): Color {
    val luminance = (0.299 * red + 0.587 * green + 0.114 * blue)
    return if (luminance > 0.5) Color.Black else Color.White
}

private val Color.hue: Float
    get() {
        val max = maxOf(red, green, blue)
        val min = minOf(red, green, blue)
        val delta = max - min

        if (delta == 0f) return 0f

        val hue = when (max) {
            red -> ((green - blue) / delta) % 6f
            green -> ((blue - red) / delta) + 2f
            else -> ((red - green) / delta) + 4f
        }

        var hueDegrees = hue * 60f
        if (hueDegrees < 0) hueDegrees += 360f
        if (hueDegrees >= 360f) hueDegrees -= 360f

        return hueDegrees
    }

private val Color.saturation: Float
    get() {
        val max = maxOf(red, green, blue)
        val min = minOf(red, green, blue)
        return if (max == 0f) 0f else (max - min) / max
    }

private val Color.brightness: Float
    get() = maxOf(red, green, blue)

// Cores
val MAIN_COLORS = listOf(
    0xFF000000.toInt(), 0xFF795548.toInt(), 0xFFE53935.toInt(),
    0xFFFF9800.toInt(), 0xFFFFEB3B.toInt(), 0xFF8BC34A.toInt(),
    0xFF2E7D32.toInt(), 0xFF42A5F5.toInt(), 0xFF0D47A1.toInt(),
    0xFF7B1FA2.toInt(), 0xFFE91E63.toInt(), 0xFFFFFFFF.toInt()
)

val ADDITIONAL_COLORS = listOf(
    0xFFFF6F00.toInt(), 0xFF00BCD4.toInt(), 0xFF00E676.toInt(),
    0xFFFF4081.toInt(), 0xFF651FFF.toInt(), 0xFF2979FF.toInt(),
    0xFFFF6E40.toInt(), 0xFFF50057.toInt(), 0xFF00E5FF.toInt(),
    0xFF76FF03.toInt(), 0xFFD500F9.toInt(), 0xFFFFAB00.toInt()
)
