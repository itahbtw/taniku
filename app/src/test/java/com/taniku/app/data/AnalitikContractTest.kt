package com.taniku.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/**
 * Tes kontrak analitik panen & harga web (JS) x Android (Kotlin).
 * Kasus dibaca dari tests/fixtures/analitik-contract.json yang sama dengan
 * tests/analitik.test.js di sisi web.
 */
class AnalitikContractTest {

    private fun loadFixture(): JSONObject {
        val rel = "tests/fixtures/analitik-contract.json"
        val candidates = listOf(
            File(rel),
            File("../$rel"),
            File("../../$rel"),
            File("../../../$rel"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Fixture analitik tidak ditemukan dari ${File("").absolutePath}")
        return JSONObject(file.readText())
    }

    @Test
    fun `kontrak analitik dari fixture bersama`() {
        val cases = loadFixture().getJSONArray("cases")
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val name = c.getString("name")
            val panenArr = c.getJSONArray("panen")
            val panenList = (0 until panenArr.length()).map { panenArr.getJSONObject(it) }
            val actual = hitungAnalitikPanen(
                panenList = panenList,
                biaya = c.getDouble("biaya"),
                pendapatan = c.getDouble("pendapatan"),
                laba = c.getDouble("laba"),
            )
            val exp = c.getJSONObject("expected")

            assertEquals("$name.hasData", exp.getBoolean("hasData"), actual.hasData)
            assertEquals("$name.satuan", exp.getString("satuan"), actual.satuan)
            assertEquals("$name.totalPanen", exp.getDouble("totalPanen"), actual.totalPanen, 1e-9)

            if (exp.isNull("hpp")) assertNull("$name.hpp", actual.hpp)
            else assertEquals("$name.hpp", exp.getLong("hpp"), actual.hpp)

            if (exp.isNull("avgHarga")) assertNull("$name.avgHarga", actual.avgHarga)
            else assertEquals("$name.avgHarga", exp.getLong("avgHarga"), actual.avgHarga)

            if (exp.isNull("minHarga")) assertNull("$name.minHarga", actual.minHarga)
            else assertEquals("$name.minHarga", exp.getDouble("minHarga"), actual.minHarga!!, 1e-9)

            if (exp.isNull("maxHarga")) assertNull("$name.maxHarga", actual.maxHarga)
            else assertEquals("$name.maxHarga", exp.getDouble("maxHarga"), actual.maxHarga!!, 1e-9)

            if (exp.isNull("marginPct")) assertNull("$name.marginPct", actual.marginPct)
            else assertEquals("$name.marginPct", exp.getInt("marginPct"), actual.marginPct)

            val expPoints = exp.getJSONArray("points")
            assertEquals("$name.points.size", expPoints.length(), actual.points.size)
            for (j in 0 until expPoints.length()) {
                val ep = expPoints.getJSONObject(j)
                val ap = actual.points[j]
                assertEquals("$name.points[$j].tanggal", ep.getString("tanggal"), ap.tanggal)
                assertEquals("$name.points[$j].harga", ep.getDouble("harga"), ap.harga, 1e-9)
                assertEquals("$name.points[$j].label", ep.getString("label"), ap.label)
            }
        }
    }
}
