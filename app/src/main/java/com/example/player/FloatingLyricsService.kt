package com.example.player

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.example.LingYingApplication
import com.example.model.FloatingLyricsConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingLyricsService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var primaryLyricView: TextView? = null
    private var secondaryLyricView: TextView? = null
    private var controlsRow: LinearLayout? = null
    private var playPauseBtn: ImageButton? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var controlsVisible = false
    private var lastAppliedBgAlpha = -1f

    private data class OverlayRenderSnapshot(
        val lineText: String,
        val subText: String?,
        val isPlaying: Boolean,
        val config: FloatingLyricsConfig
    )

    private val colorPresets = intArrayOf(
        Color.parseColor("#F8FAFF"), // 冰川白
        Color.parseColor("#FFD166"), // 曜金琥珀
        Color.parseColor("#74C0FC"), // 蔚蓝光影
        Color.parseColor("#63E6BE")  // 薄荷青
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        setupOverlayWindow()
        observePlaybackAndConfig()
    }

    private fun setupOverlayWindow() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(110)
        }
        layoutParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
            background = createPillBackground(0.72f)
        }

        val primaryText = TextView(this).apply {
            text = "聆影 · 桌面同步歌词"
            setTextColor(colorPresets[0])
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 2
            setShadowLayer(4f, 0f, 1.5f, Color.argb(180, 0, 0, 0))
        }

        val secondaryText = TextView(this).apply {
            text = ""
            setTextColor(Color.argb(210, 226, 232, 240))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            gravity = Gravity.CENTER
            maxLines = 1
            visibility = View.GONE
            setPadding(0, dp(3), 0, 0)
        }

        val coordinator = (application as LingYingApplication).container.playbackCoordinator

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, dp(8), 0, 0)
        }

        val prevBtn = createControlBtn(android.R.drawable.ic_media_previous, "上一首") {
            coordinator.skipPrevious()
        }
        val ppBtn = createControlBtn(android.R.drawable.ic_media_pause, "播放暂停") {
            coordinator.togglePlayPause()
        }
        val nextBtn = createControlBtn(android.R.drawable.ic_media_next, "下一首") {
            coordinator.skipNext()
        }
        val lockBtn = createControlBtn(android.R.drawable.ic_lock_lock, "锁定悬浮歌词") {
            coordinator.updateFloatingLyricsStyle { it.copy(locked = true) }
            controlsVisible = false
            controls.visibility = View.GONE
        }
        val closeBtn = createControlBtn(android.R.drawable.ic_menu_close_clear_cancel, "关闭桌面歌词") {
            coordinator.setDesktopFloatingLyrics(false)
            stopSelf()
        }

        controls.addView(prevBtn)
        controls.addView(ppBtn)
        controls.addView(nextBtn)
        controls.addView(lockBtn)
        controls.addView(closeBtn)

        container.addView(primaryText)
        container.addView(secondaryText)
        container.addView(controls)

        val outerWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), 0, dp(20), 0)
            addView(
                container,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        var initialY = 0
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            val currentParams = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = currentParams.y
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dy) > dp(4)) {
                        moved = true
                        currentParams.y = (initialY + dy).coerceAtLeast(dp(24))
                        runCatching { wm.updateViewLayout(outerWrapper, currentParams) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        controlsVisible = !controlsVisible
                        controls.visibility = if (controlsVisible) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        rootContainer = outerWrapper
        primaryLyricView = primaryText
        secondaryLyricView = secondaryText
        controlsRow = controls
        playPauseBtn = ppBtn

        runCatching { wm.addView(outerWrapper, params) }
    }

    private fun observePlaybackAndConfig() {
        val coordinator = (application as LingYingApplication).container.playbackCoordinator
        serviceScope.launch {
            combine(coordinator.state, coordinator.floatingConfig) { playback, config ->
                val lineText = playback.currentLyricText.ifBlank {
                    playback.currentTrack?.let { "${it.title} - ${it.artist}" } ?: "聆影 · 暂无播放曲目"
                }
                val subText = playback.currentLyricTranslation
                    ?: playback.lyrics.lines.getOrNull(playback.activeLyricIndex + 1)?.text
                OverlayRenderSnapshot(
                    lineText = lineText,
                    subText = subText,
                    isPlaying = playback.isPlaying,
                    config = config
                )
            }.distinctUntilChanged().collect { snap ->
                val config = snap.config
                primaryLyricView?.apply {
                    text = snap.lineText
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, config.fontSizeSp.coerceIn(12f, 26f))
                    val presetIdx = config.colorPreset.coerceIn(0, colorPresets.lastIndex)
                    setTextColor(colorPresets[presetIdx])
                }
                secondaryLyricView?.apply {
                    if (!snap.subText.isNullOrBlank()) {
                        text = snap.subText
                        visibility = View.VISIBLE
                    } else {
                        visibility = View.GONE
                    }
                }
                playPauseBtn?.setImageResource(
                    if (snap.isPlaying) android.R.drawable.ic_media_pause
                    else android.R.drawable.ic_media_play
                )
                applyOverlayConfig(config)
            }
        }
    }

    private fun applyOverlayConfig(config: FloatingLyricsConfig) {
        val outer = rootContainer ?: return
        val inner = outer.getChildAt(0) ?: return
        if (abs(config.bgAlpha - lastAppliedBgAlpha) > 0.005f) {
            lastAppliedBgAlpha = config.bgAlpha
            inner.background = createPillBackground(config.bgAlpha)
        }
        val params = layoutParams ?: return
        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        val desiredFlags = if (config.locked) {
            baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            baseFlags
        }
        if (params.flags != desiredFlags) {
            params.flags = desiredFlags
            if (config.locked) {
                controlsVisible = false
                controlsRow?.visibility = View.GONE
            }
            runCatching { windowManager?.updateViewLayout(outer, params) }
        }
    }

    private fun createPillBackground(alphaFraction: Float): GradientDrawable {
        val alphaInt = (alphaFraction.coerceIn(0.15f, 0.95f) * 255).toInt()
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            setColor(Color.argb(alphaInt, 16, 22, 36))
            setStroke(dp(1), Color.argb(70, 140, 175, 255))
        }
    }

    private fun createControlBtn(iconRes: Int, description: String, onClick: () -> Unit): ImageButton {
        return ImageButton(this).apply {
            setImageResource(iconRes)
            contentDescription = description
            setColorFilter(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        rootContainer?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootContainer = null
        super.onDestroy()
    }
}
