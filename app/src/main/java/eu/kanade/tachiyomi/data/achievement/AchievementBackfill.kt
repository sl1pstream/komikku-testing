package eu.kanade.tachiyomi.data.achievement

import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.extension.ExtensionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.achievement.model.AchievementHistoryBackfill
import tachiyomi.domain.achievement.service.AchievementManager
import tachiyomi.domain.achievement.service.AchievementPreferences
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.manga.repository.MangaMergeRepository
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.track.repository.TrackRepository
import java.time.Instant
import java.time.ZoneId

/**
 * One-time, silent import of the progress that already exists in Komikku.
 *
 * Guarded by [AchievementPreferences.backfillDone], which is only written after the
 * pass finishes, so a crash midway simply retries on the next launch. Notifications
 * are suppressed for the whole pass: unlocking forty achievements at startup should
 * not fire forty toasts.
 */
class AchievementBackfill(
    private val prefs: AchievementPreferences,
    private val manager: AchievementManager,
    private val mangaRepository: MangaRepository,
    private val chapterRepository: ChapterRepository,
    private val historyRepository: HistoryRepository,
    private val downloadCache: DownloadCache,
    private val extensionManager: ExtensionManager,
    private val trackRepository: TrackRepository,
    private val trackerManager: TrackerManager,
    private val mergeRepository: MangaMergeRepository,
) {

    suspend fun run() {
        if (prefs.backfillDone()) return
        withContext(Dispatchers.IO) {
            prefs.suppressOrganicForImport = true
            prefs.suppressNotifications = true
            var ranAllSteps = false
            var coreStepsOk = true
            try {
                // These counters cannot be re-derived from live flows, so a failure here leaves
                // the version unrecorded and retries on the next launch.
                coreStepsOk = step("library") {
                    manager.onLibraryCountChanged(mangaRepository.getFavorites().size.toLong())
                } && coreStepsOk
                coreStepsOk = step("organic chapters") {
                    manager.syncOrganicChapters(chapterRepository.getReadCount())
                } && coreStepsOk
                // KMK -->
                coreStepsOk = step("completed manga") {
                    syncTrackers()
                } && coreStepsOk
                // KMK <--
                step("downloads") {
                    // Wait for DownloadCache's disk index load and any startup renewal to
                    // complete so we don't read an empty map and lock in 0.
                    val total = withTimeoutOrNull(45_000L) {
                        downloadCache.awaitTotalDownloadCount()
                    } ?: downloadCache.getTotalDownloadCount()
                    manager.syncDownloads(total.toLong())
                }
                step("sources") {
                    // KMK -->
                    manager.syncSources(extensionManager.getInstalledExtensions().size.toLong())
                    // KMK <--
                }
                step("merges") {
                    manager.syncMerged(mergeRepository.getMergedManga().isNotEmpty())
                }
                step("history") {
                    manager.syncHistory(computeHistory(historyRepository.getAllReadDates()))
                }
                ranAllSteps = true
            } finally {
                prefs.suppressOrganicForImport = false
                prefs.suppressNotifications = false
                // Best-effort steps are re-seeded by live flows, so only a failed core step (or
                // cancellation) keeps the version unrecorded.
                if (ranAllSteps && coreStepsOk) {
                    prefs.markBackfillDone()
                } else {
                    logcat(LogPriority.WARN) { "Achievement backfill incomplete, will retry on next launch" }
                }
            }
        }
    }

    // KMK -->
    /**
     * Seeds the lifetime chapter counter from the live DB once. This is deliberately
     * outside the backfill version gate: a restored backup can carry "backfill done"
     * together with a zero counter, which previously left every chapter badge locked
     * forever. Never lowers an existing counter, so lifetime progress is preserved.
     */
    suspend fun reseedOrganicChaptersIfNeeded() {
        if (!prefs.achievementsEnabled().get() || prefs.chapterSeedDone().get()) return
        withContext(Dispatchers.IO) {
            val notificationsWereSuppressed = prefs.suppressNotifications
            prefs.suppressNotifications = true
            try {
                val dbCount = chapterRepository.getReadCount()
                val current = prefs.organicChaptersRead().get().coerceAtLeast(0L)
                val seeded = maxOf(current, dbCount)
                manager.syncOrganicChapters(seeded)
                prefs.chapterSeedDone().set(true)
                logcat(LogPriority.INFO) { "Achievement chapter seed: counter=$seeded db=$dbCount" }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logcat(LogPriority.ERROR, throwable) { "Achievement chapter seed failed" }
            } finally {
                prefs.suppressNotifications = notificationsWereSuppressed
            }
        }
    }
    // KMK <--

    /**
     * Re-derives the tracker-backed progress - completed titles, track score, saved tracker
     * count - from the track table. Runs on every launch rather than behind the import version:
     * tracker status is the one input that changes while the app is closed (a series marked
     * completed on the tracker's website), and re-reading it is a single query. Everything the
     * import does that cannot safely be repeated stays behind the version gate.
     */
    suspend fun refreshTrackerCompletions() {
        if (!prefs.achievementsEnabled().get()) return
        withContext(Dispatchers.IO) {
            val notificationsWereSuppressed = prefs.suppressNotifications
            prefs.suppressNotifications = true
            try {
                syncTrackers()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                logcat(LogPriority.ERROR, throwable) { "Achievement tracker refresh failed" }
            } finally {
                prefs.suppressNotifications = notificationsWereSuppressed
            }
        }
    }

    private suspend fun syncTrackers() {
        val tracks = trackRepository.getTracks()
        val completed = tracks
            .filter { track ->
                trackerManager.get(track.trackerId)?.getCompletionStatus() == track.status
            }
            .map { it.mangaId to it.totalChapters }
            .distinct()
        manager.syncMangaFinished(completed)
        manager.syncTrackScore(tracks.any { it.score > 0.0 })
        manager.onTrackerConnected(tracks.map { it.trackerId }.distinct().size)
    }

    /**
     * Runs one import step and reports whether it succeeded. Cancellation is rethrown: an
     * interrupted pass did not finish and must not be recorded as complete.
     */
    private suspend fun step(name: String, block: suspend () -> Unit): Boolean {
        return try {
            block()
            true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (throwable: Throwable) {
            logcat(LogPriority.ERROR, throwable) { "Achievement backfill step failed: $name" }
            false
        }
    }

    private fun computeHistory(dates: List<Long>): AchievementHistoryBackfill {
        if (dates.isEmpty()) return AchievementHistoryBackfill()
        val zone = ZoneId.systemDefault()
        var earlyBird = false
        var lunchBreak = false
        val perDay = HashMap<Long, Long>()
        val afterMidnightPerDay = HashMap<Long, Long>()
        val midnightPerDay = HashMap<Long, Long>()
        val weekendPerDay = HashMap<Long, Long>()

        for (date in dates) {
            val local = Instant.ofEpochMilli(date).atZone(zone)
            val hour = local.hour
            val minute = local.minute
            val day = local.toLocalDate().toEpochDay()
            perDay.merge(day, 1L, Long::plus)
            if (hour < 6) earlyBird = true
            if ((hour == 11 && minute >= 30) || hour == 12 || (hour == 13 && minute <= 30)) {
                lunchBreak = true
            }
            if (hour == 0) afterMidnightPerDay.merge(day, 1L, Long::plus)
            if (hour in 0..3) midnightPerDay.merge(day, 1L, Long::plus)
            val dayOfWeek = local.dayOfWeek.value
            if (dayOfWeek == 6 || dayOfWeek == 7) {
                val weekendKey = if (dayOfWeek == 7) day - 1L else day
                weekendPerDay.merge(weekendKey, 1L, Long::plus)
            }
        }

        return AchievementHistoryBackfill(
            earlyBird = earlyBird,
            lunchBreak = lunchBreak,
            nightOwlCount = afterMidnightPerDay.values.maxOrNull() ?: 0L,
            midnightCount = midnightPerDay.values.maxOrNull() ?: 0L,
            bingeCount = perDay.values.maxOrNull() ?: 0L,
            weekendCount = weekendPerDay.values.maxOrNull() ?: 0L,
        )
    }
}
