package com.zeku.keyboard

/**
 * Satu "amplop" format AI: menentukan apakah Endpoint boleh diisi sendiri atau sudah tetap,
 * apakah field Nama model perlu ditampilkan, dan (lewat [AiChatHelper]) bentuk request/response-nya.
 * [guideText]/[guideUrl] menampilkan petunjuk singkat cara dapat API key di form isi API Key —
 * cuma diisi untuk AI resmi (Custom AI dan Arisu tidak punya halaman API key baku, jadi null).
 *
 * [id] disimpan di [AiConnection.presetId] supaya saat form Ubah dibuka lagi, aplikasi tahu field
 * mana yang boleh diketik dan mana yang terkunci. ID lama ("custom") dipakai otomatis untuk semua
 * koneksi yang sudah tersimpan sebelum fitur preset ini ada, supaya tetap bisa dibuka dan diubah.
 */
data class AiPreset(
    val id: String,
    val displayName: String,
    /** Endpoint tetap untuk preset ini, atau null kalau endpoint dihitung sendiri saat mengirim (lihat Gemini) atau bebas diisi (Custom). */
    val fixedEndpoint: String?,
    val endpointEditable: Boolean,
    val needsModel: Boolean,
    val modelHint: String = "",
    val guideText: String? = null,
    val guideUrl: String? = null
)

object AiPresets {

    const val CUSTOM_ID = "custom"

    val CUSTOM = AiPreset(
        id = CUSTOM_ID,
        displayName = "Custom AI",
        fixedEndpoint = null,
        endpointEditable = true,
        needsModel = true,
        modelHint = "Nama model (opsional)"
    )

    val OPENAI = AiPreset(
        id = "openai",
        displayName = "OpenAI (resmi)",
        fixedEndpoint = "https://api.openai.com/v1/chat/completions",
        endpointEditable = false,
        needsModel = true,
        modelHint = "Misal: gpt-4o-mini",
        guideText = "Buat akun di platform.openai.com, lalu buka menu API keys dan buat key baru. Perlu isi saldo/billing dulu sebelum key bisa dipakai.",
        guideUrl = "https://platform.openai.com/api-keys"
    )

    /** Endpoint resmi Gemini dihitung sendiri dari Nama model + API Key saat mengirim, lihat AiChatHelper. */
    val GEMINI = AiPreset(
        id = "gemini_native",
        displayName = "Google Gemini (resmi)",
        fixedEndpoint = null,
        endpointEditable = false,
        needsModel = true,
        modelHint = "Misal: gemini-2.0-flash",
        guideText = "Masuk pakai akun Google di Google AI Studio, lalu buat API key gratis lewat tombol \"Get API key\".",
        guideUrl = "https://aistudio.google.com/apikey"
    )

    val ARISU_GEMINI = AiPreset(
        id = "arisu_gemini",
        displayName = "Arisu Gemini",
        fixedEndpoint = "https://api.arisusoft.com/api/v2/llm/gemini",
        endpointEditable = false,
        needsModel = false
    )

    val CLAUDE = AiPreset(
        id = "anthropic_native",
        displayName = "Claude (Anthropic resmi)",
        fixedEndpoint = "https://api.anthropic.com/v1/messages",
        endpointEditable = false,
        needsModel = true,
        modelHint = "Misal: claude-sonnet-4-5-20250929",
        guideText = "Buat akun di console.anthropic.com, lalu buka menu API Keys dan buat key baru. Perlu isi saldo/billing dulu sebelum key bisa dipakai.",
        guideUrl = "https://console.anthropic.com/settings/keys"
    )

    /** Custom selalu paling atas di halaman "Tambah AI" (sesuai permintaan: pilihan bebas duluan). */
    val selectable = listOf(CUSTOM, OPENAI, GEMINI, CLAUDE, ARISU_GEMINI)

    fun byId(id: String): AiPreset = selectable.firstOrNull { it.id == id } ?: CUSTOM
}
