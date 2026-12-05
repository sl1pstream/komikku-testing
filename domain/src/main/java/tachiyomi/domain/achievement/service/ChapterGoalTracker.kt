package tachiyomi.domain.achievement.service

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.kmk.KMR
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class ChapterGoalPeriod(
    val label: StringResource,
) {
    DAY(KMR.strings.achievements_goal_period_day),
    WEEK(KMR.strings.achievements_goal_period_week),
    MONTH(KMR.strings.achievements_goal_period_month),
    ;

    fun keyFor(date: LocalDate): String = when (this) {
        DAY -> "D:${date.toEpochDay()}"
        // Weeks run Sunday through Saturday.
        WEEK -> "W:${date.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).toEpochDay()}"
        MONTH -> "M:${date.year}-${date.monthValue}"
    }

    companion object {
        fun fromStored(raw: String): ChapterGoalPeriod =
            entries.firstOrNull { it.name == raw } ?: DAY
    }
}

/**
 * A single, user-configured chapter goal that resets every day, week or month.
 *
 * Progress is tracked concurrently for all three period windows ([ChapterGoalPeriod]) so
 * switching periods or changing the target keeps chapters already read during that window.
 * Completion notifications are keyed off [AchievementPreferences.goalPeriodNotifiedKey]
 * instead of [AchievementPreferences.unlock] so the goal can be re-earned each period.
 */
