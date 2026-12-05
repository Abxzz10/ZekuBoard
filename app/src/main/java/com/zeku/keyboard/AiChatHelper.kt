package com.zeku.keyboard

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * Kirim satu pertanyaan ke endpoint AI milik pengguna. Bentuk request dan cara membaca balasannya
 * beda-beda tergantung "amplop" (preset) yang dipilih saat koneksi itu dibuat — lihat [AiPresets]:
 * - custom / openai: format OpenAI-compatible "chat completions" (model + messages, header Bearer).
 * - gemini_native: format resmi Google Gemini (endpoint berisi nama model + API key, body "contents").
 * - arisu_gemini: format endpoint arisusoft.com (body cuma {"message": "..."}, dan servernya lambat
 *   jadi dikasih waktu tunggu lebih lama).
 * Semua panggilan balik berjalan di thread utama.
 */
object AiChatHelper {

    const val STATUS_OK = 0
    const val STATUS_ERROR = 1

    class Result(val status: Int, val text: String = "", val message: String = "")

    private const val DEFAULT_TIMEOUT_MS = 30_000
    private const val ARISU_TIMEOUT_MS = 300_000 // endpoint ini lambat, dikasih waktu 5 menit sesuai contoh resminya
    private val io = Executors.newCachedThreadPool()
    private val main = Handler(Looper.getMainLooper())

    fun ask(connection: AiConnection, question: String, onResult: (Result) -> Unit) {
        io.execute {
            val result = try {
                requestSync(connection, question)
            } catch (e: Exception) {
                Result(STATUS_ERROR, message = e.message?.take(160) ?: "Tidak diketahui")
            }
            main.post { onResult(result) }
        }
    }

    private fun requestSync(connection: AiConnection, question: String): Result {
        return when (connection.presetId) {
            AiPresets.GEMINI.id -> requestGeminiNative(connection, question)
            AiPresets.ARISU_GEMINI.id -> requestArisuGemini(connection, question)
            AiPresets.CLAUDE.id -> requestAnthropicNative(connection, question)
            else -> requestOpenAiCompatible(connection, question)
        }
    }

    // --------------------------------------------------- Custom / OpenAI (resmi)

    private fun requestOpenAiCompatible(connection: AiConnection, question: String): Result {
        val messages = JSONArray()
        if (connection.systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", connection.systemPrompt))
        }
        messages.put(JSONObject().put("role", "user").put("content", question))

        val body = JSONObject()
            .put("model", connection.model.ifBlank { "default" })
            .put("messages", messages)
            .toString()

        val (code, text) = postJson(
            urlStr = connection.endpoint,
            body = body,
            headers = mapOf("Authorization" to "Bearer ${connection.apiKey}"),
            timeoutMs = DEFAULT_TIMEOUT_MS
        )
        if (code !in 200..299) return httpError(code, text)

        return try {
            val content = JSONObject(text).optJSONArray("choices")
                ?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            if (content.isNullOrBlank()) Result(STATUS_ERROR, message = "Balasan kosong")
            else Result(STATUS_OK, text = content)
        } catch (e: Exception) {
            Result(STATUS_ERROR, message = "Format balasan tidak dikenali")
        }
    }

    // --------------------------------------------------------- Google Gemini (resmi)

    private fun requestGeminiNative(connection: AiConnection, question: String): Result {
        val model = connection.model.ifBlank { "gemini-2.0-flash" }
        val key = URLEncoder.encode(connection.apiKey, "UTF-8")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$key"

        val contents = JSONArray().put(
            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", question)))
        )
        val body = JSONObject().put("contents", contents)
        if (connection.systemPrompt.isNotBlank()) {
            body.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", connection.systemPrompt)))
            )
        }

        val (code, text) = postJson(url, body.toString(), emptyMap(), DEFAULT_TIMEOUT_MS)
        if (code !in 200..299) return httpError(code, text)

