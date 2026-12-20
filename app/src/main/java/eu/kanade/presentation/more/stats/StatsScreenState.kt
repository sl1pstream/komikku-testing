package eu.kanade.presentation.more.stats

import androidx.compose.runtime.Immutable
import eu.kanade.presentation.more.stats.data.StatsData
import tachiyomi.domain.history.model.DayBucket
import tachiyomi.domain.history.model.MonthBucket
import tachiyomi.domain.history.model.PeriodRecap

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
        val monthlySeries: List<MonthBucket> = emptyList(),
        val dailySeries: List<DayBucket> = emptyList(),
        // KMK <--
    ) : StatsScreenState
}
