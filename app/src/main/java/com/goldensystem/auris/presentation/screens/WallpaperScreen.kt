// presentation/screens/WallpaperScreen.kt

package com.goldensystem.auris.presentation.screens

import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.goldensystem.auris.R
import com.goldensystem.auris.data.preferences.CustomThemeConfig
import com.goldensystem.auris.data.preferences.WallpaperType
import com.goldensystem.auris.presentation.viewmodel.CustomThemeViewModel
import com.goldensystem.auris.ui.theme.customColorScheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ============================================================
// CONFIGURAÇÃO DAS CATEGORIAS
// ============================================================

private val CATEGORY_CONFIG = mapOf(
    WallpaperCategory.ANIME to ("anime" to 10),
    WallpaperCategory.CARR to ("carr" to 10),
    WallpaperCategory.NEON to ("neon" to 10),
    WallpaperCategory.OTRS to ("otrs" to 7),
    WallpaperCategory.SPACE to ("space" to 12)
)

private const val BASE_URL =
    "https://raw.githubusercontent.com/synvertexstudios/Auris/main/assets/wallpaper"

val WALLPAPER_CATEGORIES = mutableMapOf<WallpaperCategory, List<String>>().apply {
    CATEGORY_CONFIG.forEach { (category, config) ->
        val (folder, count) = config

        this[category] = (1..count).map { index ->
            "$BASE_URL/$folder/Wallpaper$index.jpg"
        }
    }

    this[WallpaperCategory.ALL] = values.flatten()
}

enum class WallpaperCategory {
    ALL,
    SPACE,
    CARR,
    ANIME,
    NEON,
    OTRS
}

