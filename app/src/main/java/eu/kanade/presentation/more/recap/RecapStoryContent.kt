package eu.kanade.presentation.more.recap

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import eu.kanade.tachiyomi.data.saver.Image
import eu.kanade.tachiyomi.data.saver.ImageSaver
import eu.kanade.tachiyomi.data.saver.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import java.util.Locale

private fun pageDurationMs(page: RecapStoryPage): Long = when (page) {
    RecapStoryPage.OPENER -> 3_500L
    RecapStoryPage.MOST_READ, RecapStoryPage.COMPLETED -> 5_000L
    RecapStoryPage.CARD -> Long.MAX_VALUE
    else -> 4_500L
}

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
    val page = pages[pageIndex.coerceIn(0, pages.lastIndex)]
    val pausedState by rememberUpdatedState(paused)

    fun next() {
        if (pageIndex < pages.lastIndex) pageIndex++
    }

    fun previous() {
        if (pageIndex > 0) pageIndex--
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

    val scheme = MaterialTheme.colorScheme
    val (background, foreground) = listOf(
        scheme.primaryContainer to scheme.onPrimaryContainer,
        scheme.secondaryContainer to scheme.onSecondaryContainer,
        scheme.tertiaryContainer to scheme.onTertiaryContainer,
        scheme.surfaceVariant to scheme.onSurfaceVariant,
    )[pageIndex % 4]

    val graphicsLayer = rememberGraphicsLayer()
    val densityValue = LocalDensity.current
    val layoutDirectionValue = LocalLayoutDirection.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedMessage = stringResource(KMR.strings.recap_saved)
    val failedMessage = stringResource(KMR.strings.recap_save_failed)

    fun saveCurrentPage() {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                    val name = "recap_" +
                        data.recap.period.key().replace(":", "-").lowercase(Locale.ROOT) +
                        "_" + page.name.lowercase(Locale.ROOT)
                    ImageSaver(context).save(
                        Image.Cover(bitmap, name, Location.Pictures.create("Recap")),
                    )
                }
            }
            val message = if (result.isSuccess) savedMessage else failedMessage
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
    ) {
        CompositionLocalProvider(LocalContentColor provides foreground) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val drawScope = this
                        graphicsLayer.record(
                            density = densityValue,
                            layoutDirection = layoutDirectionValue,
                            size = size.toIntSize(),
                        ) { drawScope.drawContent() }
                        drawLayer(graphicsLayer)
                    }
                    .onSizeChanged { containerWidth = it.width }
                    .pointerInput(pages) {
                        detectTapGestures(
                            onPress = {
                                paused = true
                                tryAwaitRelease()
                                paused = false
                            },
                            onTap = { offset ->
                                if (offset.x < containerWidth / 3f) {
                                    previous()
                                } else {
                                    next()
                                }
                            },
                        )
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
                    RecapPageContent(page = targetPage, data = data)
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
                IconButton(onClick = { saveCurrentPage() }) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = stringResource(KMR.strings.recap_save_page),
                        tint = foreground,
                    )
                }
            }
        }
    }
}
