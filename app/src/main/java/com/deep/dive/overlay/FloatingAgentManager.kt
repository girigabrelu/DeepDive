package com.deep.dive.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import com.deep.dive.agent.AgentSessionSnapshot
import kotlin.math.abs

/**
 * Manages the top-of-screen floating agent card using Android [WindowManager].
 * Supports dragging, hiding without terminating the agent, and real STOP session termination.
 */
class FloatingAgentManager(
    context: Context,
    private val onStopAgent: () -> Unit,
    private val onCancelConfirmation: () -> Unit
) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var overlayView: FloatingAgentView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isHiddenByUser = false

    fun canShowOverlay(): Boolean = Settings.canDrawOverlays(appContext)

    fun show(snapshot: AgentSessionSnapshot, forceResetHidden: Boolean = false) {
        if (forceResetHidden) isHiddenByUser = false
        if (isHiddenByUser || !canShowOverlay()) return

        mainHandler.post {
            if (overlayView == null) {
                createAndAttach(snapshot)
            } else {
                overlayView?.render(snapshot)
            }
        }
    }

    fun update(snapshot: AgentSessionSnapshot) {
        if (isHiddenByUser) return
        mainHandler.post {
            overlayView?.render(snapshot)
        }
    }

    fun hideTemporarily() {
        isHiddenByUser = true
        remove()
    }

    fun remove() {
        mainHandler.post {
            val view = overlayView ?: return@post
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
                // View may already be detached
            } finally {
                overlayView = null
                layoutParams = null
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttach(initialSnapshot: AgentSessionSnapshot) {
        val statusBarHeight = getStatusBarHeight()
        val marginH = dp(14)
        val screenWidth = appContext.resources.displayMetrics.widthPixels

        val params = WindowManager.LayoutParams(
            screenWidth - (marginH * 2),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = statusBarHeight + dp(8)
        }

        val view = FloatingAgentView(
            context = appContext,
            onStopClicked = onStopAgent,
            onDismissClicked = { hideTemporarily() },
            onCancelConfirmationClicked = onCancelConfirmation
        )
        view.render(initialSnapshot)

        // Allow dragging the floating card safely across the screen
        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false

        view.setOnTouchListener { _, event ->
            val currentParams = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = currentParams.x
                    initialY = currentParams.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        isDragging = true
                        currentParams.x = initialX + dx
                        currentParams.y = (initialY + dy).coerceAtLeast(statusBarHeight)
                        try {
                            windowManager.updateViewLayout(view, currentParams)
                        } catch (_: Exception) {
                            // Ignore detach race
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP -> isDragging
                else -> false
            }
        }

        try {
            windowManager.addView(view, params)
            overlayView = view
            layoutParams = params
        } catch (_: Exception) {
            overlayView = null
            layoutParams = null
        }
    }

    private fun getStatusBarHeight(): Int {
        val resourceId = appContext.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) appContext.resources.getDimensionPixelSize(resourceId) else dp(24)
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        appContext.resources.displayMetrics
    ).toInt()
}
