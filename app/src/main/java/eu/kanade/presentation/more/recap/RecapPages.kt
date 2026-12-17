package eu.kanade.presentation.more.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.R
import kotlinx.coroutines.launch
import tachiyomi.domain.history.model.PeriodRecap
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun recapPeriodHeadline(period: RecapPeriod): String {
    val locale = Locale.getDefault()
    return when (period) {
        is RecapPeriod.Month -> stringResource(
            KMR.strings.recap_your_month,
            period.yearMonth.month.getDisplayName(TextStyle.FULL, locale),
        )
        is RecapPeriod.Year -> stringResource(
            KMR.strings.recap_your_year,
            period.year.toString(),
        )
    }
}

/** Fades/slides content in when it first appears; used to stagger story rows. */
@Composable
private fun Modifier.fadeInOnAppear(delayMs: Int = 0): Modifier {
    val alpha = remember { Animatable(0f) }
    val offsetY = remember { Animatable(24f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.coroutineScope {
            launch {
                alpha.animateTo(1f, tween(durationMillis = 350, delayMillis = delayMs))
            }
            launch {
                offsetY.animateTo(0f, tween(durationMillis = 350, delayMillis = delayMs))
            }
        }
    }
    return this.graphicsLayer {
        this.alpha = alpha.value
        translationY = offsetY.value
    }
}

@Composable
private fun PageTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun CoverStrip(data: RecapStoryData, mangaIds: List<Long>, coverWidth: androidx.compose.ui.unit.Dp) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        mangaIds.forEach { mangaId ->
            data.mangaById[mangaId]?.let { manga ->
                MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.width(coverWidth))
            }
        }
    }
}

