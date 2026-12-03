package com.zeku.keyboard

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * Form tambah atau ubah satu koneksi AI (Nama, API Key, Endpoint, Model, Instruksi bawaan).
 * Dibuka dari layar AI: tanpa [EXTRA_ID] berarti tambah baru, dengan [EXTRA_ID] berarti mengubah
 * koneksi yang sudah ada (dan menampilkan tombol Hapus).
 */
class AddAiActivity : AppCompatActivity() {

    private var editingId: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_ai)

        editingId = intent.getLongExtra(EXTRA_ID, 0L)

        val title = findViewById<TextView>(R.id.aiFormTitle)
        val inputName = findViewById<EditText>(R.id.aiInputName)
        val inputKey = findViewById<EditText>(R.id.aiInputKey)
        val inputEndpoint = findViewById<EditText>(R.id.aiInputEndpoint)
        val inputModel = findViewById<EditText>(R.id.aiInputModel)
        val inputPrompt = findViewById<EditText>(R.id.aiInputPrompt)
        val btnSave = findViewById<TextView>(R.id.aiBtnSave)
        val btnDelete = findViewById<TextView>(R.id.aiBtnDelete)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        AiConnectionStore.loadAsync(this) {
            val existing = if (editingId != 0L) {
                AiConnectionStore.connections().firstOrNull { it.id == editingId }
            } else {
                null
            }

            if (existing != null) {
                title.setText(R.string.ai_form_title_edit)
                inputName.setText(existing.name)
                inputKey.setText(existing.apiKey)
                inputEndpoint.setText(existing.endpoint)
                inputModel.setText(existing.model)
                inputPrompt.setText(existing.systemPrompt)
                btnDelete.visibility = View.VISIBLE
            } else {
                editingId = 0L // id tidak ditemukan (sudah terhapus di tempat lain): jadi tambah baru
                title.setText(R.string.ai_form_title_add)
            }

            btnDelete.setOnClickListener { confirmDelete() }
        }

        btnSave.setOnClickListener {
            val name = inputName.text.toString().trim()
            val apiKey = inputKey.text.toString().trim()
            val endpoint = inputEndpoint.text.toString().trim()
            val model = inputModel.text.toString().trim()
            val prompt = inputPrompt.text.toString().trim()

            if (name.isEmpty() || apiKey.isEmpty() || endpoint.isEmpty()) {
                Toast.makeText(this, R.string.ai_form_required, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (editingId != 0L) {
                AiConnectionStore.update(editingId, name, apiKey, endpoint, model, prompt)
            } else {
                AiConnectionStore.add(name, apiKey, endpoint, model, prompt)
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
    }
}
