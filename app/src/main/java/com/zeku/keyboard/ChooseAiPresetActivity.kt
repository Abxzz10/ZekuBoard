package com.zeku.keyboard

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity

/**
 * Layar "Pilih AI": dibuka dari tombol "+ Tambah AI". Custom AI selalu paling atas (endpoint bebas
 * diisi sendiri); pilihan lain punya endpoint yang sudah tetap. Memilih salah satu membuka
 * [AddAiActivity] dengan preset itu, langsung ke form isi API Key (dan Nama model bila perlu).
 */
class ChooseAiPresetActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_choose_ai)

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.cardCustom).setOnClickListener { choose(AiPresets.CUSTOM) }
        findViewById<View>(R.id.cardOpenAi).setOnClickListener { choose(AiPresets.OPENAI) }
        findViewById<View>(R.id.cardGemini).setOnClickListener { choose(AiPresets.GEMINI) }
        findViewById<View>(R.id.cardClaude).setOnClickListener { choose(AiPresets.CLAUDE) }
        findViewById<View>(R.id.cardArisu).setOnClickListener { choose(AiPresets.ARISU_GEMINI) }
    }

    private fun choose(preset: AiPreset) {
        startActivity(
            Intent(this, AddAiActivity::class.java).putExtra(AddAiActivity.EXTRA_PRESET_ID, preset.id)
        )
        finish()
    }
}
