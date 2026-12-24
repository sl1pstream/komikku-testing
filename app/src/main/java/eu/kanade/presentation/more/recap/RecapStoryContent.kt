package eu.kanade.presentation.more.recap

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.view.PixelCopy
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import eu.kanade.tachiyomi.data.saver.Image
import eu.kanade.tachiyomi.data.saver.ImageSaver
import eu.kanade.tachiyomi.data.saver.Location
import eu.kanade.tachiyomi.util.system.getBitmapOrNull
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.history.model.PeriodRecap
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import android.graphics.Color as AndroidColor

private fun pageDurationMs(page: RecapStoryPage): Long = when (page) {
    RecapStoryPage.OPENER -> 4_500L
    RecapStoryPage.MOST_READ, RecapStoryPage.COMPLETED -> 6_500L
    RecapStoryPage.CARD -> Long.MAX_VALUE
    else -> 6_000L
}

// KMK -->
/** Time for a page's transition, staggered fades and count-up to finish drawing. */
private fun pageSettleMs(page: RecapStoryPage): Long {
    val longestEntrance = when (page) {
        RecapStoryPage.OPENER -> 450L
        RecapStoryPage.NUMBERS, RecapStoryPage.CARD -> 900L
        else -> 680L // fadeInOnAppear's largest delay (330 ms) + its 350 ms duration
    }
    // 450 ms AnimatedContent slide, plus a small buffer before capture.
    return 450L + longestEntrance + 150L
}
// KMK <--

/** The title whose cover accents [page] (seed color + backdrop). */
private fun relevantMangaId(page: RecapStoryPage, recap: PeriodRecap): Long? = when (page) {
    RecapStoryPage.COMPLETED -> recap.completedMangaIds.firstOrNull()
    RecapStoryPage.KEPT_UP -> recap.keptUpMangaIds.firstOrNull()
    else -> recap.rankedTitles.firstOrNull()?.mangaId
}

private fun averageCoverColor(bitmap: Bitmap): Int? {
    val scaled = Bitmap.createScaledBitmap(bitmap, 48, 64, true)
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0L
    for (x in 0 until scaled.width) {
        for (y in 0 until scaled.height) {
            val pixel = scaled.getPixel(x, y)
            if (AndroidColor.alpha(pixel) < 128) continue
            val r = AndroidColor.red(pixel)
            val g = AndroidColor.green(pixel)
            val b = AndroidColor.blue(pixel)
            val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            if (luminance < 0.06 || luminance > 0.96) continue
            rSum += r
            gSum += g
            bSum += b
            count++
        }
    }
    if (scaled !== bitmap) scaled.recycle()
    if (count == 0L) return null
    return AndroidColor.rgb(
        (rSum / count).toInt(),
        (gSum / count).toInt(),
        (bSum / count).toInt(),
    )
}

private suspend fun loadCoverColors(
    context: Context,
    mangaById: Map<Long, Manga>,
    mangaIds: List<Long>,
): Map<Long, Int> = withContext(Dispatchers.IO) {
    val loader = context.imageLoader
    mangaIds.map { mangaId ->
        async {
            val manga = mangaById[mangaId] ?: return@async null
            val color = runCatching {
                val drawable = loader.execute(
                    ImageRequest.Builder(context)
                        .data(manga.asMangaCover())
                        .allowHardware(false)
                        .size(200)
                        .build(),
                ).image?.asDrawable(context.resources)
                drawable?.getBitmapOrNull()?.let { averageCoverColor(it) }
            }.getOrNull()
            color?.let { mangaId to it }
        }
    }.awaitAll().filterNotNull().toMap()
}

// KMK -->
@Composable
private fun CoverBackdrop(manga: Manga?, seed: Color, onSettled: () -> Unit) {
    if (manga == null) return
    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxSize()) {
        coil3.compose.SubcomposeAsyncImage(
            // Software bitmaps let the capture fallback draw this page too.
            model = ImageRequest.Builder(context)
                .data(manga.asMangaCover())
                .allowHardware(false)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.32f),
            onSuccess = { onSettled() },
            onError = { onSettled() },
            error = {
                // KMK -->
                // Show a visible placeholder instead of a blank backdrop when the
                // cover cannot be loaded (e.g. auth-required sources).
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(seed.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = androidx.compose.ui.res.painterResource(eu.kanade.tachiyomi.R.drawable.cover_error_vector),
                        contentDescription = null,
                        tint = seed,
                        modifier = Modifier.size(72.dp),
                    )
                }
                // KMK <--
            },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(seed.copy(alpha = 0.30f), seed.copy(alpha = 0.78f)),
                    ),
                ),
        )
    }
}
// KMK <--

