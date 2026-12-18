package eu.kanade.tachiyomi.util.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils // KMK --> // KMK <--
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import eu.kanade.domain.share.service.ShareCardPreferences
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.saver.Image
import eu.kanade.tachiyomi.data.saver.ImageSaver
import eu.kanade.tachiyomi.data.saver.Location
import eu.kanade.tachiyomi.util.storage.cacheImageDir
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.getBitmapOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// KMK -->
/**
 * Builds a compact, image-based "now reading" card for a manga and hands it to the
 * system share sheet. Komikku-only feature: it deliberately does not touch any
 * upstream share code paths.
 */
object ShareCard {
    private const val WIDTH = 1080
    private const val HEIGHT = 1350
    private const val RENDER_SCALE = 2f

    data class Data(
        val title: String,
        val description: String?,
        val author: String?,
        val source: String?,
        val status: String?,
        val coverModel: Any,
        val chaptersRead: Int,
        val chaptersTotal: Int,
        val score: Double?,
        val showProgress: Boolean,
        val showAuthors: Boolean,
        val showStatus: Boolean,
        val showSource: Boolean,
        val sourceStyle: Int,
        val sourceIcon: Drawable?,
        val showFooter: Boolean,
        val accentColor: Int,
        val backgroundColor: Int,
        val textColor: Int,
        val invertAccentIfClose: Boolean,
    )

    suspend fun generate(context: Context, data: Data): Bitmap = withContext(Dispatchers.IO) {
        val coverBitmap = context.imageLoader.execute(
            ImageRequest.Builder(context)
                .data(data.coverModel)
                .allowHardware(false)
                .build(),
        ).image?.asDrawable(context.resources)?.getBitmapOrNull()

        withContext(Dispatchers.Default) {
            // Supersample at 2x in the same logical coordinates (layout unchanged): small
            // elements like the source icon get real pixels instead of ~44px of data that
            // pixelates when the saved image is zoomed
            val bitmap = Bitmap.createBitmap(
                (WIDTH * RENDER_SCALE).toInt(),
                (HEIGHT * RENDER_SCALE).toInt(),
                Bitmap.Config.ARGB_8888,
            )
            val canvas = Canvas(bitmap)
            canvas.scale(RENDER_SCALE, RENDER_SCALE)
            drawCard(canvas, context, data, coverBitmap)
            bitmap
        }
    }

