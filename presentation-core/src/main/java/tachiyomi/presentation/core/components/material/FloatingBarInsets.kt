package tachiyomi.presentation.core.components.material

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

// KMK -->
/**
 * The space a bar floating over the screen's bottom edge takes, navigation bar included. Screens draw under it and
 * keep their content clear of it the way they do of the system bars; [Scaffold] adds it to its content insets.
 */
val LocalFloatingBarInsets = staticCompositionLocalOf { WindowInsets(0) }

/** Insets of [bottom] pixels at the bottom edge, read whenever they're asked for. */
class FloatingBarInsets(private val bottom: () -> Int) : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getTop(density: Density) = 0

    override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0

    override fun getBottom(density: Density) = bottom()
}
// KMK <--
