package com.novex.client

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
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
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

class MarkerOverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var overlayRoot: LinearLayout? = null
    private var menuPanel: LinearLayout? = null
    private var menuScrollView: ScrollView? = null
    private var floatingButton: ImageView? = null
    private var coordinateLabel: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val colorSwatches = mutableListOf<Pair<Int, TextView>>()
    private val seekBars = mutableListOf<SeekBar>()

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
        val lang = language()
        val channel = NotificationChannel(
            CHANNEL_ID,
            t(lang, "Меню NOVEX поверх игры", "NOVEX менюсу оюндун үстүндө", "NOVEX in-game menu"),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = t(
                lang,
                "Уведомление отображается, пока плавающее меню NOVEX включено",
                "NOVEX калкыма менюсу күйүп турганда эскертме көрсөтүлөт",
                "Shown while the NOVEX floating menu is enabled"
            )
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val lang = language()
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_novex_bolt)
            .setContentTitle(t(lang, "Меню NOVEX включено", "NOVEX менюсу күйгүзүлдү", "NOVEX menu is on"))
            .setContentText(
                t(
                    lang,
                    "Нажмите круглую кнопку N поверх Minecraft",
                    "Minecraft үстүндөгү тегерек N баскычын басыңыз",
                    "Tap the floating N button over Minecraft"
                )
            )
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun showOrUpdateOverlay() {
        val current = overlayRoot
        if (current != null) {
            resizeBubble(
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .getFloat(PREF_SIZE, 1f)
                    .coerceIn(0.8f, 1.5f)
            )
            coordinateLabel?.text = coordinateText()
            coordinateLabel?.visibility = if (
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getBoolean(PREF_COORD_VISIBLE, false)
            ) View.VISIBLE else View.GONE
            updateMenuAppearance()
            return
        }

        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            setBackgroundColor(Color.TRANSPARENT)
        }
        val buttonScale = prefs.getFloat(PREF_SIZE, 1f).coerceIn(0.8f, 1.5f)
        val buttonSizeDp = (58f * buttonScale).roundToInt()
        val bubble = ImageView(this).apply {
            setImageResource(R.drawable.ic_novex_bolt)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = t(language(), "Открыть меню NOVEX", "NOVEX менюсун ачуу", "Open NOVEX menu")
            isClickable = true
            val padding = dp((10f * buttonScale).roundToInt())
            setPadding(padding, padding, padding, padding)
        }
        val panel = createMenuPanel(prefs)
        panel.visibility = View.GONE
        root.addView(
            bubble,
            LinearLayout.LayoutParams(dp(buttonSizeDp), dp(buttonSizeDp))
        )
        val screenWidthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).roundToInt()
        val menuWidthDp = (screenWidthDp - 24).coerceIn(220, 278)
        val screenHeightDp = (resources.displayMetrics.heightPixels / resources.displayMetrics.density).roundToInt()
        val menuHeightDp = (screenHeightDp * 0.62f)
            .roundToInt()
            .coerceIn(180, 480)
        val scrollView = ScrollView(this).apply {
            visibility = View.GONE
            clipToPadding = false
        }
        scrollView.addView(
            panel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            scrollView,
            LinearLayout.LayoutParams(dp(menuWidthDp), dp(menuHeightDp)).apply {
                topMargin = dp(8)
            }
        )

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
            x = prefs.getInt(PREF_X, dp(18))
            y = prefs.getInt(PREF_Y, dp(210))
        }

        bubble.setOnClickListener {
            setMenuExpanded(panel.visibility != View.VISIBLE)
        }
        attachDragHandler(bubble, params, prefs)
        windowManager.addView(root, params)
        overlayRoot = root
        menuPanel = panel
        menuScrollView = scrollView
        floatingButton = bubble
        layoutParams = params
        updateMenuAppearance()
    }

    private fun createMenuPanel(prefs: android.content.SharedPreferences): LinearLayout {
        val lang = language()
        seekBars.clear()
        colorSwatches.clear()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(11), dp(13), dp(13))
            isClickable = true
        }

        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "NOVEX CLIENT"
            setTextColor(Color.WHITE)
            textSize = 17f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val dismiss = TextView(this).apply {
            text = "×"
            setTextColor(Color.WHITE)
            textSize = 24f
            gravity = Gravity.CENTER
            contentDescription = t(lang, "Свернуть меню", "Менюну жабуу", "Collapse menu")
            setOnClickListener {
                setMenuExpanded(false)
            }
        }
        heading.addView(title, LinearLayout.LayoutParams(0, dp(36), 1f))
        heading.addView(dismiss, LinearLayout.LayoutParams(dp(36), dp(36)))
        panel.addView(heading)

        val subtitle = TextView(this).apply {
            text = t(lang, "МЕНЮ ЛАУНЧЕРА • BEDROCK", "BEDROCK ЛАУНЧЕР МЕНЮСУ", "BEDROCK LAUNCHER MENU")
            setTextColor(Color.LTGRAY)
            textSize = 10f
        }
        panel.addView(subtitle)
        panel.addView(spacer(7))

        panel.addView(createAuctionPanel(lang))
        panel.addView(spacer(8))

        val coordinates = TextView(this).apply {
            text = coordinateText()
            setTextColor(Color.WHITE)
            textSize = 13f
            visibility = if (prefs.getBoolean(PREF_COORD_VISIBLE, false)) View.VISIBLE else View.GONE
        }
        coordinateLabel = coordinates
        panel.addView(coordinates)

        val showCoords = Switch(this).apply {
            text = t(lang, "Показывать ручные координаты", "Кол менен координаталарды көрсөтүү", "Show manual coordinates")
            setTextColor(Color.WHITE)
            textSize = 12f
            isChecked = prefs.getBoolean(PREF_COORD_VISIBLE, false)
            buttonTintList = ColorStateList.valueOf(selectedColor())
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(PREF_COORD_VISIBLE, checked).apply()
                coordinates.visibility = if (checked) View.VISIBLE else View.GONE
            }
        }
        panel.addView(showCoords)
        panel.addView(spacer(5))

        val links = listOf(
            t(lang, "Главная", "Башкы бет", "Home") to 0,
            t(lang, "Команды", "Буйруктар", "Hotkeys") to 2,
            t(lang, "Метки", "Белгилер", "Markers") to 3,
            t(lang, "Ресурсы", "Ресурстар", "Packs") to 4,
            t(lang, "Совместимость", "Шайкештик", "Compatibility") to 5,
            t(lang, "Настройки", "Жөндөөлөр", "Settings") to 6,
            t(lang, "Инструменты", "Куралдар", "Tools") to 9
        )
        links.chunked(2).forEach { rowItems ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            rowItems.forEach { (label, tab) ->
                val action = TextView(this).apply {
                    text = label
                    gravity = Gravity.CENTER
                    textSize = 12f
                    setTextColor(Color.WHITE)
                    setPadding(dp(7), dp(8), dp(7), dp(8))
                    background = roundedBackground(
                        Color.argb(150, 45, 49, 68),
                        selectedColor(),
                        dp(9)
                    )
                    setOnClickListener { openNovexTab(tab) }
                }
                row.addView(
                    action,
                    LinearLayout.LayoutParams(0, dp(37), 1f).apply {
                        marginEnd = dp(5)
                        topMargin = dp(3)
                    }
                )
            }
            panel.addView(row)
        }

        panel.addView(spacer(8))
        addSlider(
            panel,
            t(lang, "Размер кнопки", "Баскычтын өлчөмү", "Button size"),
            prefs.getFloat(PREF_SIZE, 1f).coerceIn(0.8f, 1.5f),
            { (((it - 0.8f) / 0.7f) * 100).roundToInt() },
            { progress -> 0.8f + progress / 100f * 0.7f }
        ) { value ->
            prefs.edit().putFloat(PREF_SIZE, value).apply()
            resizeBubble(value)
        }
        addSlider(
            panel,
            t(lang, "Размытие фона (Android 12+)", "Фонду бүдөмүктөө (Android 12+)", "Background blur (Android 12+)"),
            prefs.getInt(PREF_BLUR, 16).toFloat(),
            { (it / 40f * 100).roundToInt() },
            { it * 0.4f }
        ) { value ->
            prefs.edit().putInt(PREF_BLUR, value.roundToInt()).apply()
            updateMenuAppearance()
        }
        addSlider(
            panel,
            t(lang, "Прозрачность", "Тунуктук", "Opacity"),
            prefs.getInt(PREF_OPACITY, 88).toFloat(),
            { ((it - 40f) / 60f * 100).roundToInt() },
            { 40f + it * 0.6f }
        ) { value ->
            prefs.edit().putInt(PREF_OPACITY, value.roundToInt()).apply()
            updateMenuAppearance()
        }
        panel.addView(spacer(3))
        val colorLabel = TextView(this).apply {
            text = t(lang, "Цвет кнопки и рамки", "Баскычтын жана алкактын түсү", "Button and border color")
            setTextColor(Color.LTGRAY)
            textSize = 11f
        }
        panel.addView(colorLabel)
        val palette = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        COLORS.forEach { color ->
            val swatch = TextView(this).apply {
                contentDescription = String.format("#%06X", 0xFFFFFF and color)
                background = roundedBackground(color, selectedColor(), dp(18))
                setOnClickListener {
                    prefs.edit().putInt(PREF_COLOR, color).apply()
                    updateMenuAppearance()
                }
            }
            colorSwatches.add(color to swatch)
            palette.addView(
                swatch,
                LinearLayout.LayoutParams(dp(25), dp(25)).apply {
                    marginEnd = dp(12)
                    topMargin = dp(7)
                }
            )
        }
        panel.addView(palette)
        panel.addView(spacer(7))

        val disable = TextView(this).apply {
            text = t(lang, "Выключить плавающее меню", "Калкыма менюну өчүрүү", "Turn floating menu off")
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(9), dp(8), dp(9))
            background = roundedBackground(Color.argb(150, 80, 35, 54), selectedColor(), dp(9))
            setOnClickListener {
                prefs.edit().putBoolean(PREF_ENABLED, false).apply()
                stopSelf()
            }
        }
        panel.addView(disable)
        return panel
    }

    private fun createAuctionPanel(lang: String): LinearLayout {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(9), dp(8), dp(9), dp(9))
            background = roundedBackground(Color.argb(120, 35, 38, 54), selectedColor(), dp(12))
        }
        val title = TextView(this).apply {
            text = t(lang, "Аукцион", "Аукцион", "Auction")
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val itemField = EditText(this).apply {
            hint = t(lang, "Название предмета", "Буюмдун аты", "Item name")
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            textSize = 13f
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = roundedBackground(Color.argb(100, 14, 17, 29), selectedColor(), dp(8))
        }
        val pricesField = EditText(this).apply {
            hint = t(lang, "Цены через запятую", "Баалар үтүр менен", "Prices separated by commas")
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            textSize = 13f
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = roundedBackground(Color.argb(100, 14, 17, 29), selectedColor(), dp(8))
        }
        val adjustment = SeekBar(this).apply {
            max = 60
            progressTintList = ColorStateList.valueOf(selectedColor())
            thumbTintList = ColorStateList.valueOf(selectedColor())
        }
        val adjustmentLabel = TextView(this).apply {
            text = t(lang, "Корректировка: 0%", "Түзөтүү: 0%", "Adjustment: 0%")
            setTextColor(Color.LTGRAY)
            textSize = 11f
        }
        adjustment.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                adjustmentLabel.text =
                    "${t(lang, "Корректировка", "Түзөтүү", "Adjustment")}: ${progress - 30}%"
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        val result = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
        }
        val calculate = TextView(this).apply {
            text = t(lang, "Рассчитать и скопировать /ah sell", "Эсептеп, /ah sell көчүрүү", "Calculate & copy /ah sell")
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(dp(8), dp(9), dp(8), dp(9))
            background = roundedBackground(selectedColor(), Color.WHITE, dp(9))
            setOnClickListener { button ->
                val prices = pricesField.text.toString()
                    .split(",", ";", " ", "\n")
                    .mapNotNull { it.trim().toLongOrNull() }
                    .filter { it > 0L }
                    .sorted()
                if (itemField.text.isNullOrBlank() || prices.isEmpty()) {
                    result.text = t(
                        lang,
                        "Введите предмет и хотя бы одну цену",
                        "Буюмду жана жок дегенде бир бааны киргизиңиз",
                        "Enter an item and at least one price"
                    )
                    return@setOnClickListener
                }
                val median = if (prices.size % 2 == 1) {
                    prices[prices.size / 2]
                } else {
                    val low = prices[prices.size / 2 - 1]
                    val high = prices[prices.size / 2]
                    low + (high - low) / 2
                }
                val average = (prices.sumOf { it.toDouble() } / prices.size).roundToLong()
                val recommended = (median * (100L + adjustment.progress - 30) / 100L).coerceAtLeast(1L)
                result.text = "${t(lang, "Медиана", "Медиана", "Median")}: $median\n" +
                    "${t(lang, "Средняя", "Орточо", "Average")}: $average\n" +
                    "${t(lang, "Цена", "Баасы", "Price")}: $recommended"
                val command = "/ah sell $recommended"
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("NOVEX auction command", command))
                itemField.clearFocus()
                pricesField.clearFocus()
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(button.windowToken, 0)
                result.append("\n${t(lang, "Команда скопирована", "Буйрук көчүрүлдү", "Command copied")}")
            }
        }
        section.addView(title)
        section.addView(itemField, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(5) })
        section.addView(pricesField, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(5) })
        section.addView(adjustmentLabel)
        section.addView(adjustment, LinearLayout.LayoutParams(-1, dp(30)))
        section.addView(calculate, LinearLayout.LayoutParams(-1, dp(38)).apply { topMargin = dp(4) })
        section.addView(result, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        return section
    }

    private fun addSlider(
        panel: LinearLayout,
        label: String,
        value: Float,
        toProgress: (Float) -> Int,
        fromProgress: (Int) -> Float,
        onChange: (Float) -> Unit
    ) {
        val title = TextView(this).apply {
            setTextColor(Color.LTGRAY)
            textSize = 11f
            text = "$label: ${value.roundToInt()}"
        }
        val seekBar = SeekBar(this).apply {
            max = 100
            progressTintList = ColorStateList.valueOf(selectedColor())
            thumbTintList = ColorStateList.valueOf(selectedColor())
            progress = toProgress(value).coerceIn(0, max)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val updated = fromProgress(progress)
                    title.text = "$label: ${"%.1f".format(updated)}"
                    if (fromUser) onChange(updated)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        seekBars.add(seekBar)
        panel.addView(title)
        panel.addView(seekBar)
    }

    private fun resizeBubble(scale: Float) {
        val bubble = floatingButton ?: return
        val size = (58f * scale).roundToInt()
        bubble.layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        bubble.setPadding(dp((10f * scale).roundToInt()), dp((10f * scale).roundToInt()), dp((10f * scale).roundToInt()), dp((10f * scale).roundToInt()))
        updateWindow(layoutParams)
    }

    private fun updateMenuAppearance() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val color = selectedColor()
        val opacity = prefs.getInt(PREF_OPACITY, 88).coerceIn(40, 100)
        floatingButton?.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xFF17101F.toInt(), 0xFF070913.toInt())
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2), color)
        }
        menuPanel?.background = roundedBackground(
            Color.argb((opacity * 2.45f).roundToInt().coerceIn(98, 245), 13, 16, 27),
            color,
            dp(16)
        )
        seekBars.forEach { seekBar ->
            seekBar.progressTintList = ColorStateList.valueOf(color)
            seekBar.thumbTintList = ColorStateList.valueOf(color)
        }
        colorSwatches.forEach { (swatchColor, swatch) ->
            swatch.background = roundedBackground(
                swatchColor,
                if (swatchColor == color) Color.WHITE else color,
                dp(18)
            )
        }
        val params = layoutParams ?: return
        val blur = if (menuPanel?.visibility == View.VISIBLE) {
            prefs.getInt(PREF_BLUR, 16).coerceIn(0, 40)
        } else {
            0
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setBlurBehindRadius(blur)
            if (blur > 0) {
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            } else {
                params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            }
        }
        updateWindow(params)
    }

    private fun roundedBackground(color: Int, border: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
            setStroke(dp(1), border)
        }

    private fun brighter(color: Int): Int {
        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)
        return Color.rgb(
            (red + (255 - red) * 0.28f).roundToInt(),
            (green + (255 - green) * 0.28f).roundToInt(),
            (blue + (255 - blue) * 0.28f).roundToInt()
        )
    }

    private fun updateWindow(params: WindowManager.LayoutParams?) {
        val view = overlayRoot ?: return
        val currentParams = params ?: return
        try {
            windowManager.updateViewLayout(view, currentParams)
        } catch (_: IllegalArgumentException) {
            overlayRoot = null
            menuPanel = null
            menuScrollView = null
            floatingButton = null
            coordinateLabel = null
            layoutParams = null
            if (getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getBoolean(PREF_ENABLED, false)) {
                showOrUpdateOverlay()
            }
        }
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
        var dragged = false
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.alpha = 0.78f
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragged = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.rawX - touchX
                    val deltaY = event.rawY - touchY
                    if (abs(deltaX) > touchSlop || abs(deltaY) > touchSlop) dragged = true
                    if (dragged) {
                        params.x = startX + deltaX.roundToInt()
                        params.y = startY + deltaY.roundToInt()
                        try {
                            val root = overlayRoot ?: return@setOnTouchListener false
                            windowManager.updateViewLayout(root, params)
                        } catch (_: IllegalArgumentException) {
                            return@setOnTouchListener false
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    view.alpha = 1f
                    prefs.edit().putInt(PREF_X, params.x).putInt(PREF_Y, params.y).apply()
                    if (!dragged) view.performClick()
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    view.alpha = 1f
                    true
                }
                else -> false
            }
        }
    }

    private fun openNovexTab(tab: Int) {
        setMenuExpanded(false)
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_OPEN_TAB, tab)
        }
        startActivity(intent)
    }

    private fun setMenuExpanded(expanded: Boolean) {
        menuPanel?.visibility = if (expanded) View.VISIBLE else View.GONE
        menuScrollView?.visibility = if (expanded) View.VISIBLE else View.GONE
        layoutParams?.let { params ->
            params.flags = if (expanded) {
                params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            } else {
                params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            }
        }
        if (!expanded) {
            floatingButton?.windowToken?.let { token ->
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(token, 0)
            }
        }
        updateMenuAppearance()
    }

    private fun coordinateText(): String {
        val coords = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            .getString(PREF_COORDINATES, "").orEmpty()
        val lang = language()
        return if (coords.isBlank()) {
            t(lang, "Координаты не заданы", "Координаталар берилген эмес", "Coordinates not set")
        } else {
            "⌖  $coords  •  ${t(lang, "вручную", "кол менен", "manual")}"
        }
    }

    private fun spacer(heightDp: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(heightDp))
    }

    private fun selectedColor(): Int =
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getInt(PREF_COLOR, DEFAULT_COLOR)

    private fun language(): String =
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString("lang", "ru") ?: "ru"

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        overlayRoot?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: IllegalArgumentException) {
                // The window was already removed by the system.
            }
        }
        overlayRoot = null
        menuPanel = null
        menuScrollView = null
        floatingButton = null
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
        const val PREF_COORD_VISIBLE = "overlay_coords_visible"
        const val PREF_SIZE = "overlay_marker_size"
        const val PREF_BLUR = "overlay_menu_blur"
        const val PREF_OPACITY = "overlay_menu_opacity"
        const val PREF_COLOR = "overlay_menu_color"
        const val PREF_X = "overlay_marker_x"
        const val PREF_Y = "overlay_marker_y"
        const val EXTRA_OPEN_TAB = "com.novex.client.OPEN_TAB"
        const val ACTION_REFRESH = "com.novex.client.action.REFRESH_MARKER"
        const val ACTION_STOP = "com.novex.client.action.STOP_MARKER"
        private const val CHANNEL_ID = "novex_floating_marker"
        private const val NOTIFICATION_ID = 41
        private const val DEFAULT_COLOR = 0xFF9B75FF.toInt()
        private val COLORS = intArrayOf(
            DEFAULT_COLOR,
            0xFF258BFF.toInt(),
            0xFFFF4F75.toInt(),
            0xFF26C781.toInt()
        )
    }
}
