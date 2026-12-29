package eu.kanade.presentation.more.stats.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import tachiyomi.domain.history.model.DayBucket
import tachiyomi.domain.history.model.MonthBucket
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.SectionCard
import tachiyomi.presentation.core.i18n.stringResource
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

@Composable
fun LazyItemScope.MonthlyBarChartCard(
    buckets: List<MonthBucket>,
    mangaById: Map<Long, Manga> = emptyMap(),
    onMangaClick: (Long) -> Unit = {},
    selectedMonth: YearMonth? = null,
    onMonthSelected: (YearMonth?) -> Unit = {},
) {
    if (buckets.isEmpty()) return
    val primary = MaterialTheme.colorScheme.primary
    val baseline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    val density = LocalDensity.current
    val max = buckets.maxOfOrNull { it.finishedChapters } ?: 0
    val axisMax = niceAxisMax(max)
    // KMK -->
    // Resolve the selected bucket in the same composition so the expand animation
    // starts from the full width (vertical reveal, not diagonal). Keep the last
    // bucket only for the exit animation after the selection is cleared.
    val selectedBucket = buckets.find { it.yearMonth == selectedMonth }
    var lastBucket by remember { mutableStateOf<MonthBucket?>(null) }
    LaunchedEffect(selectedBucket) {
        selectedBucket?.let { lastBucket = it }
    }
    val displayed = selectedBucket ?: lastBucket
    // KMK <--
    val barAlphas = buckets.map { bucket ->
        val isSelected = selectedMonth == bucket.yearMonth
        animateFloatAsState(
            targetValue = if (selectedMonth != null && !isSelected) 0.3f else 1f,
            animationSpec = tween(durationMillis = 220),
            label = "monthlyBarAlpha",
        )
    }
    SectionCard(KMR.strings.recap_reading_activity) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Text(
                text = stringResource(KMR.strings.recap_chapters_per_month),
                style = MaterialTheme.typography.titleSmall,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Column(
                    modifier = Modifier.height(110.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = axisMax.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .pointerInput(buckets, selectedMonth) {
                                detectTapGestures { offset ->
                                    val slotWidth = size.width / buckets.size
                                    val index = (offset.x / slotWidth).toInt().coerceIn(0, buckets.lastIndex)
                                    val tapped = buckets[index]
                                    if (tapped.yearMonth == selectedMonth) {
                                        onMonthSelected(null)
                                    } else {
                                        onMonthSelected(tapped.yearMonth)
                                    }
                                }
                            },
                    ) {
                        val slotWidth = size.width / buckets.size
                        val barWidth = slotWidth * 0.55f
                        val corner = with(density) { 6.dp.toPx() }
                        buckets.forEachIndexed { index, bucket ->
                            val fraction = if (axisMax == 0) 0f else bucket.finishedChapters.toFloat() / axisMax
                            val barHeight = if (bucket.finishedChapters == 0) {
                                with(density) { 3.dp.toPx() }
                            } else {
                                size.height * fraction
                            }
                            val baseColor = if (bucket.finishedChapters == 0) baseline else primary
                            drawRoundRect(
                                color = baseColor.copy(alpha = baseColor.alpha * barAlphas[index].value),
                                topLeft = Offset(
                                    x = index * slotWidth + (slotWidth - barWidth) / 2,
                                    y = size.height - barHeight,
                                ),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(corner, corner),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        val locale = Locale.getDefault()
                        buckets.forEach { bucket ->
                            Text(
                                text = bucket.yearMonth.month.getDisplayName(TextStyle.NARROW, locale),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            // KMK -->
            AnimatedVisibility(
                visible = selectedMonth != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                displayed?.let { bucket ->
                    Column {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                        MonthDetails(
                            bucket = bucket,
                            mangaById = mangaById,
                            onMangaClick = onMangaClick,
                        )
                    }
                }
            }
            // KMK <--
        }
    }
}

// KMK -->
/** Rounds [max] up to a readable axis top: 1, 2, 3, 4, 5, 6, 8 or 10 times a power of ten. */
internal fun niceAxisMax(max: Int): Int {
    if (max <= 0) return 0
    val magnitude = 10.0.pow(floor(log10(max.toDouble()))).toInt()
    val fraction = ceil(max.toDouble() / magnitude).toInt()
    val rounded = when {
        fraction <= 1 -> 1
        fraction <= 2 -> 2
        fraction <= 3 -> 3
        fraction <= 4 -> 4
        fraction <= 5 -> 5
        fraction <= 6 -> 6
        fraction <= 8 -> 8
        else -> 10
    }
    return rounded * magnitude
}

@Composable
private fun MonthDetails(
    bucket: MonthBucket,
    mangaById: Map<Long, Manga>,
    onMangaClick: (Long) -> Unit,
) {
    val locale = Locale.getDefault()
    Column {
        Text(
            text = bucket.yearMonth.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(KMR.strings.recap_month_finished_chapters, bucket.finishedChapters),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        if (bucket.topTitles.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(KMR.strings.recap_top_titles),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            )
            Spacer(Modifier.height(6.dp))
            bucket.topTitles.take(5).forEach { ranked ->
                val manga = mangaById[ranked.mangaId]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onMangaClick(ranked.mangaId) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (manga != null) {
                        MangaCover.Book(
                            data = manga.asMangaCover(),
                            modifier = Modifier.width(32.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = manga?.title ?: ranked.title ?: stringResource(KMR.strings.recap_unknown_title),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = ranked.finishedChapters.toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}
// KMK <--

@Composable
fun LazyItemScope.ActivityHeatmapCard(days: List<DayBucket>) {
    if (days.isEmpty()) return
    val primary = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    SectionCard(KMR.strings.recap_daily_activity) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Canvas(modifier = Modifier.fillMaxWidth().height(112.dp)) {
                val leadBlanks = days.first().date.dayOfWeek.value - 1
                val columns = ((leadBlanks + days.size) + 6) / 7
                val gap = 3.dp.toPx()
                val cell = minOf(size.width / columns, size.height / 7) - gap
                if (cell <= 0) return@Canvas
                days.forEachIndexed { index, day ->
                    val cellIndex = index + leadBlanks
                    val column = cellIndex / 7
                    val row = cellIndex % 7
                    val count = day.finishedChapters
                    val color: Color = when {
                        count <= 0 -> empty
                        count == 1 -> primary.copy(alpha = 0.35f)
                        count <= 3 -> primary.copy(alpha = 0.55f)
                        count <= 6 -> primary.copy(alpha = 0.75f)
                        else -> primary
                    }
                    val stepX = (size.width / columns)
                    val stepY = (size.height / 7)
                    val corner = cell * 0.3f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(
                            x = column * stepX + (stepX - cell) / 2,
                            y = row * stepY + (stepY - cell) / 2,
                        ),
                        size = Size(cell, cell),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
            }
        }
    }
}
