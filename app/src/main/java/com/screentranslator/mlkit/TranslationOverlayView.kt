package com.screentranslator.mlkit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View

class TranslationOverlayView(context: Context) : View(context) {

    private var blocks: List<TranslatedBlock> = emptyList()

    private val bgPaint = Paint().apply {
        color = Color.argb(225, 22, 24, 28)
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val borderPaint = Paint().apply {
        color = Color.argb(140, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2f
        isAntiAlias = true
    }

    private val textPaint = TextPaint().apply {
        color = Color.WHITE
        isAntiAlias = true
    }

    fun updateBlocks(newBlocks: List<TranslatedBlock>) {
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
        val padH = 8f * density
        val padV = 4f * density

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
            canvas.drawRoundRect(drawRect, 8f * density, 8f * density, bgPaint)
            canvas.drawRoundRect(drawRect, 8f * density, 8f * density, borderPaint)

            canvas.save()
            canvas.translate(boxLeft + padH, boxTop + padV)
            layout.draw(canvas)
            canvas.restore()
        }
    }
}
