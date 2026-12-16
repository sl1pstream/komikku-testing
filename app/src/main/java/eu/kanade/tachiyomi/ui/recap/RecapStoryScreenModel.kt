package eu.kanade.tachiyomi.ui.recap

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.presentation.more.recap.RecapStoryData
import eu.kanade.presentation.more.recap.RecapStoryState
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.history.interactor.GetHistoryEvents
import tachiyomi.domain.history.model.HistoryEventKind
import tachiyomi.domain.history.model.RecapMangaInfo
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.domain.history.service.ReadingRecapCalculator
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetManga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.ZoneId

class RecapStoryScreenModel(
    private val period: RecapPeriod,
    private val getHistoryEvents: GetHistoryEvents = Injekt.get(),
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
) : StateScreenModel<RecapStoryState>(RecapStoryState.Loading) {

    init {
        screenModelScope.launch {
            val events = getHistoryEvents.await()
            val libraryManga = getLibraryManga.await()
            val zone = ZoneId.systemDefault()

            val mangaInfos = libraryManga.associate { entry ->
                entry.manga.id to RecapMangaInfo(
                    mangaId = entry.manga.id,
                    title = entry.manga.title,
                    genres = entry.manga.genre ?: emptyList(),
                    completedAndCaughtUp = entry.manga.status.toInt() == SManga.COMPLETED &&
                        entry.unreadCount == 0L,
                )
            }

            val recap = ReadingRecapCalculator.calculate(events, mangaInfos, period, zone)
            if (recap.isEmpty) {
                mutableState.update { RecapStoryState.Empty }
                return@launch
            }

            val previous = ReadingRecapCalculator.calculate(
                events,
                mangaInfos,
                period.previous(),
                zone,
            )

            // Rankings can include titles that are no longer in the library (removed
            // entries, read-but-never-favorited). Fetch those directly so their pages
            // show a cover and title instead of a blank row; titles that no longer
            // exist at all are dropped from the ranked/completed/kept-up lists.
            val mangaById = libraryManga.associate { it.manga.id to it.manga }.toMutableMap()
            val wantedIds = (
                recap.rankedTitles.map { it.mangaId } +
                    recap.completedMangaIds +
                    recap.keptUpMangaIds
                ).distinct()
            wantedIds.filter { it !in mangaById }.forEach { mangaId ->
                getManga.await(mangaId)?.let { mangaById[mangaId] = it }
            }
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

            mutableState.update {
                RecapStoryState.Success(
                    RecapStoryData(
                        recap = availableRecap,
                        previous = previous,
                        mangaById = mangaById.toImmutableMap(),
                        hasBackfillData = hasBackfill,
                    ),
                )
            }
        }
    }
}
