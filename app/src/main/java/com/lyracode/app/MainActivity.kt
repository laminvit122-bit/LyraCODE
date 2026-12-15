
package com.lyracode.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.*
import android.animation.ValueAnimator
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import java.io.ByteArrayOutputStream
import java.util.Locale

class MainActivity : Activity() {

    private val prefs by lazy {
        getSharedPreferences("lyracode_settings", MODE_PRIVATE)
    }

    private var client: GeminiClient? = null
    private var busy = false

    private lateinit var root: LinearLayout
    private lateinit var messages: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var sendButton: ImageView
    private lateinit var thinkingPanel: LinearLayout
    private lateinit var thinkingText: TextView
    private lateinit var mainMoon: MoonView
    private lateinit var emptyPanel: LinearLayout
    private lateinit var effortSpinner: Spinner
    private lateinit var attachmentContainer: LinearLayout

    private val attachments = mutableListOf<LyraAttachment>()

    private val REQUEST_FILE = 4101
    private val REQUEST_PHOTO = 4102
    private val REQUEST_VOICE = 4103

    private val black = Color.rgb(5, 5, 5)
    private val panel = Color.rgb(19, 19, 19)
    private val panelLight = Color.rgb(29, 29, 29)
    private val white = Color.WHITE
    private val grey = Color.rgb(155, 155, 155)

    private val effortValues = listOf("AUTO", "FAST", "BALANCED", "DEEP", "MAX")

    private val effortLabels = listOf(
        "Автоматически",
        "Быстрый",
        "Сбалансированный",
        "Глубокий",
        "Максимальный"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = black
        window.navigationBarColor = black
        window.decorView.systemUiVisibility = 0

        refreshClient()
        buildInterface()
    }

    private fun refreshClient() {
        val key = prefs.getString("api_key", "") ?: ""
        val model = prefs.getString(
            "model",
            "gemini-3.5-flash-lite"
        ) ?: "gemini-3.5-flash-lite"

        client = if (key.isNotBlank()) GeminiClient(key, model) else null
    }

    private fun iconButton(
        icon: Int,
        backgroundColor: Int,
        tint: Int,
        size: Int,
        action: () -> Unit = {}
    ): ImageView {
        return ImageView(this).apply {
            setImageResource(icon)
            setColorFilter(tint)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(backgroundColor, 15)
            layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
            contentDescription = "Кнопка"
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
    }

    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(black)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setBackgroundColor(black)
        }

