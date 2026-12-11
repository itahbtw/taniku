package com.taniku.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Keadaan server saat pull terakhir. */
data class BaseState(
    val version: Int = 0,
    val data: JSONObject = emptyData(),
    val meta: JSONObject = JSONObject(),
)

/** Respons GET /sync.php. */
data class RemoteState(
    val version: Int = 0,
    val deviceId: String = "",
    val data: JSONObject = emptyData(),
    val meta: JSONObject = JSONObject(),
)

data class MergeResult(val data: JSONObject, val meta: JSONObject)

/** Satu perubahan yang siap dikirim ke server. */
data class Change(
    val uid: String,
    val key: String,
    val id: Long,
    val deleted: Boolean,
    val rec: JSONObject,
    val fields: JSONObject,
) {
    fun toServerJson(): JSONObject = JSONObject().apply {
        put("uid", uid)
        put("key", key)
        put("id", id)
        put("d", if (deleted) 1 else 0)
        put("rec", rec)
        put("f", fields)
    }
}

data class AdoptResult(val applied: Int, val data: JSONObject, val base: BaseState)

fun interface TimeProvider {
    fun now(): Long
}

object SystemTime : TimeProvider {
    override fun now(): Long = System.currentTimeMillis()
}

fun mapOf(items: JSONArray?, key: String): LinkedHashMap<String, JSONObject> {
    val map = LinkedHashMap<String, JSONObject>()
    items?.objects()?.forEach { row ->
        if (row.has("id")) map[uidOf(key, row.idOf())] = row
    }
    return map
}

private fun metaU(meta: JSONObject?, uid: String): Long =
    meta?.optJSONObject(uid)?.optLong("u", 0L) ?: 0L

private fun liveMeta(u: Long, fields: JSONObject?): JSONObject = JSONObject().apply {
    put("u", u)
    put("d", 0)
    put("f", fields?.deepCopy() ?: JSONObject())
}

private fun tombstone(u: Long, rec: JSONObject): JSONObject = JSONObject().apply {
    put("u", u)
    put("d", 1)
    put("rec", rec.deepCopy())
    put("f", JSONObject())
}

private val MISSING = Any()

private fun fieldValue(row: JSONObject, field: String): Any =
    if (row.has(field)) (row.opt(field) ?: JSONObject.NULL) else MISSING

/** Salinan timestamp field tanpa `id` (id tidak pernah berubah antar perangkat). */
private fun normalizedF(fields: JSONObject?): JSONObject {
    val out = JSONObject()
    fields?.keys()?.asSequence()?.forEach { field ->
        if (field != "id") out.put(field, fields.opt(field))
    }
    return out
}

/** Gabung daftar penjualan per id: tambahan pembeli dari kedua perangkat dipertahankan. */
private fun mergePenjualan(
    baseArr: JSONArray?,
    localArr: JSONArray?,
    remoteArr: JSONArray?,
): JSONArray {
    fun byId(arr: JSONArray?): LinkedHashMap<String, JSONObject> {
        val map = LinkedHashMap<String, JSONObject>()
        arr?.objects()?.forEach { sale ->
            val id = toText(sale.opt("id"))
            if (id.isNotEmpty() && id != "0") map[id] = sale
        }
        return map
    }
    val baseMap = byId(baseArr)
    val localMap = byId(localArr)
    val remoteMap = byId(remoteArr)
    val order = LinkedHashSet<String>()
    order += baseMap.keys
    order += localMap.keys
    order += remoteMap.keys
    val result = JSONArray()
    order.forEach { id ->
        val b = baseMap[id]
        val l = localMap[id]
        val r = remoteMap[id]
        val chosen: JSONObject? = when {
            l != null && r != null -> when {
                stableStringify(l) == stableStringify(r) -> l
                b != null && stableStringify(l) == stableStringify(b) -> r
                b != null && stableStringify(r) == stableStringify(b) -> l
                // Keduanya mengedit penjualan yang sama: ambil yang tanggalnya
                // lebih baru; seri -> versi lokal (perangkat ini).
                r.optString("tglJual") > l.optString("tglJual") -> r
                else -> l
            }
            l != null -> if (b == null || stableStringify(l) != stableStringify(b)) l else null
            r != null -> if (b == null || stableStringify(r) != stableStringify(b)) r else null
            else -> null
        }
        if (chosen != null) result.put(chosen.deepCopy())
    }
    // Penjualan tanpa id (data sangat lama) dipertahankan dari sisi lokal.
    if (localMap.isEmpty() && remoteMap.isEmpty()) {
        localArr?.objects()?.forEach { result.put(it.deepCopy()) }
    }
    return result
}

