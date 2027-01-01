package eu.kanade.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen

// Liquid glass design ported from Morphe Manager (MorpheApp/morphe-manager),
// commit 4ef7163b8 "feat: Add liquid glass style with adjustable blur and draggable tab pill".

/**
 * Content marked with [backdropSource] for the liquid glass floating over it to refract.
 * Recorded only while there is such glass. Without a [layer] nothing refracts and the glass
 * falls back to the frosted fill.
 */
@Stable
class GlassBackdrop internal constructor(
    internal val layer: GraphicsLayer?,
    internal val behind: GlassBackdrop?,
) {
    internal var glassCount by mutableIntStateOf(0)
    internal var isRecorded by mutableStateOf(false)

    // The same object after every move, so each one set has to count as a change
    internal var coordinates by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
}

@Composable
fun rememberGlassBackdrop(
    enabled: Boolean,
    behind: GlassBackdrop? = null,
): GlassBackdrop {
    val layer = if (enabled) rememberGraphicsLayer() else null
    return remember(layer, behind) { GlassBackdrop(layer, behind) }
}

/** Marks the content that liquid glass on [backdrop] floats over and refracts. */
fun Modifier.backdropSource(backdrop: GlassBackdrop): Modifier {
    val layer = backdrop.layer ?: return this
    return onGloballyPositioned { backdrop.coordinates = it }
        // Redrawn on its own, not each time something beside it is
        .graphicsLayer()
        .drawWithContent {
            val record = backdrop.glassCount > 0
            if (record) {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            } else {
                drawContent()
            }
            backdrop.isRecorded = record
        }
}

/** Has [backdrop] recorded for as long as the glass calling this is on screen. */
@Composable
internal fun KeepGlassRecorded(backdrop: GlassBackdrop) = DisposableEffect(backdrop) {
    backdrop.glassCount++
    onDispose { backdrop.glassCount-- }
}

/** Draws what [backdrop] holds where the glass at [glass] covers it. */
internal fun DrawScope.drawBackdrop(backdrop: GlassBackdrop, glass: LayoutCoordinates?) {
    backdrop.behind?.let { drawBackdrop(it, glass) }
    val content = backdrop.layer ?: return
    val origin = glass?.originOf(backdrop.coordinates) ?: return
    if (backdrop.isRecorded) translate(origin.x, origin.y) { drawLayer(content) }
}

/** Where [other] starts in these coordinates, across windows too, or null while either is gone. */
private fun LayoutCoordinates.originOf(other: LayoutCoordinates?): Offset? = when {
    other == null || !other.isAttached || !isAttached -> null
    findRootCoordinates() == other.findRootCoordinates() -> localPositionOf(other, Offset.Zero)
    else -> other.positionOnScreen() - positionOnScreen()
}

/** Whether a liquid glass surface can use [backdrop] on this device. */
internal fun GlassBackdrop.canRefract(): Boolean = layer != null
