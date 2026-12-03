package com.zeku.keyboard

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Kirim satu pertanyaan ke endpoint AI milik pengguna (Nama, API Key, Endpoint, Model, Instruksi
 * bawaan tersimpan di satu [AiConnection]). Memakai format OpenAI-compatible "chat completions"
 * (body berisi "model" dan "messages"), karena ini format paling umum dipakai endpoint AI
 * (termasuk endpoint custom/self-host dan layanan penyedia banyak model). Semua panggilan balik
 * berjalan di thread utama.
 */
object AiChatHelper {

    const val STATUS_OK = 0
    const val STATUS_ERROR = 1

    class Result(val status: Int, val text: String = "", val message: String = "")

    private const val TIMEOUT_MS = 30_000
    private val io = Executors.newCachedThreadPool()
    private val main = Handler(Looper.getMainLooper())

    fun ask(connection: AiConnection, question: String, onResult: (Result) -> Unit) {
        io.execute {
            val result = try {
                requestSync(connection, question)
            } catch (e: Exception) {
                Result(STATUS_ERROR, message = e.message?.take(120) ?: "Tidak diketahui")
            }
            main.post { onResult(result) }
        }
    }

    private fun requestSync(connection: AiConnection, question: String): Result {
        val messages = JSONArray()
        if (connection.systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", connection.systemPrompt))
        }
        messages.put(JSONObject().put("role", "user").put("content", question))

        val body = JSONObject()
            .put("model", connection.model.ifBlank { "default" })
            .put("messages", messages)
            .toString()

        val conn = URL(connection.endpoint).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer ${connection.apiKey}")
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""

            if (code !in 200..299) {
                return Result(STATUS_ERROR, message = "HTTP $code")
            }
            return parseContent(text)
        } finally {
            conn.disconnect()
        }
    }

    /** Ambil "choices[0].message.content" ala format chat completions. */
    private fun parseContent(text: String): Result {
        return try {
            val json = JSONObject(text)
            val content = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
            if (content.isNullOrBlank()) {
                Result(STATUS_ERROR, message = "Balasan kosong")
            } else {
                Result(STATUS_OK, text = content)
            }
        } catch (e: Exception) {
            Result(STATUS_ERROR, message = "Format balasan tidak dikenali")
        }
    }
}
