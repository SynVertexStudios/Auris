@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.goldensystem.auris.presentation.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.goldensystem.auris.R
import com.goldensystem.auris.data.model.QueueContext
import com.goldensystem.auris.data.model.SortOption
import com.goldensystem.auris.data.model.VideoItem
import com.goldensystem.auris.data.model.VideoQueue
import com.goldensystem.auris.presentation.components.CollapsibleCommonTopBar
import com.goldensystem.auris.presentation.components.ExpressiveScrollBar
import com.goldensystem.auris.presentation.components.LibrarySortBottomSheet
import com.goldensystem.auris.presentation.components.MiniPlayerHeight
import com.goldensystem.auris.presentation.components.ShimmerBox
import com.goldensystem.auris.presentation.viewmodel.CustomThemeViewModel
import com.goldensystem.auris.presentation.viewmodel.GalleryUiState
import com.goldensystem.auris.presentation.viewmodel.SortMode
import com.goldensystem.auris.presentation.viewmodel.VideoGalleryViewModel
import com.goldensystem.auris.ui.theme.GoogleSansRounded
import com.goldensystem.auris.ui.theme.WallpaperBackground
import com.goldensystem.auris.utils.VideoQueueHolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class NavigationDirection { FORWARD, BACK }

// ============================================================
// TELA
// ============================================================

@Composable
fun VideoGalleryScreen(
    onOpenPlayerWithQueue: (VideoQueue) -> Unit,
    onBack: () -> Unit,
    viewModel: VideoGalleryViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val customThemeViewModel: CustomThemeViewModel = hiltViewModel()
    val config by customThemeViewModel.customThemeConfig.collectAsStateWithLifecycle()

    var navDirection by remember { mutableStateOf(NavigationDirection.FORWARD) }
    val isInFolder = state.currentContext == QueueContext.FOLDER

    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) viewModel.loadVideos()
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(permission)
    }

    // Botão voltar do sistema sai da pasta em vez de fechar a galeria inteira
    BackHandler(enabled = isInFolder) {
        navDirection = NavigationDirection.BACK
        viewModel.exitFolder()
    }

    val openVideo: (VideoItem) -> Unit = remember(viewModel, onOpenPlayerWithQueue) {
        { video ->
            val queue = viewModel.buildQueue(video)
            viewModel.incrementViewCount(video.id)
            VideoQueueHolder.setQueue(queue)
            onOpenPlayerWithQueue(queue)
        }
    }

    val thumbnailLoader: suspend (VideoItem) -> Bitmap? = remember(viewModel) {
        { video -> viewModel.getVideoThumbnail(video.id) }
    }

    WallpaperBackground(modifier = Modifier.fillMaxSize()) {
        if (!hasPermission) {
            GalleryPermissionState(onRequest = { permissionLauncher.launch(permission) })
        } else {
            val title = if (isInFolder) {
                state.currentFolder?.substringAfterLast("/")
                    ?: stringResource(R.string.gallery_folder_fallback)
            } else {
                stringResource(R.string.gallery_title)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (config.isEnabled) Modifier
                        else Modifier.background(MaterialTheme.colorScheme.background)
                    )
            ) {
                GalleryCollapsingHost(
                    title = title,
                    onBackClick = {
                        if (isInFolder) {
                            navDirection = NavigationDirection.BACK
                            viewModel.exitFolder()
                        } else {
                            onBack()
                        }
                    }
                ) { topPadding ->
                    AnimatedContent(
                        targetState = state.currentFolder ?: "root",
                        transitionSpec = {
                            val forward = navDirection == NavigationDirection.FORWARD
                            (fadeIn(tween(240, delayMillis = 60)) +
                                slideInHorizontally(tween(320)) { if (forward) it / 6 else -it / 6 }) togetherWith
                                (fadeOut(tween(120)) +
                                    slideOutHorizontally(tween(240)) { if (forward) -it / 6 else it / 6 })
                        },
                        label = "gallery_folder_transition"
                    ) { _ ->
                        GalleryBody(
                            state = state,
                            topPadding = topPadding,
                            thumbnailLoader = thumbnailLoader,
                            getFeaturedVideo = { viewModel.getFeaturedVideo() },
                            onSearchChange = viewModel::setSearchQuery,
                            onSortChange = viewModel::setSortMode,
                            onContextChange = viewModel::setContext,
                            onToggleShowFolders = viewModel::setShowFoldersOnly,
                            onRefresh = { viewModel.loadVideos() },
                            onOpenFolder = { path ->
                                navDirection = NavigationDirection.FORWARD
                                viewModel.enterFolder(path)
                            },
                            onOpenVideo = openVideo
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
// TOP BAR GRANDE QUE COLAPSA (mesmo comportamento das telas de configurações)
// ============================================================

@Composable
private fun GalleryCollapsingHost(
    title: String,
    onBackClick: () -> Unit,
    content: @Composable (topPadding: Dp) -> Unit
) {
    val density = LocalDensity.current

    val isLongTitle = title.length > 13
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val minHeightPx = with(density) { (64.dp + statusBarHeight).toPx() }
    val maxHeightPx = with(density) { (if (isLongTitle) 200.dp else 180.dp).toPx() }

    var headerHeightPx by remember(maxHeightPx) { mutableFloatStateOf(maxHeightPx) }

    val connection = remember(minHeightPx, maxHeightPx) {
        object : NestedScrollConnection {
            // Rolando para baixo: o header colapsa antes da lista andar
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val delta = available.y
                if (delta >= 0f) return Offset.Zero
                val old = headerHeightPx
                val new = (old + delta).coerceAtLeast(minHeightPx)
                headerHeightPx = new
                return Offset(0f, new - old)
            }

            // Rolando para cima: só expande depois que a lista chegou no topo
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val delta = available.y
                if (delta <= 0f) return Offset.Zero
                val old = headerHeightPx
                val new = (old + delta).coerceAtMost(maxHeightPx)
                headerHeightPx = new
                return Offset(0f, new - old)
            }

            // Ao soltar, o header "encaixa" aberto ou fechado
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val target = if (headerHeightPx > (minHeightPx + maxHeightPx) / 2f) maxHeightPx else minHeightPx
                if (headerHeightPx != target) {
                    animate(
                        initialValue = headerHeightPx,
                        targetValue = target,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) { value, _ -> headerHeightPx = value }
                }
                return Velocity.Zero
            }
        }
    }

    val headerHeightDp = with(density) { headerHeightPx.toDp() }
    val collapseFraction =
        1f - ((headerHeightPx - minHeightPx) / (maxHeightPx - minHeightPx)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(connection)
    ) {
        content(headerHeightDp)

        CollapsibleCommonTopBar(
            collapseFraction = collapseFraction,
            headerHeight = headerHeightDp,
            onBackClick = onBackClick,
            title = title,
            maxLines = if (isLongTitle) 2 else 1
        )

        // Bloqueia toques durante a animação de entrada da tela (igual ao padrão do app)
        var isTransitioning by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            delay(com.goldensystem.auris.presentation.navigation.TRANSITION_DURATION.toLong())
            isTransitioning = false
        }
        if (isTransitioning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent()
                            }
                        }
                    }
            )
        }
    }
}

