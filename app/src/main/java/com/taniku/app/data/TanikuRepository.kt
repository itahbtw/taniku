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
    internal val store = LocalStore(app)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    var data: JSONObject = emptyData()
        internal set
    var meta: JSONObject = JSONObject()
        internal set

    internal var base = BaseState()
    internal var savedData: JSONObject? = null
    @Volatile
    internal var auth: Auth? = null
    private var lastUserId: Long? = null
    internal var suffix = ""
    internal var activeMusimId: Long? = null
    @Volatile
    private var timeOffsetMs: Long = 0
    @Volatile
    private var deviceIdValue: String = ""
    private var syncing = false
    private var syncTimer: Job? = null
    private var syncQueued = false
    internal var syncGeneration = 0L
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val envelopeScheduled = AtomicBoolean(false)
    private val snapshotScheduled = AtomicBoolean(false)
    @Volatile private var loadComplete = false
    private var authBusy = false
    private var accountBusy = false
    private var foreground = true
    private var initialized = false
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    internal var undoKey: String? = null
    internal var undoRecord: JSONObject? = null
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

    internal fun bump(selectedMusimId: Long? = activeMusimId) {
        _uiState.update { it.copy(revision = it.revision + 1, selectedMusimId = selectedMusimId) }
    }

    internal fun toast(text: String, type: ToastType = ToastType.INFO, undoable: Boolean = false) {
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

    internal fun storageKey() = "taniku_v1$suffix"
    internal fun metaKey() = "taniku_meta_v1$suffix"
    internal fun baseKey() = "taniku_sync_base_v1$suffix"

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

    internal fun loadData(): JSONObject {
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

    internal fun loadMeta(loaded: JSONObject): JSONObject {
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

    internal fun loadBase(): BaseState {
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

    internal fun persistData() {
        if (loadComplete) enqueueEnvelope() else store.set(storageKey(), data.toString())
    }

    internal fun persistMeta() {
        if (loadComplete) enqueueEnvelope() else store.set(metaKey(), meta.toString())
    }

    internal fun persistBase() {
        if (loadComplete) enqueueEnvelope() else store.set(baseKey(), baseJsonString())
    }

    /** Satu penulisan atomik data+meta+base; digabung bila dipanggil beruntun. */
    internal fun enqueueEnvelope() {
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

    internal fun persistSnapshot() {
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

    internal fun serverNow(): Long = System.currentTimeMillis() + timeOffsetMs

    private fun deviceId(): String = deviceIdValue

    private fun generateDeviceId(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val suffixRandom = (1..8).map { chars.random() }.joinToString("")
        return System.currentTimeMillis().toString(36) + "-" + suffixRandom
    }

    internal fun jamSekarang(): String =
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

    internal fun scheduleSync() {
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

    internal fun saveData() {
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
        com.taniku.app.work.LowStockNotifier.check(app, saprotanList()) { stokEfektif(it) }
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

    internal fun rowTooLong(row: JSONObject): Boolean =
        row.keys().asSequence().any { key ->
            val v = row.opt(key)
            v is String && v.toByteArray(Charsets.UTF_8).size > 500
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

    internal fun removeRows(key: String, predicate: (JSONObject) -> Boolean) {
        val arr = data.optJSONArray(key) ?: return
        val kept = JSONArray()
        arr.objects().forEach { if (!predicate(it)) kept.put(it) }
        data.put(key, kept)
    }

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
