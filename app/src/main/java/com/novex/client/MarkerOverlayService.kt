package com.novex.client

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

class MarkerOverlayService : Service() {
    private var overlayView: LinearLayout? = null
    private var coordinateLabel: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private lateinit var windowManager: WindowManager

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if (intent?.action == ACTION_STOP) {
            prefs.edit().putBoolean(PREF_ENABLED, false).apply()
            stopSelf()
            return START_NOT_STICKY
        }
        if (!prefs.getBoolean(PREF_ENABLED, false) || !Settings.canDrawOverlays(this)) {
            prefs.edit().putBoolean(PREF_ENABLED, false).apply()
            stopSelf()
            return START_NOT_STICKY
        }

        startAsForegroundService()
        try {
            showOrUpdateOverlay()
        } catch (_: SecurityException) {
            prefs.edit().putBoolean(PREF_ENABLED, false).apply()
            stopSelf()
            return START_NOT_STICKY
        } catch (_: WindowManager.BadTokenException) {
            prefs.edit().putBoolean(PREF_ENABLED, false).apply()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun startAsForegroundService() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        val lang = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString("lang", "ru") ?: "ru"
        val channel = NotificationChannel(
            CHANNEL_ID,
            t(lang, "Плавающая метка NOVEX", "NOVEX калкыма белгиси", "NOVEX floating marker"),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = t(
                lang,
                "Уведомление нужно, пока метка отображается поверх Minecraft",
                "Белги Minecraft үстүндө турганда эскертме керек",
                "Required while the marker is displayed over Minecraft"
            )
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val lang = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString("lang", "ru") ?: "ru"
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_novex_bolt)
            .setContentTitle(t(lang, "Метка NOVEX включена", "NOVEX белгиси күйгүзүлдү", "NOVEX marker is on"))
            .setContentText(
                t(
                    lang,
                    "Координаты вводятся вручную; нажмите × на метке, чтобы скрыть её",
                    "Координаталар кол менен киргизилет; жашыруу үчүн белгидеги × басыңыз",
                    "Coordinates are manual; tap × on the marker to hide it"
                )
            )
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun showOrUpdateOverlay() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val coordinates = prefs.getString(PREF_COORDINATES, "").orEmpty()
        val parts = coordinates.split(",").map { it.trim() }
        if (parts.size != 3 || parts.any { it.toIntOrNull() == null }) {
            prefs.edit().putBoolean(PREF_ENABLED, false).apply()
            stopSelf()
            return
        }

        val markerSize = prefs.getFloat(PREF_SIZE, 1f).coerceIn(0.8f, 1.5f)
        val label = coordinateLabel
        if (label != null) {
            label.text = markerText(coordinates)
            label.textSize = 14f * markerSize
        }

        val currentView = overlayView
        val currentParams = layoutParams
        if (currentView != null && currentParams != null) {
            try {
                windowManager.updateViewLayout(currentView, currentParams)
            } catch (_: IllegalArgumentException) {
                overlayView = null
                coordinateLabel = null
                layoutParams = null
                showOrUpdateOverlay()
            }
            return
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(7), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.argb(238, 18, 22, 34))
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), Color.rgb(155, 117, 255))
            }
            elevation = dp(8).toFloat()
            isClickable = true
        }
        val labelView = TextView(this).apply {
            text = markerText(coordinates)
            setTextColor(Color.WHITE)
            textSize = 14f * markerSize
            setLineSpacing(0f, 1f)
            setPadding(dp(3), 0, dp(8), 0)
            isClickable = false
            contentDescription = t(
                prefs.getString("lang", "ru") ?: "ru",
                "Координаты, введённые вручную",
                "Кол менен киргизилген координаталар",
                "Manually entered coordinates"
            )
        }
        val close = TextView(this).apply {
            text = "×"
            setTextColor(Color.WHITE)
            textSize = 21f
            gravity = Gravity.CENTER
            isClickable = true
            contentDescription = t(
                prefs.getString("lang", "ru") ?: "ru",
                "Выключить метку",
                "Белгини өчүрүү",
                "Turn marker off"
            )
            setPadding(dp(9), 0, dp(5), 0)
            setOnClickListener {
                prefs.edit().putBoolean(PREF_ENABLED, false).apply()
                stopSelf()
            }
        }
        root.addView(
            labelView,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
        root.addView(
            close,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36))
        )

        val x = prefs.getInt(PREF_X, dp(18))
        val y = prefs.getInt(PREF_Y, dp(210))
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }

        attachDragHandler(root, params, prefs)
        windowManager.addView(root, params)
        overlayView = root
        coordinateLabel = labelView
        layoutParams = params
    }

    private fun attachDragHandler(
        view: View,
        params: WindowManager.LayoutParams,
        prefs: android.content.SharedPreferences
    ) {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).roundToInt()
                    params.y = startY + (event.rawY - touchY).roundToInt()
                    try {
                        windowManager.updateViewLayout(view, params)
                    } catch (_: IllegalArgumentException) {
                        return@setOnTouchListener false
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    prefs.edit().putInt(PREF_X, params.x).putInt(PREF_Y, params.y).apply()
                    true
                }

                else -> false
            }
        }
    }

    private fun markerText(coordinates: String): String {
        val lang = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString("lang", "ru") ?: "ru"
        return "◆  $coordinates\nNOVEX • ${
            t(lang, "вручную", "кол менен", "manual")
        }"
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        overlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: IllegalArgumentException) {
                // The window was already removed by the system.
            }
        }
        overlayView = null
        coordinateLabel = null
        layoutParams = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val PREFS_NAME = "novex_settings"
        const val PREF_ENABLED = "overlay_marker_enabled"
        const val PREF_COORDINATES = "overlay_marker_coordinates"
        const val PREF_SIZE = "overlay_marker_size"
        const val PREF_X = "overlay_marker_x"
        const val PREF_Y = "overlay_marker_y"
        const val ACTION_REFRESH = "com.novex.client.action.REFRESH_MARKER"
        const val ACTION_STOP = "com.novex.client.action.STOP_MARKER"
        private const val CHANNEL_ID = "novex_floating_marker"
        private const val NOTIFICATION_ID = 41
    }
}
