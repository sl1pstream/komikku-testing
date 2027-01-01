package eu.kanade.presentation.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.FloatingNavBarStyle
import eu.kanade.tachiyomi.util.system.GlassToast
import kotlinx.coroutines.delay
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// Clear the floating navigation bar: 12dp bottom margin + 64dp bar height + 8dp gap
@Suppress("ConstPropertyName")
private const val ToastAboveFloatingBarDp = 84

@Suppress("ConstPropertyName")
private const val ToastFadeMillis = 250

private data class ToastMessage(val id: Int, val text: String, val duration: Int)

@Composable
fun GlassToastHost(
    hazeState: HazeState? = null,
    backdrop: GlassBackdrop? = null,
) {
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val floatingNavBar by uiPreferences.floatingNavBar.collectAsState()
    val floatingNavBarStyle by uiPreferences.floatingNavBarStyle.collectAsState()
    val floatingNavBarGlassBlur by uiPreferences.floatingNavBarGlassBlur.collectAsState()
    val glass = floatingNavBarStyle != FloatingNavBarStyle.NORMAL
    LaunchedEffect(glass, floatingNavBar) {
        GlassToast.enabled = glass && floatingNavBar
    }
    var nextToastId by remember { mutableIntStateOf(0) }
    var currentToast by remember { mutableStateOf<ToastMessage?>(null) }
    var toastVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        GlassToast.flow.collect { (text, duration) ->
            currentToast = ToastMessage(nextToastId++, text, duration)
            toastVisible = true
        }
    }
    LaunchedEffect(currentToast) {
        val toast = currentToast ?: return@LaunchedEffect
        val millis = if (toast.duration == Toast.LENGTH_LONG) 3500L else 2000L
        delay(millis)
        toastVisible = false
    }
    Box(modifier = Modifier.fillMaxSize()) {
        val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        AnimatedVisibility(
            visible = toastVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    bottom = navigationBarBottom + ToastAboveFloatingBarDp.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
            enter = fadeIn(animationSpec = tween(ToastFadeMillis)),
            exit = fadeOut(animationSpec = tween(ToastFadeMillis)),
        ) {
            currentToast?.let { toast ->
                Surface(
                    modifier = Modifier.glassSurface(
                        style = floatingNavBarStyle,
                        hazeState = hazeState,
                        blurRadius = floatingNavBarGlassBlur.dp,
                        shape = CircleShape,
                        backdrop = backdrop,
                        density = LiquidGlassDensity.MESSAGE,
                    ),
                    shape = CircleShape,
                    color = if (glass) {
                        Color.Transparent
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                    },
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Text(
                        text = toast.text,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
