package com.lyracode.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GeminiClient(
    private val apiKey: String,
    private val model: String
) {
    private val history = JSONArray()

    fun send(
        prompt: String,
        callback: (String) -> Unit
    ) {
        Thread {
            try {
                val userMessage = JSONObject().apply {
                    put("role", "user")
                    put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put("text", prompt)
                        )
                    )
                }

                history.put(userMessage)

                val encodedKey = URLEncoder.encode(
                    apiKey,
                    "UTF-8"
                )

                val url = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$encodedKey"
                )

                val connection =
                    url.openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 30000
                connection.readTimeout = 120000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                val systemInstruction = JSONObject().apply {
                    put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put(
                                "text",
                                """
                                Ты — LyraCODE, интеллектуальный
                                помощник-программист.

                                Твои задачи:
                                1. Писать полноценный рабочий код.
                                2. Создавать GUI и приложения.
                                3. Работать с Lua, Luau, Kotlin,
                                   JavaScript, Python и C++.
                                4. Исправлять ошибки.
                                5. Объяснять технические решения.
                                6. По возможности предоставлять
                                   полные файлы вместо фрагментов.

                                Не утверждай, что код проверен запуском,
                                если фактически он не запускался.
                                Отвечай на языке пользователя.
                                """
                            )
                        )
                    )
                }

                val request = JSONObject().apply {
                    put("systemInstruction", systemInstruction)
                    put("contents", history)
                    put(
                        "generationConfig",
                        JSONObject().apply {
                            put("temperature", 0.7)
                            put("maxOutputTokens", 8192)
                        }
                    )
                }

                connection.outputStream.use {
                    it.write(request.toString().toByteArray())
                }

                val status = connection.responseCode

                val responseStream =
                    if (status in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val responseText =
                    responseStream.bufferedReader().use {
                        it.readText()
                    }

                if (status !in 200..299) {
                    throw Exception(
                        "Gemini API HTTP $status: $responseText"
                    )
                }

                val json = JSONObject(responseText)

                val candidates = json.getJSONArray("candidates")
                val parts = candidates
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")

                val result = buildString {
                    for (i in 0 until parts.length()) {
                        val part = parts.getJSONObject(i)
                        if (part.has("text")) {
                            append(part.getString("text"))
                        }
                    }
                }

                if (result.isBlank()) {
                    throw Exception("Модель вернула пустой ответ")
                }

                history.put(
                    JSONObject().apply {
                        put("role", "model")
                        put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put("text", result)
                            )
                        )
                    }
                )

                callback(result)

                connection.disconnect()

            } catch (e: Exception) {
                callback(
                    "Ошибка LyraCODE: ${e.message}"
                )
            }
        }.start()
    }
}
