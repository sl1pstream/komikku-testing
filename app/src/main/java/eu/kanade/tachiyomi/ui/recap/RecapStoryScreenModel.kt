package eu.kanade.tachiyomi.ui.recap

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.presentation.more.recap.RecapStoryData
import eu.kanade.presentation.more.recap.RecapStoryState
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.domain.history.interactor.GetHistoryEvents
import tachiyomi.domain.history.model.HistoryEvent
import tachiyomi.domain.history.model.HistoryEventKind
import tachiyomi.domain.history.model.RecapMangaInfo
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.domain.history.service.ReadingRecapCalculator
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZoneId

class RecapStoryScreenModel(
    private val period: RecapPeriod,
    private val getHistoryEvents: GetHistoryEvents = Injekt.get(),
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
) : StateScreenModel<RecapStoryState>(RecapStoryState.Loading) {

    init {
        screenModelScope.launch {
            val events = getHistoryEvents.await()
            val libraryManga = getLibraryManga.await()
            val zone = ZoneId.systemDefault()

            val (mangaInfos, fetchedMangaById) = buildRecapMangaData(libraryManga, events, getManga, sourceManager)

            val (recap, previous) = ReadingRecapCalculator.calculatePeriods(
                events,
                mangaInfos,
                zone,
                listOf(period, period.previous()),
            )
            if (recap.isEmpty) {
                mutableState.update { RecapStoryState.Empty }
                return@launch
            }

            // Rankings can include titles that no longer exist at all; drop those
            // from the ranked/completed/kept-up lists (helper already fetched every
            // finished-event title that still exists).
            val mangaById = fetchedMangaById
            val availableRecap = recap.copy(
                rankedTitles = recap.rankedTitles.filter { it.mangaId in mangaById },
                completedMangaIds = recap.completedMangaIds.filter { it in mangaById },
                keptUpMangaIds = recap.keptUpMangaIds.filter { it in mangaById },
            ).let {
                it.copy(keptUpTitles = it.keptUpMangaIds.size)
            }

            val (start, end) = period.range(zone)
            val hasBackfill = events.any { event ->
                event.kind == HistoryEventKind.BACKFILL &&
                    event.readAt >= start.toEpochMilli() && event.readAt < end.toEpochMilli()
            }

            val trackerCoverUrls = resolveTrackerCovers(
                mangaById = mangaById,
                representativeIds = availableRecap.rankedTitles.map { it.mangaId } +
                    availableRecap.completedMangaIds +
                    availableRecap.keptUpMangaIds,
                trackerManager = trackerManager,
            )

            mutableState.update {
                RecapStoryState.Success(
                    RecapStoryData(
                        recap = availableRecap,
                        previous = previous,
                        mangaById = mangaById.toImmutableMap(),
                        hasBackfillData = hasBackfill,
                        trackerCoverUrls = trackerCoverUrls.toImmutableMap(),
                    ),
                )
            }
        }
    }
}

private fun normalizeTitleForMatch(title: String): String =
    title.lowercase()
        .replace(Regex("\\([^)]*\\)"), " ")
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")

/**
 * Fallback covers from trackers for representatives that are not in the library
 * (their own source cover may be unreachable, e.g. a dead mirror). Logged-in
 * trackers first, then trackers whose search works without an account
 * (AniList, Kitsu, MangaUpdates, Shikimori). Best-effort: bounded timeouts,
 * exact-title or prefix matches only, failures just leave the placeholder.
 */
private suspend fun resolveTrackerCovers(
    mangaById: Map<Long, Manga>,
    representativeIds: List<Long>,
    trackerManager: TrackerManager,
): Map<Long, String> {
    val targets = representativeIds.distinct()
        .mapNotNull { mangaById[it] }
        .filter { !it.favorite }
    if (targets.isEmpty()) return emptyMap()

    val publicSearchTrackerIds = listOf(
        TrackerManager.ANILIST,
        TrackerManager.KITSU,
        7L, // MangaUpdates
        4L, // Shikimori
    )
    val candidates = (
        trackerManager.loggedInTrackers() +
            publicSearchTrackerIds.mapNotNull { trackerManager.get(it) }
        ).distinctBy { it.id }
    if (candidates.isEmpty()) return emptyMap()

    return coroutineScope {
        targets.map { manga ->
            async {
                val normalizedQuery = normalizeTitleForMatch(manga.title)
                for (tracker in candidates) {
                    val results = runCatching {
                        withTimeoutOrNull(4_000) { tracker.search(manga.title) }
                    }.getOrNull() ?: continue
                    val match = results.firstOrNull {
                        it.cover_url.isNotBlank() &&
                            normalizeTitleForMatch(it.title) == normalizedQuery
                    } ?: results.firstOrNull {
                        it.cover_url.isNotBlank() && (
                            normalizeTitleForMatch(it.title).startsWith(normalizedQuery) ||
                                normalizedQuery.startsWith(normalizeTitleForMatch(it.title))
                            )
                    }
                    if (match != null) {
                        return@async manga.id to match.cover_url
                    }
                }
                null
            }
        }.awaitAll().filterNotNull().toMap()
    }
}

/**
 * Recap infos for every title with finished reading events: library entries first,
 * then any remaining titles fetched directly by id (read without being favorited).
 * Without the fetched titles, the calculator cannot group duplicate entries of the
 * same series that live outside the library. Returns infos paired with the manga
 * objects themselves (for covers).
 */
internal suspend fun buildRecapMangaData(
    libraryManga: List<LibraryManga>,
    events: List<HistoryEvent>,
    getManga: GetManga,
    sourceManager: SourceManager,
): Pair<Map<Long, RecapMangaInfo>, Map<Long, Manga>> {
    // Covers are fetched through the source's client (auth headers/interceptors).
    // Sources register asynchronously at startup, so a cold Stats/Recap open can
    // otherwise resolve a null source and fail authenticated sources (Komga)
    // while library/cached covers keep working. Wait (bounded) for readiness.
    withTimeoutOrNull(10_000) {
        sourceManager.isInitialized.first { it }
    }
    val mangaById = libraryManga.associate { it.manga.id to it.manga }.toMutableMap()
    val infos = libraryManga.associate { entry ->
        entry.manga.id to RecapMangaInfo(
            mangaId = entry.manga.id,
            title = entry.manga.title,
            genres = entry.manga.genre ?: emptyList(),
            completedAndCaughtUp = entry.manga.status.toInt() == SManga.COMPLETED &&
                entry.unreadCount == 0L,
            hasCover = !entry.manga.thumbnailUrl.isNullOrBlank(),
            isLibrary = true,
        )
    }.toMutableMap()

    val missingIds = events
        .filter { it.finished }
        .map { it.mangaId }
        .distinct()
        .filter { it !in infos }
    // One bulk query instead of a sequential fetch per title.
    getManga.awaitAll(missingIds).forEach { manga ->
        mangaById[manga.id] = manga
        infos[manga.id] = RecapMangaInfo(
            mangaId = manga.id,
            title = manga.title,
            genres = manga.genre ?: emptyList(),
            // Unread state is unknown outside the library; treat as not completed.
            completedAndCaughtUp = false,
            hasCover = !manga.thumbnailUrl.isNullOrBlank(),
            isLibrary = manga.favorite,
        )
    }
    return infos to mangaById
}
