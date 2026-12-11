package com.goldensystem.auris.presentation.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.goldensystem.auris.R
import com.goldensystem.auris.data.model.SyncedLine
import com.goldensystem.auris.data.preferences.AppThemeMode
import com.goldensystem.auris.presentation.components.BackupModuleSelectionDialog
import com.goldensystem.auris.presentation.components.FileExplorerDialog
import com.goldensystem.auris.presentation.components.PermissionIconCollage
import com.goldensystem.auris.presentation.components.SyncedLyricsList
import com.goldensystem.auris.presentation.components.subcomps.MaterialYouVectorDrawable
import com.goldensystem.auris.presentation.components.subcomps.SineWaveLine
import com.goldensystem.auris.presentation.viewmodel.DirectoryEntry
import com.goldensystem.auris.presentation.viewmodel.SetupEvent
import com.goldensystem.auris.presentation.viewmodel.SetupUiState
import com.goldensystem.auris.presentation.viewmodel.SetupViewModel
import com.goldensystem.auris.ui.theme.ExpTitleTypography
import com.goldensystem.auris.ui.theme.GoogleSansRounded
import com.goldensystem.auris.utils.StorageInfo
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

// ============================================================
// TELA PRINCIPAL
// ============================================================

@OptIn(
    ExperimentalPermissionsApi::class,
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun SetupScreen(
    setupViewModel: SetupViewModel = hiltViewModel(),
    onSetupComplete: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by setupViewModel.uiState.collectAsStateWithLifecycle()
    val currentPath by setupViewModel.currentPath.collectAsStateWithLifecycle()
    val directoryChildren by setupViewModel.currentDirectoryChildren.collectAsStateWithLifecycle()
    val availableStorages by setupViewModel.availableStorages.collectAsStateWithLifecycle()
    val selectedStorageIndex by setupViewModel.selectedStorageIndex.collectAsStateWithLifecycle()
    val isExplorerPriming by setupViewModel.isExplorerPriming.collectAsStateWithLifecycle()
    val isExplorerReady by setupViewModel.isExplorerReady.collectAsStateWithLifecycle()
    val isCurrentDirectoryResolved by setupViewModel.isCurrentDirectoryResolved.collectAsStateWithLifecycle()
    var selectedBackupUri by remember { mutableStateOf<Uri?>(null) }

    var showCornerRadiusOverlay by remember { mutableStateOf(false) }
    val backupPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        selectedBackupUri = uri
        if (uri != null) {
            setupViewModel.inspectBackupFile(uri)
        }
    }

    // Revalida as permissões sempre que a tela volta ao primeiro plano
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                setupViewModel.checkPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val pages = remember {
        buildSetupPages(Build.VERSION.SDK_INT)
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val currentPage = pages[pagerState.currentPage]
    val isNextButtonEnabled = isPermissionGateSatisfied(context, currentPage, uiState)
    var previousPageIndex by remember { mutableStateOf(0) }
    val navigateToPage: (Int) -> Unit = { targetPage ->
        scope.launch {
            val boundedPage = targetPage.coerceIn(0, pages.lastIndex)
            if (boundedPage != pagerState.currentPage) {
                pagerState.animateScrollToPage(
                    page = boundedPage,
                    animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val directorySelectionPageIndex = remember(pages) { pages.indexOf(SetupPage.DirectorySelection) }
    val batteryOptimizationPageIndex = remember(pages) { pages.indexOf(SetupPage.BatteryOptimization) }
    val finishPageIndex = remember(pages) { pages.indexOf(SetupPage.Finish) }

    LaunchedEffect(Unit) {
        setupViewModel.events.collectLatest { event ->
            when (event) {
                is SetupEvent.Message -> {
                    Toast.makeText(context, event.value, Toast.LENGTH_LONG).show()
                }

                is SetupEvent.RestoreCompleted -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                    val targetPageIndex = when {
                        batteryOptimizationPageIndex >= 0 && !isIgnoringBatteryOptimizationsNow(context) ->
                            batteryOptimizationPageIndex

                        finishPageIndex >= 0 -> finishPageIndex
                        else -> null
                    }

                    if (targetPageIndex != null) {
                        pagerState.animateScrollToPage(targetPageIndex)
                    } else {
                        onSetupComplete()
                    }
                }
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage > previousPageIndex) {
            val blockedPageIndex = firstBlockedForwardPageIndex(
                pages = pages,
                fromPageIndex = previousPageIndex,
                toPageIndex = pagerState.currentPage,
                context = context,
                uiState = uiState
            )
            if (blockedPageIndex != null) {
                setupViewModel.checkPermissions(context)
                pagerState.scrollToPage(blockedPageIndex)
                previousPageIndex = blockedPageIndex
                Toast.makeText(context, context.getString(R.string.toast_grant_permission_first), Toast.LENGTH_SHORT).show()
                return@LaunchedEffect
            }
        }
        previousPageIndex = pagerState.currentPage

        if (pagerState.currentPage == directorySelectionPageIndex) {
            setupViewModel.loadMusicDirectories()
        }
    }

    BackHandler {
        if (pagerState.currentPage > 0) {
            navigateToPage(pagerState.currentPage - 1)
        }
    }

    val topChromeHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 56.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SetupAmbientBackground(pagerState = pagerState)

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
            bottomBar = {
                SetupBottomBar(
                    pagerState = pagerState,
                    animated = (pagerState.currentPage != 0),
                    isNextButtonEnabled = isNextButtonEnabled,
                    isFinishButtonEnabled = uiState.allPermissionsGranted,
                    onBackClicked = {
                        if (pagerState.currentPage > 0) {
                            navigateToPage(pagerState.currentPage - 1)
                        }
                    },
                    onNextClicked = {
                        val page = pages[pagerState.currentPage]
                        if (isPermissionGateSatisfied(context, page, uiState)) {
                            navigateToPage(pagerState.currentPage + 1)
                        } else {
                            setupViewModel.checkPermissions(context)
                            Toast.makeText(context, context.getString(R.string.toast_grant_permission_first), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onFinishClicked = {
                        if (allRequiredPermissionsGrantedNow(context)) {
                            setupViewModel.setSetupComplete()
                            onSetupComplete()
                        } else {
                            setupViewModel.checkPermissions(context)
                            Toast.makeText(context, context.getString(R.string.toast_grant_all_permissions), Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                HorizontalPager(
                    state = pagerState,
                    // Mantém a progressão previsível: o usuário avança só pelos botões
                    userScrollEnabled = false,
                    modifier = Modifier.fillMaxSize()
                ) { pageIndex ->
                    val page = pages[pageIndex]

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = if (pageIndex == 0) 0.dp else topChromeHeight)
                            .graphicsLayer {
                                // Cada página usa o PRÓPRIO deslocamento (antes todas usavam o mesmo valor)
                                val offset = (pagerState.currentPage - pageIndex) +
                                    pagerState.currentPageOffsetFraction
                                val distance = abs(offset).coerceIn(0f, 1f)
                                alpha = 1f - distance
                                val pageScale = 1f - 0.06f * distance
                                scaleX = pageScale
                                scaleY = pageScale
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (page) {
                            SetupPage.Welcome -> WelcomePage()
                            SetupPage.MediaPermission -> MediaPermissionPage(
                                uiState = uiState,
                                onPermissionStateUpdated = { setupViewModel.checkPermissions(context) }
                            )

                            SetupPage.BackupRestore -> BackupRestorePage(
                                uiState = uiState,
                                onImportClicked = { backupPickerLauncher.launch("*/*") },
                                onSkip = {
                                    setupViewModel.clearRestorePlan()
                                    selectedBackupUri = null
                                    navigateToPage(pagerState.currentPage + 1)
                                }
                            )

                            SetupPage.DirectorySelection -> DirectorySelectionPage(
                                uiState = uiState,
                                currentPath = currentPath,
                                directoryChildren = directoryChildren,
                                availableStorages = availableStorages,
                                selectedStorageIndex = selectedStorageIndex,
                                isExplorerPriming = isExplorerPriming,
                                isExplorerReady = isExplorerReady,
                                isCurrentDirectoryResolved = isCurrentDirectoryResolved,
                                isAtRoot = setupViewModel.isAtRoot(),
                                explorerRoot = setupViewModel.explorerRoot(),
                                onOpenExplorer = setupViewModel::openExplorer,
                                onNavigateTo = setupViewModel::loadDirectory,
                                onNavigateUp = setupViewModel::navigateUp,
                                onRefresh = setupViewModel::refreshCurrentDirectory,
                                onPrimeExplorer = setupViewModel::primeExplorer,
                                onSkip = {
                                    navigateToPage(pagerState.currentPage + 1)
                                },
                                onToggleAllowed = setupViewModel::toggleDirectoryAllowed,
                                onSelectionFinished = setupViewModel::applyPendingDirectoryRuleChanges,
                                onStorageSelected = setupViewModel::selectStorage
                            )

                            SetupPage.NotificationsPermission -> NotificationsPermissionPage(
                                uiState = uiState,
                                onPermissionStateUpdated = { setupViewModel.checkPermissions(context) }
                            )

                            SetupPage.AlarmsPermission -> AlarmsPermissionPage(
                                uiState = uiState,
                                onSkip = {
                                    navigateToPage(pagerState.currentPage + 1)
                                }
                            )

                            SetupPage.BatteryOptimization -> BatteryOptimizationPage(
                                onSkip = {
                                    navigateToPage(pagerState.currentPage + 1)
                                }
                            )

                            SetupPage.ThemeSelection -> ThemeSelectionPage(
                                uiState = uiState,
                                onModeSelected = setupViewModel::setAppThemeMode
                            )

                            SetupPage.Finish -> FinishPage()
                            SetupPage.LyricsSetup -> LyricsSetupPage(
                                uiState = uiState,
                                onLyricsSourceChanged = { setupViewModel.setLyricsSource(it) },
                                onAnimatedLyricsChanged = { setupViewModel.setUseAnimatedLyrics(it) },
                                onSkip = { navigateToPage(pagerState.currentPage + 1) }
                            )

                            SetupPage.NavBarLayout -> NavBarLayoutPage(
                                uiState = uiState,
                                onModeSelected = setupViewModel::setNavBarStyle,
                                onCustomizeRadius = { showCornerRadiusOverlay = true },
                                onSkip = {
                                    navigateToPage(pagerState.currentPage + 1)
                                }
                            )
                        }
                    }
                }

                // Barra de progresso no topo (a tela de boas-vindas fica limpa)
                AnimatedVisibility(
                    visible = pagerState.currentPage > 0,
                    enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { -it },
                    exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    SetupStepHeader(
                        current = pagerState.currentPage - 1,
                        count = pages.size - 1
                    )
                }
            }
        }

        val restorePlan = uiState.restorePlan
        if (restorePlan != null && selectedBackupUri != null) {
            BackupModuleSelectionDialog(
                plan = restorePlan,
                inProgress = uiState.isRestoringBackup,
                onDismiss = {
                    setupViewModel.clearRestorePlan()
                    selectedBackupUri = null
                },
                onBack = {
                    setupViewModel.clearRestorePlan()
                    selectedBackupUri = null
                },
                onSelectionChanged = setupViewModel::updateRestorePlanSelection,
                onConfirm = {
                    val uri = selectedBackupUri ?: return@BackupModuleSelectionDialog
                    selectedBackupUri = null
                    setupViewModel.restoreFromPlan(uri)
                }
            )
        }

        // Tela de personalização do raio dos cantos da barra de navegação
        AnimatedVisibility(
            visible = showCornerRadiusOverlay,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            BackHandler {
                showCornerRadiusOverlay = false
            }
            NavBarCornerRadiusContent(
                initialRadius = uiState.navBarCornerRadius.toFloat(),
                onRadiusChange = { setupViewModel.setNavBarCornerRadius(it) },
                onDone = { showCornerRadiusOverlay = false },
                onBack = { showCornerRadiusOverlay = false },
                isFullWidth = uiState.navBarStyle == "full_width"
            )
        }
    }
}

// ============================================================
// FLUXO / REGRAS (sem alterações de comportamento)
// ============================================================

sealed class SetupPage {
    object Welcome : SetupPage()
    object MediaPermission : SetupPage()
    object BackupRestore : SetupPage()
    object DirectorySelection : SetupPage()
    object ThemeSelection : SetupPage()
    object NotificationsPermission : SetupPage()
    object AlarmsPermission : SetupPage()
    object LyricsSetup : SetupPage()
    object NavBarLayout : SetupPage()
    object BatteryOptimization : SetupPage()
    object Finish : SetupPage()
}

private fun buildSetupPages(sdkInt: Int): List<SetupPage> {
    val pages = mutableListOf<SetupPage>(
        SetupPage.Welcome,
        SetupPage.MediaPermission
    )

    if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
        pages += SetupPage.NotificationsPermission
    }

    pages += SetupPage.BackupRestore
    pages += SetupPage.DirectorySelection
    pages += SetupPage.ThemeSelection
    pages += SetupPage.LyricsSetup
    pages += SetupPage.NavBarLayout

    if (sdkInt >= Build.VERSION_CODES.S) {
        pages += SetupPage.AlarmsPermission
    }

    pages += SetupPage.BatteryOptimization
    pages += SetupPage.Finish
    return pages
}

private fun firstBlockedForwardPageIndex(
    pages: List<SetupPage>,
    fromPageIndex: Int,
    toPageIndex: Int,
    context: Context,
    uiState: SetupUiState
): Int? {
    if (toPageIndex <= fromPageIndex) return null
    return (fromPageIndex until toPageIndex).firstOrNull { pageIndex ->
        !isPermissionGateSatisfied(context, pages[pageIndex], uiState)
    }
}

private fun isPermissionGateSatisfied(
    context: Context,
    page: SetupPage,
    uiState: SetupUiState
): Boolean {
    return when (page) {
        SetupPage.MediaPermission -> {
            uiState.mediaPermissionGranted || hasMediaPermissionNow(context)
        }

        SetupPage.NotificationsPermission -> {
            uiState.notificationsPermissionGranted ||
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        }

        else -> true
    }
}

private fun allRequiredPermissionsGrantedNow(context: Context): Boolean {
    val mediaGranted = hasMediaPermissionNow(context)
    val notificationsGranted =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    return mediaGranted && notificationsGranted
}

private fun hasMediaPermissionNow(context: Context): Boolean {
    val mediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return ContextCompat.checkSelfPermission(context, mediaPermission) == PackageManager.PERMISSION_GRANTED
}

private fun isIgnoringBatteryOptimizationsNow(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
}

// ============================================================
// BLOCOS VISUAIS COMPARTILHADOS
// ============================================================

private fun setupSmoothShape(radius: Dp) = AbsoluteSmoothCornerShape(
    cornerRadiusTL = radius,
    smoothnessAsPercentTL = 60,
    cornerRadiusTR = radius,
    smoothnessAsPercentTR = 60,
    cornerRadiusBL = radius,
    smoothnessAsPercentBL = 60,
    cornerRadiusBR = radius,
    smoothnessAsPercentBR = 60
)

/** Brilhos suaves no fundo que se movem junto com a página. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetupAmbientBackground(pagerState: PagerState) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val progress = pagerState.currentPage + pagerState.currentPageOffsetFraction
                val w = size.width
                val h = size.height

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(w * (0.88f - 0.07f * sin(progress * 0.9f)), h * 0.06f),
                        radius = w * 0.95f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiary.copy(alpha = 0.15f), Color.Transparent),
                        center = Offset(w * (0.08f + 0.06f * cos(progress * 0.7f)), h * 0.80f),
                        radius = w * 0.85f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(w * 0.5f, h * (0.45f + 0.05f * sin(progress))),
                        radius = w * 0.7f
                    )
                )
            }
    )
}

@Composable
private fun SetupStepHeader(
    current: Int,
    count: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            repeat(count) { index ->
                val color by animateColorAsState(
                    targetValue = if (index <= current) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    animationSpec = tween(400),
                    label = "setup_step_segment"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }

        Text(
            text = stringResource(R.string.setup_step_format, current + 1, count),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Coluna rolável: em telas pequenas nada fica cortado, em telas altas o espaço é distribuído. */
@Composable
private fun SetupPageColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        content = content
    )
}

@Composable
private fun SetupPageHeader(
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall.copy(
                fontFamily = GoogleSansRounded,
                fontWeight = FontWeight.Bold,
                fontSize = 34.sp,
                lineHeight = 40.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Cartão grande com os ícones animados; ganha um selo quando a permissão é concedida. */
@Composable
private fun SetupHero(
    icons: ImmutableList<Int>,
    granted: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 232.dp
) {
    val scheme = MaterialTheme.colorScheme
    val top by animateColorAsState(
        targetValue = if (granted) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(500),
        label = "setup_hero_color"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(setupSmoothShape(40.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(top.copy(alpha = 0.92f), scheme.tertiaryContainer.copy(alpha = 0.32f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        PermissionIconCollage(
            modifier = Modifier.height(height - 32.dp),
            icons = icons
        )

        AnimatedVisibility(
            visible = granted,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
        ) {
            Surface(shape = CircleShape, color = scheme.primary, contentColor = scheme.onPrimary) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.setup_permission_granted),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupPrimaryButton(
    text: String,
    granted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp),
        shape = setupSmoothShape(24.dp),
        colors = ButtonDefaults.buttonColors(
            disabledContainerColor = if (granted) scheme.primaryContainer else scheme.surfaceContainerHighest,
            disabledContentColor = if (granted) scheme.onPrimaryContainer else scheme.onSurface.copy(alpha = 0.38f)
        )
    ) {
        AnimatedContent(targetState = granted, label = "setup_primary_button") { isGranted ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isGranted) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/** Linha com ícone, texto e switch (usada em Letras e Navegação). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupToggleCard(
    iconRes: Int,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        onClick = { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

// ============================================================
// BARRA INFERIOR
// ============================================================

@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationApi::class)
@Composable
fun SetupBottomBar(
    modifier: Modifier = Modifier,
    animated: Boolean = false,
    pagerState: PagerState,
    onNextClicked: () -> Unit,
    onFinishClicked: () -> Unit,
    isNextButtonEnabled: Boolean,
    isFinishButtonEnabled: Boolean,
    onBackClicked: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val page = pagerState.currentPage
    val isFirst = page == 0
    val isLast = page == pagerState.pageCount - 1
    val enabled = if (isLast) isFinishButtonEnabled else isNextButtonEnabled

    val container by animateColorAsState(
        targetValue = if (enabled) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = tween(300),
        label = "setup_next_container"
    )
    val content by animateColorAsState(
        targetValue = if (enabled) scheme.onPrimary else scheme.onSurface.copy(alpha = 0.58f),
        animationSpec = tween(300),
        label = "setup_next_content"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        scheme.background.copy(alpha = 0.92f),
                        scheme.background
                    )
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 22.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = !isFirst && onBackClicked != null,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally()
            ) {
                FilledTonalIconButton(
                    onClick = { onBackClicked?.invoke() },
                    modifier = Modifier.size(60.dp),
                    shape = setupSmoothShape(22.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.auth_cd_back)
                    )
                }
            }

            Button(
                onClick = if (isLast) onFinishClicked else onNextClicked,
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp),
                shape = setupSmoothShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = container,
                    contentColor = content
                )
            ) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = fadeIn(tween(220, delayMillis = 90)) +
                                scaleIn(initialScale = 0.92f, animationSpec = tween(220, delayMillis = 90)),
                            initialContentExit = fadeOut(tween(90)) +
                                scaleOut(targetScale = 0.92f, animationSpec = tween(90))
                        ).using(SizeTransform(clip = false))
                    },
                    label = "setup_next_label"
                ) { target ->
                    val lastTarget = target == pagerState.pageCount - 1
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = when {
                                target == 0 -> stringResource(R.string.setup_lets_go)
                                lastTarget -> stringResource(R.string.cd_finish)
                                else -> stringResource(R.string.action_continue)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = when {
                                !lastTarget -> Icons.AutoMirrored.Rounded.ArrowForward
                                isFinishButtonEnabled -> Icons.Rounded.Check
                                else -> Icons.Rounded.Close
                            },
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
// PÁGINAS
// ============================================================

/** Altura (em px) da borda ondulada da arte de boas-vindas no ponto x. */
private fun welcomeWaveY(
    x: Float,
    width: Float,
    height: Float,
    amplitude: Float,
    waves: Float,
    phase: Float
): Float = height - amplitude * 1.8f +
    amplitude * sin(2f * PI.toFloat() * waves * x / width + phase)

/** Cartão com cantos de cima arredondados e a base em onda (a onda anda com [phase]). */
private class WelcomeWaveShape(
    private val cornerRadius: Dp,
    private val amplitude: Dp,
    private val waves: Float,
    private val phase: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { cornerRadius.toPx() }
        val amp = with(density) { amplitude.toPx() }
        val path = Path().apply {
            moveTo(0f, r)
            arcTo(Rect(0f, 0f, 2f * r, 2f * r), 180f, 90f, false)
            lineTo(size.width - r, 0f)
            arcTo(Rect(size.width - 2f * r, 0f, size.width, 2f * r), 270f, 90f, false)
            var x = size.width
            while (x >= 0f) {
                lineTo(x, welcomeWaveY(x, size.width, size.height, amp, waves, phase))
                x -= 4f
            }
            close()
        }
        return Outline.Generic(path)
    }
}

/** Barrinhas de equalizador animadas: dão vida ao título sem precisar de texto extra. */
@Composable
private fun WelcomeSoundBars(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "welcome_bars")
    val durations = listOf(900, 650, 1100, 760, 980)

    Row(
        modifier = modifier.height(46.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        durations.forEachIndexed { index, duration ->
            val fraction by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(duration, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "welcome_bar_$index"
            )
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .fillMaxHeight(fraction)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.55f + 0.45f * fraction))
            )
        }
    }
}

@Composable
fun WelcomePage() {
    val scheme = MaterialTheme.colorScheme
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val transition = rememberInfiniteTransition(label = "welcome_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "welcome_wave_phase"
    )

    val waveColor = scheme.primary
    val titleBrush = remember(scheme.primary, scheme.tertiary) {
        Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Arte da marca na mesma proporção original, com a base em onda animada
        androidx.compose.animation.AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(600)) +
                scaleIn(initialScale = 0.94f, animationSpec = tween(600, easing = FastOutSlowInEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.37f)
                    .graphicsLayer {
                        shape = WelcomeWaveShape(
                            cornerRadius = 36.dp,
                            amplitude = 7.dp,
                            waves = 2.2f,
                            phase = phase
                        )
                        clip = true
                    }
                    .background(scheme.surfaceContainerHigh)
            ) {
                MaterialYouVectorDrawable(
                    modifier = Modifier.fillMaxSize(),
                    drawableResId = R.drawable.welcome_art
                )

                // Linha de destaque acompanhando a borda ondulada
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val amp = 7.dp.toPx()
                    val lift = 3.dp.toPx()
                    val line = Path()
                    var x = 0f
                    while (x <= size.width) {
                        val y = welcomeWaveY(x, size.width, size.height, amp, 2.2f, phase) - lift
                        if (x == 0f) line.moveTo(x, y) else line.lineTo(x, y)
                        x += 4f
                    }
                    drawPath(
                        path = line,
                        color = waveColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(700, delayMillis = 250)) +
                slideInVertically(tween(700, delayMillis = 250)) { it / 5 }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(top = 28.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.setup_welcome_prefix),
                    style = ExpTitleTypography.displayLarge.copy(
                        fontSize = 26.sp,
                        lineHeight = 1.2.em
                    ),
                    color = scheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                            fontSize = 56.sp,
                            lineHeight = 1.1.em,
                            brush = titleBrush
                        )
                    )
                    WelcomeSoundBars(
                        color = scheme.primary,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.setup_intro_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun MediaPermissionPage(
    uiState: SetupUiState,
    onPermissionStateUpdated: () -> Unit
) {
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf(Manifest.permission.READ_MEDIA_AUDIO)
    } else {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val permissionState = rememberMultiplePermissionsState(permissions = permissions)
    val mediaIcons = persistentListOf(
        R.drawable.rounded_music_note_24,
        R.drawable.rounded_album_24,
        R.drawable.rounded_library_music_24,
        R.drawable.rounded_artist_24,
        R.drawable.rounded_playlist_play_24
    )

    // Sincroniza o estado concedido com o ViewModel
    val isGranted = uiState.mediaPermissionGranted || permissionState.allPermissionsGranted

    LaunchedEffect(permissionState.allPermissionsGranted) {
        onPermissionStateUpdated()
    }

    PermissionPageLayout(
        title = stringResource(R.string.setup_permission_media_title),
        granted = isGranted,
        description = stringResource(R.string.setup_permission_media_description),
        buttonText = if (isGranted) stringResource(R.string.setup_permission_granted) else stringResource(R.string.setup_grant_media_permission),
        buttonEnabled = !isGranted,
        icons = mediaIcons,
        onGrantClicked = {
            if (!isGranted) {
                permissionState.launchMultiplePermissionRequest()
            }
        }
    )
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun NotificationsPermissionPage(
    uiState: SetupUiState,
    onPermissionStateUpdated: () -> Unit
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

    val permissionState = rememberMultiplePermissionsState(permissions = listOf(Manifest.permission.POST_NOTIFICATIONS))
    val notificationIcons = persistentListOf(
        R.drawable.rounded_circle_notifications_24,
        R.drawable.rounded_skip_next_24,
        R.drawable.rounded_play_arrow_24,
        R.drawable.rounded_pause_24,
        R.drawable.rounded_skip_previous_24
    )

    val isGranted = uiState.notificationsPermissionGranted || permissionState.allPermissionsGranted

    LaunchedEffect(permissionState.allPermissionsGranted) {
        onPermissionStateUpdated()
    }

    PermissionPageLayout(
        title = stringResource(R.string.setup_permission_notifications_title),
        granted = isGranted,
        description = stringResource(R.string.setup_permission_notifications_description),
        buttonText = if (isGranted) stringResource(R.string.setup_permission_granted) else stringResource(R.string.setup_enable_notifications),
        buttonEnabled = !isGranted,
        icons = notificationIcons,
        onGrantClicked = {
            if (!isGranted) {
                permissionState.launchMultiplePermissionRequest()
            }
        }
    )
}

@Composable
fun AlarmsPermissionPage(
    uiState: SetupUiState,
    onSkip: () -> Unit
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return

    val context = LocalContext.current
    val icons = persistentListOf(
        R.drawable.rounded_alarm_24,
        R.drawable.rounded_schedule_24,
        R.drawable.rounded_timer_24,
        R.drawable.rounded_hourglass_empty_24,
        R.drawable.rounded_notifications_active_24
    )

    val isGranted = uiState.alarmsPermissionGranted

    PermissionPageLayout(
        title = stringResource(R.string.setup_permission_alarms_title),
        granted = isGranted,
        description = stringResource(R.string.setup_permission_alarms_description),
        buttonText = if (isGranted) stringResource(R.string.setup_permission_granted) else stringResource(R.string.setup_grant_permission_generic),
        buttonEnabled = !isGranted,
        icons = icons,
        onGrantClicked = {
            if (!isGranted) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                val uri = "package:${context.packageName}".toUri()
                intent.data = uri
                context.startActivity(intent)
            }
        }
    ) {
        if (!isGranted) {
            TextButton(onClick = onSkip) {
                Text(stringResource(R.string.skip_for_now))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BackupRestorePage(
    uiState: SetupUiState,
    onImportClicked: () -> Unit,
    onSkip: () -> Unit
) {
    val isBusy = uiState.isInspectingBackup || uiState.isRestoringBackup
    val progress = uiState.backupTransferProgress

    PermissionPageLayout(
        title = stringResource(R.string.setup_backup_have_title),
        description = stringResource(R.string.setup_backup_have_description),
        buttonText = when {
            uiState.isInspectingBackup -> stringResource(R.string.setup_inspecting_backup)
            uiState.isRestoringBackup -> stringResource(R.string.setup_restoring_backup)
            else -> stringResource(R.string.setup_import_backup)
        },
        buttonEnabled = !isBusy,
        icons = persistentListOf(
            R.drawable.rounded_upload_file_24,
            R.drawable.rounded_playlist_play_24,
            R.drawable.rounded_settings_24,
            R.drawable.rounded_lyrics_24,
            R.drawable.rounded_monitoring_24
        ),
        onGrantClicked = onImportClicked
    ) {
        AnimatedVisibility(
            visible = uiState.isInspectingBackup || progress != null
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (uiState.isInspectingBackup && progress == null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LoadingIndicator(modifier = Modifier.size(36.dp))
                            Text(
                                text = stringResource(R.string.setup_checking_backup),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (progress != null) {
                        Text(
                            text = progress.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = progress.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { progress.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }

        TextButton(
            onClick = onSkip,
            enabled = !uiState.isRestoringBackup
        ) {
            Text(stringResource(R.string.skip_not_now))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectorySelectionPage(
    uiState: SetupUiState,
    currentPath: File,
    directoryChildren: List<DirectoryEntry>,
    availableStorages: List<StorageInfo>,
    selectedStorageIndex: Int,
    isExplorerPriming: Boolean,
    isExplorerReady: Boolean,
    isCurrentDirectoryResolved: Boolean,
    isAtRoot: Boolean,
    explorerRoot: File,
    onOpenExplorer: () -> Unit,
    onNavigateTo: (File) -> Unit,
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onPrimeExplorer: () -> Unit,
    onSkip: () -> Unit,
    onToggleAllowed: (File) -> Unit,
    onSelectionFinished: () -> Unit,
    onStorageSelected: (Int) -> Unit
) {
    var showDirectoryPicker by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val hasMediaPermission = uiState.mediaPermissionGranted
    val canOpenDirectoryPicker = hasMediaPermission

    LaunchedEffect(canOpenDirectoryPicker) {
        if (canOpenDirectoryPicker) {
            onPrimeExplorer()
        }
    }

    PermissionPageLayout(
        title = stringResource(R.string.setup_excluded_folders_title),
        description = stringResource(R.string.setup_excluded_folders_description),
        buttonText = stringResource(R.string.setup_choose_folders_ignore),
        buttonEnabled = canOpenDirectoryPicker,
        onGrantClicked = {
            if (canOpenDirectoryPicker) {
                showDirectoryPicker = true
                onOpenExplorer()
            } else {
                Toast.makeText(context, context.getString(R.string.toast_grant_storage_first), Toast.LENGTH_SHORT).show()
            }
        },
        icons = persistentListOf(
            R.drawable.rounded_folder_24,
            R.drawable.rounded_music_note_24,
            R.drawable.rounded_create_new_folder_24,
            R.drawable.rounded_folder_open_24,
            R.drawable.rounded_audio_file_24
        )
    ) {
        TextButton(onClick = onSkip) {
            Text(stringResource(R.string.skip_for_now))
        }
    }

    FileExplorerDialog(
        visible = showDirectoryPicker,
        currentPath = currentPath,
        directoryChildren = directoryChildren,
        availableStorages = availableStorages,
        selectedStorageIndex = selectedStorageIndex,
        isLoading = uiState.isLoadingDirectories,
        isPriming = isExplorerPriming,
        isReady = isExplorerReady,
        isCurrentDirectoryResolved = isCurrentDirectoryResolved,
        isAtRoot = isAtRoot,
        rootDirectory = explorerRoot,
        onNavigateTo = onNavigateTo,
        onNavigateUp = onNavigateUp,
        onNavigateHome = { onNavigateTo(explorerRoot) },
        onToggleAllowed = onToggleAllowed,
        onRefresh = onRefresh,
        onStorageSelected = onStorageSelected,
        onDone = {
            onSelectionFinished()
            showDirectoryPicker = false
        },
        onDismiss = {
            onSelectionFinished()
            showDirectoryPicker = false
        }
    )
}

@Composable
fun BatteryOptimizationPage(
    onSkip: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerManager = remember { context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager }

    // Acompanha se a otimização de bateria já foi desativada
    var isIgnoringBatteryOptimizations by remember {
        mutableStateOf(powerManager.isIgnoringBatteryOptimizations(context.packageName))
    }

    // Revalida quando o usuário volta das configurações
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isIgnoringBatteryOptimizations = powerManager.isIgnoringBatteryOptimizations(context.packageName)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val batteryIcons = persistentListOf(
        R.drawable.rounded_music_note_24,
        R.drawable.rounded_play_arrow_24,
        R.drawable.rounded_all_inclusive_24,
        R.drawable.rounded_pause_24,
        R.drawable.rounded_check_circle_24
    )

    PermissionPageLayout(
        title = stringResource(R.string.setup_battery_optimization_title),
        granted = isIgnoringBatteryOptimizations,
        description = stringResource(R.string.setup_battery_optimization_description),
        buttonText = if (isIgnoringBatteryOptimizations) stringResource(R.string.setup_permission_granted) else stringResource(R.string.setup_disable_battery_optimization),
        buttonEnabled = !isIgnoringBatteryOptimizations,
        icons = batteryIcons,
        onGrantClicked = {
            if (!isIgnoringBatteryOptimizations) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = "package:${context.packageName}".toUri()
                    }
                    context.startActivity(intent)
                } catch (e: Exception) {
                    // Se a intent direta falhar, abre as configurações gerais de bateria
                    try {
                        val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        context.startActivity(fallbackIntent)
                    } catch (e2: Exception) {
                        Toast.makeText(context, context.getString(R.string.toast_battery_settings_unavailable), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    ) {
        if (!isIgnoringBatteryOptimizations) {
            TextButton(onClick = onSkip) {
                Text(stringResource(R.string.skip_for_now))
            }
        }
    }
}

// ----------------------------- Tema -----------------------------

private data class ThemeOptionItem(
    val mode: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val recommended: Boolean = false
)

@Composable
fun ThemeSelectionPage(
    uiState: SetupUiState,
    onModeSelected: (String) -> Unit
) {
    val themeOptions = listOf(
        ThemeOptionItem(
            mode = AppThemeMode.DARK,
            title = stringResource(R.string.setup_theme_dark_title),
            description = stringResource(R.string.setup_theme_dark_description),
            icon = Icons.Rounded.DarkMode,
        ),
        ThemeOptionItem(
            mode = AppThemeMode.LIGHT,
            title = stringResource(R.string.setup_theme_light_title),
            description = stringResource(R.string.setup_theme_light_description),
            icon = Icons.Outlined.LightMode
        ),
        ThemeOptionItem(
            mode = AppThemeMode.FOLLOW_SYSTEM,
            title = stringResource(R.string.setup_theme_follow_title),
            description = stringResource(R.string.setup_theme_follow_description),
            icon = Icons.Rounded.PhoneAndroid,
            recommended = true
        )
    )
    val selectedOption = themeOptions.firstOrNull { it.mode == uiState.appThemeMode } ?: themeOptions.first()

    SetupPageColumn {
        SetupPageHeader(
            title = stringResource(R.string.setup_theme_title),
            description = stringResource(R.string.setup_theme_subtitle),
            modifier = Modifier.padding(top = 8.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                themeOptions.forEach { option ->
                    ThemeMockTile(
                        option = option,
                        selected = selectedOption.mode == option.mode,
                        onClick = { onModeSelected(option.mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
                AnimatedContent(
                    targetState = selectedOption,
                    transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
                    label = "setup_theme_description"
                ) { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = option.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.setup_theme_footer),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            )
        }
    }
}

/** Metade escura / metade clara para a opção "seguir o sistema". */
private val DiagonalHalfShape = GenericShape { size, _ ->
    moveTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
private fun ThemeMockTile(
    option: ThemeOptionItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val borderColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.outlineVariant,
        label = "theme_tile_border"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 3.dp else 1.dp,
        label = "theme_tile_border_width"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.58f)
                .clip(shape)
                .border(borderWidth, borderColor, shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        ) {
            when (option.mode) {
                AppThemeMode.DARK -> ThemeMockScreen(dark = true, modifier = Modifier.fillMaxSize())
                AppThemeMode.LIGHT -> ThemeMockScreen(dark = false, modifier = Modifier.fillMaxSize())
                else -> {
                    ThemeMockScreen(dark = false, modifier = Modifier.fillMaxSize())
                    ThemeMockScreen(
                        dark = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(DiagonalHalfShape)
                    )
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.primary,
                    contentColor = scheme.onPrimary,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }

        Text(
            text = option.title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant
        )

        if (option.recommended) {
            Surface(
                color = if (selected) scheme.primary else scheme.primaryContainer,
                contentColor = if (selected) scheme.onPrimary else scheme.onPrimaryContainer,
                shape = CircleShape
            ) {
                Text(
                    text = stringResource(R.string.setup_recommended),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/** Mini tela do app desenhada com cores fixas, só para mostrar como cada tema fica. */
@Composable
private fun ThemeMockScreen(dark: Boolean, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val background = if (dark) Color(0xFF121316) else Color(0xFFF6F7FB)
    val surface = if (dark) Color(0xFF1F2126) else Color(0xFFE6E8F0)
    val line = if (dark) Color(0xFF3C3F47) else Color(0xFFC4C8D4)

    Column(
        modifier = modifier
            .background(background)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.45f)
                .height(7.dp)
                .clip(CircleShape)
                .background(line)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(22.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(6.dp)
                .clip(CircleShape)
                .background(line)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(5.dp)
                .clip(CircleShape)
                .background(line.copy(alpha = 0.7f))
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(CircleShape)
                .background(surface),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (index == 0) accent else line)
                )
            }
        }
    }
}

// ----------------------------- Letras -----------------------------

@Composable
fun LyricsSetupPage(
    uiState: SetupUiState,
    onLyricsSourceChanged: (String) -> Unit, // mantido para compatibilidade
    onAnimatedLyricsChanged: (Boolean) -> Unit,
    onSkip: () -> Unit
) {
    SetupPageColumn {
        SetupPageHeader(
            title = stringResource(R.string.setup_lyrics_title),
            description = stringResource(R.string.setup_lyrics_subtitle),
            modifier = Modifier.padding(top = 8.dp)
        )

        // Pré-visualização igual à tela de letras do player
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            LyricsSetupPreview(animated = uiState.useAnimatedLyrics)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            SetupToggleCard(
                iconRes = R.drawable.rounded_lyrics_24,
                title = stringResource(R.string.setup_animated_lyrics_label),
                description = stringResource(R.string.setup_animated_lyrics_description),
                checked = uiState.useAnimatedLyrics,
                onCheckedChange = onAnimatedLyricsChanged
            )

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(onClick = onSkip) {
                Text(stringResource(R.string.skip_for_now))
            }
        }
    }
}

@Composable
private fun LyricsSetupPreview(animated: Boolean) {
    val exampleSyncedLines = listOf(
        SyncedLine(time = 0, line = stringResource(R.string.lyrics_preview_line_1)),
        SyncedLine(time = 1000, line = stringResource(R.string.lyrics_preview_line_2)),
        SyncedLine(time = 2000, line = stringResource(R.string.lyrics_preview_line_3)),
        SyncedLine(time = 3000, line = stringResource(R.string.lyrics_preview_line_4)),
        SyncedLine(time = 4000, line = stringResource(R.string.lyrics_preview_line_5))
    )
    // Simula a posição de reprodução dentro da linha atual (terceira linha, índice 2)
    var playbackPosition by remember { mutableStateOf(2500L) }
    val currentLineIndex = resolveCurrentLineIndex(exampleSyncedLines, playbackPosition)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentLineIndex.coerceAtLeast(0))
    val highlightColor = MaterialTheme.colorScheme.primary
    val baseColor = MaterialTheme.colorScheme.onSurfaceVariant

    // Anima a posição para demonstrar a rolagem automática
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            playbackPosition = (playbackPosition + 1000) % 5000
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(32.dp))
    ) {
        SyncedLyricsList(
            lines = exampleSyncedLines,
            listState = listState,
            playbackPositionFlow = MutableStateFlow(playbackPosition).asStateFlow(),
            lyricsSyncOffset = 0,
            positionOverrideMs = null,
            accentColor = highlightColor,
            textStyle = MaterialTheme.typography.bodyLarge,
            onLineClick = {},
            highlightZoneFraction = 0.08f,
            highlightOffsetDp = 32.dp,
            autoscrollAnimationSpec = tween(300),
            useAnimatedLyrics = animated,
            animatedLyricsBlurEnabled = true,
            animatedLyricsBlurStrength = 2.5f,
            immersiveMode = false,
            lyricsAlignment = "center",
            showTranslation = false,
            showRomanization = false,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 70.dp, bottom = 70.dp, start = 24.dp, end = 24.dp)
        )

        // Barra de progresso (igual à do player)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 16.dp, start = 24.dp, end = 24.dp)
        ) {
            LinearProgressIndicator(
                progress = { 0.65f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = highlightColor,
                trackColor = baseColor.copy(alpha = 0.3f)
            )
        }
    }
}

// Resolve a linha atual com base na posição
private fun resolveCurrentLineIndex(lines: List<SyncedLine>, position: Long): Int {
    if (lines.isEmpty()) return -1
    return lines.withIndex().lastOrNull { (index, line) ->
        val nextTime = lines.getOrNull(index + 1)?.time ?: Int.MAX_VALUE
        val lineEndTime = if (nextTime == Int.MAX_VALUE) Long.MAX_VALUE else nextTime.toLong()
        position in line.time.toLong()..<lineEndTime
    }?.index ?: -1
}

// ----------------------------- Navegação -----------------------------

@Composable
fun NavBarLayoutPage(
    uiState: SetupUiState,
    onModeSelected: (String) -> Unit,
    onCustomizeRadius: () -> Unit,
    onSkip: () -> Unit
) {
    val isDefault = uiState.navBarStyle != "full_width" // padrão (ou nulo) = flutuante

    SetupPageColumn {
        SetupPageHeader(
            title = stringResource(R.string.setup_app_navigation_title),
            description = stringResource(R.string.setup_app_navigation_subtitle),
            modifier = Modifier.padding(top = 8.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            NavBarPreview(
                isDefault = isDefault,
                cornerRadius = uiState.navBarCornerRadius
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.setup_navbar_default_style),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NavStyleTile(
                    floating = true,
                    selected = isDefault,
                    contentDescription = stringResource(R.string.setup_nav_floating_pill_description),
                    onClick = { onModeSelected("default") },
                    modifier = Modifier.weight(1f)
                )
                NavStyleTile(
                    floating = false,
                    selected = !isDefault,
                    contentDescription = stringResource(R.string.setup_nav_full_width_description),
                    onClick = { onModeSelected("full_width") },
                    modifier = Modifier.weight(1f)
                )
            }

            AnimatedContent(
                targetState = isDefault,
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
                label = "setup_nav_description"
            ) { default ->
                Text(
                    text = if (default) {
                        stringResource(R.string.setup_nav_floating_pill_description)
                    } else {
                        stringResource(R.string.setup_nav_full_width_description)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            FilledTonalButton(
                onClick = onCustomizeRadius,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = setupSmoothShape(20.dp)
            ) {
                Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.customize_corner_radius))
            }

            Text(
                text = stringResource(R.string.setup_navbar_footer),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun NavStyleTile(
    floating: Boolean,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val borderColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else scheme.outlineVariant,
        label = "nav_tile_border"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 3.dp else 1.dp,
        label = "nav_tile_border_width"
    )

    Box(
        modifier = modifier
            .height(96.dp)
            .clip(shape)
            .background(scheme.surfaceBright)
            .border(borderWidth, borderColor, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        val navShape = if (floating) {
            RoundedCornerShape(14.dp)
        } else {
            RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = if (floating) 14.dp else 0.dp)
                .padding(bottom = if (floating) 12.dp else 0.dp)
                .height(if (floating) 28.dp else 34.dp),
            shape = navShape,
            color = scheme.surfaceContainerHighest
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (index == 0) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.4f))
                    )
                }
            }
        }

        // Conteúdo falso para dar contexto
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest)
            )
            Box(
                modifier = Modifier
                    .width(30.dp)
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHighest.copy(alpha = 0.7f))
            )
        }

        AnimatedVisibility(
            visible = selected,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = scheme.primary,
                contentColor = scheme.onPrimary,
                modifier = Modifier.size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NavBarPreview(isDefault: Boolean, cornerRadius: Int = 28) {
    val scheme = MaterialTheme.colorScheme
    val radius = cornerRadius.coerceIn(0, 48).dp

    // Simula a parte de baixo de uma tela do app
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceBright,
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(32.dp))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(scheme.surfaceContainerHighest)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(scheme.primaryContainer.copy(alpha = if (it == 0) 0.7f else 0.4f))
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(scheme.surfaceContainerHighest)
                )
            }

            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                AnimatedContent(
                    targetState = isDefault,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(400)) + slideInVertically { it })
                            .togetherWith(fadeOut(animationSpec = tween(200)) + slideOutVertically { it })
                    },
                    label = "NavbarPreviewAnim"
                ) { default ->
                    val barShape = if (default) {
                        AbsoluteSmoothCornerShape(
                            cornerRadiusTL = radius,
                            cornerRadiusTR = radius,
                            cornerRadiusBL = radius,
                            cornerRadiusBR = radius,
                            smoothnessAsPercentTL = 60,
                            smoothnessAsPercentTR = 60,
                            smoothnessAsPercentBL = 60,
                            smoothnessAsPercentBR = 60
                        )
                    } else {
                        AbsoluteSmoothCornerShape(
                            cornerRadiusTL = radius,
                            smoothnessAsPercentTL = 60,
                            cornerRadiusTR = radius,
                            smoothnessAsPercentTR = 60,
                            cornerRadiusBL = 0.dp,
                            smoothnessAsPercentBL = 60,
                            cornerRadiusBR = 0.dp,
                            smoothnessAsPercentBR = 60
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (default) 16.dp else 0.dp)
                            .height(76.dp),
                        shape = barShape,
                        color = scheme.surfaceContainer,
                        tonalElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(painterResource(R.drawable.rounded_home_24), null, tint = scheme.primary)
                            Icon(painterResource(R.drawable.rounded_search_24), null, tint = scheme.onSurfaceVariant)
                            Icon(painterResource(R.drawable.rounded_library_music_24), null, tint = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------- Final -----------------------------

@Composable
fun FinishPage() {
    val finishIcons = persistentListOf(
        R.drawable.rounded_check_circle_24,
        R.drawable.round_favorite_24,
        R.drawable.rounded_celebration_24,
        R.drawable.round_favorite_24,
        R.drawable.rounded_explosion_24
    )

    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "finish_rings")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "finish_pulse"
    )

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    SetupPageColumn {
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier.size(260.dp),
                contentAlignment = Alignment.Center
            ) {
                val ringColor = scheme.primary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    repeat(3) { index ->
                        val phase = (pulse + index / 3f) % 1f
                        drawCircle(
                            color = ringColor.copy(alpha = (1f - phase) * 0.30f),
                            radius = size.minDimension / 2f * (0.42f + 0.58f * phase),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = shown,
                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) + fadeIn()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                        modifier = Modifier.size(136.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(68.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.setup_all_set_title),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    lineHeight = 40.sp
                ),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.setup_all_set_body),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        PermissionIconCollage(
            modifier = Modifier
                .padding(top = 12.dp)
                .height(120.dp),
            icons = finishIcons
        )
    }
}

// ----------------------------- Layout padrão das páginas de permissão -----------------------------

@Composable
fun PermissionPageLayout(
    title: String,
    granted: Boolean = false,
    description: String,
    buttonText: String,
    icons: ImmutableList<Int>,
    buttonEnabled: Boolean = true,
    onGrantClicked: () -> Unit,
    content: @Composable () -> Unit = {}
) {
    SetupPageColumn {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            SetupHero(icons = icons, granted = granted)
            SetupPageHeader(title = title, description = description)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
        ) {
            SetupPrimaryButton(
                text = buttonText,
                granted = granted,
                enabled = buttonEnabled,
                onClick = onGrantClicked
            )
            content()
        }
    }
}
