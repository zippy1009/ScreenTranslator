package com.screentranslator.mlkit

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View

class TranslationOverlayView(context: Context) : View(context) {

    private var blocks: List<TranslatedBlock> = emptyList()
    private var currentStyle: OverlayStyle = OverlayStylePrefs.load(context)

    private val bgPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val borderPaint = Paint().apply {
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val textPaint = TextPaint().apply {
        isAntiAlias = true
    }

    // SharedPreferences는 리스너를 WeakHashMap으로 보관하므로 필드로 유지
    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        post {
            applyStyle(OverlayStylePrefs.load(context))
            invalidate()
        }
    }

    init {
        applyStyle(currentStyle)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyStyle(OverlayStylePrefs.load(context))
        OverlayStylePrefs.registerListener(context, prefListener)
    }

    override fun onDetachedFromWindow() {
        OverlayStylePrefs.unregisterListener(context, prefListener)
        super.onDetachedFromWindow()
    }

    private fun applyStyle(style: OverlayStyle) {
        currentStyle = style
        val density = resources.displayMetrics.density
        bgPaint.color = style.bgColorWithAlpha()
        borderPaint.color = style.borderColorWithAlpha()
        borderPaint.strokeWidth = style.borderWidthDp * density
        textPaint.color = style.textColor
    }

    fun updateBlocks(newBlocks: List<TranslatedBlock>) {
        applyStyle(OverlayStylePrefs.load(context))
        blocks = newBlocks
        visibility = VISIBLE
        invalidate()
    }

    fun clear() {
        blocks = emptyList()
        visibility = GONE
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val strokePx = borderPaint.strokeWidth
        val padH = (8f * density) + (strokePx * 0.5f)
        val padV = (4f * density) + (strokePx * 0.5f)
        val cornerRadius = 8f * density

        val drawBg = currentStyle.bgAlpha > 0
        val drawBorder = currentStyle.borderWidthDp > 0f && currentStyle.borderAlpha > 0

        for (block in blocks) {
            val rect = block.boundingBox
            val availableWidth = (rect.width() - (padH * 2)).toInt().coerceAtLeast((80 * density).toInt())

            // 박스 크기에 맞게 글자 크기 자동 조절
            var fontSize = 15f * density
            var layout: StaticLayout
            while (true) {
                textPaint.textSize = fontSize
                layout = StaticLayout.Builder
                    .obtain(block.translatedText, 0, block.translatedText.length, textPaint, availableWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(false)
                    .build()

                if (layout.height <= rect.height() + 12 * density || fontSize <= 10f * density) {
                    break
                }
                fontSize -= 1f * density
            }

            val boxLeft = rect.left.toFloat()
            val boxTop = rect.top.toFloat()
            val boxRight = maxOf(rect.right.toFloat(), boxLeft + availableWidth + padH * 2)
            val boxBottom = maxOf(rect.bottom.toFloat(), boxTop + layout.height + padV * 2)

            val drawRect = RectF(boxLeft, boxTop, boxRight, boxBottom)
            if (drawBg) {
                canvas.drawRoundRect(drawRect, cornerRadius, cornerRadius, bgPaint)
            }
            if (drawBorder) {
                val halfStroke = strokePx / 2f
                val borderRect = RectF(
                    drawRect.left + halfStroke,
                    drawRect.top + halfStroke,
                    drawRect.right - halfStroke,
                    drawRect.bottom - halfStroke
                )
                val innerRadius = (cornerRadius - halfStroke).coerceAtLeast(0f)
                canvas.drawRoundRect(borderRect, innerRadius, innerRadius, borderPaint)
            }

            canvas.save()
            canvas.translate(boxLeft + padH, boxTop + padV)
            layout.draw(canvas)
            canvas.restore()
        }
    }
}
