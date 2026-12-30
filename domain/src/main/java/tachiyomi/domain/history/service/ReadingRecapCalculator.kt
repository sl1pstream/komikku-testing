package tachiyomi.domain.history.service

import tachiyomi.domain.history.model.DayBucket
import tachiyomi.domain.history.model.HistoryEvent
import tachiyomi.domain.history.model.HistoryEventKind
import tachiyomi.domain.history.model.MonthBucket
import tachiyomi.domain.history.model.NamedCount
import tachiyomi.domain.history.model.PeriodRecap
import tachiyomi.domain.history.model.RankedManga
import tachiyomi.domain.history.model.RecapMangaInfo
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.domain.history.model.StatsRecapData
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Pure calculation of recaps and chart series from recorded reading sessions.
 *
 * Counting rules, shared by Statistics charts and the Recap story:
 * only [HistoryEventKind.READ] and [HistoryEventKind.BACKFILL] sessions count;
 * chapters are counted *distinctly per title*: the same series tracked as several
 * library entries (different sources) forms one title group, and within a group a
 * chapter number finished twice — re-read, or read via a duplicate entry/row —
 * counts once. Time (milliseconds, the reader's native unit) comes from every
 * counted session, finished or not, re-reads included.
 *
 * Events are decorated once per calculation (title group, distinct-chapter key and
 * local date precomputed per event) so large histories stay fast.
 */
object ReadingRecapCalculator {

    /** A chapter finished within this long after upload counts as "kept up with". */
    const val KEPT_UP_WINDOW_MS = 14L * 24 * 60 * 60 * 1000

    private val PARENS_REGEX = Regex("\\([^)]*\\)")
    private val BRACKETS_REGEX = Regex("\\[[^]]*]")
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
    private val WHITESPACE_REGEX = Regex("\\s+")

    private val titleSuffixWords = setOf(
        "manhwa", "manhua", "manga", "webtoon", "official", "digital", "color", "colour", "colored", "coloured",
    )

    /**
     * Format/medium/language descriptors sources append to genre lists. They say
     * nothing about taste, so they never enter the taste profile.
     */
    private val excludedGenreNames = setOf(
        "manhwa",
        "manhua",
        "manga",
        "webtoon",
        "webcomic",
        "comic",
        "comics",
        "graphic novel",
        "light novel",
        "novel",
        "doujinshi",
        "4-koma",
        "four koma",
        "raw",
        "english",
        "color",
        "colour",
        "colored",
        "coloured",
        "full color",
        "full colour",
    )

    private data class DecoratedEvent(
        val event: HistoryEvent,
        val groupKey: String,
        val chapterKey: String,
        val date: LocalDate,
    )

    private fun counting(events: List<HistoryEvent>): List<HistoryEvent> = events.filter {
        it.kind == HistoryEventKind.READ || it.kind == HistoryEventKind.BACKFILL
    }

    /**
     * Groups duplicate library entries of the same series (usually one per source)
     * under one normalized title so they count as a single title. Parenthesized
     * qualifiers ("(Official)") and punctuation are ignored; titles that normalize
     * to nothing (e.g. non-Latin scripts) stay per-entry.
     */
    private fun titleGroupKey(title: String): String {
        val words = title.lowercase(Locale.ROOT)
            .replace(PARENS_REGEX, " ")
            .replace(BRACKETS_REGEX, " ")
            .replace(NON_ALNUM_REGEX, " ")
            .trim()
            .split(WHITESPACE_REGEX)
            .filter { it.isNotEmpty() }
        // Drop trailing format/source words ("... Manhwa", "... Official") repeatedly
        // so entries of the same series from different sources still group together.
        var end = words.size
        while (end > 1 && words[end - 1] in titleSuffixWords) end--
        return words.take(end).joinToString(" ")
    }

    private fun groupKeyOf(mangaId: Long, mangaInfos: Map<Long, RecapMangaInfo>): String {
        val normalized = mangaInfos[mangaId]?.title?.let { titleGroupKey(it) }
        return if (!normalized.isNullOrEmpty()) "g:$normalized" else "id:$mangaId"
    }

    /**
     * Identity of a finished chapter for distinct counting: title group + chapter
     * number when recognized (rounded to 2 decimals so Float-sourced and
     * Double-sourced readings of the same number match), else the concrete row.
     */
    private fun distinctChapterKey(event: HistoryEvent, groupKey: String): String =
        if (event.chapterNumber > 0.0) {
            val number = String.format(Locale.US, "%.2f", event.chapterNumber)
            "n:$groupKey:$number"
        } else {
            "c:${event.chapterId}"
        }

    private fun groupMapFor(mangaInfos: Map<Long, RecapMangaInfo>): Map<Long, String> =
        mangaInfos.keys.associateWith { groupKeyOf(it, mangaInfos) }

    private fun decorate(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        zone: ZoneId,
        groupByManga: Map<Long, String>,
    ): List<DecoratedEvent> {
        fun groupFor(mangaId: Long): String =
            groupByManga[mangaId] ?: groupKeyOf(mangaId, mangaInfos)

        return counting(events).map { event ->
            val group = groupFor(event.mangaId)
            DecoratedEvent(
                event = event,
                groupKey = group,
                chapterKey = distinctChapterKey(event, group),
                date = Instant.ofEpochMilli(event.readAt).atZone(zone).toLocalDate(),
            )
        }
    }

    private fun List<DecoratedEvent>.distinctChapterCount(): Int =
        map { it.chapterKey }.distinct().size

    /**
     * The entry that best represents a title group for display: a library entry
     * first (its cover is cached on-device and loads even when the source's
     * network path is dead, e.g. a rotated mirror), then most distinct chapters
     * finished in period, then a known cover, then latest activity. The pool is
     * every known entry of the group, including ones with no in-period events.
     */
    private fun representativeMangaId(
        groupKey: String,
        groupEvents: List<DecoratedEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        groupByManga: Map<Long, String>,
        filter: (Long) -> Boolean = { true },
    ): Long {
        val byEntry = groupEvents.groupBy { it.event.mangaId }
        var pool = mangaInfos.keys.filter { groupByManga[it] == groupKey && filter(it) }
        if (pool.isEmpty()) {
            pool = byEntry.keys.filter { filter(it) }
        }
        if (pool.isEmpty()) {
            pool = byEntry.keys.toList()
        }
        return pool
            .sortedWith(
                compareByDescending<Long> { mangaInfos[it]?.isLibrary == true }
                    .thenByDescending { mangaId ->
                        byEntry[mangaId]?.distinctChapterCount() ?: 0
                    }
                    .thenByDescending { mangaInfos[it]?.hasCover == true }
                    .thenByDescending { mangaId ->
                        byEntry[mangaId]?.maxOfOrNull { it.event.readAt } ?: Long.MIN_VALUE
                    }
                    .thenBy { it },
            )
            .first()
    }

    fun calculate(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        period: RecapPeriod,
        zone: ZoneId,
    ): PeriodRecap {
        val groupByManga = groupMapFor(mangaInfos)
        return calculateFromDecorated(decorate(events, mangaInfos, zone, groupByManga), mangaInfos, groupByManga, period, zone)
    }

    /** [calculate] for several periods over a single decoration of the events. */
    fun calculatePeriods(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        zone: ZoneId,
        periods: List<RecapPeriod>,
    ): List<PeriodRecap> {
        val groupByManga = groupMapFor(mangaInfos)
        val all = decorate(events, mangaInfos, zone, groupByManga)
        return periods.map { calculateFromDecorated(all, mangaInfos, groupByManga, it, zone) }
    }

    /**
     * Past months (strictly before [before], newest first) with counted reading
     * activity, for the "Previous recaps" list.
     */
    fun activePastMonths(
        events: List<HistoryEvent>,
        zone: ZoneId,
        before: YearMonth,
    ): List<YearMonth> = counting(events)
        .filter { it.finished || it.milliseconds > 0L }
        .map { YearMonth.from(Instant.ofEpochMilli(it.readAt).atZone(zone)) }
        .filter { it < before }
        .distinct()
        .sortedDescending()

    /** Month + year recaps and both chart series over a single decoration. */
    fun calculateStats(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        zone: ZoneId,
        today: LocalDate,
    ): StatsRecapData {
        val groupByManga = groupMapFor(mangaInfos)
        val all = decorate(events, mangaInfos, zone, groupByManga)
        val monthPeriod = RecapPeriod.Month(YearMonth.from(today))
        val yearPeriod = RecapPeriod.Year(today.year)
        return StatsRecapData(
            monthRecap = calculateFromDecorated(all, mangaInfos, groupByManga, monthPeriod, zone),
            yearRecap = calculateFromDecorated(all, mangaInfos, groupByManga, yearPeriod, zone),
            monthlySeries = monthlySeriesFromDecorated(all, mangaInfos, groupByManga, YearMonth.from(today), count = 12),
            dailySeries = dailySeriesFromDecorated(all, today, days = 119),
        )
    }

    private fun calculateFromDecorated(
        all: List<DecoratedEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        groupByManga: Map<Long, String>,
        period: RecapPeriod,
        zone: ZoneId,
    ): PeriodRecap {
        val (start, end) = period.range(zone)
        val startMs = start.toEpochMilli()
        val endMs = end.toEpochMilli()
        val inPeriod = all.filter { it.event.readAt in startMs until endMs }
        val finished = inPeriod.filter { it.event.finished }

        val millisByGroup = inPeriod.groupingBy { it.groupKey }.fold(0L) { acc, e -> acc + e.event.milliseconds }

        val ranked = rankedTitles(finished, millisByGroup, mangaInfos, groupByManga)

        val firstEventByGroup = all.groupingBy { it.groupKey }.fold(Long.MAX_VALUE) { acc, e ->
            minOf(acc, e.event.readAt)
        }
        val startedTitles = inPeriod
            .map { it.groupKey }
            .distinct()
            .count { group ->
                val first = firstEventByGroup[group]
                first != null && first in startMs until endMs
            }

        val completed = finished.groupBy { it.groupKey }.entries
            .filter { (_, groupEvents) ->
                // Any entry of the group that is complete and caught up.
                groupEvents.map { it.event.mangaId }.distinct()
                    .any { mangaInfos[it]?.completedAndCaughtUp == true }
            }
            .map { (group, groupEvents) ->
                representativeMangaId(group, groupEvents, mangaInfos, groupByManga) { mangaId ->
                    mangaInfos[mangaId]?.completedAndCaughtUp == true
                }
            }
            .sorted()

        // Genres count distinct chapters too, so a re-read does not inflate taste.
        val genreCounts = mutableMapOf<String, Int>()
        val seenGenreChapters = mutableSetOf<Pair<String, String>>()
        finished.forEach { decorated ->
            val info = mangaInfos[decorated.event.mangaId] ?: return@forEach
            info.genres
                .flatMap { it.split(",") }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { rawGenre ->
                    if (rawGenre.lowercase(Locale.ROOT) in excludedGenreNames) return@forEach
                    // Sources disagree on casing ("action" vs "Action"); normalize
                    // the first letter so variants merge into one genre.
                    val genre = rawGenre.replaceFirstChar { it.titlecase(Locale.ROOT) }
                    if (seenGenreChapters.add(genre to decorated.chapterKey)) {
                        genreCounts[genre] = (genreCounts[genre] ?: 0) + 1
                    }
                }
        }
        val genres = genreCounts.entries
            .map { NamedCount(it.key, it.value) }
            .sortedWith(compareByDescending<NamedCount> { it.count }.thenBy { it.name })

        val chaptersByDay = finished.groupBy { it.date }
            .mapValues { (_, dayEvents) -> dayEvents.distinctChapterCount() }
        val millisecondsByDay = inPeriod.groupingBy { it.date }
            .fold(0L) { acc, e -> acc + e.event.milliseconds }
        val activeDates = inPeriod.map { it.date }.distinct().sorted()

        val chaptersByWeekday = DayOfWeek.entries.associateWith { day ->
            finished.filter { it.date.dayOfWeek == day }.distinctChapterCount()
        }
        val busiestWeekday = chaptersByWeekday.maxByOrNull { it.value }
            ?.takeIf { it.value > 0 }
            ?.key

        val busiestDayEntry = chaptersByDay.entries
            .sortedWith(compareByDescending<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
            .firstOrNull()

        val keptUpGroups = finished
            .filter { decorated ->
                val event = decorated.event
                event.chapterUploadAt > 0 &&
                    event.readAt - event.chapterUploadAt in 0..KEPT_UP_WINDOW_MS
            }
            .groupBy { it.groupKey }
        val keptUpMangaIds = keptUpGroups.entries
            .map { (group, groupEvents) ->
                val keptUpIds = groupEvents.map { it.event.mangaId }.toSet()
                representativeMangaId(group, groupEvents, mangaInfos, groupByManga) { it in keptUpIds }
            }
            .sorted()

        val nightSessions = inPeriod.count { decorated ->
            val hour = Instant.ofEpochMilli(decorated.event.readAt).atZone(zone).hour
            hour >= 22 || hour < 5
        }

        val distinctFinished = finished.distinctChapterCount()

        return PeriodRecap(
            period = period,
            finishedChapters = distinctFinished,
            distinctChapters = distinctFinished,
            totalMilliseconds = inPeriod.sumOf { it.event.milliseconds },
            activeDays = activeDates.size,
            distinctTitles = inPeriod.map { it.groupKey }.distinct().size,
            startedTitles = startedTitles,
            completedMangaIds = completed,
            rankedTitles = ranked,
            genres = genres,
            busiestWeekday = busiestWeekday,
            chaptersByWeekday = chaptersByWeekday,
            longestStreakDays = longestStreak(activeDates),
            busiestDay = busiestDayEntry?.key,
            busiestDayChapters = busiestDayEntry?.value ?: 0,
            nightOwlShare = if (inPeriod.isEmpty()) 0.0 else nightSessions.toDouble() / inPeriod.size,
            keptUpTitles = keptUpMangaIds.size,
            keptUpMangaIds = keptUpMangaIds,
            chaptersByDay = chaptersByDay,
            millisecondsByDay = millisecondsByDay,
            finishedByMonth = finished.groupBy { YearMonth.from(it.date) }
                .mapValues { (_, monthEvents) -> monthEvents.distinctChapterCount() },
            millisecondsByMonth = inPeriod.groupingBy { YearMonth.from(it.date) }
                .fold(0L) { acc, e -> acc + e.event.milliseconds },
        )
    }

    /** Ranks title groups by distinct finished chapters, then reading time, in [finished]. */
    private fun rankedTitles(
        finished: List<DecoratedEvent>,
        millisByGroup: Map<String, Long>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        groupByManga: Map<Long, String>,
    ): List<RankedManga> = finished.groupBy { it.groupKey }.entries
        .map { (group, groupEvents) ->
            val mangaId = representativeMangaId(group, groupEvents, mangaInfos, groupByManga)
            RankedManga(
                mangaId = mangaId,
                finishedChapters = groupEvents.distinctChapterCount(),
                milliseconds = millisByGroup[group] ?: 0L,
                title = mangaInfos[mangaId]?.title,
            )
        }
        .sortedWith(
            compareByDescending<RankedManga> { it.finishedChapters }
                .thenByDescending { it.milliseconds }
                .thenBy { it.mangaId },
        )

    private fun monthlySeriesFromDecorated(
        all: List<DecoratedEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        groupByManga: Map<Long, String>,
        endMonth: YearMonth,
        count: Int,
    ): List<MonthBucket> {
        val months = (0 until count).map { endMonth.minusMonths((count - 1 - it).toLong()) }

        fun monthOf(decorated: DecoratedEvent): YearMonth = YearMonth.from(decorated.date)

        val eventsByMonth = all.groupBy { monthOf(it) }
        return months.map { month ->
            val monthEvents = eventsByMonth[month].orEmpty()
            val monthFinished = monthEvents.filter { it.event.finished }
            val millisByGroup = monthEvents.groupingBy { it.groupKey }
                .fold(0L) { acc, e -> acc + e.event.milliseconds }
            MonthBucket(
                yearMonth = month,
                finishedChapters = monthFinished.distinctChapterCount(),
                milliseconds = monthEvents.sumOf { it.event.milliseconds },
                topTitles = rankedTitles(monthFinished, millisByGroup, mangaInfos, groupByManga),
            )
        }
    }

    private fun dailySeriesFromDecorated(
        all: List<DecoratedEvent>,
        endDate: LocalDate,
        days: Int,
    ): List<DayBucket> {
        val finishedByDay = all.filter { it.event.finished }.groupBy { it.date }
            .mapValues { (_, dayEvents) -> dayEvents.distinctChapterCount() }
        val millisecondsByDay = all.groupingBy { it.date }
            .fold(0L) { acc, e -> acc + e.event.milliseconds }
        return (0 until days).map { offset ->
            val date = endDate.minusDays((days - 1 - offset).toLong())
            DayBucket(
                date = date,
                finishedChapters = finishedByDay[date] ?: 0,
                milliseconds = millisecondsByDay[date] ?: 0L,
            )
        }
    }

    /** The [count] months ending at [endMonth] (inclusive), oldest first, zeros included. */
    fun monthlySeries(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        zone: ZoneId,
        endMonth: YearMonth,
        count: Int = 12,
    ): List<MonthBucket> {
        val groupByManga = groupMapFor(mangaInfos)
        return monthlySeriesFromDecorated(decorate(events, mangaInfos, zone, groupByManga), mangaInfos, groupByManga, endMonth, count)
    }

    /** The [days] days ending at [endDate] (inclusive), oldest first, zeros included. */
    fun dailySeries(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        zone: ZoneId,
        endDate: LocalDate,
        days: Int,
    ): List<DayBucket> = dailySeriesFromDecorated(decorate(events, mangaInfos, zone, groupMapFor(mangaInfos)), endDate, days)

    private fun longestStreak(sortedDates: List<LocalDate>): Int {
        if (sortedDates.isEmpty()) return 0
        var best = 1
        var current = 1
        for (i in 1 until sortedDates.size) {
            current = if (sortedDates[i] == sortedDates[i - 1].plus(1, ChronoUnit.DAYS)) {
                current + 1
            } else {
                1
            }
            best = maxOf(best, current)
        }
        return best
    }
}
