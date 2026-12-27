package tachiyomi.domain.achievement.service

import tachiyomi.domain.achievement.model.AchievementHistoryBackfill
import java.time.LocalDate
import java.util.Calendar

/**
 * Every achievement unlock funnels through [tryUnlock]. Keeping the thresholds here
 * (rather than at each call site) is what lets the settings progress bars and the
 * unlock checks share one set of numbers.
 */
class AchievementManager(
    private val prefs: AchievementPreferences,
    private val notifier: AchievementUnlockNotifier,
    val goalTracker: ChapterGoalTracker,
) {
    @Synchronized
    fun onChapterRead(incognito: Boolean = false) {
        if (!prefs.achievementsEnabled().get()) return

        if (!incognito) {
            prefs.incrementOrganicRead()
            val unlocked = mutableListOf<String>()
            checkOrganicThresholds(prefs.organicChaptersRead().get().coerceAtLeast(0L), unlocked)
            unlocked += bumpWeekendReads()
            val binge = prefs.bumpDailyCounter(COUNTER_BINGE, currentEpochDay())
            evaluateDailyCounter(COUNTER_BINGE, binge, unlocked)
            notifyIfNeeded(unlocked)
            if (goalTracker.recordRead()) notifyGoal()

            val now = Calendar.getInstance()
            onChapterReadAtHour(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
        }
    }

    @Synchronized
    private fun onChapterReadAtHour(hour: Int, minute: Int) {
        val unlocked = mutableListOf<String>()
        if (hour < 6) tryUnlock("early_bird", unlocked)
        if ((hour == 11 && minute >= 30) || hour == 12 || (hour == 13 && minute <= 30)) {
            tryUnlock("lunch_break", unlocked)
        }
        if (hour in 0..3) {
            val count = prefs.bumpDailyCounter(COUNTER_MIDNIGHT, currentEpochDay())
            evaluateDailyCounter(COUNTER_MIDNIGHT, count, unlocked)
        }
        if (hour == 0) {
            val count = prefs.bumpDailyCounter(COUNTER_AFTER_MIDNIGHT, currentEpochDay())
            evaluateDailyCounter(COUNTER_AFTER_MIDNIGHT, count, unlocked)
        }
        notifyIfNeeded(unlocked)
    }

    /**
     * A tracker reported a title as Completed. Only this path advances the finished-manga
     * counters, because tracker status is the definition the completion badges describe;
     * chapter counts read on the device alone are not trusted for them.
     */
    @Synchronized
    fun onMangaCompletedByTracker(mangaId: Long, totalChapters: Long) {
        if (!prefs.achievementsEnabled().get()) return
        if (mangaId > 0L && !prefs.claimFinishedManga(mangaId)) return
        prefs.incrementMangaFinished()
        val count = prefs.mangaFinishedCount().get().coerceAtLeast(0L)
        val unlocked = mutableListOf<String>()
        finishThresholds(count, unlocked)
        evaluateLengthTiers(totalChapters, unlocked)
        notifyIfNeeded(unlocked)
    }

    // KMK -->
    @Synchronized
    fun onMangaReopened(mangaId: Long) {
        prefs.clearFinishedManga(mangaId)
    }
    // KMK <--

    /**
     * The reader reached the last chapter. Length milestones are about how long a series is,
     * which the chapter list already knows, so they may be awarded without a tracker; the
     * finished-manga counters stay untouched here.
     */
    @Synchronized
    fun onMangaReadToEnd(totalChapters: Long) {
        if (!prefs.achievementsEnabled().get()) return
        val unlocked = mutableListOf<String>()
        evaluateLengthTiers(totalChapters, unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun onLibraryCountChanged(count: Long) {
        if (!prefs.achievementsEnabled().get()) return
        val safe = count.coerceIn(0L, 10_000L)
        prefs.setLibraryCount(safe)
        val unlocked = mutableListOf<String>()
        libraryThresholds(safe, unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun onTrackerConnected(count: Int) {
        if (!prefs.achievementsEnabled().get()) return
        val safe = count.coerceIn(0, 20).toLong()
        prefs.setTrackerCount(safe)
        val unlocked = mutableListOf<String>()
        if (safe >= 1L) tryUnlock("tracker_connected", unlocked)
        if (safe >= 2L) tryUnlock("tracker_two", unlocked)
        if (safe >= 3L) tryUnlock("tracker_three", unlocked)
        if (safe >= 5L) tryUnlock("tracker_five", unlocked)
        if (safe >= 8L) tryUnlock("tracker_all", unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun onTrackScored() {
        if (!prefs.achievementsEnabled().get()) return
        val unlocked = mutableListOf<String>()
        tryUnlock("track_score", unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun onChapterDownloaded() {
        if (!prefs.achievementsEnabled().get()) return
        prefs.incrementCounter(COUNTER_DOWNLOADS)
        val unlocked = mutableListOf<String>()
        evaluateCounter(COUNTER_DOWNLOADS, prefs.counter(COUNTER_DOWNLOADS).get(), unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun onSourceCountChanged(count: Long) {
        if (!prefs.achievementsEnabled().get()) return
        prefs.setCounter(COUNTER_SOURCES, count)
        val unlocked = mutableListOf<String>()
        evaluateCounter(COUNTER_SOURCES, prefs.counter(COUNTER_SOURCES).get(), unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun onMerged() {
        if (!prefs.achievementsEnabled().get()) return
        val unlocked = mutableListOf<String>()
        tryUnlock("merge_fan", unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun onLibrarySearchQuery(query: String) {
        if (!prefs.achievementsEnabled().get()) return
        if (query.trim().lowercase() != "pineapple") return
        val unlocked = mutableListOf<String>()
        tryUnlock("secret_pineapple", unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun tryUnlockDirect(id: String): Boolean {
        if (!prefs.achievementsEnabled().get()) return false
        val out = mutableListOf<String>()
        tryUnlock(id, out)
        notifyIfNeeded(out)
        return out.isNotEmpty()
    }

    // ---------------------------------------------------------------------
    // Backfill. These set absolute values rather than incrementing, so they
    // are safe to replay once and never inflate user data.
    // ---------------------------------------------------------------------

    @Synchronized
    fun syncOrganicChapters(count: Long) {
        if (!prefs.achievementsEnabled().get()) return
        // KMK -->
        val current = prefs.organicChaptersRead().get().coerceAtLeast(0L)
        prefs.setOrganicChaptersRead(maxOf(current, count.coerceAtLeast(0L)))
        // KMK <--
        val unlocked = mutableListOf<String>()
        checkOrganicThresholds(prefs.organicChaptersRead().get(), unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun syncMangaFinished(completed: List<Pair<Long, Long>>) {
        if (!prefs.achievementsEnabled().get()) return
        // KMK -->
        val distinct = completed
            .groupBy { it.first }
            .map { (mangaId, rows) -> mangaId to rows.maxOf { it.second } }
        // KMK <--
        // Tracker status is the authority for this counter, so the import replaces what earlier
        // versions recorded instead of adding to it: read-to-end reports used to inflate the
        // count, and those claims must not survive either.
        prefs.replaceFinishedManga(distinct.map { it.first })
        prefs.setMangaFinishedCount(distinct.size.toLong())
        val unlocked = mutableListOf<String>()
        finishThresholds(distinct.size.toLong(), unlocked)
        // The length tiers need the chapter count, which a bare manga id set cannot carry.
        // The tracker sync already knows it per completed manga, so use it here too - the
        // live completion path (onMangaCompletedByTracker) already does.
        if (distinct.any { it.second >= 200L }) tryUnlock("long_runner", unlocked)
        if (distinct.any { it.second >= 500L }) tryUnlock("ultra_long", unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun syncDownloads(count: Long) {
        if (!prefs.achievementsEnabled().get()) return
        // Never let the backfill lower a counter that live downloads have already advanced.
        val effective = maxOf(count, prefs.counter(COUNTER_DOWNLOADS).get())
        prefs.setCounter(COUNTER_DOWNLOADS, effective)
        val unlocked = mutableListOf<String>()
        evaluateCounter(COUNTER_DOWNLOADS, prefs.counter(COUNTER_DOWNLOADS).get(), unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun syncSources(count: Long) {
        onSourceCountChanged(count)
    }

    @Synchronized
    fun syncTrackScore(hasScore: Boolean) {
        if (!hasScore) return
        onTrackScored()
    }

    @Synchronized
    fun syncMerged(hasMerged: Boolean) {
        if (!hasMerged) return
        onMerged()
    }

    @Synchronized
    fun syncHistory(history: AchievementHistoryBackfill) {
        if (!prefs.achievementsEnabled().get()) return
        val unlocked = mutableListOf<String>()
        if (history.earlyBird) tryUnlock("early_bird", unlocked)
        if (history.lunchBreak) tryUnlock("lunch_break", unlocked)
        if (history.nightOwlCount >= 10L) tryUnlock("night_owl", unlocked)
        if (history.midnightCount >= 100L) tryUnlock("midnight_100", unlocked)
        if (history.bingeCount >= 50L) tryUnlock("binge_50", unlocked)
        if (history.bingeCount >= 100L) tryUnlock("binge_100", unlocked)
        if (history.weekendCount >= 20L) tryUnlock("weekend_warrior", unlocked)
        notifyIfNeeded(unlocked)
    }

    @Synchronized
    fun wipeWithConfirmation(firstConfirmed: Boolean, secondConfirmed: Boolean): Boolean {
        if (!firstConfirmed || !secondConfirmed) return false
        prefs.wipe(
            counterNames = setOf(COUNTER_DOWNLOADS, COUNTER_SOURCES),
            dailyCounterNames = setOf(COUNTER_BINGE, COUNTER_MIDNIGHT, COUNTER_AFTER_MIDNIGHT),
        )
        goalTracker.reset()
        return true
    }

    // ---------------------------------------------------------------------

    private fun bumpWeekendReads(): List<String> {
        val today = LocalDate.now()
        val key = when (today.dayOfWeek.value) {
            6 -> today.toEpochDay()
            7 -> today.toEpochDay() - 1L
            else -> return emptyList()
        }
        if (prefs.weekendReadKey().get() != key) {
            prefs.weekendReadKey().set(key)
            prefs.weekendReadCount().set(0L)
        }
        val weekend = prefs.weekendReadCount().get() + 1L
        prefs.weekendReadCount().set(weekend)
        if (weekend < 20L) return emptyList()
        val unlocked = mutableListOf<String>()
        tryUnlock("weekend_warrior", unlocked)
        return unlocked
    }

    private fun checkOrganicThresholds(count: Long, out: MutableList<String>) {
        if (count >= 1L) tryUnlock("first_chapter", out)
        if (count >= 25L) tryUnlock("twenty_five", out)
        if (count >= 50L) tryUnlock("fifty_chapters", out)
        if (count >= 100L) tryUnlock("hundred_chapters", out)
        if (count >= 250L) tryUnlock("two_fifty", out)
        if (count >= 500L) tryUnlock("five_hundred", out)
        if (count >= 1000L) tryUnlock("thousand", out)
        if (count >= 2000L) tryUnlock("two_thousand", out)
        if (count >= 5000L) tryUnlock("five_thousand", out)
        if (count >= 10000L) tryUnlock("ten_thousand", out)
        if (count >= 20000L) tryUnlock("ultimate_ink_god", out)
    }

    private fun evaluateLengthTiers(totalChapters: Long, out: MutableList<String>) {
        if (totalChapters >= 200L) tryUnlock("long_runner", out)
        if (totalChapters >= 500L) tryUnlock("ultra_long", out)
    }

    private fun finishThresholds(count: Long, out: MutableList<String>) {
        if (count >= 1L) tryUnlock("first_manga_finished", out)
        if (count >= 5L) tryUnlock("five_manga_finished", out)
        if (count >= 10L) tryUnlock("ten_manga_finished", out)
        if (count >= 20L) tryUnlock("twenty_manga_finished", out)
        if (count >= 50L) tryUnlock("fifty_manga_finished", out)
        // KMK -->
        if (count >= 100L) tryUnlock("bookworm", out)
        if (count >= 250L) tryUnlock("no_life", out)
        if (count >= 500L) tryUnlock("please_touch_grass", out)
        if (count >= 1000L) tryUnlock("i_know_a_good_therapist", out)
        // KMK <--
    }

    private fun libraryThresholds(count: Long, out: MutableList<String>) {
        if (count >= 1L) tryUnlock("library_1", out)
        if (count >= 25L) tryUnlock("library_25", out)
        if (count >= 50L) tryUnlock("library_50", out)
        if (count >= 100L) tryUnlock("library_100", out)
        if (count >= 250L) tryUnlock("library_250", out)
        if (count >= 500L) tryUnlock("library_500", out)
        if (count >= 1000L) tryUnlock("library_1000", out)
        if (count >= 2000L) tryUnlock("ultimate_eternal_library", out)
    }

    private fun evaluateCounter(name: String, count: Long, out: MutableList<String>) {
        val tiers = COUNTER_TIERS[name] ?: return
        for ((at, id) in tiers) {
            if (count >= at) tryUnlock(id, out)
        }
    }

    private fun evaluateDailyCounter(name: String, count: Long, out: MutableList<String>) {
        val tiers = DAILY_COUNTER_TIERS[name] ?: return
        for ((at, id) in tiers) {
            if (count >= at) tryUnlock(id, out)
        }
    }

    private fun tryUnlock(id: String, out: MutableList<String>) {
        if (!prefs.achievementsEnabled().get()) return
        if (prefs.unlock(id)) out.add(id)
    }

    private fun notifyIfNeeded(unlocked: List<String>) {
        if (unlocked.isEmpty()) return
        if (prefs.suppressNotifications) return
        notifier.onUnlocked(unlocked)
    }

    private fun notifyGoal() {
        if (prefs.suppressNotifications) return
        notifier.onChapterGoalReached(goalTracker.period(), goalTracker.target())
    }

    private companion object {
        const val COUNTER_DOWNLOADS = "downloads"
        const val COUNTER_SOURCES = "sources"
        const val COUNTER_BINGE = "binge"
        const val COUNTER_MIDNIGHT = "midnight_reads"
        const val COUNTER_AFTER_MIDNIGHT = "after_midnight_reads"

        val COUNTER_TIERS: Map<String, List<Pair<Long, String>>> = mapOf(
            COUNTER_DOWNLOADS to listOf(
                1L to "download_one",
                10L to "download_ten",
                100L to "download_hundred",
                1000L to "download_thousand",
            ),
            COUNTER_SOURCES to listOf(5L to "sources_five", 10L to "sources_ten"),
        )

        val DAILY_COUNTER_TIERS: Map<String, List<Pair<Long, String>>> = mapOf(
            COUNTER_BINGE to listOf(50L to "binge_50", 100L to "binge_100"),
            COUNTER_MIDNIGHT to listOf(100L to "midnight_100"),
            COUNTER_AFTER_MIDNIGHT to listOf(10L to "night_owl"),
        )

        fun currentEpochDay(): Long = LocalDate.now().toEpochDay()
    }
}
