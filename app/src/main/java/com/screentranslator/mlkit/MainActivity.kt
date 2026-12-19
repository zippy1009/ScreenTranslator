package com.screentranslator.mlkit

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.mlkit.nl.translate.TranslateLanguage

class MainActivity : AppCompatActivity() {

    private lateinit var spinnerSourceLang: Spinner
    private lateinit var spinnerTargetLang: Spinner
    private lateinit var tvStatus: TextView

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

        findViewById<Button>(R.id.btnStartService).setOnClickListener {
            startFlow()
        }

        findViewById<Button>(R.id.btnStopService).setOnClickListener {
            stopService(Intent(this, TranslateOverlayService::class.java))
            Toast.makeText(this, "화면 번역 서비스를 종료했습니다.", Toast.LENGTH_SHORT).show()
        }
    }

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
