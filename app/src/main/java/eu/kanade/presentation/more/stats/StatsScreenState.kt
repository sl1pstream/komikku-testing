package eu.kanade.presentation.more.stats

import androidx.compose.runtime.Immutable
import eu.kanade.presentation.more.stats.data.StatsData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import tachiyomi.domain.history.model.DayBucket
import tachiyomi.domain.history.model.MonthBucket
import tachiyomi.domain.history.model.PeriodRecap
import tachiyomi.domain.history.model.ReadDurationByManga
import tachiyomi.domain.manga.model.Manga
import java.time.YearMonth

sealed interface StatsScreenState {
    @Immutable
    data object Loading : StatsScreenState

    @Immutable
    data class Success(
        val overview: StatsData.Overview,
        val titles: StatsData.Titles,
        val chapters: StatsData.Chapters,
        val trackers: StatsData.Trackers,
        // KMK -->
        val monthRecap: PeriodRecap? = null,
        val yearRecap: PeriodRecap? = null,
        val pastRecapMonths: ImmutableList<YearMonth> = persistentListOf(),
        val monthlySeries: List<MonthBucket> = emptyList(),
        val dailySeries: List<DayBucket> = emptyList(),
        val mangaById: ImmutableMap<Long, Manga> = persistentMapOf(),
        val readDurationByManga: List<ReadDurationByManga> = emptyList(),
        val selectedMonth: YearMonth? = null,
        // KMK <--
    ) : StatsScreenState
}
