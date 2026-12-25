package com.taniku.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Harus identik dengan tests/csv.test.js (kontrak bersama web ↔ Android). */
class CsvExportTest {
    private val data = JSONObject(
        """
      {
        "lahan": [{"id":1,"nama":"Kebun, Utara","luas":1500,"lokasi":"=CMD|'/c calc'!A0","createdAt":"2026-12-01"}],
        "musimTanam": [{"id":10,"lahanId":1,"komoditas":"Cabai","tglMulai":"2026-12-01","status":"aktif"}],
        "aktivitas": [{"id":20,"musimId":10,"tanggal":"2026-12-02","jenis":"+Pemupukan","kategori":"Pupuk",
          "sarana":"Urea","jumlah":25,"satuan":"kg","nominal":75000,"catatan":"Baris\nkedua","saprotanId":0,"saprotanJumlah":0}],
        "panen": [{"id":30,"musimId":10,"tglPanen":"2026-12-03","kuantitas":100,"satuan":"kg",
          "penjualan":[{"id":31,"pembeli":"@Pembeli","tglJual":"2026-12-03","kuantitasJual":40,"hargaSatuan":10000,"satuan":"kg"}]}],
        "saprotan": [
          {"id":40,"nama":"Pupuk Urea","kategori":"Pupuk","satuan":"kg","harga":5000,
           "stok":50,"stokDasar":100,"stokKapasitas":100,"stokMin":2,"createdAt":"2026-12-01","updatedAt":"2026-12-03"},
          {"id":41,"nama":"-Herbisida","kategori":"Pestisida","satuan":"liter","harga":65000,
           "stok":15,"stokDasar":15,"stokKapasitas":15,"stokMin":1,"createdAt":"2026-12-01","updatedAt":"2026-12-02"}
        ],
        "riwayatStok": []
      }
        """.trimIndent(),
    )

    @Test
    fun `csvEscape mengutip dan menetralisir rumus`() {
        assertEquals("\"Kebun, Utara\"", csvEscape("Kebun, Utara"))
        assertEquals("\"A \"\"B\"\"\"", csvEscape("A \"B\""))
        assertEquals("\"a\nb\"", csvEscape("a\nb"))
        assertEquals("'=SUM(1)", csvEscape("=SUM(1)", true))
        assertEquals("' +cmd", csvEscape(" +cmd", true))
        assertEquals("'-1", csvEscape("-1", true))
        assertEquals("'@SUM", csvEscape("@SUM", true))
        assertEquals("-1", csvEscape("-1", false))
    }

    @Test
    fun `buildCsv lahan identik dengan web`() {
        assertEquals(
            "\uFEFF" +
                "nama,luas,lokasi,dibuat\r\n" +
                "\"Kebun, Utara\",1500,'=CMD|'/c calc'!A0,2026-12-01\r\n",
            buildCsv(data, "lahan"),
        )
    }

    @Test
    fun `buildCsv aktivitas mengutip baris baru dan menetralisir plus`() {
        val out = buildCsv(data, "aktivitas")
        assertTrue(out, out.contains("'+Pemupukan"))
        assertTrue(out, out.contains("\"Baris\nkedua\",\"Kebun, Utara\",Cabai"))
    }

    @Test
    fun `buildCsv panen multi-pembeli dan pendapatan`() {
        assertTrue(buildCsv(data, "panen").contains("100,kg,40,1,400000"))
    }

    @Test
    fun `buildCsv saprotan stok efektif dan nama diawali minus`() {
        val out = buildCsv(data, "saprotan")
        assertTrue(out, out.contains("Pupuk Urea,Pupuk,kg,5000,100,2,100,2026-12-03"))
        assertTrue(out, out.contains("'-Herbisida,Pestisida,liter,65000,15,1,15,2026-12-02"))
    }

    @Test
    fun `buildCsv jenis tak dikenal hanya BOM`() {
        assertEquals("\uFEFF", buildCsv(data, "lain"))
    }
}
