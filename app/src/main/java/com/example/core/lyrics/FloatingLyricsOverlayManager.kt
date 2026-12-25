package com.example.core.lyrics

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.R
import kotlin.math.abs

/**
 * Commercial Single-Line Desktop Floating Lyrics Overlay (matching user reference Images 1 & 2):
 *  - Strictly hidden whenever the app is in the foreground; appears seamlessly only on Home screen / other apps
 *  - Single-line crisp lyric display with luminous Soda Mint tint and soft dark shadow (Image 2)
 *  - Pure transparent background by default (zero box, zero buttons, zero obstruction)
 *  - Tap lyric to reveal sleek frosted translucent control card (Image 1):
 *      • Top row: [App Music Note] on left · [Lock] [Close] on right
 *      • Center: Single-line synced lyric (tap again to collapse)
 *      • Bottom row: [Style/Size Gear] on left · [Prev] [Play/Pause] [Next] center · [Favorite Heart] right
 *  - Auto-collapses back to transparent single-line mode after 4.5s of inactivity
 *  - Smooth vertical drag repositioning with persisted Y offset
 */
class FloatingLyricsOverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootFrame: LinearLayout? = null
    private var cardContainer: LinearLayout? = null
    private var topBar: LinearLayout? = null
    private var bottomBar: LinearLayout? = null
    private var lyricText: TextView? = null
    private var playPauseBtn: ImageView? = null
    private var heartBtn: ImageView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var isShowing = false
    private var isLocked = false
    private var isControlsExpanded = false

    private var lastLine = ""
    private var lastIsPlaying = false
    private var lastIsFavorite = false

    // Cycles cleanly via bottom-left gear button (no dead-end control)
    private var stylePresetIndex = 0
    private val stylePresets = listOf(
        Pair(Color.parseColor("#FF9AF5B4"), 18.5f), // Default luminous Soda Mint (matches reference)
        Pair(Color.parseColor("#FFFFFFFF"), 19.5f), // Pure Crisp White
        Pair(Color.parseColor("#FFFFE09E"), 21.0f), // Warm Gold Large
        Pair(Color.parseColor("#FF9AF5B4"), 16.5f)  // Compact Soda Mint
    )

    private val autoCollapseControlsRunnable = Runnable {
        setControlsExpandedInternal(false)
    }

    fun canDrawOverlays(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun applyVisibility(state: FloatingLyricsState, appInForeground: Boolean) {
        mainHandler.post {
            val shouldBeVisible = state.enabled && !appInForeground && canDrawOverlays()
            if (!shouldBeVisible) {
                mainHandler.removeCallbacks(autoCollapseControlsRunnable)
                isControlsExpanded = false
                hideInternal()
                return@post
            }
            if (!isShowing) {
                showInternal(state)
            } else {
                updateLockModeInternal(state.locked)
                if (state.yOffsetPx >= 0) {
                    layoutParams?.let { lp ->
                        if (lp.y != state.yOffsetPx) {
                            lp.y = state.yOffsetPx
                            safeUpdateLayout()
                        }
                    }
                }
            }
        }
    }

    fun updateLyricAndPlayback(line: String, isPlaying: Boolean, isFavorite: Boolean) {
        val lineChanged = line != lastLine
        val playingChanged = isPlaying != lastIsPlaying
        val favChanged = isFavorite != lastIsFavorite
        if (!lineChanged && !playingChanged && !favChanged) return

        lastLine = line
        lastIsPlaying = isPlaying
        lastIsFavorite = isFavorite

        if (!isShowing) return
        mainHandler.post {
            if (lineChanged) {
                lyricText?.text = line
            }
            if (playingChanged) {
                playPauseBtn?.setImageResource(
                    if (isPlaying) R.drawable.ic_overlay_pause else R.drawable.ic_overlay_play
                )
            }
            if (favChanged) {
                heartBtn?.setImageResource(
                    if (isFavorite) R.drawable.ic_overlay_heart_filled else R.drawable.ic_overlay_heart_outline
                )
            }
        }
    }

    fun destroy() {
        mainHandler.post {
            mainHandler.removeCallbacks(autoCollapseControlsRunnable)
            hideInternal()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showInternal(state: FloatingLyricsState) {
        if (isShowing || !canDrawOverlays()) return

        val density = context.resources.displayMetrics.density
        val screenHeight = context.resources.displayMetrics.heightPixels
        val defaultY = if (state.yOffsetPx >= 0) {
            state.yOffsetPx.coerceIn(
                dp(32, density),
                (screenHeight - dp(160, density)).coerceAtLeast(dp(64, density))
            )
        } else {
            (screenHeight * 0.44f).toInt()
        }

        val outerRoot = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16, density), 0, dp(16, density), 0)
        }

        // Unified card container: transparent in normal mode (Image 2), dark translucent card when tapped (Image 1)
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = null
            setPadding(dp(14, density), dp(10, density), dp(14, density), dp(10, density))
        }

        fun makeIconBtn(iconRes: Int, desc: String, sizeDp: Int = 22, onClick: () -> Unit): ImageView {
            return ImageView(context).apply {
                setImageResource(iconRes)
                contentDescription = desc
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                val pad = dp((44 - sizeDp) / 2, density).coerceAtLeast(dp(8, density))
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(dp(44, density), dp(44, density))
                setOnClickListener {
                    resetAutoCollapseTimer()
                    onClick()
                }
            }
        }

        // Top Bar (Image 1): [App Icon] on left, [Lock] & [Close] on right
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }

        val appBtn = makeIconBtn(R.drawable.ic_overlay_app, "打开汽泡音乐", 22) {
            setControlsExpandedInternal(false)
            runCatching {
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(intent)
            }
        }

        val topSpacer = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }

        val lockBtn = makeIconBtn(R.drawable.ic_overlay_lock, "锁定桌面歌词", 20) {
            setControlsExpandedInternal(false)
            updateLockModeInternal(true)
            LiveLyricsBus.notifyLockFromOverlay(true)
        }

        val closeBtn = makeIconBtn(R.drawable.ic_overlay_close, "关闭桌面歌词", 21) {
            hideInternal()
            LiveLyricsBus.notifyClosedFromOverlay()
        }

        topRow.addView(appBtn)
        topRow.addView(topSpacer)
        topRow.addView(lockBtn)
        topRow.addView(closeBtn)

        // Center Single-Line Lyric (Image 2 normal & Image 1 center)
        val (presetColor, presetSizeSp) = stylePresets[stylePresetIndex % stylePresets.size]
        val lineView = TextView(context).apply {
            text = lastLine.ifBlank { "汽泡音乐 · 聆听此刻" }
            setTextColor(presetColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, presetSizeSp)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 1
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            setShadowLayer(10f, 0f, 2f, Color.argb(240, 0, 0, 0))
            setPadding(dp(8, density), dp(8, density), dp(8, density), dp(8, density))
        }

        // Bottom Bar (Image 1): [Settings Gear] left · [Prev] [Play/Pause] [Next] center · [Heart] right
        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }

        val settingsBtn = makeIconBtn(R.drawable.ic_overlay_settings, "切换字体大小与配色", 21) {
            stylePresetIndex = (stylePresetIndex + 1) % stylePresets.size
            val (nextColor, nextSize) = stylePresets[stylePresetIndex]
            lyricText?.setTextColor(nextColor)
            lyricText?.setTextSize(TypedValue.COMPLEX_UNIT_SP, nextSize)
        }

        val leftSpacer = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }

        val prevBtn = makeIconBtn(R.drawable.ic_overlay_prev, "上一首", 24) {
            LiveLyricsBus.notifyPreviousFromOverlay()
        }

        val playBtn = makeIconBtn(
            if (lastIsPlaying) R.drawable.ic_overlay_pause else R.drawable.ic_overlay_play,
            "播放或暂停",
            26
        ) {
            LiveLyricsBus.notifyPlayPauseFromOverlay()
        }

        val nextBtn = makeIconBtn(R.drawable.ic_overlay_next, "下一首", 24) {
            LiveLyricsBus.notifyNextFromOverlay()
        }

        val rightSpacer = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }

        val favBtn = makeIconBtn(
            if (lastIsFavorite) R.drawable.ic_overlay_heart_filled else R.drawable.ic_overlay_heart_outline,
            "收藏红心",
            22
        ) {
            LiveLyricsBus.notifyToggleFavoriteFromOverlay()
        }

        bottomRow.addView(settingsBtn)
        bottomRow.addView(leftSpacer)
        bottomRow.addView(prevBtn)
        bottomRow.addView(playBtn)
        bottomRow.addView(nextBtn)
        bottomRow.addView(rightSpacer)
        bottomRow.addView(favBtn)

        card.addView(
            topRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        card.addView(
            lineView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        card.addView(
            bottomRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        outerRoot.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            computeFlags(state.locked),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = defaultY
        }

        // Smooth vertical drag + tap-to-toggle frosted control card (Image 1 <-> Image 2)
        var initialY = 0
        var touchStartY = 0f
        var touchStartX = 0f
        var hasDragged = false
        val touchSlop = dp(6, density).toFloat()

        val dragAndTapListener = View.OnTouchListener { _, event ->
            if (isLocked) return@OnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    touchStartY = event.rawY
                    touchStartX = event.rawX
                    hasDragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - touchStartY
                    val dx = event.rawX - touchStartX
                    if (abs(dy) > touchSlop || abs(dx) > touchSlop) {
                        hasDragged = true
                    }
                    if (hasDragged) {
                        val maxY = (context.resources.displayMetrics.heightPixels - dp(150, density))
                            .coerceAtLeast(dp(48, density))
                        params.y = (initialY + dy.toInt()).coerceIn(dp(24, density), maxY)
                        safeUpdateLayout()
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (hasDragged) {
                        LiveLyricsBus.notifyPositionFromOverlay(params.y)
                        if (isControlsExpanded) resetAutoCollapseTimer()
                    } else {
                        setControlsExpandedInternal(!isControlsExpanded)
                    }
                    true
                }
                else -> false
            }
        }

        lineView.setOnTouchListener(dragAndTapListener)
        card.setOnTouchListener(dragAndTapListener)

        rootFrame = outerRoot
        cardContainer = card
        topBar = topRow
        bottomBar = bottomRow
        lyricText = lineView
        playPauseBtn = playBtn
        heartBtn = favBtn
        layoutParams = params
        isLocked = state.locked
        isControlsExpanded = false

        runCatching {
            windowManager.addView(outerRoot, params)
            isShowing = true
        }.onFailure {
            clearReferences()
            isShowing = false
        }
    }

    private fun setControlsExpandedInternal(expanded: Boolean) {
        if (!isShowing) return
        val density = context.resources.displayMetrics.density
        isControlsExpanded = expanded && !isLocked
        mainHandler.removeCallbacks(autoCollapseControlsRunnable)

        if (isControlsExpanded) {
            cardContainer?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18, density).toFloat()
                setColor(Color.argb(156, 10, 14, 22))
                setStroke(dp(1, density), Color.argb(36, 255, 255, 255))
            }
            topBar?.visibility = View.VISIBLE
            bottomBar?.visibility = View.VISIBLE
            resetAutoCollapseTimer()
        } else {
            cardContainer?.background = null
            topBar?.visibility = View.GONE
            bottomBar?.visibility = View.GONE
        }
    }

    private fun resetAutoCollapseTimer() {
        mainHandler.removeCallbacks(autoCollapseControlsRunnable)
        if (isControlsExpanded) {
            mainHandler.postDelayed(autoCollapseControlsRunnable, 4500L)
        }
    }

    private fun updateLockModeInternal(locked: Boolean) {
        if (!isShowing) return
        if (isLocked == locked) return
        isLocked = locked
        if (locked) {
            setControlsExpandedInternal(false)
        }
        layoutParams?.let { lp ->
            lp.flags = computeFlags(locked)
            safeUpdateLayout()
        }
    }

    private fun computeFlags(locked: Boolean): Int {
        val base = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        return if (locked) base or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else base
    }

    private fun safeUpdateLayout() {
        val v = rootFrame ?: return
        val lp = layoutParams ?: return
        if (isShowing) {
            runCatching { windowManager.updateViewLayout(v, lp) }
        }
    }

    private fun hideInternal() {
        val v = rootFrame
        if (isShowing && v != null) {
            runCatching { windowManager.removeView(v) }
        }
        isShowing = false
        isControlsExpanded = false
        clearReferences()
    }

    private fun clearReferences() {
        rootFrame = null
        cardContainer = null
        topBar = null
        bottomBar = null
        lyricText = null
        playPauseBtn = null
        heartBtn = null
        layoutParams = null
    }

    private fun dp(value: Int, density: Float): Int = (value * density).toInt()
}
