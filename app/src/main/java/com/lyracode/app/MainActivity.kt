package com.lyracode.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {

    private val backgroundColor = Color.rgb(11, 10, 18)
    private val panelColor = Color.rgb(25, 22, 36)
    private val purple = Color.rgb(173, 112, 255)
    private val white = Color.WHITE

    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var sendButton: TextView

    private val preferences by lazy {
        getSharedPreferences("lyracode_settings", MODE_PRIVATE)
    }

    private var client: GeminiClient? = null
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )

        buildInterface()

        addMessage(
            "LyraCODE",
            "Привет! Я LyraCODE — твой ИИ-помощник по программированию.\n\nНастрой Gemini API в параметрах, чтобы начать работу."
        )

        refreshClient()
    }

    private fun buildInterface() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setBackgroundColor(panelColor)
        }

        val logo = TextView(this).apply {
            text = "LyraCODE"
            textSize = 25f
            setTextColor(purple)
            typeface = Typeface.DEFAULT_BOLD
        }

        val settings = TextView(this).apply {
            text = "⚙"
            textSize = 27f
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(dp(14), 0, 0, 0)
            setOnClickListener {
                showSettings()
            }
        }

        header.addView(
            logo,
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        header.addView(settings)

        root.addView(header)

        val subtitle = TextView(this).apply {
            text = "AI CODING ASSISTANT  •  V1.0"
            textSize = 10f
            letterSpacing = 1.5f
            setTextColor(Color.GRAY)
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }

        root.addView(subtitle)

        scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(10), dp(15), dp(15))
        }

        scroll.addView(messages)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                -1,
                0,
                1f
            )
        )

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            setBackgroundColor(panelColor)
        }

        input = EditText(this).apply {
            hint = "Напиши задание..."
            setHintTextColor(Color.GRAY)
            setTextColor(white)
            textSize = 15f
            maxLines = 5
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(panelColor, 18)
        }

        sendButton = TextView(this).apply {
            text = "➤"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(white)
            background = rounded(purple, 18)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener {
                sendMessage()
            }
        }

        bottom.addView(
            input,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        bottom.addView(
            sendButton,
            LinearLayout.LayoutParams(
                -2,
                -2
            ).apply {
                leftMargin = dp(9)
            }
        )

        root.addView(bottom)

        setContentView(root)
    }

    private fun sendMessage() {

        if (busy) return

        val prompt = input.text.toString().trim()

        if (prompt.isEmpty()) return

        val key = preferences.getString("api_key", "") ?: ""

        if (key.isBlank()) {
            Toast.makeText(
                this,
                "Сначала добавь Gemini API Key",
                Toast.LENGTH_LONG
            ).show()

            showSettings()
            return
        }

        val ai = client ?: run {
            refreshClient()
            client
        } ?: return

        input.text.clear()

        addMessage("Ты", prompt)

        addMessage("LyraCODE", "Думаю над ответом...")

        busy = true
        sendButton.alpha = 0.4f

        ai.send(prompt) { answer ->

            runOnUiThread {

                if (messages.childCount > 0) {
                    messages.removeViewAt(
                        messages.childCount - 1
                    )
                }

                addMessage("LyraCODE", answer)

                busy = false
                sendButton.alpha = 1f
            }
        }
    }

    private fun refreshClient() {

        val key = preferences.getString("api_key", "") ?: ""

        val model = preferences.getString(
            "model",
            "gemini-3.8-flash"
        ) ?: "gemini-3.8-flash"

        client = if (key.isNotBlank()) {
            GeminiClient(key, model)
        } else {
            null
        }
    }

    private fun showSettings() {

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }

        val keyInput = EditText(this).apply {
            hint = "Gemini API Key"
            inputType =
                InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD

            setText(
                preferences.getString("api_key", "")
            )
        }

        val modelInput = EditText(this).apply {
            hint = "Название модели"
            setText(
                preferences.getString(
                    "model",
                    "gemini-3.8-flash"
                )
            )
        }

        layout.addView(keyInput)
        layout.addView(modelInput)

        AlertDialog.Builder(this)
            .setTitle("Настройки LyraCODE")
            .setMessage(
                "Подключение Gemini API"
            )
            .setView(layout)
            .setPositiveButton("Сохранить") { _, _ ->

                val key = keyInput.text.toString().trim()
                val model = modelInput.text.toString().trim()

                if (model.isBlank()) {
                    Toast.makeText(
                        this,
                        "Укажи название модели",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                preferences.edit()
                    .putString("api_key", key)
                    .putString("model", model)
                    .apply()

                refreshClient()

                Toast.makeText(
                    this,
                    "Настройки сохранены",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun addMessage(
        sender: String,
        message: String
    ) {

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(
                if (sender == "Ты") {
                    Color.rgb(45, 33, 68)
                } else {
                    panelColor
                },
                18
            )
        }

        val title = TextView(this).apply {
            text = sender
            textSize = 12f
            setTextColor(purple)
            typeface = Typeface.DEFAULT_BOLD
        }

        val body = TextView(this).apply {
            text = message
            textSize = 15f
            setTextColor(white)
            setTextIsSelectable(true)
            setPadding(0, dp(7), 0, 0)
        }

        card.addView(title)
        card.addView(body)

        messages.addView(
            card,
            LinearLayout.LayoutParams(
                -1,
                -2
            ).apply {
                bottomMargin = dp(12)
            }
        )

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun rounded(
        color: Int,
        radius: Int
    ): GradientDrawable {

        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
