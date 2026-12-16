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
 */
object ReadingRecapCalculator {

    /** A chapter finished within this long after upload counts as "kept up with". */
    const val KEPT_UP_WINDOW_MS = 14L * 24 * 60 * 60 * 1000

    private fun counting(events: List<HistoryEvent>): List<HistoryEvent> = events.filter {
        it.kind == HistoryEventKind.READ || it.kind == HistoryEventKind.BACKFILL
    }

    /**
     * Groups duplicate library entries of the same series (usually one per source)
     * under one normalized title so they count as a single title. Parenthesized
     * qualifiers ("(Official)") and punctuation are ignored; titles that normalize
     * to nothing (e.g. non-Latin scripts) stay per-entry.
     */
    private val titleSuffixWords = setOf(
        "manhwa", "manhua", "manga", "webtoon", "official", "digital", "color", "colour", "colored", "coloured",
    )

    private fun titleGroupKey(title: String): String {
        val words = title.lowercase(Locale.ROOT)
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\[[^]]*]"), " ")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(Regex("\\s+"))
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
    private fun distinctChapterKey(
        event: HistoryEvent,
        mangaInfos: Map<Long, RecapMangaInfo>,
    ): String = if (event.chapterNumber > 0.0) {
        val number = String.format(Locale.US, "%.2f", event.chapterNumber)
        "n:${groupKeyOf(event.mangaId, mangaInfos)}:$number"
    } else {
        "c:${event.chapterId}"
    }

    private fun List<HistoryEvent>.distinctChapterCount(
        mangaInfos: Map<Long, RecapMangaInfo>,
    ): Int = map { distinctChapterKey(it, mangaInfos) }.distinct().size

    /** The entry that best represents a title group: most distinct chapters, then latest. */
    private fun representativeMangaId(
        groupEvents: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        filter: (Long) -> Boolean = { true },
    ): Long {
        val perEntry = groupEvents
            .groupBy { it.mangaId }
            .entries
            .filter { (mangaId, _) -> filter(mangaId) }
        val pool = perEntry.ifEmpty { groupEvents.groupBy { it.mangaId }.entries }
        return pool
            .sortedWith(
                compareByDescending<Map.Entry<Long, List<HistoryEvent>>> { (_, events) ->
                    events.distinctChapterCount(mangaInfos)
                }
                    .thenByDescending { (mangaId, _) -> mangaInfos[mangaId]?.hasCover == true }
                    .thenByDescending { (_, events) -> events.maxOf { it.readAt } }
                    .thenBy { (mangaId, _) -> mangaId },
            )
            .first().key
    }

