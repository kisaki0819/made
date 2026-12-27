package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.CustomSongCategory
import com.example.model.MediaFile
import com.example.model.RefreshRateMode
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AppearanceCustomizationSheet
import com.example.ui.components.AssignSongCategoriesDialog
import com.example.ui.components.BatchAssignSongsToCategoryDialog
import com.example.ui.components.CustomCategoryEditorDialog
import com.example.ui.components.EqualizerSheet
import com.example.ui.components.FloatingLyricsSettingsSheet
import com.example.ui.components.InAppFloatingLyricsOverlay
import com.example.ui.components.LocalHighRefreshRateEnabled
import com.example.ui.components.LocalScanSheet
import com.example.ui.components.LyricsRecognitionSheet
import com.example.ui.components.MediaSpecsDialog
import com.example.ui.components.MiniMusicPlayerBar
import com.example.ui.components.PlaybackSpeedSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.applyHighRefreshRateToWindow
import com.example.ui.player.ImmersiveMusicPlayerScreen
import com.example.ui.player.VideoPlayerScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.VideoScreen
import com.example.ui.theme.LingYingTheme
import com.example.viewmodel.MainViewModel
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

import androidx.compose.runtime.key
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.components.DefaultAppSettingsSheet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Serializable
data object MusicRoute

@Serializable
data object VideoRoute

@Serializable
data object PlaylistsRoute

private data class VideoPlaybackRequest(
    val videos: List<MediaFile>,
    val startIndex: Int,
    val requestId: Long = System.nanoTime()
)

private data class ExternalMediaIntent(
    val uri: Uri,
    val mimeType: String?,
    val id: Long = System.nanoTime()
)

private data class TopLevelNavItem(
    val route: Any,
    val label: String,
    val tag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isSelected: (androidx.navigation.NavDestination?) -> Boolean
)

class MainActivity : ComponentActivity() {
    private var highRefreshRateEnabled: Boolean = true
    private val _pendingExternalMedia = MutableStateFlow<ExternalMediaIntent?>(null)
    private val pendingExternalMedia: StateFlow<ExternalMediaIntent?> = _pendingExternalMedia.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        dispatchExternalMediaIntent(intent)

        val appContainer = (application as LingYingApplication).container
        val maxRefreshRateHz = detectMaxSupportedRefreshRateHz(this)
        applyHighRefreshRateToWindow(this, window, true)
        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(appContainer)
            )
            val customization by viewModel.uiCustomization.collectAsStateWithLifecycle()
            val wantHighRefresh = customization.refreshRateMode == RefreshRateMode.HIGH_120HZ
            val externalIntent by pendingExternalMedia.collectAsStateWithLifecycle()

            // Keep Activity window locked to maximum refresh rate (120Hz/144Hz) globally
            LaunchedEffect(wantHighRefresh) {
                highRefreshRateEnabled = wantHighRefresh
                applyHighRefreshRateToWindow(this@MainActivity, window, wantHighRefresh)
            }

            CompositionLocalProvider(LocalHighRefreshRateEnabled provides wantHighRefresh) {
                LingYingTheme(customization = customization) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        LingYingAppShell(
                            viewModel = viewModel,
                            maxSupportedRefreshRateHz = maxRefreshRateHz,
                            pendingExternalMedia = externalIntent,
                            onExternalMediaConsumed = { consumedId ->
                                if (_pendingExternalMedia.value?.id == consumedId) {
                                    _pendingExternalMedia.value = null
                                }
                            },
                            onReapplyRefreshRate = {
                                applyHighRefreshRateToWindow(this@MainActivity, window, highRefreshRateEnabled)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchExternalMediaIntent(intent)
    }

    private fun dispatchExternalMediaIntent(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_VIEW) return
        val dataUri = incoming.data ?: return
        _pendingExternalMedia.value = ExternalMediaIntent(
            uri = dataUri,
            mimeType = incoming.type
        )
    }

    override fun onResume() {
        super.onResume()
        applyHighRefreshRateToWindow(this, window, highRefreshRateEnabled)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyHighRefreshRateToWindow(this, window, highRefreshRateEnabled)
        }
    }
}