/**
 * Port mergeData() versi web: menggabungkan data lokal dan server dengan
 * metadata per field. Perubahan field dari dua perangkat digabung; konflik
 * hapus-vs-ubah diselesaikan berdasarkan waktu server, lalu deviceId.
 */
fun mergeData(
    base: BaseState,
    local: JSONObject,
    localMeta: JSONObject,
    remote: RemoteState,
    deviceId: String,
): MergeResult {
    val result = emptyData()
    val mergedMeta = JSONObject()
    val baseData = base.data
    val baseMeta = base.meta
    val remoteData = remote.data

    Collections.ALL.forEach { key ->
        val baseMap = mapOf(baseData.optJSONArray(key), key)
        val localMap = mapOf(local.optJSONArray(key), key)
        val remoteMap = mapOf(remoteData.optJSONArray(key), key)
        val uids = LinkedHashSet<String>()
        uids += baseMap.keys
        uids += localMap.keys
        uids += remoteMap.keys
        val out = result.getJSONArray(key)

        uids.forEach { uid ->
            val b = metaU(baseMeta, uid)
            val l = metaU(localMeta, uid)
            val r = metaU(remote.meta, uid)
            val localChanged = l > b
            val remoteChanged = r > b

            val localMetaEntry = localMeta.optJSONObject(uid) ?: JSONObject()
            val remoteMetaEntry = remote.meta.optJSONObject(uid) ?: JSONObject()
            val localDeleted = localMetaEntry.optInt("d", 0) != 0
            val remoteDeleted = remoteMetaEntry.optInt("d", 0) != 0
            val maxU = maxOf(b, l, r)

            // Konflik hapus-vs-ubah: pemenangnya yang waktunya lebih baru.
            if (localChanged && remoteChanged && (localDeleted || remoteDeleted)) {
                val winner = when {
                    l == r -> if (deviceId >= remote.deviceId) "local" else "remote"
                    l > r -> "local"
                    else -> "remote"
                }
                val winMeta = if (winner == "local") localMetaEntry else remoteMetaEntry
                val winRec = winMeta.optJSONObject("rec")
                if (winMeta.optInt("d", 0) != 0 && winRec != null) {
                    mergedMeta.put(uid, tombstone(maxU, winRec))
                } else if (winner == "local" && localMap.containsKey(uid)) {
                    out.put(localMap.getValue(uid).deepCopy())
                    mergedMeta.put(uid, liveMeta(maxU, localMetaEntry.optJSONObject("f")))
                } else if (remoteMap.containsKey(uid)) {
                    out.put(remoteMap.getValue(uid).deepCopy())
                    mergedMeta.put(uid, liveMeta(maxU, remoteMetaEntry.optJSONObject("f")))
                }
                return@forEach
            }

            // Kedua sisi mengubah record yang sama tanpa hapus: gabung per field.
            if (localChanged && remoteChanged && !localDeleted && !remoteDeleted) {
                val localRow = localMap[uid] ?: JSONObject()
                val remoteRow = remoteMap[uid] ?: JSONObject()
                val baseRow = baseMap[uid] ?: JSONObject()
                val localFields = localMetaEntry.optJSONObject("f") ?: JSONObject()
                val remoteFields = remoteMetaEntry.optJSONObject("f") ?: JSONObject()
                val fields = LinkedHashSet<String>()
                fields += baseRow.keys().asSequence().toList()
                fields += localRow.keys().asSequence().toList()
                fields += remoteRow.keys().asSequence().toList()

                val row = JSONObject().apply { put("id", uid.substringAfter(':').toLong()) }
                val mergedFields = JSONObject()
                fields.forEach { field ->
                    if (field == "id") return@forEach
                    val lf = toNumber(localFields.opt(field))
                    val rf = toNumber(remoteFields.opt(field))
                    val value: Any = when {
                        field == "penjualan" -> mergePenjualan(
                            baseRow.optJSONArray(field),
                            localRow.optJSONArray(field),
                            remoteRow.optJSONArray(field),
                        )
                        lf > rf -> fieldValue(localRow, field)
                        rf > lf -> fieldValue(remoteRow, field)
                        localRow.has(field) -> localRow.opt(field) ?: JSONObject.NULL
                        remoteRow.has(field) -> remoteRow.opt(field) ?: JSONObject.NULL
                        else -> fieldValue(baseRow, field)
                    }
                    if (value !== MISSING) row.put(field, cloneJson(value))
                    mergedFields.put(field, numberForJson(maxOf(lf, rf)))
                }
                out.put(row)
                mergedMeta.put(uid, liveMeta(maxU, mergedFields))
                return@forEach
            }

            val source = when {
                localChanged -> "local"
                remoteChanged -> "remote"
                localMap.containsKey(uid) -> "local"
                remoteMap.containsKey(uid) -> "remote"
                else -> "base"
            }
            val chosen = when (source) {
                "local" -> localMap[uid]
                "remote" -> remoteMap[uid]
                else -> baseMap[uid]
            }
            val deleted = when (source) {
                "local" -> localDeleted
                "remote" -> remoteDeleted
                else -> false
            }
            if (chosen != null && !deleted) out.put(chosen.deepCopy())
            if (deleted) {
                val winMeta = if (source == "local") localMetaEntry else remoteMetaEntry
                mergedMeta.put(uid, tombstone(maxU, winMeta.optJSONObject("rec") ?: chosen ?: JSONObject()))
            } else {
                val winFields = when (source) {
                    "local" -> localMetaEntry.optJSONObject("f")
                    "remote" -> remoteMetaEntry.optJSONObject("f")
                    else -> null
                }
                mergedMeta.put(uid, liveMeta(maxU, winFields))
            }
        }
    }
    // Integritas referensial: record anak yang induknya terhapus (atau tidak
    // ada) tidak boleh hidup kembali hanya karena editnya lebih baru dari
    // tombstone induk. Anak yatim diubah menjadi tombstone agar ikut terkirim
    // sebagai penghapusan, bukan muncul sebagai data yang tak bisa dihapus UI.
    fun tombstoneU(uid: String): Long = maxOf(
        metaU(baseMeta, uid), metaU(localMeta, uid), metaU(remote.meta, uid), metaU(mergedMeta, uid),
    )
    val liveLahanIds = result.optJSONArray(Collections.LAHAN)?.objects()
        ?.map { it.idOf() }?.toSet() ?: emptySet()
    val keptMusim = JSONArray()
    val liveMusimIds = mutableSetOf<Long>()
    result.optJSONArray(Collections.MUSIM)?.objects()?.forEach { row ->
        val uid = uidOf(Collections.MUSIM, row.idOf())
        val lahanId = toNumber(row.opt("lahanId")).toLong()
        if (lahanId in liveLahanIds) {
            keptMusim.put(row)
            liveMusimIds += row.idOf()
        } else {
            val parentU = tombstoneU(uidOf(Collections.LAHAN, lahanId))
            mergedMeta.put(uid, tombstone(maxOf(tombstoneU(uid), parentU), row))
        }
    }
    result.put(Collections.MUSIM, keptMusim)
    listOf(Collections.AKTIVITAS, Collections.PANEN).forEach { key ->
        val kept = JSONArray()
        result.optJSONArray(key)?.objects()?.forEach { row ->
            val uid = uidOf(key, row.idOf())
            val musimId = toNumber(row.opt("musimId")).toLong()
            if (musimId in liveMusimIds) {
                kept.put(row)
            } else {
                val parentU = tombstoneU(uidOf(Collections.MUSIM, musimId))
                mergedMeta.put(uid, tombstone(maxOf(tombstoneU(uid), parentU), row))
            }
        }
        result.put(key, kept)
    }
    return MergeResult(result, mergedMeta)
}

