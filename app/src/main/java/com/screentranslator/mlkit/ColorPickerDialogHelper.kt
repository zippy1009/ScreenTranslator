package com.screentranslator.mlkit

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog

object ColorPickerDialogHelper {

    private val presetColors = listOf(
        Color.rgb(255, 255, 255), // 흰색
        Color.rgb(208, 215, 222), // 연회색
        Color.rgb(22, 24, 28),    // 다크 차콜
        Color.rgb(0, 0, 0),       // 검정
        Color.rgb(255, 235, 59),  // 노랑
        Color.rgb(255, 152, 0),   // 주황
        Color.rgb(244, 67, 54),   // 빨강
        Color.rgb(233, 30, 99),   // 분홍
        Color.rgb(33, 150, 243),  // 파랑
        Color.rgb(0, 188, 212),   // 청록
        Color.rgb(76, 175, 80),   // 초록
        Color.rgb(156, 39, 176)   // 보라
    )

    fun show(
        context: Context,
        title: String,
        initialColor: Int,
        onColorSelected: (Int) -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        var currentColor = OverlayStylePrefs.toOpaqueRgb(initialColor)
        var isUpdating = false

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(8))
        }

        // 미리보기 박스
        val previewBox = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply { bottomMargin = dp(14) }
        }
        root.addView(previewBox)

        // HEX 입력 행
        val hexRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        val hexLabel = TextView(context).apply {
            text = "HEX"
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, dp(12), 0)
        }
        val hexInput = EditText(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            hint = "#FFFFFF"
            isSingleLine = true
            typeface = Typeface.MONOSPACE
            filters = arrayOf(InputFilter.LengthFilter(7))
            setText(OverlayStylePrefs.toHexRgb(currentColor))
        }
        hexRow.addView(hexLabel)
        hexRow.addView(hexInput)
        root.addView(hexRow)

        // 추천 색상 컨테이너 (슬라이더 생성 이후에 스와치 클릭 리스너 연결)
        val presetLabel = TextView(context).apply {
            text = "추천 색상"
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(presetLabel)

        val paletteContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        root.addView(paletteContainer)

        // RGB 슬라이더 생성 헬퍼
        fun createChannelRow(label: String): Triple<LinearLayout, TextView, SeekBar> {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            val valueView = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.WRAP_CONTENT)
                typeface = Typeface.MONOSPACE
                text = "$label 0"
            }
            val seekBar = SeekBar(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                max = 255
            }
            row.addView(valueView)
            row.addView(seekBar)
            return Triple(row, valueView, seekBar)
        }

        val (rRow, rLabel, rSeek) = createChannelRow("R")
        val (gRow, gLabel, gSeek) = createChannelRow("G")
        val (bRow, bLabel, bSeek) = createChannelRow("B")
        root.addView(rRow)
        root.addView(gRow)
        root.addView(bRow)

        fun syncControls(updateHex: Boolean) {
            isUpdating = true
            val r = Color.red(currentColor)
            val g = Color.green(currentColor)
            val b = Color.blue(currentColor)

            previewBox.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(currentColor)
                setStroke(dp(1), Color.argb(140, 128, 128, 128))
            }

            rSeek.progress = r
            gSeek.progress = g
            bSeek.progress = b
            rLabel.text = "R ${r.toString().padStart(3, ' ')}"
            gLabel.text = "G ${g.toString().padStart(3, ' ')}"
            bLabel.text = "B ${b.toString().padStart(3, ' ')}"

            if (updateHex) {
                val hex = OverlayStylePrefs.toHexRgb(currentColor)
                hexInput.setText(hex)
                hexInput.setSelection(hex.length)
            }
            isUpdating = false
        }

        // 추천 색상 스와치 추가
        presetColors.chunked(6).forEach { rowColors ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            rowColors.forEach { preset ->
                val swatch = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply {
                        setMargins(dp(3), 0, dp(3), 0)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(6).toFloat()
                        setColor(preset)
                        setStroke(dp(1), Color.argb(120, 128, 128, 128))
                    }
                    setOnClickListener {
                        currentColor = preset
                        syncControls(true)
                    }
                }
                row.addView(swatch)
            }
            paletteContainer.addView(row)
        }

        val rgbListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || isUpdating) return
                currentColor = Color.rgb(rSeek.progress, gSeek.progress, bSeek.progress)
                syncControls(true)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        }
        rSeek.setOnSeekBarChangeListener(rgbListener)
        gSeek.setOnSeekBarChangeListener(rgbListener)
        bSeek.setOnSeekBarChangeListener(rgbListener)

        hexInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isUpdating) return
                val parsed = OverlayStylePrefs.parseHexRgb(s?.toString().orEmpty()) ?: return
                currentColor = parsed
                syncControls(false)
            }
        })

        syncControls(true)

        val scrollView = ScrollView(context).apply { addView(root) }

        AlertDialog.Builder(context)
            .setTitle(title)
            .setView(scrollView)
            .setPositiveButton("적용") { _, _ ->
                onColorSelected(currentColor)
            }
            .setNegativeButton("취소", null)
            .show()
    }
}
