package tachiyomi.domain.history.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.history.model.HistoryEvent
import tachiyomi.domain.history.model.HistoryEventKind
import tachiyomi.domain.history.model.NamedCount
import tachiyomi.domain.history.model.RecapMangaInfo
import tachiyomi.domain.history.model.RecapPeriod
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Execution(ExecutionMode.CONCURRENT)
class ReadingRecapCalculatorTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    private fun event(
        chapterId: Long,
        mangaId: Long,
        date: LocalDate,
        milliseconds: Long = 600,
        finished: Boolean = true,
        kind: HistoryEventKind = HistoryEventKind.READ,
        uploadDate: LocalDate? = null,
        hour: Int = 12,
        chapterNumber: Double = chapterId.toDouble(),
    ): HistoryEvent {
        val readAt = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return HistoryEvent(
            chapterId = chapterId,
            mangaId = mangaId,
            readAt = readAt,
            milliseconds = milliseconds,
            chapterNumber = chapterNumber,
            finished = finished,
            kind = kind,
            chapterUploadAt = uploadDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: 0L,
        )
    }

    private val infos = mapOf(
        1L to RecapMangaInfo(1L, "Series One", listOf("Action, Adventure"), completedAndCaughtUp = true),
        2L to RecapMangaInfo(2L, "Series Two", listOf("Romance"), completedAndCaughtUp = false),
    )

    @Test
    fun `counts finished chapters and time, including partial session time`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1)),
            event(11, 1, LocalDate.of(2026, 12, 1), milliseconds = 300),
            event(12, 1, LocalDate.of(2026, 12, 2), milliseconds = 900, finished = false),
            event(13, 2, LocalDate.of(2026, 11, 30)),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            infos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.finishedChapters shouldBe 2
        recap.distinctChapters shouldBe 2
        recap.totalMilliseconds shouldBe 1800
        recap.distinctTitles shouldBe 1
        recap.activeDays shouldBe 2
        recap.completedMangaIds shouldBe listOf(1L)
        recap.rankedTitles.first().mangaId shouldBe 1L
        recap.rankedTitles.first().finishedChapters shouldBe 2
    }

    @Test
    fun `re-reads count once as distinct chapters, time still accumulates`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1)),
            event(10, 1, LocalDate.of(2026, 12, 20)),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            infos,
            RecapPeriod.Year(2026),
            zone,
        )

        recap.finishedChapters shouldBe 1
        recap.distinctChapters shouldBe 1
        recap.totalMilliseconds shouldBe 1200
        recap.longestStreakDays shouldBe 1
    }

    @Test
    fun `non-reading kinds are excluded`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1), kind = HistoryEventKind.MIGRATED),
            event(11, 1, LocalDate.of(2026, 12, 1), kind = HistoryEventKind.SYNCED),
            event(12, 1, LocalDate.of(2026, 12, 1), kind = HistoryEventKind.BACKFILL),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            infos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.finishedChapters shouldBe 1
        recap.totalMilliseconds shouldBe 600
    }

    @Test
    fun `started titles are manga whose first ever session is in the period`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 11, 15)),
            event(11, 1, LocalDate.of(2026, 12, 1)),
            event(20, 2, LocalDate.of(2026, 12, 3)),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            infos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.startedTitles shouldBe 1
        recap.distinctTitles shouldBe 2
    }

    @Test
    fun `kept up counts titles finished within two weeks of upload`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 10), uploadDate = LocalDate.of(2026, 12, 9)),
            event(20, 2, LocalDate.of(2026, 12, 10), uploadDate = LocalDate.of(2026, 11, 1)),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            infos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.keptUpTitles shouldBe 1
    }

    @Test
    fun `longest streak and night owl share`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1)),
            event(11, 1, LocalDate.of(2026, 12, 2)),
            event(12, 1, LocalDate.of(2026, 12, 3), hour = 23),
            event(13, 1, LocalDate.of(2026, 12, 5)),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            infos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.longestStreakDays shouldBe 3
        recap.nightOwlShare shouldBe 0.25
    }

    @Test
    fun `duplicate source rows of the same chapter count once`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1), chapterNumber = 42.0),
            event(99, 1, LocalDate.of(2026, 12, 2), chapterNumber = 42.0),
            event(100, 1, LocalDate.of(2026, 12, 2), chapterNumber = 43.0),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            infos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.finishedChapters shouldBe 2
        recap.rankedTitles.first().finishedChapters shouldBe 2
    }

    @Test
    fun `duplicate entries of the same series count as one title`() {
        val dupInfos = infos + (
            3L to RecapMangaInfo(3L, "Series One Manhwa", listOf("Action"), completedAndCaughtUp = false)
            )
        val events = listOf(
            // Entry 1 read chapters 42 and 43; entry 3 (another source) re-read 42.
            event(10, 1, LocalDate.of(2026, 12, 1), chapterNumber = 42.0),
            event(11, 1, LocalDate.of(2026, 12, 1), chapterNumber = 43.0),
            event(99, 3, LocalDate.of(2026, 12, 2), chapterNumber = 42.0),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            dupInfos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.finishedChapters shouldBe 2
        recap.distinctTitles shouldBe 1
        recap.rankedTitles.size shouldBe 1
        recap.rankedTitles.first().finishedChapters shouldBe 2
        // Representative is the entry with the most distinct chapters (entry 1).
        recap.rankedTitles.first().mangaId shouldBe 1L
    }

    @Test
    fun `float and double readings of the same chapter number count once`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1), chapterNumber = 10.1f.toDouble()),
            event(11, 1, LocalDate.of(2026, 12, 1), chapterNumber = 10.1),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            infos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.finishedChapters shouldBe 1
    }

    @Test
    fun `library entry represents group even with no in-period reads`() {
        // Entry 1 (not in library, dead-mirror source) read the chapters in period;
        // entry 4 is the same series in the library with a cached cover.
        val dupInfos = infos + (
            4L to RecapMangaInfo(
                4L,
                "Series One",
                listOf("Action"),
                completedAndCaughtUp = false,
                isLibrary = true,
            )
            )
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1), chapterNumber = 42.0),
            event(11, 1, LocalDate.of(2026, 12, 1), chapterNumber = 43.0),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            dupInfos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.rankedTitles.first().mangaId shouldBe 4L
        recap.rankedTitles.first().finishedChapters shouldBe 2
    }

    @Test
    fun `format descriptors are excluded from taste genres`() {
        val formatInfos = mapOf(
            1L to RecapMangaInfo(
                1L,
                "Series One",
                listOf("Action", "Manhwa", "Webtoon", "Manga", "Color", "Doujinshi"),
                completedAndCaughtUp = true,
            ),
        )
        val events = listOf(event(10, 1, LocalDate.of(2026, 12, 1)))

        val recap = ReadingRecapCalculator.calculate(
            events,
            formatInfos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.genres shouldBe listOf(NamedCount("Action", 1))
    }

    @Test
    fun `genre casing variants merge and capitalize`() {
        val caseInfos = infos + (
            3L to RecapMangaInfo(3L, "Series Three", listOf("action, fantasy"), false)
            )
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1)),
            event(20, 3, LocalDate.of(2026, 12, 1)),
        )

        val recap = ReadingRecapCalculator.calculate(
            events,
            caseInfos,
            RecapPeriod.Month(YearMonth.of(2026, 12)),
            zone,
        )

        recap.genres shouldBe listOf(
            NamedCount("Action", 2),
            NamedCount("Adventure", 1),
            NamedCount("Fantasy", 1),
        )
    }

    @Test
    fun `calculateStats matches individual calculations`() {
        val events = listOf(
            event(10, 1, LocalDate.of(2026, 12, 1)),
            event(20, 2, LocalDate.of(2026, 6, 15)),
        )

        val stats = ReadingRecapCalculator.calculateStats(events, infos, zone, LocalDate.of(2026, 12, 20))

        stats.monthRecap.finishedChapters shouldBe
            ReadingRecapCalculator.calculate(events, infos, RecapPeriod.Month(YearMonth.of(2026, 12)), zone)
                .finishedChapters
        stats.yearRecap.finishedChapters shouldBe 2
        stats.monthlySeries.last().finishedChapters shouldBe 1
        stats.dailySeries.last().date shouldBe LocalDate.of(2026, 12, 20)
    }

    @Test
    fun `monthly series includes zero months oldest first`() {
        val events = listOf(event(10, 1, LocalDate.of(2026, 12, 1)))

        val series = ReadingRecapCalculator.monthlySeries(
            events,
            infos,
            zone,
            YearMonth.of(2027, 1),
            count = 3,
        )

        series.map { it.yearMonth } shouldBe
            listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 12), YearMonth.of(2027, 1))
        series.map { it.finishedChapters } shouldBe listOf(0, 1, 0)
    }
}
