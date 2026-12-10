package com.optimalgladius.dynamicplayer.overlay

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
            newContent.footer != content.footer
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
        activeText = fitText(currentText(), activePaint, maxTextWidth, sp(13f))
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

        canvas.drawText(text, widthPx / 2f, baseline, dimPaint)

        val progress = content.progress.coerceIn(0f, 1f)
        if (progress > 0f) {
            canvas.save()
            canvas.clipRect(
                textLeft,
                baseline + activePaint.fontMetrics.ascent - dp(2f),
                textLeft + textWidth * progress,
                baseline + activePaint.fontMetrics.descent + dp(2f),
            )
            canvas.drawText(text, widthPx / 2f, baseline, activePaint)
            canvas.restore()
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

    private fun currentText(): String = content.current.ifBlank { "♪" }

    private fun fitText(text: String, paint: Paint, maxWidth: Float, minSize: Float): String {
        if (text.isBlank()) return ""
        if (paint.measureText(text) <= maxWidth) return text

        val originalSize = paint.textSize
        paint.textSize = max(minSize, originalSize * maxWidth / paint.measureText(text))
        if (paint.measureText(text) <= maxWidth) return text

        return TextUtils.ellipsize(text, TextPaint(paint), maxWidth, TextUtils.TruncateAt.END)
            .toString()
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