        return try {
            val content = JSONObject(text).optJSONArray("candidates")
                ?.optJSONObject(0)?.optJSONObject("content")
                ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
            if (content.isNullOrBlank()) Result(STATUS_ERROR, message = "Balasan kosong")
            else Result(STATUS_OK, text = content)
        } catch (e: Exception) {
            Result(STATUS_ERROR, message = "Format balasan tidak dikenali")
        }
    }

    // ------------------------------------------------------------- Claude (Anthropic resmi)

    private fun requestAnthropicNative(connection: AiConnection, question: String): Result {
        val messages = JSONArray().put(
            JSONObject().put("role", "user").put("content", question)
        )
        val body = JSONObject()
            .put("model", connection.model.ifBlank { "claude-sonnet-4-5-20250929" })
            .put("max_tokens", 1024)
            .put("messages", messages)
        if (connection.systemPrompt.isNotBlank()) {
            body.put("system", connection.systemPrompt)
        }

        val (code, text) = postJson(
            urlStr = connection.endpoint,
            body = body.toString(),
            headers = mapOf(
                "x-api-key" to connection.apiKey,
                "anthropic-version" to "2023-06-01"
            ),
            timeoutMs = DEFAULT_TIMEOUT_MS
        )
        if (code !in 200..299) return httpError(code, text)

        return try {
            val content = JSONObject(text).optJSONArray("content")
                ?.optJSONObject(0)?.optString("text")
            if (content.isNullOrBlank()) Result(STATUS_ERROR, message = "Balasan kosong")
            else Result(STATUS_OK, text = content)
        } catch (e: Exception) {
            Result(STATUS_ERROR, message = "Format balasan tidak dikenali")
        }
    }

    // ------------------------------------------------------------- Arisu Gemini

    private fun requestArisuGemini(connection: AiConnection, question: String): Result {
        val message = if (connection.systemPrompt.isNotBlank()) {
            "${connection.systemPrompt}\n\n$question"
        } else {
            question
        }
        val body = JSONObject().put("message", message).toString()

        val (code, text) = postJson(
            urlStr = connection.endpoint,
            body = body,
            headers = mapOf("Authorization" to "Bearer ${connection.apiKey}"),
            timeoutMs = ARISU_TIMEOUT_MS
        )
        if (code !in 200..299) return httpError(code, text)

        // Belum ada contoh resmi bentuk balasannya: dicoba beberapa nama field yang umum dulu.
        return try {
            val json = JSONObject(text)
            val direct = firstNonBlank(json, "reply", "response", "message", "answer", "text", "result", "output", "content")
            val nested = json.optJSONObject("data")?.let { firstNonBlank(it, "reply", "response", "message", "answer", "text", "result", "output", "content") }
            val content = direct ?: nested
            if (content.isNullOrBlank()) {
                Result(STATUS_ERROR, message = "Format balasan tidak dikenali: ${text.take(200)}")
            } else {
                Result(STATUS_OK, text = content)
            }
        } catch (e: Exception) {
            Result(STATUS_ERROR, message = "Format balasan tidak dikenali: ${text.take(200)}")
        }
    }

    private fun firstNonBlank(json: JSONObject, vararg keys: String): String? {
        for (k in keys) {
            val v = json.optString(k)
            if (v.isNotBlank()) return v
        }
        return null
    }

    // ------------------------------------------------------------------- Umum

    /** Kirim POST JSON, kembalikan (kode HTTP, isi balasan mentah). */
    private fun postJson(urlStr: String, body: String, headers: Map<String, String>, timeoutMs: Int): Pair<Int, String> {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("Content-Type", "application/json")
            for ((k, v) in headers) conn.setRequestProperty(k, v)
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return code to text
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Keterangan error dari balasan server. Banyak layanan AI memakai bentuk {"error":{"message":...}}
     * (format OpenAI) atau {"error": "..."} / {"message": "..."}; diambil mana yang ada. Kalau tidak
     * berbentuk JSON yang dikenali, isi mentahnya dipakai apa adanya (biasanya tetap bisa dibaca).
     */
    private fun httpError(code: Int, text: String): Result {
        val detail = extractErrorDetail(text)
        val message = if (detail.isNotBlank()) "HTTP $code — $detail" else "HTTP $code"
        return Result(STATUS_ERROR, message = message.take(300))
    }

    private fun extractErrorDetail(text: String): String {
        if (text.isBlank()) return ""
        return try {
            val json = JSONObject(text)
            val errorField = json.opt("error")
            when (errorField) {
                is JSONObject -> errorField.optString("message").ifBlank { errorField.toString() }
                is String -> errorField
                else -> json.optString("message").ifBlank { text }
            }
        } catch (e: Exception) {
            text
        }
    }
}