// ============================================================
// CORPO (busca + filtros + conteúdo)
// ============================================================

@Composable
private fun GalleryBody(
    state: GalleryUiState,
    topPadding: Dp,
    thumbnailLoader: suspend (VideoItem) -> Bitmap?,
    getFeaturedVideo: () -> VideoItem?,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortMode) -> Unit,
    onContextChange: (QueueContext) -> Unit,
    onToggleShowFolders: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenVideo: (VideoItem) -> Unit
) {
    var showSortSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()

    val videos = state.displayVideos
    val showFilters = state.currentContext != QueueContext.FOLDER && state.searchQuery.isBlank()
    val showSort = state.currentContext != QueueContext.RECENT
    val showFeatured = !state.showFoldersOnly &&
        state.searchQuery.isBlank() &&
        state.currentContext != QueueContext.FOLDER

    val hasContent = if (state.showFoldersOnly) state.folders.isNotEmpty() else videos.isNotEmpty()

    // O destaque só é recalculado quando a lista muda (antes era sorteado a cada recomposição)
    val featured = remember(videos, showFeatured) {
        if (showFeatured && videos.isNotEmpty()) getFeaturedVideo() else null
    }
    val videoRows = remember(videos, featured) {
        videos.filter { it.id != featured?.id }.chunked(2)
    }

    val canScroll = listState.canScrollForward || listState.canScrollBackward
    val endPadding by animateDpAsState(
        targetValue = if (canScroll) 22.dp else 16.dp,
        label = "gallery_end_padding"
    )
    val bottomPadding = MiniPlayerHeight +
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp

    PullToRefreshBox(
        isRefreshing = state.isLoading && hasContent,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = Modifier
            .fillMaxSize()
            .padding(top = topPadding),
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullToRefreshState,
                isRefreshing = state.isLoading && hasContent,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = endPadding,
                    top = 8.dp,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "search", contentType = "search") {
                    GallerySearchField(
                        query = state.searchQuery,
                        onQueryChange = onSearchChange,
                        showSort = showSort,
                        onSortClick = { showSortSheet = true }
                    )
                }

                if (showFilters) {
                    item(key = "filters", contentType = "filters") {
                        val selectedIndex = when {
                            state.showFoldersOnly -> 2
                            state.currentContext == QueueContext.RECENT -> 1
                            else -> 0
                        }
                        GalleryFilterRow(
                            selectedIndex = selectedIndex,
                            labels = listOf(
                                stringResource(R.string.gallery_tab_all),
                                stringResource(R.string.gallery_tab_recent),
                                stringResource(R.string.gallery_tab_folders)
                            ),
                            onSelect = { index ->
                                when (index) {
                                    0 -> {
                                        onContextChange(QueueContext.ALL)
                                        onToggleShowFolders(false)
                                    }

                                    1 -> {
                                        onContextChange(QueueContext.RECENT)
                                        onToggleShowFolders(false)
                                    }

                                    else -> if (!state.showFoldersOnly) onToggleShowFolders(true)
                                }
                            }
                        )
                    }
                }

                when {
                    state.isLoading && !hasContent -> {
                        item(key = "loading", contentType = "state") { GalleryLoadingState() }
                    }

                    state.errorMessage != null -> {
                        item(key = "error", contentType = "state") {
                            GalleryErrorState(
                                message = state.errorMessage.orEmpty(),
                                onRetry = onRefresh
                            )
                        }
                    }

                    !hasContent -> {
                        item(key = "empty", contentType = "state") {
                            GalleryEmptyState(isSearch = state.searchQuery.isNotBlank())
                        }
                    }

                    state.showFoldersOnly -> {
                        items(state.folders, key = { it.path }, contentType = { "folder" }) { folder ->
                            val countText = "${folder.videoCount} ${stringResource(R.string.gallery_video_count_suffix)}"
                            GalleryFolderCard(
                                name = folder.name,
                                countText = countText,
                                onClick = { onOpenFolder(folder.path) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }

                    else -> {
                        if (featured != null) {
                            item(key = "featured_${featured.id}", contentType = "featured") {
                                GalleryFeaturedCard(
                                    video = featured,
                                    thumbnailLoader = thumbnailLoader,
                                    onClick = { onOpenVideo(featured) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }

                        items(
                            items = videoRows,
                            key = { row -> "row_${row.first().id}" },
                            contentType = { "video_row" }
                        ) { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                row.forEach { video ->
                                    GalleryVideoCard(
                                        video = video,
                                        thumbnailLoader = thumbnailLoader,
                                        onClick = { onOpenVideo(video) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            ExpressiveScrollBar(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp, top = 16.dp, bottom = bottomPadding),
                listState = listState
            )
        }
    }

    if (showSortSheet) {
        GallerySortSheet(
            sortMode = state.sortMode,
            onSortChange = onSortChange,
            onDismiss = { showSortSheet = false }
        )
    }
}

// ============================================================
// BUSCA, FILTROS E ORDENAÇÃO
// ============================================================

@Composable
private fun GallerySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    showSort: Boolean,
    onSortClick: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val container = MaterialTheme.colorScheme.surfaceContainerHigh

    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(stringResource(R.string.gallery_search_hint)) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                }
                if (showSort) {
                    IconButton(onClick = onSortClick) {
                        Icon(Icons.Filled.Sort, contentDescription = stringResource(R.string.gallery_sort))
                    }
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            disabledContainerColor = container,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun GalleryFilterRow(
    selectedIndex: Int,
    labels: List<String>,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val corner by animateDpAsState(
                targetValue = if (selected) 22.dp else 14.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "filter_corner"
            )
            val container by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHighest,
                label = "filter_container"
            )
            val content by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "filter_content"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(corner))
                    .background(container)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = GoogleSansRounded),
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GallerySortSheet(
    sortMode: SortMode,
    onSortChange: (SortMode) -> Unit,
    onDismiss: () -> Unit
) {
    fun optionToMode(option: SortOption): SortMode? = when (option) {
        SortOption.SongTitleAZ -> SortMode.NAME_ASC
        SortOption.SongTitleZA -> SortMode.NAME_DESC
        SortOption.SongDateAdded -> SortMode.DATE_DESC
        SortOption.SongDateAddedAsc -> SortMode.DATE_ASC
        SortOption.SongDuration -> SortMode.DURATION_DESC
        SortOption.SongDurationAsc -> SortMode.DURATION_ASC
        else -> null
    }

    LibrarySortBottomSheet(
        title = stringResource(R.string.gallery_sort),
        options = VIDEO_SORT_OPTIONS,
        selectedOption = when (sortMode) {
            SortMode.NAME_ASC -> SortOption.SongTitleAZ
            SortMode.NAME_DESC -> SortOption.SongTitleZA
            SortMode.DATE_DESC -> SortOption.SongDateAdded
            SortMode.DATE_ASC -> SortOption.SongDateAddedAsc
            SortMode.DURATION_DESC -> SortOption.SongDuration
            SortMode.DURATION_ASC -> SortOption.SongDurationAsc
            SortMode.SIZE_ASC,
            SortMode.SIZE_DESC -> SortOption.SongDefaultOrder
        },
        onDismiss = onDismiss,
        onOptionSelected = { option ->
            onDismiss()
            optionToMode(option)?.let(onSortChange)
        },
        onDirectionToggle = { option ->
            optionToMode(option)?.let(onSortChange)
        }
    )
}

// ============================================================
// CARDS
// ============================================================

/** Cache simples em memória para não recarregar a miniatura toda vez que o card reaparece no scroll. */
private object GalleryThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(80)
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, value: ImageBitmap) {
        cache.put(key, value)
    }
}

@Composable
private fun GalleryThumbnail(
    video: VideoItem,
    thumbnailLoader: suspend (VideoItem) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val cacheKey = video.id.toString()
    var bitmap by remember(cacheKey) { mutableStateOf(GalleryThumbnailCache.get(cacheKey)) }

    LaunchedEffect(cacheKey) {
        if (bitmap == null) {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    thumbnailLoader(video)?.asImageBitmap()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
            if (loaded != null) {
                GalleryThumbnailCache.put(cacheKey, loaded)
                bitmap = loaded
            }
        }
    }

    Crossfade(
        targetState = bitmap,
        animationSpec = tween(250),
        modifier = modifier,
        label = "gallery_thumbnail"
    ) { image ->
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = video.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            ShimmerBox(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun GalleryDurationChip(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.6f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun GalleryVideoCard(
    video: VideoItem,
    thumbnailLoader: suspend (VideoItem) -> Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRecent = remember(video.dateAddedMs) {
        video.dateAddedMs > System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
    }

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            GalleryThumbnail(
                video = video,
                thumbnailLoader = thumbnailLoader,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                            startY = 60f
                        )
                    )
            )

            GalleryDurationChip(
                text = video.durationFormatted,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            )

            if (isRecent) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = stringResource(R.string.gallery_new),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        Text(
            text = video.title,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = GoogleSansRounded),
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GalleryFeaturedCard(
    video: VideoItem,
    thumbnailLoader: suspend (VideoItem) -> Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            GalleryThumbnail(
                video = video,
                thumbnailLoader = thumbnailLoader,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                            startY = 100f
                        )
                    )
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = stringResource(R.string.gallery_featured),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GalleryDurationChip(text = video.durationFormatted)
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = GoogleSansRounded),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                CustomPlayIcon(modifier = Modifier.size(52.dp), alpha = 1f)
            }
        }
    }
}

@Composable
private fun GalleryFolderCard(
    name: String,
    countText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_folder),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    .padding(12.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = GoogleSansRounded),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Ícone de play usado no destaque (mantido público, como antes). */
@Composable
fun CustomPlayIcon(modifier: Modifier = Modifier, alpha: Float = 0.8f) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.fillMaxSize(0.6f)
        )
    }
}