        val logo = MoonView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        }

        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }

        titleBox.addView(TextView(this).apply {
            text = "LyraCODE"
            textSize = 21f
            setTextColor(white)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })

        titleBox.addView(TextView(this).apply {
            text = "INTELLIGENT SYSTEM"
            textSize = 9f
            letterSpacing = 0.20f
            setTextColor(grey)
        })

        val settingsButton = iconButton(
            R.drawable.ic_settings,
            panel,
            white,
            46
        ) {
            showSettings()
        }

        header.addView(logo)
        header.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(settingsButton)
        root.addView(header)

        root.addView(View(this).apply {
            setBackgroundColor(Color.rgb(35, 35, 35))
        }, LinearLayout.LayoutParams(-1, dp(1)))

        scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val chatContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(15), dp(17), dp(15))
        }

        emptyPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(55), dp(10), dp(35))
        }

        mainMoon = MoonView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(155), dp(155))
        }

        emptyPanel.addView(mainMoon)

        emptyPanel.addView(TextView(this).apply {
            text = "Чем займёмся?"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(white)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(20), 0, dp(8))
        })

        emptyPanel.addView(TextView(this).apply {
            text = "Я готов помочь с программированием,\nидеями и созданием проектов."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(grey)
            setLineSpacing(dp(4).toFloat(), 1f)
        })

        chatContainer.addView(emptyPanel, LinearLayout.LayoutParams(-1, -2))

        messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        chatContainer.addView(messages)
        scroll.addView(chatContainer)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        thinkingPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(10))
            visibility = View.GONE
        }

        val thinkingMoon = MoonView(this).apply {
            thinking = true
            layoutParams = LinearLayout.LayoutParams(dp(35), dp(35))
        }

        thinkingText = TextView(this).apply {
            text = "Обрабатываю запрос..."
            textSize = 13f
            setTextColor(white)
            setPadding(dp(12), 0, 0, 0)
        }

        thinkingPanel.addView(thinkingMoon)
        thinkingPanel.addView(thinkingText)
        root.addView(thinkingPanel)

        val bottomContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(8))
            setBackgroundColor(black)
        }

        bottomContainer.addView(TextView(this).apply {
            text = "РЕЖИМ МЫШЛЕНИЯ"
            textSize = 9f
            letterSpacing = 0.12f
            setTextColor(grey)
            setPadding(dp(4), 0, 0, dp(5))
        })

        effortSpinner = Spinner(this).apply {
            background = rounded(panel, 12)

            val adapter = object : ArrayAdapter<String>(
                this@MainActivity,
                android.R.layout.simple_spinner_item,
                effortLabels
            ) {
                override fun getView(
                    position: Int,
                    convertView: View?,
                    parent: android.view.ViewGroup
                ): View {
                    return (super.getView(position, convertView, parent) as TextView).apply {
                        setTextColor(white)
                        textSize = 13f
                        setPadding(dp(12), dp(9), dp(12), dp(9))
                    }
                }

                override fun getDropDownView(
                    position: Int,
                    convertView: View?,
                    parent: android.view.ViewGroup
                ): View {
                    return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                        setTextColor(white)
                        setBackgroundColor(panel)
                        textSize = 14f
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                    }
                }
            }

            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            this.adapter = adapter

            val saved = prefs.getString("effort", "AUTO") ?: "AUTO"
            setSelection(effortValues.indexOf(saved).coerceAtLeast(0))

            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    prefs.edit().putString("effort", effortValues[position]).apply()
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }

        bottomContainer.addView(
            effortSpinner,
            LinearLayout.LayoutParams(-1, dp(43)).apply {
                bottomMargin = dp(8)
            }
        )

        attachmentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(2), dp(3), dp(2), dp(7))
        }

        bottomContainer.addView(attachmentContainer)

        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val addButton = iconButton(
            R.drawable.ic_add,
            panelLight,
            white,
            43
        ) {
            showAttachmentMenu()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(43), dp(49)).apply {
                marginEnd = dp(5)
            }
        }

        val micButton = iconButton(
            R.drawable.ic_microphone,
            panelLight,
            white,
            43
        ) {
            startVoiceInput()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(43), dp(49)).apply {
                marginEnd = dp(5)
            }
        }

        input = EditText(this).apply {
            hint = "Написать LyraCODE..."
            setHintTextColor(grey)
            setTextColor(white)
            textSize = 15f
            maxLines = 5
            minLines = 1
            setPadding(dp(13), dp(12), dp(10), dp(12))
            background = rounded(panelLight, 18)
            imeOptions = EditorInfo.IME_ACTION_SEND
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE

            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) {
                    sendMessage()
                    true
                } else false
            }
        }

        sendButton = iconButton(
            R.drawable.ic_send,
            white,
            black,
            45
        ) {
            sendMessage()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(dp(45), dp(49))
        }

        inputRow.addView(addButton)
        inputRow.addView(micButton)
        inputRow.addView(
            input,
            LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginEnd = dp(5)
            }
        )
        inputRow.addView(sendButton)

        bottomContainer.addView(inputRow)
        root.addView(bottomContainer)

        root.addView(TextView(this).apply {
            text = "LYRACODE  •  AI PROGRAMMING SYSTEM"
            textSize = 9f
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            setTextColor(Color.rgb(95, 95, 95))
            setPadding(0, 0, 0, dp(8))
            setBackgroundColor(black)
        })

        setContentView(root)
    }

    private fun startVoiceInput() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    Locale.getDefault().toLanguageTag()
                )
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    Locale.getDefault().toLanguageTag()
                )
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Говорите...")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            startActivityForResult(intent, REQUEST_VOICE)
        } catch (e: Exception) {
            toast("Голосовой ввод недоступен на этом устройстве")
        }
    }

    // Кастомное меню вложений с PNG-иконками.
    private fun showAttachmentMenu() {
        lateinit var dialog: AlertDialog

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(5), dp(16), dp(14))
            setBackgroundColor(Color.TRANSPARENT)
        }

        fun createAttachmentOption(
            icon: Int,
            title: String,
            subtitle: String,
            action: () -> Unit
        ): LinearLayout {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(panelLight, 15)
                setPadding(dp(13), dp(12), dp(13), dp(12))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    dialog.dismiss()
                    action()
                }
            }

            val image = ImageView(this).apply {
                setImageResource(icon)
                setColorFilter(white)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            }

            val textBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(13), 0, 0, 0)
            }

            textBox.addView(TextView(this).apply {
                text = title
                textSize = 15f
                setTextColor(white)
                typeface = Typeface.DEFAULT_BOLD
            })

            textBox.addView(TextView(this).apply {
                text = subtitle
                textSize = 11f
                setTextColor(grey)
                setPadding(0, dp(3), 0, 0)
            })

            val arrow = TextView(this).apply {
                text = "›"
                textSize = 27f
                setTextColor(grey)
            }

            row.addView(image)
            row.addView(textBox, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(arrow)

            return row
        }

        container.addView(
            createAttachmentOption(
                R.drawable.ic_image,
                "Фото",
                "Выбрать изображение"
            ) {
                openPhotoPicker()
            }
        )

        container.addView(View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
        }, LinearLayout.LayoutParams(-1, dp(9)))

        container.addView(
            createAttachmentOption(
                R.drawable.ic_file,
                "Файл",
                "Выбрать документ или код"
            ) {
                openFilePicker()
            }
        )

        dialog = AlertDialog.Builder(this)
            .setTitle("Добавить вложение")
            .setView(container)
            .create()

        dialog.show()
        dialog.window?.setBackgroundDrawable(rounded(panel, 20))
    }

    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf(
                    "text/*",
                    "application/json",
                    "application/xml",
                    "application/javascript"
                )
            )
        }
        startActivityForResult(intent, REQUEST_FILE)
    }

    private fun openPhotoPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        startActivityForResult(intent, REQUEST_PHOTO)
    }

    @Deprecated("Using document picker request codes for compatibility")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK) return

        if (requestCode == REQUEST_VOICE) {
            val spoken = data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()

            if (!spoken.isNullOrBlank()) {
                val current = input.text.toString()
                val separator = if (current.isBlank()) "" else " "
                input.setText(current + separator + spoken)
                input.setSelection(input.text.length)
            } else {
                toast("Не удалось распознать речь")
            }
            return
        }

        val uri = data?.data ?: return

        try {
            val attachment = readAttachment(uri, requestCode == REQUEST_PHOTO)
                ?: return

            if (attachments.size >= 5) {
                toast("Можно добавить не более 5 вложений")
                return
            }

            attachments.add(attachment)
            refreshAttachmentPreview()
            toast("Добавлено: ${attachment.name}")
        } catch (e: Exception) {
            toast("Не удалось открыть файл: ${e.message}")
        }
    }

    private fun readAttachment(uri: Uri, photoPicker: Boolean): LyraAttachment? {
        val mime = contentResolver.getType(uri) ?: "application/octet-stream"
        val name = getDisplayName(uri) ?: "attachment"

        val image = mime.startsWith("image/")

        if (photoPicker && !image) {
            toast("Выбери изображение")
            return null
        }

        val extension = name.substringAfterLast('.', "").lowercase()

        val allowedImages = setOf("jpg", "jpeg", "png", "webp")
        val allowedText = setOf(
            "txt", "kt", "java", "py", "js", "ts", "json",
            "xml", "html", "css", "md", "lua", "luau",
            "cpp", "c", "h", "hpp", "cs", "sql", "sh",
            "gradle", "properties", "yaml", "yml", "toml",
            "svg", "log", "bat"
        )

        if (image && extension !in allowedImages &&
            mime !in listOf("image/jpeg", "image/png", "image/webp")
        ) {
            toast("Поддерживаются JPG, PNG и WEBP")
            return null
        }

        if (!image && extension !in allowedText &&
            !mime.startsWith("text/") &&
            mime !in listOf(
                "application/json",
                "application/xml",
                "application/javascript"
            )
        ) {
            toast("Этот формат пока не поддерживается")
            return null
        }

        val maxSize = if (image) 8L * 1024 * 1024 else 1024L * 1024

        val bytes = contentResolver.openInputStream(uri)?.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0L

            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break

                total += count
                if (total > maxSize) {
                    throw Exception(
                        if (image) "Фото больше 8 МБ" else "Файл больше 1 МБ"
                    )
                }
                output.write(buffer, 0, count)
            }

            output.toByteArray()
        } ?: throw Exception("Файл недоступен")

        if (bytes.isEmpty()) {
            toast("Файл пустой")
            return null
        }

        return LyraAttachment(
            name = name,
            mimeType = if (image) mime else "text/plain",
            data = bytes,
            isImage = image
        )
    }

    private fun getDisplayName(uri: Uri): String? {
        var cursor: Cursor? = null

        return try {
            cursor = contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )

            if (cursor != null && cursor.moveToFirst()) {
                cursor.getString(
                    cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)
                )
            } else null
        } finally {
            cursor?.close()
        }
    }

    private fun refreshAttachmentPreview() {
        attachmentContainer.removeAllViews()

        if (attachments.isEmpty()) {
            attachmentContainer.visibility = View.GONE
            return
        }

        attachmentContainer.visibility = View.VISIBLE

        val imageAttachments = attachments.filter { it.isImage }
        val fileAttachments = attachments.filter { !it.isImage }

        if (imageAttachments.isNotEmpty()) {
            val horizontalScroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
            }

            val imageRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            imageAttachments.forEach { attachment ->
                val imageCard = FrameLayout(this).apply {
                    background = rounded(panelLight, 12)
                    clipToOutline = true
                    layoutParams = LinearLayout.LayoutParams(dp(82), dp(82)).apply {
                        marginEnd = dp(8)
                    }
                }

                val imageView = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageBitmap(createThumbnail(attachment.data))
                    layoutParams = FrameLayout.LayoutParams(-1, -1)
                    setOnClickListener { showLargeImage(attachment) }
                }

                val removeButton = iconButton(
                    R.drawable.ic_close,
                    Color.argb(210, 20, 20, 20),
                    white,
                    27
                ).apply {
                    layoutParams = FrameLayout.LayoutParams(dp(27), dp(27)).apply {
                        gravity = Gravity.TOP or Gravity.END
                        setMargins(0, dp(4), dp(4), 0)
                    }
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    setOnClickListener {
                        attachments.remove(attachment)
                        refreshAttachmentPreview()
                    }
                }

                imageCard.addView(imageView)
                imageCard.addView(removeButton)
                imageRow.addView(imageCard)
            }

            horizontalScroll.addView(imageRow)

            attachmentContainer.addView(
                horizontalScroll,
                LinearLayout.LayoutParams(-1, dp(88)).apply {
                    bottomMargin = dp(5)
                }
            )
        }

        fileAttachments.forEach { attachment ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(panelLight, 10)
                setPadding(dp(10), dp(7), dp(7), dp(7))
            }

            val fileIcon = ImageView(this).apply {
                setImageResource(R.drawable.ic_file)
                setColorFilter(white)
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                    marginEnd = dp(8)
                }
            }

            val name = TextView(this).apply {
                text = attachment.name
                textSize = 12f
                setTextColor(white)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.MIDDLE
            }

            val remove = iconButton(
                R.drawable.ic_close,
                panelLight,
                grey,
                32
            ).apply {
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener {
                    attachments.remove(attachment)
                    refreshAttachmentPreview()
                }
            }

            row.addView(fileIcon)
            row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(remove)

            attachmentContainer.addView(
                row,
                LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(5)
                }
            )
        }
    }

    private fun createThumbnail(bytes: ByteArray): Bitmap? {
        return try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }

            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)

            options.inSampleSize = calculateInSampleSize(options, 180, 180)
            options.inJustDecodeBounds = false

            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (e: Exception) {
            null
        }
    }

    private fun calculateInSampleSize(
        options: BitmapFactory.Options,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        val height = options.outHeight
        val width = options.outWidth
        var sampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2

            while (
                halfHeight / sampleSize >= reqHeight &&
                halfWidth / sampleSize >= reqWidth
            ) {
                sampleSize *= 2
            }
        }

        return sampleSize.coerceAtLeast(1)
    }

    private fun showLargeImage(attachment: LyraAttachment) {
        val imageView = ImageView(this).apply {
            setImageBitmap(
                BitmapFactory.decodeByteArray(
                    attachment.data,
                    0,
                    attachment.data.size
                )
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
        }

        val container = FrameLayout(this).apply {
            setPadding(dp(8), dp(8), dp(8), dp(8))
            addView(imageView, FrameLayout.LayoutParams(-1, -1))
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(attachment.name)
            .setView(container)
            .setPositiveButton("Закрыть", null)
            .create()

        dialog.setOnShowListener {
            val width = (resources.displayMetrics.widthPixels * 0.94f).toInt()
            val height = (resources.displayMetrics.heightPixels * 0.72f).toInt()
            dialog.window?.setLayout(width, height)
        }

        dialog.show()
    }

    private fun sendMessage() {
        if (busy) return

        val prompt = input.text.toString().trim()
        if (prompt.isEmpty() && attachments.isEmpty()) return

        val ai = client
        if (ai == null) {
            addMessage("Сначала добавь API-ключ в настройках LyraCODE.", false)
            return
        }

        val selectedAttachments = attachments.toList()

        val actualPrompt = prompt.ifBlank {
            "Проанализируй прикреплённые материалы. Объясни, что в них содержится."
        }

        val displayText = buildString {
            if (prompt.isNotBlank()) append(prompt)

            if (selectedAttachments.isNotEmpty()) {
                if (isNotEmpty()) append("\n\n")
                append("Вложения:\n")
                append(selectedAttachments.joinToString("\n") { "📎 ${it.name}" })
            }
        }

        input.text.clear()
        attachments.clear()
        refreshAttachmentPreview()

        emptyPanel.visibility = View.GONE
        addMessage(displayText, true)

        busy = true
        thinkingPanel.visibility = View.VISIBLE
        mainMoon.thinking = true
        sendButton.isEnabled = false
        sendButton.alpha = 0.4f
        effortSpinner.isEnabled = false

        val selectedEffort = effortValues[
            effortSpinner.selectedItemPosition.coerceIn(0, effortValues.lastIndex)
        ]

        thinkingText.text = when (selectedEffort) {
            "FAST" -> "Быстрая обработка..."
            "BALANCED" -> "Обрабатываю запрос..."
            "DEEP" -> "Глубоко анализирую задачу..."
            "MAX" -> "Выполняю глубокий анализ..."
            else -> "Определяю сложность запроса..."
        }

        ai.send(actualPrompt, selectedEffort, selectedAttachments) { answer ->
            runOnUiThread {
                addMessage(answer, false)

                thinkingPanel.visibility = View.GONE
                mainMoon.thinking = false
                busy = false
                sendButton.isEnabled = true
                sendButton.alpha = 1f
                effortSpinner.isEnabled = true

                scroll.post {
                    scroll.fullScroll(View.FOCUS_DOWN)
                }
            }
        }

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun addMessage(text: String, isUser: Boolean) {
        if (isUser) {
            addTextBubble(text, true)
            return
        }

        val pattern = Regex(
            "```([A-Za-z0-9_+.#-]*)[ \\t]*\\n([\\s\\S]*?)```"
        )

        val matches = pattern.findAll(text).toList()

        if (matches.isEmpty()) {
            addTextBubble(text, false)
            return
        }

        var lastIndex = 0

        for (match in matches) {
            val before = text.substring(lastIndex, match.range.first)
            if (before.isNotBlank()) addTextBubble(before.trim(), false)

            val language = match.groupValues[1].ifBlank { "CODE" }
            val code = match.groupValues[2].trimEnd('\n', '\r')

            addCodeBlock(language, code)
            lastIndex = match.range.last + 1
        }

        val remaining = text.substring(lastIndex)
        if (remaining.isNotBlank()) addTextBubble(remaining.trim(), false)
    }

    private fun addTextBubble(text: String, isUser: Boolean) {
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(if (isUser) black else white)
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = rounded(if (isUser) white else panelLight, 17)
            setTextIsSelectable(true)
            maxWidth = resources.displayMetrics.widthPixels * 4 / 5
        }

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (isUser) Gravity.END else Gravity.START
            setPadding(0, dp(6), 0, dp(6))
            addView(bubble)
        }

        messages.addView(wrapper)
        animateView(bubble)

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun addCodeBlock(language: String, code: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panelLight, 15)
            setPadding(dp(12), dp(10), dp(12), dp(12))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val languageText = TextView(this).apply {
            text = language.uppercase()
            textSize = 11f
            letterSpacing = 0.10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(grey)
        }

        val copyButton = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = rounded(Color.rgb(48, 48, 48), 9)
        }

        val copyIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_copy)
            setColorFilter(white)
            layoutParams = LinearLayout.LayoutParams(dp(17), dp(17)).apply {
                marginEnd = dp(6)
            }
        }

        val copyLabel = TextView(this).apply {
            text = "Копировать"
            textSize = 12f
            setTextColor(white)
        }

        copyButton.addView(copyIcon)
        copyButton.addView(copyLabel)

        copyButton.setOnClickListener {
            val clipboard = getSystemService(
                Context.CLIPBOARD_SERVICE
            ) as ClipboardManager

            clipboard.setPrimaryClip(
                ClipData.newPlainText("LyraCODE code", code)
            )

            copyLabel.text = "Скопировано"
            copyIcon.setImageResource(R.drawable.ic_check)

            Toast.makeText(
                this@MainActivity,
                "Код скопирован",
                Toast.LENGTH_SHORT
            ).show()

            copyButton.postDelayed({
                copyLabel.text = "Копировать"
                copyIcon.setImageResource(R.drawable.ic_copy)
            }, 1600)
        }

        header.addView(languageText, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(copyButton)
        card.addView(header)

        card.addView(View(this).apply {
            setBackgroundColor(Color.rgb(65, 65, 65))
        }, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(9)
            bottomMargin = dp(9)
        })

        val codeText = TextView(this).apply {
            text = code
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(235, 235, 235))
            setTextIsSelectable(true)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }

        card.addView(codeText)

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            setPadding(0, dp(6), 0, dp(6))
            addView(card, LinearLayout.LayoutParams(-1, -2))
        }

        messages.addView(wrapper)
        animateView(card)

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun animateView(view: View) {
        view.alpha = 0f
        view.translationY = dp(8).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(250)
            .start()
    }

    private fun showSettings() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(10), dp(22), dp(5))
        }

        val keyInput = EditText(this).apply {
            hint = "Gemini API key"
            setTextColor(white)
            setHintTextColor(grey)
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("api_key", ""))
            background = rounded(panelLight, 12)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        val modelInput = EditText(this).apply {
            hint = "Model ID"
            setTextColor(white)
            setHintTextColor(grey)
            setText(prefs.getString("model", "gemini-3.5-flash-lite"))
            background = rounded(panelLight, 12)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }

        container.addView(TextView(this).apply {
            text = "API KEY"
            textSize = 11f
            setTextColor(grey)
        })

        container.addView(keyInput)

        container.addView(TextView(this).apply {
            text = "MODEL"
            textSize = 11f
            setTextColor(grey)
            setPadding(0, dp(15), 0, dp(5))
        })

        container.addView(modelInput)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Настройки LyraCODE")
            .setView(container)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val key = keyInput.text.toString().trim()
                val model = modelInput.text.toString().trim()

                if (key.isEmpty() || model.isEmpty()) {
                    Toast.makeText(
                        this,
                        "Заполни оба поля",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                prefs.edit()
                    .putString("api_key", key)
                    .putString("model", model)
                    .apply()

                refreshClient()

                Toast.makeText(
                    this,
                    "Настройки сохранены",
                    Toast.LENGTH_SHORT
                ).show()

                dialog.dismiss()
            }
        }

        dialog.show()
        dialog.window?.setBackgroundDrawable(
            rounded(Color.rgb(15, 15, 15), 20)
        )
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}

