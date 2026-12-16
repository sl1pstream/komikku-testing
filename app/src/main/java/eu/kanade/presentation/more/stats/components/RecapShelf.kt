package eu.kanade.presentation.more.stats.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tachiyomi.domain.history.model.PeriodRecap
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.SectionCard
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import java.util.Locale

@Composable
fun LazyItemScope.RecapShelf(
    monthRecap: PeriodRecap?,
    yearRecap: PeriodRecap?,
    onOpenRecap: (RecapPeriod) -> Unit,
) {
    SectionCard(KMR.strings.recap) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            monthRecap?.let { recap ->
                RecapTile(
                    label = stringResource(KMR.strings.recap_this_month),
                    recap = recap,
                    onClick = { onOpenRecap(recap.period) },
                )
            }
            yearRecap?.let { recap ->
                val year = (recap.period as? RecapPeriod.Year)?.year
                RecapTile(
                    label = if (year != null) {
                        stringResource(KMR.strings.recap_year_so_far, year.toString())
                    } else {
                        stringResource(KMR.strings.recap)
                    },
                    recap = recap,
                    onClick = { onOpenRecap(recap.period) },
                )
            }
        }
    }
}

@Composable
private fun RowScope.RecapTile(
    label: String,
    recap: PeriodRecap,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.weight(1f),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = recap.finishedChapters.toString(),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = stringResource(KMR.strings.recap_chapters),
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = String.format(Locale.getDefault(), "%.1f h", recap.totalMilliseconds / 3_600_000.0),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
