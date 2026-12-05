package com.zeku.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/** Satu catatan tanya-jawab yang sudah selesai (tanpa memory — tiap entri berdiri sendiri). */
class AiChatEntry(
    val id: Long,
    val connId: Long,
    val connName: String,
    val question: String,
    val answer: String,
    val timestamp: Long
)

/**
 * Riwayat semua percakapan AI (dari semua koneksi, dicampur jadi satu daftar), dipakai kartu
 * Riwayat di panel Tanya AI pada keyboard. Hanya mencatat pasangan pertanyaan+balasan yang sudah
 * berhasil dikirim — tidak ada "lanjutan percakapan"/memory, tiap entri cuma catatan baca-ulang.
 * Mengikuti pola [AiConnectionStore]: singleton, simpan ke file JSON lokal, muat async, simpan
 * ditunda biar tidak nulis file berkali-kali dalam waktu berdekatan.
 */
object AiChatHistoryStore {

    private const val FILE_NAME = "ai_chat_history.json"
    private const val MAX_ENTRIES = 300 // batas jumlah tersimpan, yang terlama otomatis dibuang
    const val MAX_QUESTION = 2000
    const val MAX_ANSWER = 8000
    private const val SAVE_DELAY_MS = 800L

    private val handler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val saveTask = Runnable { saveNow() }

    private var loaded = false
    private val list = ArrayList<AiChatEntry>() // urutan lama -> baru
    private var nextId = 1L
    private var dirty = false
    private var appContext: Context? = null

    private val pendingOnLoaded = ArrayList<() -> Unit>()

    private fun file(context: Context) = File(context.noBackupFilesDir, FILE_NAME)

    /** Muat dari file di latar belakang. [onLoaded] dipanggil di thread utama, sekali saja per pemanggilan. */
    fun loadAsync(context: Context, onLoaded: () -> Unit) {
        val app = context.applicationContext
        appContext = app
        if (loaded) {
            onLoaded()
            return
        }
        pendingOnLoaded.add(onLoaded)
        if (pendingOnLoaded.size > 1) return // sudah ada pemuatan berjalan

        io.execute {
            val items = ArrayList<AiChatEntry>()
            try {
                val f = file(app)
                if (f.exists()) {
                    val arr = JSONArray(f.readText())
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val question = o.optString("q", "")
                        val answer = o.optString("a", "")
                        if (question.isEmpty() && answer.isEmpty()) continue
                        items.add(
                            AiChatEntry(
                                id = o.optLong("id", i + 1L),
                                connId = o.optLong("connId", 0L),
                                connName = o.optString("connName", ""),
                                question = question.take(MAX_QUESTION),
                                answer = answer.take(MAX_ANSWER),
                                timestamp = o.optLong("ts", 0L)
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                // File rusak atau tidak terbaca: mulai dari kosong.
            }
            handler.post {
                if (!loaded) {
                    list.addAll(items)
                    nextId = (items.maxOfOrNull { it.id } ?: 0L) + 1L
                    loaded = true
                    val queued = ArrayList(pendingOnLoaded)
                    pendingOnLoaded.clear()
                    for (cb in queued) cb()
                } else {
                    onLoaded()
                }
            }
        }
    }

    /** Semua riwayat, urut dari yang PALING BARU dulu (buat ditampilkan di panel Riwayat). */
    fun entriesNewestFirst(): List<AiChatEntry> = list.asReversed()

    /** Catat satu pasangan tanya-jawab yang baru selesai. */
    fun add(connId: Long, connName: String, question: String, answer: String) {
        list.add(
            AiChatEntry(
                id = nextId++,
                connId = connId,
                connName = connName,
                question = question.take(MAX_QUESTION),
                answer = answer.take(MAX_ANSWER),
                timestamp = System.currentTimeMillis()
            )
        )
        while (list.size > MAX_ENTRIES) list.removeAt(0) // buang yang paling lama
        markDirty()
    }

    private fun markDirty() {
        dirty = true
        handler.removeCallbacks(saveTask)
        handler.postDelayed(saveTask, SAVE_DELAY_MS)
    }

    /** Simpan sekarang bila ada perubahan yang belum tersimpan. */
    fun flush() {
        handler.removeCallbacks(saveTask)
        if (dirty) saveNow()
    }

    private fun saveNow() {
        val app = appContext ?: return
        if (!loaded) return
        dirty = false
        val arr = JSONArray()
        for (e in list) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("connId", e.connId)
                    .put("connName", e.connName)
                    .put("q", e.question)
                    .put("a", e.answer)
                    .put("ts", e.timestamp)
            )
        }
        val text = arr.toString()
        io.execute {
            try {
                val f = file(app)
                val tmp = File(f.parentFile, "$FILE_NAME.tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(f)) {
                    f.delete()
                    tmp.renameTo(f)
                }
            } catch (e: Exception) {
                // Gagal menyimpan: data di memori tetap dipakai, dicoba lagi pada perubahan berikutnya.
            }
        }
    }
}
