package com.taniku.app.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.taniku.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Sumber kebenaran aplikasi: data lokal, metadata sinkron per field, sesi akun,
 * dan antrean sinkronisasi ke REST API Taniku yang sama dengan versi web.
 */
class TanikuRepository(context: Context, private val scope: CoroutineScope) {

    private val app = context.applicationContext
    private val store = LocalStore(app)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    var data: JSONObject = emptyData()
        private set
    var meta: JSONObject = JSONObject()
        private set

    private var base = BaseState()
    private var savedData: JSONObject? = null
    @Volatile
    private var auth: Auth? = null
    private var lastUserId: Long? = null
    private var suffix = ""
    private var activeMusimId: Long? = null
    @Volatile
    private var timeOffsetMs: Long = 0
    @Volatile
    private var deviceIdValue: String = ""
    private var syncing = false
    private var syncTimer: Job? = null
    private var syncQueued = false
    private var syncGeneration = 0L
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val envelopeScheduled = AtomicBoolean(false)
    private val snapshotScheduled = AtomicBoolean(false)
    @Volatile private var loadComplete = false
    private var authBusy = false
    private var accountBusy = false
    private var foreground = true
    private var initialized = false
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var undoKey: String? = null
    private var undoRecord: JSONObject? = null
    private var toastCounter = 0L

    private val timeProvider = TimeProvider { System.currentTimeMillis() + timeOffsetMs }

    private val api = ApiClient(
        baseUrl = BuildConfig.API_BASE_URL,
        authProvider = { auth },
        authUpdater = { updated ->
            // Abaikan pembaruan sesi akun lama yang selesai setelah pengguna
            // berganti akun.
            if (auth == null || auth?.userId == updated.userId) {
                auth = updated
                store.set(StorageKeys.AUTH, updated.toJson().toString())
                _uiState.update { it.copy(auth = updated) }
            }
        },
        onServerTime = { serverSeconds ->
            val offset = serverSeconds * 1000 - System.currentTimeMillis()
            timeOffsetMs = offset
            store.set(StorageKeys.TIME_OFFSET, offset.toString())
        },
    )

    // ============ LIFECYCLE ============

    fun start() {
        if (initialized) return
        initialized = true
        scope.launch {
            withContext(Dispatchers.IO) {
                store.migrateLegacyPrefs()
                loadEverything()
            }
        }
    }

    private fun loadEverything() {
        timeOffsetMs = store.get(StorageKeys.TIME_OFFSET)?.toLongOrNull() ?: 0
        deviceIdValue = store.get(StorageKeys.DEVICE_ID) ?: generateDeviceId().also {
            store.set(StorageKeys.DEVICE_ID, it)
        }
        val theme = store.get(StorageKeys.THEME)
        auth = Auth.fromJson(store.get(StorageKeys.AUTH))
        lastUserId = store.get(StorageKeys.LAST_USER)?.toLongOrNull()
        setAccountKeys(auth?.userId)
        data = loadData()
        meta = loadMeta(data)
        savedData = data.deepCopy()
        base = loadBase()
        loadComplete = true
        activeMusimId = store.get(StorageKeys.ACTIVE_MUSIM)?.toLongOrNull()

        val adopted = adoptLegacySnapshot()
        persistSnapshot()

        _uiState.update {
            it.copy(
                ready = true,
                auth = auth,
                authSkipped = store.get(StorageKeys.AUTH_SKIP) != null,
                themePalette = ThemePalette.fromKey(store.get(StorageKeys.PALETTE)),
                betaChannel = store.get(StorageKeys.BETA) == "1",
                themeMode = when (theme) {
                    "dark" -> ThemeMode.DARK
                    "amoled" -> ThemeMode.AMOLED
                    "light" -> ThemeMode.LIGHT
                    else -> ThemeMode.SYSTEM
                },
                selectedMusimId = activeMusimId,
                showWelcome = auth == null && store.get(StorageKeys.AUTH_SKIP) == null,
                online = isOnline(),
                revision = it.revision + 1,
            )
        }
        if (adopted > 0) toast("Perubahan offline dipulihkan — menyinkronkan…", ToastType.SUCCESS)
        registerNetwork()
        if (auth != null) syncNow()
        scope.launch { autoSyncLoop() }
        scope.launch { checkForUpdate(silent = true) }
    }

    fun dispose() {
        networkCallback?.let {
            try {
                (app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager)
                    .unregisterNetworkCallback(it)
            } catch (e: Exception) {
            }
        }
        networkCallback = null
    }

    fun setForeground(value: Boolean) {
        foreground = value
        if (value) {
            // Status jaringan bisa sudah berubah saat aplikasi di latar belakang.
            val online = isOnline()
            _uiState.update { it.copy(online = online) }
            if (online) syncNow()
            checkForUpdate(silent = true)
        }
    }

    // ============ STATE ============

    private fun bump(selectedMusimId: Long? = activeMusimId) {
        _uiState.update { it.copy(revision = it.revision + 1, selectedMusimId = selectedMusimId) }
    }

    private fun toast(text: String, type: ToastType = ToastType.INFO, undoable: Boolean = false) {
        val message = ToastMessage(++toastCounter, text, type, undoable)
        _uiState.update { it.copy(toast = message, canUndo = undoable) }
    }

    /** Menampilkan pesan dari UI (mis. error validasi form). */
    fun message(text: String, type: ToastType = ToastType.INFO) = toast(text, type)

    fun consumeToast(id: Long) {
        _uiState.update { if (it.toast?.id == id) it.copy(toast = null) else it }
    }

    fun dismissWelcome() {
        _uiState.update { it.copy(showWelcome = false) }
    }

    fun skipAuth() {
        store.set(StorageKeys.AUTH_SKIP, "1")
        _uiState.update {
            it.copy(
                authSkipped = true,
                showWelcome = false,
                showOnboarding = store.get(StorageKeys.ONBOARDING) == null,
            )
        }
    }

    fun finishOnboarding() {
        store.set(StorageKeys.ONBOARDING, "1")
        _uiState.update { it.copy(showOnboarding = false) }
    }

    fun dismissAuthPrompt() {
        _uiState.update { it.copy(authPrompt = null) }
    }

    fun clearPendingVerification() {
        _uiState.update { it.copy(pendingVerificationEmail = null) }
    }

    fun dismissUpdate() {
        _uiState.update { it.copy(update = null) }
    }

    // ============ THEME ============