    fun share(context: Context, bitmap: Bitmap, name: String, text: String?) {
        val uri = writeToCache(context, bitmap, name)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            // No EXTRA_TEXT: the chooser previews the image instead of the link.
            // The URL travels as the subject, which targets that support it can use.
            text?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
            clipData = ClipData.newUri(
                context.contentResolver,
                context.stringResource(KMR.strings.action_share_card),
                uri,
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(sendIntent, context.stringResource(KMR.strings.action_share_card))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Saves the card to the gallery instead of handing it to the share sheet. */
    fun save(context: Context, bitmap: Bitmap, name: String) {
        ImageSaver(context).save(
            Image.Cover(
                bitmap = bitmap,
                name = uniqueDownloadName(context, "share_card_$name"),
                location = Location.Pictures.create(),
            ),
        )
    }

    /**
     * ImageSaver deliberately reuses an existing entry of the same name (right for covers,
     * wrong for downloads): a repeated download overwrote the previous card. Number the
     * name until it is unused so every download creates a new image instead.
     */
    private fun uniqueDownloadName(context: Context, baseName: String): String {
        var candidate = baseName
        var counter = 1
        while (downloadExists(context, candidate)) {
            candidate = "${baseName}_$counter"
            counter++
        }
        return candidate
    }

    private fun downloadExists(context: Context, candidate: String): Boolean {
        // Image.Cover always compresses JPEG, so saved cards carry the .jpg extension
        val filename = "$candidate.jpg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relativePath = listOf(
                Environment.DIRECTORY_PICTURES,
                context.stringResource(MR.strings.app_name),
                "",
            ).joinToString(File.separator).removeSuffix(File.separator) + File.separator
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?",
                arrayOf(relativePath, filename),
                null,
            ).use { cursor ->
                return cursor != null && cursor.moveToFirst()
            }
        }
        return File(Location.Pictures.create().directory(context), filename).exists()
    }

    private fun writeToCache(context: Context, bitmap: Bitmap, name: String): Uri {
        context.cacheImageDir.mkdirs()
        val file = File(context.cacheImageDir, "share_card_${name}_${System.currentTimeMillis()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.getUriCompat(context)
    }

    private fun drawCard(canvas: Canvas, context: Context, data: Data, cover: Bitmap?) {
        val isLight = isLightColor(data.backgroundColor)
        val accent = if (data.invertAccentIfClose && isTooClose(data.accentColor, data.backgroundColor)) {
            val inverted = invertColor(data.accentColor)
            if (isTooClose(inverted, data.backgroundColor)) data.textColor else inverted
        } else {
            data.accentColor
        }
        val titleColor = withAlpha(data.textColor, 255)
        val secondaryTextColor = withAlpha(data.textColor, if (isLight) 190 else 180)
        val mutedTextColor = withAlpha(data.textColor, if (isLight) 150 else 140)

        canvas.drawPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    HEIGHT.toFloat(),
                    data.backgroundColor,
                    ColorUtils.blendARGB(
                        data.backgroundColor,
                        Color.BLACK,
                        if (isLight) 0.05f else 0.35f,
                    ),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        canvas.drawPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    WIDTH * 0.82f,
                    HEIGHT * 0.12f,
                    760f,
                    withAlpha(accent, 70),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            },
        )

        val panel = RectF(48f, 48f, WIDTH - 48f, HEIGHT - 48f)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (data.backgroundColor == 0xFF000000.toInt()) {
                Color.BLACK
            } else {
                ColorUtils.blendARGB(data.backgroundColor, Color.WHITE, if (isLight) 0.65f else 0.06f)
            }
        }
        canvas.drawRoundRect(panel, 48f, 48f, panelPaint)
        canvas.drawRoundRect(
            panel,
            48f,
            48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = withAlpha(accent, 90)
                strokeWidth = 3f
            },
        )

        drawCover(canvas, cover, data.title)

        val textX = 568f
        val textWidth = WIDTH - 48f - textX - 48f
        var y = 196f

        val source = data.source?.takeIf { it.isNotBlank() }
        // Icon is drawn whenever the style asks for it and an icon exists; the name shows unless
        // the style is icon-only (falling back to the name when there is no icon to show)
        val sourceIcon = data.sourceIcon?.takeIf { data.sourceStyle != ShareCardPreferences.SOURCE_NAME }
        val showSourceIcon = sourceIcon != null
        val showSourceName = source != null &&
            (data.sourceStyle != ShareCardPreferences.SOURCE_ICON || !showSourceIcon)
        if (data.showSource && (showSourceIcon || showSourceName)) {
            val chipPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(accent, 255)
                textSize = 30f
                isFakeBoldText = true
            }
            // Bare icon (icon-only, no pill) gets the pill's padding space as a slightly
            // larger icon; inside the pill it stays 34px next to the name
            val bareIcon = data.sourceStyle == ShareCardPreferences.SOURCE_ICON && showSourceIcon
            val iconSize = if (bareIcon) 44f else 34f
            val iconGap = 10f
            val nameWidth = if (showSourceName) chipPaint.measureText(source) else 0f
            val contentWidth = (if (showSourceIcon) iconSize else 0f) +
                (if (showSourceIcon && showSourceName) iconGap else 0f) + nameWidth
            // Icon-only shows the bare icon in the pill's slot (same 58 height, advanced past
            // below as usual) with no pill background around it; name/both keep the pill
            val drawPill = !bareIcon
            val chipWidth = contentWidth + 44f
            if (drawPill) {
                canvas.drawRoundRect(
                    RectF(textX, y, textX + chipWidth, y + 58f),
                    29f,
                    29f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 35) },
                )
            }
            var chipX = if (drawPill) textX + 22f else textX
            if (showSourceIcon && sourceIcon != null) {
                // Icon first, aspect-fitted into its slot. Draw the drawable itself at canvas
                // resolution (vectors/adaptive icons render directly; bitmap icons filter
                // downscale) instead of a bitmap pre-rasterized at intrinsic size and upscaled
                if (sourceIcon is BitmapDrawable) sourceIcon.isFilterBitmap = true
                val intrinsicWidth = sourceIcon.intrinsicWidth
                val intrinsicHeight = sourceIcon.intrinsicHeight
                val hasIntrinsicSize = intrinsicWidth > 0 && intrinsicHeight > 0
                val scale = if (hasIntrinsicSize) {
                    minOf(iconSize / intrinsicWidth, iconSize / intrinsicHeight)
                } else {
                    1f
                }
                val iconWidth = if (hasIntrinsicSize) intrinsicWidth * scale else iconSize
                val iconHeight = if (hasIntrinsicSize) intrinsicHeight * scale else iconSize
                val iconLeft = chipX + (iconSize - iconWidth) / 2f
                val iconTop = y + (58f - iconHeight) / 2f
                sourceIcon.setBounds(
                    iconLeft.roundToInt(),
                    iconTop.roundToInt(),
                    (iconLeft + iconWidth).roundToInt(),
                    (iconTop + iconHeight).roundToInt(),
                )
                sourceIcon.draw(canvas)
                chipX += iconSize
                if (showSourceName) chipX += iconGap
            }
            if (showSourceName && source != null) {
                canvas.drawText(source, chipX, y + 39f, chipPaint)
            }
            y += 74f
        }

        val titlePaint = titlePaintFor(data.title, textWidth, titleColor)
        y += drawText(canvas, data.title, titlePaint, textX, y, textWidth, 3) + 12f

        if (data.showAuthors) {
            val author = data.author?.takeIf { it.isNotBlank() && it != data.title }
            if (author != null) {
                val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryTextColor
                    textSize = 34f
                }
                y += drawText(canvas, author, authorPaint, textX, y, textWidth, 2) + 12f
            }
        }

        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedTextColor
            textSize = 32f
        }

        if (data.showStatus) {
            data.status?.let {
                y += drawText(canvas, it, mutedPaint, textX, y, textWidth, 1) + 12f
            }
        }

        if (data.showProgress) {
            val progressY = 716f
            canvas.drawText(
                context.stringResource(KMR.strings.share_card_progress, data.chaptersRead, data.chaptersTotal),
                textX,
                progressY,
                mutedPaint,
            )

            val barTop = progressY + 28f
            canvas.drawRoundRect(
                RectF(textX, barTop, textX + textWidth, barTop + 16f),
                8f,
                8f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF333D48.toInt() },
            )
            val fraction = if (data.chaptersTotal > 0) {
                (data.chaptersRead.toFloat() / data.chaptersTotal).coerceIn(0f, 1f)
            } else {
                0f
            }
            if (fraction > 0f) {
                canvas.drawRoundRect(
                    RectF(textX, barTop, textX + (textWidth * fraction).coerceAtLeast(16f), barTop + 16f),
                    8f,
                    8f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent },
                )
            }
        }

        data.score?.takeIf { it > 0 }?.let { score ->
            val formatted = context.stringResource(
                KMR.strings.share_card_score,
                if (score % 1.0 == 0.0) score.toInt().toString() else "%.1f".format(score),
            )
            canvas.drawText(formatted, textX, 806f, mutedPaint)
        }

        data.description?.trim()?.takeIf { it.isNotEmpty() }?.let { description ->
            val descriptionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = secondaryTextColor
                textSize = 30f
            }
            val maxLines = if (data.showFooter) 5 else 10
            drawText(canvas, description, descriptionPaint, 96f, 828f, WIDTH - 192f, maxLines)
        }

        if (data.showFooter) {
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedTextColor
                textSize = 28f
            }
            val footerText = context.stringResource(KMR.strings.share_card_footer)
            canvas.drawText(
                footerText,
                textX,
                HEIGHT - 132f,
                footerPaint,
            )
            // Next to the footer text, draw the app icon without its background
            // (ic_launcher_foreground), same height as the source icon slot (58f)
            val appIcon = context.getDrawable(R.drawable.ic_launcher_foreground)
            if (appIcon != null) {
                val appIconIntrinsicWidth = appIcon.intrinsicWidth
                val appIconIntrinsicHeight = appIcon.intrinsicHeight
                val hasIntrinsicSize = appIconIntrinsicWidth > 0 && appIconIntrinsicHeight > 0
                val appIconScale = if (hasIntrinsicSize) {
                    minOf(58f / appIconIntrinsicWidth, 58f / appIconIntrinsicHeight)
                } else {
                    1f
                }
                val appIconWidth = if (hasIntrinsicSize) appIconIntrinsicWidth * appIconScale else 58f
                val appIconHeight = if (hasIntrinsicSize) appIconIntrinsicHeight * appIconScale else 58f
                val footerTextWidth = footerPaint.measureText(footerText)
                val appIconLeft = textX + footerTextWidth + 10f
                // center the icon on the footer text line
                val textCenterY = (HEIGHT - 132f) - footerPaint.textSize / 2f
                val appIconTop = textCenterY - appIconHeight / 2f
                appIcon.setBounds(
                    appIconLeft.roundToInt(),
                    appIconTop.roundToInt(),
                    (appIconLeft + appIconWidth).roundToInt(),
                    (appIconTop + appIconHeight).roundToInt(),
                )
                appIcon.draw(canvas)
            }
        }
    }

    private fun drawCover(canvas: Canvas, cover: Bitmap?, title: String) {
        val bounds = RectF(96f, 132f, 96f + 424f, 132f + 636f)
        val radius = 28f

        if (cover == null) {
            canvas.drawRoundRect(
                bounds,
                radius,
                radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF29323C.toInt() },
            )
            val initialPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF8C99A6.toInt()
                textSize = 180f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val initial = title.trim().takeIf { it.isNotEmpty() }?.first()?.uppercaseChar()?.toString().orEmpty()
            canvas.drawText(initial, bounds.centerX(), bounds.centerY() + 60f, initialPaint)
            return
        }

        val shader = BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val scale = max(bounds.width() / cover.width, bounds.height() / cover.height)
        shader.setLocalMatrix(
            Matrix().apply {
                setScale(scale, scale)
                postTranslate(
                    bounds.left + (bounds.width() - cover.width * scale) / 2f,
                    bounds.top + (bounds.height() - cover.height * scale) / 2f,
                )
            },
        )
        canvas.drawRoundRect(
            bounds,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader },
        )
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Float,
        maxLines: Int,
    ): Int {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1f)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height
    }

    /** Shrinks long titles only as far as needed, never below a readable size. */
    private fun titlePaintFor(title: String, width: Float, color: Int): TextPaint {
        for (size in 66 downTo 48 step 4) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size.toFloat()
                isFakeBoldText = true
            }
            val layout = StaticLayout.Builder.obtain(title, 0, title.length, paint, width.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(6f, 1f)
                .setIncludePad(false)
                .build()
            if (layout.lineCount <= 3) return paint
        }
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = 48f
            isFakeBoldText = true
        }
    }

    private fun isLightColor(color: Int): Boolean = luminance(color) > 0.5f

    private fun isTooClose(first: Int, second: Int): Boolean = abs(luminance(first) - luminance(second)) < 0.18f

    private fun invertColor(color: Int): Int = Color.argb(
        Color.alpha(color),
        255 - Color.red(color),
        255 - Color.green(color),
        255 - Color.blue(color),
    )

    private fun luminance(color: Int): Float {
        val red = Color.red(color) / 255f
        val green = Color.green(color) / 255f
        val blue = Color.blue(color) / 255f
        return 0.2126f * red + 0.7152f * green + 0.0722f * blue
    }

    private fun withAlpha(color: Int, alpha: Int): Int = color and 0x00FFFFFF or (alpha shl 24)
}
// KMK <--
