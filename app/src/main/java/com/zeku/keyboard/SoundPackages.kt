package com.zeku.keyboard

import androidx.annotation.StringRes

/**
 * Daftar paket suara tombol. Satu paket = satu kesatuan 3 suara (spasi, hapus, tombol
 * biasa) yang diganti sekaligus, gaya pemilih nada dering.
 *
 * Untuk sekarang hanya ada paket "Bawaan" (memakai efek suara sistem Android lewat
 * [android.media.AudioManager], mengikuti pengaturan "suara sentuh" di HP). Paket baru
 * berisi file suara sendiri tinggal ditambah ke [ALL] begitu filenya tersedia, tanpa
 * mengubah kode di tempat lain yang memakai daftar ini.
 */
object SoundPackages {

    const val DEFAULT_ID = "default"

    data class Package(
        val id: String,
        @StringRes val nameRes: Int,
        @StringRes val descRes: Int
    )

    val ALL: List<Package> = listOf(
        Package(DEFAULT_ID, R.string.sound_pkg_default_title, R.string.sound_pkg_default_desc)
    )

    /** Cari paket berdasar id; kembali ke paket Bawaan bila id tidak dikenal (rusak/lama). */
    fun byId(id: String): Package = ALL.firstOrNull { it.id == id } ?: ALL[0]
}

/**
 * Paket suara yang sedang diuji coba (lihat [TestTypeActivity]), berlaku sementara dan
 * cuma di memori (tidak disimpan ke [Prefs]). Keyboard membaca ini lebih dulu sebelum
 * paket yang benar-benar tersimpan; begitu kartu uji coba ditutup, nilainya dikosongkan
 * lagi sehingga keyboard kembali memakai paket pilihan tetap.
 */
object SoundTestOverride {
    @Volatile
    var activePackageId: String? = null
}
