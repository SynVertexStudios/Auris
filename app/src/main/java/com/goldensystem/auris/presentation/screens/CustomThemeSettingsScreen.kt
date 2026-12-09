package com.goldensystem.auris.presentation.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.goldensystem.auris.R
import com.goldensystem.auris.data.performance.DevicePerformanceTier
import com.goldensystem.auris.data.preferences.WallpaperType
import com.goldensystem.auris.presentation.navigation.Screen
import com.goldensystem.auris.presentation.navigation.navigateSafely
import com.goldensystem.auris.presentation.viewmodel.CustomThemeViewModel
import com.goldensystem.auris.presentation.viewmodel.DevicePerformanceViewModel
import com.goldensystem.auris.presentation.viewmodel.ExperimentalFeaturesViewModel
import com.goldensystem.auris.ui.theme.customColorScheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CustomThemeSettingsScreen(
    navController: NavController,
    viewModel: CustomThemeViewModel = hiltViewModel(),
    experimentalViewModel: ExperimentalFeaturesViewModel = hiltViewModel(),
    devicePerfViewModel: DevicePerformanceViewModel = hiltViewModel()
) {
    val config by viewModel.customThemeConfig.collectAsStateWithLifecycle()
    val liveColorScheme = remember(config) { customColorScheme(config, true) }
    val useAuroraGlassUi by experimentalViewModel.useAuroraGlassUi.collectAsStateWithLifecycle()

    val perfState by devicePerfViewModel.uiState.collectAsStateWithLifecycle()
    val deviceTier = perfState.tier

    var showPresetsSheet by remember { mutableStateOf(false) }
    var showAuroraWarning by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var isResetting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Auto-desativa o Aurora Glass se o aparelho for rebaixado para BAIXO
    LaunchedEffect(deviceTier) {
        if (deviceTier == DevicePerformanceTier.BAIXO && useAuroraGlassUi) {
            experimentalViewModel.setUseAuroraGlassUi(false)
        }
    }

    val wallpaperTypeLabel = when (config.wallpaperType) {
        WallpaperType.SOLID -> stringResource(R.string.wallpaper_type_solid)
        WallpaperType.GALLERY -> stringResource(R.string.wallpaper_type_gallery)
        WallpaperType.SERVER -> stringResource(R.string.wallpaper_type_server)
    }
    val previewLabel = "${stringResource(R.string.custom_theme_current_theme)} · $wallpaperTypeLabel"

    LiveThemeScope(colorScheme = liveColorScheme) {
        ThemeEditorScaffold(
            title = stringResource(R.string.custom_theme_settings_title),
            onBackClick = { navController.popBackStack() }
        ) {
            item(key = "preview") {
                ThemeLivePreview(config = config, label = previewLabel)
                Spacer(modifier = Modifier.height(8.dp))
            }

            item(key = "personalization") {
                ThemeEditorGroup(title = stringResource(R.string.custom_theme_personalization)) {
                    SettingsItem(
                        title = stringResource(R.string.custom_theme_presets),
                        subtitle = stringResource(R.string.custom_theme_presets_subtitle),
                        leadingIcon = {
                            Icon(Icons.Outlined.Palette, null, tint = MaterialTheme.colorScheme.secondary)
                        },
                        trailingIcon = {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                stringResource(R.string.cd_open),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = { showPresetsSheet = true }
                    )
                    SettingsItem(
                        title = stringResource(R.string.custom_theme_wallpaper),
                        subtitle = when (config.wallpaperType) {
                            WallpaperType.SOLID -> stringResource(R.string.custom_theme_wallpaper_solid_subtitle)
                            WallpaperType.GALLERY -> stringResource(R.string.custom_theme_wallpaper_gallery_subtitle)
                            WallpaperType.SERVER -> stringResource(R.string.custom_theme_wallpaper_server_subtitle)
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Wallpaper, null, tint = MaterialTheme.colorScheme.secondary)
                        },
                        trailingIcon = {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                stringResource(R.string.cd_open),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = { navController.navigateSafely(Screen.Wallpaper.route) }
                    )
                }
            }

            item(key = "advanced") {
                ThemeEditorGroup(title = stringResource(R.string.custom_theme_advance_section)) {
                    SettingsItem(
                        title = stringResource(R.string.custom_theme_edit_colors),
                        subtitle = stringResource(R.string.custom_theme_edit_colors_subtitle),
                        leadingIcon = {
                            Icon(Icons.Outlined.ColorLens, null, tint = MaterialTheme.colorScheme.secondary)
                        },
                        trailingIcon = {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                stringResource(R.string.cd_open),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = { navController.navigateSafely(Screen.CustomTheme.route) }
                    )
                }
            }

            item(key = "experimental") {
                ThemeEditorGroup(title = stringResource(R.string.custom_theme_experimental_section)) {
                    when (deviceTier) {
                        // Aparelho fraco: não dá pra ligar, então mostramos só o aviso
                        DevicePerformanceTier.BAIXO -> {
                            ThemeEditorInfoCard(
                                icon = Icons.Outlined.Science,
                                title = stringResource(R.string.custom_theme_experimental_aurora_glass_title),
                                body = stringResource(R.string.custom_theme_experimental_aurora_glass_not_supported)
                            )
                        }

                        // Aparelho médio: pede confirmação antes de ligar
                        DevicePerformanceTier.MEDIO -> {
                            SwitchSettingItem(
                                title = stringResource(R.string.custom_theme_experimental_aurora_glass_title),
                                subtitle = stringResource(R.string.custom_theme_experimental_aurora_glass_subtitle),
                                checked = useAuroraGlassUi,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        showAuroraWarning = true
                                    } else {
                                        experimentalViewModel.setUseAuroraGlassUi(false)
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Science, null, tint = MaterialTheme.colorScheme.secondary)
                                }
                            )
                        }

                        DevicePerformanceTier.BOM -> {
                            SwitchSettingItem(
                                title = stringResource(R.string.custom_theme_experimental_aurora_glass_title),
                                subtitle = stringResource(R.string.custom_theme_experimental_aurora_glass_subtitle),
                                checked = useAuroraGlassUi,
                                onCheckedChange = { experimentalViewModel.setUseAuroraGlassUi(it) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Science, null, tint = MaterialTheme.colorScheme.secondary)
                                }
                            )
                        }
                    }
                }
            }

            item(key = "reset") {
                ThemeResetButton(
                    enabled = !isResetting,
                    onClick = { showResetDialog = true }
                )
            }
        }

        if (showPresetsSheet) {
            ThemePresetsBottomSheet(
                viewModel = viewModel,
                onDismiss = { showPresetsSheet = false }
            )
        }

        if (showResetDialog) {
            ThemeResetDialog(
                onConfirm = {
                    showResetDialog = false
                    scope.launch {
                        isResetting = true
                        viewModel.resetToDefault()
                        viewModel.saveCustomTheme()
                        delay(300)
                        isResetting = false
                    }
                },
                onDismiss = { showResetDialog = false }
            )
        }

        // Aviso para aparelhos de desempenho MÉDIO
        if (showAuroraWarning) {
            AlertDialog(
                onDismissRequest = { showAuroraWarning = false },
                icon = {
                    Icon(
                        Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                title = { Text(stringResource(R.string.custom_theme_aurora_warning_title)) },
                text = { Text(stringResource(R.string.custom_theme_aurora_warning_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            experimentalViewModel.setUseAuroraGlassUi(true)
                            showAuroraWarning = false
                        }
                    ) {
                        Text(stringResource(R.string.action_continue))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAuroraWarning = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
    }
}
