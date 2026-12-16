package eu.kanade.tachiyomi.ui.recap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.recap.RecapStoryContent
import eu.kanade.presentation.more.recap.RecapStoryState
import eu.kanade.presentation.util.Screen
import tachiyomi.domain.history.model.RecapPeriod
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

class RecapStoryScreen(
    private val periodKey: String,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val period = RecapPeriod.fromKey(periodKey)
        if (period == null) {
            navigator.pop()
            return
        }

        val screenModel = rememberScreenModel { RecapStoryScreenModel(period) }
        val state by screenModel.state.collectAsState()

        when (val currentState = state) {
            is RecapStoryState.Loading -> LoadingScreen()
            is RecapStoryState.Empty -> {
                Scaffold(
                    topBar = { scrollBehavior ->
                        AppBar(
                            title = stringResource(KMR.strings.recap),
                            navigateUp = navigator::pop,
                            scrollBehavior = scrollBehavior,
                        )
                    },
                ) { paddingValues ->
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
                }
            }
            is RecapStoryState.Success -> {
                RecapStoryContent(
                    data = currentState.data,
                    onClose = navigator::pop,
                )
            }
        }
    }
}
