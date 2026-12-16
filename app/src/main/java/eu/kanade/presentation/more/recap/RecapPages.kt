package eu.kanade.presentation.more.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import eu.kanade.tachiyomi.R
import kotlinx.coroutines.launch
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

private fun formatHours(milliseconds: Long): String {
    return String.format(Locale.getDefault(), "%.1f", milliseconds / 3_600_000.0)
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
private fun BigStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun CoverStrip(data: RecapStoryData, mangaIds: List<Long>, coverWidth: androidx.compose.ui.unit.Dp) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        mangaIds.forEach { mangaId ->
            data.mangaById[mangaId]?.let { manga ->
                RecapCover(manga = manga, trackerCoverUrl = data.trackerCoverUrls[manga.id], modifier = Modifier.width(coverWidth))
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
private fun RecapCoverPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.cover_error_vector),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(32.dp),
        )
    }
}

/**
 * Cover for a recap title: the entry's own cover first (cached/library path in
 * the fetcher), falling back to a tracker cover URL when that fails to load
 * (e.g. a dead source mirror for a non-library entry).
 */
@Composable
private fun RecapCover(
    manga: Manga,
    trackerCoverUrl: String?,
    modifier: Modifier = Modifier,
) {
    SubcomposeAsyncImage(
        model = manga.asMangaCover(),
        contentDescription = manga.title,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(MaterialTheme.shapes.extraSmall),
        loading = {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        },
        error = {
            if (!trackerCoverUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = trackerCoverUrl,
                    contentDescription = manga.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = { RecapCoverPlaceholder() },
                    success = { },
                )
            } else {
                RecapCoverPlaceholder()
            }
        },
        success = { },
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
        PageTitle(recapPeriodHeadline(recap.period))
        Spacer(Modifier.height(40.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            val animatedChapters by androidx.compose.animation.core.animateIntAsState(
                targetValue = recap.finishedChapters,
                animationSpec = tween(durationMillis = 900),
                label = "recapChapters",
            )
            val animatedHours by androidx.compose.animation.core.animateFloatAsState(
                targetValue = recap.totalMilliseconds / 3_600_000f,
                animationSpec = tween(durationMillis = 900),
                label = "recapHours",
            )
            BigStat(animatedChapters.toString(), stringResource(KMR.strings.recap_chapters))
            BigStat(
                String.format(Locale.getDefault(), "%.1f", animatedHours),
                stringResource(KMR.strings.recap_hours_read),
            )
        }
        Spacer(Modifier.height(32.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BigStat(recap.distinctTitles.toString(), stringResource(KMR.strings.recap_titles))
            BigStat(recap.activeDays.toString(), stringResource(KMR.strings.recap_active_days))
        }
        val previous = data.previous
        if (previous != null && previous.finishedChapters > 0) {
            Spacer(Modifier.height(32.dp))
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
            Spacer(Modifier.height(28.dp))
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
            RecapCover(manga = manga, trackerCoverUrl = data.trackerCoverUrls[manga.id], modifier = Modifier.width(180.dp))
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
                    RecapCover(manga = manga, trackerCoverUrl = data.trackerCoverUrls[manga.id], modifier = Modifier.width(44.dp))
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
                data.genreRepresentatives[genre.name]
                    ?.let { data.mangaById[it] }
                    ?.let { manga ->
                        RecapCover(manga = manga, trackerCoverUrl = data.trackerCoverUrls[manga.id], modifier = Modifier.width(36.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                Text(
                    text = genre.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(110.dp)
                        .height(10.dp)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .width((110 * genre.count.toFloat() / max).dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = genre.count.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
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
                        RecapCover(manga = manga, trackerCoverUrl = data.trackerCoverUrls[manga.id], modifier = Modifier.width(92.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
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
        BarRow(
            recap.chaptersByWeekday.entries.sortedBy { it.key.value }.map { (day, count) ->
                day.getDisplayName(TextStyle.NARROW, locale) to count
            },
        )
        Spacer(Modifier.height(28.dp))
        StatRow(
            label = stringResource(KMR.strings.recap_longest_streak),
            value = pluralStringResource(
                KMR.plurals.recap_days,
                recap.longestStreakDays,
                recap.longestStreakDays,
            ),
        )
        Spacer(Modifier.height(20.dp))
        StatRow(
            label = stringResource(KMR.strings.recap_active_days),
            value = recap.activeDays.toString(),
        )
        Spacer(Modifier.height(20.dp))
        StatRow(
            label = stringResource(KMR.strings.recap_new_titles),
            value = recap.startedTitles.toString(),
        )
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
        BarRow(
            (1..12).map { month ->
                java.time.YearMonth.of(year, month).month.getDisplayName(TextStyle.NARROW, locale) to
                    (recap.finishedByMonth[java.time.YearMonth.of(year, month)] ?: 0)
            },
        )
        Spacer(Modifier.height(28.dp))
        StatRow(
            label = stringResource(KMR.strings.recap_longest_streak),
            value = pluralStringResource(
                KMR.plurals.recap_days,
                recap.longestStreakDays,
                recap.longestStreakDays,
            ),
        )
        Spacer(Modifier.height(20.dp))
        StatRow(
            label = stringResource(KMR.strings.recap_new_titles),
            value = recap.startedTitles.toString(),
        )
        Spacer(Modifier.height(20.dp))
        StatRow(
            label = stringResource(KMR.strings.recap_night_owl),
            value = stringResource(
                KMR.strings.recap_night_owl_subtitle,
                (recap.nightOwlShare * 100).roundToInt(),
            ),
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
                    RecapCover(manga = manga, trackerCoverUrl = data.trackerCoverUrls[manga.id], modifier = Modifier.width(72.dp))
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
        Text(
            text = stringResource(KMR.strings.recap).uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = recapPeriodHeadline(recap.period),
            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(36.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BigStat(recap.finishedChapters.toString(), stringResource(KMR.strings.recap_chapters))
            BigStat(formatHours(recap.totalMilliseconds), stringResource(KMR.strings.recap_hours_read))
            BigStat(recap.distinctTitles.toString(), stringResource(KMR.strings.recap_titles))
        }
        if (recap.rankedTitles.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            CoverStrip(
                data = data,
                mangaIds = recap.rankedTitles.take(3).map { it.mangaId },
                coverWidth = 64.dp,
            )
        }
        recap.rankedTitles.firstOrNull()?.let { top ->
            data.mangaById[top.mangaId]?.let { manga ->
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(KMR.strings.recap_most_read).uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(6.dp))
                MangaTitle(manga)
            }
        }
        if (data.hasBackfillData) {
            Spacer(Modifier.height(24.dp))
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
