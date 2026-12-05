package tachiyomi.domain.achievement.model

/** Pre-computed maxima from the existing reading history, used by the one-time backfill. */
data class AchievementHistoryBackfill(
    val earlyBird: Boolean = false,
    val lunchBreak: Boolean = false,
    val nightOwlCount: Long = 0,
    val midnightCount: Long = 0,
    val bingeCount: Long = 0,
    val weekendCount: Long = 0,
)
