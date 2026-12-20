package eu.kanade.tachiyomi.data.achievement

import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.extension.ExtensionManager
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.achievement.service.AchievementManager
import tachiyomi.domain.achievement.service.AchievementPreferences
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.history.repository.HistoryRepository
import tachiyomi.domain.manga.repository.MangaMergeRepository
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.track.model.Track
import tachiyomi.domain.track.repository.TrackRepository

class AchievementTrackerRefreshTest {

    private val completedStatus = 2L
    private val readingStatus = 1L

    @Test
    fun `refresh credits a completion reported while the app was closed`() = runTest {
        val finished = track(mangaId = 7L, totalChapters = 120L, status = completedStatus)
        val inProgress = track(mangaId = 8L, totalChapters = 40L, status = readingStatus)
        val tracker = mockk<BaseTracker>(relaxed = true) {
            every { getCompletionStatus() } returns completedStatus
        }

        val manager = mockk<AchievementManager>(relaxed = true)
        val trackRepository = mockk<TrackRepository>(relaxed = true) {
            coEvery { getTracks() } returns listOf(finished, inProgress)
        }
        val trackerManager = mockk<TrackerManager>(relaxed = true) {
            every { get(finished.trackerId) } returns tracker
            every { get(inProgress.trackerId) } returns tracker
        }

        backfill(manager = manager, trackRepository = trackRepository, trackerManager = trackerManager)
            .refreshTrackerCompletions()

        verify(exactly = 1) { manager.syncMangaFinished(listOf(7L to 120L)) }
        verify(exactly = 1) { manager.onTrackerConnected(1) }
    }

    @Test
    fun `FeatureAchievementHooks counts trackers saved in the sync table`() = runTest {
        val ids = MutableStateFlow(listOf(2L, 3L))
        val manager = mockk<AchievementManager>(relaxed = true)
        val trackRepository = mockk<TrackRepository>(relaxed = true) {
            every { getTrackerIdsAsFlow() } returns ids
        }
        val mangaRepository = mockk<MangaRepository>(relaxed = true) {
            every { getLibraryMangaAsFlow() } returns emptyFlow()
        }
        val extensionManager = mockk<ExtensionManager>(relaxed = true) {
            every { installedExtensionsFlow } returns MutableStateFlow(emptyList())
        }
        val mergeRepository = mockk<MangaMergeRepository>(relaxed = true) {
            coEvery { subscribeMergedManga() } returns emptyFlow()
        }
        val downloadCache = mockk<DownloadCache>(relaxed = true) {
            every { changes } returns MutableSharedFlow()
        }

        val hooks = FeatureAchievementHooks(
            manager = manager,
            mangaRepository = mangaRepository,
            extensionManager = extensionManager,
            trackRepository = trackRepository,
            mergeRepository = mergeRepository,
            downloadCache = downloadCache,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        try {
            hooks.install(scope)
            advanceUntilIdle()

            verify(exactly = 1) { manager.onTrackerConnected(2) }

            ids.value = listOf(2L, 3L, 5L)
            advanceUntilIdle()

            verify(exactly = 1) { manager.onTrackerConnected(3) }

            ids.value = listOf(2L)
            advanceUntilIdle()

            verify(exactly = 1) { manager.onTrackerConnected(1) }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `refresh leaves the gated import steps alone`() = runTest {
        val prefs = mockk<AchievementPreferences>(relaxed = true) {
            every { achievementsEnabled() } returns enabledPreference()
            every { suppressNotifications } returns false
        }
        val manager = mockk<AchievementManager>(relaxed = true)

        backfill(manager = manager, prefs = prefs).refreshTrackerCompletions()

        verify(exactly = 0) { manager.syncOrganicChapters(any()) }
        verify(exactly = 0) { manager.syncHistory(any()) }
        verify(exactly = 0) { prefs.markBackfillDone(any()) }
        verify { prefs.suppressNotifications = false }
    }

    // KMK -->
    @Test
    fun `a failed core import step is not marked done when tracker sync succeeds`() = runTest {
        val prefs = mockk<AchievementPreferences>(relaxed = true)
        val manager = mockk<AchievementManager>(relaxed = true)
        val mangaRepository = mockk<MangaRepository>(relaxed = true) {
            coEvery { getFavorites() } throws IllegalStateException("library read failed")
        }

        backfill(
            manager = manager,
            prefs = prefs,
            mangaRepository = mangaRepository,
        ).run()

        verify(exactly = 1) { manager.syncMangaFinished(emptyList()) }
        verify(exactly = 0) { prefs.markBackfillDone(any()) }
    }
    // KMK <--

    private fun backfill(
        manager: AchievementManager,
        prefs: AchievementPreferences = mockk(relaxed = true) {
            every { achievementsEnabled() } returns enabledPreference()
        },
        mangaRepository: MangaRepository = mockk(relaxed = true),
        trackRepository: TrackRepository = mockk(relaxed = true) {
            coEvery { getTracks() } returns emptyList()
        },
        trackerManager: TrackerManager = mockk(relaxed = true),
    ) = AchievementBackfill(
        prefs = prefs,
        manager = manager,
        mangaRepository = mangaRepository,
        chapterRepository = mockk<ChapterRepository>(relaxed = true),
        historyRepository = mockk<HistoryRepository>(relaxed = true),
        downloadCache = mockk<DownloadCache>(relaxed = true),
        extensionManager = mockk<ExtensionManager>(relaxed = true),
        trackRepository = trackRepository,
        trackerManager = trackerManager,
        mergeRepository = mockk<MangaMergeRepository>(relaxed = true),
    )

    private fun enabledPreference(): Preference<Boolean> = mockk(relaxed = true) {
        every { get() } returns true
    }

    private fun track(mangaId: Long, totalChapters: Long, status: Long) = Track(
        id = mangaId,
        mangaId = mangaId,
        trackerId = 3L,
        remoteId = mangaId,
        libraryId = mangaId,
        title = "Series $mangaId",
        lastChapterRead = totalChapters.toDouble(),
        totalChapters = totalChapters,
        status = status,
        score = 0.0,
        remoteUrl = "",
        startDate = 0L,
        finishDate = 0L,
        private = false,
    )
}
