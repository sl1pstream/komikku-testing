package eu.kanade.tachiyomi.data.achievement

import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.extension.ExtensionManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.achievement.service.AchievementManager
import tachiyomi.domain.achievement.service.AchievementPreferences
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.manga.repository.MangaMergeRepository
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.track.repository.TrackRepository

class AchievementDownloadSyncTest {

    @Test
    fun `backfill awaits DownloadCache readiness before syncing downloads`() = runTest {
        val prefs = mockk<AchievementPreferences>(relaxed = true) {
            every { backfillDone() } returns false
        }
        val manager = mockk<AchievementManager>(relaxed = true)
        val downloadCache = mockk<DownloadCache>(relaxed = true) {
            coEvery { awaitTotalDownloadCount() } returns 142
        }
        val extensionManager = mockk<ExtensionManager>(relaxed = true) {
            every { installedExtensionsFlow } returns MutableStateFlow(emptyList())
        }
        val trackerManager = mockk<TrackerManager>(relaxed = true) {
            every { loggedInTrackers() } returns emptyList()
        }

        val backfill = AchievementBackfill(
            prefs = prefs,
            manager = manager,
            mangaRepository = mockk<MangaRepository>(relaxed = true),
            chapterRepository = mockk<ChapterRepository>(relaxed = true),
            historyRepository = mockk<HistoryRepository>(relaxed = true),
            downloadCache = downloadCache,
            extensionManager = extensionManager,
            trackRepository = mockk<TrackRepository>(relaxed = true),
            trackerManager = trackerManager,
            mergeRepository = mockk<MangaMergeRepository>(relaxed = true),
        )

        backfill.run()

        coVerify(exactly = 1) { downloadCache.awaitTotalDownloadCount() }
        verify(exactly = 1) { manager.syncDownloads(142L) }
        verify(exactly = 1) { prefs.markBackfillDone() }
    }

    @Test
    fun `FeatureAchievementHooks syncs downloads whenever DownloadCache emits changes`() = runTest {
        val changesFlow = MutableSharedFlow<Unit>(replay = 1)
        val manager = mockk<AchievementManager>(relaxed = true)
        val downloadCache = mockk<DownloadCache>(relaxed = true) {
            every { changes } returns changesFlow
            coEvery { awaitTotalDownloadCount() } returnsMany listOf(12, 105)
        }
        val mangaRepository = mockk<MangaRepository>(relaxed = true) {
            every { getLibraryMangaAsFlow() } returns emptyFlow()
        }
        val extensionManager = mockk<ExtensionManager>(relaxed = true) {
            every { installedExtensionsFlow } returns MutableStateFlow(emptyList())
        }
        val trackerManager = mockk<TrackerManager>(relaxed = true) {
            every { loggedInTrackersFlow() } returns emptyFlow()
        }
        val mergeRepository = mockk<MangaMergeRepository>(relaxed = true) {
            coEvery { subscribeMergedManga() } returns emptyFlow()
        }

        val hooks = FeatureAchievementHooks(
            manager = manager,
            mangaRepository = mangaRepository,
            extensionManager = extensionManager,
            trackerManager = trackerManager,
            mergeRepository = mergeRepository,
            downloadCache = downloadCache,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        hooks.install(backgroundScope)
        advanceUntilIdle()

        changesFlow.emit(Unit)
        advanceUntilIdle()

        changesFlow.emit(Unit)
        advanceUntilIdle()

        coVerify(atLeast = 2) { downloadCache.awaitTotalDownloadCount() }
        verify { manager.syncDownloads(12L) }
        verify { manager.syncDownloads(105L) }
    }
}
