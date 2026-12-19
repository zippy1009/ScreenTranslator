package com.screentranslator.mlkit

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View

class SelectionOverlayView(
    context: Context,
    private val onRegionSelected: (Rect) -> Unit,
    private val onCancelled: () -> Unit
) : View(context) {

    private var startX = 0f
    private var startY = 0f
    private var currentX = 0f
    private var currentY = 0f
    private var isSelecting = false

    private val dimColor = Color.argb(135, 0, 0, 0)
    private val borderPaint = Paint().apply {
        color = Color.parseColor("#4DA3FF")
        style = Paint.Style.STROKE
        strokeWidth = 6f
        isAntiAlias = true
    }
    private val guidePaint = Paint().apply {
        color = Color.WHITE
        textSize = 16f * context.resources.displayMetrics.density
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
        setShadowLayer(4f, 0f, 2f, Color.BLACK)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.rawX
                startY = event.rawY
                currentX = startX
                currentY = startY
                isSelecting = true
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                currentX = event.rawX
                currentY = event.rawY
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP -> {
                isSelecting = false
                val rect = buildNormalizedRect()
                visibility = GONE
                invalidate()

                if (rect.width() >= 40 && rect.height() >= 40) {
                    onRegionSelected(rect)
                } else {
                    onCancelled()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun buildNormalizedRect(): Rect {
        return Rect(
            minOf(startX, currentX).toInt(),
            minOf(startY, currentY).toInt(),
            maxOf(startX, currentX).toInt(),
            maxOf(startY, currentY).toInt()
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!isSelecting) {
            canvas.drawColor(dimColor)
            canvas.drawText(
                "번역할 영역을 드래그하세요 (짧게 탭하면 취소)",
                width / 2f,
                140f * resources.displayMetrics.density / 2f + 120f,
                guidePaint
            )
            return
        }

        val rect = buildNormalizedRect()
        canvas.save()
        canvas.clipOutRect(rect)
        canvas.drawColor(dimColor)
        canvas.restore()

        canvas.drawRect(rect, borderPaint)
    }
}