    fun setThemeMode(mode: ThemeMode) {
        store.set(StorageKeys.THEME, when (mode) {
            ThemeMode.SYSTEM -> ""
            ThemeMode.DARK -> "dark"
            ThemeMode.AMOLED -> "amoled"
            ThemeMode.LIGHT -> "light"
        })
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setThemePalette(palette: ThemePalette) {
        store.set(StorageKeys.PALETTE, palette.key)
        _uiState.update { it.copy(themePalette = palette) }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
    }

    fun setBetaChannel(enabled: Boolean) {
        if (enabled) store.set(StorageKeys.BETA, "1") else store.remove(StorageKeys.BETA)
        store.remove(StorageKeys.UPDATE_NOTIFIED)
        store.remove(StorageKeys.UPDATE_CHECK)
        _uiState.update { it.copy(betaChannel = enabled) }
    }

    // ============ PERSISTENSI ============

    private fun setAccountKeys(userId: Long?) {
        val effective = userId ?: lastUserId
        suffix = if (effective != null && effective != 0L) "_$effective" else ""
        if (effective != null && effective != 0L) {
            lastUserId = effective
            store.set(StorageKeys.LAST_USER, effective.toString())
        }
    }

    private fun storageKey() = "taniku_v1$suffix"
    private fun metaKey() = "taniku_meta_v1$suffix"
    private fun baseKey() = "taniku_sync_base_v1$suffix"

    /** Envelope atomik {data, meta, base} dalam satu file; null bila format lama/rusak. */
    private fun loadEnvelope(): JSONObject? {
        val raw = store.get(storageKey()) ?: return null
        return try {
            val json = JSONObject(raw)
            if (json.has("data") && json.has("meta") && json.has("base")) json else null
        } catch (e: Exception) {
            null
        }
    }

    private fun loadData(): JSONObject {
        loadEnvelope()?.optJSONObject("data")?.let { return normalizeDataShape(it) }
        val raw = store.get(storageKey())
        if (raw != null) {
            return try {
                normalizeDataShape(JSONObject(raw))
            } catch (e: Exception) {
                emptyData()
            }
        }
        val fresh = emptyData()
        store.set(storageKey(), fresh.toString())
        return fresh
    }

    private fun loadMeta(loaded: JSONObject): JSONObject {
        var result = JSONObject()
        try {
            val rawMeta = loadEnvelope()?.optJSONObject("meta")?.toString() ?: store.get(metaKey())
            rawMeta?.let { result = JSONObject(it) }
        } catch (e: Exception) {
        }
        var added = false
        Collections.ALL.forEach { key ->
            loaded.optJSONArray(key)?.objects()?.forEach { row ->
                val uid = uidOf(key, row.idOf())
                val entry = result.optJSONObject(uid)
                if (entry == null || !entry.has("u")) {
                    result.put(uid, JSONObject().apply {
                        put("u", serverNow())
                        put("d", 0)
                    })
                    added = true
                } else if (entry.optInt("d", 0) == 0 && !entry.has("f")) {
                    val fields = JSONObject()
                    row.keys().asSequence().forEach { field ->
                        if (field != "id") fields.put(field, entry.optLong("u"))
                    }
                    entry.put("f", fields)
                    added = true
                }
            }
        }
        if (added || store.get(metaKey()) == null) {
            val envNow = loadEnvelope()
            if (envNow != null) {
                envNow.put("meta", result)
                store.set(storageKey(), envNow.toString())
            } else {
                store.set(metaKey(), result.toString())
            }
        }
        return result
    }

    private fun loadBase(): BaseState {
        loadEnvelope()?.optJSONObject("base")?.let { json ->
            return BaseState(
                version = json.optInt("version", 0),
                data = json.optJSONObject("data") ?: emptyData(),
                meta = json.optJSONObject("meta") ?: JSONObject(),
            )
        }
        val raw = store.get(baseKey()) ?: return BaseState()
        return try {
            val json = JSONObject(raw)
            BaseState(
                version = json.optInt("version", 0),
                data = json.optJSONObject("data") ?: emptyData(),
                meta = json.optJSONObject("meta") ?: JSONObject(),
            )
        } catch (e: Exception) {
            BaseState()
        }
    }

    private fun baseJsonString(): String = JSONObject().apply {
        put("version", base.version)
        put("data", base.data)
        put("meta", base.meta)
    }.toString()

    private fun persistData() {
        if (loadComplete) enqueueEnvelope() else store.set(storageKey(), data.toString())
    }

    private fun persistMeta() {
        if (loadComplete) enqueueEnvelope() else store.set(metaKey(), meta.toString())
    }

    private fun persistBase() {
        if (loadComplete) enqueueEnvelope() else store.set(baseKey(), baseJsonString())
    }

    /** Satu penulisan atomik data+meta+base; digabung bila dipanggil beruntun. */
    private fun enqueueEnvelope() {
        if (!envelopeScheduled.compareAndSet(false, true)) return
        val key = storageKey()
        val content = JSONObject().apply {
            put("v", 1)
            put("data", data)
            put("meta", meta)
            put("base", JSONObject().apply {
                put("version", base.version)
                put("data", base.data)
                put("meta", base.meta)
            })
        }.toString()
        persistScope.launch {
            envelopeScheduled.set(false)
            try {
                store.set(key, content)
            } catch (e: Exception) {
            }
        }
    }

    private fun persistSnapshot() {
        val content = try {
            JSONObject().apply {
                put("data", data)
                put("meta", meta)
                put("auth", auth?.toJson() ?: JSONObject.NULL)
                put("base", JSONObject().apply {
                    put("version", base.version)
                    put("data", base.data)
                    put("meta", base.meta)
                })
                put("savedAt", System.currentTimeMillis())
            }.toString()
        } catch (e: Exception) {
            return
        }
        if (!loadComplete) {
            store.set(StorageKeys.OFFLINE_SNAPSHOT, content)
            return
        }
        if (!snapshotScheduled.compareAndSet(false, true)) return
        persistScope.launch {
            snapshotScheduled.set(false)
            try {
                store.set(StorageKeys.OFFLINE_SNAPSHOT, content)
            } catch (e: Exception) {
            }
        }
    }

    // ============ WAKTU & PERANGKAT ============

    private fun serverNow(): Long = System.currentTimeMillis() + timeOffsetMs

    private fun deviceId(): String = deviceIdValue

    private fun generateDeviceId(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val suffixRandom = (1..8).map { chars.random() }.joinToString("")
        return System.currentTimeMillis().toString(36) + "-" + suffixRandom
    }

    private fun jamSekarang(): String =
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID")).format(Date())

    // ============ KONEKSI ============

    private fun isOnline(): Boolean {
        return try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            true
        }
    }

