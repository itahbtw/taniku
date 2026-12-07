package com.taniku.app.ui.components

import com.taniku.app.R
import java.util.Locale

/** Pilihan komoditas pada form musim tanam. */
val KOMODITAS_PILIHAN = listOf(
    "Cabai",
    "Tomat",
    "Terong",
    "Jagung",
    "Padi",
    "Kangkung",
    "Bawang Merah",
    "Kedelai",
    "Sawit",
    "Lainnya",
)

/**
 * Foto komoditas untuk kartu musim aktif; null jika komoditas tidak punya
 * foto atau tidak dikenali.
 */
fun komoditasFotoRes(nama: String): Int? {
    val n = nama.lowercase(Locale.forLanguageTag("id-ID"))
    return when {
        listOf("cabai", "cabe", "lombok", "chili").any { it in n } -> R.drawable.komoditas_cabai
        "tomat" in n -> R.drawable.komoditas_tomat
        "terong" in n || "terung" in n -> R.drawable.komoditas_terong
        "jagung" in n -> R.drawable.komoditas_jagung
        "padi" in n || "beras" in n -> R.drawable.komoditas_padi
        "kangkung" in n -> R.drawable.komoditas_kangkung
        "bawang" in n && "putih" !in n -> R.drawable.komoditas_bawang
        "sawit" in n -> R.drawable.komoditas_sawit
        else -> null
    }
}
