package com.taniku.app.data

/** Pilihan palet warna aplikasi. Warna aslinya didefinisikan di ui/theme/Palette.kt. */
enum class ThemePalette(val key: String) {
    DINAMIS("dynamic"),
    HIJAU("green"),
    BIRU("blue"),
    TEAL("teal"),
    ORANYE("orange"),
    MERAH_MUDA("rose"),
    UNGU("purple"),
    CB_MERAH_HIJAU("cb_rg"),
    CB_TRITAN("cb_by"),
    MONOKROM("mono");

    companion object {
        fun fromKey(key: String?): ThemePalette = values().firstOrNull { it.key == key } ?: HIJAU
    }
}