    private fun registerNetwork() {
        try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onNetworkChanged()
                override fun onLost(network: Network) = onNetworkChanged()
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) =
                    onNetworkChanged()
            }
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        } catch (e: Exception) {
        }
    }

    private fun onNetworkChanged() {
        scope.launch {
            val online = isOnline()
            _uiState.update { it.copy(online = online) }
            if (online && foreground) syncNow()
        }
    }

    private suspend fun autoSyncLoop() {
        while (currentCoroutineContext().isActive) {
            delay(30_000)
            val online = isOnline()
            _uiState.update { it.copy(online = online) }
            if (foreground && auth != null && online) syncNow()
        }
    }

    // ============ SINKRONISASI ============

    private fun updateSync(phase: SyncPhase, message: String) {
        _uiState.update { it.copy(syncPhase = phase, syncMessage = message) }
    }

    private fun scheduleSync() {
        if (auth == null) {
            updateSync(SyncPhase.IDLE, "Data tersimpan lokal")
            return
        }
        if (!isOnline()) {
            updateSync(SyncPhase.OFFLINE, "Offline — data tersimpan di perangkat")
            return
        }
        if (syncing) {
            // Jangan buang permintaan ini: jalankan lagi begitu sync selesai.
            syncQueued = true
            return
        }
        syncTimer?.cancel()
        syncTimer = scope.launch {
            delay(1500)
            syncNow()
        }
    }

    fun syncNow(manual: Boolean = false) {
        val syncAuth = auth
        if (syncAuth == null) {
            if (manual) toast("Masuk dulu untuk menyinkronkan", ToastType.INFO)
            return
        }
        if (syncing) {
            syncQueued = true
            return
        }
        if (!isOnline()) {
            updateSync(SyncPhase.OFFLINE, "Offline — data tersimpan di perangkat")
            if (manual) toast("Offline — perubahan akan disinkronkan saat online", ToastType.INFO)
            return
        }
        syncing = true
        updateSync(SyncPhase.SYNCING, "Menyinkronisasi…")
        scope.launch {
            var attempt = 2
            try {
                while (true) {
                    try {
                        val remoteJson = withContext(Dispatchers.IO) {
                            api.request("/sync.php", null, "GET", authOverride = syncAuth)
                        }
                        // Akun berganti/keluar saat sinkron berjalan: batalkan.
                        if (auth?.userId != syncAuth.userId) return@launch
                        val remote = RemoteState(
                            version = remoteJson.optInt("version", 0),
                            deviceId = remoteJson.optString("deviceId"),
                            data = remoteJson.optJSONObject("data") ?: emptyData(),
                            meta = remoteJson.optJSONObject("meta") ?: JSONObject(),
                        )
                        if (!remoteJson.optBoolean("empty", false)) {
                            val merged = mergeData(base, data, meta, remote, deviceId())
                            applyMerged(merged, remote.version, remote)
                        }
                        // Snapshot data/meta saat POST disusun. Edit/hapus/import
                        // yang terjadi selama POST berlangsung tidak boleh ikut
                        // tercatat sebagai sudah terkirim di base.
                        val pushGeneration = syncGeneration
                        val pushMetaOrig = meta.deepCopy()
                        val pushData = data.deepCopy()
                        val pushMeta = meta.deepCopy()
                        val changes = computeChangesFor(pushData, pushMeta, base, timeProvider)
                        if (changes.isNotEmpty()) {
                            if (auth?.userId != syncAuth.userId) return@launch
                            val payload = JSONObject().apply {
                                put(
                                    "baseVersion",
                                    if (remoteJson.optBoolean("empty", false)) 0 else remote.version,
                                )
                                put("changes", JSONArray().apply { changes.forEach { put(it.toServerJson()) } })
                                put("deviceId", deviceId())
                            }
                            val response = withContext(Dispatchers.IO) {
                                api.request("/sync.php", payload, "POST", authOverride = syncAuth)
                            }
                            if (auth?.userId != syncAuth.userId) return@launch
                            if (syncGeneration != pushGeneration) {
                                // Data lokal diganti (import/ambil-server) saat POST
                                // berjalan; base sudah dipegang operasi itu. Sinkron
                                // ulang dari GET agar tidak menimpa base baru.
                                scheduleSync()
                                return@launch
                            }
                            applyPushed(changes, response, pushData, pushMetaOrig, pushMeta)
                        }
                        updateSync(SyncPhase.OK, "Tersinkron ${jamSekarang()}")
                        if (manual) toast("Sinkronisasi selesai", ToastType.SUCCESS)
                        break
                    } catch (e: ApiException) {
                        if ((e.code == "VERSION_CONFLICT" || e.status >= 500) && attempt > 0) {
                            attempt--
                            delay(1000L * (3 - attempt))
                            continue
                        }
                        throw e
                    }
                }
            } catch (e: ApiException) {
                if (e.code == "UNAUTHORIZED") {
                    updateSync(SyncPhase.ERROR, "Sesi berakhir. Silakan masuk lagi.")
                    _uiState.update {
                        it.copy(authPrompt = "Sesi berakhir. Silakan masuk lagi.")
                    }
                } else {
                    updateSync(SyncPhase.ERROR, e.message ?: "Sinkronisasi gagal")
                    if (e.code == "VERSION_CONFLICT") {
                        _uiState.update {
                            it.copy(
                                syncConflict = SyncConflict(
                                    e.message ?: "Data berubah di perangkat lain.",
                                ),
                            )
                        }
                    } else if (manual) {
                        toast(e.message ?: "Sinkronisasi gagal", ToastType.ERROR)
                    }
                }
            } finally {
                syncing = false
                if (syncQueued) {
                    syncQueued = false
                    scheduleSync()
                }
            }
        }
    }

    fun dismissSyncConflict() {
        _uiState.update { it.copy(syncConflict = null) }
    }

    fun retrySyncAfterConflict() {
        dismissSyncConflict()
        syncNow(manual = true)
    }

    /** Ambil data server dan buang perubahan lokal yang belum terkirim. */
    fun useServerAfterConflict() {
        val syncAuth = auth ?: return
        dismissSyncConflict()
        scope.launch {
            try {
                val remoteJson = withContext(Dispatchers.IO) {
                    api.request("/sync.php", null, "GET", authOverride = syncAuth)
                }
                if (auth?.userId != syncAuth.userId) return@launch
                val remote = RemoteState(
                    version = remoteJson.optInt("version", 0),
                    deviceId = remoteJson.optString("deviceId"),
                    data = remoteJson.optJSONObject("data") ?: emptyData(),
                    meta = remoteJson.optJSONObject("meta") ?: JSONObject(),
                )
                applyMerged(MergeResult(remote.data, remote.meta), remote.version, remote)
                updateSync(SyncPhase.OK, "Data server dipakai")
                toast("Data server diambil. Perubahan lokal yang belum terkirim dibuang.", ToastType.SUCCESS)
            } catch (e: ApiException) {
                updateSync(SyncPhase.ERROR, e.message ?: "Gagal mengambil data server")
                toast(e.message ?: "Gagal mengambil data server", ToastType.ERROR)
            }
        }
    }

    private fun applyMerged(merged: MergeResult, version: Int, remote: RemoteState) {
        syncGeneration++
        data = normalizeDataShape(merged.data)
        meta = merged.meta
        savedData = data.deepCopy()
        // Pertahankan musim yang sedang dipilih jika masih aktif. Tanpa ini,
        // setiap sinkronisasi mengembalikan kartu ke musim paling atas.
        val lahanIds = lahanList().map { it.idOf() }.toSet()
        val kept = activeMusimId?.takeIf { id ->
            musimList().any {
                it.idOf() == id &&
                    it.optString("status") == "aktif" &&
                    toNumber(it.opt("lahanId")).toLong() in lahanIds
            }
        }
        activeMusimId = kept
        if (kept == null) {
            store.remove(StorageKeys.ACTIVE_MUSIM)
        } else {
            store.set(StorageKeys.ACTIVE_MUSIM, kept.toString())
        }
        persistData()
        persistMeta()
        base = BaseState(version, normalizeDataShape(remote.data), remote.meta.deepCopy())
        persistBase()
        persistSnapshot()
        bump(selectedMusimId = kept)
    }

    private fun applyPushed(
        changes: List<Change>,
        response: JSONObject,
        pushData: JSONObject,
        pushMetaOrig: JSONObject,
        pushMeta: JSONObject,
    ) {
        val serverMs = if (response.has("serverTime")) response.optLong("serverTime") * 1000 else serverNow()
        val pushedMeta = markPushed(changes, pushMeta, serverMs)
        // Hanya record yang tidak diubah lokal selama POST yang meta lokalnya
        // disamakan dengan keadaan terkirim. Record yang diedit/dihapus saat
        // POST mempertahankan metadata lokalnya agar terkirim pada sync berikut.
        changes.forEach { change ->
            val live = meta.optJSONObject(change.uid)
            val orig = pushMetaOrig.optJSONObject(change.uid)
            if (stableStringify(live) == stableStringify(orig)) {
                pushedMeta.optJSONObject(change.uid)?.let { meta.put(change.uid, it.deepCopy()) }
            }
        }
        base = BaseState(response.optInt("version", base.version), pushData.deepCopy(), pushedMeta.deepCopy())
        persistMeta()
        persistBase()
        persistSnapshot()
    }

    private fun adoptLegacySnapshot(): Int {
        val raw = store.get(StorageKeys.OFFLINE_SNAPSHOT) ?: return 0
        val snapshot = try {
            JSONObject(raw)
        } catch (e: Exception) {
            return 0
        }
        val result = adoptOfflineChanges(snapshot, data, meta, base, auth?.userId, timeProvider)
        if (result.applied == 0) return 0
        data = result.data
        base = result.base
        savedData = data.deepCopy()
        persistData()
        persistMeta()
        persistBase()
        return result.applied
    }

    // ============ SIMPAN PERUBAHAN ============

    private fun saveData() {
        stampChanges(savedData, data, meta, serverNow())
        savedData = data.deepCopy()
        persistData()
        persistMeta()
        persistScope.launch {
            store.set(StorageKeys.DATA_SAVED_AT, System.currentTimeMillis().toString())
        }
        persistSnapshot()
        scheduleSync()
        bump()
    }

    // ============ AKUN ============

    /** Pindahkan data tamu (termasuk hasil impor cadangan) ke key akun baru. */
    private fun migrateGuestDataTo(userId: Long, guestSuffix: String) {
        val target = "_$userId"
        val pairs = listOf(
            "taniku_v1$guestSuffix" to "taniku_v1$target",
            "taniku_meta_v1$guestSuffix" to "taniku_meta_v1$target",
            "taniku_sync_base_v1$guestSuffix" to "taniku_sync_base_v1$target",
        )
        // Hanya bila akun ini belum pernah dipakai di perangkat ini.
        if (store.get(pairs.first().second) != null) return
        pairs.forEach { (src, dst) ->
            store.get(src)?.let { store.set(dst, it) }
        }
    }

    private fun activateAccount(newAuth: Auth) {
        loadComplete = false
        val wasGuest = auth == null
        val guestSuffix = suffix
        auth = newAuth
        store.set(StorageKeys.AUTH, newAuth.toJson().toString())
        store.remove(StorageKeys.AUTH_SKIP)
        if (wasGuest) migrateGuestDataTo(newAuth.userId, guestSuffix)
        syncGeneration++
        setAccountKeys(newAuth.userId)
        data = loadData()
        meta = loadMeta(data)
        savedData = data.deepCopy()
        base = loadBase()
        loadComplete = true
        activeMusimId = null
        store.remove(StorageKeys.ACTIVE_MUSIM)
        _uiState.update {
            it.copy(
                auth = newAuth,
                authSkipped = false,
                showWelcome = false,
                showOnboarding = store.get(StorageKeys.ONBOARDING) == null,
                authPrompt = null,
                selectedMusimId = null,
                syncPhase = SyncPhase.SYNCING,
                syncMessage = "Menyinkronisasi…",
                revision = it.revision + 1,
            )
        }
        syncNow()
        persistSnapshot()
    }

    fun login(email: String, password: String) {
        if (authBusy) return
        authBusy = true
        setBusy(true)
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request(
                        "/auth.php",
                        JSONObject().put("action", "login").put("email", email.trim()).put("password", password),
                        "POST",
                    )
                }
                activateAccount(
                    Auth(
                        token = response.optString("token"),
                        refreshToken = response.optString("refreshToken"),
                        userId = response.optLong("userId"),
                        email = response.optString("email"),
                    ),
                )
                toast("Berhasil masuk", ToastType.SUCCESS)
            } catch (e: ApiException) {
                if (e.code == "EMAIL_NOT_VERIFIED") {
                    _uiState.update { it.copy(pendingVerificationEmail = email.trim()) }
                    toast(e.message ?: "Email belum diverifikasi", ToastType.ERROR)
                } else {
                    toast(e.message ?: "Gagal masuk", ToastType.ERROR)
                }
            } finally {
                authBusy = false
                setBusy(false)
            }
        }
    }

    fun register(email: String, password: String, confirmation: String, name: String) {
        if (password != confirmation) {
            toast("Konfirmasi kata sandi tidak sama", ToastType.ERROR)
            return
        }
        if (authBusy) return
        authBusy = true
        setBusy(true)
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request(
                        "/auth.php",
                        JSONObject().apply {
                            put("action", "register")
                            put("email", email.trim())
                            put("password", password)
                            put("password_confirmation", confirmation)
                            if (name.isNotBlank()) put("name", name.trim())
                        },
                        "POST",
                    )
                }
                if (response.optBoolean("needsVerification", false)) {
                    _uiState.update { it.copy(pendingVerificationEmail = email.trim()) }
                    toast("Email verifikasi sudah dikirim", ToastType.SUCCESS)
                } else {
                    activateAccount(
                        Auth(
                            token = response.optString("token"),
                            refreshToken = response.optString("refreshToken"),
                            userId = response.optLong("userId"),
                            email = response.optString("email"),
                        ),
                    )
                    toast("Berhasil masuk", ToastType.SUCCESS)
                }
            } catch (e: ApiException) {
                toast(e.message ?: "Gagal mendaftar", ToastType.ERROR)
            } finally {
                authBusy = false
                setBusy(false)
            }
        }
    }

    fun resendVerification(email: String) {
        if (accountBusy) return
        accountBusy = true
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request(
                        "/auth.php",
                        JSONObject().put("action", "resend").put("email", email.trim()),
                        "POST",
                    )
                }
                toast(response.optString("message", "Email verifikasi dikirim ulang"), ToastType.SUCCESS)
            } catch (e: ApiException) {
                toast(e.message ?: "Gagal mengirim ulang", ToastType.ERROR)
            } finally {
                accountBusy = false
            }
        }
    }

    fun forgotPassword(email: String, onSuccess: () -> Unit = {}) {
        if (accountBusy) return
        accountBusy = true
        setBusy(true)
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request(
                        "/auth.php",
                        JSONObject().put("action", "forgot").put("email", email.trim()),
                        "POST",
                    )
                }
                toast(response.optString("message", "Tautan reset dikirim"), ToastType.SUCCESS)
                onSuccess()
            } catch (e: ApiException) {
                toast(e.message ?: "Gagal mengirim tautan", ToastType.ERROR)
            } finally {
                accountBusy = false
                setBusy(false)
            }
        }
    }

    fun resetPassword(
        token: String,
        password: String,
        confirmation: String,
        onSuccess: () -> Unit = {},
    ) {
        scope.launch {
            setBusy(true)
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request(
                        "/auth.php",
                        JSONObject()
                            .put("action", "reset")
                            .put("token", token.trim())
                            .put("password", password)
                            .put("password_confirmation", confirmation),
                        "POST",
                    )
                }
                toast(response.optString("message", "Kata sandi diganti"), ToastType.SUCCESS)
                onSuccess()
            } catch (e: ApiException) {
                toast(e.message ?: "Gagal mengganti kata sandi", ToastType.ERROR)
            } finally {
                setBusy(false)
            }
        }
    }

    fun logout() {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    api.request("/auth.php", JSONObject().put("action", "logout"), "POST")
                }
            } catch (e: Exception) {
            }
            clearLocalSession(wipe = false)
            toast("Telah keluar. Data akun disembunyikan dari perangkat ini.", ToastType.SUCCESS)
        }
    }

    fun logoutAllDevices() {
        if (accountBusy) return
        accountBusy = true
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request("/auth.php", JSONObject().put("action", "logout_all"), "POST")
                }
                clearLocalSession(wipe = false)
                toast(response.optString("message", "Semua perangkat dikeluarkan"), ToastType.SUCCESS)
            } catch (e: ApiException) {
                toast(e.message ?: "Gagal", ToastType.ERROR)
            } finally {
                accountBusy = false
            }
        }
    }

    fun deleteAccount(password: String, confirmation: String) {
        if (accountBusy) return
        accountBusy = true
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request(
                        "/auth.php",
                        JSONObject().put("action", "delete_account")
                            .put("password", password)
                            .put("confirm", confirmation),
                        "POST",
                    )
                }
                clearLocalSession(wipe = true)
                toast(response.optString("message", "Akun dihapus"), ToastType.SUCCESS)
            } catch (e: ApiException) {
                toast(e.message ?: "Gagal menghapus akun", ToastType.ERROR)
            } finally {
                accountBusy = false
            }
        }
    }

    fun changePassword(current: String, newPassword: String, confirmation: String, onSuccess: () -> Unit = {}) {
        if (accountBusy) return
        accountBusy = true
        setBusy(true)
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request(
                        "/auth.php",
                        JSONObject().put("action", "change_password")
                            .put("current_password", current)
                            .put("new_password", newPassword)
                            .put("new_password_confirmation", confirmation),
                        "POST",
                    )
                }
                toast(response.optString("message", "Kata sandi diperbarui"), ToastType.SUCCESS)
                onSuccess()
            } catch (e: ApiException) {
                toast(e.message ?: "Gagal memperbarui kata sandi", ToastType.ERROR)
            } finally {
                accountBusy = false
                setBusy(false)
            }
        }
    }

    fun changeEmail(newEmail: String, password: String, onSuccess: () -> Unit = {}) {
        if (accountBusy) return
        accountBusy = true
        setBusy(true)
        scope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    api.request(
                        "/auth.php",
                        JSONObject().put("action", "change_email")
                            .put("new_email", newEmail.trim())
                            .put("password", password),
                        "POST",
                    )
                }
                val email = response.optString("email", newEmail.trim())
                auth?.let { current ->
                    val updated = current.copy(email = email)
                    auth = updated
                    store.set(StorageKeys.AUTH, updated.toJson().toString())
                    _uiState.update { it.copy(auth = updated) }
                }
                _uiState.update { it.copy(pendingVerificationEmail = email) }
                toast(response.optString("message", "Email diperbarui"), ToastType.SUCCESS)
                onSuccess()
            } catch (e: ApiException) {
                toast(e.message ?: "Gagal mengubah email", ToastType.ERROR)
            } finally {
                accountBusy = false
                setBusy(false)
            }
        }
    }

    private fun clearLocalSession(wipe: Boolean) {
        val userId = auth?.userId
        auth = null
        store.remove(StorageKeys.AUTH)
        store.remove(StorageKeys.LAST_USER)
        store.remove(StorageKeys.AUTH_SKIP)
        lastUserId = null
        if (wipe && userId != null) {
            store.remove("taniku_v1_$userId")
            store.remove("taniku_meta_v1_$userId")
            store.remove("taniku_sync_base_v1_$userId")
        }
        setAccountKeys(null)
        data = emptyData()
        meta = JSONObject()
        savedData = data.deepCopy()
        base = BaseState()
        activeMusimId = null
        store.remove(StorageKeys.OFFLINE_SNAPSHOT)
        store.remove(StorageKeys.DATA_SAVED_AT)
        store.remove(StorageKeys.ACTIVE_MUSIM)
        _uiState.update {
            it.copy(
                auth = null,
                selectedMusimId = null,
                authSkipped = false,
                syncPhase = SyncPhase.IDLE,
                syncMessage = "Data akun disembunyikan",
                revision = it.revision + 1,
            )
        }
    }

    private fun setBusy(value: Boolean) {
        _uiState.update { it.copy(busy = value) }
    }

    // ============ QUERY UNTUK UI ============

    fun lahanList(): List<JSONObject> = data.optJSONArray(Collections.LAHAN)?.objects() ?: emptyList()

    fun musimList(): List<JSONObject> = data.optJSONArray(Collections.MUSIM)?.objects() ?: emptyList()

    fun aktivitasList(): List<JSONObject> = data.optJSONArray(Collections.AKTIVITAS)?.objects() ?: emptyList()

    fun panenList(): List<JSONObject> = data.optJSONArray(Collections.PANEN)?.objects() ?: emptyList()

    fun saprotanList(): List<JSONObject> = data.optJSONArray(Collections.SAPROTAN)?.objects() ?: emptyList()

    fun saprotanById(id: Long): JSONObject? = saprotanList().find { it.idOf() == id }

    fun saprotanUsage(id: Long): Double = saprotanUsageById(data)[id] ?: 0.0

    fun stokEfektif(row: JSONObject): Double = stokEfektifSaprotan(data, row)

    fun stokTersediaUntukItem(row: JSONObject, existing: JSONObject?): Double =
        stokTersediaUntukItem(data, row, existing)

    /** Kapasitas bar stok: level terakhir saat stok diisi (restock memperbaruinya). */
    fun saprotanKapasitas(row: JSONObject): Double = saprotanKapasitasOf(row)

    /** Catat pergerakan stok (masuk/koreksi) untuk riwayat; dipanggil dari simpan Saprotan. */
    private fun catatPergerakanStok(row: JSONObject, delta: Double, harga: Double) {
        if (delta == 0.0) return
        val arr = data.optJSONArray(Collections.RIWAYAT_STOK)
            ?: JSONArray().also { data.put(Collections.RIWAYAT_STOK, it) }
        arr.put(JSONObject().apply {
            put("id", nextId(Collections.RIWAYAT_STOK))
            put("saprotanId", row.idOf())
            put("nama", row.text("nama"))
            put("kategori", row.text("kategori"))
            put("tanggal", today())
            put("jenis", if (delta > 0) "masuk" else "koreksi")
            putNumber("jumlah", delta)
            put("satuan", row.text("satuan"))
            putNumber("hargaSatuan", harga)
            putNumber("totalHarga", delta * harga)
        })
    }

    fun saprotanLinkedCount(id: Long): Int =
        aktivitasAll().count { it.optLong("saprotanId") == id }

    fun lahanById(id: Long): JSONObject? = lahanById(data, id)

    fun musimById(id: Long): JSONObject? = musimById(data, id)

    fun aktivitasById(id: Long): JSONObject? = aktivitasList().find { it.idOf() == id }

    fun panenById(id: Long): JSONObject? = panenList().find { it.idOf() == id }

    fun lahanMusim(lahanId: Long): List<JSONObject> = musimList().filter { toNumber(it.opt("lahanId")).toLong() == lahanId }

    fun aktivitasForMusim(musimId: Long): List<JSONObject> =
        aktivitasList().filter { toNumber(it.opt("musimId")).toLong() == musimId }
            .sortedByDescending { it.text("tanggal") }

    fun panenForMusim(musimId: Long): List<JSONObject> =
        panenList().filter { toNumber(it.opt("musimId")).toLong() == musimId }
            .sortedByDescending { it.text("tglPanen") }

    fun aktivitasAll(): List<JSONObject> {
        val musimIds = musimList().filter { m -> lahanList().any { it.idOf() == toNumber(m.opt("lahanId")).toLong() } }
            .map { it.idOf() }.toSet()
        return aktivitasList().filter { toNumber(it.opt("musimId")).toLong() in musimIds }
            .sortedByDescending { it.text("tanggal") }
    }

    fun panenAll(): List<JSONObject> {
        val musimIds = musimList().filter { m -> lahanList().any { it.idOf() == toNumber(m.opt("lahanId")).toLong() } }
            .map { it.idOf() }.toSet()
        return panenList().filter { toNumber(it.opt("musimId")).toLong() in musimIds }
            .sortedByDescending { it.text("tglPanen") }
    }

    fun activeMusim(): JSONObject? {
        val lahanIds = lahanList().map { it.idOf() }.toSet()
        val aktifList = musimList().filter {
            toNumber(it.opt("lahanId")).toLong() in lahanIds && it.optString("status") == "aktif"
        }
        if (aktifList.isEmpty()) return null
        return aktifList.find { it.idOf() == activeMusimId } ?: aktifList.first()
    }

    fun selectMusim(musimId: Long?) {
        activeMusimId = musimId
        if (musimId == null) store.remove(StorageKeys.ACTIVE_MUSIM) else store.set(StorageKeys.ACTIVE_MUSIM, musimId.toString())
        bump(selectedMusimId = musimId)
    }

    fun nextId(key: String): Long {
        // Lantai ID dari tombstone (meta) dan base server: dua perangkat yang
        // belum saling melihat record baru tidak boleh sama-sama mengambil
        // maxExisting + 1 untuk record yang berbeda.
        var floor = 0L
        meta.keys().asSequence().forEach { uid ->
            val parts = uid.split(":")
            if (parts.getOrNull(0) == key) {
                floor = maxOf(floor, parts.getOrNull(1)?.toLongOrNull() ?: 0L)
            }
        }
        base.data.optJSONArray(key)?.objects()?.forEach { row ->
            floor = maxOf(floor, row.idOf())
        }
        return nextId(key, data, serverNow(), floor)
    }

    // ============ CRUD LAHAN ============

    fun saveLahan(editId: Long?, nama: String, luas: Double, lokasi: String): String? {
        val cleanNama = nama.trim()
        val cleanLokasi = lokasi.trim()
        if (cleanNama.isEmpty() || !luas.isFinite() || luas <= 0 || cleanLokasi.isEmpty()) {
            return "Lengkapi data dengan benar"
        }
        if (cleanNama.toByteArray(Charsets.UTF_8).size > 500 ||
            cleanLokasi.toByteArray(Charsets.UTF_8).size > 500
        ) {
            return "Teks terlalu panjang (maksimal 500 karakter)"
        }
        if (lahanList().any { it.idOf() != (editId ?: 0L) && it.text("nama").lowercase() == cleanNama.lowercase() }) {
            return "Nama lahan sudah ada"
        }
        if (editId != null) {
            val existing = lahanById(editId) ?: return "Lahan tidak ditemukan"
            existing.put("nama", cleanNama)
            existing.putNumber("luas", luas)
            existing.put("lokasi", cleanLokasi)
        } else {
            data.getJSONArray(Collections.LAHAN).put(
                JSONObject().apply {
                    put("id", nextId(Collections.LAHAN))
                    put("nama", cleanNama)
                    putNumber("luas", luas)
                    put("lokasi", cleanLokasi)
                    put("createdAt", today())
                },
            )
        }
        saveData()
        return null
    }

    fun deleteLahan(id: Long): String? {
        val lahan = lahanById(id) ?: return null
        val lahanMusimList = lahanMusim(id)
        if (lahanMusimList.any { it.optString("status") == "aktif" }) {
            return "Tidak bisa hapus: tutup musim tanam aktif terlebih dahulu"
        }
        val musimIds = lahanMusimList.map { it.idOf() }.toSet()
        removeRows(Collections.MUSIM, { toNumber(it.opt("lahanId")).toLong() == id })
        removeRows(Collections.AKTIVITAS, { toNumber(it.opt("musimId")).toLong() in musimIds })
        removeRows(Collections.PANEN, { toNumber(it.opt("musimId")).toLong() in musimIds })
        removeRows(Collections.LAHAN, { it.idOf() == id })
        resetSelectedMusim(musimIds)
        saveData()
        return null
    }

    // ============ CRUD SAPROTAN ============

    fun saveSaprotan(
        editId: Long?,
        nama: String,
        kategori: String,
        satuan: String,
        stok: Double,
        stokMin: Double,
        harga: Double,
    ): String? {
        val cleanNama = nama.trim()
        val cleanSatuan = satuan.trim()
        if (cleanNama.isEmpty() || cleanSatuan.isEmpty() || !stok.isFinite() || stok < 0 ||
            !stokMin.isFinite() || stokMin < 0 || !harga.isFinite() || harga < 0
        ) {
            return "Lengkapi data dengan benar"
        }
        if (saprotanList().any {
                it.idOf() != (editId ?: 0L) && it.text("nama").lowercase() == cleanNama.lowercase()
            }
        ) {
            return "Nama saprotan sudah ada"
        }
        if (editId != null) {
            val row = saprotanById(editId) ?: return "Saprotan tidak ditemukan"
            val efektifSebelumnya = stokEfektif(row)
            val dasarLama = if (row.has("stokDasar") && row.opt("stokDasar") != JSONObject.NULL) {
                row.num("stokDasar")
            } else {
                row.num("stok")
            }
            row.put("nama", cleanNama)
            row.put("kategori", kategori.trim())
            row.put("satuan", cleanSatuan)
            val dasar = stok + saprotanUsage(editId)
            row.putNumber("stok", dasar)
            row.putNumber("stokDasar", dasar)
            // Perubahan stok lewat edit (restok atau koreksi) menetapkan kapasitas
            // baru ke angka hasil edit sehingga bar penuh lagi setelahnya;
            // edit yang tidak mengubah stok mempertahankan kapasitas terakhir.
            val kapasitas = when {
                stok != efektifSebelumnya -> stok
                row.has("stokKapasitas") && row.opt("stokKapasitas") != JSONObject.NULL -> row.num("stokKapasitas")
                else -> dasarLama
            }
            row.putNumber("stokKapasitas", kapasitas)
            row.putNumber("stokMin", stokMin)
            row.putNumber("harga", harga)
            row.put("updatedAt", today())
            catatPergerakanStok(row, stok - efektifSebelumnya, harga)
        } else {
            data.getJSONArray(Collections.SAPROTAN).put(
                JSONObject().apply {
                    put("id", nextId(Collections.SAPROTAN))
                    put("nama", cleanNama)
                    put("kategori", kategori.trim())
                    put("satuan", cleanSatuan)
                    putNumber("stok", stok)
                    putNumber("stokDasar", stok)
                    putNumber("stokKapasitas", stok)
                    putNumber("stokMin", stokMin)
                    putNumber("harga", harga)
                    put("createdAt", today())
                    put("updatedAt", today())
                },
            )
        }
        if (editId == null) {
            val baru = saprotanList().firstOrNull { it.text("nama").equals(cleanNama, ignoreCase = true) }
            if (baru != null && stok > 0) catatPergerakanStok(baru, stok, harga)
        }
        saveData()
        return null
    }

    /** Menambah stok item lama tanpa membuka mode edit. */
    fun tambahStokSaprotan(id: Long, jumlah: Double, harga: Double): String? {
        if (!jumlah.isFinite() || jumlah <= 0) return "Jumlah masuk harus > 0"
        if (!harga.isFinite() || harga < 0) return "Harga tidak valid"
        val row = saprotanById(id) ?: return "Saprotan tidak ditemukan"
        val dasar = if (row.has("stokDasar") && row.opt("stokDasar") != JSONObject.NULL) {
            row.num("stokDasar")
        } else {
            row.num("stok")
        }
        val baru = dasar + jumlah
        row.putNumber("stokDasar", baru)
        row.putNumber("stok", baru)
        val kapasitas = if (row.has("stokKapasitas") && row.opt("stokKapasitas") != JSONObject.NULL) {
            row.num("stokKapasitas")
        } else {
            dasar
        }
        row.putNumber("stokKapasitas", maxOf(kapasitas, baru))
        if (harga > 0) row.putNumber("harga", harga)
        row.put("updatedAt", today())
        catatPergerakanStok(row, jumlah, if (harga > 0) harga else row.num("harga"))
        saveData()
        return null
    }

    fun deleteSaprotan(id: Long) {
        removeRows(Collections.SAPROTAN) { it.idOf() == id }
        removeRows(Collections.RIWAYAT_STOK) { it.optLong("saprotanId") == id }
        saveData()
    }

    // ============ CRUD MUSIM ============

    fun saveMusim(lahanId: Long, komoditas: String, tglMulai: String): String? {
        val cleanKomoditas = komoditas.trim()
        if (cleanKomoditas.isEmpty() || tglMulai.isEmpty()) return "Lengkapi data"
        if (cleanKomoditas.toByteArray(Charsets.UTF_8).size > 500) return "Komoditas terlalu panjang"
        if (tglMulai > today()) return "Tanggal mulai tidak boleh masa depan"
        if (musimList().any { toNumber(it.opt("lahanId")).toLong() == lahanId && it.optString("status") == "aktif" }) {
            return "Lahan sudah punya musim aktif"
        }
        data.getJSONArray(Collections.MUSIM).put(
            JSONObject().apply {
                put("id", nextId(Collections.MUSIM))
                put("lahanId", lahanId)
                put("komoditas", cleanKomoditas)
                put("tglMulai", tglMulai)
                put("tglSelesai", JSONObject.NULL)
                put("status", "aktif")
            },
        )
        saveData()
        return null
    }

    fun closeMusim(id: Long) {
        val musim = musimById(id) ?: return
        musim.put("status", "selesai")
        musim.put("tglSelesai", today())
        resetSelectedMusim(setOf(id))
        saveData()
    }

    private fun resetSelectedMusim(musimIds: Set<Long>) {
        if (activeMusimId != null && activeMusimId in musimIds) {
            activeMusimId = null
            store.remove(StorageKeys.ACTIVE_MUSIM)
        }
    }

    // ============ CRUD AKTIVITAS ============

    /** Server menolak field teks > 500 byte; cegah record lokal meracuni batch sync. */
    private fun rowTooLong(row: JSONObject): Boolean =
        row.keys().asSequence().any { key ->
            val v = row.opt(key)
            v is String && v.toByteArray(Charsets.UTF_8).size > 500
        }

    fun saveAktivitas(editId: Long?, fields: JSONObject): String? {
        val jenis = fields.optString("jenis").trim()
        val kategori = fields.optString("kategori").trim()
        val tanggal = fields.optString("tanggal")
        val nominal = toNumber(fields.opt("nominal"))
        val jumlah = toNumber(fields.opt("jumlah"))
        val satuan = fields.optString("satuan").trim()
        if (jenis.isEmpty() || kategori.isEmpty()) return "Isi jenis dan kategori aktivitas"
        if (jumlah > 0 && satuan.isEmpty()) return "Isi satuan untuk jumlah tersebut"
        if (!jumlah.isFinite() || jumlah < 0) return "Jumlah tidak valid"
        // Nominal boleh 0 untuk semua aktivitas: kerja sendiri tanpa bantuan
        // tenaga kerja bayar, atau sarana dari stok Saprotan (biaya barangnya
        // tidak dihitung lagi di sini).
        val saranaClean = fields.optString("sarana").trim()
        if (!nominal.isFinite() || nominal < 0) return "Biaya tidak valid"
        if (tanggal > today()) return "Tanggal tidak boleh masa depan"

        val clean = JSONObject().apply {
            put("musimId", fields.optLong("musimId"))
            put("tanggal", tanggal)
            put("jenis", jenis)
            put("sarana", saranaClean)
            putNumber("jumlah", jumlah)
            put("satuan", satuan)
            put("kategori", kategori)
            putNumber("nominal", nominal)
            put("catatan", fields.optString("catatan").trim())
        }
        if (rowTooLong(clean)) return "Teks terlalu panjang (maksimal 500 karakter)"
        val target = if (editId != null) {
            val existing = aktivitasById(editId) ?: return "Aktivitas tidak ditemukan"
            clean.keys().asSequence().forEach { key -> existing.put(key, clean.opt(key)) }
            existing
        } else {
            JSONObject().put("id", nextId(Collections.AKTIVITAS)).apply {
                clean.keys().asSequence().forEach { key -> put(key, clean.opt(key)) }
            }.also { data.getJSONArray(Collections.AKTIVITAS).put(it) }
        }
        target.remove("saprotanId")
        target.remove("saprotanJumlah")
        val sarana = target.text("sarana")
        if (sarana.isNotEmpty() && jumlah > 0) {
            val match = saprotanList().find {
                it.text("nama").equals(sarana, ignoreCase = true) &&
                    it.text("satuan").equals(satuan, ignoreCase = true)
            }
            if (match != null) {
                target.put("saprotanId", match.idOf())
                target.putNumber("saprotanJumlah", jumlah)
                val sisa = stokEfektif(match)
                if (sisa < 0) {
                    toast(
                        "Stok ${match.text("nama")} tidak cukup (sisa ${jsNumber(sisa)} ${match.text("satuan")}) — pemakaian tetap dicatat",
                        ToastType.INFO,
                    )
                } else {
                    toast(
                        "Stok ${match.text("nama")} dikurangi ${jsNumber(jumlah)} ${match.text("satuan")}",
                        ToastType.SUCCESS,
                    )
                }
            } else if (!bolehTanpaSaprotan(sarana)) {
                val namaAda = saprotanList().firstOrNull {
                    it.text("nama").equals(sarana, ignoreCase = true)
                }
                toast(
                    if (namaAda != null) {
                        "Satuan $satuan tidak cocok dengan stok ${namaAda.text("nama")} (${namaAda.text("satuan")})"
                    } else {
                        "Sarana \"$sarana\" belum ada di stok Saprotan"
                    },
                    ToastType.INFO,
                )
            }
        }
        saveData()
        return null
    }

    private fun bolehTanpaSaprotan(nama: String): Boolean {
        val n = nama.trim().lowercase()
        return n == "air" || n.startsWith("air ") || n.contains("tenaga kerja") || n == "tenaga"
    }

    fun deleteAktivitas(id: Long) {
        val record = aktivitasById(id) ?: return
        removeRows(Collections.AKTIVITAS, { it.idOf() == id })
        undoKey = Collections.AKTIVITAS
        undoRecord = record.deepCopy()
        saveData()
        toast("Aktivitas dihapus", ToastType.SUCCESS, undoable = true)
    }

    // ============ CRUD PANEN ============

    fun savePanen(
        editId: Long?,
        musimId: Long,
        tglPanen: String,
        kuantitas: Double,
        satuan: String,
        sudahDijual: Boolean,
        salesRows: List<JSONObject>,
    ): String? {
        if (!kuantitas.isFinite() || kuantitas <= 0) return "Kuantitas harus > 0"
        if (tglPanen.isEmpty()) return "Tanggal panen wajib diisi"
        if (tglPanen > today()) return "Tanggal tidak boleh masa depan"
        if (satuan.toByteArray(Charsets.UTF_8).size > 500) return "Satuan terlalu panjang"

        if (sudahDijual) {
            if (salesRows.isEmpty()) return "Tambahkan minimal satu pembeli atau hilangkan centang 'Jual sekarang'"
            var totalQty = 0.0
            salesRows.forEach { row ->
                if (row.optString("pembeli").isBlank()) return "Nama pembeli wajib diisi"
                if (row.optString("tglJual").isEmpty()) return "Tanggal jual wajib diisi"
                val qty = toNumber(row.opt("kuantitasJual"))
                val harga = toNumber(row.opt("hargaSatuan"))
                if (!qty.isFinite() || qty <= 0) return "Kuantitas dijual harus > 0"
                if (!harga.isFinite() || harga <= 0) return "Harga harus > 0"
                if (row.optString("pembeli").toByteArray(Charsets.UTF_8).size > 200) {
                    return "Nama pembeli terlalu panjang (maksimal 200 karakter)"
                }
                if (row.optString("tglJual") < tglPanen) return "Tanggal jual harus ≥ tanggal panen"
                if (row.optString("tglJual") > today()) return "Tanggal jual tidak boleh masa depan"
                val konv = konversiJumlah(qty, row.optString("satuan").ifEmpty { satuan }, satuan)
                if (konv != null) totalQty += konv
            }
            if (!totalQty.isFinite()) return "Kuantitas dijual tidak valid"
            if (totalQty > kuantitas + 1e-9) {
                return "Total kuantitas melebihi hasil panen (${jsNumber(kuantitas)} $satuan)"
            }
        }

        val existing = editId?.let { panenById(it) }
        if (editId != null && existing == null) return "Data panen tidak ditemukan"
        val target = existing ?: JSONObject().also { data.getJSONArray(Collections.PANEN).put(it) }
        if (existing == null) target.put("id", nextId(Collections.PANEN))
        target.put("musimId", musimId)
        target.put("tglPanen", tglPanen)
        target.putNumber("kuantitas", kuantitas)
        target.put("satuan", satuan)
        if (!sudahDijual) {
            target.remove("penjualan")
            target.put("tglJual", "")
            target.put("pembeli", "")
            target.putNumber("hargaSatuan", 0.0)
        } else {
            applySalesRows(target, salesRows)
        }
        saveData()
        return null
    }

    fun resetPenjualan(panenId: Long) {
        val panen = panenById(panenId) ?: return
        panen.remove("penjualan")
        panen.put("tglJual", "")
        panen.put("pembeli", "")
        panen.putNumber("hargaSatuan", 0.0)
        saveData()
        toast("Penjualan dibatalkan", ToastType.SUCCESS)
    }

    fun deletePanen(id: Long) {
        val record = panenById(id) ?: return
        removeRows(Collections.PANEN, { it.idOf() == id })
        undoKey = Collections.PANEN
        undoRecord = record.deepCopy()
        saveData()
        toast("Data panen dihapus", ToastType.SUCCESS, undoable = true)
    }

    fun undoLastDelete() {
        val key = undoKey ?: return
        val record = undoRecord ?: return
        undoKey = null
        undoRecord = null
        val list = data.optJSONArray(key) ?: JSONArray()
        if (!list.objects().any { it.idOf() == record.idOf() }) {
            list.put(record)
        }
        saveData()
        toast("Data dipulihkan", ToastType.SUCCESS)
    }

    private fun removeRows(key: String, predicate: (JSONObject) -> Boolean) {
        val arr = data.optJSONArray(key) ?: return
        val kept = JSONArray()
        arr.objects().forEach { if (!predicate(it)) kept.put(it) }
        data.put(key, kept)
    }

    // ============ CADANGAN & PEMULIHAN DATA ============

    /** Menyusun file cadangan JSON dari state akun yang sedang aktif. */
    fun exportBackup(password: String = ""): String {
        val plain = JSONObject().apply {
            put("app", "taniku")
            put("format", 1)
            put("exportedAt", System.currentTimeMillis())
            put("versionName", BuildConfig.VERSION_NAME)
            put("accountEmail", auth?.email ?: "")
            put("data", data.deepCopy())
            put("meta", meta.deepCopy())
            put("base", JSONObject().apply {
                put("version", base.version)
                put("data", base.data.deepCopy())
                put("meta", base.meta.deepCopy())
            })
        }.toString(2)
        return if (password.isBlank()) plain else BackupCrypto.encrypt(plain, password)
    }

    private fun readBackupJson(raw: String, password: String): JSONObject {
        if (BackupCrypto.isEncrypted(raw)) {
            return try {
                JSONObject(BackupCrypto.decrypt(raw, password))
            } catch (e: Exception) {
                throw BackupException(e.message ?: "Cadangan tidak bisa dibuka")
            }
        }
        return try {
            JSONObject(raw)
        } catch (e: Exception) {
            throw BackupException("File cadangan tidak valid")
        }
    }

    /** Membaca ringkasan cadangan tanpa mengubah data apa pun. */
    fun inspectBackup(raw: String, password: String = ""): BackupPreview {
        val json = readBackupJson(raw, password)
        if (json.optString("app") != "taniku") throw BackupException("File ini bukan cadangan Taniku")
        val payload = json.optJSONObject("data") ?: throw BackupException("File cadangan tidak berisi data")
        val normalized = normalizeDataShape(payload)
        return BackupPreview(
            exportedAt = json.optLong("exportedAt"),
            accountEmail = json.optString("accountEmail"),
            versionName = json.optString("versionName"),
            lahan = normalized.optJSONArray(Collections.LAHAN)?.length() ?: 0,
            musim = normalized.optJSONArray(Collections.MUSIM)?.length() ?: 0,
            aktivitas = normalized.optJSONArray(Collections.AKTIVITAS)?.length() ?: 0,
            panen = normalized.optJSONArray(Collections.PANEN)?.length() ?: 0,
        )
    }

    /**
     * Mengganti data akun aktif dengan isi cadangan. Metadata sinkron ikut
     * dipulihkan agar perubahan yang belum terkirim tetap terdeteksi.
     * Mengembalikan pesan error, atau null bila berhasil.
     */
    fun importBackup(raw: String, password: String = ""): String? {
        try {
            inspectBackup(raw, password)
        } catch (e: BackupException) {
            return e.message
        }
        val json = try {
            readBackupJson(raw, password)
        } catch (e: Exception) {
            return e.message ?: "File cadangan tidak valid"
        }
        // Cadangan milik akun lain tidak boleh menyatu ke akun ini.
        val backupEmail = json.optString("accountEmail").trim()
        val currentEmail = auth?.email?.trim().orEmpty()
        if (backupEmail.isNotBlank() && currentEmail.isBlank()) {
            return "Cadangan ini milik akun $backupEmail. Masuk dengan akun tersebut dulu untuk memulihkannya."
        }
        if (backupEmail.isNotBlank() && currentEmail.isNotBlank() &&
            !backupEmail.equals(currentEmail, ignoreCase = true)
        ) {
            return "Cadangan ini milik akun lain ($backupEmail), bukan akun yang sedang aktif ($currentEmail)."
        }
        val normalized = normalizeDataShape(json.optJSONObject("data"))
        val importedMeta = json.optJSONObject("meta")?.deepCopy() ?: JSONObject()

        // ID hilang/duplikat pada file lama diperbaiki agar tidak bentrok
        // (kunci LazyColumn dan metadata sync mengandalkan ID unik).
        Collections.ALL.forEach { key ->
            val rows = normalized.optJSONArray(key)?.objects() ?: return@forEach
            var maxId = rows.maxOf { it.idOf() }
            val seen = mutableSetOf<Long>()
            rows.forEach { row ->
                val id = row.idOf()
                if (id == 0L || !seen.add(id)) {
                    maxId += 1
                    row.put("id", maxId)
                    seen.add(maxId)
                }
            }
        }

        // Lengkapi metadata yang tidak ada di file lama.
        Collections.ALL.forEach { key ->
            normalized.optJSONArray(key)?.objects()?.forEach { row ->
                val uid = uidOf(key, row.idOf())
                if (importedMeta.optJSONObject(uid) == null) {
                    val timestamp = serverNow()
                    val fields = JSONObject()
                    row.keys().asSequence().forEach { field ->
                        if (field != "id") fields.put(field, timestamp)
                    }
                    importedMeta.put(uid, JSONObject().apply {
                        put("u", timestamp)
                        put("d", 0)
                        put("f", fields)
                    })
                }
            }
        }

        val baseJson = json.optJSONObject("base")
        data = normalized
        meta = importedMeta
        savedData = data.deepCopy()
        base = if (baseJson != null) {
            BaseState(
                version = baseJson.optInt("version", 0),
                data = baseJson.optJSONObject("data") ?: emptyData(),
                meta = baseJson.optJSONObject("meta") ?: JSONObject(),
            )
        } else {
            BaseState()
        }
        syncGeneration++
        persistData()
        persistMeta()
        persistBase()
        persistSnapshot()
        scheduleSync()
        bump()
        return null
    }

    // ============ UPDATE APLIKASI ============

    fun checkForUpdate(silent: Boolean = false) {
        scope.launch {
            try {
                val last = store.get(StorageKeys.UPDATE_CHECK)?.toLongOrNull() ?: 0
                if (silent && System.currentTimeMillis() - last < 6 * 60 * 60 * 1000) return@launch
                val manifest =
                    if (_uiState.value.betaChannel) "version-beta.json" else "version.json"
                val (body, contentType) = withContext(Dispatchers.IO) {
                    api.getText(
                        BuildConfig.SITE_URL.trimEnd('/') + "/$manifest?t=" + System.currentTimeMillis(),
                    )
                }
                if (!contentType.contains("json", ignoreCase = true)) {
                    throw ApiException("Server update tidak merespons JSON", null, 0)
                }
                val info = JSONObject(body)
                store.set(StorageKeys.UPDATE_CHECK, System.currentTimeMillis().toString())
                val latest = info.optInt("versionCode", 0)
                if (latest <= BuildConfig.VERSION_CODE) {
                    if (!silent) toast("Aplikasi sudah versi terbaru", ToastType.SUCCESS)
                    return@launch
                }
                if (silent && store.get(StorageKeys.UPDATE_NOTIFIED) == latest.toString()) return@launch
                store.set(StorageKeys.UPDATE_NOTIFIED, latest.toString())
                _uiState.update {
                    it.copy(
                        update = UpdateInfo(
                            versionName = info.optString("versionName", latest.toString()),
                            versionCode = latest,
                            notes = info.optString("notes"),
                            apkUrl = info.optString("apkUrl", BuildConfig.APK_URL),
                            changes = info.optJSONArray("changes")?.let { arr ->
                                (0 until arr.length()).mapNotNull { i ->
                                    arr.optString(i).takeIf { it.isNotBlank() }
                                }
                            } ?: emptyList(),
                        ),
                    )
                }
                if (silent) {
                    toast("Update tersedia: versi ${info.optString("versionName", latest.toString())}", ToastType.SUCCESS)
                }
            } catch (e: Exception) {
                if (!silent) toast(e.message ?: "Gagal mengecek update", ToastType.ERROR)
            }
        }
    }
}
