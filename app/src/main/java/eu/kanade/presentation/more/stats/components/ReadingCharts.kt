package eu.kanade.presentation.more.stats.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import tachiyomi.domain.history.model.DayBucket
import tachiyomi.domain.history.model.MonthBucket
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.SectionCard
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun LazyItemScope.MonthlyBarChartCard(buckets: List<MonthBucket>) {
    if (buckets.isEmpty()) return
    val primary = MaterialTheme.colorScheme.primary
    val baseline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    val density = LocalDensity.current
    val max = buckets.maxOfOrNull { it.finishedChapters } ?: 0
    val min = buckets.minOfOrNull { it.finishedChapters } ?: 0
    var selected by remember { mutableStateOf<MonthBucket?>(null) }
    SectionCard(KMR.strings.recap_reading_activity) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Text(
                text = stringResource(KMR.strings.recap_chapters_per_month),
                style = MaterialTheme.typography.titleSmall,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .height(110.dp),
            ) {
                Column(
                    modifier = Modifier.height(110.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = max.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    Text(
                        text = min.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                }
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(110.dp)
                        .padding(start = 6.dp)
                        .pointerInput(buckets) {
                            detectTapGestures { offset ->
                                val slotWidth = size.width / buckets.size
                                val index = (offset.x / slotWidth).toInt().coerceIn(0, buckets.lastIndex)
                                selected = buckets[index]
                            }
                        },
                ) {
                    val slotWidth = size.width / buckets.size
                    val barWidth = slotWidth * 0.55f
                    val corner = with(density) { 6.dp.toPx() }
                    buckets.forEachIndexed { index, bucket ->
                        val fraction = when {
                            bucket.finishedChapters == 0 -> 0f
                            max == min -> 1f
                            else -> 0.12f + 0.88f * ((bucket.finishedChapters - min).toFloat() / (max - min))
                        }
                        val barHeight = if (bucket.finishedChapters == 0) {
                            with(density) { 3.dp.toPx() }
                        } else {
                            size.height * fraction
                        }
                        drawRoundRect(
                            color = if (bucket.finishedChapters == 0) baseline else primary,
                            topLeft = Offset(
                                x = index * slotWidth + (slotWidth - barWidth) / 2,
                                y = size.height - barHeight,
                            ),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(corner, corner),
                        )
                    }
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
    selected?.let { bucket ->
        MonthDetailDialog(
            bucket = bucket,
            onDismiss = { selected = null },
        )
    }
}

// KMK -->
@Composable
private fun MonthDetailDialog(
    bucket: MonthBucket,
    onDismiss: () -> Unit,
) {
    val locale = Locale.getDefault()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = bucket.yearMonth.atDay(1).format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(KMR.strings.recap_month_finished_chapters, bucket.finishedChapters),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (bucket.topTitles.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(KMR.strings.recap_top_titles),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(6.dp))
                    bucket.topTitles.take(10).forEach { ranked ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = ranked.title ?: stringResource(KMR.strings.recap_unknown_title),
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
    )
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