// ============================================================
// ESTADOS (mesmo visual do LibraryExpressiveEmptyState)
// ============================================================

@Composable
private fun GalleryStateIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, container: Color) {
    Surface(
        shape = CircleShape,
        color = container,
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = tint
            )
        }
    }
}

@Composable
private fun GalleryLoadingState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 72.dp),
        contentAlignment = Alignment.Center
    ) {
        LoadingIndicator(modifier = Modifier.size(64.dp))
    }
}

@Composable
private fun GalleryEmptyState(isSearch: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GalleryStateIcon(
            icon = if (isSearch) Icons.Rounded.SearchOff else Icons.Rounded.VideoLibrary,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            container = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
        Text(
            text = stringResource(if (isSearch) R.string.gallery_empty_search else R.string.gallery_empty),
            style = MaterialTheme.typography.titleLarge,
            fontFamily = GoogleSansRounded,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun GalleryErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GalleryStateIcon(
            icon = Icons.Rounded.ErrorOutline,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            container = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry, shape = RoundedCornerShape(20.dp)) {
            Text(stringResource(R.string.gallery_retry))
        }
    }
}

@Composable
private fun GalleryPermissionState(onRequest: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GalleryStateIcon(
                icon = Icons.Rounded.VideoLibrary,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                container = MaterialTheme.colorScheme.primaryContainer
            )
            Text(
                text = stringResource(R.string.gallery_permission_title),
                style = MaterialTheme.typography.titleLarge,
                fontFamily = GoogleSansRounded,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.gallery_permission_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onRequest,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.height(52.dp)
            ) {
                Text(
                    text = stringResource(R.string.gallery_permission_button),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

val VIDEO_SORT_OPTIONS = listOf(
    SortOption.SongTitleAZ,
    SortOption.SongTitleZA,
    SortOption.SongDateAdded,
    SortOption.SongDateAddedAsc,
    SortOption.SongDuration,
    SortOption.SongDurationAsc
)
