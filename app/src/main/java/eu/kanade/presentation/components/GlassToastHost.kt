package eu.kanade.presentation.components

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.util.system.GlassToast
import kotlinx.coroutines.delay
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
fun GlassToastHost() {
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val toastGlass by uiPreferences.toastGlass.collectAsState()
    val floatingNavBarGlass by uiPreferences.floatingNavBarGlass.collectAsState()
    LaunchedEffect(toastGlass, floatingNavBarGlass) {
        GlassToast.enabled = toastGlass && floatingNavBarGlass
    }
    var currentToast by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(Unit) {
        GlassToast.flow.collect { (text, duration) ->
            currentToast = text to duration
        }
    }
    LaunchedEffect(currentToast) {
        currentToast?.let { (_, duration) ->
            val millis = if (duration == Toast.LENGTH_LONG) 3500L else 2000L
            delay(millis)
            currentToast = null
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        currentToast?.let { (text, _) ->
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp, start = 16.dp, end = 16.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}