@Composable
fun RecapStoryContent(
    data: RecapStoryData,
    onClose: () -> Unit,
) {
    val pages = remember(data.recap) { recapPagesFor(data.recap, data.recap.period is RecapPeriod.Year) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var containerWidth by remember { mutableIntStateOf(1) }
    // Vertical pull offset while swipe-down-to-dismiss is in progress.
    var swipeOffsetY by remember { mutableFloatStateOf(0f) }
    var swipeSpringJob by remember { mutableStateOf<Job?>(null) }
    // KMK -->
    var pageReady by remember { mutableStateOf(false) }
    var backdropSettled by remember { mutableStateOf(true) }
    val saveButtonAlpha by animateFloatAsState(
        targetValue = if (pageReady) 1f else 0f,
        animationSpec = tween(300),
        label = "recapSaveButton",
    )
    // KMK <--
    val page = pages[pageIndex.coerceIn(0, pages.lastIndex)]
    val pausedState by rememberUpdatedState(paused)

    fun next() {
        if (pageIndex < pages.lastIndex) {
            // KMK -->
            pageReady = false
            // KMK <--
            pageIndex++
        }
    }

    fun previous() {
        if (pageIndex > 0) {
            // KMK -->
            pageReady = false
            // KMK <--
            pageIndex--
        }
    }

    LaunchedEffect(pageIndex) {
        progress = 0f
        if (page == RecapStoryPage.CARD) return@LaunchedEffect
        val duration = pageDurationMs(page).toFloat()
        var lastFrame = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            if (!pausedState) {
                progress += (now - lastFrame) / duration
                if (progress >= 1f) {
                    progress = 1f
                    next()
                    break
                }
            }
            lastFrame = now
        }
    }

    // KMK -->
    // Gate the download button on the page actually being settled: the transition,
    // staggered entrance animations and backdrop image must all be done before a
    // capture, which also avoids the PixelCopy failure this used to race with.
    LaunchedEffect(pageIndex) {
        pageReady = false
        backdropSettled = !backdropPages.contains(page) ||
            relevantMangaId(page, data.recap)?.let { data.mangaById[it] } == null
        delay(pageSettleMs(page))
        var waited = 0L
        while (!backdropSettled && waited < 2_000L) {
            delay(50L)
            waited += 50L
        }
        pageReady = true
    }
    // KMK <--

    val context = LocalContext.current

    // Sample accent colors from the covers that matter and pick a representative
    // title per genre, so pages can be dressed in their own title's colors/imagery.
    var coverColors by remember(data) { mutableStateOf(data.coverColors) }
    LaunchedEffect(data) {
        val ids = (
            data.recap.rankedTitles.take(6).map { it.mangaId } +
                data.recap.completedMangaIds.take(2) +
                data.recap.keptUpMangaIds.take(2)
            ).distinct()
        if (ids.isNotEmpty()) {
            coverColors = loadCoverColors(context, data.mangaById, ids).toImmutableMap()
        }
    }
    val genreRepresentatives = remember(data) {
        // Candidates per genre in ranked order. Assign rarest genres first and prefer
        // a cover not already used for another genre, so one broad top title does not
        // end up illustrating every genre it happens to have.
        val candidates = mutableMapOf<String, MutableList<Long>>()
        data.recap.rankedTitles.forEach { ranked ->
            data.mangaById[ranked.mangaId]?.genre
                ?.flatMap { it.split(",") }
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?.forEach { genre ->
                    candidates.getOrPut(genre) { mutableListOf() }.add(ranked.mangaId)
                }
        }
        val reps = mutableMapOf<String, Long>()
        val used = mutableSetOf<Long>()
        candidates.entries.sortedBy { it.value.size }.forEach { (genre, mangaIds) ->
            val pick = mangaIds.firstOrNull { it !in used } ?: mangaIds.first()
            reps[genre] = pick
            used.add(pick)
        }
        reps.toImmutableMap()
    }
    val enrichedData = remember(data, coverColors, genreRepresentatives) {
        data.copy(coverColors = coverColors, genreRepresentatives = genreRepresentatives)
    }

    val scheme = MaterialTheme.colorScheme
    val relevantId = relevantMangaId(page, data.recap)
    val seedColor = enrichedData.coverColors[relevantId]
        ?.let { Color(it) }
        ?: scheme.primary
    val backgroundBrush = remember(seedColor, scheme.background) {
        Brush.verticalGradient(
            listOf(
                lerp(scheme.background, seedColor, 0.38f),
                lerp(scheme.background, seedColor, 0.68f),
            ),
        )
    }
    val foreground = scheme.onBackground

    val densityValue = LocalDensity.current
    val localView = LocalView.current
    val statusTopPx = WindowInsets.statusBars.getTop(densityValue)
    val scope = rememberCoroutineScope()
    val savedMessage = stringResource(KMR.strings.recap_saved)
    val failedMessage = stringResource(KMR.strings.recap_save_failed)

    suspend fun capturePageBitmap(): Bitmap? = suspendCancellableCoroutine { cont ->
        val width = localView.width.coerceAtLeast(1)
        val height = localView.height.coerceAtLeast(1)
        // KMK -->
        fun crop(src: Bitmap): Bitmap {
            val controlsHeightPx = statusTopPx + densityValue.run { 67.dp.roundToPx() }
            // createBitmap may share src's buffer; recycling src here can invalidate
            // the cropped bitmap before it is compressed into the saved image.
            return if (controlsHeightPx in 0 until src.height) {
                Bitmap.createBitmap(src, 0, controlsHeightPx, src.width, src.height - controlsHeightPx)
            } else {
                src
            }
        }
        // KMK <--
        val full = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val request = PixelCopy.Request.Builder
            .ofWindow(localView)
            .setDestinationBitmap(full)
            .build()
        PixelCopy.request(request, androidx.core.content.ContextCompat.getMainExecutor(context)) { result ->
            if (!cont.isActive) return@request
            if (result.status == PixelCopy.SUCCESS) {
                cont.resume(crop(result.bitmap ?: full))
            } else {
                // KMK -->
                "Recap".logcat(priority = LogPriority.WARN) { "Recap capture: PixelCopy failed with status ${result.status}" }
                val fallback = runCatching {
                    val software = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    localView.draw(android.graphics.Canvas(software))
                    software
                }
                    .onFailure { "Recap".logcat(priority = LogPriority.ERROR, throwable = it) { "Recap capture: software draw failed" } }
                    .getOrNull()
                // KMK <--
                full.recycle()
                cont.resume(fallback?.let { crop(it) })
            }
        }
    }

    fun saveCurrentPage() {
        scope.launch {
            // Capture with PixelCopy (handles hardware-accelerated cover bitmaps,
            // which software View.draw rejects on image-heavy pages), falling back
            // to a software draw. Crop away the progress/buttons overlay.
            // KMK -->
            var bitmap = capturePageBitmap()
            if (bitmap == null) {
                "Recap".logcat(priority = LogPriority.WARN) { "Recap capture failed, retrying after a frame" }
                withFrameMillis { it }
                bitmap = capturePageBitmap()
            }
            if (bitmap == null) {
                "Recap".logcat(priority = LogPriority.ERROR) { "Recap capture failed: null bitmap" }
                Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show()
                return@launch
            }
            // KMK <--
            // KMK -->
            // A timestamp makes each save a fresh MediaStore row. Reusing an existing
            // row owned by another install fails with RecoverableSecurityException
            // on Android 10+ when the app tries to open it for writing.
            val name = "recap_" +
                data.recap.period.key().replace(":", "-").lowercase(Locale.ROOT) +
                "_" + page.name.lowercase(Locale.ROOT) +
                "_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            // KMK <--
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    ImageSaver(context).save(
                        Image.Cover(bitmap, name, Location.Pictures.create("Recap")),
                    )
                }
                    // KMK -->
                    .onFailure { "Recap".logcat(priority = LogPriority.ERROR, throwable = it) { "Recap save failed for $name" } }
                    // KMK <--
                    .isSuccess
            }
            val message = if (saved) savedMessage else failedMessage
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    // KMK -->
    val savePermissionRequester = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> if (granted) saveCurrentPage() },
    )
    // KMK <--

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush),
    ) {
        CompositionLocalProvider(LocalContentColor provides foreground) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = swipeOffsetY }
                    .onSizeChanged { containerWidth = it.width }
                    .pointerInput(pages) {
                        val dismissThresholdPx = 120.dp.toPx()
                        // One gesture handler for taps, press-to-pause, and
                        // swipe-down-to-dismiss, so they cannot compete:
                        // a release without a downward drag is a tap
                        // (left third = previous, elsewhere = next, as before,
                        // with auto-advance paused while pressed), while a
                        // downward drag past the threshold closes the recap.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            swipeSpringJob?.cancel()
                            paused = true
                            val downX = down.position.x
                            val downY = down.position.y
                            var dragY = 0f
                            var isDraggingDown = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val dy = change.position.y - downY
                                val dx = change.position.x - downX
                                if (!isDraggingDown && dy > viewConfiguration.touchSlop && dy > abs(dx)) {
                                    isDraggingDown = true
                                }
                                if (isDraggingDown) {
                                    dragY = dy.coerceAtLeast(0f)
                                    swipeOffsetY = dragY
                                    change.consume()
                                }
                            }
                            paused = false
                            if (isDraggingDown && dragY > dismissThresholdPx) {
                                onClose()
                            } else if (isDraggingDown) {
                                val from = dragY
                                swipeSpringJob = scope.launch {
                                    Animatable(from).animateTo(0f, tween(durationMillis = 200)) {
                                        swipeOffsetY = value
                                    }
                                }
                            } else if (downX < containerWidth / 3f) {
                                previous()
                            } else {
                                next()
                            }
                        }
                    },
            ) {
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (slideInHorizontally(tween(450)) { dir * it / 3 } + fadeIn(tween(450))) togetherWith
                            (slideOutHorizontally(tween(450)) { -dir * it / 3 } + fadeOut(tween(450)))
                    },
                    label = "recapPage",
                ) { targetPage ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (targetPage in backdropPages) {
                            val targetRelevantId = relevantMangaId(targetPage, data.recap)
                            CoverBackdrop(
                                manga = targetRelevantId?.let { enrichedData.mangaById[it] },
                                seed = enrichedData.coverColors[targetRelevantId]
                                    ?.let { Color(it) }
                                    ?: seedColor,
                                // KMK -->
                                onSettled = { backdropSettled = true },
                                // KMK <--
                            )
                        }
                        RecapPageContent(page = targetPage, data = enrichedData)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pages.forEachIndexed { index, _ ->
                    val fraction = when {
                        index < pageIndex -> 1f
                        index == pageIndex -> progress
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(foreground.copy(alpha = 0.25f)),
                    ) {
                        if (fraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .background(foreground),
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(tachiyomi.i18n.MR.strings.action_close),
                        tint = foreground,
                    )
                }
                // KMK -->
                // Keep the slot so the close button doesn't jump, and fade the save
                // button in only once the page has fully loaded in.
                Box(modifier = Modifier.size(48.dp)) {
                    IconButton(
                        onClick = {
                            // KMK -->
                            if (
                                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                                PackageManager.PERMISSION_DENIED
                            ) {
                                savePermissionRequester.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            } else {
                                // KMK <--
                                saveCurrentPage()
                                // KMK -->
                            }
                            // KMK <--
                        },
                        modifier = Modifier.alpha(saveButtonAlpha),
                        enabled = pageReady,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = stringResource(KMR.strings.recap_save_page),
                            tint = foreground,
                        )
                    }
                }
                // KMK <--
            }
        }
    }
}

private val backdropPages = setOf(
    RecapStoryPage.OPENER,
    RecapStoryPage.MOST_READ,
    RecapStoryPage.COMPLETED,
    RecapStoryPage.CARD,
)
