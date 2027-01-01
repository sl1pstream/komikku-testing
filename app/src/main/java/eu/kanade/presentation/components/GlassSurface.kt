package eu.kanade.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import eu.kanade.domain.ui.model.FloatingNavBarStyle

/**
 * Applies the selected glass style (frosted or liquid) to a surface.
 *
 * Normal returns the modifier untouched. Both glass styles blur what is behind the
 * surface through [hazeState]; liquid glass uses a lighter tint, a stronger blur with
 * noise, and a diagonal specular rim instead of the frosted style's flat outline.
 * Without a haze state (blur API unavailable) an opaque translucent tint is drawn.
 */
@Composable
fun Modifier.glassSurface(
    style: FloatingNavBarStyle,
    hazeState: HazeState?,
    blurRadius: Dp,
    shape: Shape,
): Modifier {
    if (style == FloatingNavBarStyle.NORMAL) return this

    val liquid = style == FloatingNavBarStyle.LIQUID
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.onSurface

    val base = if (hazeState != null) {
        Modifier
            // Clip first: hazeEffect draws in the surface's rectangular bounds, outside the
            // shape clipping the surface applies to itself, so without this the blur spills
            // past the rounded corners
            .clip(shape)
            .hazeEffect(state = hazeState) {
                backgroundColor = surfaceColor.copy(alpha = if (liquid) 0.35f else 0.55f)
                tints = emptyList()
                this.blurRadius = if (liquid) blurRadius * 1.5f else blurRadius
                noiseFactor = if (liquid) 0.08f else 0f
            }
    } else {
        Modifier
            .clip(shape)
            .background(surfaceColor.copy(alpha = if (liquid) 0.55f else 0.75f))
    }

    val outline = if (liquid) {
        Modifier.border(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    highlight.copy(alpha = 0.45f),
                    highlight.copy(alpha = 0.10f),
                    highlight.copy(alpha = 0.32f),
                ),
            ),
            shape = shape,
        )
    } else {
        Modifier.border(1.dp, highlight.copy(alpha = 0.15f), shape)
    }

    return base.then(outline)
}
