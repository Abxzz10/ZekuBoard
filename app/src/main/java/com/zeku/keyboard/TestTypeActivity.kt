package com.zeku.keyboard

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Kartu "Uji coba" untuk paket suara tombol (dibuka dari dialog pemilih suara di halaman
 * Feedback Typing). Begitu dibuka, kolom isian auto-fokus sehingga keyboard custom tampil;
 * pengguna bisa mengetik bebas untuk mendengar suara paket yang sedang diuji.
 *
 * Paket yang diuji disetel ke [SoundTestOverride] selama Activity ini hidup, lalu
 * dikosongkan lagi saat ditutup — keyboard kembali memakai paket yang benar-benar
 * tersimpan. Teks yang diketik di sini tidak disimpan ke mana pun.
 */
class TestTypeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_test_type)

        val packageId = intent.getStringExtra(EXTRA_PACKAGE_ID) ?: SoundPackages.DEFAULT_ID
        SoundTestOverride.activePackageId = packageId

        val pkg = SoundPackages.byId(packageId)
        findViewById<TextView>(R.id.testPkgName).text = getString(pkg.nameRes)

        findViewById<View>(R.id.testRoot).setOnClickListener { finish() }
        findViewById<View>(R.id.testClose).setOnClickListener { finish() }
        findViewById<View>(R.id.testUse).setOnClickListener {
            // "Gunakan": jadikan paket yang sedang diuji sebagai pilihan tetap, lalu tutup.
            Prefs(this).soundPackage = packageId
            finish()
        }
        findViewById<EditText>(R.id.testInput).requestFocus()
    }

    override fun onDestroy() {
        // Tutup kartu uji coba: keyboard kembali memakai paket suara yang benar-benar tersimpan.
        SoundTestOverride.activePackageId = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PACKAGE_ID = "package_id"
    }
}
