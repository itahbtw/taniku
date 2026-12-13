package com.taniku.app.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Tes kontrak bersama web (JS) x Android (Kotlin) — fase 3.
 * Kasus dan expected dibaca dari tests/fixtures/shared-contract.json yang
 * sama dengan yang dipakai tests/shared-contract.test.js di sisi web.
 */
class SharedContractTest {

    private fun loadFixture(): JSONObject {
        val rel = "tests/fixtures/shared-contract.json"
        val candidates = listOf(
            File(rel),
            File("../$rel"),
            File("../../$rel"),
            File("../../../$rel"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Fixture kontrak tidak ditemukan dari ${File("").absolutePath}")
        return JSONObject(file.readText())
    }

    private fun assertJsonEquals(expected: Any?, actual: Any?, path: String = "$") {
        when (expected) {
            is JSONObject -> {
                val act = actual as? JSONObject
                assertNotNull("$path: bukan JSONObject: $actual", act)
                val expKeys = expected.keys().asSequence().toSet()
                val actKeys = act!!.keys().asSequence().toSet()
                assertEquals("$path: kunci berbeda", expKeys, actKeys)
                expKeys.forEach { k -> assertJsonEquals(expected.opt(k), act.opt(k), "$path.$k") }
            }
            is JSONArray -> {
                val act = actual as? JSONArray
                assertNotNull("$path: bukan JSONArray: $actual", act)
                assertEquals("$path: panjang array", expected.length(), act!!.length())
                for (i in 0 until expected.length()) {
                    assertJsonEquals(expected.opt(i), act.opt(i), "$path[$i]")
                }
            }
            is Number -> {
                val act = actual as? Number
                assertNotNull("$path: bukan Number: $actual", act)
                assertEquals("$path", expected.toDouble(), act!!.toDouble(), 1e-9)
            }
            else -> assertEquals("$path", expected, actual)
        }
    }

    private fun normFieldMap(f: JSONObject?): JSONObject {
        val out = JSONObject()
        f?.keys()?.forEach { out.put(it, "T") }
        return out
    }

    private fun normChanges(changes: List<Change>): JSONArray {
        val out = JSONArray()
        changes.map { it.toServerJson() }
            .sortedBy { it.optString("uid") }
            .forEach { ch ->
                out.put(
                    JSONObject().apply {
                        put("uid", ch.optString("uid"))
                        put("key", ch.optString("key"))
                        put("id", ch.optLong("id"))
                        put("d", ch.optInt("d", 0))
                        put("rec", ch.optJSONObject("rec"))
                        put("f", normFieldMap(ch.optJSONObject("f")))
                    },
                )
            }
        return out
    }

    private fun normMeta(meta: JSONObject): JSONObject {
        val out = JSONObject()
        meta.keys().asSequence().toList().sorted().forEach { uid ->
            val e = meta.optJSONObject(uid) ?: JSONObject()
            out.put(
                uid,
                JSONObject().apply {
                    put("u", "T")
                    put("d", e.optInt("d", 0))
                    put("f", normFieldMap(e.optJSONObject("f")))
                    if (e.has("rec")) put("rec", e.optJSONObject("rec"))
                },
            )
        }
        return out
    }

    @Test
    fun `kontrak emptyData lengkap enam koleksi`() {
        val fixture = loadFixture()
        assertJsonEquals(fixture.getJSONObject("emptyData"), emptyData())
    }

    @Test
    fun `kontrak merge dari fixture bersama`() {
        val cases = loadFixture().getJSONArray("merge")
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val baseObj = c.getJSONObject("base")
            val localObj = c.getJSONObject("local")
            val remoteObj = c.getJSONObject("remote")
            val base = BaseState(
                version = baseObj.optInt("version", 0),
                data = JSONObject(baseObj.getJSONObject("data").toString()),
                meta = JSONObject(baseObj.getJSONObject("meta").toString()),
            )
            val remote = RemoteState(
                version = remoteObj.optInt("version", 0),
                deviceId = remoteObj.optString("deviceId"),
                data = JSONObject(remoteObj.getJSONObject("data").toString()),
                meta = JSONObject(remoteObj.getJSONObject("meta").toString()),
            )
            val result = mergeData(
                base,
                JSONObject(localObj.getJSONObject("data").toString()),
                JSONObject(localObj.getJSONObject("meta").toString()),
                remote,
                c.optString("localDeviceId", "dev-lokal"),
            )
            val expected = c.getJSONObject("expected")
            assertJsonEquals(
                expected.getJSONObject("data"),
                result.data,
                "${c.optString("name")}.data",
            )
            assertJsonEquals(
                expected.getJSONObject("meta"),
                result.meta,
                "${c.optString("name")}.meta",
            )
        }
    }

    @Test
    fun `kontrak stok dari fixture bersama`() {
        val cases = loadFixture().getJSONArray("stok")
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val data = JSONObject(c.getJSONObject("data").toString())
            val row = JSONObject(c.getJSONObject("row").toString())
            assertEquals(
                c.optString("name"),
                c.getDouble("expectedStok"),
                stokEfektifSaprotan(data, row),
                1e-9,
            )
            assertEquals(
                c.optString("name"),
                c.getDouble("expectedKapasitas"),
                saprotanKapasitasOf(row),
                1e-9,
            )
        }
    }

    @Test
    fun `kontrak stok untuk edit dari fixture bersama`() {
        val cases = loadFixture().getJSONArray("stokUntukEdit")
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val data = JSONObject(c.getJSONObject("data").toString())
            val row = JSONObject(c.getJSONObject("row").toString())
            val existing = if (c.has("existing") && !c.isNull("existing")) {
                JSONObject(c.getJSONObject("existing").toString())
            } else {
                null
            }
            assertEquals(
                c.optString("name"),
                c.getDouble("expectedTersedia"),
                stokTersediaUntukItem(data, row, existing),
                1e-9,
            )
        }
    }

    @Test
    fun `kontrak penjualan dari fixture bersama`() {
        val cases = loadFixture().getJSONArray("penjualan")
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val panen = JSONObject(c.getJSONObject("panen").toString())
            val expected = c.getJSONObject("expected")
            assertEquals(c.optString("name"), expected.getDouble("terjual"), terjualOf(panen), 1e-9)
            assertEquals(c.optString("name"), expected.getDouble("sisa"), sisaOf(panen), 1e-9)
            assertEquals(c.optString("name"), expected.getDouble("pendapatan"), pendapatanOf(panen), 1e-9)
        }
    }

    @Test
    fun `kontrak computeChanges dari fixture bersama`() {
        val cases = loadFixture().getJSONArray("computeChanges")
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val data = JSONObject(c.getJSONObject("data").toString())
            val meta = JSONObject(c.getJSONObject("meta").toString())
            val baseMeta = JSONObject(c.getJSONObject("baseMeta").toString())
            val changes = computeChangesFor(
                data,
                meta,
                BaseState(meta = baseMeta),
                TimeProvider { 1700000000000L },
            )
            val expected = c.getJSONObject("expected")
            assertJsonEquals(
                expected.getJSONArray("changes"),
                normChanges(changes),
                "${c.optString("name")}.changes",
            )
            assertJsonEquals(
                expected.getJSONObject("meta"),
                normMeta(meta),
                "${c.optString("name")}.meta",
            )
            assertTrue(true)
        }
    }
}
