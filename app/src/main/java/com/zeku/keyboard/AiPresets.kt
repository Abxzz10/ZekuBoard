package com.zeku.keyboard

/**
 * Satu "amplop" format AI: menentukan apakah Endpoint boleh diisi sendiri atau sudah tetap,
 * apakah field Nama model perlu ditampilkan, dan (lewat [AiChatHelper]) bentuk request/response-nya.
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
    val modelHint: String = ""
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
        modelHint = "Misal: gpt-4o-mini"
    )

    /** Endpoint resmi Gemini dihitung sendiri dari Nama model + API Key saat mengirim, lihat AiChatHelper. */
    val GEMINI = AiPreset(
        id = "gemini_native",
        displayName = "Google Gemini (resmi)",
        fixedEndpoint = null,
        endpointEditable = false,
        needsModel = true,
        modelHint = "Misal: gemini-2.0-flash"
    )

    val ARISU_GEMINI = AiPreset(
        id = "arisu_gemini",
        displayName = "Arisu Gemini",
        fixedEndpoint = "https://api.arisusoft.com/api/v2/llm/gemini",
        endpointEditable = false,
        needsModel = false
    )

    /** Custom selalu paling atas di halaman "Tambah AI" (sesuai permintaan: pilihan bebas duluan). */
    val selectable = listOf(CUSTOM, OPENAI, GEMINI, ARISU_GEMINI)

    fun byId(id: String): AiPreset = selectable.firstOrNull { it.id == id } ?: CUSTOM
}
