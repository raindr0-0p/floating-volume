package com.suraj.floatingvolume

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import android.Manifest
import android.provider.Settings
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.*
import android.graphics.Typeface

@Suppress("UsePropertyAccessSyntax")
class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var statusText: TextView

    // Palette
    private val bgColor = Color.rgb(247, 248, 250)
    private val cardColor = Color.WHITE
    private val primaryColor = Color.rgb(37, 99, 235)
    private val primaryDark = Color.rgb(29, 78, 216)
    private val textPrimary = Color.rgb(17, 24, 39)
    private val textSecondary = Color.rgb(107, 114, 128)
    private val dividerColor = Color.rgb(229, 231, 235)

    private val colorNames = arrayOf("Dark", "Black", "Blue", "Purple", "Red", "Green", "White")
    private val colors = intArrayOf(
        Color.rgb(45, 45, 45),
        Color.BLACK,
        Color.rgb(37, 99, 235),
        Color.rgb(124, 58, 237),
        Color.rgb(220, 38, 38),
        Color.rgb(22, 163, 74),
        Color.WHITE
    )

    private val match = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        prefs = getSharedPreferences("bubble_settings", MODE_PRIVATE)

        var startButton: Button? = null
        var stopButton: Button? = null
        var isRunning = false

        // Window background
        window.decorView.background = GradientDrawable().apply {
            setColor(bgColor)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(match, match)
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }

        val scrollView = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(match, match)
            addView(root)
        }

        // ---------- Header ----------
        val headerCard = createCard()
        root.addView(headerCard)

        val title = TextView(this).apply {
            text = "Floating Volume"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        }
        headerCard.addView(title, lp(match, wrap, bottom = 6))

        val subtitle = TextView(this).apply {
            text = "A floating bubble for your volume controls"
            textSize = 14f
            setTextColor(textSecondary)
        }
        headerCard.addView(subtitle, lp(match, wrap))

        // ---------- Controls ----------
        val controlsCard = createCard()
        root.addView(controlsCard)

        val controlsLabel = TextView(this).apply {
            text = "Controls"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        }
        controlsCard.addView(controlsLabel, lp(match, wrap, bottom = 12))

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = lp(match, wrap)
        }

        fun updateButtonStates() {
            if (isRunning) {
                startButton?.background = primaryButtonBg(primaryColor)
                startButton?.setTextColor(Color.WHITE)
                stopButton?.background = outlineButtonBg(primaryColor)
                stopButton?.setTextColor(primaryColor)
            } else {
                startButton?.background = outlineButtonBg(primaryColor)
                startButton?.setTextColor(primaryColor)
                stopButton?.background = primaryButtonBg(primaryColor)
                stopButton?.setTextColor(Color.WHITE)
            }
        }

        startButton = Button(this).apply {
            text = "Start"
            setTextSize(0, 40f)
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = outlineButtonBg(primaryColor)
            setTextColor(primaryColor)
            setOnClickListener {
                isRunning = true
                updateButtonStates()
                startFloatingService()
            }
            layoutParams = lp(0, wrap, right = 8, weight = 1f)
        }

        stopButton = Button(this).apply {
            text = "Stop"
            setTextSize(0, 40f)
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = primaryButtonBg(primaryColor)
            setTextColor(Color.WHITE)
            setOnClickListener {
                isRunning = false
                updateButtonStates()
                stopService(Intent(this@MainActivity, FloatingVolumeService::class.java))
                statusText.text = "Floating bubble stopped"
                statusText.setTextColor(textSecondary)
            }
            layoutParams = lp(0, wrap, left = 8, weight = 1f)
        }

        updateButtonStates()

        buttonRow.addView(startButton)
        buttonRow.addView(stopButton)
        controlsCard.addView(buttonRow)

        statusText = TextView(this).apply {
            text = "Floating bubble stopped"
            textSize = 13f
            setTextColor(textSecondary)
            layoutParams = lp(match, wrap, top = 12)
        }
        controlsCard.addView(statusText)

        // ---------- Appearance ----------
        val appearanceCard = createCard()
        root.addView(appearanceCard)

        val appearanceLabel = TextView(this).apply {
            text = "Appearance"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        }
        appearanceCard.addView(appearanceLabel, lp(match, wrap, bottom = 12))

        // Bubble symbol
        val symbolOptions = listOf(
            "Double note (♫)" to "♫",
            "Single note (♪)" to "♪",
            "Triple note (♬)" to "♬",
            "Speaker (◖))" to "◖))",
            "Sound waves ()))" to ")))",
            "Equalizer (≋)" to "≋"
        )

        val symbolLabel = TextView(this).apply {
            text = "Bubble symbol"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        }
        appearanceCard.addView(symbolLabel, lp(match, wrap, bottom = 6))

        val symbolSpinner = Spinner(this)
        val symbolAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            symbolOptions.map { it.first }
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        symbolSpinner.adapter = symbolAdapter

        val currentSymbol = prefs.getString("bubble_symbol", "♫") ?: "♫"
        symbolSpinner.setSelection(symbolOptions.indexOfFirst { it.second == currentSymbol }.coerceAtLeast(0))

        symbolSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.edit().putString("bubble_symbol", symbolOptions[position].second).apply()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        appearanceCard.addView(symbolSpinner, lp(match, wrap, bottom = 16))

        // Bubble size
        val sizeLabel = addFieldLabel(appearanceCard, "Bubble size")

        val sizeSeekBar = SeekBar(this).apply {
            max = 80
            progress = prefs.getInt("bubble_size", 58).coerceIn(0, 80)
            tint(primaryColor)
        }
        sizeSeekBar.layoutParams = lp(match, wrap, bottom = 6)
        appearanceCard.addView(sizeSeekBar)

        val sizeValue = TextView(this).apply {
            text = "Size: ${sizeSeekBar.progress} dp"
            textSize = 13f
            setTextColor(textSecondary)
            layoutParams = lp(match, wrap, bottom = 16, top = -4)
        }
        appearanceCard.addView(sizeValue)

        sizeSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                sizeValue.text = "Size: $progress dp"
                prefs.edit().putInt("bubble_size", progress).apply()
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })

        // Opacity
        val opacityLabel = addFieldLabel(appearanceCard, "Opacity")

        val opacitySeekBar = SeekBar(this).apply {
            max = 100
            progress = prefs.getInt("bubble_opacity", 100).coerceIn(0, 100)
            tint(primaryColor)
        }
        opacitySeekBar.layoutParams = lp(match, wrap, bottom = 6)
        appearanceCard.addView(opacitySeekBar)

        val opacityValue = TextView(this).apply {
            text = "Opacity: ${opacitySeekBar.progress}%"
            textSize = 13f
            setTextColor(textSecondary)
            layoutParams = lp(match, wrap, bottom = 16, top = -4)
        }
        appearanceCard.addView(opacityValue)

        opacitySeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                opacityValue.text = "Opacity: $progress%"
                prefs.edit().putInt("bubble_opacity", progress).apply()
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })

        // Bubble color
        val colorLabel = addFieldLabel(appearanceCard, "Bubble color")

        val colorSpinner = Spinner(this)
        val colorAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, colorNames).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        colorSpinner.adapter = colorAdapter

        val savedColor = prefs.getInt("bubble_color", colors[0])
        val selectedIndex = colors.indexOf(savedColor).let { if (it < 0) 0 else it }
        colorSpinner.setSelection(selectedIndex)

        colorSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.edit().putInt("bubble_color", colors[position]).apply()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        appearanceCard.addView(colorSpinner, lp(match, wrap))

        // ---------- Behaviour ----------
        val behaviorCard = createCard()
        root.addView(behaviorCard)

        val behaviorLabel = TextView(this).apply {
            text = "Behaviour"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
        }
        behaviorCard.addView(behaviorLabel, lp(match, wrap, bottom = 12))

        val pinCheckBox = CheckBox(this).apply {
            text = "Pin bubble (lock position)"
            isChecked = prefs.getBoolean("bubble_pinned", false)
            setTextColor(textPrimary)
            setTextSize(14f)
            tint(primaryColor)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("bubble_pinned", checked).apply()
            }
            layoutParams = lp(match, wrap, bottom = 8)
        }
        behaviorCard.addView(pinCheckBox)

        val doubleTapCheckBox = CheckBox(this).apply {
            text = "Double tap to close bubble"
            isChecked = prefs.getBoolean("double_tap_close", true)
            setTextColor(textPrimary)
            setTextSize(14f)
            tint(primaryColor)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("double_tap_close", checked).apply()
            }
            layoutParams = lp(match, wrap)
        }
        behaviorCard.addView(doubleTapCheckBox)

        // ---------- Gesture info ----------
        val infoCard = createCard()
        root.addView(infoCard)

        val info = TextView(this).apply {
            text = "Single tap: Open native volume panel\n" +
                "Double tap: Stop floating bubble\n" +
                "Drag: Move bubble (when unpinned)"
            textSize = 13f
            setTextColor(textSecondary)
            setLineSpacing(2f, 1f)
            layoutParams = lp(match, wrap)
        }
        infoCard.addView(info)

        setContentView(scrollView)
    }

    private val permissionRequestCode = 1001

    private fun startFloatingService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                permissionRequestCode
            )
            statusText.text = "Grant notification permission first"
            statusText.setTextColor(Color.rgb(220, 38, 38))
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            statusText.text = "Grant overlay permission first"
            statusText.setTextColor(Color.rgb(220, 38, 38))
            return
        }

        val intent = Intent(this, FloatingVolumeService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        statusText.text = "Floating bubble is active"
        statusText.setTextColor(Color.rgb(22, 163, 74))
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequestCode) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startFloatingService()
            } else {
                statusText.text = "Notification permission required"
                statusText.setTextColor(Color.rgb(220, 38, 38))
            }
        }
    }

    private fun addFieldLabel(parent: LinearLayout, text: String): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimary)
            layoutParams = lp(match, wrap, bottom = 6)
        }.also { parent.addView(it) }
    }

    private fun createCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = lp(match, wrap, bottom = 16)
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = cardBackground()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                outlineProvider = ViewOutlineProvider.BACKGROUND
                clipToOutline = true
                elevation = 2f
            }
        }
    }

    private fun cardBackground(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(cardColor)
            setCornerRadius(dp(14).toFloat())
            setStroke(1, dividerColor)
        }
    }

    private fun primaryButtonBg(color: Int): StateListDrawable {
        val darker = Color.argb(
            Color.alpha(color),
            (Color.red(color) * 0.75f).toInt().coerceAtMost(255),
            (Color.green(color) * 0.75f).toInt().coerceAtMost(255),
            (Color.blue(color) * 0.75f).toInt().coerceAtMost(255)
        )
        val normal = GradientDrawable().apply {
            setColor(color)
            setCornerRadius(dp(10).toFloat())
        }
        val pressed = GradientDrawable().apply {
            setColor(darker)
            setCornerRadius(dp(10).toFloat())
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun outlineButtonBg(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setCornerRadius(dp(10).toFloat())
            setStroke(2, color)
        }
    }

    private fun lp(
        width: Int = wrap,
        height: Int = wrap,
        top: Int = 0,
        bottom: Int = 0,
        left: Int = 0,
        right: Int = 0,
        weight: Float = 0f
    ): LinearLayout.LayoutParams {
        val params = LinearLayout.LayoutParams(width, height)
        if (weight > 0) params.weight = weight
        params.setMargins(left, top, right, bottom)
        return params
    }

    private fun SeekBar.tint(color: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            progressTintList = android.content.res.ColorStateList.valueOf(color)
        }
    }

    private fun CheckBox.tint(color: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            buttonTintList = android.content.res.ColorStateList.valueOf(color)
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
