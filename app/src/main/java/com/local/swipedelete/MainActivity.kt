package com.local.swipedelete

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

private enum class SwipeDirection {
    LEFT,
    RIGHT
}

private sealed class SwipeHistoryEntry(val item: MediaItem) {
    class Kept(item: MediaItem) : SwipeHistoryEntry(item)
    class QueuedTrash(item: MediaItem) : SwipeHistoryEntry(item)
}

private val AppColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF0A0B0E),
    background = Color(0xFF090A0D),
    surface = Color(0xFF13151B),
    surfaceVariant = Color(0xFF1C2029),
    onBackground = Color(0xFFF3F4F6),
    onSurface = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF9CA3AF),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private val KeepGreen = Color(0xFF22C55E)
private val TrashRed = Color(0xFFEF4444)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MaterialTheme(colorScheme = AppColorScheme) {
                SwipeDeleteApp()
            }
        }
    }
}

private fun requiredMediaPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun hasMediaPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val images = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_IMAGES
        ) == PackageManager.PERMISSION_GRANTED
        val video = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED
        val visualSelected = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        images || video || visualSelected
    } else {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }
}

private fun formatBytes(bytes: Long): String {
    val safeBytes = bytes.coerceAtLeast(0L)
    val kb = 1_024.0
    val mb = kb * 1_024.0
    val gb = mb * 1_024.0
    return when {
        safeBytes >= gb -> String.format(Locale.getDefault(), "%.1f GB", safeBytes / gb)
        safeBytes >= mb -> String.format(Locale.getDefault(), "%.1f MB", safeBytes / mb)
        safeBytes >= kb -> String.format(Locale.getDefault(), "%.0f KB", safeBytes / kb)
        else -> "$safeBytes B"
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

@Composable
private fun SwipeDeleteApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var permissionGranted by remember { mutableStateOf(hasMediaPermission(context)) }
    var isLoading by remember { mutableStateOf(false) }

    // All session state lives strictly in memory and resets on every app launch.
    var allMedia by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var keptUris by remember { mutableStateOf<Set<Uri>>(emptySet()) }
    val trashQueue = remember { mutableStateListOf<Uri>() }
    val undoStack = remember { mutableStateListOf<SwipeHistoryEntry>() }

    var selectedFolder by remember { mutableStateOf("All") }
    var selectedType by remember { mutableStateOf(MediaTypeFilter.ALL) }
    var sortOrder by remember { mutableStateOf(SortOrder.NEWEST) }

    var pendingTrashBatch by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var programmaticSwipe by remember { mutableStateOf<Pair<Uri, SwipeDirection>?>(null) }
    var fullscreenItem by remember { mutableStateOf<MediaItem?>(null) }
    var availableUpdate by remember { mutableStateOf<AvailableUpdate?>(null) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateDownloadProgress by remember { mutableStateOf<Float?>(null) }
    var updateDownloadError by remember { mutableStateOf<String?>(null) }

    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(false)
            .build()
    }

    DisposableEffect(imageLoader) {
        onDispose {
            imageLoader.shutdown()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionGranted = hasMediaPermission(context)
    }

    val trashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val batch = pendingTrashBatch
        pendingTrashBatch = emptyList()
        if (result.resultCode == Activity.RESULT_OK && batch.isNotEmpty()) {
            val batchSet = batch.toSet()
            allMedia = allMedia.filterNot { it.uri in batchSet }
            trashQueue.removeAll(batchSet)
            undoStack.removeAll { it.item.uri in batchSet }
            scope.launch {
                snackbarHostState.showSnackbar("Moved ${batch.size} item(s) to Recycle Bin")
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!permissionGranted) {
            permissionLauncher.launch(requiredMediaPermissions())
        }
        availableUpdate = UpdateChecker.checkForUpdate(context)
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) {
            isLoading = true
            allMedia = MediaRepository.loadAllMedia(context.contentResolver)
            isLoading = false
        }
    }

    val folders = remember(allMedia) {
        val dynamicBuckets = allMedia
            .map { it.bucketName }
            .distinct()
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
        listOf("All") + dynamicBuckets
    }

    LaunchedEffect(folders) {
        if (selectedFolder != "All" && selectedFolder !in folders) {
            selectedFolder = "All"
        }
    }

    val trashQueueSet by remember { derivedStateOf { trashQueue.toSet() } }

    val trashTotalBytes by remember(allMedia) {
        derivedStateOf {
            if (trashQueue.isEmpty()) {
                0L
            } else {
                val queuedSet = trashQueue.toSet()
                allMedia.sumOf { if (it.uri in queuedSet) it.sizeBytes else 0L }
            }
        }
    }

    val visibleDeck = remember(allMedia, keptUris, trashQueueSet, selectedFolder, selectedType, sortOrder) {
        val filtered = allMedia.filter { item ->
            item.uri !in keptUris &&
                item.uri !in trashQueueSet &&
                (selectedFolder == "All" || item.bucketName == selectedFolder) &&
                when (selectedType) {
                    MediaTypeFilter.ALL -> true
                    MediaTypeFilter.PHOTOS -> item.type == MediaType.PHOTO
                    MediaTypeFilter.VIDEOS -> item.type == MediaType.VIDEO
                }
        }
        when (sortOrder) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.dateAddedSeconds }
            SortOrder.OLDEST -> filtered.sortedBy { it.dateAddedSeconds }
        }
    }

    // Preload the next 3 items at exact screen pixel dimensions for zero-jank 120Hz swipes.
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val preloadWidthPx = remember(config.screenWidthDp, density) {
        with(density) { config.screenWidthDp.dp.roundToPx().coerceAtLeast(720) }
    }
    val preloadHeightPx = remember(config.screenHeightDp, density) {
        with(density) { config.screenHeightDp.dp.roundToPx().coerceAtLeast(1280) }
    }

    val upcomingUris = remember(visibleDeck) {
        visibleDeck.drop(1).take(3).map { it.uri }
    }

    LaunchedEffect(upcomingUris) {
        upcomingUris.forEach { uri ->
            val request = ImageRequest.Builder(context)
                .data(uri)
                .size(preloadWidthPx, preloadHeightPx)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .build()
            imageLoader.enqueue(request)
        }
    }

    fun commitSwipe(item: MediaItem, direction: SwipeDirection) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when (direction) {
            SwipeDirection.RIGHT -> {
                keptUris = keptUris + item.uri
                undoStack.add(SwipeHistoryEntry.Kept(item))
            }
            SwipeDirection.LEFT -> {
                if (item.uri !in trashQueue) {
                    trashQueue.add(item.uri)
                }
                undoStack.add(SwipeHistoryEntry.QueuedTrash(item))
            }
        }
    }

    fun performUndo() {
        if (undoStack.isEmpty()) return
        val last = undoStack.removeAt(undoStack.lastIndex)
        when (last) {
            is SwipeHistoryEntry.Kept -> keptUris = keptUris - last.item.uri
            is SwipeHistoryEntry.QueuedTrash -> trashQueue.remove(last.item.uri)
        }
        // Ensure the restored item is immediately visible if filters changed.
        if (selectedFolder != "All" && last.item.bucketName != selectedFolder) {
            selectedFolder = "All"
        }
        if ((selectedType == MediaTypeFilter.PHOTOS && last.item.type != MediaType.PHOTO) ||
            (selectedType == MediaTypeFilter.VIDEOS && last.item.type != MediaType.VIDEO)
        ) {
            selectedType = MediaTypeFilter.ALL
        }
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun triggerBatchTrash() {
        val uris = trashQueue.toList()
        if (uris.isEmpty()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                pendingTrashBatch = uris
                val pendingIntent = MediaStore.createTrashRequest(
                    context.contentResolver,
                    uris,
                    true
                )
                val request = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                trashLauncher.launch(request)
            } catch (e: Exception) {
                pendingTrashBatch = emptyList()
                scope.launch {
                    snackbarHostState.showSnackbar("Unable to create trash request: ${e.localizedMessage ?: "error"}")
                }
            }
        } else {
            // API 29 fallback (MediaStore.createTrashRequest requires API 30+).
            scope.launch {
                val deleted = withContext(Dispatchers.IO) {
                    val removed = mutableListOf<Uri>()
                    for (uri in uris) {
                        runCatching {
                            if (context.contentResolver.delete(uri, null, null) > 0) {
                                removed.add(uri)
                            }
                        }
                    }
                    removed
                }
                if (deleted.isNotEmpty()) {
                    val deletedSet = deleted.toSet()
                    allMedia = allMedia.filterNot { it.uri in deletedSet }
                    trashQueue.removeAll(deletedSet)
                    undoStack.removeAll { it.item.uri in deletedSet }
                    snackbarHostState.showSnackbar("Deleted ${deleted.size} item(s)")
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            if (!permissionGranted) {
                PermissionGate(
                    onRequestPermission = {
                        permissionLauncher.launch(requiredMediaPermissions())
                    }
                )
            } else {
                TopFilterBar(
                    folders = folders,
                    selectedFolder = selectedFolder,
                    onSelectFolder = { selectedFolder = it },
                    selectedType = selectedType,
                    onSelectType = { selectedType = it },
                    sortOrder = sortOrder,
                    onToggleSort = {
                        sortOrder = if (sortOrder == SortOrder.NEWEST) {
                            SortOrder.OLDEST
                        } else {
                            SortOrder.NEWEST
                        }
                    }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> {
                            CircularProgressIndicator(color = Color.White)
                        }
                        visibleDeck.isEmpty() -> {
                            EmptyDeckState(
                                trashCount = trashQueue.size,
                                trashTotalBytes = trashTotalBytes
                            )
                        }
                        else -> {
                            SwipeCardStack(
                                deck = visibleDeck,
                                imageLoader = imageLoader,
                                targetWidthPx = preloadWidthPx,
                                targetHeightPx = preloadHeightPx,
                                isVideoPlaybackActive = fullscreenItem == null,
                                programmaticSwipe = programmaticSwipe,
                                onClearProgrammaticSwipe = { programmaticSwipe = null },
                                onTapActiveCard = { item -> fullscreenItem = item },
                                onSwiped = ::commitSwipe
                            )
                        }
                    }
                }

                BottomControlsBar(
                    canUndo = undoStack.isNotEmpty(),
                    hasActiveCard = visibleDeck.isNotEmpty() && programmaticSwipe == null,
                    trashCount = trashQueue.size,
                    trashTotalBytes = trashTotalBytes,
                    onUndo = ::performUndo,
                    onTrash = {
                        visibleDeck.firstOrNull()?.let { active ->
                            programmaticSwipe = active.uri to SwipeDirection.LEFT
                        }
                    },
                    onKeep = {
                        visibleDeck.firstOrNull()?.let { active ->
                            programmaticSwipe = active.uri to SwipeDirection.RIGHT
                        }
                    },
                    onSendToTrash = ::triggerBatchTrash
                )
            }
        }
    }

    fullscreenItem?.let { item ->
        FullscreenMediaViewer(
            item = item,
            imageLoader = imageLoader,
            onDismiss = { fullscreenItem = null },
            onKeep = {
                fullscreenItem = null
                commitSwipe(item, SwipeDirection.RIGHT)
            },
            onTrash = {
                fullscreenItem = null
                commitSwipe(item, SwipeDirection.LEFT)
            }
        )
    }

    availableUpdate?.let { update ->
        UpdateAvailableDialog(
            update = update,
            isDownloading = isDownloadingUpdate,
            downloadProgress = updateDownloadProgress,
            errorMessage = updateDownloadError,
            onDismiss = {
                if (!isDownloadingUpdate) {
                    availableUpdate = null
                    updateDownloadError = null
                }
            },
            onDownloadAndInstall = {
                if (!isDownloadingUpdate) {
                    isDownloadingUpdate = true
                    updateDownloadProgress = null
                    updateDownloadError = null
                    scope.launch {
                        val result = UpdateChecker.downloadApk(
                            context = context,
                            update = update,
                            onProgress = { progress -> updateDownloadProgress = progress }
                        )
                        isDownloadingUpdate = false
                        result.onSuccess { apkFile ->
                            availableUpdate = null
                            updateDownloadProgress = null
                            runCatching {
                                UpdateChecker.launchInstaller(context, apkFile)
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(
                                    "Unable to open installer: ${err.localizedMessage ?: "error"}"
                                )
                            }
                        }.onFailure { err ->
                            updateDownloadError = err.localizedMessage ?: "Download failed"
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun TopFilterBar(
    folders: List<String>,
    selectedFolder: String,
    onSelectFolder: (String) -> Unit,
    selectedType: MediaTypeFilter,
    onSelectType: (MediaTypeFilter) -> Unit,
    sortOrder: SortOrder,
    onToggleSort: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1: Full-width media type filters and sort toggle
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(MediaTypeFilter.entries) { filter ->
                val selected = filter == selectedType
                FilterChip(
                    selected = selected,
                    onClick = { onSelectType(filter) },
                    label = {
                        Text(
                            text = filter.label,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.White,
                        selectedLabelColor = Color.Black,
                        containerColor = Color(0xFF181B22),
                        labelColor = Color(0xFFD1D5DB)
                    ),
                    border = null
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = onToggleSort,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = "Toggle sort order",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = sortOrder.label,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0xFF181B22),
                        labelColor = Color(0xFFD1D5DB),
                        iconColor = Color(0xFFD1D5DB)
                    ),
                    border = null
                )
            }
        }

        // Row 2: Dynamically detected MediaStore folders ("All" + buckets)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(folders, key = { it }) { folder ->
                val selected = folder == selectedFolder
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFolder(folder) },
                    label = {
                        Text(
                            text = folder,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF2E3440),
                        selectedLabelColor = Color.White,
                        containerColor = Color(0xFF13151B),
                        labelColor = Color(0xFF9CA3AF)
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = Color(0xFF232732),
                        selectedBorderColor = Color(0xFF525A6E)
                    )
                )
            }
        }
    }
}

