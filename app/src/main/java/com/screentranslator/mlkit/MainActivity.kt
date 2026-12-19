package com.screentranslator.mlkit

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.mlkit.nl.translate.TranslateLanguage
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var spinnerSourceLang: Spinner
    private lateinit var spinnerTargetLang: Spinner
    private lateinit var tvStatus: TextView

    // 스타일 설정 UI
    private lateinit var tvStylePreview: TextView
    private lateinit var tvTextColorHex: TextView
    private lateinit var viewTextColorSwatch: View
    private lateinit var tvBgColorHex: TextView
    private lateinit var viewBgColorSwatch: View
    private lateinit var tvBgAlphaValue: TextView
    private lateinit var seekBgAlpha: SeekBar
    private lateinit var tvBorderColorHex: TextView
    private lateinit var viewBorderColorSwatch: View
    private lateinit var tvBorderAlphaValue: TextView
    private lateinit var seekBorderAlpha: SeekBar
    private lateinit var tvBorderWidthValue: TextView
    private lateinit var seekBorderWidth: SeekBar
    private lateinit var tvPaddingHValue: TextView
    private lateinit var seekPaddingH: SeekBar
    private lateinit var tvPaddingVValue: TextView
    private lateinit var seekPaddingV: SeekBar

    private lateinit var currentStyle: OverlayStyle

    private val sourceLanguages = listOf(
        "영어 (English)" to TranslateLanguage.ENGLISH,
        "일본어 (Japanese)" to TranslateLanguage.JAPANESE,
        "중국어 (Chinese)" to TranslateLanguage.CHINESE
    )

    private val targetLanguages = listOf(
        "한국어 (Korean)" to TranslateLanguage.KOREAN,
        "영어 (English)" to TranslateLanguage.ENGLISH
    )

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        updateStatusText()
        requestMediaProjectionIfReady()
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val sourceCode = sourceLanguages[spinnerSourceLang.selectedItemPosition].second
            val targetCode = targetLanguages[spinnerTargetLang.selectedItemPosition].second

            val serviceIntent = Intent(this, TranslateOverlayService::class.java).apply {
                putExtra(TranslateOverlayService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(TranslateOverlayService.EXTRA_RESULT_DATA, result.data)
                putExtra(TranslateOverlayService.EXTRA_SOURCE_LANG, sourceCode)
                putExtra(TranslateOverlayService.EXTRA_TARGET_LANG, targetCode)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            moveTaskToBack(true)
        } else {
            Toast.makeText(this, "화면 캡처 권한이 취소되었습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        spinnerSourceLang = findViewById(R.id.spinnerSourceLang)
        spinnerTargetLang = findViewById(R.id.spinnerTargetLang)
        tvStatus = findViewById(R.id.tvStatus)

        spinnerSourceLang.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            sourceLanguages.map { it.first }
        )
        spinnerTargetLang.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            targetLanguages.map { it.first }
        )

        setupStyleControls()

        findViewById<Button>(R.id.btnStartService).setOnClickListener {
            startFlow()
        }

        findViewById<Button>(R.id.btnStopService).setOnClickListener {
            stopService(Intent(this, TranslateOverlayService::class.java))
            Toast.makeText(this, "화면 번역 서비스를 종료했습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupStyleControls() {
        tvStylePreview = findViewById(R.id.tvStylePreview)
        tvTextColorHex = findViewById(R.id.tvTextColorHex)
        viewTextColorSwatch = findViewById(R.id.viewTextColorSwatch)
        tvBgColorHex = findViewById(R.id.tvBgColorHex)
        viewBgColorSwatch = findViewById(R.id.viewBgColorSwatch)
        tvBgAlphaValue = findViewById(R.id.tvBgAlphaValue)
        seekBgAlpha = findViewById(R.id.seekBgAlpha)
        tvBorderColorHex = findViewById(R.id.tvBorderColorHex)
        viewBorderColorSwatch = findViewById(R.id.viewBorderColorSwatch)
        tvBorderAlphaValue = findViewById(R.id.tvBorderAlphaValue)
        seekBorderAlpha = findViewById(R.id.seekBorderAlpha)
        tvBorderWidthValue = findViewById(R.id.tvBorderWidthValue)
        seekBorderWidth = findViewById(R.id.seekBorderWidth)
        tvPaddingHValue = findViewById(R.id.tvPaddingHValue)
        seekPaddingH = findViewById(R.id.seekPaddingH)
        tvPaddingVValue = findViewById(R.id.tvPaddingVValue)
        seekPaddingV = findViewById(R.id.seekPaddingV)

        currentStyle = OverlayStylePrefs.load(this)
        updateStyleUi()

        findViewById<View>(R.id.rowTextColor).setOnClickListener {
            ColorPickerDialogHelper.show(this, "글자 색상 선택", currentStyle.textColor) { color ->
                saveAndApplyStyle(currentStyle.copy(textColor = color))
            }
        }

        findViewById<View>(R.id.rowBgColor).setOnClickListener {
            ColorPickerDialogHelper.show(this, "배경 색상 선택", currentStyle.bgColor) { color ->
                saveAndApplyStyle(currentStyle.copy(bgColor = color))
            }
        }

        findViewById<View>(R.id.rowBorderColor).setOnClickListener {
            ColorPickerDialogHelper.show(this, "테두리(Border) 색상 선택", currentStyle.borderColor) { color ->
                saveAndApplyStyle(currentStyle.copy(borderColor = color))
            }
        }

        seekBgAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                saveAndApplyStyle(currentStyle.copy(bgAlpha = percentToAlpha(progress)))
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        seekBorderAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                saveAndApplyStyle(currentStyle.copy(borderAlpha = percentToAlpha(progress)))
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        seekBorderWidth.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                saveAndApplyStyle(currentStyle.copy(borderWidthDp = progress / 2f))
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        seekPaddingH.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                saveAndApplyStyle(currentStyle.copy(paddingHDp = progress / 2f))
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        seekPaddingV.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                saveAndApplyStyle(currentStyle.copy(paddingVDp = progress / 2f))
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        findViewById<Button>(R.id.btnResetStyle).setOnClickListener {
            currentStyle = OverlayStylePrefs.reset(this)
            updateStyleUi()
            Toast.makeText(this, "기본 스타일로 초기화했습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveAndApplyStyle(newStyle: OverlayStyle) {
        currentStyle = newStyle
        OverlayStylePrefs.save(this, newStyle)
        updateStyleUi()
    }

    private fun updateStyleUi() {
        val density = resources.displayMetrics.density

        tvTextColorHex.text = OverlayStylePrefs.toHexRgb(currentStyle.textColor)
        applySwatch(viewTextColorSwatch, currentStyle.textColor)

        tvBgColorHex.text = OverlayStylePrefs.toHexRgb(currentStyle.bgColor)
        applySwatch(viewBgColorSwatch, currentStyle.bgColor)

        tvBorderColorHex.text = OverlayStylePrefs.toHexRgb(currentStyle.borderColor)
        applySwatch(viewBorderColorSwatch, currentStyle.borderColor)

        val bgPercent = alphaToPercent(currentStyle.bgAlpha)
        tvBgAlphaValue.text = "${bgPercent}%"
        seekBgAlpha.progress = bgPercent

        val borderPercent = alphaToPercent(currentStyle.borderAlpha)
        tvBorderAlphaValue.text = "${borderPercent}%"
        seekBorderAlpha.progress = borderPercent

        val borderWidthDp = currentStyle.borderWidthDp
        tvBorderWidthValue.text = if (borderWidthDp <= 0f) "없음 (0.0dp)" else String.format(Locale.US, "%.1fdp", borderWidthDp)
        seekBorderWidth.progress = (borderWidthDp * 2f).roundToInt().coerceIn(0, 10)

        val paddingHDp = currentStyle.paddingHDp
        tvPaddingHValue.text = String.format(Locale.US, "%.1fdp", paddingHDp)
        seekPaddingH.progress = (paddingHDp * 2f).roundToInt().coerceIn(0, 40)

        val paddingVDp = currentStyle.paddingVDp
        tvPaddingVValue.text = String.format(Locale.US, "%.1fdp", paddingVDp)
        seekPaddingV.progress = (paddingVDp * 2f).roundToInt().coerceIn(0, 40)

        // 실시간 미리보기 반영 (GradientDrawable은 테두리가 안쪽으로 그려지므로 strokePx만큼 패딩 보정)
        val strokePx = if (borderWidthDp > 0f && currentStyle.borderAlpha > 0) {
            (borderWidthDp * density).roundToInt()
        } else {
            0
        }
        val padHPx = (paddingHDp * density).roundToInt()
        val padVPx = (paddingVDp * density).roundToInt()
        tvStylePreview.setPadding(padHPx + strokePx, padVPx + strokePx, padHPx + strokePx, padVPx + strokePx)
        tvStylePreview.setTextColor(currentStyle.textColor)
        tvStylePreview.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = (8f * density) + (strokePx / 2f)
            setColor(currentStyle.bgColorWithAlpha())
            if (strokePx > 0) {
                setStroke(strokePx, currentStyle.borderColorWithAlpha())
            } else {
                setStroke(0, Color.TRANSPARENT)
            }
        }
    }

    private fun applySwatch(view: View, color: Int) {
        val density = resources.displayMetrics.density
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 4f * density
            setColor(color)
            setStroke((1f * density).roundToInt().coerceAtLeast(1), Color.argb(130, 128, 128, 128))
        }
    }

    private fun alphaToPercent(alpha: Int): Int =
        ((alpha / 255f) * 100f).roundToInt().coerceIn(0, 100)

    private fun percentToAlpha(percent: Int): Int =
        ((percent / 100f) * 255f).roundToInt().coerceIn(0, 255)

    override fun onResume() {
        super.onResume()
        updateStatusText()
    }

    private fun updateStatusText() {
        val overlayGranted = Settings.canDrawOverlays(this)
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        tvStatus.text = buildString {
            append("• 다른 앱 위에 표시 권한: ")
            append(if (overlayGranted) "허용됨" else "필요함")
            append("\n• 알림 권한: ")
            append(if (notifGranted) "허용됨" else "권장됨")
        }
    }

    private fun startFlow() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "'다른 앱 위에 표시' 권한을 허용해 주세요.", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        requestMediaProjectionIfReady()
    }

    private fun requestMediaProjectionIfReady() {
        if (!Settings.canDrawOverlays(this)) return
        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        mediaProjectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }
}
