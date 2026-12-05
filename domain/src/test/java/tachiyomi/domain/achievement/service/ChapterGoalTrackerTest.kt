package tachiyomi.domain.achievement.service

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import java.time.LocalDate

class ChapterGoalTrackerTest {

    @Test
    fun `changing target preserves current period read count and only clears notification when target exceeds progress`() {
        val store = FakeGoalPrefs()
        val today = LocalDate.of(2026, 12, 5)
        val todayKey = ChapterGoalPeriod.DAY.keyFor(today)
        store.periodEpochKey[ChapterGoalPeriod.DAY] = todayKey
        store.periodProgress[ChapterGoalPeriod.DAY] = 6
        store.periodNotified[ChapterGoalPeriod.DAY] = todayKey
        store.goalProgress = 6
        store.goalPeriodKey = todayKey
        store.goalNotifiedKey = todayKey

        val tracker = ChapterGoalTracker(store.prefs)

        // Lowering target below current progress keeps progress and keeps notifiedKey intact
        tracker.setTarget(4, date = today)
        tracker.progress(today) shouldBe 6
        store.goalProgress shouldBe 6
        store.goalNotifiedKey shouldBe todayKey
        verify(exactly = 0) { store.progressPref.set(0) }

        // Raising target above current progress keeps progress and clears notifiedKey so the new goal can notify
        tracker.setTarget(15, date = today)
        tracker.progress(today) shouldBe 6
        store.goalProgress shouldBe 6
        store.goalNotifiedKey shouldBe ""
        verify(exactly = 0) { store.progressPref.set(0) }
    }

    @Test
    fun `changing goal period preserves chapters already read for day, week, and month`() {
        val store = FakeGoalPrefs()
        val tracker = ChapterGoalTracker(store.prefs)

        // Monday Dec 7 and Tuesday Dec 8, 2026 (same Sunday-Saturday week: Dec 6..Dec 12)
        val monday = LocalDate.of(2026, 12, 7)
        val tuesday = LocalDate.of(2026, 12, 8)

        repeat(3) { tracker.recordRead(date = monday) }
        repeat(2) { tracker.recordRead(date = tuesday) }

        tracker.progress(tuesday) shouldBe 2
        store.goalProgress shouldBe 2

        tracker.setPeriod(ChapterGoalPeriod.WEEK, date = tuesday)
        tracker.progress(tuesday) shouldBe 5
        store.goalProgress shouldBe 5
        store.goalPeriodKey shouldBe ChapterGoalPeriod.WEEK.keyFor(tuesday)

        tracker.setPeriod(ChapterGoalPeriod.MONTH, date = tuesday)
        tracker.progress(tuesday) shouldBe 5
        store.goalProgress shouldBe 5
        store.goalPeriodKey shouldBe ChapterGoalPeriod.MONTH.keyFor(tuesday)

        tracker.setPeriod(ChapterGoalPeriod.DAY, date = tuesday)
        tracker.progress(tuesday) shouldBe 2
        store.goalProgress shouldBe 2
        store.goalPeriodKey shouldBe ChapterGoalPeriod.DAY.keyFor(tuesday)
    }