/**
 * Menentukan perubahan lokal yang belum ada di base (snapshot server
 * terakhir), setara computeChangesFor() versi web.
 */
fun computeChangesFor(
    data: JSONObject,
    meta: JSONObject,
    base: BaseState?,
    now: TimeProvider,
): List<Change> {
    val baseMeta = base?.meta ?: JSONObject()
    val changes = mutableListOf<Change>()

    // Pastikan setiap catatan lokal punya metadata, termasuk data lama.
    Collections.ALL.forEach { key ->
        data.optJSONArray(key)?.objects()?.forEach { row ->
            val uid = uidOf(key, row.idOf())
            val entry = meta.optJSONObject(uid)
            if (entry != null && entry.optInt("d", 0) == 0) return@forEach
            val timestamp = now.now()
            val fields = JSONObject()
            row.keys().asSequence().forEach { field ->
                if (field != "id") fields.put(field, timestamp)
            }
            meta.put(uid, JSONObject().apply {
                put("u", timestamp)
                put("d", 0)
                put("f", fields)
            })
        }
    }

    meta.keys().asSequence().toList().forEach { uid ->
        val current = meta.optJSONObject(uid) ?: JSONObject()
        val previous = baseMeta.optJSONObject(uid) ?: JSONObject()
        val changed = current.optLong("u", 0L) != previous.optLong("u", 0L) ||
            (current.optInt("d", 0) != 0) != (previous.optInt("d", 0) != 0) ||
            stableStringify(normalizedF(current.optJSONObject("f"))) !=
                stableStringify(normalizedF(previous.optJSONObject("f")))
        if (!changed) return@forEach

        val parts = uid.split(":")
        val key = parts.getOrNull(0) ?: return@forEach
        val id = parts.getOrNull(1)?.toLongOrNull() ?: return@forEach
        if (key !in Collections.ALL || id == 0L) return@forEach

        val record = if (current.optInt("d", 0) != 0) {
            current.optJSONObject("rec")
        } else {
            data.optJSONArray(key)?.objects()?.find { it.idOf() == id }
        } ?: return@forEach

        changes += Change(
            uid = uid,
            key = key,
            id = id,
            deleted = current.optInt("d", 0) != 0,
            rec = record.deepCopy(),
            fields = (current.optJSONObject("f") ?: JSONObject()).deepCopy(),
        )
    }
    return changes
}

