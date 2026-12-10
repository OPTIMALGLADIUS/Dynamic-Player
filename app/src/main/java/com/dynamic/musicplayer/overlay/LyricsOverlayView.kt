package com.dynamic.musicplayer.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import kotlin.math.max
import kotlin.math.min

class LyricsOverlayView(context: Context) : View(context) {

    private var content = OverlayContent()
    private var fontScale = 1f

    private var activeText = ""
    private var nextText = ""
    private var footerText = ""

    private var wordSynced = false
    private var wordWidths = FloatArray(0)
    private var wordSpaceWidth = 0f

    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
        color = ACTIVE_COLOR
        setShadowLayer(dp(6f), 0f, dp(2f), SHADOW_COLOR)
    }

    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = activePaint.typeface
        textAlign = Paint.Align.CENTER
        color = DIM_COLOR
        setShadowLayer(dp(6f), 0f, dp(2f), SHADOW_COLOR)
    }

    private val nextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
        color = NEXT_COLOR
        setShadowLayer(dp(4f), 0f, dp(1f), SHADOW_COLOR)
    }

    private val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
        color = FOOTER_COLOR
    }

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(90, 6, 12, 18)
    }

    fun setContent(newContent: OverlayContent) {
        val textChanged = newContent.current != content.current ||
            newContent.next != content.next ||
            newContent.footer != content.footer ||
            newContent.words.map { it.text } != content.words.map { it.text }
        content = newContent
        if (textChanged) requestLayout() else invalidate()
    }

    fun setStyle(fontScale: Float, backgroundOpacity: Float) {
        this.fontScale = fontScale
        backgroundPaint.color = Color.argb(
            (backgroundOpacity.coerceIn(0f, 1f) * 255f).toInt(),
            6,
            12,
            18,
        )
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(1)
        val maxTextWidth = (width - dp(40f)).coerceAtLeast(dp(80f))

        activePaint.textSize = sp(24f * fontScale)
        wordSynced = false
        wordWidths = FloatArray(0)
        wordSpaceWidth = 0f

        val words = content.words
        if (words.isNotEmpty()) {
            val text = words.joinToString(" ") { it.text }.trim()
            var totalWidth = activePaint.measureText(text)
            if (totalWidth > maxTextWidth) {
                val scaledSize = (activePaint.textSize * maxTextWidth / totalWidth)
                    .coerceAtLeast(sp(13f))
                activePaint.textSize = scaledSize
                totalWidth = activePaint.measureText(text)
            }
            if (totalWidth <= maxTextWidth) {
                activeText = text
                wordSynced = true
                wordSpaceWidth = activePaint.measureText(" ")
                wordWidths = FloatArray(words.size) { index ->
                    activePaint.measureText(words[index].text)
                }
            } else {
                activeText = ellipsize(text, activePaint, maxTextWidth)
            }
        } else {
            activeText = fitText(currentText(), activePaint, maxTextWidth, sp(13f))
        }
        dimPaint.textSize = activePaint.textSize

        nextPaint.textSize = sp(14f * fontScale)
        nextText = ellipsize(content.next, nextPaint, maxTextWidth)

        footerPaint.textSize = sp(11f * fontScale)
        footerText = ellipsize(content.footer, footerPaint, maxTextWidth)

        var height = dp(12f) + textHeight(activePaint)
        if (nextText.isNotEmpty()) height += dp(4f) + textHeight(nextPaint)
        if (footerText.isNotEmpty()) height += dp(2f) + textHeight(footerPaint)
        height += dp(12f)

        setMeasuredDimension(width, resolveSize(height.toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val widthPx = width.toFloat()
        val radius = dp(18f)
        canvas.drawRoundRect(0f, 0f, widthPx, height.toFloat(), radius, radius, backgroundPaint)

        val text = activeText.ifEmpty { "♪" }
        val textWidth = activePaint.measureText(text)
        val textLeft = widthPx / 2f - textWidth / 2f
        var baseline = dp(12f) - activePaint.fontMetrics.ascent

        if (wordSynced) {
            canvas.drawText(text, widthPx / 2f, baseline, dimPaint)

            val filledWidth = computeFilledWidth()
            if (filledWidth > 0f) {
                canvas.save()
                canvas.clipRect(
                    textLeft,
                    baseline + activePaint.fontMetrics.ascent - dp(2f),
                    textLeft + filledWidth.coerceAtMost(textWidth),
                    baseline + activePaint.fontMetrics.descent + dp(2f),
                )
                canvas.drawText(text, widthPx / 2f, baseline, activePaint)
                canvas.restore()
            }
        } else {
            // Line-synced (or plain) lyrics are shown as a whole line.
            canvas.drawText(text, widthPx / 2f, baseline, activePaint)
        }

        var cursor = dp(12f) + textHeight(activePaint)
        if (nextText.isNotEmpty()) {
            cursor += dp(4f)
            val nextBaseline = cursor - nextPaint.fontMetrics.ascent
            canvas.drawText(nextText, widthPx / 2f, nextBaseline, nextPaint)
            cursor += textHeight(nextPaint)
        }
        if (footerText.isNotEmpty()) {
            cursor += dp(2f)
            val footerBaseline = cursor - footerPaint.fontMetrics.ascent
            canvas.drawText(footerText, widthPx / 2f, footerBaseline, footerPaint)
        }
    }

    /**
     * Width, in pixels, of the part of the line that has been sung.
     * Completed words are filled fully and the current word fills smoothly.
     */
    private fun computeFilledWidth(): Float {
        if (wordWidths.isEmpty()) return 0f

        var filled = 0f
        for (index in wordWidths.indices) {
            if (index > 0) filled += wordSpaceWidth
            val progress = content.words.getOrNull(index)?.progress?.coerceIn(0f, 1f) ?: 0f
            if (progress >= 1f) {
                filled += wordWidths[index]
            } else {
                filled += wordWidths[index] * progress
                break
            }
        }
        return filled
    }

    private fun currentText(): String = content.current.ifBlank { "♪" }

    private fun fitText(text: String, paint: Paint, maxWidth: Float, minSize: Float): String {
        if (text.isBlank()) return ""
        if (paint.measureText(text) <= maxWidth) return text

        val originalSize = paint.textSize
        paint.textSize = max(minSize, originalSize * maxWidth / paint.measureText(text))
        if (paint.measureText(text) <= maxWidth) return text

        return ellipsize(text, paint, maxWidth)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isBlank()) return ""
        if (paint.measureText(text) <= maxWidth) return text
        return TextUtils.ellipsize(text, TextPaint(paint), maxWidth, TextUtils.TruncateAt.END)
            .toString()
    }

    private fun textHeight(paint: Paint): Float =
        paint.fontMetrics.descent - paint.fontMetrics.ascent

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private fun sp(value: Float): Float = value * resources.displayMetrics.scaledDensity

    private companion object {
        val ACTIVE_COLOR = 0xFFFFFFFF.toInt()
        val DIM_COLOR = 0xFFC7D4DE.toInt()
        val NEXT_COLOR = 0xB3D6E4EC.toInt()
        val FOOTER_COLOR = 0x8AD6E4EC.toInt()
        val SHADOW_COLOR = 0xCC000000.toInt()
    }
}
