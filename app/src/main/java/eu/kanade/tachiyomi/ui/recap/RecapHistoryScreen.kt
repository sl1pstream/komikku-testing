package eu.kanade.tachiyomi.ui.recap

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.TextStyle
import java.util.Locale

class RecapHistoryScreen(
    private val monthKeys: List<String>,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val months = remember(monthKeys) {
            monthKeys.mapNotNull { RecapPeriod.fromKey(it) as? RecapPeriod.Month }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.recap_previous),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { paddingValues ->
            if (months.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = stringResource(KMR.strings.recap_no_data),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            } else {
                val locale = Locale.getDefault()
                LazyColumn(contentPadding = paddingValues) {
                    itemsIndexed(months, key = { _, month -> month.key() }) { index, month ->
                        Text(
                            text = "${month.yearMonth.month.getDisplayName(TextStyle.FULL, locale)} " +
                                month.yearMonth.year,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { navigator.push(RecapStoryScreen(month.key())) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                        if (index < months.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
