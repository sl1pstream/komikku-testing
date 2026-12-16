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
 * chapter counts come from sessions marked finished (re-reads count again);
 * time comes from every counted session, finished or not.
 */
object ReadingRecapCalculator {

    /** A chapter finished within this long after upload counts as "kept up with". */
    const val KEPT_UP_WINDOW_MS = 14L * 24 * 60 * 60 * 1000

    private fun counting(events: List<HistoryEvent>): List<HistoryEvent> = events.filter {
        it.kind == HistoryEventKind.READ || it.kind == HistoryEventKind.BACKFILL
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

        val secondsByManga = inPeriod.groupingBy { it.mangaId }.fold(0L) { acc, e -> acc + e.seconds }
        val finishedByManga = finished.groupingBy { it.mangaId }.eachCount()

        val ranked = finishedByManga.entries
            .map { (mangaId, chapters) ->
                RankedManga(
                    mangaId = mangaId,
                    finishedChapters = chapters,
                    seconds = secondsByManga[mangaId] ?: 0L,
                )
            }
            .sortedWith(
                compareByDescending<RankedManga> { it.finishedChapters }
                    .thenByDescending { it.seconds }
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

        val genreCounts = mutableMapOf<String, Int>()
        finished.forEach { event ->
            mangaInfos[event.mangaId]?.genres
                ?.flatMap { it.split(",") }
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?.forEach { genre -> genreCounts[genre] = (genreCounts[genre] ?: 0) + 1 }
        }
        val genres = genreCounts.entries
            .map { NamedCount(it.key, it.value) }
            .sortedWith(compareByDescending<NamedCount> { it.count }.thenBy { it.name })

        val chaptersByDay = finished.groupingBy { dateOf(it) }.eachCount()
        val secondsByDay = inPeriod.groupingBy { dateOf(it) }.fold(0L) { acc, e -> acc + e.seconds }
        val activeDates = inPeriod.map { dateOf(it) }.distinct().sorted()

        val busiestWeekday = DayOfWeek.entries
            .map { day -> day to finished.count { dateOf(it).dayOfWeek == day } }
            .maxByOrNull { it.second }
            ?.takeIf { it.second > 0 }
            ?.first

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

        return PeriodRecap(
            period = period,
            finishedChapters = finished.size,
            distinctChapters = finished.map { it.chapterId }.distinct().size,
            totalSeconds = inPeriod.sumOf { it.seconds },
            activeDays = activeDates.size,
            distinctTitles = inPeriod.map { it.mangaId }.distinct().size,
            startedTitles = startedTitles,
            completedMangaIds = completed,
            rankedTitles = ranked,
            genres = genres,
            busiestWeekday = busiestWeekday,
            longestStreakDays = longestStreak(activeDates),
            busiestDay = busiestDayEntry?.key,
            busiestDayChapters = busiestDayEntry?.value ?: 0,
            nightOwlShare = if (inPeriod.isEmpty()) 0.0 else nightSessions.toDouble() / inPeriod.size,
            keptUpTitles = keptUpMangaIds.size,
            keptUpMangaIds = keptUpMangaIds,
            chaptersByDay = chaptersByDay,
            secondsByDay = secondsByDay,
            finishedByMonth = finished.groupingBy { YearMonth.from(dateOf(it)) }.eachCount(),
            secondsByMonth = inPeriod.groupingBy { YearMonth.from(dateOf(it)) }
                .fold(0L) { acc, e -> acc + e.seconds },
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
                seconds = recap.totalSeconds,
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

        val finishedByDay = all.filter { it.finished }.groupingBy { dateOf(it) }.eachCount()
        val secondsByDay = all.groupingBy { dateOf(it) }.fold(0L) { acc, e -> acc + e.seconds }
        return (0 until days).map { offset ->
            val date = endDate.minusDays((days - 1 - offset).toLong())
            DayBucket(
                date = date,
                finishedChapters = finishedByDay[date] ?: 0,
                seconds = secondsByDay[date] ?: 0L,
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
