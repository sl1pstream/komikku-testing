package eu.kanade.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import eu.kanade.domain.ui.model.FloatingNavBarStyle

/** How much of the text color darkens the liquid glass tint on a light page. */
private const val LIGHT_TINT_DARKEN = 0.12f

/** The same for the toast, which stays lighter than the bar in light mode. */
private const val LIGHT_MESSAGE_TINT_DARKEN = 0.04f
private const val LIGHT_MESSAGE_TINT_BOOST = 0.06f

/**
 * Applies the selected glass style (frosted or liquid) to a surface.
 *
 * Normal returns the modifier untouched. Frosted blurs what is behind the surface through
 * [hazeState]. Liquid uses the refraction shader over [backdrop] where the device can draw it
 * (Android 13+): it bends what is behind the edge, magnifies toward the middle and tints the
 * result. Liquid glass has no blur of its own, like Morphe Manager. Without a
 * backdrop or on older versions liquid falls back to the frosted fill with [blurRadius].
 * Without a haze state (blur API unavailable) an opaque translucent tint is drawn.
 * Frosted glass has a thin outline; liquid glass has none, its edge only bends and lights.
 */
@Composable
fun Modifier.glassSurface(
    style: FloatingNavBarStyle,
    hazeState: HazeState?,
    blurRadius: Dp,
    shape: Shape,
    backdrop: GlassBackdrop? = null,
    density: LiquidGlassDensity = LiquidGlassDensity.CONTROL,
): Modifier {
    if (style == FloatingNavBarStyle.NORMAL) return this

    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.onSurface
    val background = MaterialTheme.colorScheme.background

    if (style == FloatingNavBarStyle.LIQUID && backdrop != null && backdrop.canRefract() && supportsLiquidGlass()) {
        val lightPage = background.luminance() >= 0.5f
        val clearTint = surfaceColor.compositeOver(background)
        // The toast keeps more of its own clear look, so it gets less darkening than the bar
        val message = density == LiquidGlassDensity.MESSAGE
        val darken = if (message) LIGHT_MESSAGE_TINT_DARKEN else LIGHT_TINT_DARKEN
        return Modifier.liquidGlassFill(
            // On a light page a slightly darker, stronger tint keeps the glass distinguishable
            tint = if (lightPage) {
                highlight.copy(alpha = darken).compositeOver(clearTint)
            } else {
                clearTint
            },
            shape = shape,
            backdrop = backdrop,
            density = density,
            blur = 0.dp,
            tintBoost = if (lightPage) {
                if (message) LIGHT_MESSAGE_TINT_BOOST else LIGHT_TINT_BOOST
            } else {
                0f
            },
        )
    }

    val base = if (hazeState != null) {
        Modifier
            // Clip first: hazeEffect draws in the surface's rectangular bounds, outside the
            // shape clipping the surface applies to itself, so without this the blur spills
            // past the rounded corners
            .clip(shape)
            .hazeEffect(state = hazeState) {
                backgroundColor = surfaceColor.copy(alpha = 0.55f)
                tints = emptyList()
                this.blurRadius = blurRadius
                noiseFactor = 0f
            }
    } else {
        Modifier
            .clip(shape)
            .background(surfaceColor.copy(alpha = 0.75f))
    }

    if (style == FloatingNavBarStyle.LIQUID) return base

    return base.border(1.dp, highlight.copy(alpha = 0.15f), shape)
}