    @Test
    fun `week period runs Sunday through Saturday and month runs 1st through end of month`() {
        val satDec5 = LocalDate.of(2026, 12, 5)
        val sunDec6 = LocalDate.of(2026, 12, 6)
        val monDec7 = LocalDate.of(2026, 12, 7)
        val satDec12 = LocalDate.of(2026, 12, 12)
        val sunDec13 = LocalDate.of(2026, 12, 13)

        // Nov 29 (Sun) - Dec 5 (Sat) vs Dec 6 (Sun) - Dec 12 (Sat) vs Dec 13 (Sun)
        ChapterGoalPeriod.WEEK.keyFor(satDec5) shouldNotBe ChapterGoalPeriod.WEEK.keyFor(sunDec6)
        ChapterGoalPeriod.WEEK.keyFor(sunDec6) shouldBe ChapterGoalPeriod.WEEK.keyFor(monDec7)
        ChapterGoalPeriod.WEEK.keyFor(sunDec6) shouldBe ChapterGoalPeriod.WEEK.keyFor(satDec12)
        ChapterGoalPeriod.WEEK.keyFor(satDec12) shouldNotBe ChapterGoalPeriod.WEEK.keyFor(sunDec13)

        // Dec 1 through Dec 31 share a month key; Jan 1 starts the next month
        val dec1 = LocalDate.of(2026, 12, 1)
        val dec31 = LocalDate.of(2026, 12, 31)
        val jan1 = LocalDate.of(2027, 1, 1)

        ChapterGoalPeriod.MONTH.keyFor(dec1) shouldBe ChapterGoalPeriod.MONTH.keyFor(dec31)
        ChapterGoalPeriod.MONTH.keyFor(dec31) shouldNotBe ChapterGoalPeriod.MONTH.keyFor(jan1)
    }

    @Test
    fun `legacy single-bucket day progress seeds week and month when switching periods`() {
        val store = FakeGoalPrefs()
        val today = LocalDate.of(2026, 12, 8)
        store.goalPeriod = ChapterGoalPeriod.DAY.name
        store.goalPeriodKey = ChapterGoalPeriod.DAY.keyFor(today)
        store.goalProgress = 4

        val tracker = ChapterGoalTracker(store.prefs)

        tracker.setPeriod(ChapterGoalPeriod.WEEK, date = today)
        store.goalProgress shouldBe 4
        tracker.progress(today) shouldBe 4

        tracker.setPeriod(ChapterGoalPeriod.MONTH, date = today)
        store.goalProgress shouldBe 4
        tracker.progress(today) shouldBe 4
    }

    private class FakeGoalPrefs {
        var enabled = true
        var goalPeriod = ChapterGoalPeriod.DAY.name
        var goalTarget = 10
        var goalProgress = 0
        var goalPeriodKey = ""
        var goalNotifiedKey = ""
        val periodProgress = mutableMapOf<ChapterGoalPeriod, Int>()
        val periodEpochKey = mutableMapOf<ChapterGoalPeriod, String>()
        val periodNotified = mutableMapOf<ChapterGoalPeriod, String>()

        val progressPref: Preference<Int> = fakePref({ goalProgress }, { goalProgress = it })

        val prefs: AchievementPreferences = mockk(relaxed = true) {
            every { achievementsEnabled() } returns fakePref({ enabled }, { enabled = it })
            every { goalPeriod() } returns fakePref({ goalPeriod }, { goalPeriod = it })
            every { goalTarget() } returns fakePref({ goalTarget }, { goalTarget = it })
            every { goalProgress() } returns progressPref
            every { goalPeriodKey() } returns fakePref({ goalPeriodKey }, { goalPeriodKey = it })
            every { goalNotifiedKey() } returns fakePref({ goalNotifiedKey }, { goalNotifiedKey = it })
            ChapterGoalPeriod.entries.forEach { period ->
                every { goalPeriodProgress(period) } returns fakePref(
                    { periodProgress[period] ?: 0 },
                    { periodProgress[period] = it },
                )
                every { goalPeriodEpochKey(period) } returns fakePref(
                    { periodEpochKey[period] ?: "" },
                    { periodEpochKey[period] = it },
                )
                every { goalPeriodNotifiedKey(period) } returns fakePref(
                    { periodNotified[period] ?: "" },
                    { periodNotified[period] = it },
                )
            }
        }

        private inline fun <reified T : Any> fakePref(
            crossinline getter: () -> T,
            crossinline setter: (T) -> Unit,
        ): Preference<T> = mockk(relaxed = true) {
            every { get() } answers { getter() }
            every { set(any()) } answers { setter(firstArg()) }
        }
    }
}
