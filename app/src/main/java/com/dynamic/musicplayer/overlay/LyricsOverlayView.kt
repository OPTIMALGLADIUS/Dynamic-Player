package com.dynamic.musicplayer.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.View

class LyricsOverlayView(context: Context) : View(context) {

    private var content = OverlayContent()
    private var fontScale = 1f

    private var activeText = ""
    private var activeLayout: StaticLayout? = null
    private var wordCharStarts = IntArray(0)
    private var footerText = ""
    private var layoutWidth = 0f

    private val layoutPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = ACTIVE_COLOR
        setShadowLayer(dp(6f), 0f, dp(2f), SHADOW_COLOR)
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
        layoutWidth = (width - dp(40f)).coerceAtLeast(dp(80f))

        layoutPaint.textSize = sp(24f * fontScale)

        val words = content.words
        activeText = if (words.isNotEmpty()) {
            words.joinToString(" ") { it.text }
        } else {
            content.current
        }

        wordCharStarts = IntArray(words.size)
        var cursor = 0
        words.forEachIndexed { index, word ->
            wordCharStarts[index] = cursor
            cursor += word.text.length
            if (index < words.lastIndex) cursor += 1
        }

        activeLayout = if (activeText.isEmpty()) {
            null
        } else {
            StaticLayout.Builder.obtain(
                activeText,
                0,
                activeText.length,
                layoutPaint,
                layoutWidth.toInt(),
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setLineSpacing(0f, 1f)
                .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .setMaxLines(MAX_LINES)
                .build()
        }

        footerPaint.textSize = sp(11f * fontScale)
        footerText = ellipsize(content.footer, footerPaint, layoutWidth)

        var height = dp(12f) + (activeLayout?.height ?: 0)
        if (footerText.isNotEmpty()) height += dp(4f) + textHeight(footerPaint)
        height += dp(12f)

        setMeasuredDimension(width, resolveSize(height.toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val widthPx = width.toFloat()
        val radius = dp(18f)
        canvas.drawRoundRect(0f, 0f, widthPx, height.toFloat(), radius, radius, backgroundPaint)

        val originX = (widthPx - layoutWidth) / 2f
        var bottom = dp(12f)

        val layout = activeLayout
        if (layout != null) {
            if (content.words.isNotEmpty()) {
                layoutPaint.color = DIM_COLOR
                canvas.save()
                canvas.translate(originX, bottom)
                layout.draw(canvas)
                canvas.restore()

                val fillPath = buildFillPath(layout, originX, bottom)
                if (fillPath != null && !fillPath.isEmpty) {
                    canvas.save()
                    canvas.clipPath(fillPath)
                    layoutPaint.color = ACTIVE_COLOR
                    canvas.translate(originX, bottom)
                    layout.draw(canvas)
                    canvas.restore()
                }
            } else {
                layoutPaint.color = ACTIVE_COLOR
                canvas.save()
                canvas.translate(originX, bottom)
                layout.draw(canvas)
                canvas.restore()
            }
            bottom += layout.height
        }

        if (footerText.isNotEmpty()) {
            bottom += dp(4f)
            val baseline = bottom - footerPaint.fontMetrics.ascent
            canvas.drawText(footerText, widthPx / 2f, baseline, footerPaint)
        }
    }

    /**
     * Builds the region of the wrapped line that has already been sung.
     * Completed words are filled fully and the current word fills smoothly.
     */
    private fun buildFillPath(layout: Layout, originX: Float, originY: Float): Path? {
        val words = content.words
        if (words.isEmpty() || wordCharStarts.size != words.size) return null

        var fillOffset = 0
        var partialWord = -1
        var partialProgress = 0f

        for (index in words.indices) {
            val progress = words[index].progress.coerceIn(0f, 1f)
            if (progress >= 1f) {
                fillOffset = if (index < words.lastIndex) {
                    wordCharStarts[index + 1]
                } else {
                    activeText.length
                }
            } else {
                if (progress > 0f) {
                    partialWord = index
                    partialProgress = progress
                }
                break
            }
        }

        val path = Path()

        if (partialWord >= 0) {
            val start = wordCharStarts[partialWord]
            val end = start + words[partialWord].text.length
            val startLine = layout.getLineForOffset(start)
            val endLine = layout.getLineForOffset(end)
            addLinesAbove(path, layout, originX, originY, startLine)

            val x = if (startLine == endLine) {
                val xStart = layout.getPrimaryHorizontal(start)
                val xEnd = layout.getPrimaryHorizontal(end)
                xStart + (xEnd - xStart) * partialProgress
            } else {
                layout.getPrimaryHorizontal(start)
            }
            path.addRect(
                originX,
                originY + layout.getLineTop(startLine),
                originX + x.coerceAtLeast(0f),
                originY + layout.getLineBottom(startLine),
                Path.Direction.CW,
            )
            return path
        }

        if (fillOffset <= 0) return null

        val offset = fillOffset.coerceAtMost(activeText.length)
        val line = layout.getLineForOffset(offset)
        addLinesAbove(path, layout, originX, originY, line)

        val x = layout.getPrimaryHorizontal(offset)
        path.addRect(
            originX,
            originY + layout.getLineTop(line),
            originX + x,
            originY + layout.getLineBottom(line),
            Path.Direction.CW,
        )
        return path
    }

    private fun addLinesAbove(
        path: Path,
        layout: Layout,
        originX: Float,
        originY: Float,
        line: Int,
    ) {
        for (index in 0 until line) {
            path.addRect(
                originX,
                originY + layout.getLineTop(index),
                originX + layoutWidth,
                originY + layout.getLineBottom(index),
                Path.Direction.CW,
            )
        }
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
        const val MAX_LINES = 6
        val ACTIVE_COLOR = 0xFFFFFFFF.toInt()
        val DIM_COLOR = 0xFFC7D4DE.toInt()
        val FOOTER_COLOR = 0x8AD6E4EC.toInt()
        val SHADOW_COLOR = 0xCC000000.toInt()
    }
}