/** Menandai record baru/berubah/dihapus setelah aksi pengguna. */
fun stampChanges(previous: JSONObject?, next: JSONObject, meta: JSONObject, now: Long) {    if (previous == null) return
    Collections.ALL.forEach { key ->
        val before = mapOf(previous.optJSONArray(key), key)
        val after = mapOf(next.optJSONArray(key), key)

        before.forEach { (uid, row) ->
            if (!after.containsKey(uid)) {
                meta.put(uid, JSONObject().apply {
                    put("u", now)
                    put("d", 1)
                    put("rec", row.deepCopy())
                    put("f", JSONObject())
                })
            }
        }

        after.forEach { (uid, row) ->
            val old = before[uid]
            if (old == null || stableStringify(old) != stableStringify(row)) {
                // Pertahankan timestamp field dari edit sebelumnya; hanya
                // field yang berubah pada simpan ini yang diperbarui. Field
                // yang dihapus ikut distempel agar penghapusannya bisa menang
                // dalam merge per field (mis. batal semua penjualan).
                val fields = meta.optJSONObject(uid)?.optJSONObject("f")?.deepCopy()
                    ?: JSONObject()
                fields.remove("id")
                val union = LinkedHashSet<String>()
                old?.keys()?.asSequence()?.forEach { union += it }
                row.keys().asSequence().forEach { union += it }
                union.forEach { field ->
                    if (field == "id") return@forEach
                    val oldHas = old != null && old.has(field)
                    val newHas = row.has(field)
                    if (old == null || oldHas != newHas ||
                        stableStringify(old.opt(field)) != stableStringify(row.opt(field))
                    ) {
                        fields.put(field, now)
                    }
                }
                meta.put(uid, JSONObject().apply {
                    put("u", now)
                    put("d", 0)
                    put("f", fields)
                })
            }
        }
    }
}

/**
 * Metadata setelah perubahan berhasil dikirim. Server menyimpan timestamp
 * per field yang dikirim klien (`f`), jadi salinan lokal mempertahankan
 * waktu edit tiap field; hanya waktu record (`u`) yang disamakan ke waktu
 * server agar tidak terdeteksi berubah lagi.
 */