/** Simple labeled bar chart (values are distinct finished chapters). */
@Composable
private fun BarRow(values: List<Pair<String, Int>>) {
    val max = values.maxOfOrNull { it.second } ?: 0
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom,
    ) {
        values.forEach { (label, value) ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                val fraction = if (max == 0) 0f else value.toFloat() / max
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height((fraction * 72f + 3f).dp)
                        .clip(
                            androidx.compose.foundation.shape.RoundedCornerShape(
                                topStart = 6.dp,
                                topEnd = 6.dp,
                            ),
                        )
                        .background(MaterialTheme.colorScheme.primary),
                )
                Spacer(Modifier.height(4.dp))
                Text(text = label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun MangaTitle(manga: Manga?) {
    Text(
        text = manga?.title.orEmpty(),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun RecapOpenerPage(data: RecapStoryData, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_komikku),
            contentDescription = null,
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = recapPeriodHeadline(data.recap.period),
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
        if (data.hasBackfillData) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(KMR.strings.recap_estimated_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun RecapNumbersPage(data: RecapStoryData, modifier: Modifier = Modifier) {
    val recap = data.recap
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SummaryHeadline(recap.period)
        Spacer(Modifier.height(28.dp))
        SummaryStats(recap)
        val previous = data.previous
        if (previous != null && previous.finishedChapters > 0) {
            Spacer(Modifier.height(24.dp))
            val percent = (
                (recap.finishedChapters - previous.finishedChapters) * 100.0 /
                    previous.finishedChapters
                ).roundToInt()
            val signed = if (percent >= 0) "+$percent%" else "$percent%"
            Text(
                text = stringResource(
                    if (recap.period is RecapPeriod.Year) {
                        KMR.strings.recap_vs_last_year
                    } else {
                        KMR.strings.recap_vs_last_month
                    },
                    signed,
                ),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
        }
        if (recap.rankedTitles.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            CoverStrip(
                data = data,
                mangaIds = recap.rankedTitles.take(5).map { it.mangaId },
                coverWidth = 58.dp,
            )
        }
    }
}

@Composable
fun RecapMostReadPage(data: RecapStoryData, modifier: Modifier = Modifier) {
    val top = data.recap.rankedTitles.firstOrNull() ?: return
    val manga = data.mangaById[top.mangaId]
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(KMR.strings.recap_most_read).uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(20.dp))
        if (manga != null) {
            MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.width(180.dp))
            Spacer(Modifier.height(20.dp))
            MangaTitle(manga)
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = pluralStringResource(
                KMR.plurals.recap_chapters_count,
                top.finishedChapters,
                top.finishedChapters,
            ),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
fun RecapTopFivePage(data: RecapStoryData, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        PageTitle(stringResource(KMR.strings.recap_top_five))
        Spacer(Modifier.height(28.dp))
        data.recap.rankedTitles.take(5).forEachIndexed { index, ranked ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fadeInOnAppear(delayMs = index * 110),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = (index + 1).toString(),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.width(36.dp),
                )
                val manga = data.mangaById[ranked.mangaId]
                if (manga != null) {
                    MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.width(44.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(66.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    text = ranked.finishedChapters.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun RecapTastePage(data: RecapStoryData, modifier: Modifier = Modifier) {
    val genres = data.recap.genres.take(6)
    val max = genres.firstOrNull()?.count ?: 1
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        PageTitle(stringResource(KMR.strings.recap_taste))
        Spacer(Modifier.height(28.dp))
        genres.forEachIndexed { index, genre ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fadeInOnAppear(delayMs = index * 110),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Fixed cover slot (always reserved) so every row's label and bar
                // start at the same x even when a genre has no representative cover.
                Box(modifier = Modifier.width(46.dp)) {
                    data.genreRepresentatives[genre.name]
                        ?.let { data.mangaById[it] }
                        ?.let { manga ->
                            MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.width(36.dp))
                        }
                }
                Text(
                    text = genre.name.replaceFirstChar { it.titlecase(Locale.getDefault()) },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                // Left-aligned ratio bar: the top genre fills the track, the rest
                // are fractions of it.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (max == 0) 0f else genre.count.toFloat() / max)
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Spacer(Modifier.width(10.dp))
                // Fixed-width count slot so digit count cannot shift the bars.
                Box(modifier = Modifier.width(40.dp)) {
                    Text(
                        text = genre.count.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun RecapCompletedPage(data: RecapStoryData, modifier: Modifier = Modifier) {
    val ids = data.recap.completedMangaIds
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PageTitle(stringResource(KMR.strings.recap_series_finished))
        Spacer(Modifier.height(8.dp))
        Text(
            text = ids.size.toString(),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
        )
        Spacer(Modifier.height(24.dp))
        ids.take(9).chunked(3).forEach { rowIds ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowIds.forEach { mangaId ->
                    data.mangaById[mangaId]?.let { manga ->
                        MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.width(92.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * Short numeric stat as its own tile: value on top, label underneath.
 *
 * Replaces the old label-left/value-right row, where the muted label read as
 * tiny next to an oversized bold value (especially for single-digit values),
 * and where a long value squeezed the label into whatever width was left.
 * Centering label under value gives both the full tile width to wrap in.
 */
@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier, hero: Boolean = false) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = if (hero) 20.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = value,
            style = if (hero) {
                MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            },
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Full-width highlight for a descriptive stat (e.g. Night owl, whose value is
 * a sentence: "%1$d%% of sessions after 10pm").
 *
 * The label becomes an eyebrow above the sentence at a comfortable reading
 * size, instead of competing with it side-by-side in a narrow row.
 */
@Composable
private fun StatHighlight(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Shared headline for the summary slides (second slide and final card):
 * "RECAP" eyebrow over the period headline, at the same size on both, so
 * they read as a matched pair bookending the story.
 */
@Composable
private fun SummaryHeadline(period: RecapPeriod) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(KMR.strings.recap).uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = recapPeriodHeadline(period),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Shared 2x2 hero-tile grid for the summary slides: Chapters / Hours over
 * Titles / Active days, with the same count-up on the second slide and the
 * final card. Previously the second slide used this grid as bare BigStats
 * while the final card showed a different 1x3 row.
 */
@Composable
private fun SummaryStats(recap: PeriodRecap) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 900))
    }
    val chapters = (recap.finishedChapters * progress.value).roundToInt()
    val hours = String.format(
        Locale.getDefault(),
        "%.1f",
        recap.totalMilliseconds / 3_600_000.0 * progress.value,
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatTile(
                label = stringResource(KMR.strings.recap_chapters),
                value = chapters.toString(),
                hero = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 0),
            )
            StatTile(
                label = stringResource(KMR.strings.recap_hours_read),
                value = hours,
                hero = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 110),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatTile(
                label = stringResource(KMR.strings.recap_titles),
                value = recap.distinctTitles.toString(),
                hero = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 220),
            )
            StatTile(
                label = stringResource(KMR.strings.recap_active_days),
                value = recap.activeDays.toString(),
                hero = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 330),
            )
        }
    }
}

@Composable
fun RecapRhythmPage(data: RecapStoryData, modifier: Modifier = Modifier) {
    val recap = data.recap
    val locale = Locale.getDefault()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        PageTitle(stringResource(KMR.strings.recap_rhythm))
        Spacer(Modifier.height(28.dp))
        Text(
            text = stringResource(KMR.strings.recap_daily_activity),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(8.dp))
        BarRow(
            recap.chaptersByWeekday.entries.sortedBy { it.key.value }.map { (day, count) ->
                day.getDisplayName(TextStyle.NARROW, locale) to count
            },
        )
        Spacer(Modifier.height(28.dp))
        // All three rhythm stats are short numbers, so they sit side-by-side
        // as equal tiles under the weekday chart.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatTile(
                label = stringResource(KMR.strings.recap_longest_streak),
                value = pluralStringResource(
                    KMR.plurals.recap_days,
                    recap.longestStreakDays,
                    recap.longestStreakDays,
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 0),
            )
            StatTile(
                label = stringResource(KMR.strings.recap_active_days),
                value = recap.activeDays.toString(),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 110),
            )
            StatTile(
                label = stringResource(KMR.strings.recap_new_titles),
                value = recap.startedTitles.toString(),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 220),
            )
        }
    }
}

@Composable
fun RecapHabitsPage(data: RecapStoryData, modifier: Modifier = Modifier) {
    val recap = data.recap
    val locale = Locale.getDefault()
    val busiestMonth = recap.finishedByMonth.maxByOrNull { it.value }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        PageTitle(stringResource(KMR.strings.recap_habits))
        Spacer(Modifier.height(28.dp))
        val year = (recap.period as? RecapPeriod.Year)?.year ?: busiestMonth?.key?.year ?: 0
        Text(
            text = stringResource(KMR.strings.recap_chapters_per_month),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(8.dp))
        BarRow(
            (1..12).map { month ->
                java.time.YearMonth.of(year, month).month.getDisplayName(TextStyle.NARROW, locale) to
                    (recap.finishedByMonth[java.time.YearMonth.of(year, month)] ?: 0)
            },
        )
        Spacer(Modifier.height(28.dp))
        // Numeric habits pair up as equal tiles; Night owl below is a
        // sentence, not a number, so it gets a full-width highlight tile
        // instead of being squeezed into a third row.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatTile(
                label = stringResource(KMR.strings.recap_longest_streak),
                value = pluralStringResource(
                    KMR.plurals.recap_days,
                    recap.longestStreakDays,
                    recap.longestStreakDays,
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 0),
            )
            StatTile(
                label = stringResource(KMR.strings.recap_new_titles),
                value = recap.startedTitles.toString(),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .fadeInOnAppear(delayMs = 110),
            )
        }
        Spacer(Modifier.height(12.dp))
        StatHighlight(
            label = stringResource(KMR.strings.recap_night_owl),
            value = stringResource(
                KMR.strings.recap_night_owl_subtitle,
                (recap.nightOwlShare * 100).roundToInt(),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .fadeInOnAppear(delayMs = 220),
        )
    }
}

@Composable
fun RecapKeptUpPage(data: RecapStoryData, modifier: Modifier = Modifier) {
    val recap = data.recap
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = recap.keptUpTitles.toString(),
            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
        )
        Spacer(Modifier.height(8.dp))
        PageTitle(stringResource(KMR.strings.recap_kept_up))
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(KMR.strings.recap_kept_up_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            recap.keptUpMangaIds.take(4).forEach { mangaId ->
                data.mangaById[mangaId]?.let { manga ->
                    MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.width(72.dp))
                }
            }
        }
    }
}