class ChapterGoalTracker(
    private val prefs: AchievementPreferences,
) {
    fun period(): ChapterGoalPeriod = ChapterGoalPeriod.fromStored(prefs.goalPeriod().get())

    fun target(): Int = prefs.goalTarget().get().coerceIn(MIN_TARGET, MAX_TARGET)

    fun progress(date: LocalDate = LocalDate.now()): Int {
        seedFromLegacyIfNeeded(date)
        val p = period()
        val key = p.keyFor(date)
        return if (prefs.goalPeriodEpochKey(p).get() == key) {
            prefs.goalPeriodProgress(p).get().coerceAtLeast(0)
        } else {
            0
        }
    }

    fun syncCurrentPeriod(date: LocalDate = LocalDate.now()) {
        seedFromLegacyIfNeeded(date)
        syncActiveGoalFromPeriod(period(), date)
    }

    fun setPeriod(period: ChapterGoalPeriod, date: LocalDate = LocalDate.now()) {
        seedFromLegacyIfNeeded(date)
        prefs.goalPeriod().set(period.name)
        syncActiveGoalFromPeriod(period, date)
    }

    fun setTarget(target: Int, date: LocalDate = LocalDate.now()) {
        val safe = target.coerceIn(MIN_TARGET, MAX_TARGET)
        prefs.goalTarget().set(safe)
        // Preserve the current period's read count; only clear the notified marker if the
        // user raised the target above what they've already read this period.
        val activePeriod = period()
        val key = activePeriod.keyFor(date)
        if (progress(date) < safe) {
            if (prefs.goalPeriodEpochKey(activePeriod).get() == key) {
                prefs.goalPeriodNotifiedKey(activePeriod).set("")
            }
            if (prefs.goalPeriodKey().get() == key) {
                prefs.goalNotifiedKey().set("")
            }
        }
    }

    fun progressFraction(): Float {
        val target = target()
        if (target <= 0) return 0f
        return (progress().toFloat() / target).coerceIn(0f, 1f)
    }

    /** True exactly once per period, the first time the target is reached. */
    fun recordRead(date: LocalDate = LocalDate.now()): Boolean {
        if (!prefs.achievementsEnabled().get()) return false
        seedFromLegacyIfNeeded(date)

        val activePeriod = period()
        val goalTarget = target()
        var reachedNow = false

        for (p in ChapterGoalPeriod.entries) {
            val key = p.keyFor(date)
            if (prefs.goalPeriodEpochKey(p).get() != key) {
                prefs.goalPeriodEpochKey(p).set(key)
                prefs.goalPeriodProgress(p).set(0)
                prefs.goalPeriodNotifiedKey(p).set("")
            }
            val next = prefs.goalPeriodProgress(p).get().coerceAtLeast(0) + 1
            prefs.goalPeriodProgress(p).set(next)

            if (p == activePeriod && next >= goalTarget && prefs.goalPeriodNotifiedKey(p).get() != key) {
                prefs.goalPeriodNotifiedKey(p).set(key)
                reachedNow = true
            }
        }

        syncActiveGoalFromPeriod(activePeriod, date)
        return reachedNow
    }

    fun reset() {
        for (p in ChapterGoalPeriod.entries) {
            prefs.goalPeriodProgress(p).set(0)
            prefs.goalPeriodEpochKey(p).set("")
            prefs.goalPeriodNotifiedKey(p).set("")
        }
        prefs.goalProgress().set(0)
        prefs.goalPeriodKey().set("")
        prefs.goalNotifiedKey().set("")
    }

    private fun seedFromLegacyIfNeeded(date: LocalDate) {
        val legacyKey = prefs.goalPeriodKey().get()
        if (legacyKey.isBlank()) return
        val legacyProgress = prefs.goalProgress().get().coerceAtLeast(0)
        val legacyNotified = prefs.goalNotifiedKey().get()

        val dayKey = ChapterGoalPeriod.DAY.keyFor(date)
        val weekKey = ChapterGoalPeriod.WEEK.keyFor(date)
        val legacyMondayWeekKey = if (date.dayOfWeek != DayOfWeek.SUNDAY) {
            "W:${date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()}"
        } else {
            null
        }
        val monthKey = ChapterGoalPeriod.MONTH.keyFor(date)

        fun seedPeriod(p: ChapterGoalPeriod, targetKey: String, copyNotified: Boolean) {
            if (prefs.goalPeriodEpochKey(p).get() == targetKey) return
            prefs.goalPeriodEpochKey(p).set(targetKey)
            prefs.goalPeriodProgress(p).set(legacyProgress)
            prefs.goalPeriodNotifiedKey(p).set(
                if (copyNotified && legacyNotified == legacyKey) targetKey else "",
            )
        }

        when {
            legacyKey == dayKey -> {
                // Chapters read today belong to today, this week, and this month.
                seedPeriod(ChapterGoalPeriod.DAY, dayKey, copyNotified = true)
                seedPeriod(ChapterGoalPeriod.WEEK, weekKey, copyNotified = false)
                seedPeriod(ChapterGoalPeriod.MONTH, monthKey, copyNotified = false)
            }
            legacyKey == weekKey || legacyKey == legacyMondayWeekKey -> {
                seedPeriod(ChapterGoalPeriod.WEEK, weekKey, copyNotified = true)
                val weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
                if (weekStart.year == date.year && weekStart.monthValue == date.monthValue) {
                    seedPeriod(ChapterGoalPeriod.MONTH, monthKey, copyNotified = false)
                }
            }
            legacyKey == monthKey -> {
                seedPeriod(ChapterGoalPeriod.MONTH, monthKey, copyNotified = true)
            }
        }
    }

    private fun syncActiveGoalFromPeriod(period: ChapterGoalPeriod, date: LocalDate) {
        val key = period.keyFor(date)
        if (prefs.goalPeriodEpochKey(period).get() == key) {
            prefs.goalProgress().set(prefs.goalPeriodProgress(period).get().coerceAtLeast(0))
            prefs.goalPeriodKey().set(key)
            prefs.goalNotifiedKey().set(prefs.goalPeriodNotifiedKey(period).get())
        } else {
            prefs.goalProgress().set(0)
            prefs.goalPeriodKey().set(key)
            prefs.goalNotifiedKey().set("")
        }
    }

    companion object {
        const val MIN_TARGET = 1
        const val MAX_TARGET = 200
    }
}
