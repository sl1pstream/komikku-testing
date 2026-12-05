package tachiyomi.domain.achievement.service

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.kmk.KMR
import java.time.DayOfWeek
import java.time.LocalDate

enum class ChapterGoalPeriod(
    val label: StringResource,
) {
    DAY(KMR.strings.achievements_goal_period_day),
    WEEK(KMR.strings.achievements_goal_period_week),
    MONTH(KMR.strings.achievements_goal_period_month),
    ;

    fun keyFor(date: LocalDate): String = when (this) {
        DAY -> "D:${date.toEpochDay()}"
        WEEK -> "W:${date.with(DayOfWeek.MONDAY).toEpochDay()}"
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
 * Progress is deliberately kept out of the permanent unlocked set: the goal is meant
 * to be re-earned each period, so the completion notification is keyed off
 * [AchievementPreferences.goalNotifiedKey] instead of [AchievementPreferences.unlock].
 */
class ChapterGoalTracker(
    private val prefs: AchievementPreferences,
) {
    fun period(): ChapterGoalPeriod = ChapterGoalPeriod.fromStored(prefs.goalPeriod().get())

    fun target(): Int = prefs.goalTarget().get().coerceIn(MIN_TARGET, MAX_TARGET)

    fun progress(): Int = prefs.goalProgress().get().coerceAtLeast(0)

    fun setPeriod(period: ChapterGoalPeriod) {
        prefs.goalPeriod().set(period.name)
        reset()
    }

    fun setTarget(target: Int) {
        val safe = target.coerceIn(MIN_TARGET, MAX_TARGET)
        prefs.goalTarget().set(safe)
        // Preserve the current period's read count; only clear the notified marker if the
        // user raised the target above what they've already read this period.
        val key = period().keyFor(LocalDate.now())
        val currentProgress = if (prefs.goalPeriodKey().get() == key) progress() else 0
        if (currentProgress < safe) {
            prefs.goalNotifiedKey().set("")
        }
    }

    fun progressFraction(): Float {
        val target = target()
        if (target <= 0) return 0f
        return (progress().toFloat() / target).coerceIn(0f, 1f)
    }

    /** True exactly once per period, the first time the target is reached. */
    fun recordRead(): Boolean {
        if (!prefs.achievementsEnabled().get()) return false
        val key = period().keyFor(LocalDate.now())
        if (prefs.goalPeriodKey().get() != key) {
            prefs.goalPeriodKey().set(key)
            prefs.goalProgress().set(0)
            prefs.goalNotifiedKey().set("")
        }
        val next = progress() + 1
        prefs.goalProgress().set(next)
        if (next < target()) return false
        if (prefs.goalNotifiedKey().get() == key) return false
        prefs.goalNotifiedKey().set(key)
        return true
    }

    fun reset() {
        prefs.goalProgress().set(0)
        prefs.goalPeriodKey().set("")
        prefs.goalNotifiedKey().set("")
    }

    companion object {
        const val MIN_TARGET = 1
        const val MAX_TARGET = 200
    }
}
