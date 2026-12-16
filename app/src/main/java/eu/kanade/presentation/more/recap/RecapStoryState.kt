package eu.kanade.presentation.more.recap

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableMap
import tachiyomi.domain.history.model.PeriodRecap
import tachiyomi.domain.manga.model.Manga

@Immutable
data class RecapStoryData(
    val recap: PeriodRecap,
    val previous: PeriodRecap?,
    val mangaById: ImmutableMap<Long, Manga>,
    /** True when any counted session in scope came from backfilled legacy history. */
    val hasBackfillData: Boolean,
)

sealed interface RecapStoryState {
    @Immutable
    data object Loading : RecapStoryState

    @Immutable
    data object Empty : RecapStoryState

    @Immutable
    data class Success(
        val data: RecapStoryData,
    ) : RecapStoryState
}

enum class RecapStoryPage {
    OPENER,
    NUMBERS,
    MOST_READ,
    TOP_FIVE,
    TASTE,
    COMPLETED,
    RHYTHM,
    HABITS,
    KEPT_UP,
    CARD,
}

/** Pages that have something to say for this recap; data-less pages skip themselves. */
fun recapPagesFor(recap: PeriodRecap, isYear: Boolean): List<RecapStoryPage> {
    val pages = mutableListOf(RecapStoryPage.OPENER)
    if (recap.finishedChapters > 0 || recap.totalMilliseconds > 0) {
        pages += RecapStoryPage.NUMBERS
    }
    if (recap.rankedTitles.isNotEmpty()) {
        pages += RecapStoryPage.MOST_READ
    }
    if (recap.rankedTitles.size >= 3) {
        pages += RecapStoryPage.TOP_FIVE
    }
    if (recap.genres.isNotEmpty()) {
        pages += RecapStoryPage.TASTE
    }
    if (recap.completedMangaIds.isNotEmpty()) {
        pages += RecapStoryPage.COMPLETED
    }
    pages += if (isYear) RecapStoryPage.HABITS else RecapStoryPage.RHYTHM
    if (recap.keptUpMangaIds.isNotEmpty()) {
        pages += RecapStoryPage.KEPT_UP
    }
    pages += RecapStoryPage.CARD
    return pages
}
