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

/**
 * Pure calculation of recaps and chart series from recorded reading sessions.
 *
 * Counting rules, shared by Statistics charts and the Recap story:
 * only [HistoryEventKind.READ] and [HistoryEventKind.BACKFILL] sessions count;
 * chapter counts are *distinct* chapters finished — re-reading a chapter, or reading
 * the same chapter again via a duplicate source row, counts once per period; time
 * (in milliseconds, matching the reader's native unit) comes from every counted
 * session, finished or not, re-reads included.
 */
object ReadingRecapCalculator {

    /** A chapter finished within this long after upload counts as "kept up with". */
    const val KEPT_UP_WINDOW_MS = 14L * 24 * 60 * 60 * 1000

    private fun counting(events: List<HistoryEvent>): List<HistoryEvent> = events.filter {
        it.kind == HistoryEventKind.READ || it.kind == HistoryEventKind.BACKFILL
    }

    /**
     * Identity of a finished chapter for distinct counting: manga + chapter number when
     * the number is recognized, so duplicate rows of the same chapter (another source or
     * scanlator) and re-reads collapse into one. Unrecognized numbers fall back to the
     * concrete chapter row.
     */
    private fun distinctChapterKey(event: HistoryEvent): String =
        if (event.chapterNumber > 0.0) {
            "n:${event.mangaId}:${event.chapterNumber}"
        } else {
            "c:${event.chapterId}"
        }

    private fun List<HistoryEvent>.distinctChapterCount(): Int =
        map { distinctChapterKey(it) }.distinct().size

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

        val millisByManga = inPeriod.groupingBy { it.mangaId }.fold(0L) { acc, e -> acc + e.milliseconds }
        val finishedByManga = finished.groupBy { it.mangaId }.mapValues { (_, mangaEvents) ->
            mangaEvents.distinctChapterCount()
        }

        val ranked = finishedByManga.entries
            .map { (mangaId, chapters) ->
                RankedManga(
                    mangaId = mangaId,
                    finishedChapters = chapters,
                    milliseconds = millisByManga[mangaId] ?: 0L,
                )
            }
            .sortedWith(
                compareByDescending<RankedManga> { it.finishedChapters }
                    .thenByDescending { it.milliseconds }
                    .thenBy { it.mangaId },
            )

        val firstEventByManga = all.groupingBy { it.mangaId }.fold(Long.MAX_VALUE) { acc, e ->
            minOf(acc, e.readAt)
        }
        val startedTitles = inPeriod
            .map { it.mangaId }
            .distinct()
            .count { mangaId ->
                val first = firstEventByManga[mangaId]
                first != null && first >= start.toEpochMilli() && first < end.toEpochMilli()
            }

        val completed = finished
            .map { it.mangaId }
            .distinct()
            .filter { mangaInfos[it]?.completedAndCaughtUp == true }
            .sorted()

        // Genres count distinct chapters too, so a re-read does not inflate taste.
        val genreCounts = mutableMapOf<String, Int>()
        val seenGenreChapters = mutableSetOf<Pair<String, String>>()
        finished.forEach { event ->
            val key = distinctChapterKey(event)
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
            .mapValues { (_, dayEvents) -> dayEvents.distinctChapterCount() }
        val millisecondsByDay = inPeriod.groupingBy { dateOf(it) }
            .fold(0L) { acc, e -> acc + e.milliseconds }
        val activeDates = inPeriod.map { dateOf(it) }.distinct().sorted()

        val chaptersByWeekday = DayOfWeek.entries.associateWith { day ->
            finished.filter { dateOf(it).dayOfWeek == day }.distinctChapterCount()
        }
        val busiestWeekday = chaptersByWeekday.maxByOrNull { it.value }
            ?.takeIf { it.value > 0 }
            ?.key

        val busiestDayEntry = chaptersByDay.entries
            .sortedWith(compareByDescending<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
            .firstOrNull()

        val keptUpMangaIds = finished
            .filter { event ->
                event.chapterUploadAt > 0 &&
                    event.readAt - event.chapterUploadAt in 0..KEPT_UP_WINDOW_MS
            }
            .map { it.mangaId }
            .distinct()
            .sorted()

        val nightSessions = inPeriod.count { event ->
            val hour = Instant.ofEpochMilli(event.readAt).atZone(zone).hour
            hour >= 22 || hour < 5
        }

        val distinctFinished = finished.distinctChapterCount()

        return PeriodRecap(
            period = period,
            finishedChapters = distinctFinished,
            distinctChapters = distinctFinished,
            totalMilliseconds = inPeriod.sumOf { it.milliseconds },
            activeDays = activeDates.size,
            distinctTitles = inPeriod.map { it.mangaId }.distinct().size,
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
                .mapValues { (_, monthEvents) -> monthEvents.distinctChapterCount() },
            millisecondsByMonth = inPeriod.groupingBy { YearMonth.from(dateOf(it)) }
                .fold(0L) { acc, e -> acc + e.milliseconds },
        )
    }

    /** The [count] months ending at [endMonth] (inclusive), oldest first, zeros included. */
    fun monthlySeries(
        events: List<HistoryEvent>,
        zone: ZoneId,
        endMonth: YearMonth,
        count: Int = 12,
    ): List<MonthBucket> {
        val months = (0 until count).map { endMonth.minusMonths((count - 1 - it).toLong()) }
        val byMonth = months.associateWith { calculate(events, emptyMap(), RecapPeriod.Month(it), zone) }
        return months.map { month ->
            val recap = byMonth.getValue(month)
            MonthBucket(
                yearMonth = month,
                finishedChapters = recap.finishedChapters,
                milliseconds = recap.totalMilliseconds,
            )
        }
    }

    /** The [days] days ending at [endDate] (inclusive), oldest first, zeros included. */
    fun dailySeries(
        events: List<HistoryEvent>,
        zone: ZoneId,
        endDate: LocalDate,
        days: Int,
    ): List<DayBucket> {
        val all = counting(events)
        fun dateOf(event: HistoryEvent): LocalDate =
            Instant.ofEpochMilli(event.readAt).atZone(zone).toLocalDate()

        val finishedByDay = all.filter { it.finished }.groupBy { dateOf(it) }
            .mapValues { (_, dayEvents) -> dayEvents.distinctChapterCount() }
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