@Composable
private fun SwipeCardStack(
    deck: List<MediaItem>,
    imageLoader: ImageLoader,
    targetWidthPx: Int,
    targetHeightPx: Int,
    isVideoPlaybackActive: Boolean,
    programmaticSwipe: Pair<Uri, SwipeDirection>?,
    onClearProgrammaticSwipe: () -> Unit,
    onTapActiveCard: (MediaItem) -> Unit,
    onSwiped: (MediaItem, SwipeDirection) -> Unit
) {
    val activeItem = deck.first()
    val nextItem = deck.getOrNull(1)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val cardWidthPx = with(LocalDensity.current) { maxWidth.toPx().coerceAtLeast(1f) }
        val swipeThresholdPx = cardWidthPx * 0.28f

        val offsetX = remember(activeItem.uri) { Animatable(0f) }
        val offsetY = remember(activeItem.uri) { Animatable(0f) }
        var isCommitting by remember(activeItem.uri) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        // Interpolated drag progress in [0f, 1f]
        val dragFraction = (abs(offsetX.value) / swipeThresholdPx).coerceIn(0f, 1f)

        // Programmatic swipe triggered by bottom Keep / Trash buttons
        LaunchedEffect(activeItem.uri, programmaticSwipe) {
            val pending = programmaticSwipe
            if (pending != null && pending.first == activeItem.uri && !isCommitting) {
                isCommitting = true
                val targetX = if (pending.second == SwipeDirection.RIGHT) {
                    cardWidthPx * 1.45f
                } else {
                    -cardWidthPx * 1.45f
                }
                offsetX.animateTo(
                    targetValue = targetX,
                    animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing)
                )
                onClearProgrammaticSwipe()
                onSwiped(activeItem, pending.second)
            }
        }

        // Underlying next card scales smoothly into focus as top card is dragged
        if (nextItem != null) {
            key(nextItem.uri) {
                val underScale = 0.94f + (0.06f * dragFraction)
                val underAlpha = 0.65f + (0.35f * dragFraction)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = underScale
                            scaleY = underScale
                            alpha = underAlpha
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF13151B))
                ) {
                    PhotoCardContent(
                        uri = nextItem.uri,
                        imageLoader = imageLoader,
                        targetWidthPx = targetWidthPx,
                        targetHeightPx = targetHeightPx
                    )
                }
            }
        }

        // Top active swipeable card
        key(activeItem.uri) {
            val rotationDeg = (offsetX.value / cardWidthPx) * 14f
            val isDraggingRight = offsetX.value > 0f
            val tintAlpha = (dragFraction * 0.34f).coerceIn(0f, 0.34f)
            val tintColor = if (isDraggingRight) KeepGreen else TrashRed

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = offsetX.value
                        translationY = offsetY.value
                        rotationZ = rotationDeg
                    }
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF13151B))
                    .pointerInput(activeItem.uri) {
                        detectDragGestures(
                            onDragCancel = {
                                scope.launch {
                                    launch {
                                        offsetX.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                    launch {
                                        offsetY.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                }
                            },
                            onDragEnd = {
                                if (isCommitting) return@detectDragGestures
                                scope.launch {
                                    when {
                                        offsetX.value > swipeThresholdPx -> {
                                            isCommitting = true
                                            offsetX.animateTo(
                                                cardWidthPx * 1.45f,
                                                tween(190, easing = FastOutSlowInEasing)
                                            )
                                            onSwiped(activeItem, SwipeDirection.RIGHT)
                                        }
                                        offsetX.value < -swipeThresholdPx -> {
                                            isCommitting = true
                                            offsetX.animateTo(
                                                -cardWidthPx * 1.45f,
                                                tween(190, easing = FastOutSlowInEasing)
                                            )
                                            onSwiped(activeItem, SwipeDirection.LEFT)
                                        }
                                        else -> {
                                            launch {
                                                offsetX.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                            launch {
                                                offsetY.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            onDrag = { change, dragAmount ->
                                if (isCommitting) return@detectDragGestures
                                change.consume()
                                scope.launch {
                                    offsetX.snapTo(offsetX.value + dragAmount.x)
                                    offsetY.snapTo(offsetY.value + dragAmount.y * 0.35f)
                                }
                            }
                        )
                    }
                    .pointerInput(activeItem.uri) {
                        detectTapGestures(
                            onTap = {
                                if (!isCommitting && abs(offsetX.value) < 8f && abs(offsetY.value) < 8f) {
                                    onTapActiveCard(activeItem)
                                }
                            }
                        )
                    }
            ) {
                if (activeItem.type == MediaType.VIDEO) {
                    VideoCardContent(
                        uri = activeItem.uri,
                        imageLoader = imageLoader,
                        targetWidthPx = targetWidthPx,
                        targetHeightPx = targetHeightPx,
                        isPlaybackActive = isVideoPlaybackActive
                    )
                } else {
                    PhotoCardContent(
                        uri = activeItem.uri,
                        imageLoader = imageLoader,
                        targetWidthPx = targetWidthPx,
                        targetHeightPx = targetHeightPx
                    )
                }

                // Subtle red/green drag tint overlay
                if (tintAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(tintColor.copy(alpha = tintAlpha))
                    )
                }

                // Directional stamp while dragging
                if (dragFraction > 0.15f) {
                    val label = if (isDraggingRight) "KEEP" else "TRASH"
                    val stampAlignment = if (isDraggingRight) Alignment.TopStart else Alignment.TopEnd
                    Box(
                        modifier = Modifier
                            .align(stampAlignment)
                            .padding(24.dp)
                            .graphicsLayer { alpha = dragFraction }
                            .border(
                                width = 2.5.dp,
                                color = tintColor,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .background(
                                color = Color.Black.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            color = tintColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoCardContent(
    uri: Uri,
    imageLoader: ImageLoader,
    targetWidthPx: Int,
    targetHeightPx: Int
) {
    val context = LocalContext.current
    val request = remember(uri, targetWidthPx, targetHeightPx) {
        ImageRequest.Builder(context)
            .data(uri)
            .size(targetWidthPx, targetHeightPx)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun VideoCardContent(
    uri: Uri,
    imageLoader: ImageLoader,
    targetWidthPx: Int,
    targetHeightPx: Int,
    isPlaybackActive: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val exoPlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = isPlaybackActive
            setMediaItem(ExoMediaItem.fromUri(uri))
            prepare()
        }
    }

    LaunchedEffect(exoPlayer, isPlaybackActive) {
        if (isPlaybackActive) {
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        } else {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer, isPlaybackActive) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> if (isPlaybackActive) exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // First-frame thumbnail prevents black flash while decoder starts
        PhotoCardContent(
            uri = uri,
            imageLoader = imageLoader,
            targetWidthPx = targetWidthPx,
            targetHeightPx = targetHeightPx
        )

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.video_player_view, null) as PlayerView).apply {
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            onRelease = { view ->
                view.player = null
            }
        )

        // Subtle muted video indicator
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                .padding(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.VolumeOff,
                contentDescription = "Muted looping video",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun BottomControlsBar(
    canUndo: Boolean,
    hasActiveCard: Boolean,
    trashCount: Int,
    trashTotalBytes: Long,
    onUndo: () -> Unit,
    onTrash: () -> Unit,
    onKeep: () -> Unit,
    onSendToTrash: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Undo
            Surface(
                shape = CircleShape,
                color = Color(0xFF181B22),
                modifier = Modifier.size(54.dp)
            ) {
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay,
                        contentDescription = "Undo",
                        tint = if (canUndo) Color.White else Color(0xFF4B5563),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Queue for Trash
            Surface(
                shape = CircleShape,
                color = if (hasActiveCard) TrashRed.copy(alpha = 0.18f) else Color(0xFF181B22),
                modifier = Modifier
                    .size(68.dp)
                    .border(
                        width = 1.5.dp,
                        color = if (hasActiveCard) TrashRed else Color(0xFF272B36),
                        shape = CircleShape
                    )
            ) {
                IconButton(
                    onClick = onTrash,
                    enabled = hasActiveCard,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Queue for Trash",
                        tint = if (hasActiveCard) TrashRed else Color(0xFF4B5563),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Keep
            Surface(
                shape = CircleShape,
                color = if (hasActiveCard) KeepGreen.copy(alpha = 0.18f) else Color(0xFF181B22),
                modifier = Modifier
                    .size(68.dp)
                    .border(
                        width = 1.5.dp,
                        color = if (hasActiveCard) KeepGreen else Color(0xFF272B36),
                        shape = CircleShape
                    )
            ) {
                IconButton(
                    onClick = onKeep,
                    enabled = hasActiveCard,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Keep",
                        tint = if (hasActiveCard) KeepGreen else Color(0xFF4B5563),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = trashCount > 0,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Button(
                onClick = onSendToTrash,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 14.dp)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TrashRed,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Send to Trash ($trashCount) • ${formatBytes(trashTotalBytes)}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyDeckState(
    trashCount: Int,
    trashTotalBytes: Long
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "All caught up",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = if (trashCount > 0) {
                "$trashCount item(s) • ${formatBytes(trashTotalBytes)} queued for the 30-day Recycle Bin."
            } else {
                "No more items match the current filter."
            },
            color = Color(0xFF9CA3AF),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FullscreenMediaViewer(
    item: MediaItem,
    imageLoader: ImageLoader,
    onDismiss: () -> Unit,
    onKeep: () -> Unit,
    onTrash: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val density = LocalDensity.current
        val dismissThresholdPx = remember(density) { with(density) { 140.dp.toPx() } }
        val dismissOffsetY = remember(item.uri) { Animatable(0f) }

        val dismissProgress = (dismissOffsetY.value / dismissThresholdPx).coerceIn(0f, 1f)
        val backdropAlpha = (1f - dismissProgress * 0.45f).coerceIn(0.45f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = backdropAlpha))
        ) {
            if (item.type == MediaType.VIDEO) {
                FullscreenVideoViewer(
                    uri = item.uri,
                    dismissOffsetY = dismissOffsetY,
                    dismissThresholdPx = dismissThresholdPx,
                    onDismiss = onDismiss,
                    onKeep = onKeep,
                    onTrash = onTrash
                )
            } else {
                FullscreenImageViewer(
                    uri = item.uri,
                    imageLoader = imageLoader,
                    dismissOffsetY = dismissOffsetY,
                    dismissThresholdPx = dismissThresholdPx,
                    onDismiss = onDismiss
                )

                // Subtle bottom Keep / Trash quick actions for image mode
                FullscreenBottomDecisionRow(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 40.dp, vertical = 20.dp),
                    onTrash = onTrash,
                    onKeep = onKeep
                )
            }

            // Top close button (X)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.size(44.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close full-screen viewer",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenImageViewer(
    uri: Uri,
    imageLoader: ImageLoader,
    dismissOffsetY: Animatable<Float, *>,
    dismissThresholdPx: Float,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var scale by remember(uri) { mutableFloatStateOf(1f) }
    var offset by remember(uri) { mutableStateOf(Offset.Zero) }
    var dismissed by remember(uri) { mutableStateOf(false) }

    val imageRequest = remember(uri) {
        ImageRequest.Builder(context)
            .data(uri)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(uri) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val targetScale = 2.5f
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val maxX = (size.width * (targetScale - 1f)) / 2f
                            val maxY = (size.height * (targetScale - 1f)) / 2f
                            scale = targetScale
                            offset = Offset(
                                x = ((centerX - tapOffset.x) * (targetScale - 1f)).coerceIn(-maxX, maxX),
                                y = ((centerY - tapOffset.y) * (targetScale - 1f)).coerceIn(-maxY, maxY)
                            )
                        }
                    }
                )
            }
            .pointerInput(uri) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (dismissed) return@detectTransformGestures
                    val nextScale = (scale * zoom).coerceIn(1f, 5f)
                    if (nextScale > 1.01f || scale > 1.01f) {
                        scale = nextScale
                        if (nextScale <= 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val maxX = (size.width * (nextScale - 1f)) / 2f
                            val maxY = (size.height * (nextScale - 1f)) / 2f
                            offset = Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                            )
                        }
                        if (dismissOffsetY.value != 0f) {
                            scope.launch { dismissOffsetY.snapTo(0f) }
                        }
                    } else {
                        val nextY = (dismissOffsetY.value + pan.y).coerceAtLeast(0f)
                        scope.launch { dismissOffsetY.snapTo(nextY) }
                        if (nextY >= dismissThresholdPx) {
                            dismissed = true
                            onDismiss()
                        }
                    }
                }
            }
            .pointerInput(uri) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        if (event.changes.all { !it.pressed } && !dismissed && dismissOffsetY.value > 0f) {
                            scope.launch {
                                dismissOffsetY.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = imageRequest,
            imageLoader = imageLoader,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y + dismissOffsetY.value
                }
        )
    }
}

@Composable
private fun FullscreenVideoViewer(
    uri: Uri,
    dismissOffsetY: Animatable<Float, *>,
    dismissThresholdPx: Float,
    onDismiss: () -> Unit,
    onKeep: () -> Unit,
    onTrash: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var isPlaying by remember(uri) { mutableStateOf(true) }
    var isMuted by remember(uri) { mutableStateOf(false) }
    var userPaused by remember(uri) { mutableStateOf(false) }
    var durationMs by remember(uri) { mutableLongStateOf(0L) }
    var positionMs by remember(uri) { mutableLongStateOf(0L) }
    var isScrubbing by remember(uri) { mutableStateOf(false) }
    var scrubPositionMs by remember(uri) { mutableFloatStateOf(0f) }

    val exoPlayer = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            volume = 1f
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
            setMediaItem(ExoMediaItem.fromUri(uri))
            prepare()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = exoPlayer.duration
                if (dur > 0L) {
                    durationMs = dur
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.playWhenReady = false
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> if (!userPaused) exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(exoPlayer, isScrubbing) {
        while (true) {
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration
                if (dur > 0L) {
                    durationMs = dur
                }
            }
            delay(200L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(uri) {
                detectVerticalDragGestures(
                    onDragCancel = {
                        scope.launch {
                            dismissOffsetY.animateTo(
                                0f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    },
                    onDragEnd = {
                        if (dismissOffsetY.value >= dismissThresholdPx) {
                            onDismiss()
                        } else {
                            scope.launch {
                                dismissOffsetY.animateTo(
                                    0f,
                                    spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val nextY = (dismissOffsetY.value + dragAmount).coerceAtLeast(0f)
                        scope.launch { dismissOffsetY.snapTo(nextY) }
                    }
                )
            }
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = dismissOffsetY.value },
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.fullscreen_video_player_view, null) as PlayerView).apply {
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            onRelease = { view ->
                view.player = null
            }
        )

        // Bottom controls overlay: seekbar, elapsed/total time, play/pause, mute, and Keep/Trash
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val maxDuration = durationMs.coerceAtLeast(1L).toFloat()
            val sliderValue = if (isScrubbing) {
                scrubPositionMs.coerceIn(0f, maxDuration)
            } else {
                positionMs.toFloat().coerceIn(0f, maxDuration)
            }

            Slider(
                value = sliderValue,
                onValueChange = { value ->
                    isScrubbing = true
                    scrubPositionMs = value
                },
                onValueChangeFinished = {
                    val target = scrubPositionMs.toLong()
                    exoPlayer.seekTo(target)
                    positionMs = target
                    isScrubbing = false
                },
                valueRange = 0f..maxDuration,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (isPlaying) {
                                userPaused = true
                                exoPlayer.pause()
                            } else {
                                userPaused = false
                                exoPlayer.play()
                            }
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Text(
                        text = "${formatDuration(if (isScrubbing) scrubPositionMs.toLong() else positionMs)} / ${formatDuration(durationMs)}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        exoPlayer.volume = if (isMuted) 0f else 1f
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "Unmute" else "Mute",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            FullscreenBottomDecisionRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                onTrash = onTrash,
                onKeep = onKeep
            )
        }
    }
}

@Composable
private fun FullscreenBottomDecisionRow(
    modifier: Modifier = Modifier,
    onTrash: () -> Unit,
    onKeep: () -> Unit
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = TrashRed.copy(alpha = 0.2f),
            modifier = Modifier
                .size(56.dp)
                .border(1.5.dp, TrashRed, CircleShape)
        ) {
            IconButton(
                onClick = onTrash,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Queue for Trash",
                    tint = TrashRed,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = KeepGreen.copy(alpha = 0.2f),
            modifier = Modifier
                .size(56.dp)
                .border(1.5.dp, KeepGreen, CircleShape)
        ) {
            IconButton(
                onClick = onKeep,
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Keep",
                    tint = KeepGreen,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun UpdateAvailableDialog(
    update: AvailableUpdate,
    isDownloading: Boolean,
    downloadProgress: Float?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onDownloadAndInstall: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161922),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFD1D5DB),
        title = {
            Text(
                text = "Update available",
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val details = buildString {
                    append("A newer SwipeBin.apk build is ready")
                    if (update.tagName.isNotBlank()) {
                        append(" (${update.tagName})")
                    }
                    if (update.sizeBytes > 0L) {
                        append(" • ${formatBytes(update.sizeBytes)}")
                    }
                    append(".")
                }
                Text(
                    text = details,
                    fontSize = 14.sp,
                    color = Color(0xFFD1D5DB)
                )

                if (isDownloading) {
                    if (downloadProgress != null) {
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = Color.White,
                            trackColor = Color(0xFF272B36)
                        )
                        Text(
                            text = "Downloading… ${(downloadProgress * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = Color(0xFF9CA3AF)
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Color.White,
                            trackColor = Color(0xFF272B36)
                        )
                        Text(
                            text = "Downloading…",
                            fontSize = 12.sp,
                            color = Color(0xFF9CA3AF)
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        fontSize = 12.sp,
                        color = TrashRed
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDownloadAndInstall,
                enabled = !isDownloading,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black,
                    disabledContainerColor = Color(0xFF272B36),
                    disabledContentColor = Color(0xFF9CA3AF)
                )
            ) {
                Text(
                    text = if (isDownloading) "Downloading…" else "Download & Install",
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDownloading
            ) {
                Text(
                    text = "Later",
                    color = if (isDownloading) Color(0xFF4B5563) else Color(0xFF9CA3AF)
                )
            }
        }
    )
}

@Composable
private fun PermissionGate(onRequestPermission: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Media access required",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Allow access to photos and videos so you can swipe through your gallery and batch-move items to Android's 30-day Recycle Bin.",
            color = Color(0xFF9CA3AF),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRequestPermission,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black
            )
        ) {
            Text(
                text = "Grant Access",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
