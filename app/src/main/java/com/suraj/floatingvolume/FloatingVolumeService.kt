
package com.suraj.floatingvolume

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import kotlin.math.abs

class FloatingVolumeService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var audioManager: AudioManager

    private lateinit var bubble: TextView
    private lateinit var params: WindowManager.LayoutParams

    private var viewAdded = false
    
    private lateinit var prefs: android.content.SharedPreferences

    private var isPinned = false
    private var lastTapTime = 0L
    
    private val tapHandler =
        android.os.Handler(android.os.Looper.getMainLooper())

    private var pendingSingleTap: Runnable? = null

    private val preferenceListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            applyBubbleSettings()
        }

    companion object {
        private const val VISIBLE_CHANNEL_ID =
            "floating_volume_visible"

        private const val NOTIFICATION_ID = 101
    }

    override fun onCreate() {
        super.onCreate()

        prefs = getSharedPreferences(
            "bubble_settings",
            MODE_PRIVATE
        )

        prefs.registerOnSharedPreferenceChangeListener(
            preferenceListener
        )

        createNotificationChannel()

        startForeground(
            NOTIFICATION_ID,
            buildNotification()
        )

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        audioManager =
            getSystemService(AUDIO_SERVICE) as AudioManager

        createBubble()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
    
    private fun handleBubbleTap() {

        val doubleTapEnabled = prefs.getBoolean(
            "double_tap_close",
            true
        )

        if (!doubleTapEnabled) {
            showNativeVolumePanel()
            return
        }

        if (pendingSingleTap != null) {

            tapHandler.removeCallbacks(pendingSingleTap!!)

            pendingSingleTap = null

            stopSelf()

        } else {

            val singleTap = Runnable {
                showNativeVolumePanel()
                pendingSingleTap = null
            }

            pendingSingleTap = singleTap

            tapHandler.postDelayed(singleTap, 250L)
        }
    }    

    // Create the floating button

    private fun createBubble() {

        bubble = TextView(this).apply {

            text = "♫"
            textSize = 27f
            gravity = Gravity.CENTER
            includeFontPadding = false

            setTextColor(Color.WHITE)

            background = GradientDrawable().apply {
                setColor(Color.rgb(35, 35, 35))
                cornerRadius = dp(50).toFloat()
            }

            layoutParams = WindowManager.LayoutParams(
                dp(58),
                dp(58)
            )
        }

        val windowType =
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {

            gravity = Gravity.TOP or Gravity.START

            x = dp(16)
            y = dp(160)
        }

        setupDragging()

        windowManager.addView(bubble, params)

        viewAdded = true
        applyBubbleSettings()
    }
    
    
    private fun applyBubbleSettings() {

        if (!::bubble.isInitialized) return

        val size = prefs.getInt("bubble_size", 58)
            .coerceIn(0, 80)

        val opacity = prefs.getInt("bubble_opacity", 100)
            .coerceIn(0, 100)

        val color = prefs.getInt(
            "bubble_color",
            Color.rgb(45, 45, 45)
        )
        
        val symbol = prefs.getString("bubble_symbol", "♫") ?: "♫"

        bubble.text = symbol
        bubble.gravity = Gravity.CENTER
        bubble.includeFontPadding = false
        bubble.setPadding(0, 0, 0, 0)

        // Symbol occupies approximately 38% of the bubble diameter.
        bubble.setTextSize(
            TypedValue.COMPLEX_UNIT_DIP,
            (size * 0.38f).coerceAtLeast(1f)
        )

        isPinned = prefs.getBoolean(
            "bubble_pinned",
            false
        )

        bubble.background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(size).toFloat()
        }

        bubble.setTextColor(
            if (Color.luminance(color) > 0.6f)
                Color.BLACK
            else
                Color.WHITE
        )

        bubble.alpha = opacity / 100f

        params.width = dp(size)
        params.height = dp(size)

        if (viewAdded) {
            windowManager.updateViewLayout(bubble, params)
        }
    }


    // Show Android's original volume UI without changing volume

    private fun showNativeVolumePanel() {

        audioManager.adjustVolume(
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI
        )
    }

    // Make the bubble draggable

    
    private fun setupDragging() {

        var startX = 0
        var startY = 0

        var downX = 0f
        var downY = 0f

        var isDragging = false

        val touchSlop =
            android.view.ViewConfiguration.get(this).scaledTouchSlop

        bubble.setOnTouchListener { _, event ->

            when (event.action) {

                MotionEvent.ACTION_DOWN -> {

                    startX = params.x
                    startY = params.y

                    downX = event.rawX
                    downY = event.rawY

                    isDragging = false

                    true
                }

                MotionEvent.ACTION_MOVE -> {

                    val dx = event.rawX - downX
                    val dy = event.rawY - downY

                    if (
                        abs(dx) > touchSlop ||
                        abs(dy) > touchSlop
                    ) {
                        isDragging = true
                    }

                    if (isDragging && !isPinned) {

                        val screenWidth =
                            resources.displayMetrics.widthPixels

                        val screenHeight =
                            resources.displayMetrics.heightPixels

                        val size = prefs.getInt("bubble_size", 58)

                        params.x = (startX + dx.toInt())
                            .coerceIn(
                                0,
                                (screenWidth - dp(size)).coerceAtLeast(0)
                            )

                        params.y = (startY + dy.toInt())
                            .coerceAtLeast(0)

                        windowManager.updateViewLayout(
                            bubble,
                            params
                        )
                    }

                    true
                }

                MotionEvent.ACTION_UP -> {

                    if (!isDragging) {
                        handleBubbleTap()
                    }

                    true
                }

                MotionEvent.ACTION_CANCEL -> true

                else -> false
            }
        }
    }


    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    // Notification channel

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                VISIBLE_CHANNEL_ID,
                "Floating Volume Control",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Floating volume control notification"
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    @Suppress("DEPRECATION")
    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, VISIBLE_CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("Floating Volume is active")
            .setContentText("Tap the floating bubble to open volume controls")
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onDestroy() {

        if (viewAdded) {

            windowManager.removeView(bubble)

            viewAdded = false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }


        prefs.unregisterOnSharedPreferenceChangeListener(
            preferenceListener
        )

        pendingSingleTap?.let {
            tapHandler.removeCallbacks(it)
        }

        pendingSingleTap = null

        super.onDestroy()
    }
}
