package tachiyomi.domain.achievement.service

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import java.time.LocalDate

class ChapterGoalTrackerTest {

    @Test
    fun `changing target preserves current period read count and only clears notification when target exceeds progress`() {
        val currentKey = ChapterGoalPeriod.DAY.keyFor(LocalDate.now())
        var target = 10
        var progress = 6
        var periodKey = currentKey
        var notifiedKey = currentKey

        val targetPref = fakePref({ target }, { target = it })
        val progressPref = fakePref({ progress }, { progress = it })
        val periodPref = fakePref({ ChapterGoalPeriod.DAY.name }, {})
        val periodKeyPref = fakePref({ periodKey }, { periodKey = it })
        val notifiedKeyPref = fakePref({ notifiedKey }, { notifiedKey = it })

        val prefs = mockk<AchievementPreferences>(relaxed = true) {
            every { goalTarget() } returns targetPref
            every { goalProgress() } returns progressPref
            every { goalPeriod() } returns periodPref
            every { goalPeriodKey() } returns periodKeyPref
            every { goalNotifiedKey() } returns notifiedKeyPref
        }

        val tracker = ChapterGoalTracker(prefs)

        // Lowering target below current progress keeps progress and keeps notifiedKey intact
        tracker.setTarget(4)
        progress shouldBe 6
        periodKey shouldBe currentKey
        notifiedKey shouldBe currentKey
        verify(exactly = 0) { progressPref.set(0) }

        // Raising target above current progress keeps progress and clears notifiedKey so the new goal can notify
        tracker.setTarget(15)
        progress shouldBe 6
        periodKey shouldBe currentKey
        notifiedKey shouldBe ""
        verify(exactly = 0) { progressPref.set(0) }
    }

    private inline fun <reified T : Any> fakePref(
        crossinline getter: () -> T,
        crossinline setter: (T) -> Unit,
    ): Preference<T> = mockk(relaxed = true) {
        every { get() } answers { getter() }
        every { set(any()) } answers { setter(firstArg()) }
    }
}