class MoonView(context: Context) : View(context) {

    var thinking = false
        set(value) {
            field = value
            startAnimation()
            invalidate()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var progress = 0f
    private var animator: ValueAnimator? = null

    init {
        startAnimation()
    }

    private fun startAnimation() {
        animator?.cancel()

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (thinking) 1800L else 4200L
            repeatCount = ValueAnimator.INFINITE

            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }

            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) * 0.29f

        val pulse = if (thinking) {
            1f + 0.035f * kotlin.math.sin(progress * Math.PI * 2).toFloat()
        } else {
            1f + 0.018f * kotlin.math.sin(progress * Math.PI * 2).toFloat()
        }

        val r = radius * pulse

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f
        paint.color = Color.argb(35, 255, 255, 255)
        canvas.drawCircle(cx, cy, r * 1.45f, paint)

        paint.color = Color.argb(65, 255, 255, 255)
        paint.strokeWidth = 1f

        canvas.drawOval(
            cx - r * 1.7f,
            cy - r * 0.55f,
            cx + r * 1.7f,
            cy + r * 0.55f,
            paint
        )

        paint.color = Color.WHITE
        paint.strokeWidth = maxOf(1.4f, width * 0.012f)
        paint.strokeCap = Paint.Cap.ROUND

        val wireLength = r * 0.65f
        val wireStart = cy + r * 0.72f
        val leftX = cx - r * 0.35f
        val rightX = cx + r * 0.35f

