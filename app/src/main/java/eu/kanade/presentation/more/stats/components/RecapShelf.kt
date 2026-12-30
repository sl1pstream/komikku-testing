package eu.kanade.presentation.more.stats.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tachiyomi.domain.history.model.PeriodRecap
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.SectionCard
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun LazyItemScope.RecapShelf(
    monthRecap: PeriodRecap?,
    yearRecap: PeriodRecap?,
    onOpenRecap: (RecapPeriod) -> Unit,
    onOpenPastRecaps: () -> Unit,
) {
    val monthPeriod = (monthRecap?.period as? RecapPeriod.Month) ?: RecapPeriod.Month(YearMonth.now())
    val monthLabel = stringResource(
        KMR.strings.recap_your_month,
        monthPeriod.yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
    )
    SectionCard(KMR.strings.recap_section) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (yearRecap != null) Modifier.height(IntrinsicSize.Min) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (yearRecap != null) Modifier.fillMaxHeight() else Modifier),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                val buttonModifier = if (yearRecap != null) {
                    Modifier.fillMaxWidth().weight(1f)
                } else {
                    Modifier.fillMaxWidth()
                }
                RecapButton(
                    label = monthLabel,
                    onClick = { onOpenRecap(monthRecap?.period ?: monthPeriod) },
                    modifier = buttonModifier,
                )
                RecapButton(
                    label = stringResource(KMR.strings.recap_previous),
                    onClick = onOpenPastRecaps,
                    modifier = buttonModifier,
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
private fun RecapButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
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
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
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
