package com.example.calls

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Real Android SYSTEM_ALERT_WINDOW floating overlay manager.
 * - Automatically shows for BOTH voice and video calls when user leaves the app.
 * - Shows BOTH peer camera/avatar AND local camera/avatar preview.
 * - Tapping the overlay reveals Mute, Camera Toggle, Expand, Hang Up, and Hide controls.
 * - For unlocked incoming calls, shows a compact top pill so it never interrupts gaming.
 */
class CallOverlayManager(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: View? = null
    private var incomingBannerView: View? = null
    private var timerJob: Job? = null
    private var controlsVisible = false

    fun canDrawOverlays(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showActiveCallOverlay(state: ActiveCallState, onDismissOverlay: () -> Unit) {
        if (!canDrawOverlays()) return
        hideActiveCallOverlay()
        hideIncomingCallBanner()

        val density = context.resources.displayMetrics.density
        val dp = { value: Int -> (value * density).toInt() }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EE111B21"))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.parseColor("#00C48C"))
            }
            elevation = dp(10).toFloat()
        }

        // Dual feeds row (Peer + Self camera/avatar!)
        val feedsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val peerBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1F2C34"))
                cornerRadius = dp(12).toFloat()
            }
        }
        val peerAvatar = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            scaleType = ImageView.ScaleType.CENTER_CROP
            val uri = state.peerAvatarUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            if (uri != null) {
                setImageURI(uri)
            } else {
                setImageResource(android.R.drawable.sym_def_app_icon)
            }
        }
        val peerLabel = TextView(context).apply {
            text = state.peerName.ifBlank { state.peerNumber }.take(10)
            setTextColor(Color.WHITE)
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(4), 0, 0)
        }
        val peerCamTag = TextView(context).apply {
            text = if (state.isPeerCameraOn) "Câm. ON" else "Voz"
            setTextColor(Color.parseColor("#00C48C"))
            textSize = 9.5f
        }
        peerBox.addView(peerAvatar)
        peerBox.addView(peerLabel)
        peerBox.addView(peerCamTag)

        val selfBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                setColor(if (state.isVideo) Color.parseColor("#0A5C47") else Color.parseColor("#24343D"))
                cornerRadius = dp(12).toFloat()
            }
        }
        val selfBadge = TextView(context).apply {
            text = if (state.isVideo) "Você\nCâm ON" else "Você\nÁudio"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
        }
        selfBox.addView(selfBadge)

        feedsRow.addView(peerBox, LinearLayout.LayoutParams(dp(74), dp(82)))
        val spacer = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(6), 1)
        }
        feedsRow.addView(spacer)
        feedsRow.addView(selfBox, LinearLayout.LayoutParams(dp(60), dp(82)))

        val statusTimer = TextView(context).apply {
            text = "00:00"
            setTextColor(Color.parseColor("#D8F7EB"))
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }

        // Hidden controls row (appears ONLY when user taps on the overlay!)
        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, dp(8), 0, 0)
        }

        fun makeActionChip(label: String, bgHex: String, onClick: () -> Unit): TextView {
            return TextView(context).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                setPadding(dp(8), dp(6), dp(8), dp(6))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(bgHex))
                    cornerRadius = dp(10).toFloat()
                }
                setOnClickListener { onClick() }
            }
        }

        val muteBtn = makeActionChip(if (state.isMuted) "Som" else "Mudo", "#2A3942") {
            CallCoordinator.toggleMute()
        }
        val camBtn = makeActionChip(if (state.isVideo) "SemCâm" else "Câm", "#2A3942") {
            CallCoordinator.toggleVideo()
        }
        val openBtn = makeActionChip("Abrir", "#0E7A5F") {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("open_call_screen", true)
            }
            context.startActivity(intent)
        }
        val hideBtn = makeActionChip("Ocultar", "#3B4A54") {
            onDismissOverlay()
            hideActiveCallOverlay()
        }
        val endBtn = makeActionChip("Fim", "#E53935") {
            CallCoordinator.hangUp()
        }

        listOf(muteBtn, camBtn, openBtn, hideBtn, endBtn).forEachIndexed { idx, btn ->
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                if (idx > 0) marginStart = dp(4)
            }
            controlsRow.addView(btn, lp)
        }

        root.addView(feedsRow)
        root.addView(statusTimer)
        root.addView(controlsRow)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12)
            y = dp(72)
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (initialTouchX - event.rawX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dx) > dp(4) || kotlin.math.abs(dy) > dp(4)) {
                        moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        runCatching { windowManager.updateViewLayout(root, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        controlsVisible = !controlsVisible
                        controlsRow.visibility = if (controlsVisible) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(root, params)
            overlayView = root
        }

        timerJob?.cancel()
        timerJob = CoroutineScope(Dispatchers.Main).launch {
            while (isActive && overlayView != null) {
                val cur = CallCoordinator.callState.value
                if (!cur.isActiveOrRinging) {
                    hideActiveCallOverlay()
                    break
                }
                val base = if (cur.connectedAtMillis > 0L) cur.connectedAtMillis else cur.startedAtMillis
                val secs = ((System.currentTimeMillis() - base) / 1000L).coerceAtLeast(0L)
                val mm = secs / 60
                val ss = secs % 60
                statusTimer.text = buildString {
                    append("%02d:%02d".format(mm, ss))
                    if (cur.isMuted) append(" • Mudo")
                    if (cur.isScreenSharing) append(" • Tela")
                }
                muteBtn.text = if (cur.isMuted) "Som" else "Mudo"
                camBtn.text = if (cur.isVideo) "SemCâm" else "Câm"
                selfBadge.text = if (cur.isVideo) "Você\nCâm ON" else "Você\nÁudio"
                delay(500L)
            }
        }
    }

    fun showCompactIncomingBanner(state: ActiveCallState) {
        if (!canDrawOverlays()) return
        hideIncomingCallBanner()

        val density = context.resources.displayMetrics.density
        val dp = { value: Int -> (value * density).toInt() }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2111B21"))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.parseColor("#00C48C"))
            }
            elevation = dp(12).toFloat()
        }

        val info = TextView(context).apply {
            val typeStr = if (state.isVideo) "Vídeo" else "Voz"
            text = "$typeStr • ${state.peerName.ifBlank { state.peerNumber }}"
            setTextColor(Color.WHITE)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, dp(10), 0)
        }

        val decline = TextView(context).apply {
            text = "Recusar"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E53935"))
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener {
                hideIncomingCallBanner()
                CallCoordinator.declineIncomingCall()
            }
        }

        val accept = TextView(context).apply {
            text = "Atender"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00C48C"))
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener {
                hideIncomingCallBanner()
                CallCoordinator.acceptIncomingCall()
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra("open_call_screen", true)
                }
                context.startActivity(intent)
            }
        }

        row.addView(info)
        row.addView(decline, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(6) })
        row.addView(accept)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(32)
        }

        runCatching {
            windowManager.addView(row, params)
            incomingBannerView = row
        }
    }

    fun hideActiveCallOverlay() {
        timerJob?.cancel()
        timerJob = null
        controlsVisible = false
        overlayView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        overlayView = null
    }

    fun hideIncomingCallBanner() {
        incomingBannerView?.let { v ->
            runCatching { windowManager.removeView(v) }
        }
        incomingBannerView = null
    }
}
