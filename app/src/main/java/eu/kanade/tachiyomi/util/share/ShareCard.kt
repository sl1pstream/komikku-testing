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
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import eu.kanade.tachiyomi.data.saver.Image
import eu.kanade.tachiyomi.data.saver.ImageSaver
import eu.kanade.tachiyomi.data.saver.Location
import eu.kanade.tachiyomi.util.storage.cacheImageDir
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.system.getBitmapOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.kmk.KMR
import java.io.File
import kotlin.math.max

// KMK -->
/**
 * Builds a compact, image-based "now reading" card for a manga and hands it to the
 * system share sheet. Komikku-only feature: it deliberately does not touch any
 * upstream share code paths.
 */
object ShareCard {
    private const val WIDTH = 1080
    private const val HEIGHT = 1350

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
        val accentColor: Int,
    )

    suspend fun generate(context: Context, data: Data): Bitmap = withContext(Dispatchers.IO) {
        val coverBitmap = context.imageLoader.execute(
            ImageRequest.Builder(context)
                .data(data.coverModel)
                .allowHardware(false)
                .build(),
        ).image?.asDrawable(context.resources)?.getBitmapOrNull()

        withContext(Dispatchers.Default) {
            val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
            drawCard(Canvas(bitmap), context, data, coverBitmap)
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
                name = "share_card_$name",
                location = Location.Pictures.create(),
            ),
        )
    }

    private fun writeToCache(context: Context, bitmap: Bitmap, name: String): Uri {
        context.cacheImageDir.mkdirs()
        val file = File(context.cacheImageDir, "share_card_${name}_${System.currentTimeMillis()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.getUriCompat(context)
    }

    private fun drawCard(canvas: Canvas, context: Context, data: Data, cover: Bitmap?) {
        val accent = data.accentColor.let { if (it == 0) 0xFF7E57C2.toInt() else it }

        canvas.drawPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    HEIGHT.toFloat(),
                    0xFF151A20.toInt(),
                    0xFF0B0E12.toInt(),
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
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B222A.toInt() }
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
        if (data.showSource && source != null) {
            val chipPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(accent, 255)
                textSize = 30f
                isFakeBoldText = true
            }
            val chipWidth = chipPaint.measureText(source) + 44f
            canvas.drawRoundRect(
                RectF(textX, y, textX + chipWidth, y + 58f),
                29f,
                29f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 35) },
            )
            canvas.drawText(source, textX + 22f, y + 39f, chipPaint)
            y += 74f
        }

        val titlePaint = titlePaintFor(data.title, textWidth)
        y += drawText(canvas, data.title, titlePaint, textX, y, textWidth, 3) + 12f

        if (data.showAuthors) {
            val author = data.author?.takeIf { it.isNotBlank() && it != data.title }
            if (author != null) {
                val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFB8C3CE.toInt()
                    textSize = 34f
                }
                y += drawText(canvas, author, authorPaint, textX, y, textWidth, 2) + 12f
            }
        }

        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF93A0AD.toInt()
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
            val scorePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFD54F.toInt()
                textSize = 40f
                isFakeBoldText = true
            }
            val formatted = context.stringResource(
                KMR.strings.share_card_score,
                if (score % 1.0 == 0.0) score.toInt().toString() else "%.1f".format(score),
            )
            canvas.drawText(formatted, textX, 806f, scorePaint)
        }

        data.description?.trim()?.takeIf { it.isNotEmpty() }?.let { description ->
            val descriptionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFA8B4C0.toInt()
                textSize = 30f
            }
            drawText(canvas, description, descriptionPaint, 96f, 828f, WIDTH - 192f, 5)
        }

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF6F7D8A.toInt()
            textSize = 28f
        }
        canvas.drawText(
            context.stringResource(KMR.strings.share_card_footer),
            textX,
            HEIGHT - 132f,
            footerPaint,
        )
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
    private fun titlePaintFor(title: String, width: Float): TextPaint {
        for (size in 66 downTo 48 step 4) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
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
            color = 0xFFFFFFFF.toInt()
            textSize = 48f
            isFakeBoldText = true
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int = color and 0x00FFFFFF or (alpha shl 24)
}
// KMK <--
