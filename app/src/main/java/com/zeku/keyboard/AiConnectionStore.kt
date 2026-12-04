package com.zeku.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * Satu koneksi AI yang disimpan pengguna (endpoint + API key miliknya sendiri).
 * [presetId] menentukan "amplop" (bentuk request/response) yang dipakai saat mengirim — lihat
 * [AiPresets] dan [AiChatHelper]. Koneksi yang dibuat sebelum fitur preset ada otomatis bernilai
 * "custom" (dibaca dari field yang kosong), supaya tetap bisa dibuka dan dipakai seperti biasa.
 */
class AiConnection(
    val id: Long,
    var name: String,
    var apiKey: String,
    var endpoint: String,
    var model: String,
    var systemPrompt: String,
    var usageCount: Int = 0,
    var presetId: String = AiPresets.CUSTOM_ID
)

/**
 * Daftar koneksi AI milik pengguna: Nama, API Key, Endpoint, Model, dan Instruksi (system prompt)
 * bawaan untuk tiap koneksi. Satu koneksi ditandai aktif (dipakai saat fitur Tanya AI dipanggil).
 * Juga menghitung berapa kali tiap koneksi dipakai, untuk kartu "Cek penggunaan".
 *
 * Dipakai bersama oleh keyboard dan halaman pengaturan (satu proses), mengikuti pola ClipboardStore.
 * Data hanya ada di perangkat: disimpan di folder khusus yang tidak ikut pencadangan otomatis,
 * tidak pernah dikirim ke mana pun selain ke endpoint yang pengguna isi sendiri.
 */
object AiConnectionStore {

    private const val FILE_NAME = "ai_connections.json"
    const val MAX_NAME = 60
    const val MAX_API_KEY = 4_000
    const val MAX_ENDPOINT = 2_000
    const val MAX_MODEL = 200
    const val MAX_SYSTEM_PROMPT = 4_000
    private const val SAVE_DELAY_MS = 800L

    private val handler = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val saveTask = Runnable { saveNow() }

    private var loaded = false
    private val list = ArrayList<AiConnection>() // urutan ditambahkan
    private var activeId = 0L
    private var nextId = 1L
    private var dirty = false
    private var appContext: Context? = null

    // Pemanggilan loadAsync sebelum file selesai dimuat.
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
            val items = ArrayList<AiConnection>()
            var active = 0L
            try {
                val f = file(app)
                if (f.exists()) {
                    val json = JSONObject(f.readText())
                    active = json.optLong("active", 0L)
                    val arr = json.optJSONArray("items") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val name = o.optString("name", "")
                        if (name.isEmpty()) continue
                        items.add(
                            AiConnection(
                                id = o.optLong("id", i + 1L),
                                name = name.take(MAX_NAME),
                                apiKey = o.optString("key", "").take(MAX_API_KEY),
                                endpoint = o.optString("endpoint", "").take(MAX_ENDPOINT),
                                model = o.optString("model", "").take(MAX_MODEL),
                                systemPrompt = o.optString("prompt", "").take(MAX_SYSTEM_PROMPT),
                                usageCount = o.optInt("usage", 0),
                                presetId = o.optString("preset", AiPresets.CUSTOM_ID)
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
                    activeId = active
                    if (list.none { it.id == activeId }) {
                        activeId = list.firstOrNull()?.id ?: 0L
                    }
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

    /** Semua koneksi tersimpan, urut sesuai saat ditambahkan. */
    fun connections(): List<AiConnection> = list.toList()

    /** Koneksi yang sedang aktif, atau null kalau belum ada koneksi sama sekali. */
    fun active(): AiConnection? = list.firstOrNull { it.id == activeId }

    /** Tandai koneksi [id] sebagai aktif. Tidak berpengaruh kalau id tidak ditemukan. */
    fun setActive(id: Long) {
        if (list.none { it.id == id } || activeId == id) return
        activeId = id
        markDirty()
    }

    /** Tambah koneksi baru, langsung jadi aktif kalau ini koneksi pertama. Mengembalikan koneksi yang dibuat. */
    fun add(
        name: String,
        apiKey: String,
        endpoint: String,
        model: String,
        systemPrompt: String,
        presetId: String = AiPresets.CUSTOM_ID
    ): AiConnection {
        val conn = AiConnection(
            id = nextId++,
            name = name.trim().take(MAX_NAME),
            apiKey = apiKey.trim().take(MAX_API_KEY),
            endpoint = endpoint.trim().take(MAX_ENDPOINT),
            model = model.trim().take(MAX_MODEL),
            systemPrompt = systemPrompt.trim().take(MAX_SYSTEM_PROMPT),
            presetId = presetId
        )
        list.add(conn)
        if (list.size == 1) activeId = conn.id
        markDirty()
        return conn
    }

    /** Ubah data koneksi [id] yang sudah ada. Tidak berpengaruh kalau id tidak ditemukan. */
    fun update(id: Long, name: String, apiKey: String, endpoint: String, model: String, systemPrompt: String) {
        val conn = list.firstOrNull { it.id == id } ?: return
        conn.name = name.trim().take(MAX_NAME)
        conn.apiKey = apiKey.trim().take(MAX_API_KEY)
        conn.endpoint = endpoint.trim().take(MAX_ENDPOINT)
        conn.model = model.trim().take(MAX_MODEL)
        conn.systemPrompt = systemPrompt.trim().take(MAX_SYSTEM_PROMPT)
        markDirty()
    }

    /** Hapus koneksi [id]. Kalau itu koneksi aktif, aktif pindah ke koneksi lain yang tersisa (atau kosong). */
    fun delete(id: Long) {
        val removed = list.removeAll { it.id == id }
        if (!removed) return
        if (activeId == id) activeId = list.firstOrNull()?.id ?: 0L
        markDirty()
    }

    /** Catat satu pemakaian pada koneksi [id] untuk kartu "Cek penggunaan". */
    fun recordUsage(id: Long) {
        val conn = list.firstOrNull { it.id == id } ?: return
        conn.usageCount++
        markDirty()
    }

    /** Total pemakaian gabungan semua koneksi. */
    fun totalUsage(): Int = list.sumOf { it.usageCount }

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
        for (conn in list) {
            arr.put(
                JSONObject()
                    .put("id", conn.id)
                    .put("name", conn.name)
                    .put("key", conn.apiKey)
                    .put("endpoint", conn.endpoint)
                    .put("model", conn.model)
                    .put("prompt", conn.systemPrompt)
                    .put("usage", conn.usageCount)
                    .put("preset", conn.presetId)
            )
        }
        val text = JSONObject().put("active", activeId).put("items", arr).toString()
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
