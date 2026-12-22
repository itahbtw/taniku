package com.taniku.app.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataLogicTest {

    private fun data(vararg pairs: Pair<String, Any?>): JSONObject = JSONObject().apply {
        Collections.ALL.forEach { put(it, JSONArray()) }
        pairs.forEach { (k, v) -> put(k, v) }
    }

    private fun row(vararg pairs: Pair<String, Any?>): JSONObject = JSONObject().apply {
        pairs.forEach { (k, v) -> put(k, v) }
    }

    private fun meta(vararg pairs: Pair<String, JSONObject>): JSONObject = JSONObject().apply {
        pairs.forEach { (k, v) -> put(k, v) }
    }

    private fun metaEntry(u: Long, deleted: Int = 0, fields: JSONObject? = null, rec: JSONObject? = null) =
        JSONObject().apply {
            put("u", u)
            put("d", deleted)
            if (fields != null) put("f", fields)
            if (rec != null) put("rec", rec)
        }

    // ============ NORMALISASI ============

    @Test
    fun `normalizeDataShape menangani null`() {
        val result = normalizeDataShape(null)
        assertEquals(0, result.getJSONArray("lahan").length())
        assertEquals(0, result.getJSONArray("musimTanam").length())
        assertEquals(0, result.getJSONArray("aktivitas").length())
        assertEquals(0, result.getJSONArray("panen").length())
    }

    @Test
    fun `normalizeDataShape memfilter non-object`() {
        val result = normalizeDataShape(
            JSONObject().put("lahan", JSONArray().put("str").put(row("id" to 1, "nama" to "A"))),
        )
        assertEquals(1, result.getJSONArray("lahan").length())
        assertEquals("A", result.getJSONArray("lahan").getJSONObject(0).getString("nama"))
    }

    @Test
    fun `normalizeDataShape membersihkan penjualan bersarang`() {
        val result = normalizeDataShape(
            JSONObject().put(
                "panen",
                JSONArray().put(
                    row(
                        "id" to "7",
                        "musimId" to "2",
                        "kuantitas" to "100",
                        "penjualan" to JSONArray()
                            .put(
                                row(
                                    "id" to "11",
                                    "pembeli" to 123,
                                    "kuantitasJual" to "40",
                                    "hargaSatuan" to "6000",
                                    "tglJual" to "2026-01-12",
                                    "fieldAsing" to "abaikan",
                                ),
                            )
                            .put(JSONObject.NULL),
                    ),
                ),
            ),
        )
        val p = result.getJSONArray("panen").getJSONObject(0)
        assertEquals(1, salesOf(p).size)
        val sale = p.getJSONArray("penjualan").getJSONObject(0)
        assertEquals(11L, sale.getLong("id"))
        assertEquals("123", sale.getString("pembeli"))
        assertEquals(40.0, sale.getDouble("kuantitasJual"), 0.0)
        assertEquals(6000.0, sale.getDouble("hargaSatuan"), 0.0)
        assertTrue(sale.isNull("fieldAsing") || !sale.has("fieldAsing"))
        assertEquals(240000.0, pendapatanOf(p), 0.0)
    }

    @Test
    fun `normalizeDataShape membuang penjualan kosong`() {
        val result = normalizeDataShape(
            JSONObject().put("panen", JSONArray().put(row("id" to 1, "penjualan" to JSONArray()))),
        )
        assertTrue(!result.getJSONArray("panen").getJSONObject(0).has("penjualan"))
    }

    // ============ MERGE ============

    @Test
    fun `mergeData perubahan lokal saja`() {
        val base = BaseState(1, emptyData(), JSONObject())
        val local = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Baru", "luas" to 100)))
        val remote = RemoteState(data = emptyData(), deviceId = "dev1")
        val merged = mergeData(base, local, JSONObject(), remote, "dev-ku")
        assertEquals(1, merged.data.getJSONArray("lahan").length())
        assertEquals("Baru", merged.data.getJSONArray("lahan").getJSONObject(0).getString("nama"))
    }

    @Test
    fun `mergeData perubahan server saja`() {
        val base = BaseState(1, emptyData(), JSONObject())
        val local = emptyData()
        val remoteData = data("lahan" to JSONArray().put(row("id" to 2, "nama" to "Remote", "luas" to 200)))
        val u = System.currentTimeMillis() + 1000
        val remote = RemoteState(
            data = remoteData,
            meta = meta("lahan:2" to metaEntry(u, fields = JSONObject().put("nama", u))),
            deviceId = "dev2",
        )
        val merged = mergeData(base, local, JSONObject(), remote, "dev-ku")
        assertEquals(1, merged.data.getJSONArray("lahan").length())
        assertEquals("Remote", merged.data.getJSONArray("lahan").getJSONObject(0).getString("nama"))
    }

    @Test
    fun `mergeData hapus menang`() {
        val base = BaseState(
            1,
            data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Lama", "luas" to 100))),
            meta("lahan:1" to metaEntry(1000)),
        )
        val localMeta = meta("lahan:1" to metaEntry(2000, deleted = 1, rec = row("id" to 1, "nama" to "Lama")))
        val remote = RemoteState(
            data = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Lama", "luas" to 100))),
            meta = meta("lahan:1" to metaEntry(1000)),
            deviceId = "dev2",
        )
        val merged = mergeData(base, emptyData(), localMeta, remote, "dev-ku")
        assertEquals(0, merged.data.getJSONArray("lahan").length())
        assertEquals(1, merged.meta.getJSONObject("lahan:1").getInt("d"))
    }

    @Test
    fun `mergeData menggabungkan perubahan dua sisi`() {
        val base = BaseState(
            0,
            data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Awal", "luas" to 100))),
            meta("lahan:1" to metaEntry(5)),
        )
        val localMeta = meta("lahan:1" to metaEntry(10))
        val local = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Dari HP", "luas" to 100)))
        val remote = RemoteState(
            data = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Awal", "luas" to 200))),
            meta = meta("lahan:1" to metaEntry(8)),
            deviceId = "perangkat-lain",
        )
        val merged = mergeData(base, local, localMeta, remote, "dev-ku")
        val result = merged.data.getJSONArray("lahan").getJSONObject(0)
        assertEquals("Dari HP", result.getString("nama"))
        assertEquals(100.0, result.getDouble("luas"), 0.0)
    }

    @Test
    fun `field berbeda dari dua perangkat digabung`() {
        val base = BaseState(
            0,
            data("lahan" to JSONArray().put(row("id" to 7, "nama" to "Awal", "luas" to 100, "lokasi" to "X"))),
            meta("lahan:7" to metaEntry(5, fields = JSONObject().put("nama", 5).put("luas", 5))),
        )
        val localMeta = meta("lahan:7" to metaEntry(100, fields = JSONObject().put("nama", 100).put("luas", 0)))
        val local = data("lahan" to JSONArray().put(row("id" to 7, "nama" to "Dari HP A", "luas" to 100, "lokasi" to "X")))
        val remote = RemoteState(
            data = data("lahan" to JSONArray().put(row("id" to 7, "nama" to "Awal", "luas" to 250, "lokasi" to "X"))),
            meta = meta("lahan:7" to metaEntry(200, fields = JSONObject().put("nama", 0).put("luas", 200))),
            deviceId = "hp-b",
        )
        val merged = mergeData(base, local, localMeta, remote, "hp-a")
        val result = merged.data.getJSONArray("lahan").getJSONObject(0)
        assertEquals("Dari HP A", result.getString("nama"))
        assertEquals(250.0, result.getDouble("luas"), 0.0)
    }

    @Test
    fun `tombstone lokal mengalahkan record server`() {
        val base = BaseState(
            0,
            data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Awal"))),
            meta("lahan:1" to metaEntry(5)),
        )
        val localMeta = meta("lahan:1" to metaEntry(10, deleted = 1, rec = row("id" to 1, "nama" to "Hapus")))
        val remote = RemoteState(
            data = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Awal"))),
            meta = meta("lahan:1" to metaEntry(5)),
            deviceId = "server",
        )
        val merged = mergeData(base, emptyData(), localMeta, remote, "dev-ku")
        assertEquals(0, merged.data.getJSONArray("lahan").length())
        assertEquals(1, merged.meta.getJSONObject("lahan:1").getInt("d"))
    }

    // ============ STAMP & COMPUTE CHANGES ============

    @Test
    fun `stampChanges menandai record baru diubah dan dihapus`() {
        val meta = JSONObject()
        val previous = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Lama", "luas" to 100)))
        val next = data(
            "lahan" to JSONArray()
                .put(row("id" to 1, "nama" to "Baru", "luas" to 100))
                .put(row("id" to 2, "nama" to "Tambah", "luas" to 200)),
        )
        stampChanges(previous, next, meta, 111)
        assertEquals(0, meta.getJSONObject("lahan:1").getInt("d"))
        assertEquals(0, meta.getJSONObject("lahan:2").getInt("d"))
        assertTrue(meta.getJSONObject("lahan:1").getLong("u") > 0)

        stampChanges(next, previous, meta, 222)
        assertEquals(1, meta.getJSONObject("lahan:2").getInt("d"))
        assertEquals("Tambah", meta.getJSONObject("lahan:2").getJSONObject("rec").getString("nama"))
    }

    @Test
    fun `computeChanges mendeteksi perubahan lokal`() {
        val base = BaseState(
            1,
            data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Lama"))),
            meta("lahan:1" to metaEntry(5, fields = JSONObject().put("nama", 5))),
        )
        val current = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Baru")))
        val currentMeta = meta("lahan:1" to metaEntry(10, fields = JSONObject().put("nama", 10)))
        val changes = computeChangesFor(current, currentMeta, base, SystemTime)
        assertEquals(1, changes.size)
        assertEquals("Baru", changes[0].rec.getString("nama"))
    }

    @Test
    fun `computeChangesFor mendeteksi perubahan dan penghapusan dari snapshot`() {
        val base = BaseState(
            3,
            data("lahan" to JSONArray().put(row("id" to 1, "nama" to "A"))),
            meta("lahan:1" to metaEntry(1000, fields = JSONObject().put("nama", 1000))),
        )
        val current = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "B")))
        val currentMeta = meta(
            "lahan:1" to metaEntry(2000, fields = JSONObject().put("nama", 2000)),
            "lahan:2" to metaEntry(2000, deleted = 1, rec = row("id" to 2, "nama" to "Dihapus")),
        )
        val changes = computeChangesFor(current, currentMeta, base, SystemTime)
        assertEquals(2, changes.size)
        val byId = changes.associateBy { it.id }
        assertEquals("B", byId[1]!!.rec.getString("nama"))
        assertEquals(true, byId[2]!!.deleted)
        assertEquals("Dihapus", byId[2]!!.rec.getString("nama"))
    }

    // ============ PENJUALAN ============

    private fun panenBaru(vararg pairs: Pair<String, Any?>): JSONObject = row(
        "id" to 1000,
        "musimId" to 1,
        "tglPanen" to "2026-01-10",
        "kuantitas" to 100,
        "satuan" to "kg",
        "tglJual" to "",
        "pembeli" to "",
        "hargaSatuan" to 0,
        *pairs,
    )

    @Test
    fun `nextId tidak crash dan unik`() {
        val a = nextId("penjualan")
        val b = nextId("penjualan")
        assertTrue(a > 0)
        assertNotEquals(a, b)
    }

    @Test
    fun `tambahPenjualan memigrasikan penjualan legacy`() {
        val p = panenBaru("pembeli" to "Pembeli Lama", "hargaSatuan" to 5000, "tglJual" to "2026-01-11")
        val sale = tambahPenjualan(
            p,
            row("tglJual" to "2026-01-12", "pembeli" to "Pengepul A", "kuantitasJual" to 40, "hargaSatuan" to 6000),
        )
        assertEquals("Pengepul A", sale.getString("pembeli"))
        assertEquals(1000L, sale.getLong("panenId"))
        assertEquals(2, p.getJSONArray("penjualan").length())
        val legacy = p.getJSONArray("penjualan").getJSONObject(0)
        assertEquals("Pembeli Lama", legacy.getString("pembeli"))
        assertEquals(100.0, legacy.getDouble("kuantitasJual"), 0.0)
        assertEquals("", p.getString("pembeli"))
        assertEquals("", p.getString("tglJual"))
        assertEquals(0.0, p.getDouble("hargaSatuan"), 0.0)
    }

    @Test
    fun `dua pembeli dihitung terpisah dan sisa berkurang`() {
        val p = panenBaru()
        tambahPenjualan(p, row("tglJual" to "2026-01-12", "pembeli" to "A", "kuantitasJual" to 40, "hargaSatuan" to 6000))
        tambahPenjualan(p, row("tglJual" to "2026-01-20", "pembeli" to "B", "kuantitasJual" to 60, "hargaSatuan" to 5500))
        assertEquals(2, salesOf(p).size)
        assertEquals(100.0, terjualOf(p), 0.0)
        assertEquals(0.0, sisaOf(p), 0.0)
        assertEquals(40 * 6000.0 + 60 * 5500.0, pendapatanOf(p), 0.0)
    }

    @Test
    fun `satuan jual berbeda dikonversi ke satuan panen`() {
        val p = panenBaru(
            "kuantitas" to 2,
            "satuan" to "ton",
            "penjualan" to JSONArray()
                .put(row("id" to 1, "kuantitasJual" to 500, "hargaSatuan" to 10000, "satuan" to "kg"))
                .put(row("id" to 2, "kuantitasJual" to 1, "hargaSatuan" to 5000000, "satuan" to "ton")),
        )
        assertEquals(1.5, terjualOf(p), 1e-9)
        assertEquals(0.5, sisaOf(p), 1e-9)
        assertEquals(10000000.0, pendapatanOf(p), 1e-9)
    }

    @Test
    fun `satuan tak sebanding tidak dihitung ke sisa`() {
        val p = panenBaru(
            "penjualan" to JSONArray()
                .put(row("id" to 3, "kuantitasJual" to 3, "hargaSatuan" to 2000, "satuan" to "ikat")),
        )
        assertEquals(0.0, terjualOf(p), 1e-9)
        assertEquals(100.0, sisaOf(p), 1e-9)
        assertEquals(mapOf("ikat" to 3.0), terjualPerSatuan(p))
        assertNull(konversiJumlah(1.0, "ikat", "kg"))
    }

    @Test
    fun `applySalesRows menyimpan satuan per penjualan`() {
        val p = panenBaru()
        applySalesRows(
            p,
            listOf(
                row("id" to JSONObject.NULL, "tglJual" to "2026-01-12", "pembeli" to "A", "kuantitasJual" to 2, "hargaSatuan" to 5000, "satuan" to "ikat"),
            ),
        )
        assertEquals("ikat", salesOf(p)[0].text("satuan"))
    }

    @Test
    fun `penjualan sebagian menyisakan kuantitas`() {
        val p = panenBaru()
        tambahPenjualan(p, row("tglJual" to "2026-01-12", "pembeli" to "A", "kuantitasJual" to 25, "hargaSatuan" to 7000))
        assertEquals(25.0, terjualOf(p), 0.0)
        assertEquals(75.0, sisaOf(p), 0.0)
        assertEquals(25 * 7000.0, pendapatanOf(p), 0.0)
    }

    @Test
    fun `salesOf tetap membaca data legacy satu pembeli`() {
        val p = panenBaru("pembeli" to "Pasar", "tglJual" to "2026-01-15", "hargaSatuan" to 9000)
        val sales = salesOf(p)
        assertEquals(1, sales.size)
        assertEquals("Pasar", sales[0].getString("pembeli"))
        assertEquals(100.0, sales[0].getDouble("kuantitasJual"), 0.0)
        assertEquals(100 * 9000.0, pendapatanOf(p), 0.0)
    }

    @Test
    fun `salesOf kosong untuk panen belum dijual`() {
        val p = panenBaru()
        assertEquals(0, salesOf(p).size)
        assertEquals(0.0, terjualOf(p), 0.0)
        assertEquals(100.0, sisaOf(p), 0.0)
        assertEquals(0.0, pendapatanOf(p), 0.0)
    }

    @Test
    fun `applySalesRows memecah penjualan legacy`() {
        val p = panenBaru("pembeli" to "Pembeli Lama", "hargaSatuan" to 8000, "tglJual" to "2026-01-11")
        applySalesRows(
            p,
            listOf(
                row("id" to JSONObject.NULL, "tglJual" to "2026-01-12", "pembeli" to "A", "kuantitasJual" to 25, "hargaSatuan" to 9000),
                row("id" to JSONObject.NULL, "tglJual" to "2026-01-13", "pembeli" to "B", "kuantitasJual" to 75, "hargaSatuan" to 7000),
            ),
        )
        assertEquals(2, salesOf(p).size)
        assertEquals(100.0, terjualOf(p), 0.0)
        assertEquals(0.0, sisaOf(p), 0.0)
        assertEquals(25 * 9000.0 + 75 * 7000.0, pendapatanOf(p), 0.0)
        assertEquals("", p.getString("pembeli"))
    }

    @Test
    fun `applySalesRows mempertahankan id penjualan lama`() {
        val p = panenBaru(
            "penjualan" to JSONArray().put(
                row(
                    "id" to 11,
                    "penjualanId" to 12,
                    "panenId" to 1000,
                    "tglJual" to "2026-01-11",
                    "pembeli" to "A",
                    "kuantitasJual" to 40,
                    "hargaSatuan" to 5000,
                ),
            ),
        )
        applySalesRows(
            p,
            listOf(
                row("id" to 11, "tglJual" to "2026-01-12", "pembeli" to "A", "kuantitasJual" to 60, "hargaSatuan" to 6000),
                row("id" to JSONObject.NULL, "tglJual" to "2026-01-13", "pembeli" to "B", "kuantitasJual" to 40, "hargaSatuan" to 5500),
            ),
        )
        val sales = p.getJSONArray("penjualan")
        assertEquals(11L, sales.getJSONObject(0).getLong("id"))
        assertEquals(12L, sales.getJSONObject(0).getLong("penjualanId"))
        assertEquals(60.0, sales.getJSONObject(0).getDouble("kuantitasJual"), 0.0)
        assertNotEquals(11L, sales.getJSONObject(1).getLong("id"))
        assertEquals(60 * 6000.0 + 40 * 5500.0, pendapatanOf(p), 0.0)
    }

    // ============ SIKLUS SINKRONISASI ============

    @Test
    fun `setelah push dan pull tidak ada perubahan tersisa`() {
        val now: TimeProvider = TimeProvider { 1000L }
        val meta = JSONObject()
        val data = data("lahan" to JSONArray().put(row("id" to 1, "nama" to "Kebun", "luas" to 100)))
        stampChanges(emptyData(), data, meta, now.now())
        val baseAwal = BaseState(0, emptyData(), JSONObject())

        val changes = computeChangesFor(data, meta, baseAwal, now)
        assertEquals(1, changes.size)
        assertEquals("lahan:1", changes[0].uid)
        assertEquals("lahan", changes[0].key)
        assertEquals(1L, changes[0].id)
        assertEquals(false, changes[0].deleted)

        // Payload yang dikirim ke server punya bentuk yang diharapkan sync.php.
        val sent = changes[0].toServerJson()
        assertEquals("lahan:1", sent.getString("uid"))
        assertEquals(0, sent.getInt("d"))
        assertEquals(1L, sent.getLong("id"))
        assertEquals("Kebun", sent.getJSONObject("rec").getString("nama"))

        val serverMs = 2000L
        val metaSetelahPush = markPushed(changes, meta, serverMs)
        val serverMeta = JSONObject().put(
            "lahan:1",
            JSONObject().apply {
                put("u", serverMs)
                put("d", 0)
                put("f", JSONObject().apply {
                    changes[0].rec.keys().asSequence().forEach { k ->
                        if (k != "id") put(k, serverMs)
                    }
                })
            },
        )
        val remote = RemoteState(1, "server", data.deepCopy(), serverMeta)
        val baseSetelahPush = BaseState(1, data.deepCopy(), metaSetelahPush.deepCopy())

        val merged = mergeData(baseSetelahPush, data, metaSetelahPush, remote, "perangkatku")
        assertEquals(1, merged.data.getJSONArray("lahan").length())
        assertEquals("Kebun", merged.data.getJSONArray("lahan").getJSONObject(0).getString("nama"))
        val sisaPerubahan = computeChangesFor(merged.data, merged.meta, baseSetelahPush, now)
        assertEquals(0, sisaPerubahan.size)
    }

    @Test
    fun `hapus record bertahan setelah push dan pull`() {
        val now: TimeProvider = TimeProvider { 1000L }
        val record = row("id" to 5, "nama" to "Lahan lama")
        val dataAwal = data("lahan" to JSONArray().put(record))
        val meta = JSONObject()
        stampChanges(emptyData(), dataAwal, meta, now.now())

        // Pengguna menghapus record.
        val dataHapus = emptyData()
        stampChanges(dataAwal, dataHapus, meta, now.now())
        assertEquals(1, meta.getJSONObject("lahan:5").getInt("d"))

        val changes = computeChangesFor(dataHapus, meta, BaseState(0, emptyData(), JSONObject()), now)
        assertEquals(1, changes.size)
        assertEquals(true, changes[0].deleted)
        assertEquals("Lahan lama", changes[0].rec.getString("nama"))

        val serverMs = 2000L
        val metaSetelahPush = markPushed(changes, meta, serverMs)
        val remote = RemoteState(
            1,
            "server",
            emptyData(),
            JSONObject().put("lahan:5", JSONObject().apply {
                put("u", serverMs)
                put("d", 1)
                put("rec", record)
                put("f", JSONObject())
            }),
        )
        val merged = mergeData(BaseState(1, dataHapus.deepCopy(), metaSetelahPush.deepCopy()), dataHapus, metaSetelahPush, remote, "hp")
        assertEquals(0, merged.data.getJSONArray("lahan").length())
        assertEquals(0, computeChangesFor(merged.data, merged.meta, BaseState(1, dataHapus.deepCopy(), metaSetelahPush.deepCopy()), now).size)
    }

    // ============ ADOPT OFFLINE CHANGES ============
    @Test
    fun `adoptOfflineChanges menerapkan edit offline`() {
        val empty = emptyData()
        val baseData = JSONObject(empty.toString()).put(
            "lahan",
            JSONArray().put(row("id" to 1, "nama" to "A")),
        )
        var data = JSONObject(empty.toString()).put(
            "lahan",
            JSONArray()
                .put(row("id" to 1, "nama" to "Online"))
                .put(row("id" to 2, "nama" to "Akan dihapus")),
        )
        val meta = meta(
            "lahan:1" to metaEntry(2000, fields = JSONObject().put("nama", 2000)),
            "lahan:2" to metaEntry(1000, fields = JSONObject().put("nama", 1000)),
        )
        var base = BaseState(5, baseData, meta("lahan:1" to metaEntry(1000, fields = JSONObject().put("nama", 1000))))

        val snapshot = JSONObject()
            .put("auth", JSONObject().put("userId", 7))
            .put("savedAt", 3000)
            .put(
                "data",
                JSONObject(empty.toString()).put("lahan", JSONArray().put(row("id" to 1, "nama" to "Offline"))),
            )
            .put(
                "meta",
                meta(
                    "lahan:1" to metaEntry(3000, fields = JSONObject().put("nama", 3000)),
                    "lahan:2" to metaEntry(3000, deleted = 1, rec = row("id" to 2, "nama" to "Akan dihapus")),
                ),
            )
            .put(
                "base",
                JSONObject()
                    .put("version", 6)
                    .put("data", baseData)
                    .put("meta", meta("lahan:1" to metaEntry(1000, fields = JSONObject().put("nama", 1000)))),
            )

        val result = adoptOfflineChanges(snapshot, data, meta, base, 7, SystemTime)
        assertEquals(2, result.applied)
        data = result.data
        base = result.base
        assertEquals(1, data.getJSONArray("lahan").length())
        assertEquals(1L, data.getJSONArray("lahan").getJSONObject(0).getLong("id"))
        assertEquals("Offline", data.getJSONArray("lahan").getJSONObject(0).getString("nama"))
        assertEquals(6, base.version)

        // Perubahan yang lebih baru tidak boleh ditimpa snapshot lama.
        meta.put("lahan:1", metaEntry(5000, fields = JSONObject().put("nama", 5000)))
        data.getJSONArray("lahan").getJSONObject(0).put("nama", "Online Baru")
        val snapshotLama = JSONObject()
            .put("auth", JSONObject().put("userId", 7))
            .put(
                "data",
                JSONObject(empty.toString()).put("lahan", JSONArray().put(row("id" to 1, "nama" to "Offline Lama"))),
            )
            .put("meta", meta("lahan:1" to metaEntry(3000, fields = JSONObject().put("nama", 3000))))
        val skipped = adoptOfflineChanges(snapshotLama, data, meta, base, 7, SystemTime)
        assertEquals(0, skipped.applied)
        assertEquals("Online Baru", data.getJSONArray("lahan").getJSONObject(0).getString("nama"))
    }

    @Test
    fun `adoptOfflineChanges menolak snapshot akun lain`() {
        val snapshot = JSONObject()
            .put("auth", JSONObject().put("userId", 8))
            .put("data", JSONObject(emptyData().toString()))
            .put("meta", JSONObject())
            .put("base", JSONObject().put("version", 1).put("data", emptyData()))
        val result = adoptOfflineChanges(snapshot, emptyData(), JSONObject(), BaseState(1, emptyData(), JSONObject()), 7, SystemTime)
        assertEquals(0, result.applied)
    }
    // ============ REGRESI PERBAIKAN AUDIT ============

    @Test
    fun `f berisi id dari server tidak memicu push ulang`() {
        val record = row("id" to 1, "nama" to "Kebun")
        val d = data("lahan" to JSONArray().put(record))
        val baseMeta = meta(
            "lahan:1" to metaEntry(
                2000,
                fields = JSONObject().put("id", 2000).put("nama", 2000),
            ),
        )
        val localMeta = meta(
            "lahan:1" to metaEntry(2000, fields = JSONObject().put("nama", 2000)),
        )
        val now: TimeProvider = TimeProvider { 3000L }
        val changes = computeChangesFor(d.deepCopy(), localMeta, BaseState(1, d, baseMeta), now)
        assertEquals(0, changes.size)
    }

    @Test
    fun `stampChanges mempertahankan timestamp lama dan menstempel field terhapus`() {
        val meta = meta(
            "lahan:1" to metaEntry(
                100,
                fields = JSONObject().put("nama", 100).put("luas", 100).put("catatan", 100),
            ),
        )
        val before = data(
            "lahan" to JSONArray().put(row("id" to 1, "nama" to "A", "luas" to 10, "catatan" to "x")),
        )
        val after = data(
            "lahan" to JSONArray().put(row("id" to 1, "nama" to "B", "luas" to 10)),
        )
        stampChanges(before, after, meta, 200L)
        val f = meta.getJSONObject("lahan:1").getJSONObject("f")
        assertEquals(200L, f.getLong("nama"))
        assertEquals(100L, f.getLong("luas"))
        assertEquals(200L, f.getLong("catatan"))
        assertTrue(!f.has("id"))
    }

    @Test
    fun `merge penjualan mempertahankan pembeli baru dari dua perangkat`() {
        fun sale(id: Long, pembeli: String) = row(
            "id" to id,
            "pembeli" to pembeli,
            "tglJual" to "2026-01-02",
            "kuantitasJual" to 5,
            "hargaSatuan" to 1000,
        )
        fun panen(sales: JSONArray) = row(
            "id" to 3, "musimId" to 9, "kuantitas" to 100, "satuan" to "kg",
            "penjualan" to sales,
        )
        fun full(p: JSONObject): JSONObject = data(
            "lahan" to JSONArray().put(row("id" to 1, "nama" to "Kebun")),
            "musimTanam" to JSONArray().put(row("id" to 9, "lahanId" to 1, "komoditas" to "Cabai")),
            "panen" to JSONArray().put(p),
        )
        val baseMeta = meta(
            "lahan:1" to metaEntry(1000),
            "musimTanam:9" to metaEntry(1000),
            "panen:3" to metaEntry(1000, fields = JSONObject().put("penjualan", 1000)),
        )
        val base = BaseState(1, full(panen(JSONArray().put(sale(10, "Lama")))), baseMeta)
        val localData = full(
            panen(JSONArray().put(sale(10, "Lama")).put(sale(11, "Baru Lokal"))),
        )
        val localMeta = JSONObject(baseMeta.toString())
        localMeta.getJSONObject("panen:3").put("u", 2000)
        val remoteData = full(
            panen(JSONArray().put(sale(10, "Lama")).put(sale(12, "Baru Remote"))),
        )
        val remoteMeta = JSONObject(baseMeta.toString())
        remoteMeta.getJSONObject("panen:3").put("u", 3000)
        val remote = RemoteState(2, "perangkat-b", remoteData, remoteMeta)

        val merged = mergeData(base, localData, localMeta, remote, "perangkat-a")
        val sales = merged.data.getJSONArray("panen").getJSONObject(0).getJSONArray("penjualan")
        assertEquals(3, sales.length())
        val buyers = (0 until sales.length()).map { sales.getJSONObject(it).getString("pembeli") }.toSet()
        assertEquals(setOf("Lama", "Baru Lokal", "Baru Remote"), buyers)
    }

    @Test
    fun `mergeData menombstone anak yatim dari induk terhapus`() {
        val baseData = data(
            "lahan" to JSONArray().put(row("id" to 1, "nama" to "Kebun")),
            "musimTanam" to JSONArray().put(row("id" to 9, "lahanId" to 1, "komoditas" to "Cabai")),
            "aktivitas" to JSONArray().put(row("id" to 5, "musimId" to 9, "jenis" to "Pupuk")),
        )
        val baseMeta = meta(
            "lahan:1" to metaEntry(1000),
            "musimTanam:9" to metaEntry(1000),
            "aktivitas:5" to metaEntry(1000),
        )
        val base = BaseState(1, baseData, baseMeta)

        val localMeta = JSONObject(baseMeta.toString())
        stampChanges(baseData, emptyData(), localMeta, 2000L)

        val remoteData = JSONObject(baseData.toString())
        remoteData.getJSONArray("aktivitas").getJSONObject(0).put("catatan", "editan remote")
        val remoteMeta = JSONObject(baseMeta.toString())
        remoteMeta.getJSONObject("aktivitas:5").put("u", 3000)
        val remote = RemoteState(2, "perangkat-b", remoteData, remoteMeta)

        val merged = mergeData(base, emptyData(), localMeta, remote, "perangkat-a")
        assertEquals(0, merged.data.getJSONArray("musimTanam").length())
        assertEquals(0, merged.data.getJSONArray("aktivitas").length())
        assertEquals(1, merged.meta.getJSONObject("aktivitas:5").getInt("d"))
    }

    // ============ SAPROTAN: STOK TURUNAN ============

    @Test
    fun `migrasi stokDasar menghitung stok lama ditambah pemakaian tercatat`() {
        val input = data(
            "aktivitas" to JSONArray()
                .put(row("id" to 5, "musimId" to 9, "saprotanId" to 2, "saprotanJumlah" to 3))
                .put(row("id" to 6, "musimId" to 9, "saprotanId" to 2, "saprotanJumlah" to 2)),
            "saprotan" to JSONArray().put(
                row("id" to 2, "nama" to "Pupuk Urea", "satuan" to "kg", "stok" to 10, "stokMin" to 1, "harga" to 2500),
            ),
        )
        val normalized = normalizeDataShape(input)
        val saprotan = normalized.getJSONArray("saprotan").getJSONObject(0)
        assertEquals(15.0, saprotan.num("stokDasar"), 0.0)
        assertEquals(10.0, stokEfektifSaprotan(normalized, saprotan), 0.0)
    }

    @Test
    fun `stok efektif langsung berkurang oleh aktivitas tertaut baru`() {
        val input = data(
            "aktivitas" to JSONArray()
                .put(row("id" to 5, "musimId" to 9, "saprotanId" to 2, "saprotanJumlah" to 3)),
            "saprotan" to JSONArray().put(
                row("id" to 2, "nama" to "Pupuk Urea", "satuan" to "kg", "stok" to 10, "stokDasar" to 13, "stokMin" to 1, "harga" to 2500),
            ),
        )
        val normalized = normalizeDataShape(input)
        val saprotan = normalized.getJSONArray("saprotan").getJSONObject(0)
        assertEquals(13.0, saprotan.num("stokDasar"), 0.0)
        assertEquals(10.0, stokEfektifSaprotan(normalized, saprotan), 0.0)

        normalized.getJSONArray("aktivitas").put(
            row("id" to 7, "musimId" to 9, "saprotanId" to 2, "saprotanJumlah" to 4),
        )
        assertEquals(6.0, stokEfektifSaprotan(normalized, saprotan), 0.0)
    }

    @Test
    fun `hitungLabaRugi memasukkan nilai pemakaian saprotan ke biaya`() {
        val d = data(
            "saprotan" to JSONArray().put(
                row("id" to 7, "nama" to "Pestisida X", "satuan" to "liter", "stok" to 2, "stokMin" to 0, "harga" to 50000),
            ),
            "aktivitas" to JSONArray().put(
                row("id" to 1, "musimId" to 9, "nominal" to 20000, "saprotanId" to 7, "saprotanJumlah" to 1),
            ),
            "panen" to JSONArray().put(
                row(
                    "id" to 3, "musimId" to 9, "kuantitas" to 10, "satuan" to "kg",
                    "penjualan" to JSONArray().put(
                        row("id" to 31, "panenId" to 3, "kuantitasJual" to 10, "hargaSatuan" to 20000),
                    ),
                ),
            ),
        )
        val (biaya, pendapatan, laba) = hitungLabaRugi(d, 9)
        // Tunai/upah 20.000 + terpakai 1 liter dari harga 2 liter Rp100.000 = 50.000
        assertEquals(70000.0, biaya, 0.0)
        assertEquals(200000.0, pendapatan, 0.0)
        assertEquals(130000.0, laba, 0.0)
    }

    @Test
    fun `saprotanUntukJenis hanya menampilkan kategori relevan`() {
        fun item(id: Long, kategori: String) = row("id" to id, "nama" to "Item$id", "kategori" to kategori)
        val items = listOf(
            item(1, "Pupuk"), item(2, "Pestisida"), item(3, "Benih"),
            item(4, "Alat"), item(5, "Lainnya"),
        )
        fun ids(jenis: String) = saprotanUntukJenis(items, jenis).map { it.idOf() }
        assertEquals(listOf(1L), ids("Pemupukan"))
        assertEquals(listOf(2L), ids("Penyemprotan"))
        assertEquals(listOf(2L), ids("Penyiangan"))
        assertEquals(listOf(3L, 4L), ids("Penanaman"))
        assertTrue(ids("Pengairan").isEmpty())
        assertTrue(ids("Panen").isEmpty())
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), ids("Lainnya"))
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), ids("Jenis Bebas"))
    }

    @Test
    fun `sortSaprotanByUpdated mengurutkan dari yang terakhir diubah`() {
        val rows = listOf(
            row("id" to 1, "updatedAt" to "2026-12-01"),
            row("id" to 2, "updatedAt" to "2026-12-05"),
            row("id" to 3, "updatedAt" to "2026-12-03"),
        )
        assertEquals(listOf(2L, 3L, 1L), sortSaprotanByUpdated(rows).map { it.idOf() })
    }

    @Test
    fun `sortSaprotanByUpdated memakai createdAt dan id sebagai cadangan`() {
        val rows = listOf(
            row("id" to 4, "createdAt" to "2026-11-01"),
            row("id" to 9, "updatedAt" to "2026-12-05"),
            row("id" to 7, "updatedAt" to "2026-12-05"),
        )
        assertEquals(listOf(9L, 7L, 4L), sortSaprotanByUpdated(rows).map { it.idOf() })
    }

    @Test
    fun `sortSaprotanByUpdated membedakan waktu dalam hari yang sama`() {
        val rows = listOf(
            row("id" to 1, "updatedAt" to "2026-12-05T09:00:00.000Z"),
            row("id" to 2, "updatedAt" to "2026-12-05T10:00:00.000Z"),
        )
        assertEquals(listOf(2L, 1L), sortSaprotanByUpdated(rows).map { it.idOf() })
    }

    @Test
    fun `riwayat aktivitas memasukkan nilai stok terpakai`() {
        val d = data(
            "lahan" to JSONArray().put(row("id" to 1, "nama" to "Kebun")),
            "musimTanam" to JSONArray().put(
                row("id" to 9, "lahanId" to 1, "komoditas" to "Cabai", "tglMulai" to "2026-11-01"),
            ),
            "saprotan" to JSONArray().put(
                row("id" to 7, "nama" to "Pestisida X", "satuan" to "liter", "stok" to 2, "stokDasar" to 2, "harga" to 50000),
            ),
            "aktivitas" to JSONArray().put(
                row(
                    "id" to 1, "musimId" to 9, "tanggal" to "2026-12-01", "jenis" to "Penyemprotan",
                    "kategori" to "Pestisida", "sarana" to "Pestisida X", "jumlah" to 1, "satuan" to "liter",
                    "nominal" to 20000, "saprotanId" to 7, "saprotanJumlah" to 1,
                ),
            ),
        )
        val item = buildCombinedHistory(d).first { it.type == "aktivitas" }
        assertEquals(70000.0, item.amount ?: -1.0, 0.0)
    }

    @Test
    fun `riwayat tanggal sama diurutkan id terbaru lebih dulu`() {
        val d = data(
            "lahan" to JSONArray().put(row("id" to 1, "nama" to "Kebun")),
            "musimTanam" to JSONArray().put(
                row("id" to 9, "lahanId" to 1, "komoditas" to "Cabai", "tglMulai" to "2026-11-01"),
            ),
            "aktivitas" to JSONArray()
                .put(row("id" to 100, "musimId" to 9, "tanggal" to "2026-12-01", "jenis" to "Pemupukan", "nominal" to 10))
                .put(row("id" to 200, "musimId" to 9, "tanggal" to "2026-12-01", "jenis" to "Penyemprotan", "nominal" to 20)),
        )
        val aktivitas = buildCombinedHistory(d).filter { it.type == "aktivitas" }
        assertEquals(listOf(200L, 100L), aktivitas.map { it.sortId })
    }

}
