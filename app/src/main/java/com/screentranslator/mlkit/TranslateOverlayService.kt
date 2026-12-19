package com.screentranslator.mlkit

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.IntentCompat
import com.google.mlkit.nl.translate.TranslateLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TranslateOverlayService : Service() {

    companion object {
        const val ACTION_STOP = "com.screentranslator.mlkit.ACTION_STOP"
        const val EXTRA_RESULT_CODE = "RESULT_CODE"
        const val EXTRA_RESULT_DATA = "RESULT_DATA"
        const val EXTRA_SOURCE_LANG = "SOURCE_LANG"
        const val EXTRA_TARGET_LANG = "TARGET_LANG"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "screen_translate_channel"
    }

    private lateinit var windowManager: WindowManager
    private lateinit var floatingButton: ImageView
    private lateinit var resultOverlay: TranslationOverlayView
    private lateinit var selectionOverlay: SelectionOverlayView

    private var captureManager: ScreenCaptureManager? = null
    private var pipeline: OcrTranslatePipeline? = null
    private var isModelReady = false
    private var isTranslating = false

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: return START_NOT_STICKY
        val data = intent.let {
            IntentCompat.getParcelableExtra(it, EXTRA_RESULT_DATA, Intent::class.java)
        } ?: return START_NOT_STICKY

        val sourceLang = intent.getStringExtra(EXTRA_SOURCE_LANG) ?: TranslateLanguage.ENGLISH
        val targetLang = intent.getStringExtra(EXTRA_TARGET_LANG) ?: TranslateLanguage.KOREAN

        // 기존 세션이 있으면 정리 후 새로 시작
        cleanupSessionOnly()

        val projectionManager = getSystemService(MediaProjectionManager::class.java)
        val projection = projectionManager.getMediaProjection(resultCode, data) ?: return START_NOT_STICKY

        captureManager = ScreenCaptureManager(this, projection) {
            stopSelf()
        }.apply {
            startSession()
        }

        pipeline = OcrTranslatePipeline(sourceLang, targetLang)

        if (!::windowManager.isInitialized) {
            setupOverlays()
        }

        isModelReady = false
        Toast.makeText(this, "번역 언어 모델 준비 중...", Toast.LENGTH_SHORT).show()
        serviceScope.launch {
            try {
                pipeline?.ensureModelDownloaded()
                isModelReady = true
                Toast.makeText(
                    this@TranslateOverlayService,
                    "번역 준비 완료! 플로팅 버튼을 눌러보세요.",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                Toast.makeText(
                    this@TranslateOverlayService,
                    "언어 모델 다운로드 실패: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        return START_NOT_STICKY
    }

    private fun setupOverlays() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val fullScreenParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        // 1. 번역 결과 오버레이
        resultOverlay = TranslationOverlayView(this).apply {
            visibility = View.GONE
            setOnClickListener { clear() }
        }
        windowManager.addView(resultOverlay, fullScreenParams)

        // 2. 영역 지정 오버레이
        selectionOverlay = SelectionOverlayView(
            context = this,
            onRegionSelected = { rect -> triggerTranslation(cropRect = rect) },
            onCancelled = { floatingButton.visibility = View.VISIBLE }
        ).apply {
            visibility = View.GONE
        }
        windowManager.addView(selectionOverlay, fullScreenParams)

        // 3. 플로팅 버튼
        val density = resources.displayMetrics.density
        val btnSize = (54 * density).toInt()
        val btnParams = WindowManager.LayoutParams(
            btnSize,
            btnSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - btnSize - (12 * density).toInt()
            y = (220 * density).toInt()
        }

        val pad = (12 * density).toInt()
        floatingButton = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_search)
            setColorFilter(Color.WHITE)
            setBackgroundResource(R.drawable.bg_floating_btn)
            setPadding(pad, pad, pad, pad)
            setOnTouchListener(
                FloatingTouchListener(
                    context = this@TranslateOverlayService,
                    windowManager = windowManager,
                    params = btnParams,
                    onTap = { triggerTranslation(cropRect = null) },
                    onLongPress = { enterSelectionMode() }
                )
            )
        }
        windowManager.addView(floatingButton, btnParams)
    }

    private fun enterSelectionMode() {
        if (!isModelReady) {
            Toast.makeText(this, "언어 모델을 다운로드 중입니다. 잠시만 기다려 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        floatingButton.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        resultOverlay.clear()
        floatingButton.visibility = View.INVISIBLE
        selectionOverlay.visibility = View.VISIBLE
    }

    private fun triggerTranslation(cropRect: Rect? = null) {
        if (!isModelReady) {
            Toast.makeText(this, "언어 모델을 다운로드 중입니다. 잠시만 기다려 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        if (isTranslating) return

        serviceScope.launch {
            isTranslating = true
            try {
                floatingButton.visibility = View.INVISIBLE
                selectionOverlay.visibility = View.GONE
                resultOverlay.clear()
                delay(120)

                // 프레임 획득 재시도 (화면 갱신 타이밍 보정)
                var bitmap = captureManager?.captureCurrentFrame()
                var retries = 0
                while (bitmap == null && retries < 4) {
                    delay(80)
                    bitmap = captureManager?.captureCurrentFrame()
                    retries++
                }

                floatingButton.visibility = View.VISIBLE

                if (bitmap != null) {
                    try {
                        val results = pipeline?.process(bitmap, cropRect).orEmpty()
                        if (results.isEmpty()) {
                            Toast.makeText(
                                this@TranslateOverlayService,
                                "인식된 텍스트가 없습니다.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            resultOverlay.updateBlocks(results)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                } else {
                    Toast.makeText(
                        this@TranslateOverlayService,
                        "화면을 캡처하지 못했습니다. 다시 시도해 주세요.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (e: Exception) {
                floatingButton.visibility = View.VISIBLE
                Toast.makeText(
                    this@TranslateOverlayService,
                    "번역 오류: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                isTranslating = false
            }
        }
    }

    private fun startForegroundNotification() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "화면 번역 서비스",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val stopIntent = Intent(this, TranslateOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("화면 번역기 실행 중")
            .setContentText("탭: 전체 번역 / 길게 누르기: 영역 번역")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "종료", stopPendingIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun cleanupSessionOnly() {
        captureManager?.release()
        captureManager = null
        pipeline?.close()
        pipeline = null
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        cleanupSessionOnly()
        if (::windowManager.isInitialized) {
            if (::floatingButton.isInitialized && floatingButton.isAttachedToWindow) {
                windowManager.removeView(floatingButton)
            }
            if (::resultOverlay.isInitialized && resultOverlay.isAttachedToWindow) {
                windowManager.removeView(resultOverlay)
            }
            if (::selectionOverlay.isInitialized && selectionOverlay.isAttachedToWindow) {
                windowManager.removeView(selectionOverlay)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