    fun calculate(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        period: RecapPeriod,
        zone: ZoneId,
    ): PeriodRecap {
        val all = counting(events)
        val (start, end) = period.range(zone)
        val inPeriod = all.filter { it.readAt >= start.toEpochMilli() && it.readAt < end.toEpochMilli() }
        val finished = inPeriod.filter { it.finished }

        fun dateOf(event: HistoryEvent): LocalDate =
            Instant.ofEpochMilli(event.readAt).atZone(zone).toLocalDate()

        fun groupOf(event: HistoryEvent): String = groupKeyOf(event.mangaId, mangaInfos)

        val millisByGroup = inPeriod.groupingBy { groupOf(it) }.fold(0L) { acc, e -> acc + e.milliseconds }

        val ranked = finished.groupBy { groupOf(it) }.entries
            .map { (group, groupEvents) ->
                RankedManga(
                    mangaId = representativeMangaId(groupEvents, mangaInfos),
                    finishedChapters = groupEvents.distinctChapterCount(mangaInfos),
                    milliseconds = millisByGroup[group] ?: 0L,
                )
            }
            .sortedWith(
                compareByDescending<RankedManga> { it.finishedChapters }
                    .thenByDescending { it.milliseconds }
                    .thenBy { it.mangaId },
            )

        val firstEventByGroup = all.groupingBy { groupOf(it) }.fold(Long.MAX_VALUE) { acc, e ->
            minOf(acc, e.readAt)
        }
        val startedTitles = inPeriod
            .map { groupOf(it) }
            .distinct()
            .count { group ->
                val first = firstEventByGroup[group]
                first != null && first >= start.toEpochMilli() && first < end.toEpochMilli()
            }

        val completed = finished.groupBy { groupOf(it) }.entries
            .filter { (_, groupEvents) ->
                // Any entry of the group that is complete and caught up.
                groupEvents.map { it.mangaId }.distinct()
                    .any { mangaInfos[it]?.completedAndCaughtUp == true }
            }
            .map { (_, groupEvents) ->
                representativeMangaId(groupEvents, mangaInfos) { mangaId ->
                    mangaInfos[mangaId]?.completedAndCaughtUp == true
                }
            }
            .sorted()

        // Genres count distinct chapters too, so a re-read does not inflate taste.
        val genreCounts = mutableMapOf<String, Int>()
        val seenGenreChapters = mutableSetOf<Pair<String, String>>()
        finished.forEach { event ->
            val key = distinctChapterKey(event, mangaInfos)
            mangaInfos[event.mangaId]?.genres
                ?.flatMap { it.split(",") }
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?.forEach { genre ->
                    if (seenGenreChapters.add(genre to key)) {
                        genreCounts[genre] = (genreCounts[genre] ?: 0) + 1
                    }
                }
        }
        val genres = genreCounts.entries
            .map { NamedCount(it.key, it.value) }
            .sortedWith(compareByDescending<NamedCount> { it.count }.thenBy { it.name })

        val chaptersByDay = finished.groupBy { dateOf(it) }
            .mapValues { (_, dayEvents) -> dayEvents.distinctChapterCount(mangaInfos) }
        val millisecondsByDay = inPeriod.groupingBy { dateOf(it) }
            .fold(0L) { acc, e -> acc + e.milliseconds }
        val activeDates = inPeriod.map { dateOf(it) }.distinct().sorted()

        val chaptersByWeekday = DayOfWeek.entries.associateWith { day ->
            finished.filter { dateOf(it).dayOfWeek == day }.distinctChapterCount(mangaInfos)
        }
        val busiestWeekday = chaptersByWeekday.maxByOrNull { it.value }
            ?.takeIf { it.value > 0 }
            ?.key

        val busiestDayEntry = chaptersByDay.entries
            .sortedWith(compareByDescending<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
            .firstOrNull()

        val keptUpGroups = finished
            .filter { event ->
                event.chapterUploadAt > 0 &&
                    event.readAt - event.chapterUploadAt in 0..KEPT_UP_WINDOW_MS
            }
            .groupBy { groupOf(it) }
        val keptUpMangaIds = keptUpGroups.entries
            .map { (_, groupEvents) ->
                // The entry whose kept-up read was most recent represents the group.
                groupEvents.maxBy { it.readAt }.mangaId
            }
            .sorted()

        val nightSessions = inPeriod.count { event ->
            val hour = Instant.ofEpochMilli(event.readAt).atZone(zone).hour
            hour >= 22 || hour < 5
        }

        val distinctFinished = finished.distinctChapterCount(mangaInfos)

        return PeriodRecap(
            period = period,
            finishedChapters = distinctFinished,
            distinctChapters = distinctFinished,
            totalMilliseconds = inPeriod.sumOf { it.milliseconds },
            activeDays = activeDates.size,
            distinctTitles = inPeriod.map { groupOf(it) }.distinct().size,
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
            finishedByMonth = finished.groupBy { YearMonth.from(dateOf(it)) }
                .mapValues { (_, monthEvents) -> monthEvents.distinctChapterCount(mangaInfos) },
            millisecondsByMonth = inPeriod.groupingBy { YearMonth.from(dateOf(it)) }
                .fold(0L) { acc, e -> acc + e.milliseconds },
        )
    }

    /** The [count] months ending at [endMonth] (inclusive), oldest first, zeros included. */
    fun monthlySeries(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        zone: ZoneId,
        endMonth: YearMonth,
        count: Int = 12,
    ): List<MonthBucket> {
        val months = (0 until count).map { endMonth.minusMonths((count - 1 - it).toLong()) }
        val all = counting(events)

        fun monthOf(event: HistoryEvent): YearMonth =
            YearMonth.from(Instant.ofEpochMilli(event.readAt).atZone(zone))

        val finishedByMonth = all.filter { it.finished }.groupBy { monthOf(it) }
            .mapValues { (_, monthEvents) -> monthEvents.distinctChapterCount(mangaInfos) }
        val millisecondsByMonth = all.groupingBy { monthOf(it) }
            .fold(0L) { acc, e -> acc + e.milliseconds }
        return months.map { month ->
            MonthBucket(
                yearMonth = month,
                finishedChapters = finishedByMonth[month] ?: 0,
                milliseconds = millisecondsByMonth[month] ?: 0L,
            )
        }
    }

    /** The [days] days ending at [endDate] (inclusive), oldest first, zeros included. */
    fun dailySeries(
        events: List<HistoryEvent>,
        mangaInfos: Map<Long, RecapMangaInfo>,
        zone: ZoneId,
        endDate: LocalDate,
        days: Int,
    ): List<DayBucket> {
        val all = counting(events)
        fun dateOf(event: HistoryEvent): LocalDate =
            Instant.ofEpochMilli(event.readAt).atZone(zone).toLocalDate()

        val finishedByDay = all.filter { it.finished }.groupBy { dateOf(it) }
            .mapValues { (_, dayEvents) -> dayEvents.distinctChapterCount(mangaInfos) }
        val millisecondsByDay = all.groupingBy { dateOf(it) }
            .fold(0L) { acc, e -> acc + e.milliseconds }
        return (0 until days).map { offset ->
            val date = endDate.minusDays((days - 1 - offset).toLong())
            DayBucket(
                date = date,
                finishedChapters = finishedByDay[date] ?: 0,
                milliseconds = millisecondsByDay[date] ?: 0L,
            )
        }
    }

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