        canvas.drawLine(
            leftX, wireStart,
            leftX - r * 0.12f, wireStart + wireLength,
            paint
        )

        canvas.drawLine(
            rightX, wireStart,
            rightX + r * 0.12f, wireStart + wireLength,
            paint
        )

        canvas.drawLine(
            cx, wireStart + r * 0.05f,
            cx, wireStart + wireLength * 1.15f,
            paint
        )

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx - r * 0.25f,
            cy - r * 0.3f,
            r * 1.5f,
            intArrayOf(
                Color.WHITE,
                Color.rgb(225, 225, 225),
                Color.rgb(135, 135, 135)
            ),
            null,
            Shader.TileMode.CLAMP
        )

        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null

        paint.color = Color.rgb(190, 190, 190)
        canvas.drawCircle(
            cx + r * 0.48f,
            cy - r * 0.08f,
            r * 0.83f,
            paint
        )

        paint.color = Color.WHITE
        canvas.drawCircle(
            cx - r * 0.15f,
            cy - r * 0.18f,
            r * 0.91f,
            paint
        )

        paint.color = Color.argb(45, 80, 80, 80)
        canvas.drawCircle(
            cx - r * 0.35f,
            cy + r * 0.20f,
            r * 0.12f,
            paint
        )

        canvas.drawCircle(
            cx + r * 0.28f,
            cy + r * 0.38f,
            r * 0.08f,
            paint
        )

        paint.color = Color.WHITE

        val angle = progress * Math.PI * 2
        val orbitRadius = r * 1.45f

        val dotX = cx + kotlin.math.cos(angle).toFloat() * orbitRadius
        val dotY = cy + kotlin.math.sin(angle).toFloat() * orbitRadius * 0.5f

        canvas.drawCircle(
            dotX,
            dotY,
            maxOf(2f, width * 0.025f),
            paint
        )

        paint.color = Color.LTGRAY
        val secondAngle = angle + Math.PI

        canvas.drawCircle(
            cx + kotlin.math.cos(secondAngle).toFloat() * orbitRadius,
            cy + kotlin.math.sin(secondAngle).toFloat() * orbitRadius * 0.5f,
            maxOf(1.5f, width * 0.018f),
            paint
        )

        paint.color = Color.WHITE

        canvas.drawCircle(
            leftX - r * 0.12f,
            wireStart + wireLength,
            r * 0.075f,
            paint
        )

        canvas.drawCircle(
            rightX + r * 0.12f,
            wireStart + wireLength,
            r * 0.075f,
            paint
        )

        canvas.drawCircle(
            cx,
            wireStart + wireLength * 1.15f,
            r * 0.075f,
            paint
        )
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }
}
