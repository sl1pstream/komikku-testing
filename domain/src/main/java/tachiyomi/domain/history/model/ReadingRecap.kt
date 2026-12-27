package tachiyomi.domain.history.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** A month or a calendar year to summarize reading over. */
sealed interface RecapPeriod {

    data class Month(
        val yearMonth: YearMonth,
    ) : RecapPeriod

    data class Year(
        val year: Int,
    ) : RecapPeriod

    /** Stable key for navigation/persistence, e.g. `M:2026-12` or `Y:2026`. */
    fun key(): String = when (this) {
        is Month -> "M:${yearMonth.year}-${yearMonth.monthValue.toString().padStart(2, '0')}"
        is Year -> "Y:$year"
    }

    fun previous(): RecapPeriod = when (this) {
        is Month -> Month(yearMonth.minusMonths(1))
        is Year -> Year(year - 1)
    }

    /** Inclusive start / exclusive end instants of this period in [zone]. */
    fun range(zone: ZoneId): Pair<Instant, Instant> = when (this) {
        is Month -> {
            val start = yearMonth.atDay(1).atStartOfDay(zone).toInstant()
            val end = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant()
            start to end
        }
        is Year -> {
            val start = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant()
            val end = LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant()
            start to end
        }
    }

    companion object {
        fun fromKey(key: String): RecapPeriod? = when {
            key.startsWith("M:") -> key.removePrefix("M:")
                .split("-")
                .takeIf { it.size == 2 }
                ?.let { (year, month) -> Month(YearMonth.of(year.toInt(), month.toInt())) }
            key.startsWith("Y:") -> key.removePrefix("Y:").toIntOrNull()?.let { Year(it) }
            else -> null
        }
    }
}

/** The slice of manga data the recap calculator needs; keeps the calculator DB-free. */
data class RecapMangaInfo(
    val mangaId: Long,
    /** Display title, used to merge duplicate entries of the same series. */
    val title: String,
    val genres: List<String>,
    /** The series is complete and fully caught up (no unread chapters). */
    val completedAndCaughtUp: Boolean,
    /** A cover thumbnail URL is known for this entry (representative tie-break). */
    val hasCover: Boolean = true,
    /** This entry is in the library (favorites have on-disk covers; representative tie-break). */
    val isLibrary: Boolean = false,
)

data class StatsRecapData(
    val monthRecap: PeriodRecap,
    val yearRecap: PeriodRecap,
    val monthlySeries: List<MonthBucket>,
    val dailySeries: List<DayBucket>,
)

data class RankedManga(
    val mangaId: Long,
    val finishedChapters: Int,
    val milliseconds: Long,
    /** Display title of the representative entry, when known. */
    val title: String? = null,
)

data class NamedCount(
    val name: String,
    val count: Int,
)

data class DayBucket(
    val date: LocalDate,
    val finishedChapters: Int,
    val milliseconds: Long,
)

data class MonthBucket(
    val yearMonth: YearMonth,
    val finishedChapters: Int,
    val milliseconds: Long,
    /** Titles with finished chapters in this month, most read first. */
    val topTitles: List<RankedManga> = emptyList(),
)

/**
 * Everything a monthly/yearly recap page can show, computed by
 * `ReadingRecapCalculator` from [HistoryEvent]s. Chapter counts are distinct
 * chapters finished in the period (re-reads and duplicate rows count once).
 */
data class PeriodRecap(
    val period: RecapPeriod,
    val finishedChapters: Int,
    val distinctChapters: Int,
    val totalMilliseconds: Long,
    val activeDays: Int,
    val distinctTitles: Int,
    val startedTitles: Int,
    val completedMangaIds: List<Long>,
    val rankedTitles: List<RankedManga>,
    val genres: List<NamedCount>,
    val busiestWeekday: DayOfWeek?,
    val chaptersByWeekday: Map<DayOfWeek, Int>,
    val longestStreakDays: Int,
    val busiestDay: LocalDate?,
    val busiestDayChapters: Int,
    /** Fraction of in-period sessions between 22:00 and 05:00 local time, 0..1. */
    val nightOwlShare: Double,
    /** Titles with a chapter finished within two weeks of its upload in this period. */
    val keptUpTitles: Int,
    val keptUpMangaIds: List<Long>,
    val chaptersByDay: Map<LocalDate, Int>,
    val millisecondsByDay: Map<LocalDate, Long>,
    val finishedByMonth: Map<YearMonth, Int>,
    val millisecondsByMonth: Map<YearMonth, Long>,
) {
    val isEmpty: Boolean
        get() = finishedChapters == 0 && totalMilliseconds <= 0L
}