private fun detectMaxSupportedRefreshRateHz(context: Context): Int {
    return runCatching {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 60
        val currentMode = display.mode
        val maxRate = display.supportedModes
            .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
            .maxOfOrNull { it.refreshRate }
            ?: display.refreshRate
        maxRate.roundToInt().coerceAtLeast(60)
    }.getOrDefault(60)
}

@Composable
private fun LingYingAppShell(
    viewModel: MainViewModel,
    maxSupportedRefreshRateHz: Int,
    pendingExternalMedia: ExternalMediaIntent?,
    onExternalMediaConsumed: (Long) -> Unit,
    onReapplyRefreshRate: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val floatingConfig by viewModel.floatingConfig.collectAsStateWithLifecycle()
    val customization by viewModel.uiCustomization.collectAsStateWithLifecycle()
    val lyricsApiConfig by viewModel.lyricsApiConfig.collectAsStateWithLifecycle()
    val translationConfig by viewModel.translationConfig.collectAsStateWithLifecycle()
    val lyricsRecognitionState by viewModel.lyricsRecognitionState.collectAsStateWithLifecycle()
    val autoBatchProgress by viewModel.autoBatchProgress.collectAsStateWithLifecycle()

    val filterShortAudio by viewModel.filterShortAudio.collectAsStateWithLifecycle()
    val musicViewMode by viewModel.musicViewMode.collectAsStateWithLifecycle()
    val videoViewMode by viewModel.videoViewMode.collectAsStateWithLifecycle()
    val audioSortOrder by viewModel.audioSortOrder.collectAsStateWithLifecycle()
    val videoSortOrder by viewModel.videoSortOrder.collectAsStateWithLifecycle()

    val allAudio by viewModel.allAudio.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val filteredAudio by viewModel.filteredAudio.collectAsStateWithLifecycle()
    val musicGroups by viewModel.musicGroups.collectAsStateWithLifecycle()
    val musicCategory by viewModel.musicCategory.collectAsStateWithLifecycle()
    val selectedMusicGroup by viewModel.selectedMusicGroupKey.collectAsStateWithLifecycle()
    val musicSearch by viewModel.musicSearchQuery.collectAsStateWithLifecycle()

    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val songCategoryIdsMap by viewModel.songCategoryIdsMap.collectAsStateWithLifecycle()
    val savedLyricsUris by viewModel.savedLyricsUris.collectAsStateWithLifecycle()

    val filteredVideos by viewModel.filteredVideos.collectAsStateWithLifecycle()
    val videoGroups by viewModel.videoGroups.collectAsStateWithLifecycle()
    val videoCategory by viewModel.videoCategory.collectAsStateWithLifecycle()
    val selectedVideoGroup by viewModel.selectedVideoGroupKey.collectAsStateWithLifecycle()
    val videoSearch by viewModel.videoSearchQuery.collectAsStateWithLifecycle()

    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favoriteUris by viewModel.favoriteUris.collectAsStateWithLifecycle()
    val recentMedia by viewModel.recentPlayedMedia.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()

    // Fullscreen overlays & modal sheets
    var showFullMusicPlayer by remember { mutableStateOf(false) }
    var activeVideoRequest by remember { mutableStateOf<VideoPlaybackRequest?>(null) }
    var showScanSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showFloatingLyricsSheet by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showDefaultAppSheet by remember { mutableStateOf(false) }
    var showGlobalAutoLyricsSheet by remember { mutableStateOf(false) }
    var recognizeLyricsTarget by remember { mutableStateOf<MediaFile?>(null) }
    var recognizeInitialTab by remember { mutableStateOf(0) }
    var addToPlaylistTarget by remember { mutableStateOf<MediaFile?>(null) }
    var assignCategoryTarget by remember { mutableStateOf<MediaFile?>(null) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    var editingCustomCategory by remember { mutableStateOf<CustomSongCategory?>(null) }
    var batchAddToCategoryTarget by remember { mutableStateOf<CustomSongCategory?>(null) }
    var mediaSpecsTarget by remember { mutableStateOf<MediaFile?>(null) }

    fun checkMediaPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    var hasMediaPermission by remember { mutableStateOf(checkMediaPermissions()) }
    var hasOverlayPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        )
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.any { it } || checkMediaPermissions()
        hasMediaPermission = granted
        if (granted) {
            viewModel.scanDeviceLibrary(silent = false)
        } else {
            viewModel.emitMessage("未获得媒体库权限，您仍可通过「本地扫描」选择文件夹导入")
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasOverlayPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        if (hasOverlayPermission) {
            viewModel.coordinator.setDesktopFloatingLyrics(true)
            viewModel.emitMessage("桌面悬浮歌词已开启")
        }
    }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.scanSafFolder(uri)
        }
    }

    val importFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importMediaFiles(uris)
        }
    }

    val importLrcLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.coordinator.importLrcForCurrentTrack(uri)
            viewModel.emitMessage("已导入同步歌词文件")
        }
    }

    fun requestRequiredMediaPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        mediaPermissionLauncher.launch(perms)
    }

    LaunchedEffect(Unit) {
        if (hasMediaPermission) {
            viewModel.scanDeviceLibrary(silent = true)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(pendingExternalMedia?.id) {
        val ext = pendingExternalMedia ?: return@LaunchedEffect
        onExternalMediaConsumed(ext.id)
        viewModel.openExternalMedia(
            uri = ext.uri,
            mimeType = ext.mimeType,
            onPlayExternalAudio = { list, idx ->
                activeVideoRequest = null
                viewModel.playAudioTrack(list, idx)
                showFullMusicPlayer = true
            },
            onPlayExternalVideo = { list, idx ->
                showFullMusicPlayer = false
                viewModel.coordinator.pauseForVideo()
                activeVideoRequest = VideoPlaybackRequest(list, idx)
            }
        )
    }

    val videoReq = activeVideoRequest
    if (videoReq != null) {
        key(videoReq.requestId) {
            VideoPlayerScreen(
                videos = videoReq.videos,
                startIndex = videoReq.startIndex,
                sleepTimer = playbackState.sleepTimer,
                onRegisterSleepCallback = { cb -> viewModel.coordinator.registerVideoSleepStopCallback(cb) },
                onOpenSleepTimerSheet = { showSleepTimerSheet = true },
                onSaveProgress = { uri, pos -> viewModel.saveVideoProgress(uri, pos) },
                onRecordStarted = { uri -> viewModel.recordMediaStarted(uri) },
                onClose = {
                    activeVideoRequest = null
                    onReapplyRefreshRate()
                }
            )
        }
    } else if (showFullMusicPlayer && playbackState.currentTrack != null) {
        ImmersiveMusicPlayerScreen(
            playbackState = playbackState,
            customization = customization,
            isFavorite = playbackState.currentTrack?.uri in favoriteUris,
            desktopLyricsActive = floatingConfig.desktopEnabled || floatingConfig.inAppEnabled,
            onDismiss = { showFullMusicPlayer = false },
            onTogglePlayPause = { viewModel.coordinator.togglePlayPause() },
            onSeekTo = { viewModel.coordinator.seekTo(it) },
            onSkipNext = { viewModel.coordinator.skipNext() },
            onSkipPrevious = { viewModel.coordinator.skipPrevious() },
            onCycleRepeat = { viewModel.coordinator.cycleRepeatMode() },
            onToggleShuffle = { viewModel.coordinator.toggleShuffle() },
            onToggleFavorite = {
                playbackState.currentTrack?.uri?.let { viewModel.toggleFavorite(it) }
            },
            onSkipToQueueIndex = { viewModel.coordinator.skipToQueueIndex(it) },
            onRemoveQueueIndex = { viewModel.coordinator.removeFromQueue(it) },
            onOpenSpeedSheet = { showSpeedSheet = true },
            onOpenEqualizerSheet = { showEqualizerSheet = true },
            onOpenSleepTimerSheet = { showSleepTimerSheet = true },
            onOpenFloatingLyricsSheet = {
                hasOverlayPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
                showFloatingLyricsSheet = true
            },
            onOpenLyricsRecognition = { track ->
                viewModel.resetLyricsRecognitionState()
                recognizeInitialTab = 1
                recognizeLyricsTarget = track
            },
            onQuickTranslateLyrics = { track ->
                viewModel.resetLyricsRecognitionState()
                recognizeInitialTab = 0
                recognizeLyricsTarget = track
            },
            onAssignCustomCategory = { track ->
                assignCategoryTarget = track
            },
            onOpenAppearanceSettings = { showAppearanceSheet = true },
            onImportLrcFile = { importLrcLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*")) },
            onSaveManualLyrics = { raw ->
                viewModel.coordinator.saveManualLyricsForCurrentTrack(raw)
                viewModel.emitMessage("同步歌词已保存")
            },
            onCopyLyrics = { text ->
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(ClipData.newPlainText("聆影歌词", text))
                viewModel.emitMessage("已复制歌词到剪贴板")
            },
            onAdjustLyricsOffset = { delta -> viewModel.coordinator.adjustLyricsOffset(delta) },
            onShowMediaSpecs = { mediaSpecsTarget = it }
        )
    } else {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        fun navigateTopLevel(route: Any) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        val navItems = remember {
            listOf(
                TopLevelNavItem(
                    route = MusicRoute,
                    label = "音乐",
                    tag = "nav_tab_music",
                    selectedIcon = Icons.Filled.LibraryMusic,
                    unselectedIcon = Icons.Outlined.LibraryMusic,
                    isSelected = { it?.hasRoute<MusicRoute>() == true }
                ),
                TopLevelNavItem(
                    route = VideoRoute,
                    label = "视频",
                    tag = "nav_tab_video",
                    selectedIcon = Icons.Filled.VideoLibrary,
                    unselectedIcon = Icons.Outlined.VideoLibrary,
                    isSelected = { it?.hasRoute<VideoRoute>() == true }
                ),
                TopLevelNavItem(
                    route = PlaylistsRoute,
                    label = "列表",
                    tag = "nav_tab_playlists",
                    selectedIcon = Icons.AutoMirrored.Filled.QueueMusic,
                    unselectedIcon = Icons.AutoMirrored.Outlined.QueueMusic,
                    isSelected = { it?.hasRoute<PlaylistsRoute>() == true }
                )
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        navItems.forEach { item ->
                            val selected = item.isSelected(currentDestination)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            Column {
                                MiniMusicPlayerBar(
                                    playbackState = playbackState,
                                    customization = customization,
                                    onOpenFullPlayer = { showFullMusicPlayer = true },
                                    onTogglePlayPause = { viewModel.coordinator.togglePlayPause() },
                                    onSkipNext = { viewModel.coordinator.skipNext() },
                                    modifier = if (useNavigationRail) Modifier.navigationBarsPadding() else Modifier
                                )
                                if (!useNavigationRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        navItems.forEach { item ->
                                            val selected = item.isSelected(currentDestination)
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { navigateTopLevel(item.route) },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                        contentDescription = item.label
                                                    )
                                                },
                                                label = { Text(item.label) },
                                                modifier = Modifier.testTag(item.tag)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = MusicRoute,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = innerPadding.calculateBottomPadding())
                        ) {
                            composable<MusicRoute> {
                                MusicScreen(
                                    audioList = filteredAudio,
                                    groups = musicGroups,
                                    customCategories = customCategories,
                                    songCategoryIdsMap = songCategoryIdsMap,
                                    savedLyricsUris = savedLyricsUris,
                                    autoBatchProgress = autoBatchProgress,
                                    selectedCategory = musicCategory,
                                    selectedGroupKey = selectedMusicGroup,
                                    searchQuery = musicSearch,
                                    sortOrder = audioSortOrder,
                                    viewMode = musicViewMode,
                                    customization = customization,
                                    currentPlayingUri = playbackState.currentTrack?.uri,
                                    isPlaying = playbackState.isPlaying,
                                    favoriteUris = favoriteUris,
                                    sleepTimer = playbackState.sleepTimer,
                                    hasMediaPermission = hasMediaPermission,
                                    onRequestPermission = { requestRequiredMediaPermissions() },
                                    onSelectCategory = viewModel::selectMusicCategory,
                                    onSelectGroup = viewModel::selectMusicGroup,
                                    onSearchChange = viewModel::updateMusicSearch,
                                    onSortChange = viewModel::setAudioSortOrder,
                                    onViewModeChange = viewModel::setMusicViewMode,
                                    onPlayTrack = { list, idx ->
                                        viewModel.playAudioTrack(list, idx)
                                        showFullMusicPlayer = true
                                    },
                                    onShufflePlay = { list ->
                                        viewModel.playAllAudioShuffled(list)
                                        showFullMusicPlayer = true
                                    },
                                    onPlayNext = viewModel::playNextInQueue,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddToPlaylist = { addToPlaylistTarget = it },
                                    onAssignCustomCategory = { assignCategoryTarget = it },
                                    onCreateCustomCategoryClick = { showCreateCategoryDialog = true },
                                    onEditCustomCategoryClick = { editingCustomCategory = it },
                                    onDeleteCustomCategory = viewModel::deleteCustomCategory,
                                    onBatchAddSongsToCategory = { batchAddToCategoryTarget = it },
                                    onRemoveSongFromCategory = viewModel::removeSongFromCategory,
                                    onRecognizeLyrics = { track ->
                                        viewModel.resetLyricsRecognitionState()
                                        recognizeInitialTab = 0
                                        recognizeLyricsTarget = track
                                    },
                                    onOpenGlobalAutoLyricsCenter = {
                                        viewModel.resetLyricsRecognitionState()
                                        recognizeInitialTab = 0
                                        showGlobalAutoLyricsSheet = true
                                    },
                                    onCancelAutoBatchLyrics = viewModel::cancelAutoBatchLyrics,
                                    onShowDetails = { mediaSpecsTarget = it },
                                    onOpenScanSheet = { showScanSheet = true },
                                    onOpenEqualizer = { showEqualizerSheet = true },
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onOpenFloatingLyrics = {
                                        hasOverlayPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
                                        showFloatingLyricsSheet = true
                                    },
                                    onOpenDefaultAppSettings = { showDefaultAppSheet = true },
                                    onOpenSettings = { showAppearanceSheet = true }
                                )
                            }

                            composable<VideoRoute> {
                                VideoScreen(
                                    videoList = filteredVideos,
                                    groups = videoGroups,
                                    selectedCategory = videoCategory,
                                    selectedGroupKey = selectedVideoGroup,
                                    searchQuery = videoSearch,
                                    sortOrder = videoSortOrder,
                                    viewMode = videoViewMode,
                                    customization = customization,
                                    hasMediaPermission = hasMediaPermission,
                                    onRequestPermission = { requestRequiredMediaPermissions() },
                                    onSelectCategory = viewModel::selectVideoCategory,
                                    onSelectGroup = viewModel::selectVideoGroup,
                                    onSearchChange = viewModel::updateVideoSearch,
                                    onSortChange = viewModel::setVideoSortOrder,
                                    onViewModeChange = viewModel::setVideoViewMode,
                                    onPlayVideo = { list, idx ->
                                        viewModel.coordinator.pauseForVideo()
                                        activeVideoRequest = VideoPlaybackRequest(list, idx)
                                    },
                                    onAddToPlaylist = { addToPlaylistTarget = it },
                                    onShowDetails = { mediaSpecsTarget = it },
                                    onOpenScanSheet = { showScanSheet = true },
                                    onOpenDefaultAppSettings = { showDefaultAppSheet = true },
                                    onOpenSettings = { showAppearanceSheet = true }
                                )
                            }

                            composable<PlaylistsRoute> {
                                PlaylistsScreen(
                                    playlists = playlists,
                                    recentMedia = recentMedia,
                                    allAudio = allAudio,
                                    allVideos = allVideos,
                                    observePlaylistItems = viewModel::observePlaylistItems,
                                    onCreatePlaylist = viewModel::createPlaylist,
                                    onRenamePlaylist = viewModel::renamePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onAddItemsToPlaylist = viewModel::addMediaToPlaylist,
                                    onRemoveItemFromPlaylist = viewModel::removeMediaFromPlaylist,
                                    onMovePlaylistItem = viewModel::movePlaylistItem,
                                    onPlayAudioList = { list, idx ->
                                        viewModel.playAudioTrack(list, idx)
                                        showFullMusicPlayer = true
                                    },
                                    onPlayVideoList = { list, idx ->
                                        viewModel.coordinator.pauseForVideo()
                                        activeVideoRequest = VideoPlaybackRequest(list, idx)
                                    }
                                )
                            }
                        }
                    }

                    InAppFloatingLyricsOverlay(
                        playbackState = playbackState,
                        config = floatingConfig,
                        onClose = { viewModel.coordinator.setInAppFloatingLyrics(false) },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }
    }

    // Shared Modal Sheets & Dialogs
    if (showScanSheet) {
        LocalScanSheet(
            scanState = scanState,
            filterShortAudio = filterShortAudio,
            onToggleFilterShort = viewModel::setFilterShortAudio,
            onScanDeviceMediaStore = {
                if (checkMediaPermissions()) {
                    hasMediaPermission = true
                    viewModel.scanDeviceLibrary(silent = false)
                } else {
                    requestRequiredMediaPermissions()
                }
            },
            onPickSafFolder = { safFolderLauncher.launch(null) },
            onImportFiles = { importFilesLauncher.launch(arrayOf("audio/*", "video/*")) },
            onDismiss = { showScanSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            state = playbackState.sleepTimer,
            onSelectMinutes = { min ->
                viewModel.coordinator.startSleepTimerMinutes(min)
                viewModel.emitMessage("定时关闭已设定：${min} 分钟后自动暂停")
            },
            onSelectEndOfTrack = {
                viewModel.coordinator.startSleepTimerEndOfTrack()
                viewModel.emitMessage("将在当前曲目播放完毕后暂停")
            },
            onCancelTimer = {
                viewModel.coordinator.cancelSleepTimer()
                viewModel.emitMessage("已取消定时关闭")
            },
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = playbackState.playbackSpeed,
            onSelectSpeed = { viewModel.coordinator.setPlaybackSpeed(it) },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            config = playbackState.equalizerConfig,
            onUpdateConfig = { viewModel.coordinator.updateEqualizerConfig(it) },
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showFloatingLyricsSheet) {
        FloatingLyricsSettingsSheet(
            config = floatingConfig,
            hasOverlayPermission = hasOverlayPermission,
            onToggleDesktop = { enabled ->
                val ok = viewModel.coordinator.setDesktopFloatingLyrics(enabled)
                if (!ok) {
                    viewModel.emitMessage("请先授予系统悬浮窗权限")
                } else {
                    viewModel.emitMessage(if (enabled) "桌面悬浮歌词已开启" else "桌面悬浮歌词已关闭")
                }
            },
            onToggleInApp = { enabled ->
                viewModel.coordinator.setInAppFloatingLyrics(enabled)
            },
            onRequestOverlayPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    overlayPermissionLauncher.launch(intent)
                }
            },
            onUpdateConfig = { viewModel.coordinator.updateFloatingLyricsStyle(it) },
            onDismiss = { showFloatingLyricsSheet = false }
        )
    }

    if (showAppearanceSheet) {
        AppearanceCustomizationSheet(
            config = customization,
            maxSupportedRefreshRateHz = maxSupportedRefreshRateHz,
            onUpdateConfig = viewModel::updateUiCustomization,
            onResetDefaults = viewModel::resetUiCustomization,
            onOpenFloatingLyrics = {
                hasOverlayPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
                showFloatingLyricsSheet = true
            },
            onOpenScan = { showScanSheet = true },
            onOpenDefaultAppSettings = { showDefaultAppSheet = true },
            onDismiss = { showAppearanceSheet = false }
        )
    }

    if (showDefaultAppSheet) {
        DefaultAppSettingsSheet(
            onEmitMessage = viewModel::emitMessage,
            onDismiss = { showDefaultAppSheet = false }
        )
    }

    if (recognizeLyricsTarget != null || showGlobalAutoLyricsSheet) {
        val activeTrack = recognizeLyricsTarget
        LyricsRecognitionSheet(
            track = activeTrack,
            initialTab = recognizeInitialTab,
            recognitionState = lyricsRecognitionState,
            autoBatchProgress = autoBatchProgress,
            apiConfig = lyricsApiConfig,
            translationConfig = translationConfig,
            onAutoMatchOnline = { track -> viewModel.autoMatchOnlineLyrics(track) },
            onSearchOnline = { q, track -> viewModel.searchOnlineLyrics(q, track) },
            onApplyCandidate = { track, cand -> viewModel.applyLyricsCandidate(track, cand) },
            onSaveApiConfig = viewModel::saveLyricsApiConfig,
            onRecognizeWithCustomApi = { track, cfg -> viewModel.recognizeLyricsWithCustomApi(track, cfg) },
            onExtractOfflineEmbedded = { track -> viewModel.extractOfflineLyrics(track) },
            onUpdateTranslationConfig = viewModel::updateTranslationConfig,
            onSaveTranslationConfig = viewModel::saveTranslationConfigWithToast,
            onTranslateTrack = { track, cfg -> viewModel.translateTrackLyrics(track, cfg, forceReTranslate = true) },
            onStartAutoRecognizeAll = { viewModel.triggerAutoRecognizeAllAudio(forceRetry = true) },
            onCancelAutoRecognizeAll = viewModel::cancelAutoBatchLyrics,
            onDismiss = {
                recognizeLyricsTarget = null
                showGlobalAutoLyricsSheet = false
            }
        )
    }

    if (showCreateCategoryDialog) {
        CustomCategoryEditorDialog(
            dialogTitle = "新建歌曲分类",
            onConfirm = { name, desc, colorIdx ->
                viewModel.createCustomCategory(name, desc, colorIdx)
                showCreateCategoryDialog = false
            },
            onDismiss = { showCreateCategoryDialog = false }
        )
    }

    editingCustomCategory?.let { category ->
        CustomCategoryEditorDialog(
            dialogTitle = "编辑歌曲分类",
            initialName = category.name,
            initialDescription = category.description,
            initialColorIndex = category.colorIndex,
            onConfirm = { name, desc, colorIdx ->
                viewModel.updateCustomCategory(category.id, name, desc, colorIdx)
                editingCustomCategory = null
            },
            onDismiss = { editingCustomCategory = null }
        )
    }

    assignCategoryTarget?.let { track ->
        AssignSongCategoriesDialog(
            track = track,
            categories = customCategories,
            initialSelectedIds = songCategoryIdsMap[track.uri] ?: emptySet(),
            onConfirm = { ids ->
                viewModel.setSongCategories(track.uri, ids)
            },
            onCreateCategory = { name, desc, colorIdx ->
                viewModel.createCustomCategory(name, desc, colorIdx)
            },
            onDismiss = { assignCategoryTarget = null }
        )
    }

    batchAddToCategoryTarget?.let { category ->
        val alreadyAssigned = remember(songCategoryIdsMap, category.id) {
            songCategoryIdsMap.filterValues { category.id in it }.keys
        }
        BatchAssignSongsToCategoryDialog(
            categoryName = category.name,
            allAudio = allAudio,
            alreadyAssignedUris = alreadyAssigned,
            onConfirm = { uris ->
                viewModel.addSongsToCategory(category.id, uris, category.name)
                batchAddToCategoryTarget = null
            },
            onDismiss = { batchAddToCategoryTarget = null }
        )
    }

    addToPlaylistTarget?.let { media ->
        AddToPlaylistDialog(
            playlists = playlists,
            onSelectPlaylist = { pl ->
                viewModel.addMediaToPlaylist(pl.id, listOf(media.uri), pl.name)
            },
            onCreateNew = { name ->
                viewModel.createPlaylist(name)
            },
            onDismiss = { addToPlaylistTarget = null }
        )
    }

    mediaSpecsTarget?.let { media ->
        val liveDetails = if (media.uri == playbackState.currentTrack?.uri) playbackState.streamDetails else null
        MediaSpecsDialog(
            media = media,
            streamDetails = liveDetails,
            onDismiss = { mediaSpecsTarget = null }
        )
    }
}
