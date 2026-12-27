package tachiyomi.domain.achievement.service

import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.achievement.model.AchievementStats
import tachiyomi.domain.achievement.model.Achievements

class AchievementPreferences(
    private val preferenceStore: PreferenceStore,
) {
    private companion object {
        const val MAX_UNLOCKED = 300

        /** Bound on remembered completions; high enough that real libraries never evict one. */
        const val MAX_FINISHED_MANGA_IDS = 5_000
        const val MAX_COUNTER = 10_000_000L

        /**
         * Version of the silent import whose results are currently baked into the progress
         * values. Bump it whenever the backfill logic changes so existing installs re-run it.
         */
        const val ACHIEVEMENT_BACKFILL_VERSION = 5L
    }

    fun achievementsEnabled() = preferenceStore.getBoolean("pref_achievements_enabled", true)
    fun achievementToastsEnabled() = preferenceStore.getBoolean("pref_achievement_toasts_enabled", true)
    fun achievementSoundsEnabled() = preferenceStore.getBoolean("pref_achievement_sounds_enabled", true)
    fun animationsEnabled() = preferenceStore.getBoolean("pref_achievement_animations_enabled", true)

    fun unlockedAchievements() = preferenceStore.getString("pref_unlocked_achievements", "")
    fun unlockedTimestamps() = preferenceStore.getString("pref_achievement_timestamps", "")

    fun organicChaptersRead() = preferenceStore.getLong("pref_organic_chapters_read", 0)
    // KMK -->
    /** True once the chapter counter has been seeded from the DB, or after a deliberate wipe. */
    fun chapterSeedDone() = preferenceStore.getBoolean("pref_achievement_chapter_seed_done", false)
    // KMK <--
    fun mangaFinishedCount() = preferenceStore.getLong("pref_achievement_manga_finished", 0)
    fun libraryMangaCount() = preferenceStore.getLong("pref_achievement_library_count", 0)
    fun totalReadingTimeMinutes() = preferenceStore.getLong("pref_achievement_reading_time_minutes", 0)
    fun trackerCount() = preferenceStore.getLong("pref_achievement_tracker_count", 0)

    fun finishedMangaIds() = preferenceStore.getString("pref_achievement_finished_manga_ids", "")
    fun weekendReadKey() = preferenceStore.getLong("pref_achievement_weekend_key", 0L)
    fun weekendReadCount() = preferenceStore.getLong("pref_achievement_weekend_count", 0L)

    fun backfillDone(): Boolean = backfillVersion() >= ACHIEVEMENT_BACKFILL_VERSION

    /**
     * Version of the silent import that has already run. Version 1 is the first run of the
     * backfill, which shipped with the achievements feature; installs that already imported
     * back then are treated as being on that version.
     */
    fun backfillVersion(): Long {
        val version = preferenceStore.getLong("pref_achievement_backfill_version", 0L).get()
        val effective = if (version == 0L && preferenceStore.getBoolean("pref_achievement_backfill_done", false).get()) {
            1L
        } else {
            version
        }
        return effective
    }

    /**
     * Marks the silent import as done up to [version]. Bumping [ACHIEVEMENT_BACKFILL_VERSION]
     * makes installs that already imported run the backfill again, which is how the completion
     * and download achievements learned new thresholds.
     */
    @Synchronized
    fun markBackfillDone(version: Long = ACHIEVEMENT_BACKFILL_VERSION) {
        if (backfillVersion() >= version) return
        preferenceStore.getLong("pref_achievement_backfill_version", version).set(version)
    }

    // Chapter goal.
    fun goalPeriod() = preferenceStore.getString("pref_achievement_goal_period", ChapterGoalPeriod.DAY.name)
    fun goalTarget() = preferenceStore.getInt("pref_achievement_goal_target", 10)
    fun goalProgress() = preferenceStore.getInt("pref_achievement_goal_progress", 0)
    fun goalPeriodKey() = preferenceStore.getString("pref_achievement_goal_period_key", "")
    fun goalNotifiedKey() = preferenceStore.getString("pref_achievement_goal_notified_key", "")

    fun goalPeriodProgress(period: ChapterGoalPeriod) =
        preferenceStore.getInt("pref_achievement_goal_progress_${period.name.lowercase()}", 0)

    fun goalPeriodEpochKey(period: ChapterGoalPeriod) =
        preferenceStore.getString("pref_achievement_goal_period_key_${period.name.lowercase()}", "")

    fun goalPeriodNotifiedKey(period: ChapterGoalPeriod) =
        preferenceStore.getString("pref_achievement_goal_notified_key_${period.name.lowercase()}", "")

    fun counter(name: String) = preferenceStore.getLong("pref_achievement_ctr_$name", 0)
    fun dailyCounter(name: String) = preferenceStore.getLong("pref_achievement_day_$name", 0)
    fun dailyCounterDay(name: String) = preferenceStore.getLong("pref_achievement_day_epoch_$name", 0)

    @Synchronized
    fun incrementCounter(name: String, amount: Int = 1) {
        if (amount <= 0) return
        val cur = counter(name).get()
        if (cur < MAX_COUNTER) counter(name).set(cur + amount)
    }

    @Synchronized
    fun setCounter(name: String, value: Long) {
        val safe = value.coerceIn(0L, MAX_COUNTER)
        if (counter(name).get() == safe) return
        counter(name).set(safe)
    }

    @Synchronized
    fun bumpDailyCounter(name: String, dayEpoch: Long): Long {
        if (dailyCounterDay(name).get() != dayEpoch) {
            dailyCounterDay(name).set(dayEpoch)
            dailyCounter(name).set(0)
        }
        val next = (dailyCounter(name).get() + 1).coerceAtMost(MAX_COUNTER)
        dailyCounter(name).set(next)
        return next
    }

    @Synchronized
    fun setOrganicChaptersRead(count: Long) {
        val safe = count.coerceIn(0L, MAX_COUNTER)
        if (organicChaptersRead().get() == safe) return
        organicChaptersRead().set(safe)
    }

    @Synchronized
    fun incrementOrganicRead() {
        if (suppressOrganicForImport) return
        val cur = organicChaptersRead().get()
        if (cur < MAX_COUNTER) organicChaptersRead().set(cur + 1)
    }

    @Synchronized
    fun setMangaFinishedCount(count: Long) {
        val safe = count.coerceIn(0L, MAX_COUNTER)
        if (mangaFinishedCount().get() == safe) return
        mangaFinishedCount().set(safe)
    }

    @Synchronized
    fun incrementMangaFinished() {
        if (suppressOrganicForImport) return
        val cur = mangaFinishedCount().get()
        if (cur < MAX_COUNTER) mangaFinishedCount().set(cur + 1)
    }

    @Synchronized
    fun setLibraryCount(count: Long) {
        val safe = count.coerceIn(0L, 10_000L)
        if (libraryMangaCount().get() == safe) return
        libraryMangaCount().set(safe)
    }

    @Synchronized
    fun setTrackerCount(count: Long) {
        val safe = count.coerceIn(0L, 20L)
        if (trackerCount().get() == safe) return
        trackerCount().set(safe)
    }

    @Synchronized
    fun markReadingTimeMinutes(minutes: Long) {
        if (minutes <= 0) return
        val cur = totalReadingTimeMinutes().get()
        totalReadingTimeMinutes().set((cur + minutes).coerceIn(0L, MAX_COUNTER))
    }

    /**
     * Claims [mangaId] as already credited, so the same series cannot satisfy the
     * completion tiers twice. Re-reading a series is new work and calls
     * [clearFinishedManga].
     */
    @Synchronized
    fun claimFinishedManga(mangaId: Long): Boolean {
        if (mangaId <= 0L) return false
        val ids = readIds(finishedMangaIds().get()).toMutableList()
        if (mangaId in ids) return false
        ids += mangaId
        finishedMangaIds().set(ids.sorted().takeLast(MAX_FINISHED_MANGA_IDS).joinToString(","))
        return true
    }

    /**
     * Replaces the claimed set with [mangaIds]. The import re-derives completions from tracker
     * status, so claims left by older builds (which credited read-to-end titles) must be
     * dropped rather than merged: a stale claim would swallow the tracker report for a title
     * the recount no longer credits.
     */
    @Synchronized
    fun replaceFinishedManga(mangaIds: Collection<Long>) {
        val ids = mangaIds.filter { it > 0L }.distinct().sorted().takeLast(MAX_FINISHED_MANGA_IDS)
        finishedMangaIds().set(ids.joinToString(","))
    }

    @Synchronized
    fun clearFinishedManga(mangaId: Long) {
        if (mangaId <= 0L) return
        val ids = readIds(finishedMangaIds().get()).toMutableList()
        if (!ids.remove(mangaId)) return
        finishedMangaIds().set(ids.joinToString(","))
    }

    @Synchronized
    fun unlock(id: String): Boolean {
        if (id.isBlank() || id.length > 64) return false
        if (Achievements.forId(id) == null) return false
        if (isUnlocked(id)) return false
        val current = unlockedAchievements().get()
        val set = if (current.isBlank()) {
            mutableSetOf()
        } else {
            current.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        }
        if (set.size >= MAX_UNLOCKED) return false
        if (!set.add(id)) return false
        unlockedAchievements().set(set.joinToString(","))
        val entry = "$id:${System.currentTimeMillis()}"
        val timestamps = unlockedTimestamps().get()
        unlockedTimestamps().set(if (timestamps.isBlank()) entry else "$timestamps,$entry")
        return true
    }

    @Synchronized
    fun isUnlocked(id: String): Boolean {
        val current = unlockedAchievements().get()
        if (current.isBlank()) return false
        return ",$current,".contains(",$id,")
    }

    @Synchronized
    fun getUnlockedIds(): Set<String> {
        val current = unlockedAchievements().get()
        if (current.isBlank()) return emptySet()
        return current.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() && it.length <= 64 && Achievements.forId(it) != null }
            .toSet()
    }

    @Synchronized
    fun computeStats(totalAchievements: Int): AchievementStats {
        val ids = getUnlockedIds()
        return AchievementStats(
            organicChaptersRead = organicChaptersRead().get().coerceAtLeast(0L),
            mangaFinished = mangaFinishedCount().get().coerceAtLeast(0L),
            libraryCount = libraryMangaCount().get().coerceAtLeast(0L),
            totalAchievements = totalAchievements.coerceAtLeast(0),
            unlockedCount = ids.count { Achievements.forId(it)?.countsTowardsProgress == true },
            secretUnlocked = ids.count { Achievements.forId(it)?.isSecret == true },
            readingTimeMinutes = totalReadingTimeMinutes().get().coerceAtLeast(0L),
            backlogCount = 0,
            negativeUnlocked = 0,
        )
    }

    /**
     * Resets every achievement-scoped value except the enable/toast/sound switches
     * (those are settings, not progress).
     */
    @Synchronized
    fun wipe(counterNames: Collection<String> = emptyList(), dailyCounterNames: Collection<String> = emptyList()) {
        counterNames.forEach { if (counter(it).get() != 0L) counter(it).set(0) }
        dailyCounterNames.forEach {
            if (dailyCounter(it).get() != 0L) dailyCounter(it).set(0)
            dailyCounterDay(it).set(0)
        }
        weekendReadKey().set(0)
        weekendReadCount().set(0)
        unlockedAchievements().set("")
        unlockedTimestamps().set("")
        organicChaptersRead().set(0)
        // KMK -->
        // A wipe is deliberate: don't let the next seed restore the chapter count.
        chapterSeedDone().set(true)
        // KMK <--
        mangaFinishedCount().set(0)
        libraryMangaCount().set(0)
        totalReadingTimeMinutes().set(0)
        trackerCount().set(0)
        finishedMangaIds().set("")
        goalProgress().set(0)
        goalPeriodKey().set("")
        goalNotifiedKey().set("")
        ChapterGoalPeriod.entries.forEach { period ->
            goalPeriodProgress(period).set(0)
            goalPeriodEpochKey(period).set("")
            goalPeriodNotifiedKey(period).set("")
        }
    }

    @Volatile
    var suppressOrganicForImport: Boolean = false

    @Volatile
    var suppressNotifications: Boolean = false

    private fun readIds(raw: String): List<Long> =
        raw.split(',').mapNotNull { it.trim().toLongOrNull() }

    fun isEnabled(): Boolean = achievementsEnabled().get()
}
