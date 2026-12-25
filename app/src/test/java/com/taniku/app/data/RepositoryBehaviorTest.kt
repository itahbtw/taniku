package com.taniku.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.taniku.app.data.duplicateAktivitas
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Karakterisasi perilaku TanikuRepository sebelum dipecah ke berkas domain.
 * Guest (tanpa auth) sehingga tidak ada panggilan jaringan.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryBehaviorTest {

    private fun repo(): TanikuRepository =
        TanikuRepository(RuntimeEnvironment.getApplication(), CoroutineScope(Dispatchers.Unconfined))

    private fun aktivitasFields(
        musimId: Long,
        jenis: String = "Pemupukan",
        kategori: String = "Pupuk",
        sarana: String = "",
        jumlah: Double = 0.0,
        satuan: String = "kg",
        nominal: Double = 0.0,
        tanggal: String = today(),
    ): JSONObject = JSONObject().apply {
        put("musimId", musimId)
        put("tanggal", tanggal)
        put("jenis", jenis)
        put("kategori", kategori)
        put("sarana", sarana)
        putNumber("jumlah", jumlah)
        put("satuan", satuan)
        putNumber("nominal", nominal)
        put("catatan", "")
    }

    @Test
    fun `saveLahan memvalidasi dan menolak nama ganda`() {
        val repo = repo()
        assertEquals("Lengkapi data dengan benar", repo.saveLahan(null, "  ", 100.0, "Uji"))
        assertEquals("Lengkapi data dengan benar", repo.saveLahan(null, "Kebun", 0.0, "Uji"))
        assertNull(repo.saveLahan(null, "Kebun A", 1000.0, "Uji"))
        assertEquals(1, repo.lahanList().size)
        assertEquals("Nama lahan sudah ada", repo.saveLahan(null, "kebun a", 10.0, "Uji"))
        val id = repo.lahanList()[0].idOf()
        assertNull(repo.saveLahan(id, "Kebun A", 1200.0, "Baru"))
        assertEquals(1200.0, repo.lahanById(id)!!.num("luas"), 0.0)
    }

    @Test
    fun `deleteLahan ditolak saat musim aktif lalu menghapus turunan`() {
        val repo = repo()
        assertNull(repo.saveLahan(null, "Kebun B", 1000.0, "Uji"))
        val lahanId = repo.lahanList()[0].idOf()
        assertNull(repo.saveMusim(lahanId, "Cabai", today()))
        val musimId = repo.musimList()[0].idOf()
        assertNull(repo.saveAktivitas(null, aktivitasFields(musimId)))
        assertEquals(
            "Tidak bisa hapus: tutup musim tanam aktif terlebih dahulu",
            repo.deleteLahan(lahanId),
        )
        assertEquals(1, repo.lahanList().size)
        repo.closeMusim(musimId)
        assertNull(repo.deleteLahan(lahanId))
        assertTrue(repo.lahanList().isEmpty())
        assertTrue(repo.musimList().isEmpty())
        assertTrue(repo.aktivitasList().isEmpty())
    }

    @Test
    fun `saveMusim menolak musim aktif kedua dan tanggal masa depan`() {
        val repo = repo()
        assertNull(repo.saveLahan(null, "Kebun C", 1000.0, "Uji"))
        val lahanId = repo.lahanList()[0].idOf()
        assertEquals("Tanggal mulai tidak boleh masa depan", repo.saveMusim(lahanId, "Cabai", "2999-01-01"))
        assertNull(repo.saveMusim(lahanId, "Cabai", today()))
        assertEquals("Lahan sudah punya musim aktif", repo.saveMusim(lahanId, "Tomat", today()))
    }

    @Test
    fun `stok saprotan berkurang saat dipakai lalu bar penuh setelah tambah stok`() {
        val repo = repo()
        assertNull(repo.saveLahan(null, "Kebun D", 1000.0, "Uji"))
        val lahanId = repo.lahanList()[0].idOf()
        assertNull(repo.saveMusim(lahanId, "Cabai", today()))
        val musimId = repo.musimList()[0].idOf()
        assertNull(repo.saveSaprotan(null, "Pupuk Urea", "Pupuk", "kg", 100.0, 2.0, 5000.0))
        val sap = repo.saprotanList().single()
        assertEquals(100.0, repo.stokEfektif(sap), 0.0)

        assertNull(
            repo.saveAktivitas(
                null,
                aktivitasFields(musimId, sarana = "Pupuk Urea", jumlah = 30.0, satuan = "kg", nominal = 0.0),
            )
        )
        val akt = repo.aktivitasList().single()
        assertEquals(sap.idOf(), akt.optLong("saprotanId"))
        assertEquals(70.0, repo.stokEfektif(repo.saprotanById(sap.idOf())!!), 0.0)

        assertEquals("Jumlah masuk harus > 0", repo.tambahStokSaprotan(sap.idOf(), 0.0, 5000.0))
        assertNull(repo.tambahStokSaprotan(sap.idOf(), 50.0, 5000.0))
        val after = repo.saprotanById(sap.idOf())!!
        assertEquals(150.0, after.num("stokDasar"), 0.0)
        assertEquals(120.0, repo.stokEfektif(after), 0.0)
        // Bar penuh: kapasitas mengikuti stok efektif terbaru.
        assertEquals(repo.stokEfektif(after), after.num("stokKapasitas"), 0.0)
        val riwayat = repo.data.optJSONArray(Collections.RIWAYAT_STOK)!!.objects()
        assertTrue(riwayat.any { it.optLong("saprotanId") == sap.idOf() && it.text("jenis") == "masuk" })
    }

    @Test
    fun `saveAktivitas memvalidasi jenis, satuan, dan tanggal`() {
        val repo = repo()
        assertNull(repo.saveLahan(null, "Kebun E", 1000.0, "Uji"))
        val lahanId = repo.lahanList()[0].idOf()
        assertNull(repo.saveMusim(lahanId, "Cabai", today()))
        val musimId = repo.musimList()[0].idOf()
        assertEquals(
            "Isi jenis dan kategori aktivitas",
            repo.saveAktivitas(null, aktivitasFields(musimId, jenis = "")),
        )
        assertEquals(
            "Isi satuan untuk jumlah tersebut",
            repo.saveAktivitas(null, aktivitasFields(musimId, jumlah = 5.0, satuan = "")),
        )
        assertEquals(
            "Tanggal tidak boleh masa depan",
            repo.saveAktivitas(null, aktivitasFields(musimId, tanggal = "2999-01-01")),
        )
        assertNull(repo.saveAktivitas(null, aktivitasFields(musimId)))
        assertEquals(1, repo.aktivitasList().size)
    }

    @Test
    fun `duplikat aktivitas membuat entri baru tanggal hari ini lewat jalur simpan`() {
        val repo = repo()
        assertNull(repo.saveLahan(null, "Kebun H", 1000.0, "Uji"))
        val lahanId = repo.lahanList()[0].idOf()
        assertNull(repo.saveMusim(lahanId, "Cabai", today()))
        val musimId = repo.musimList()[0].idOf()
        assertNull(repo.saveSaprotan(null, "Pupuk Urea", "Pupuk", "kg", 100.0, 2.0, 5000.0))
        val sap = repo.saprotanList().single()
        assertNull(
            repo.saveAktivitas(
                null,
                aktivitasFields(
                    musimId,
                    tanggal = "2020-01-01",
                    sarana = "Pupuk Urea",
                    jumlah = 30.0,
                    nominal = 0.0,
                ),
            )
        )
        val originalId = repo.aktivitasList().single().idOf()
        assertEquals(70.0, repo.stokEfektif(repo.saprotanById(sap.idOf())!!), 0.0)

        assertNull(repo.duplicateAktivitas(originalId))
        val rows = repo.aktivitasList()
        assertEquals(2, rows.size)
        val dup = rows.first { it.idOf() != originalId }
        assertEquals(today(), dup.text("tanggal"))
        assertEquals("Pupuk Urea", dup.text("sarana"))
        assertEquals(30.0, dup.num("jumlah"), 0.0)
        assertEquals(sap.idOf(), dup.optLong("saprotanId"))
        // Efek stok mengikuti jalur simpan normal: 70 -> 40.
        assertEquals(40.0, repo.stokEfektif(repo.saprotanById(sap.idOf())!!), 0.0)
    }

    @Test
    fun `hapus aktivitas dapat diurungkan sekali`() {
        val repo = repo()
        assertNull(repo.saveLahan(null, "Kebun F", 1000.0, "Uji"))
        val lahanId = repo.lahanList()[0].idOf()
        assertNull(repo.saveMusim(lahanId, "Cabai", today()))
        val musimId = repo.musimList()[0].idOf()
        assertNull(repo.saveAktivitas(null, aktivitasFields(musimId, nominal = 42000.0)))
        val id = repo.aktivitasList().single().idOf()
        repo.deleteAktivitas(id)
        assertTrue(repo.aktivitasList().isEmpty())
        repo.undoLastDelete()
        assertEquals(1, repo.aktivitasList().size)
        assertEquals(42000.0, repo.aktivitasList().single().num("nominal"), 0.0)
        repo.undoLastDelete()
        assertEquals(1, repo.aktivitasList().size)
    }

    @Test
    fun `savePanen memvalidasi penjualan dan total kuantitas`() {
        val repo = repo()
        assertNull(repo.saveLahan(null, "Kebun G", 1000.0, "Uji"))
        val lahanId = repo.lahanList()[0].idOf()
        assertNull(repo.saveMusim(lahanId, "Cabai", today()))
        val musimId = repo.musimList()[0].idOf()
        assertEquals(
            "Tambahkan minimal satu pembeli atau hilangkan centang 'Jual sekarang'",
            repo.savePanen(null, musimId, today(), 100.0, "kg", true, emptyList()),
        )
        val saleOk = JSONObject().apply {
            put("pembeli", "Pembeli Uji")
            put("tglJual", today())
            putNumber("kuantitasJual", 40.0)
            putNumber("hargaSatuan", 10000.0)
            put("satuan", "kg")
        }
        val saleLebih = JSONObject().apply {
            put("pembeli", "Pembeli Uji")
            put("tglJual", today())
            putNumber("kuantitasJual", 150.0)
            putNumber("hargaSatuan", 10000.0)
            put("satuan", "kg")
        }
        assertTrue(
            repo.savePanen(null, musimId, today(), 100.0, "kg", true, listOf(saleLebih))!!.contains("melebihi"),
        )
        assertNull(repo.savePanen(null, musimId, today(), 100.0, "kg", true, listOf(saleOk)))
        val panen = repo.panenList().single()
        assertNotNull(panen)
        assertEquals(1, salesOf(panen).size)
    }
}