// ============================================================
// TELA PRINCIPAL
// ============================================================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WallpaperScreen(
    navController: NavController,
    viewModel: CustomThemeViewModel = hiltViewModel()
) {
    val config by viewModel.customThemeConfig.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val liveColorScheme = remember(config) { customColorScheme(config, true) }

    var selectedCategory by remember { mutableStateOf(WallpaperCategory.ALL) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.saveWallpaperFromGallery(it.toString()) }
    }

    // Salvamento automático com debounce
    LaunchedEffect(config) {
        delay(800)
        viewModel.saveCustomTheme()
    }

    LiveThemeScope(colorScheme = liveColorScheme) {
        ThemeEditorScaffold(
            title = stringResource(R.string.custom_theme_wallpaper_title),
            onBackClick = {
                scope.launch {
                    viewModel.saveCustomTheme()
                    navController.popBackStack()
                }
            }
        ) {
            item(key = "preview") {
                ThemeLivePreview(
                    config = config,
                    label = stringResource(R.string.custom_theme_wallpaper_preview)
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            item(key = "source") {
                ThemeEditorGroup(title = stringResource(R.string.custom_theme_wallpaper_source)) {
                    WallpaperSourceSelector(
                        selected = config.wallpaperType,
                        onSelected = { viewModel.setWallpaperType(it) }
                    )
                }
            }

            when (config.wallpaperType) {
                WallpaperType.SOLID -> item(key = "solid") {
                    SolidWallpaperGroup(
                        selectedColor = config.backgroundColor,
                        onColorSelected = { viewModel.updateBackgroundColor(it) }
                    )
                }

                WallpaperType.GALLERY -> item(key = "gallery") {
                    GalleryWallpaperGroup(
                        config = config,
                        galleryLauncher = galleryLauncher,
                        onRemove = { viewModel.resetWallpaper() }
                    )
                }

                WallpaperType.SERVER -> item(key = "server") {
                    ServerWallpaperGroup(
                        selectedUrl = config.wallpaperUrl,
                        selectedCategory = selectedCategory,
                        onCategoryChange = { selectedCategory = it },
                        onSelect = { viewModel.setWallpaperFromServer(it) }
                    )
                }
            }

            if (config.wallpaperType != WallpaperType.SOLID) {
                item(key = "effects") {
                    ThemeEditorGroup(
                        title = stringResource(R.string.wallpaper_effects),
                        addBottomSpace = false
                    ) {
                        SliderSettingsItem(
                            label = stringResource(R.string.wallpaper_blur),
                            value = config.wallpaperBlur,
                            valueRange = 0f..1f,
                            steps = 0,
                            onValueChange = { viewModel.setWallpaperBlur(it) },
                            onValueChangeFinished = {},
                            valueText = { value -> "${(value * 100).toInt()}%" }
                        )
                        SliderSettingsItem(
                            label = stringResource(R.string.wallpaper_dim),
                            value = config.wallpaperDim,
                            valueRange = 0f..0.8f,
                            steps = 0,
                            onValueChange = { viewModel.setWallpaperDim(it) },
                            onValueChangeFinished = {},
                            valueText = { value -> "${(value * 100).toInt()}%" }
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
// ROTULOS
// ============================================================

@Composable
private fun WallpaperType.typeLabel(): String = stringResource(
    when (this) {
        WallpaperType.SOLID -> R.string.wallpaper_type_solid
        WallpaperType.GALLERY -> R.string.wallpaper_type_gallery
        WallpaperType.SERVER -> R.string.wallpaper_type_server
    }
)

@Composable
private fun WallpaperCategory.categoryLabel(): String = stringResource(
    when (this) {
        WallpaperCategory.ALL -> R.string.wallpaper_category_all
        WallpaperCategory.CARR -> R.string.wallpaper_category_cars
        WallpaperCategory.ANIME -> R.string.wallpaper_category_anime
        WallpaperCategory.SPACE -> R.string.wallpaper_category_space
        WallpaperCategory.NEON -> R.string.wallpaper_category_neon
        WallpaperCategory.OTRS -> R.string.wallpaper_category_others
    }
)

// ============================================================
// SELETOR DE FONTE (Sólida / Galeria / Servidor)
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WallpaperSourceSelector(
    selected: WallpaperType,
    onSelected: (WallpaperType) -> Unit
) {
    val types = WallpaperType.entries.toList()

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        types.forEachIndexed { index, type ->
            SegmentedButton(
                selected = selected == type,
                onClick = { onSelected(type) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size),
                label = {
                    Text(
                        text = type.typeLabel(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

// ============================================================
// COR SÓLIDA
// ============================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SolidWallpaperGroup(
    selectedColor: Int,
    onColorSelected: (Int) -> Unit
) {
    var showAdditional by remember { mutableStateOf(false) }

    ThemeEditorGroup(title = stringResource(R.string.custom_theme_background_color)) {
        ThemeEditorCard {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MAIN_COLORS.forEach { color ->
                        ThemeColorSwatch(
                            color = color,
                            selected = color == selectedColor,
                            onClick = { onColorSelected(color) }
                        )
                    }
                }

                AnimatedVisibility(visible = showAdditional) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.custom_theme_additional_colors),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ADDITIONAL_COLORS.forEach { color ->
                                ThemeColorSwatch(
                                    color = color,
                                    selected = color == selectedColor,
                                    onClick = { onColorSelected(color) }
                                )
                            }
                        }
                    }
                }

                TextButton(
                    onClick = { showAdditional = !showAdditional },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = if (showAdditional) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (showAdditional) R.string.custom_theme_less_colors
                            else R.string.custom_theme_more_colors
                        )
                    )
                }
            }
        }
    }
}

// ============================================================
// GALERIA
// ============================================================

@Composable
private fun GalleryWallpaperGroup(
    config: CustomThemeConfig,
    galleryLauncher: ManagedActivityResultLauncher<String, Uri?>,
    onRemove: () -> Unit
) {
    ThemeEditorGroup(title = stringResource(R.string.wallpaper_type_gallery)) {
        SettingsItem(
            title = stringResource(R.string.wallpaper_select_from_gallery),
            subtitle = stringResource(R.string.custom_theme_wallpaper_gallery_subtitle),
            leadingIcon = {
                Icon(Icons.Outlined.PhotoLibrary, null, tint = MaterialTheme.colorScheme.secondary)
            },
            trailingIcon = {
                Icon(
                    Icons.Rounded.ChevronRight,
                    stringResource(R.string.cd_open),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            onClick = { galleryLauncher.launch("image/*") }
        )

        if (config.wallpaperUri != null) {
            ThemeEditorCard {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AsyncImage(
                        model = config.wallpaperUri,
                        contentDescription = stringResource(R.string.custom_theme_selected_wallpaper),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )

                    TextButton(
                        onClick = onRemove,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.custom_theme_remove_wallpaper))
                    }
                }
            }
        }
    }
}

// ============================================================
// SERVIDOR
// ============================================================

@Composable
private fun ServerWallpaperGroup(
    selectedUrl: String?,
    selectedCategory: WallpaperCategory,
    onCategoryChange: (WallpaperCategory) -> Unit,
    onSelect: (String) -> Unit
) {
    val wallpapers = remember(selectedCategory) {
        if (selectedCategory == WallpaperCategory.ALL) {
            WALLPAPER_CATEGORIES[WallpaperCategory.ALL]?.shuffled() ?: emptyList()
        } else {
            WALLPAPER_CATEGORIES[selectedCategory] ?: emptyList()
        }
    }

    ThemeEditorGroup(title = stringResource(R.string.wallpaper_type_server)) {
        ThemeEditorInfoCard(
            icon = Icons.Outlined.Info,
            body = stringResource(R.string.wallpaper_server_subtitle)
        )

        ThemeEditorCard {
            Column(
                modifier = Modifier.padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    items(WallpaperCategory.entries.toList()) { category ->
                        val isSelected = selectedCategory == category
                        FilterChip(
                            selected = isSelected,
                            onClick = { onCategoryChange(category) },
                            label = { Text(category.categoryLabel(), maxLines = 1) },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }
                }

                if (wallpapers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.wallpaper_no_wallpapers),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(items = wallpapers, key = { it }) { url ->
                            ServerWallpaperTile(
                                url = url,
                                selected = selectedUrl == url,
                                onSelect = { onSelect(url) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerWallpaperTile(
    url: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)

    var isLoading by remember { mutableStateOf(true) }
    var hasError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .width(112.dp)
            .height(180.dp)
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .then(
                if (selected) Modifier.border(3.dp, scheme.primary, shape) else Modifier
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
    ) {
        if (isLoading) {
            ShimmerLoading(
                modifier = Modifier.fillMaxSize(),
                shape = shape
            )
        }

        if (hasError) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(url)
                .crossfade(300)
                .listener(
                    onStart = {
                        isLoading = true
                        hasError = false
                    },
                    onSuccess = { _, _ ->
                        isLoading = false
                        hasError = false
                    },
                    onError = { _, _ ->
                        isLoading = false
                        hasError = true
                    }
                )
                .build(),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (isLoading) 0f else 1f),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.3f))
                    )
                )
        )

        AnimatedVisibility(
            visible = selected,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            Surface(
                modifier = Modifier.size(26.dp),
                shape = CircleShape,
                color = scheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

// ============================================================
// SHIMMER
// ============================================================

@Composable
private fun ShimmerLoading(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val transition = rememberInfiniteTransition(label = "shimmer_transition")

    val shimmerState by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 1200,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer"
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Gray.copy(alpha = 0.16f),
                        Color.Gray.copy(alpha = 0.38f),
                        Color.Gray.copy(alpha = 0.16f)
                    ),
                    startX = shimmerState * 500f,
                    endX = shimmerState * 500f + 300f
                )
            )
    )
}
