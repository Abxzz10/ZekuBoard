package com.zeku.keyboard

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * Form tambah atau ubah satu koneksi AI (Nama, API Key, Endpoint, Model, Instruksi bawaan).
 * Dibuka dari layar Pilih AI ([ChooseAiPresetActivity]) dengan [EXTRA_PRESET_ID] untuk tambah baru,
 * atau dari layar AI dengan [EXTRA_ID] untuk mengubah koneksi yang sudah ada (preset-nya ikut
 * koneksi itu, tidak bisa diganti lagi — kalau mau preset lain, tambah AI baru).
 *
 * Field Endpoint (dan Nama model, kalau presetnya tidak butuh) dikunci/disembunyikan sesuai
 * [AiPreset] yang dipakai: hanya Custom AI yang endpoint-nya bebas diketik.
 */
class AddAiActivity : AppCompatActivity() {

    private var editingId: Long = 0L
    private lateinit var preset: AiPreset

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_ai)

        editingId = intent.getLongExtra(EXTRA_ID, 0L)

        val title = findViewById<TextView>(R.id.aiFormTitle)
        val presetLabel = findViewById<TextView>(R.id.aiFormPresetLabel)
        val inputName = findViewById<EditText>(R.id.aiInputName)
        val inputKey = findViewById<EditText>(R.id.aiInputKey)
        val inputEndpoint = findViewById<EditText>(R.id.aiInputEndpoint)
        val endpointLockedNote = findViewById<View>(R.id.aiEndpointLockedNote)
        val modelGroup = findViewById<View>(R.id.aiModelGroup)
        val inputModel = findViewById<EditText>(R.id.aiInputModel)
        val inputPrompt = findViewById<EditText>(R.id.aiInputPrompt)
        val btnSave = findViewById<TextView>(R.id.aiBtnSave)
        val btnDelete = findViewById<TextView>(R.id.aiBtnDelete)
        val guideCard = findViewById<View>(R.id.aiGuideCard)
        val guideText = findViewById<TextView>(R.id.aiGuideText)
        val guideLink = findViewById<TextView>(R.id.aiGuideLink)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        /** Terapkan satu [AiPreset] ke tampilan form: kunci/sembunyikan field yang tidak berlaku. */
        fun applyPreset(p: AiPreset) {
            preset = p
            presetLabel.text = getString(R.string.ai_form_preset_fmt, p.displayName)

            inputEndpoint.isEnabled = p.endpointEditable
            inputEndpoint.alpha = if (p.endpointEditable) 1f else 0.6f
            endpointLockedNote.visibility = if (p.endpointEditable) View.GONE else View.VISIBLE
            if (!p.endpointEditable) {
                inputEndpoint.setText(p.fixedEndpoint ?: getString(R.string.ai_form_endpoint_auto))
            }

            modelGroup.visibility = if (p.needsModel) View.VISIBLE else View.GONE
            if (p.needsModel && p.modelHint.isNotEmpty()) inputModel.hint = p.modelHint

            // Petunjuk cara dapat API key: cuma tampil kalau presetnya punya petunjuk baku.
            if (p.guideText != null) {
                guideCard.visibility = View.VISIBLE
                guideText.text = p.guideText
                guideLink.visibility = if (p.guideUrl != null) View.VISIBLE else View.GONE
                guideLink.setOnClickListener {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.guideUrl)))
                    } catch (e: Exception) {
                        Toast.makeText(this, R.string.ai_form_guide_open_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                guideCard.visibility = View.GONE
            }
        }

        AiConnectionStore.loadAsync(this) {
            val existing = if (editingId != 0L) {
                AiConnectionStore.connections().firstOrNull { it.id == editingId }
            } else {
                null
            }

            if (existing != null) {
                title.setText(R.string.ai_form_title_edit)
                applyPreset(AiPresets.byId(existing.presetId))
                inputName.setText(existing.name)
                inputKey.setText(existing.apiKey)
                if (preset.endpointEditable) inputEndpoint.setText(existing.endpoint)
                inputModel.setText(existing.model)
                inputPrompt.setText(existing.systemPrompt)
                btnDelete.visibility = View.VISIBLE
            } else {
                editingId = 0L // id tidak ditemukan (sudah terhapus di tempat lain): jadi tambah baru
                title.setText(R.string.ai_form_title_add)
                val presetId = intent.getStringExtra(EXTRA_PRESET_ID) ?: AiPresets.CUSTOM_ID
                applyPreset(AiPresets.byId(presetId))
            }

            btnDelete.setOnClickListener { confirmDelete() }
        }

        btnSave.setOnClickListener {
            val name = inputName.text.toString().trim()
            val apiKey = inputKey.text.toString().trim()
            val endpoint = if (preset.endpointEditable) {
                inputEndpoint.text.toString().trim()
            } else {
                preset.fixedEndpoint ?: "" // Gemini (resmi): dihitung sendiri saat mengirim, tidak perlu disimpan
            }
            val model = if (preset.needsModel) inputModel.text.toString().trim() else ""
            val prompt = inputPrompt.text.toString().trim()

            val endpointOk = !preset.endpointEditable || endpoint.isNotEmpty()
            if (name.isEmpty() || apiKey.isEmpty() || !endpointOk) {
                Toast.makeText(this, R.string.ai_form_required, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (editingId != 0L) {
                AiConnectionStore.update(editingId, name, apiKey, endpoint, model, prompt)
            } else {
                AiConnectionStore.add(name, apiKey, endpoint, model, prompt, preset.id)
            }
            AiConnectionStore.flush()
            Toast.makeText(this, R.string.toast_ai_saved, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_ai_delete_title)
            .setMessage(R.string.dialog_ai_delete_message)
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                AiConnectionStore.delete(editingId)
                AiConnectionStore.flush()
                Toast.makeText(this, R.string.toast_ai_deleted, Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    companion object {
        const val EXTRA_ID = "extra_ai_id"
        const val EXTRA_PRESET_ID = "extra_ai_preset_id"
    }
}
