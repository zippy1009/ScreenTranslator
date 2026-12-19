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
    private val windowLocation = IntArray(2)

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
        if (width <= 0 || height <= 0 || blocks.isEmpty()) return

        val density = resources.displayMetrics.density
        val padH = currentStyle.paddingHDp * density
        val padV = currentStyle.paddingVDp * density
        val cornerRadius = 8f * density

        val drawBg = currentStyle.bgAlpha > 0
        val drawBorder = currentStyle.borderWidthDp > 0f && currentStyle.borderAlpha > 0
        val strokePx = if (drawBorder) currentStyle.borderWidthDp * density else 0f
        val halfStroke = strokePx / 2f

        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()

        // 오버레이 윈도우가 OS 정책으로 (0, 0)이 아닌 위치에 배치될 경우를 보정
        getLocationOnScreen(windowLocation)
        val winOffsetX = windowLocation[0].toFloat()
        val winOffsetY = windowLocation[1].toFloat()

        for (block in blocks) {
            val rect = block.boundingBox
            if (rect.width() <= 0 || rect.height() <= 0) continue

            val localLeft = rect.left.toFloat() - winOffsetX
            val localTop = rect.top.toFloat() - winOffsetY
            val localRight = rect.right.toFloat() - winOffsetX
            val localBottom = rect.bottom.toFloat() - winOffsetY

            // 1. 텍스트 레이아웃 폭·폰트 크기 계산 (패딩·테두리 값과 완전히 분리)
            val availableWidth = rect.width().coerceAtLeast((24f * density).toInt())

            var fontSize = 15f * density
            val minFontSize = 10f * density
            var layout: StaticLayout
            while (true) {
                textPaint.textSize = fontSize
                layout = StaticLayout.Builder
                    .obtain(block.translatedText, 0, block.translatedText.length, textPaint, availableWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(false)
                    .build()

                if (layout.height <= rect.height() + 8f * density || fontSize <= minFontSize) {
                    break
                }
                fontSize -= 1f * density
            }

            // StaticLayout.width는 요청 폭이므로 실제 그려지는 최대 줄 폭을 별도 계산
            var actualTextWidth = 0f
            for (i in 0 until layout.lineCount) {
                val lineW = layout.getLineWidth(i)
                if (lineW > actualTextWidth) {
                    actualTextWidth = lineW
                }
            }

            // 텍스트 위치 고정: 가로는 원본 rect.left, 세로는 원본 rect 중앙 정렬 (패딩·테두리 무관)
            val textLeft = localLeft.coerceIn(0f, (viewWidth - actualTextWidth).coerceAtLeast(0f))
            val textTop = (localTop + (rect.height() - layout.height) / 2f)
                .coerceIn(0f, (viewHeight - layout.height).coerceAtLeast(0f))

            // 2. 원문 박스와 실제 번역 텍스트를 모두 덮는 기준 영역(contentRect)
            val contentLeft = minOf(localLeft, textLeft)
            val contentTop = minOf(localTop, textTop)
            val contentRight = maxOf(localRight, textLeft + actualTextWidth)
            val contentBottom = maxOf(localBottom, textTop + layout.height)

            // 3. 배경 박스는 contentRect 바깥쪽으로만 padding만큼 확장 (화면 끝에서는 클램핑만 수행해 글자 좌표 유지)
            val bgRect = RectF(
                (contentLeft - padH).coerceAtLeast(0f),
                (contentTop - padV).coerceAtLeast(0f),
                (contentRight + padH).coerceAtMost(viewWidth),
                (contentBottom + padV).coerceAtMost(viewHeight)
            )

            if (drawBg && bgRect.left < bgRect.right && bgRect.top < bgRect.bottom) {
                canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, bgPaint)
            }

            // 4. 테두리(Border)는 bgRect 바깥쪽으로 그려 반투명 배경·텍스트를 침범하지 않음
            if (drawBorder) {
                val borderRect = RectF(
                    (bgRect.left - halfStroke).coerceAtLeast(halfStroke),
                    (bgRect.top - halfStroke).coerceAtLeast(halfStroke),
                    (bgRect.right + halfStroke).coerceAtMost((viewWidth - halfStroke).coerceAtLeast(halfStroke)),
                    (bgRect.bottom + halfStroke).coerceAtMost((viewHeight - halfStroke).coerceAtLeast(halfStroke))
                )
                if (borderRect.left < borderRect.right && borderRect.top < borderRect.bottom) {
                    val borderRadius = cornerRadius + halfStroke
                    canvas.drawRoundRect(borderRect, borderRadius, borderRadius, borderPaint)
                }
            }

            canvas.save()
            canvas.translate(textLeft, textTop)
            layout.draw(canvas)
            canvas.restore()
        }
    }
}
