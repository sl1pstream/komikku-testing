package eu.kanade.tachiyomi.data.achievement

import tachiyomi.domain.achievement.service.AchievementManager

/**
 * Small adapter between reader events and [AchievementManager]. Keeping the ids and
 * counters out of the reader itself makes the hook easy to reason about.
 */
class ReaderAchievementHandler(
    private val manager: AchievementManager,
) {
    fun onChapterRead(incognito: Boolean = false) {
        runCatching { manager.onChapterRead(incognito) }
    }

    /** Length milestones only; the finished-manga counters come from tracker status. */
    fun onMangaReadToEnd(totalChapters: Long) {
        runCatching { manager.onMangaReadToEnd(totalChapters) }
    }
}
