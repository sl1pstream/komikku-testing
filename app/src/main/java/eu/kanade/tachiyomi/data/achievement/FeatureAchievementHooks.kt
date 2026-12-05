package eu.kanade.tachiyomi.data.achievement

import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.extension.ExtensionManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.achievement.service.AchievementManager
import tachiyomi.domain.manga.repository.MangaMergeRepository
import tachiyomi.domain.manga.repository.MangaRepository

/**
 * Watches the state that achievement counters are derived from: library size, installed
 * extensions, connected trackers, merged manga and downloads. These are seeded from the
 * current value, so a preference or table that was already populated before install still counts.
 */
class FeatureAchievementHooks(
    private val manager: AchievementManager,
    private val mangaRepository: MangaRepository,
    private val extensionManager: ExtensionManager,
    private val trackerManager: TrackerManager,
    private val mergeRepository: MangaMergeRepository,
    private val downloadCache: DownloadCache,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    fun install(scope: CoroutineScope) {
        scope.launch {
            runCatching {
                mangaRepository.getLibraryMangaAsFlow().collect { library ->
                    manager.onLibraryCountChanged(library.size.toLong())
                }
            }.onFailure { logcat(LogPriority.ERROR, it) { "Library achievement watcher failed" } }
        }

        scope.launch {
            runCatching {
                extensionManager.installedExtensionsFlow.collect { extensions ->
                    manager.onSourceCountChanged(extensions.size.toLong())
                }
            }.onFailure { logcat(LogPriority.ERROR, it) { "Source achievement watcher failed" } }
        }

        scope.launch {
            runCatching {
                trackerManager.loggedInTrackersFlow().collect { trackers ->
                    manager.onTrackerConnected(trackers.size)
                }
            }.onFailure { logcat(LogPriority.ERROR, it) { "Tracker achievement watcher failed" } }
        }

        scope.launch {
            runCatching {
                mergeRepository.subscribeMergedManga().collect { merged ->
                    if (merged.isNotEmpty()) manager.onMerged()
                }
            }.onFailure { logcat(LogPriority.ERROR, it) { "Merge achievement watcher failed" } }
        }

        scope.launch(ioDispatcher) {
            runCatching {
                downloadCache.changes
                    .conflate()
                    .collect {
                        manager.syncDownloads(downloadCache.awaitTotalDownloadCount().toLong())
                    }
            }.onFailure { logcat(LogPriority.ERROR, it) { "Download achievement watcher failed" } }
        }
    }
}
