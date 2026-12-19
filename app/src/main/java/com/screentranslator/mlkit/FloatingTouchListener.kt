package com.screentranslator.mlkit

import android.animation.ValueAnimator
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlin.math.abs

class FloatingTouchListener(
    context: Context,
    private val windowManager: WindowManager,
    private val params: WindowManager.LayoutParams,
    private val onTap: () -> Unit,
    private val onLongPress: () -> Unit
) : View.OnTouchListener {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private val handler = Handler(Looper.getMainLooper())

    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isDragging = false
    private var isLongPressed = false

    private val longPressRunnable = Runnable {
        if (!isDragging) {
            isLongPressed = true
            onLongPress()
        }
    }

    override fun onTouch(view: View, event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                initialX = params.x
                initialY = params.y
                initialTouchX = event.rawX
                initialTouchY = event.rawY
                isDragging = false
                isLongPressed = false
                handler.postDelayed(longPressRunnable, longPressTimeout)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - initialTouchX).toInt()
                val dy = (event.rawY - initialTouchY).toInt()

                if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    isDragging = true
                    handler.removeCallbacks(longPressRunnable)
                }

                if (isDragging) {
                    val metrics = view.context.resources.displayMetrics
                    params.x = (initialX + dx).coerceIn(0, metrics.widthPixels - view.width)
                    params.y = (initialY + dy).coerceIn(0, metrics.heightPixels - view.height)
                    windowManager.updateViewLayout(view, params)
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                if (isDragging) {
                    snapToEdge(view)
                } else if (!isLongPressed && event.action == MotionEvent.ACTION_UP) {
                    view.performClick()
                    onTap()
                }
                return true
            }
        }
        return false
    }

    private fun snapToEdge(view: View) {
        val screenWidth = view.context.resources.displayMetrics.widthPixels
        val margin = (8 * view.context.resources.displayMetrics.density).toInt()
        val targetX = if (params.x + view.width / 2 < screenWidth / 2) {
            margin
        } else {
            screenWidth - view.width - margin
        }

        ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 180
            addUpdateListener { anim ->
                if (view.isAttachedToWindow) {
                    params.x = anim.animatedValue as Int
                    windowManager.updateViewLayout(view, params)
                }
            }
            start()
        }
    }
}