@Composable
fun RecapCardPage(data: RecapStoryData, modifier: Modifier = Modifier) {
    val recap = data.recap
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SummaryHeadline(recap.period)
        Spacer(Modifier.height(28.dp))
        SummaryStats(recap)
        if (recap.rankedTitles.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            CoverStrip(
                data = data,
                mangaIds = recap.rankedTitles.take(5).map { it.mangaId },
                coverWidth = 58.dp,
            )
        }
        recap.rankedTitles.firstOrNull()?.let { top ->
            data.mangaById[top.mangaId]?.let { manga ->
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(KMR.strings.recap_most_read).uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(6.dp))
                MangaTitle(manga)
            }
        }
        // Same Night owl highlight as the bottom of Your habits, repeated as
        // the closing trait on the final card (works for monthly too: the
        // share is calculated per period).
        Spacer(Modifier.height(16.dp))
        StatHighlight(
            label = stringResource(KMR.strings.recap_night_owl),
            value = stringResource(
                KMR.strings.recap_night_owl_subtitle,
                (recap.nightOwlShare * 100).roundToInt(),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .fadeInOnAppear(delayMs = 220),
        )
        if (data.hasBackfillData) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(KMR.strings.recap_estimated_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun RecapPageContent(
    page: RecapStoryPage,
    data: RecapStoryData,
    modifier: Modifier = Modifier,
) {
    when (page) {
        RecapStoryPage.OPENER -> RecapOpenerPage(data, modifier)
        RecapStoryPage.NUMBERS -> RecapNumbersPage(data, modifier)
        RecapStoryPage.MOST_READ -> RecapMostReadPage(data, modifier)
        RecapStoryPage.TOP_FIVE -> RecapTopFivePage(data, modifier)
        RecapStoryPage.TASTE -> RecapTastePage(data, modifier)
        RecapStoryPage.COMPLETED -> RecapCompletedPage(data, modifier)
        RecapStoryPage.RHYTHM -> RecapRhythmPage(data, modifier)
        RecapStoryPage.HABITS -> RecapHabitsPage(data, modifier)
        RecapStoryPage.KEPT_UP -> RecapKeptUpPage(data, modifier)
        RecapStoryPage.CARD -> RecapCardPage(data, modifier)
    }
}