fun markPushed(changes: List<Change>, meta: JSONObject, serverMs: Long): JSONObject {
    val next = meta.deepCopy()
    changes.forEach { change ->
        if (change.deleted) {
            next.put(change.uid, JSONObject().apply {
                put("u", serverMs)
                put("d", 1)
                put("rec", change.rec.deepCopy())
                put("f", JSONObject())
            })
        } else {
            val fields = normalizedF(change.fields)
            if (fields.length() == 0) {
                change.rec.keys().asSequence().forEach { field ->
                    if (field != "id") fields.put(field, serverMs)
                }
            }
            next.put(change.uid, JSONObject().apply {
                put("u", serverMs)
                put("d", 0)
                put("f", fields)
            })
        }
    }
    return next
}

/**
 * Menerapkan edit yang dibuat saat offline (halaman fallback WebView lama)
 * ke state sekarang. Snapshot boleh berasal dari perangkat ini saja.
 */
fun adoptOfflineChanges(
    snapshot: JSONObject,
    data: JSONObject,
    meta: JSONObject,
    base: BaseState,
    authUserId: Long?,
    now: TimeProvider,
): AdoptResult {
    val snapData = snapshot.optJSONObject("data") ?: return AdoptResult(0, data, base)
    val snapBaseObj = snapshot.optJSONObject("base") ?: return AdoptResult(0, data, base)

    fun userIdOf(obj: JSONObject?): String {
        val raw = obj?.opt("userId") ?: return ""
        return if (toNumber(raw) != 0.0) toText(raw) else ""
    }

    val snapshotUserId = userIdOf(snapshot.optJSONObject("auth"))
    val stateUserId = if (authUserId != null && authUserId != 0L) authUserId.toString() else ""
    // Jangan mencampur data tamu dengan data akun (atau akun berbeda).
    if (snapshotUserId != stateUserId) return AdoptResult(0, data, base)

    val snapshotMeta = snapshot.optJSONObject("meta")?.deepCopy() ?: JSONObject()
    val snapBase = BaseState(
        version = snapBaseObj.optInt("version", 0),
        data = snapBaseObj.optJSONObject("data") ?: emptyData(),
        meta = snapBaseObj.optJSONObject("meta") ?: JSONObject(),
    )
    val changes = computeChangesFor(snapData, snapshotMeta, snapBase, now)

    var applied = 0
    changes.forEach { change ->
        val snapshotEntry = snapshotMeta.optJSONObject(change.uid) ?: JSONObject()
        val currentEntry = meta.optJSONObject(change.uid) ?: JSONObject()
        // Jangan timpa perubahan yang lebih baru di state sekarang.
        if (snapshotEntry.optLong("u", 0L) < currentEntry.optLong("u", 0L)) return@forEach

        if (change.deleted) {
            val filtered = JSONArray()
            data.optJSONArray(change.key)?.objects()?.forEach { row ->
                if (row.idOf() != change.id) filtered.put(row)
            }
            data.put(change.key, filtered)
        } else {
            val list = data.optJSONArray(change.key) ?: JSONArray().also { data.put(change.key, it) }
            var index = -1
            for (i in 0 until list.length()) {
                if (list.optJSONObject(i)?.idOf() == change.id) {
                    index = i
                    break
                }
            }
            if (index >= 0) list.put(index, change.rec.deepCopy()) else list.put(change.rec.deepCopy())
        }
        meta.put(change.uid, snapshotEntry.deepCopy())
        applied++
    }
    if (applied == 0) return AdoptResult(0, data, base)

    val newData = normalizeDataShape(data)
    val currentVersion = base.version
    val snapshotVersion = snapBase.version
    // Base offline adalah keadaan server sebelum edit offline. Pakai bila
    // lebih baru agar perubahan tadi terdeteksi sebagai perubahan lokal.
    val newBase = if (snapBaseObj.has("data") && (snapshotVersion > currentVersion || currentVersion == 0)) {
        BaseState(snapshotVersion, normalizeDataShape(snapBase.data), snapBase.meta.deepCopy())
    } else {
        base
    }
    return AdoptResult(applied, newData, newBase)
}
