// app.js dihasilkan otomatis dari web/js/parts/*.js — jangan edit berkas ini langsung.
// Ubah bagian sumbernya, lalu jalankan: sh scripts/build-web.sh
      const browserWindow = typeof window !== "undefined" ? window : {};
      const WebUtils =
        typeof module !== "undefined" && module.exports
          ? require("./lib/web-utils.js")
          : browserWindow.TanikuWebUtils;
      const {
        clone, stableStringify, uidOf, mapOf,
        escapeHtml, formatRupiah, formatTanggal, today,
      } = WebUtils;
      const locationObj =
        typeof location !== "undefined"
          ? location
          : { search: "", protocol: "", pathname: "", href: "" };
      const historyObj =
        typeof history !== "undefined" ? history : { replaceState() {} };
      // ============ STATE ============
      // storage keys follow the active account; see setAccountKeys().
      let STORAGE_KEY = "taniku_v1";
      let META_KEY = "taniku_meta_v1";
      let BASE_KEY = "taniku_sync_base_v1";
      const LEGACY_STORAGE_KEY = "taniku_v1";
      const AUTH_KEY = "taniku_auth";
      const LAST_USER_KEY = "taniku_last_user";
      const AUTH_SKIP_KEY = "taniku_auth_skip";
      const ONBOARDING_KEY = "taniku_onboarding_done";
      const THEME_KEY = "taniku_theme";
      const PALETTE_KEY = "taniku_palette";
      const PALETTES = [
        { key: "green", label: "Hijau", group: "Warna", swatch: "#256b2c" },
        { key: "blue", label: "Biru", group: "Warna", swatch: "#1e6fd9" },
        { key: "teal", label: "Teal", group: "Warna", swatch: "#00897b" },
        { key: "orange", label: "Oranye", group: "Warna", swatch: "#e0701a" },
        { key: "rose", label: "Merah muda", group: "Warna", swatch: "#d6336c" },
        { key: "purple", label: "Ungu", group: "Warna", swatch: "#7e57c2" },
      ];
      const SITE_URL = "https://taniku.alwaysdata.net/";
      const APK_URL = "https://github.com/itahbtw/taniku/releases/latest";
      const UPDATE_CHECK_KEY = "taniku_update_check";
      const UPDATE_NOTIFIED_KEY = "taniku_update_notified";
      const TIME_OFFSET_KEY = "taniku_time_offset";
      const DEVICE_ID_KEY = "taniku_device_id";
      const OFFLINE_SNAPSHOT_KEY = "taniku_offline_snapshot";
      const DATA_SAVED_AT_KEY = "taniku_data_saved_at";
      const SEED_VERSION_KEY = "taniku_seed_version";
      const SEED_VERSION = 10;
      const COLLECTIONS = ["lahan", "musimTanam", "aktivitas", "panen", "saprotan", "riwayatStok"];

      // Alamat API. Bisa dioverride lewat ?api=... (dipakai WebView Android)
      // atau browserWindow.TANIKU_API_BASE sebelum skrip ini dijalankan.
      function resolveApiBase() {
        try {
          const fromQuery = new URLSearchParams(locationObj.search).get("api");
          if (fromQuery) return fromQuery.replace(/\/$/, "");
        } catch (e) {}
        if (typeof browserWindow.TANIKU_API_BASE === "string" && browserWindow.TANIKU_API_BASE) {
          return browserWindow.TANIKU_API_BASE.replace(/\/$/, "");
        }
        if (/^https?:$/.test(locationObj.protocol)) {
          return new URL("api", document.baseURI).href.replace(/\/$/, "");
        }
        return "";
      }
      const API_BASE = resolveApiBase();

      const state = {
        currentPage: "home",
        selectedMusimId: null,
        filterLahan: { aktivitas: null, panen: null },
        komoditasFilter: { aktivitas: "", panen: "" },
        data: { lahan: [], musimTanam: [], aktivitas: [], panen: [], saprotan: [], riwayatStok: [] },
        meta: {}, // { "lahan:12": { u: <ms>, d: 0|1 } }
        savedData: null, // snapshot terakhir untuk mendeteksi perubahan
        base: { version: 0, data: null, meta: {} }, // server state saat pull terakhir
        auth: null, // { token, email, userId }
        authMode: "login",
        authBusy: false,
        search: { lahan: "", aktivitas: "", panen: "", saprotan: "" },
        lahanFilter: { lokasi: "", komoditas: "", luasMin: "", luasMax: "" },
        saprotanFilter: { kategori: "", stok: "" },
        dateFilter: {
          aktivitas: { from: "", to: "" },
          panen: { from: "", to: "" },
        },
        listLimit: { aktivitas: 50, panen: 50, saprotan: 50 },
      };

      // ============ SEED DATA ============
      function seedData() {
        return {
          lahan: [],
          musimTanam: [],
          aktivitas: [],
          panen: [],
          saprotan: [],
          riwayatStok: [],
        };
      }

      // ============ PERSISTENCE ============
      function normalizeDataShape(input) {
        const src = input && typeof input === "object" ? input : {};
        const data = {};
        const isObject = (v) => v && typeof v === "object";
        const toNumber = (v) => {
          const n = Number(v);
          return Number.isFinite(n) ? n : 0;
        };
        const toText = (v) => (v == null ? "" : String(v));
        ["lahan", "musimTanam", "aktivitas", "panen", "saprotan", "riwayatStok"].forEach((k) => {
          data[k] = Array.isArray(src[k]) ? src[k].filter(isObject) : [];
        });
        data.lahan.forEach((l) => {
          delete l.userId;
          l.id = toNumber(l.id);
          l.luas = toNumber(l.luas);
          l.nama = toText(l.nama);
          l.lokasi = toText(l.lokasi);
        });
        data.musimTanam.forEach((m) => {
          m.id = toNumber(m.id);
          m.lahanId = toNumber(m.lahanId);
          m.komoditas = toText(m.komoditas);
          m.tglMulai = toText(m.tglMulai);
          m.tglSelesai = m.tglSelesai ? toText(m.tglSelesai) : null;
          if (m.status !== "aktif" && m.status !== "selesai") {
            m.status = "aktif";
          }
        });
        data.aktivitas.forEach((a) => {
          a.id = toNumber(a.id);
          a.musimId = toNumber(a.musimId);
          a.tanggal = toText(a.tanggal);
          a.jenis = toText(a.jenis);
          a.sarana = toText(a.sarana);
          a.jumlah = toNumber(a.jumlah);
          a.satuan = toText(a.satuan);
          a.kategori = toText(a.kategori);
          a.nominal = toNumber(a.nominal);
          a.catatan = toText(a.catatan);
          a.saprotanId = toNumber(a.saprotanId);
          a.saprotanJumlah = toNumber(a.saprotanJumlah);
        });
        data.panen.forEach((p) => {
          p.id = toNumber(p.id);
          p.musimId = toNumber(p.musimId);
          p.tglPanen = toText(p.tglPanen);
          p.kuantitas = toNumber(p.kuantitas);
          p.satuan = toText(p.satuan);
          p.tglJual = toText(p.tglJual);
          p.pembeli = toText(p.pembeli);
          p.hargaSatuan = toNumber(p.hargaSatuan);
          // Penjualan multi-pembeli ikut dinormalisasi agar data dari server
          // (angka/teks bisa berupa string) tetap aman saat dihitung.
          if (Array.isArray(p.penjualan)) {
            p.penjualan = p.penjualan.filter(isObject).map((s) => ({
              id: toNumber(s.id),
              penjualanId: toNumber(s.penjualanId),
              panenId: toNumber(s.panenId) || p.id,
              tglJual: toText(s.tglJual),
              pembeli: toText(s.pembeli),
              kuantitasJual: toNumber(s.kuantitasJual),
              hargaSatuan: toNumber(s.hargaSatuan),
              satuan: toText(s.satuan) || p.satuan,
            }));
            if (p.penjualan.length === 0) delete p.penjualan;
          } else {
            delete p.penjualan;
          }
        });
        data.saprotan.forEach((s) => {
          s.id = toNumber(s.id);
          s.nama = toText(s.nama);
          s.kategori = toText(s.kategori);
          s.satuan = toText(s.satuan);
          if (s.stokDasar != null) s.stokDasar = toNumber(s.stokDasar);
          if (s.stokKapasitas != null) s.stokKapasitas = toNumber(s.stokKapasitas);
          s.stok = toNumber(s.stok);
          s.stokMin = toNumber(s.stokMin);
          s.harga = toNumber(s.harga);
          s.createdAt = toText(s.createdAt);
          s.updatedAt = toText(s.updatedAt);
        });
        data.riwayatStok.forEach((r) => {
          r.id = toNumber(r.id);
          r.saprotanId = toNumber(r.saprotanId);
          r.nama = toText(r.nama);
          r.kategori = toText(r.kategori);
          r.tanggal = toText(r.tanggal);
          r.jenis = toText(r.jenis);
          r.jumlah = toNumber(r.jumlah);
          r.satuan = toText(r.satuan);
          r.hargaSatuan = toNumber(r.hargaSatuan);
          r.totalHarga = toNumber(r.totalHarga);
        });
        return data;
      }
      function migrateSeedData(data, version) {
        const v = parseInt(version, 10) || 0;

        if (v < 5) {
          const lahanLama = data.lahan.find(
            (l) => l && l.nama === "Kebun Kademangan",
          );
          if (lahanLama) {
            lahanLama.nama = "Sawah Wonorejo";
            lahanLama.lokasi = "Wonorejo, Blitar";
          }

          const musimKosong = data.musimTanam.find(
            (m) =>
              m &&
              m.id === 2 &&
              m.lahanId === 2 &&
              m.komoditas === "Jagung" &&
              m.status === "aktif" &&
              m.tglMulai === "2026-08-15",
          );
          const sudahDipakai =
            data.aktivitas.some((a) => a.musimId === 2) ||
            data.panen.some((p) => p.musimId === 2);
          if (musimKosong) {
            if (!sudahDipakai) {
              data.musimTanam = data.musimTanam.filter((m) => m.id !== 2);
              if (kvGet("taniku_active_musim") === "2") {
                kvRemove("taniku_active_musim");
              }
            } else {
              musimKosong.status = "selesai";
              musimKosong.tglSelesai = "2026-10-31";
            }
          }

          data.panen.forEach((p) => {
            if (p && p.pembeli === "Pasar Kademangan") {
              p.pembeli = "Pasar Wonorejo";
            }
          });
        }

        if (v < 6) {
          data.lahan.forEach((l) => {
            if (l && l.nama === "Tegalan Gandusari") {
              l.nama = "Kebun Gandusari";
            }
          });

          const musimCabai = data.musimTanam.find(
            (m) =>
              m &&
              m.id === 4 &&
              m.lahanId === 3 &&
              m.komoditas === "Cabai" &&
              (m.tglMulai === "2025-03-01" ||
                m.tglSelesai === "2025-08-30"),
          );
          if (musimCabai) {
            musimCabai.tglMulai = "2026-06-01";
            musimCabai.tglSelesai = null;
            musimCabai.status = "aktif";
          }

          data.aktivitas.forEach((a) => {
            if (a && a.musimId === 4 && a.tanggal === "2025-03-10") {
              a.tanggal = "2026-06-05";
            }
          });
          data.panen.forEach((p) => {
            if (p && p.musimId === 4 && p.tglPanen === "2025-08-20") {
              p.tglPanen = "2026-10-20";
            }
            if (p && p.musimId === 4 && p.tglJual === "2025-08-21") {
              p.tglJual = "2026-10-21";
            }
            if (p && p.pembeli === "Pasar Kademangan") {
              p.pembeli = "Pasar Wonorejo";
            }
          });
        }

        if (v < 7) {
          const dataLama =
            data.lahan.some((l) => l && l.nama === "Sawah Talun") ||
            data.lahan.some((l) => l && l.nama === "Kebun Gandusari") ||
            data.lahan.some((l) => l && l.nama === "Sawah Wonorejo");
          if (dataLama) {
            data = seedData();
            kvRemove("taniku_active_musim");
          }
        }

        if (v < 8) {
          data.lahan.forEach((l) => {
            if (
              l &&
              l.nama === "Kebun Cabai Wonorejo" &&
              Number(l.luas) === 1406
            ) {
              l.contoh = true;
            }
          });
        }

        if (v < 9) {
          const contoh = data.lahan.find(
            (l) =>
              l &&
              l.nama === "Kebun Cabai Wonorejo" &&
              Number(l.luas) === 1406 &&
              l.contoh === true,
          );
          if (contoh) {
            const hapus = new Set([5, 6, 9, 12, 13]);
            data.aktivitas = data.aktivitas.filter(
              (a) => !(a.musimId === 1 && hapus.has(a.id)),
            );
            const sudahAda = data.aktivitas.some(
              (a) =>
                a.musimId === 1 &&
                a.kategori === "Tenaga kerja" &&
                a.tanggal >= "2026-08-01",
            );
            if (!sudahAda) {
              const tanggalPanen = [
                "2026-08-02",
                "2026-08-06",
                "2026-08-09",
                "2026-08-13",
                "2026-08-16",
              ];
              let idBaru = Math.max(0, ...data.aktivitas.map((a) => a.id)) + 1;
              tanggalPanen.forEach((tgl) => {
                data.aktivitas.push({
                  id: idBaru++,
                  musimId: 1,
                  tanggal: tgl,
                  jenis: "Panen",
                  sarana: "Tenaga kerja panen",
                  jumlah: 1,
                  satuan: "kali",
                  kategori: "Tenaga kerja",
                  nominal: 100000,
                  catatan: "",
                });
              });
            }
          }
        }

        if (v < 10) {
          const hapusLahan = new Set(
            data.lahan
              .filter(
                (l) =>
                  l &&
                  (l.contoh === true ||
                    (l.nama === "Kebun Cabai Wonorejo" &&
                      Number(l.luas) === 1406)),
              )
              .map((l) => l.id),
          );
          if (hapusLahan.size) {
            const hapusMusim = new Set(
              data.musimTanam
                .filter((m) => m && hapusLahan.has(m.lahanId))
                .map((m) => m.id),
            );
            data.lahan = data.lahan.filter((l) => !hapusLahan.has(l.id));
            data.musimTanam = data.musimTanam.filter(
              (m) => !hapusMusim.has(m.id),
            );
            data.aktivitas = data.aktivitas.filter(
              (a) => !hapusMusim.has(a.musimId),
            );
            data.panen = data.panen.filter((p) => !hapusMusim.has(p.musimId));
            const simpan = kvGet("taniku_active_musim");
            if (simpan && hapusMusim.has(parseInt(simpan, 10))) {
              kvRemove("taniku_active_musim");
            }
          }
        }

        return data;
      }
      function loadData() {
        const raw = kvGet(STORAGE_KEY);
        const version = kvGet(SEED_VERSION_KEY);
        if (raw) {
          try {
            let data = normalizeDataShape(JSON.parse(raw));
            if (version !== String(SEED_VERSION)) {
              data = migrateSeedData(data, version);
              kvSet(STORAGE_KEY, JSON.stringify(data));
              kvSet(SEED_VERSION_KEY, String(SEED_VERSION));
            }
            return data;
          } catch (e) {}
        }
        const data = seedData();
        kvSet(STORAGE_KEY, JSON.stringify(data));
        kvSet(SEED_VERSION_KEY, String(SEED_VERSION));
        kvRemove("taniku_active_musim");
        return data;
      }
      function deviceId() {
        let id = kvGet(DEVICE_ID_KEY);
        if (!id) {
          id =
            Date.now().toString(36) +
            "-" +
            Math.random().toString(36).slice(2, 10);
          kvSet(DEVICE_ID_KEY, id);
        }
        return id;
      }
      function timeOffset() {
        const raw = Number(kvGet(TIME_OFFSET_KEY) || 0);
        return Number.isFinite(raw) ? raw : 0;
      }
      function serverNow() {
        return Date.now() + timeOffset();
      }
      function applyServerTime(response) {
        if (!response || typeof response.serverTime !== "number") return;
        const offset = response.serverTime * 1000 - Date.now();
        if (Number.isFinite(offset)) {
          kvSet(TIME_OFFSET_KEY, String(offset));
        }
      }
      function emptyData() {
        const data = {};
        COLLECTIONS.forEach((k) => {
          data[k] = [];
        });
        return data;
      }
      function isOfflineFallback(loc) {
        const current = loc || locationObj;
        return (
          current.hostname === "appassets.androidplatform.net" ||
          new URLSearchParams(current.search).has("site")
        );
      }

      function nativeSave(key, value) {
        try {
          if (isApp() && typeof browserWindow.TanikuAndroid !== "undefined" && browserWindow.TanikuAndroid.saveState) {
            browserWindow.TanikuAndroid.saveState(key, value);
          }
        } catch (e) {}
      }
      function nativeLoad(key) {
        try {
          if (isApp() && typeof browserWindow.TanikuAndroid !== "undefined" && browserWindow.TanikuAndroid.loadState) {
            return browserWindow.TanikuAndroid.loadState(key);
          }
        } catch (e) {}
        return null;
      }

      // ---- Unified key-value storage (native SharedPreferences + localStorage fallback) ----
      const _ls = (typeof localStorage !== "undefined")
        ? localStorage
        : { getItem() { return null; }, setItem() {}, removeItem() {} };
      function kvGet(key) {
        // Prefer native (single source of truth across origins), fall back to localStorage
        try {
          if (isApp() && typeof browserWindow.TanikuAndroid !== "undefined" && browserWindow.TanikuAndroid.loadState) {
            const v = browserWindow.TanikuAndroid.loadState(key);
            if (v !== null && v !== undefined && v !== "") return v;
          }
        } catch (e) {}
        try { return _ls.getItem(key); } catch (e) { return null; }
      }
      function kvSet(key, value) {
        try { _ls.setItem(key, value); } catch (e) {}
        try {
          if (isApp() && typeof browserWindow.TanikuAndroid !== "undefined" && browserWindow.TanikuAndroid.saveState) {
            browserWindow.TanikuAndroid.saveState(key, value);
          }
        } catch (e) {}
      }
      function kvRemove(key) {
        try { _ls.removeItem(key); } catch (e) {}
        try {
          if (isApp() && typeof browserWindow.TanikuAndroid !== "undefined" && browserWindow.TanikuAndroid.removeState) {
            browserWindow.TanikuAndroid.removeState(key);
          } else if (isApp() && typeof browserWindow.TanikuAndroid !== "undefined" && browserWindow.TanikuAndroid.saveState) {
            browserWindow.TanikuAndroid.saveState(key, "");
          }
        } catch (e) {}
      }

      function saveOfflineSnapshot() {
        try {
          const json = JSON.stringify({
            data: state.data,
            meta: state.meta,
            auth: state.auth,
            base: state.base,
            savedAt: Date.now(),
          });
          kvSet(OFFLINE_SNAPSHOT_KEY, json);
          nativeSave(OFFLINE_SNAPSHOT_KEY, json);
        } catch (e) {}
      }

      function parseSnapshot(raw) {
        try {
          const snap = raw ? JSON.parse(raw) : null;
          return snap && typeof snap === "object" ? snap : null;
        } catch (e) {
          return null;
        }
      }

      function loadNativeSnapshot() {
        try {
          return parseSnapshot(nativeLoad(OFFLINE_SNAPSHOT_KEY));
        } catch (e) {
          return null;
        }
      }

      function loadOfflineSnapshot() {
        // Snapshot bisa tersimpan di localStorage halaman yang sedang aktif
        // dan/atau di SharedPreferences lewat jembatan native. Saat aplikasi
        // berpindah antara halaman online dan fallback offline, keduanya
        // berasal dari origin berbeda, jadi pilih yang paling baru.
        const candidates = [
          parseSnapshot(kvGet(OFFLINE_SNAPSHOT_KEY)),
          loadNativeSnapshot(),
        ].filter(Boolean);
        if (candidates.length === 0) return null;
        candidates.sort(
          (a, b) => (Number(b.savedAt) || 0) - (Number(a.savedAt) || 0),
        );
        return candidates[0];
      }

      function setAccountKeys(userId) {
        const effectiveUserId = userId || kvGet(LAST_USER_KEY);
        const suffix = effectiveUserId ? "_" + effectiveUserId : "";
        STORAGE_KEY = "taniku_v1" + suffix;
        META_KEY = "taniku_meta_v1" + suffix;
        BASE_KEY = "taniku_sync_base_v1" + suffix;
        if (effectiveUserId) kvSet(LAST_USER_KEY, String(effectiveUserId));
      }
      function ensureAccountDataFromLegacy(userId) {
        const key = "taniku_v1_" + userId;
        if (kvGet(key) !== null) return;
        const legacy = kvGet(LEGACY_STORAGE_KEY);
        if (legacy === null) return;
        kvSet(key, legacy);
        const legacyMeta = kvGet("taniku_meta_v1");
        if (legacyMeta) {
          kvSet("taniku_meta_v1_" + userId, legacyMeta);
        }
        kvRemove(LEGACY_STORAGE_KEY);
        kvRemove("taniku_meta_v1");
      }
      function loadAuth() {
        try {
          const raw = kvGet(AUTH_KEY) || nativeLoad(AUTH_KEY);
          if (!raw) return null;
          const auth = JSON.parse(raw);
          if (!auth || !auth.token || !auth.userId) return null;
          return { ...auth, refreshToken: auth.refreshToken || "" };
        } catch (e) {
          return null;
        }
      }
      function loadMeta(data) {
        let meta = {};
        try {
          const raw = kvGet(META_KEY);
          if (raw) {
            const parsed = JSON.parse(raw);
            if (parsed && typeof parsed === "object") meta = parsed;
          }
        } catch (e) {}
        let added = false;
        COLLECTIONS.forEach((key) => {
          (data[key] || []).forEach((row) => {
            const uid = uidOf(key, row.id);
            if (!meta[uid] || !Number.isFinite(meta[uid].u)) {
              meta[uid] = { u: serverNow(), d: 0 };
              added = true;
            }
            if (!meta[uid].d && !meta[uid].f) {
              meta[uid].f = {};
              Object.keys(row).forEach((field) => {
                if (field !== "id") meta[uid].f[field] = meta[uid].u;
              });
              added = true;
            }
          });
        });
        if (added || !kvGet(META_KEY)) {
          kvSet(META_KEY, JSON.stringify(meta));
        }
        return meta;
      }
      function loadBase() {
        try {
          const raw = kvGet(BASE_KEY);
          if (raw) {
            const base = JSON.parse(raw);
            if (base && typeof base === "object") {
              return {
                version: Number(base.version) || 0,
                data: base.data || emptyData(),
                meta: base.meta || {},
              };
            }
          }
        } catch (e) {}
        return { version: 0, data: emptyData(), meta: {} };
      }
      function stampChanges(previous, next) {
        if (!previous) return;
        const now = serverNow();
        COLLECTIONS.forEach((key) => {
          const before = mapOf(previous[key], key);
          const after = mapOf(next[key], key);
          before.forEach((row, uid) => {
            if (!after.has(uid)) {
              state.meta[uid] = { u: now, d: 1, rec: clone(row), f: {} };
            }
          });
          after.forEach((row, uid) => {
            const old = before.get(uid);
            if (!old || JSON.stringify(old) !== JSON.stringify(row)) {
              const fields = {};
              Object.keys(row).forEach((field) => {
                if (!old || JSON.stringify(old[field]) !== JSON.stringify(row[field])) {
                  fields[field] = now;
                }
              });
              state.meta[uid] = { u: now, d: 0, f: fields };
            }
          });
        });
      }
      function saveData() {
        stampChanges(state.savedData, state.data);
        state.savedData = clone(state.data);
        kvSet(STORAGE_KEY, JSON.stringify(state.data));
        kvSet(META_KEY, JSON.stringify(state.meta));
        kvSet(DATA_SAVED_AT_KEY, String(Date.now()));
        saveOfflineSnapshot();
        scheduleSync();
      }

      // ============ ACCOUNT & SYNC (per-record merge) ============
      let syncing = false;
      let syncTimer = null;

      let refreshingToken = null;

      async function refreshSession() {
        if (!state.auth || !state.auth.refreshToken) return false;
        if (!refreshingToken) {
          refreshingToken = apiRequest(
            "/auth.php",
            { action: "refresh", refreshToken: state.auth.refreshToken },
            "POST",
            true,
          )
            .then((response) => {
              state.auth.token = response.token;
              state.auth.refreshToken =
                response.refreshToken || state.auth.refreshToken;
              kvSet(AUTH_KEY, JSON.stringify(state.auth));
              return true;
            })
            .catch(() => false)
            .finally(() => {
              refreshingToken = null;
            });
        }
        return refreshingToken;
      }

      async function apiRequest(path, payload, method, skipRefresh) {
        if (!API_BASE) throw new Error("Alamat server belum dikonfigurasi");
        const headers = { Accept: "application/json" };
        if (state.auth && state.auth.token) {
          // InfinityFree membuang header Authorization, pakai header custom.
          headers["X-Taniku-Token"] = state.auth.token;
          headers.Authorization = "Bearer " + state.auth.token;
        }
        const options = { method: method || (payload ? "POST" : "GET"), headers };
        if (payload) {
          headers["Content-Type"] = "application/json";
          options.body = JSON.stringify(payload);
        }
        const controller = new AbortController();
        const timer = setTimeout(() => controller.abort(), 15000);
        let response;
        try {
          response = await fetch(API_BASE + path, {
            ...options,
            signal: controller.signal,
          });
        } catch (e) {
          clearTimeout(timer);
          throw new Error("Tidak dapat terhubung ke server");
        }
        clearTimeout(timer);
        const contentType = response.headers.get("content-type") || "";
        if (contentType.indexOf("json") === -1) {
          const error = new Error("Sesi server berakhir, memuat ulang…");
          error.code = "INVALID_RESPONSE";
          throw error;
        }
        let json;
        try {
          json = await response.json();
        } catch (e) {
          const error = new Error("Respons server tidak valid");
          error.code = "INVALID_RESPONSE";
          throw error;
        }
        if (!response.ok || json.ok === false) {
          applyServerTime(json);
          if (json.code === "UNAUTHORIZED" && !skipRefresh && state.auth) {
            const refreshed = await refreshSession();
            if (refreshed) {
              return apiRequest(path, payload, method, true);
            }
          }
          const error = new Error(json.message || "Permintaan gagal (" + response.status + ")");
          error.code = json.code;
          error.status = response.status;
          throw error;
        }
        applyServerTime(json);
        return json;
      }

      function updateSyncIndicator(status, message) {
        if (message) state.syncMessage = message;
        const button = document.getElementById("accountButton");
        if (button) {
          button.title = state.syncMessage || "Akun dan Sinkronisasi";
        }
        const text = document.getElementById("syncStatusText");
        if (text) text.textContent = state.syncMessage || "Belum disinkronisasi";
      }

      // Avatar header: huruf awal email saat masuk, ikon orang saat tamu.
      function renderAccountAvatar() {
        const initial = document.getElementById("accountInitial");
        const icon = document.getElementById("accountIcon");
        if (!initial || !icon) return;
        const email = state.auth && state.auth.email ? String(state.auth.email) : "";
        if (email) {
          initial.textContent = email.charAt(0).toUpperCase();
          initial.hidden = false;
          icon.style.display = "none";
        } else {
          initial.hidden = true;
          icon.style.display = "";
        }
      }

      function scheduleSync() {
        if (isOfflineFallback()) {
          updateSyncIndicator("pending", "Offline — data tersimpan di perangkat");
          return;
        }
        if (!state.auth || !API_BASE) {
          updateSyncIndicator("pending", "Data tersimpan lokal");
          return;
        }
        if (typeof navigator !== "undefined" && navigator.onLine === false) {
          updateSyncIndicator("pending", "Offline — akan disinkronisasi saat online");
          return;
        }
        clearTimeout(syncTimer);
        syncTimer = setTimeout(() => syncNow(), 1500);
      }

      function mergeData(base, local, remote) {
        const result = emptyData();
        const mergedMeta = {};
        const baseData = base && base.data ? base.data : emptyData();
        const baseMeta = (base && base.meta) || {};
        const remoteData = (remote && remote.data) ? remote.data : remote || {};

        COLLECTIONS.forEach((key) => {
          if (!Array.isArray(result[key])) result[key] = [];
          const baseMap = mapOf(baseData[key], key);
          const localMap = mapOf(local[key], key);
          const remoteMap = mapOf(remoteData[key], key);
          const uids = new Set([
            ...baseMap.keys(),
            ...localMap.keys(),
            ...remoteMap.keys(),
          ]);

          uids.forEach((uid) => {
            const b = Number((baseMeta[uid] && baseMeta[uid].u) || 0);
            const l = Number((state.meta[uid] && state.meta[uid].u) || 0);
            const r = Number(
              (remote.meta && remote.meta[uid] && remote.meta[uid].u) || 0
            );
            const localChanged = l > b;
            const remoteChanged = r > b;

            const localMeta = state.meta[uid] || {};
            const remoteMeta = (remote.meta && remote.meta[uid]) || {};
            const localDeleted = !!localMeta.d;
            const remoteDeleted = !!remoteMeta.d;

            if (localChanged && remoteChanged && (localDeleted || remoteDeleted)) {
              const winner =
                l === r
                  ? deviceId() >= String(remote.deviceId || "") ? "local" : "remote"
                  : l > r ? "local" : "remote";
              const winMeta = winner === "local" ? localMeta : remoteMeta;
              if (winMeta.d && winMeta.rec) {
                mergedMeta[uid] = {
                  u: Math.max(b, l, r),
                  d: 1,
                  rec: clone(winMeta.rec),
                  f: {},
                };
              } else if (winner === "local" && localMap.has(uid)) {
                result[key].push(clone(localMap.get(uid)));
                mergedMeta[uid] = { u: Math.max(b, l, r), d: 0, f: clone(localMeta.f || {}) };
              } else if (remoteMap.has(uid)) {
                result[key].push(clone(remoteMap.get(uid)));
                mergedMeta[uid] = { u: Math.max(b, l, r), d: 0, f: clone(remoteMeta.f || {}) };
              }
              return;
            }

            if (localChanged && remoteChanged && !localDeleted && !remoteDeleted) {
              const localRow = localMap.get(uid) || {};
              const remoteRow = remoteMap.get(uid) || {};
              const baseRow = baseMap.get(uid) || {};
              const localFields = localMeta.f || {};
              const remoteFields = remoteMeta.f || {};
              const fields = new Set([
                ...Object.keys(baseRow),
                ...Object.keys(localRow),
                ...Object.keys(remoteRow),
              ]);
              const row = { id: Number(String(uid).split(":")[1]) };
              const mergedFields = {};
              fields.forEach((field) => {
                if (field === "id") return;
                const lf = Number(localFields[field] || 0);
                const rf = Number(remoteFields[field] || 0);
                let value;
                if (lf > rf) value = localRow[field];
                else if (rf > lf) value = remoteRow[field];
                else if (Object.prototype.hasOwnProperty.call(localRow, field))
                  value = localRow[field];
                else if (Object.prototype.hasOwnProperty.call(remoteRow, field))
                  value = remoteRow[field];
                else value = baseRow[field];
                if (value !== undefined) row[field] = clone(value);
                mergedFields[field] = Math.max(lf, rf);
              });
              result[key].push(row);
              mergedMeta[uid] = { u: Math.max(b, l, r), d: 0, f: mergedFields };
              return;
            }

            let source;
            if (localChanged) source = "local";
            else if (remoteChanged) source = "remote";
            else source = localMap.has(uid)
              ? "local"
              : remoteMap.has(uid)
                ? "remote"
                : "base";

            const chosen =
              source === "local" ? localMap.get(uid) :
              source === "remote" ? remoteMap.get(uid) :
              baseMap.get(uid);
            const deleted =
              source === "local"
                ? localDeleted
                : source === "remote"
                  ? remoteDeleted
                  : false;

            if (chosen && !deleted) result[key].push(clone(chosen));
            if (deleted) {
              const winMeta = source === "local" ? localMeta : remoteMeta;
              mergedMeta[uid] = {
                u: Math.max(b, l, r),
                d: 1,
                rec: clone(winMeta.rec || chosen || {}),
                f: {},
              };
            } else {
              const winFields =
                source === "local" ? localMeta.f : source === "remote" ? remoteMeta.f : {};
              mergedMeta[uid] = {
                u: Math.max(b, l, r),
                d: 0,
                f: clone(winFields || {}),
              };
            }
          });
        });
        return { data: result, meta: mergedMeta };
      }

      function applyMerged(merged, version, remote) {
        const newData = normalizeDataShape(merged.data);
        // Cek apakah data benar-benar berubah; jika tidak, skip re-render
        // agar scroll position dan chart tidak terganggu.
        const changed = stableStringify(state.data) !== stableStringify(newData);
        state.data = newData;
        state.meta = merged.meta;
        state.savedData = clone(state.data);
        // Pertahankan musim yang dipilih jika masih aktif; jangan reset tiap sync.
        const validMusimIds = new Set(
          (newData.musimTanam || [])
            .filter(
              (m) =>
                m.status === "aktif" &&
                (newData.lahan || []).some((l) => Number(l.id) === Number(m.lahanId)),
            )
            .map((m) => Number(m.id)),
        );
        if (
          state.selectedMusimId != null &&
          validMusimIds.has(Number(state.selectedMusimId))
        ) {
          kvSet("taniku_active_musim", String(state.selectedMusimId));
        } else {
          state.selectedMusimId = null;
          kvRemove("taniku_active_musim");
        }
        kvSet(STORAGE_KEY, JSON.stringify(state.data));
        kvSet(META_KEY, JSON.stringify(state.meta));
        kvSet(DATA_SAVED_AT_KEY, String(Date.now()));
        // Simpan snapshot server terakhir sebagai base. Dengan begitu
        // perubahan lokal yang belum terkirim tetap terdeteksi (dan dicoba
        // lagi), sedangkan data yang hanya datang dari server tidak dianggap
        // sebagai perubahan lokal.
        if (remote) {
          state.base = {
            version: version,
            data: normalizeDataShape(clone(remote.data || emptyData())),
            meta: clone(remote.meta || {}),
          };
          kvSet(BASE_KEY, JSON.stringify(state.base));
        }
        saveOfflineSnapshot();
        if (changed) {
          // Simpan scroll position sebelum re-render
          const scrollY = window.scrollY || document.documentElement.scrollTop || 0;
          renderCurrentPage();
          // Pulihkan scroll position setelah re-render (double rAF + fallback)
          const restoreScroll = () => { try { window.scrollTo(0, scrollY); } catch (e) {} };
          requestAnimationFrame(() => requestAnimationFrame(restoreScroll));
          setTimeout(restoreScroll, 50);
          setTimeout(restoreScroll, 150);
        }
      }

      function renderCurrentPage() {
        try {
          navigate(state.currentPage || "home", true);
        } catch (e) {}
      }

      function computeChangesFor(data, meta, base) {
        const baseMeta = (base && base.meta) || {};
        const changes = [];
        const records = data || emptyData();
        const metadata = meta || {};

        // Pastikan setiap catatan lokal punya metadata, termasuk data yang
        // dibuat oleh versi aplikasi lama.
        COLLECTIONS.forEach((key) => {
          (records[key] || []).forEach((row) => {
            const uid = uidOf(key, row.id);
            if (metadata[uid] && !metadata[uid].d) return;
            const now = serverNow();
            const fields = {};
            Object.keys(row).forEach((field) => {
              if (field !== "id") fields[field] = now;
            });
            metadata[uid] = { u: now, d: 0, f: fields };
          });
        });

        Object.keys(metadata).forEach((uid) => {
          const current = metadata[uid] || {};
          const previous = baseMeta[uid] || {};
          const changed =
            current.u !== previous.u ||
            !!current.d !== !!previous.d ||
            JSON.stringify(current.f || {}) !== JSON.stringify(previous.f || {});
          if (!changed) return;
          const parts = String(uid).split(":");
          const key = parts[0];
          const id = Number(parts[1]);
          if (!COLLECTIONS.includes(key) || !id) return;
          const record = current.d
            ? current.rec
            : (records[key] || []).find((row) => row.id === id);
          if (!record) return;
          changes.push({
            uid,
            key,
            id,
            d: current.d ? 1 : 0,
            rec: clone(record),
            f: clone(current.f || {}),
          });
        });
        return changes;
      }

      function computeChanges() {
        return computeChangesFor(state.data, state.meta, state.base);
      }

      // Terapkan perubahan yang dibuat saat offline (di halaman fallback)
      // ke state halaman online. Tanpa ini, hasil edit offline tetap
      // tersimpan di perangkat tetapi tidak pernah terkirim ke server karena
      // halaman online dan fallback memakai origin yang berbeda.
      function adoptOfflineChanges(snapshot) {
        if (!snapshot || !snapshot.data || !snapshot.base) return 0;
        const snapshotUserId =
          snapshot.auth && snapshot.auth.userId
            ? String(snapshot.auth.userId)
            : "";
        const stateUserId =
          state.auth && state.auth.userId ? String(state.auth.userId) : "";
        // Jangan mencampur data tamu dengan data akun (atau akun berbeda).
        if (snapshotUserId !== stateUserId) return 0;
        const snapshotMeta =
          snapshot.meta && typeof snapshot.meta === "object"
            ? clone(snapshot.meta)
            : {};
        const changes = computeChangesFor(
          snapshot.data,
          snapshotMeta,
          snapshot.base,
        );
        let applied = 0;
        changes.forEach((change) => {
          const snapshotEntry = snapshotMeta[change.uid] || {};
          const currentEntry = state.meta[change.uid] || {};
          const snapshotU = Number(snapshotEntry.u) || 0;
          const currentU = Number(currentEntry.u) || 0;
          // Jangan timpa perubahan yang lebih baru di halaman online.
          if (snapshotU < currentU) return;
          if (change.d) {
            state.data[change.key] = (state.data[change.key] || []).filter(
              (row) => row.id !== change.id,
            );
          } else {
            const list = state.data[change.key] || (state.data[change.key] = []);
            const index = list.findIndex((row) => row.id === change.id);
            if (index >= 0) list[index] = clone(change.rec);
            else list.push(clone(change.rec));
          }
          state.meta[change.uid] = clone(snapshotEntry);
          applied++;
        });
        if (applied === 0) return 0;

        state.data = normalizeDataShape(state.data);
        state.savedData = clone(state.data);
        const currentVersion = Number(state.base && state.base.version) || 0;
        const snapshotVersion = Number(snapshot.base.version) || 0;
        // Base offline adalah keadaan server sebelum edit offline. Pakai bila
        // lebih baru agar perubahan tadi terdeteksi sebagai perubahan lokal.
        if (
          snapshot.base.data &&
          (snapshotVersion > currentVersion || currentVersion === 0)
        ) {
          state.base = {
            version: snapshotVersion,
            data: normalizeDataShape(clone(snapshot.base.data)),
            meta: clone(snapshot.base.meta || {}),
          };
        }
        kvSet(STORAGE_KEY, JSON.stringify(state.data));
        kvSet(META_KEY, JSON.stringify(state.meta));
        kvSet(BASE_KEY, JSON.stringify(state.base));
        return applied;
      }

      function adoptNativeOfflineEdits() {
        if (isOfflineFallback()) return 0;
        return adoptOfflineChanges(loadNativeSnapshot());
      }

      async function pushData(baseVersion, providedChanges) {
        const changes = providedChanges || computeChanges();

        const response = await apiRequest("/sync.php", {
          baseVersion: baseVersion,
          changes: changes,
          deviceId: deviceId(),
        }, "POST");
        const serverU = response.serverTime
          ? response.serverTime * 1000
          : serverNow();
        const nextMeta = clone(state.meta);
        changes.forEach((change) => {
          const entry = nextMeta[change.uid] || {};
          if (change.d) {
            nextMeta[change.uid] = { u: serverU, d: 1, rec: change.rec, f: {} };
          } else {
            const fields = {};
            Object.keys(change.rec).forEach((field) => {
              if (field !== "id") fields[field] = serverU;
            });
            nextMeta[change.uid] = { u: serverU, d: 0, f: fields };
          }
        });
        state.meta = nextMeta;
        kvSet(META_KEY, JSON.stringify(state.meta));
        state.base = {
          version: response.version,
          data: clone(state.data),
          meta: clone(nextMeta),
        };
        kvSet(BASE_KEY, JSON.stringify(state.base));
        saveOfflineSnapshot();
      }

      async function syncNow(retries, manual) {
        if (isOfflineFallback()) {
          if (manual) {
            showToast("Mode offline — perubahan akan disinkronkan saat online");
          }
          return;
        }
        if (state.authBusy) return;
        if (syncing || !state.auth || !API_BASE) return;
        if (typeof navigator !== "undefined" && navigator.onLine === false) {
          updateSyncIndicator("pending", "Offline — menunggu koneksi");
          return;
        }
        const attempt = typeof retries === "number" ? retries : 2;
        syncing = true;
        updateSyncIndicator("syncing", "Menyinkronisasi…");
        try {
          const remote = await apiRequest("/sync.php", null, "GET");
          if (!remote.empty) {
            const merged = mergeData(state.base, state.data, remote);
            applyMerged(merged, remote.version, remote);
          }
          // Hitung perubahan SETELAH merge. Dengan base = snapshot server
          // terbaru, hanya field yang benar-benar masih berbeda yang dikirim,
          // sehingga perubahan perangkat lain tidak tertimpa nilai lama.
          const pendingChanges = computeChanges();
          if (pendingChanges.length > 0) {
            await pushData(remote.empty ? 0 : remote.version, pendingChanges);
          }
          updateSyncIndicator("ok", "Tersinkron " + new Date().toLocaleTimeString("id-ID"));
        } catch (e) {
          if (
            (e.code === "VERSION_CONFLICT" || (e.status && e.status >= 500)) &&
            attempt > 0
          ) {
            syncing = false;
            await syncNow(attempt - 1);
            return;
          }
          if (e.code === "UNAUTHORIZED") {
            updateSyncIndicator("error", "Sesi perlu diperbarui. Silakan masuk lagi.");
            openAuthModal("Sesi perlu diperbarui. Silakan masuk lagi.");
          }
          if (
            e.code === "INVALID_RESPONSE" &&
            !state.authBusy &&
            !browserWindow.sessionStorage.getItem("taniku_reloaded")
          ) {
            browserWindow.sessionStorage.setItem("taniku_reloaded", "1");
            locationObj.reload();
            return;
          }
          updateSyncIndicator("error", e.message || "Sinkronisasi gagal");
        } finally {
          syncing = false;
        }
      }

      async function activateAccount(token, email, userId, refreshToken) {
        state.auth = {
          token: token,
          email: email,
          userId: userId,
          refreshToken: refreshToken || "",
        };
        kvSet(AUTH_KEY, JSON.stringify(state.auth));
        nativeSave(AUTH_KEY, JSON.stringify(state.auth));
        setAccountKeys(userId);
        ensureAccountDataFromLegacy(userId);
        renderAccountAvatar();
        const loaded = loadData();
        state.data = loaded;
        state.meta = loadMeta(loaded);
        state.savedData = clone(loaded);
        state.base = loadBase();
        state.selectedMusimId = null;
        renderCurrentPage();
        updateSyncIndicator("syncing", "Menyinkronisasi…");
        await syncNow();
        saveOfflineSnapshot();
      }

      async function submitAuth(event) {
        if (event) event.preventDefault();
        const emailEl = document.getElementById("authEmail");
        const passwordEl = document.getElementById("authPassword");
        const confirmEl = document.getElementById("authPasswordConfirm");
        const nameEl = document.getElementById("authName");
        if (!emailEl || !passwordEl) return;
        const email = emailEl.value.trim();
        const password = passwordEl.value;
        const action = state.authMode;
        if (action === "register" && (!confirmEl || password !== confirmEl.value)) {
          showToast("Konfirmasi kata sandi tidak sama", "error");
          if (confirmEl) confirmEl.focus();
          return;
        }
        const submit = document.getElementById("authSubmit");
        if (submit) {
          submit.disabled = true;
          submit.textContent = "Memproses…";
        }
        try {
          const response = await apiRequest("/auth.php", {
            action: action,
            email: email,
            password: password,
            name: action === "register" && nameEl ? nameEl.value.trim() : undefined,
            password_confirmation:
              action === "register" && confirmEl ? confirmEl.value : undefined,
          }, "POST");
          closeModal();
          if (response.needsVerification) {
            openVerificationModal(response.email);
            showToast("Email verifikasi sudah dikirim", "success");
            return;
          }
          await activateAccount(
            response.token,
            response.email,
            response.userId,
            response.refreshToken,
          );
          showToast("Berhasil masuk", "success");
          maybeStartCoachTour();
        } catch (e) {
          if (e.code === "EMAIL_NOT_VERIFIED") {
            closeModal();
            openVerificationModal(email, e.message);
            return;
          }
          showToast(e.message || "Gagal terhubung ke server", "error");
          if (submit) {
            submit.disabled = false;
            submit.textContent = action === "login" ? "Masuk" : "Buat Akun";
          }
        }
      }

      function setAuthMode(mode) {
        state.authMode = mode === "register" ? "register" : "login";
        openAuthModal();
      }

      function openAuthModal(message) {
        state.authBusy = true;
        const register = state.authMode === "register";
        openModal(
          "Akun Taniku",
          `
    ${message ? `<div class="card-sub" style="margin-bottom:12px;color:var(--danger)">${escapeHtml(message)}</div>` : ""}
    <div class="card-sub" style="margin-bottom:14px;">
      Masuk agar data tersinkron otomatis antar perangkat. Aplikasi tetap bisa dipakai tanpa akun.
    </div>
    <div class="auth-tabs">
      <button type="button" class="auth-tab ${register ? "" : "active"}" data-action="set-auth-mode" data-arg="login">Masuk</button>
      <button type="button" class="auth-tab ${register ? "active" : ""}" data-action="set-auth-mode" data-arg="register">Daftar</button>
    </div>
    <form id="authForm" data-form="submit-auth">
      <label class="auth-field">Email
        <input id="authEmail" type="email" autocomplete="email" required placeholder="nama@email.com" />
      </label>
      <label class="auth-field" style="${register ? "" : "display:none"}">Nama (opsional)
        <input id="authName" type="text" autocomplete="name" maxlength="80" placeholder="Nama kamu" />
      </label>
      <label class="auth-field">Kata sandi
        <input id="authPassword" type="password" autocomplete="${register ? "new-password" : "current-password"}" required minlength="8" placeholder="Minimal 8 karakter" />
      </label>
      <label class="auth-field" style="${register ? "" : "display:none"}">Konfirmasi kata sandi
        <input id="authPasswordConfirm" type="password" autocomplete="new-password" ${register ? "required" : ""} minlength="8" placeholder="Ulangi kata sandi" />
      </label>
      ${register ? "" : `<button type="button" class="link" style="font-size:13px;padding:2px 0;margin-bottom:6px;" data-action="call" data-fn="openForgotModal">Lupa kata sandi?</button>`}
      <button id="authSubmit" type="submit" class="btn btn-primary" style="width:100%;margin-top:6px;">
        ${register ? "Buat Akun" : "Masuk"}
      </button>
    </form>
    <button type="button" class="btn btn-soft" style="width:100%;margin-top:8px;display:flex;flex-direction:column;gap:2px;" data-action="call" data-fn="skipAuth">
      <span style="font-size:15px;font-weight:600;">Lanjutkan tanpa akun</span>
      <span style="font-size:11px;font-weight:400;opacity:0.75;">Data hanya tersimpan di perangkat ini</span>
    </button>
    <div class="auth-note">Data kamu hanya dapat diakses dengan akun ini.</div>`
        );
      }

      function skipAuth() {
        kvSet(AUTH_SKIP_KEY, "1");
        closeModal();
        maybeStartCoachTour();
      }

      function openForgotModal() {
        openModal(
          "Lupa Kata Sandi",
          `
    <div class="card-sub" style="margin-bottom:14px;">
      Masukkan email akun kamu. Kami akan mengirim tautan untuk mengganti kata sandi.
    </div>
    <form data-form="forgot-password">
      <label class="auth-field">Email
        <input id="forgotEmail" type="email" required autocomplete="email" placeholder="nama@email.com" />
      </label>
      <button type="submit" class="btn btn-primary" style="width:100%;margin-top:8px;">Kirim Tautan Reset</button>
    </form>
    <button type="button" class="btn btn-soft" style="width:100%;margin-top:8px;" data-action="set-auth-mode" data-arg="login">Kembali ke Masuk</button>`
        );
      }

      async function forgotPassword(event) {
        if (event) event.preventDefault();
        const input = document.getElementById("forgotEmail");
        if (!input) return;
        try {
          const response = await apiRequest("/auth.php", {
            action: "forgot",
            email: input.value.trim(),
          }, "POST");
          showToast(response.message || "Tautan reset dikirim", "success");
          closeModal();
        } catch (e) {
          showToast(e.message || "Gagal mengirim tautan", "error");
        }
      }

      function openResetModal(token) {
        browserWindow.__tanikuResetToken = token;
        openModal(
          "Ganti Kata Sandi",
          `
    <div class="card-sub" style="margin-bottom:14px;">Masukkan kata sandi baru kamu.</div>
    <form data-form="submit-reset">
      <label class="auth-field">Kata sandi baru
        <input id="resetPassword" type="password" required minlength="8" autocomplete="new-password" placeholder="Minimal 8 karakter" />
      </label>
      <label class="auth-field">Konfirmasi kata sandi
        <input id="resetConfirm" type="password" required minlength="8" autocomplete="new-password" placeholder="Ulangi kata sandi" />
      </label>
      <button type="submit" class="btn btn-primary" style="width:100%;margin-top:8px;">Simpan Kata Sandi</button>
    </form>`
        );
      }

      async function submitReset(event) {
        if (event) event.preventDefault();
        const password = document.getElementById("resetPassword");
        const confirm = document.getElementById("resetConfirm");
        if (!password || !confirm) return;
        if (password.value !== confirm.value) {
          showToast("Konfirmasi kata sandi tidak sama", "error");
          return;
        }
        try {
          const response = await apiRequest("/auth.php", {
            action: "reset",
            token: browserWindow.__tanikuResetToken,
            password: password.value,
            password_confirmation: confirm.value,
          }, "POST");
          closeModal();
          browserWindow.__tanikuResetToken = null;
          historyObj.replaceState(
            null,
            "",
            locationObj.pathname.replace(/\/reset\/?$/, "/"),
          );
          showToast(response.message || "Kata sandi diganti", "success");
          state.authMode = "login";
          openAuthModal();
        } catch (e) {
          showToast(e.message || "Gagal mengganti kata sandi", "error");
        }
      }

      function resetTokenFromLocation() {
        const params = new URLSearchParams(locationObj.search);
        const direct = params.get("reset");
        if (direct) return direct;
        if (/\/reset\/?$/.test(locationObj.pathname)) return params.get("token");
        return null;
      }

      async function handleResetParam() {
        const token = resetTokenFromLocation();
        if (!token) return;
        openResetModal(token);
      }

      function openVerificationModal(email, message) {
        browserWindow.__tanikuVerifyEmail = email;
        openModal(
          "Verifikasi Email",
          `
    <div class="card-sub" style="margin-bottom:12px;">
      Tautan verifikasi sudah dikirim ke <b>${escapeHtml(email)}</b>.
      Buka email tersebut dan klik tombol <b>Verifikasi Email</b>.
      Cek juga folder Spam/Promosi kalau tidak muncul.
    </div>
    ${message ? `<div class="card-sub" style="margin-bottom:12px;color:var(--warning)">${escapeHtml(message)}</div>` : ""}
    <div style="display:flex; gap:8px;">
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="resendVerification">Kirim Ulang</button>
      <button type="button" class="btn btn-primary" style="flex:1;" data-action="call" data-fn="afterVerify">Sudah Verifikasi</button>
    </div>
    <button type="button" class="btn btn-soft" style="width:100%;margin-top:8px;" data-action="call" data-fn="closeModal">Nanti saja</button>
    <div class="auth-note">Akun baru aktif setelah email diverifikasi.</div>`
        );
      }

      async function resendVerification() {
        const email = browserWindow.__tanikuVerifyEmail;
        if (!email) return;
        try {
          const response = await apiRequest("/auth.php", {
            action: "resend",
            email: email,
          }, "POST");
          showToast(response.message || "Email verifikasi dikirim ulang", "success");
        } catch (e) {
          showToast(e.message || "Gagal mengirim ulang", "error");
        }
      }

      function afterVerify() {
        closeModal();
        state.authMode = "login";
        openAuthModal("Silakan masuk kembali setelah email terverifikasi.");
      }

      async function handleVerifyParam() {
        const token = new URLSearchParams(locationObj.search).get("verify");
        if (!token) return;
        try {
          const response = await apiRequest("/auth.php", {
            action: "verify",
            token: token,
          }, "POST");
          showToast(
            response.alreadyVerified
              ? "Email sudah terverifikasi"
              : "Email berhasil diverifikasi. Silakan masuk.",
            "success"
          );
          historyObj.replaceState(null, "", locationObj.pathname);
        } catch (e) {
          showToast(e.message || "Verifikasi gagal", "error");
        }
        state.authMode = "login";
        openAuthModal();
      }

      function openWelcomeModal() {
        openModal(
          "Selamat datang di Taniku",
          `
    <div class="card-sub" style="margin-bottom:14px;">
      Catat lahan, aktivitas, biaya, dan panen seperti biasa. Masuk dengan akun agar
      data tersinkron otomatis dan bisa dibuka dari perangkat lain.
    </div>
    <div style="display:flex; gap:8px;">
      <button type="button" class="btn btn-primary" style="flex:1;" data-action="set-auth-mode" data-arg="login">Masuk / Daftar</button>
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="skipAuth">Lanjutkan tanpa akun</button>
    </div>`
        );
      }

      function openAccountModal() {
        if (!state.auth) {
          openAuthModal();
          return;
        }
        const status = state.syncMessage || "Belum disinkronisasi";
        openModal(
          "Akun & Sinkronisasi",
          `
    <div class="card-sub" style="margin-bottom:10px;">
      Masuk sebagai <b>${escapeHtml(state.auth.email)}</b>
    </div>
    <div class="card" style="padding:12px;margin-bottom:14px;">
      <div style="font-size:13px;color:var(--text-muted);">Status sinkronisasi</div>
      <div id="syncStatusText" style="font-weight:600;">${escapeHtml(status)}</div>
      <button type="button" class="btn btn-primary btn-block" style="margin-top:8px;" data-action="call" data-fn="syncNow">Sinkron sekarang</button>
    </div>
    <div style="display:flex; gap:8px;">
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="openAccountSettings">Pengaturan</button>
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="logoutAccount">Keluar</button>
    </div>`
        );
      }

      function clearLocalSession(options) {
        const opts = options || {};
        const userId = state.auth && state.auth.userId;
        state.auth = null;
        kvRemove(AUTH_KEY);
        kvRemove(LAST_USER_KEY);
        kvRemove(AUTH_SKIP_KEY);
        renderAccountAvatar();
        if (opts.wipe && userId) {
          // Akun dihapus: hapus salinan lokal milik akun tersebut.
          kvRemove("taniku_v1_" + userId);
          kvRemove("taniku_meta_v1_" + userId);
          kvRemove("taniku_sync_base_v1_" + userId);
        }
        // Kembali ke key "tamu" agar data akun lama tidak termuat lagi.
        setAccountKeys();
        state.data = emptyData();
        state.meta = {};
        state.savedData = clone(state.data);
        state.base = { version: 0, data: emptyData(), meta: {} };
        state.selectedMusimId = null;
        state.search = { lahan: "", aktivitas: "", panen: "" };
        state.filterLahan = { aktivitas: null, panen: null };
        state.dateFilter = {
          aktivitas: { from: "", to: "" },
          panen: { from: "", to: "" },
        };
        kvRemove(OFFLINE_SNAPSHOT_KEY);
        kvRemove(DATA_SAVED_AT_KEY);
        closeModal();
        navigate("home", true);
        updateSyncIndicator("pending", "Data akun disembunyikan");
      }

      async function logoutAccount() {
        try {
          await apiRequest("/auth.php", { action: "logout" }, "POST");
        } catch (e) {}
        clearLocalSession({ wipe: false });
        showToast(
          "Telah keluar. Data akun disembunyikan dari perangkat ini.",
          "success",
        );
      }

      function openAccountSettings() {
        openModal(
          "Pengaturan Akun",
          `
    <div class="form-section-title">Ganti kata sandi</div>
    <form data-form="submit-change-password" style="margin-bottom:18px;">
      <label class="auth-field">Kata sandi lama
        <input type="password" name="current_password" required autocomplete="current-password" />
      </label>
      <label class="auth-field">Kata sandi baru
        <input type="password" name="new_password" required minlength="8" autocomplete="new-password" />
      </label>
      <label class="auth-field">Konfirmasi kata sandi baru
        <input type="password" name="new_password_confirmation" required minlength="8" autocomplete="new-password" />
      </label>
      <button type="submit" class="btn btn-primary" style="width:100%;">Simpan Kata Sandi</button>
    </form>

    <div class="form-section-title">Ganti email</div>
    <form data-form="submit-change-email" style="margin-bottom:18px;">
      <label class="auth-field">Email baru
        <input type="email" name="new_email" required autocomplete="email" placeholder="nama@email.com" />
      </label>
      <label class="auth-field">Kata sandi saat ini
        <input type="password" name="password" required autocomplete="current-password" />
      </label>
      <button type="submit" class="btn btn-outline" style="width:100%;">Kirim Verifikasi</button>
    </form>

    <div class="form-section-title">Sesi &amp; akun</div>
    <!-- Kirim ulang semua data dihapus -->
    <button type="button" class="btn btn-soft" style="width:100%;margin-bottom:8px;" data-action="call" data-fn="logoutAllDevices">Keluar dari semua perangkat</button>
    <button type="button" class="btn btn-outline" style="width:100%;color:var(--danger);border-color:var(--danger);" data-action="call" data-fn="openDeleteAccount">Hapus akun</button>`
        );
      }

      async function submitChangePassword(event) {
        if (event) event.preventDefault();
        const fd = new FormData(event.target);
        try {
          const response = await apiRequest("/auth.php", {
            action: "change_password",
            current_password: fd.get("current_password"),
            new_password: fd.get("new_password"),
            new_password_confirmation: fd.get("new_password_confirmation"),
          }, "POST");
          event.target.reset();
          showToast(response.message || "Kata sandi diperbarui", "success");
        } catch (e) {
          showToast(e.message || "Gagal memperbarui kata sandi", "error");
        }
      }

      async function submitChangeEmail(event) {
        if (event) event.preventDefault();
        const fd = new FormData(event.target);
        try {
          const response = await apiRequest("/auth.php", {
            action: "change_email",
            new_email: String(fd.get("new_email") || "").trim(),
            password: fd.get("password"),
          }, "POST");
          const email = response.email;
          if (state.auth && email) {
            state.auth.email = email;
            kvSet(AUTH_KEY, JSON.stringify(state.auth));
          }
          openVerificationModal(email, "Email berubah. Verifikasi email baru kamu.");
          showToast(response.message || "Email diperbarui", "success");
        } catch (e) {
          showToast(e.message || "Gagal mengubah email", "error");
        }
      }

      async function logoutAllDevices() {
        try {
          const response = await apiRequest("/auth.php", { action: "logout_all" }, "POST");
          clearLocalSession({ wipe: false });
          showToast(response.message || "Semua perangkat dikeluarkan", "success");
        } catch (e) {
          showToast(e.message || "Gagal", "error");
        }
      }

      function openDeleteAccount() {
        openModal(
          "Hapus Akun",
          `
    <div class="card-sub" style="margin-bottom:14px;color:var(--danger);">
      Akun beserta seluruh data di server akan dihapus permanen. Salinan data akun ini di perangkat juga dibersihkan. Tindakan ini tidak bisa dibatalkan.
    </div>
    <form data-form="submit-delete-account">
      <label class="auth-field">Kata sandi
        <input type="password" name="password" required autocomplete="current-password" />
      </label>
      <label class="auth-field">Ketik <b>hapus akun</b> untuk konfirmasi
        <input type="text" name="confirm" required placeholder="hapus akun" />
      </label>
      <button type="submit" class="btn btn-danger" style="width:100%;">Hapus Akun Saya</button>
    </form>
    <button type="button" class="btn btn-soft" style="width:100%;margin-top:8px;" data-action="call" data-fn="openAccountSettings">Batal</button>`
        );
      }

      async function submitDeleteAccount(event) {
        if (event) event.preventDefault();
        const fd = new FormData(event.target);
        try {
          const response = await apiRequest("/auth.php", {
            action: "delete_account",
            password: fd.get("password"),
            confirm: fd.get("confirm"),
          }, "POST");
          clearLocalSession({ wipe: true });
          showToast(response.message || "Akun dihapus", "success");
          locationObj.reload();
        } catch (e) {
          showToast(e.message || "Gagal menghapus akun", "error");
        }
      }

      // ============ CADANGAN & PEMULIHAN DATA ============
      // Format file sama dengan aplikasi Android (app: "taniku"), sehingga
      // cadangan dari website bisa dipulihkan di APK dan sebaliknya.
      function backupSnapshot() {
        return {
          app: "taniku",
          format: 1,
          exportedAt: Date.now(),
          versionName: appVersionInfo().version || "web",
          accountEmail: state.auth && state.auth.email ? state.auth.email : "",
          data: clone(state.data),
          meta: clone(state.meta),
          base: {
            version: Number(state.base && state.base.version) || 0,
            data: clone((state.base && state.base.data) || emptyData()),
            meta: clone((state.base && state.base.meta) || {}),
          },
        };
      }

      const BackupCrypto =
        typeof module !== "undefined" && module.exports
          ? require("./lib/backup-crypto.js")
          : browserWindow.TanikuBackupCrypto;
      const { backupIsEncrypted, encryptBackup, decryptBackup } = BackupCrypto;

      async function inspectBackupAsync(raw, password) {
        if (!backupIsEncrypted(raw)) return inspectBackup(raw);
        return inspectBackup(await decryptBackup(raw, password));
      }

      async function exportBackup() {
        try {
          const password = browserWindow.prompt
            ? browserWindow.prompt("Kata sandi cadangan (opsional):", "") || ""
            : "";
          let content = JSON.stringify(backupSnapshot(), null, 2);
          if (password) content = await encryptBackup(content, password);
          const blob = new Blob([content], {
            type: "application/json",
          });
          const url = URL.createObjectURL(blob);
          const d = new Date();
          const pad = (n) => String(n).padStart(2, "0");
          const stamp =
            d.getFullYear().toString() +
            pad(d.getMonth() + 1) +
            pad(d.getDate()) +
            "-" +
            pad(d.getHours()) +
            pad(d.getMinutes());
          const link = document.createElement("a");
          link.href = url;
          link.download = "taniku-cadangan-" + stamp + ".json";
          document.body.appendChild(link);
          link.click();
          link.remove();
          setTimeout(() => URL.revokeObjectURL(url), 4000);
          showToast("Cadangan tersimpan", "success");
        } catch (e) {
          showToast("Gagal menyimpan cadangan", "error");
        }
      }

      // ============ EKSPOR CSV (sama dengan buildCsv di Android) ============
      // Escape satu bidang CSV (RFC 4180). Bila spreadsheetText dan teks diawali
      // =, +, -, atau @ (setelah spasi/tab), tambahkan awalan ' agar tidak dibaca
      // sebagai rumus spreadsheet (formula injection).
      function csvEscape(value, spreadsheetText = false) {
        let v = String(value ?? "");
        if (spreadsheetText && /^[ \t]*[=+\-@]/.test(v)) v = "'" + v;
        return /[",\n\r]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
      }
      function csvNum(v) {
        const n = Number(v);
        return Number.isFinite(n) ? String(n) : "null";
      }
      function buildCsv(data, kind) {
        const lines = [];
        const row = (fields) => lines.push(fields.join(","));
        const musimById = (id) => (data.musimTanam || []).find((m) => m.id === id);
        const lahanById = (id) => (data.lahan || []).find((l) => l.id === id);
        if (kind === "lahan") {
          row(["nama", "luas", "lokasi", "dibuat"]);
          (data.lahan || []).forEach((l) => {
            row([
              csvEscape(l.nama || "", true),
              csvNum(l.luas),
              csvEscape(l.lokasi || "", true),
              csvEscape(l.createdAt || ""),
            ]);
          });
        } else if (kind === "aktivitas") {
          row(["tanggal", "jenis", "kategori", "sarana", "jumlah", "satuan", "nominal", "catatan", "lahan", "komoditas"]);
          (data.aktivitas || []).forEach((a) => {
            const m = musimById(a.musimId);
            const l = m ? lahanById(m.lahanId) : null;
            row([
              csvEscape(a.tanggal || ""),
              csvEscape(a.jenis || "", true),
              csvEscape(a.kategori || "", true),
              csvEscape(a.sarana || "", true),
              csvNum(a.jumlah),
              csvEscape(a.satuan || "", true),
              csvNum(a.nominal),
              csvEscape(a.catatan || "", true),
              csvEscape(l ? l.nama : "-"),
              csvEscape(m ? m.komoditas : "-"),
            ]);
          });
        } else if (kind === "panen") {
          row(["tanggal", "komoditas", "lahan", "kuantitas", "satuan", "terjual", "jumlah_pembeli", "pendapatan"]);
          (data.panen || []).forEach((p) => {
            const m = musimById(p.musimId);
            const l = m ? lahanById(m.lahanId) : null;
            row([
              csvEscape(p.tglPanen || ""),
              csvEscape(m ? m.komoditas : "-"),
              csvEscape(l ? l.nama : "-"),
              csvNum(p.kuantitas),
              csvEscape(p.satuan || "", true),
              csvNum(terjualOf(p)),
              csvNum(salesOf(p).length),
              csvNum(pendapatanOf(p)),
            ]);
          });
        } else if (kind === "saprotan") {
          row(["nama", "kategori", "satuan", "harga", "stok_efektif", "stok_minimal", "stok_kapasitas", "diperbarui"]);
          (data.saprotan || []).forEach((r) => {
            row([
              csvEscape(r.nama || "", true),
              csvEscape(r.kategori || "", true),
              csvEscape(r.satuan || "", true),
              csvNum(r.harga),
              csvNum(stokEfektifSaprotan(r)),
              csvNum(r.stokMin),
              csvNum(saprotanKapasitasOf(r)),
              csvEscape(r.updatedAt || r.createdAt || ""),
            ]);
          });
        } else {
          return "\uFEFF";
        }
        return "\uFEFF" + lines.join("\r\n") + "\r\n";
      }
      async function exportCsvAll() {
        const kinds = ["lahan", "aktivitas", "panen", "saprotan"];
        const d = new Date();
        const pad = (n) => String(n).padStart(2, "0");
        const stamp =
          d.getFullYear().toString() +
          pad(d.getMonth() + 1) +
          pad(d.getDate()) +
          "-" +
          pad(d.getHours()) +
          pad(d.getMinutes());
        kinds.forEach((kind, i) => {
          setTimeout(() => {
            const blob = new Blob([buildCsv(state.data, kind)], {
              type: "text/csv;charset=utf-8",
            });
            const url = URL.createObjectURL(blob);
            const link = document.createElement("a");
            link.href = url;
            link.download = "taniku-" + kind + "-" + stamp + ".csv";
            document.body.appendChild(link);
            link.click();
            link.remove();
            setTimeout(() => URL.revokeObjectURL(url), 4000);
          }, i * 300);
        });
        showToast("CSV tersimpan (4 berkas)", "success");
      }

      function inspectBackup(raw) {
        let json;
        try {
          json = JSON.parse(String(raw || ""));
        } catch (e) {
          throw new Error("File cadangan tidak valid");
        }
        if (!json || typeof json !== "object" || json.app !== "taniku") {
          throw new Error("File ini bukan cadangan Taniku");
        }
        if (!json.data || typeof json.data !== "object") {
          throw new Error("File cadangan tidak berisi data");
        }
        const data = normalizeDataShape(json.data);
        const count = (key) => (Array.isArray(data[key]) ? data[key].length : 0);
        return {
          json,
          exportedAt: Number(json.exportedAt) || 0,
          accountEmail: typeof json.accountEmail === "string" ? json.accountEmail : "",
          versionName: typeof json.versionName === "string" ? json.versionName : "",
          lahan: count("lahan"),
          musim: count("musimTanam"),
          aktivitas: count("aktivitas"),
          panen: count("panen"),
        };
      }

      function openDataModal() {
        openModal(
          "Cadangkan &amp; Pulihkan",
          `
    <div class="card-sub" style="margin-bottom:14px;">
      Simpan data ke file JSON atau pulihkan dari cadangan. File yang sama bisa dipakai di aplikasi Android Taniku. Saat menyimpan, kamu bisa mengisi kata sandi untuk mengunci file.
    </div>
    <button type="button" class="btn btn-primary" style="width:100%;margin-bottom:8px;" data-action="call" data-fn="exportBackup">Cadangkan data</button>
    <button type="button" class="btn btn-outline" style="width:100%;margin-bottom:8px;" data-action="call" data-fn="exportCsvAll">Ekspor CSV (4 berkas)</button>
    <button type="button" class="btn btn-outline" style="width:100%;" data-action="pick-backup-file">Pulihkan data</button>
    <input id="backupFileInput" type="file" accept="application/json,.json" style="display:none" data-change="handle-backup-file" />
    <div class="auth-note">Pemulihan mengganti data yang sedang aktif setelah konfirmasi.</div>`,
        );
      }

      function handleBackupFile(input) {
        const file = input && input.files && input.files[0];
        if (!file) return;
        const reader = new FileReader();
        reader.onload = async function () {
          const raw = String(reader.result || "");
          let preview;
          let password = "";
          try {
            if (backupIsEncrypted(raw)) {
              password = browserWindow.prompt
                ? browserWindow.prompt("Kata sandi cadangan:", "") || ""
                : "";
            }
            preview = await inspectBackupAsync(raw, password);
          } catch (e) {
            showToast(e && e.message ? e.message : "File cadangan tidak valid", "error");
            input.value = "";
            return;
          }
          const tanggal = preview.exportedAt
            ? new Date(preview.exportedAt).toLocaleString("id-ID")
            : "-";
          confirmAction({
            title: "Pulihkan Cadangan?",
            message:
              "Cadangan dibuat " + tanggal +
              (preview.accountEmail ? " · " + preview.accountEmail : "") +
              ". Isi: " + preview.lahan + " lahan, " + preview.musim + " musim, " +
              preview.aktivitas + " aktivitas, " + preview.panen + " panen. Data saat ini akan diganti.",
            confirmText: "Pulihkan",
            onConfirm() { applyBackup(raw, password); },
          });
          input.value = "";
        };
        reader.onerror = function () {
          showToast("Gagal membaca file", "error");
          input.value = "";
        };
        reader.readAsText(file);
      }

      async function applyBackup(raw, password = "") {
        const preview = await inspectBackupAsync(raw, password);
        const backup = preview.json;
        const data = normalizeDataShape(backup.data);
        const meta =
          backup.meta && typeof backup.meta === "object" ? clone(backup.meta) : {};
        const now = serverNow();
        COLLECTIONS.forEach((key) => {
          (data[key] || []).forEach((row) => {
            const uid = uidOf(key, row.id);
            if (!meta[uid]) {
              const fields = {};
              Object.keys(row).forEach((field) => {
                if (field !== "id") fields[field] = now;
              });
              meta[uid] = { u: now, d: 0, f: fields };
            }
          });
        });
        const baseRaw =
          backup.base && typeof backup.base === "object" ? backup.base : null;
        state.data = data;
        state.meta = meta;
        state.savedData = clone(data);
        state.base = baseRaw
          ? {
              version: Number(baseRaw.version) || 0,
              data: normalizeDataShape(baseRaw.data || emptyData()),
              meta:
                baseRaw.meta && typeof baseRaw.meta === "object"
                  ? clone(baseRaw.meta)
                  : {},
            }
          : { version: 0, data: emptyData(), meta: {} };
        kvSet(STORAGE_KEY, JSON.stringify(state.data));
        kvSet(META_KEY, JSON.stringify(state.meta));
        kvSet(BASE_KEY, JSON.stringify(state.base));
        saveOfflineSnapshot();
        scheduleSync();
        renderCurrentPage();
        renderAccountAvatar();
        showToast("Data dipulihkan", "success");
      }

      // Urutan kecil agar dua ID yang dibuat pada milidetik yang sama tidak
      // bertabrakan (mis. id penjualan dan penjualanId).
      let idSequence = Math.floor(Math.random() * 1000);
      function nextId(key) {
        const arr = Array.isArray(state.data[key]) ? state.data[key] : [];
        const maxExisting = arr.length
          ? Math.max(...arr.map((x) => Number(x.id) || 0))
          : 0;
        // ID berbasis waktu + urutan agar tidak bentrok antar perangkat offline.
        idSequence = (idSequence + 1) % 1000;
        const remoteSafeId = Date.now() * 1000 + idSequence;
        return Math.max(remoteSafeId, maxExisting + 1);
      }
      // ============ HELPERS ============
      function setSearch(key, value) {
        state.search[key] = String(value || "").toLowerCase();
        if (key === "lahan") renderLahan();
        if (key === "aktivitas") renderAktivitas();
        if (key === "panen") renderPanen();
        if (key === "saprotan") renderSaprotan();
      }

      function clearSearch(key) {
        state.search[key] = "";
        const input = document.getElementById(
          "search" + key.charAt(0).toUpperCase() + key.slice(1),
        );
        if (input) {
          input.value = "";
          input.focus();
        }
        if (key === "lahan") renderLahan();
        if (key === "aktivitas") renderAktivitas();
        if (key === "panen") renderPanen();
        if (key === "saprotan") renderSaprotan();
      }

      function setDateFilter(key, part, value) {
        state.dateFilter[key][part] = value || "";
        state.listLimit[key] = 50;
        if (key === "aktivitas") renderAktivitas();
        if (key === "panen") renderPanen();
        if (key === "saprotan") renderSaprotan();
      }

      function openLahanListFilter() {
        const f = state.lahanFilter;
        const lahanList = getLahanList();
        // Lokasi unik yang sudah ada (tanpa perlu mengetik)
        const lokasiList = Array.from(
          new Set(
            lahanList
              .map((l) => String(l.lokasi || "").trim())
              .filter((v) => v !== ""),
          ),
        ).sort((a, b) => a.localeCompare(b));
        const lokasiOptions = lokasiList
          .map(
            (loc) =>
              `<option value="${escapeHtml(loc)}" ${f.lokasi === loc ? "selected" : ""}>${escapeHtml(loc)}</option>`,
          )
          .join("");
        const komoditasList = Array.from(
          new Set(
            state.data.musimTanam
              .map((m) => String(m.komoditas || "").trim())
              .filter((v) => v !== ""),
          ),
        ).sort((a, b) => a.localeCompare(b));
        openModal(
          "Filter Lahan",
          `
    <div class="form-group">
      <label class="form-label">Lokasi</label>
      <select class="form-select" data-change="set-lahan-filter" data-arg="lokasi">
        <option value="" ${f.lokasi === "" ? "selected" : ""}>Semua lokasi</option>
        ${lokasiOptions}
      </select>
    </div>
    <div class="form-group">
      <label class="form-label">Komoditas</label>
      <select class="form-select" data-change="set-lahan-filter" data-arg="komoditas">
        <option value="" ${f.komoditas === "" ? "selected" : ""}>Semua komoditas</option>
        ${komoditasList.map((k) => `<option value="${escapeHtml(k)}" ${f.komoditas === k ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
      </select>
    </div>
    <div class="form-row">
      <label class="auth-field">Min (m²)
        <input class="form-input" type="number" min="0" inputmode="numeric" value="${escapeHtml(f.luasMin)}" placeholder="0" data-input="set-lahan-filter" data-arg="luasMin">
      </label>
      <label class="auth-field">Maks (m²)
        <input class="form-input" type="number" min="0" inputmode="numeric" value="${escapeHtml(f.luasMax)}" placeholder="∞" data-input="set-lahan-filter" data-arg="luasMax">
      </label>
    </div>
    <button type="button" class="btn btn-outline" style="width:100%;margin-top:10px;" data-action="call" data-fn="resetLahanFilter">Reset filter</button>`
        );
      }

      function setLahanFilter(part, value) {
        state.lahanFilter[part] = value || "";
        renderLahan();
      }

      function resetLahanFilter() {
        state.lahanFilter = { lokasi: "", komoditas: "", luasMin: "", luasMax: "" };
        const search = document.getElementById("searchLahan");
        state.search.lahan = "";
        if (search) search.value = "";
        closeModal();
        renderLahan();
      }

      function showMoreList(key) {
        state.listLimit[key] = (state.listLimit[key] || 50) + 50;
        if (key === "aktivitas") renderAktivitas();
        if (key === "panen") renderPanen();
        if (key === "saprotan") renderSaprotan();
      }

      function showToast(msg, type = "", action) {
        const t = document.getElementById("toast");
        t._action = action && typeof action.callback === "function" ? action : null;
        t.innerHTML =
          "<span>" +
          escapeHtml(msg) +
          "</span>" +
          (t._action
            ? `<button type="button" class="toast-action" data-action="call" data-fn="runToastAction">${escapeHtml(t._action.label)}</button>`
            : "");
        t.className = "toast show " + (type || "");
        clearTimeout(t._timer);
        t._timer = setTimeout(() => {
          t.className = "toast " + (type || "");
          t._action = null;
        }, t._action ? 6000 : 2500);
      }

      function runToastAction() {
        const t = document.getElementById("toast");
        if (!t || !t._action) return;
        const action = t._action;
        t._action = null;
        clearTimeout(t._timer);
        t.className = "toast";
        action.callback();
      }

      // ============ DATA QUERIES ============
      function getLahanList() {
        return state.data.lahan;
      }
      function getLahanMusim(lahanId) {
        return state.data.musimTanam.filter((m) => m.lahanId === lahanId);
      }
      // Foto komoditas untuk kartu musim aktif; null jika tidak dikenali.
      function komoditasFoto(nama) {
        const n = String(nama || "").toLowerCase();
        if (["cabai", "cabe", "lombok", "chili"].some((k) => n.includes(k))) return "cabai";
        if (n.includes("tomat")) return "tomat";
        if (n.includes("terong") || n.includes("terung")) return "terong";
        if (n.includes("jagung")) return "jagung";
        if (n.includes("padi") || n.includes("beras")) return "padi";
        if (n.includes("kangkung")) return "kangkung";
        if (n.includes("bawang") && !n.includes("putih")) return "bawang";
        if (n.includes("sawit")) return "sawit";
        return null;
      }
      function getActiveMusim() {
        const lahanIds = getLahanList().map((l) => l.id);
        const aktifList = state.data.musimTanam.filter(
          (m) => lahanIds.includes(m.lahanId) && m.status === "aktif",
        );
        if (aktifList.length === 0) return null;
        return (
          aktifList.find((m) => m.id === state.selectedMusimId) || aktifList[0]
        );
      }
      function getMusimById(id) {
        return state.data.musimTanam.find((m) => m.id === id);
      }
      function getLahanById(id) {
        return state.data.lahan.find((l) => l.id === id);
      }
      function getAktivitasForMusim(musimId) {
        return state.data.aktivitas
          .filter((a) => a.musimId === musimId)
          .sort((a, b) => b.tanggal.localeCompare(a.tanggal));
      }
      function getPanenForMusim(musimId) {
        return state.data.panen
          .filter((p) => p.musimId === musimId)
          .sort((a, b) => b.tglPanen.localeCompare(a.tglPanen));
      }
      function getAktivitasAll() {
        const musimIds = state.data.musimTanam
          .filter((m) => getLahanList().some((l) => l.id === m.lahanId))
          .map((m) => m.id);
        return state.data.aktivitas
          .filter((a) => musimIds.includes(a.musimId))
          .sort((a, b) => b.tanggal.localeCompare(a.tanggal));
      }
      function getPanenAll() {
        const musimIds = state.data.musimTanam
          .filter((m) => getLahanList().some((l) => l.id === m.lahanId))
          .map((m) => m.id);
        return state.data.panen
          .filter((p) => musimIds.includes(p.musimId))
          .sort((a, b) => b.tglPanen.localeCompare(a.tglPanen));
      }
      function getSaprotanList() {
        return state.data.saprotan || [];
      }
      function sortSaprotanByUpdated(list) {
        return list.slice().sort((a, b) => {
          const ta = String(a.updatedAt || a.createdAt || "");
          const tb = String(b.updatedAt || b.createdAt || "");
          return tb.localeCompare(ta) || (Number(b.id) || 0) - (Number(a.id) || 0);
        });
      }
      function saprotanUsageOf(id) {
        return state.data.aktivitas
          .filter((a) => Number(a.saprotanId) === id)
          .reduce((s, a) => s + (Number(a.saprotanJumlah) || 0), 0);
      }
      function stokEfektifSaprotan(row) {
        const dasar =
          row.stokDasar != null ? Number(row.stokDasar) || 0 : Number(row.stok) || 0;
        return dasar - saprotanUsageOf(row.id);
      }
      function saprotanKapasitasOf(row) {
        const k = Number(row.stokKapasitas);
        if (Number.isFinite(k) && k > 0) return k;
        return row.stokDasar != null ? Number(row.stokDasar) || 0 : Number(row.stok) || 0;
      }
      // Stok tersedia untuk item tertentu; saat mengedit aktivitas, pemakaian
      // record itu sendiri ditambahkan kembali karena sudah terpotong dari
      // stok efektif. Harus identik dengan stokTersediaUntukItem() di Android.
      function stokTersediaUntukItem(row, existing) {
        const own =
          existing && Number(existing.saprotanId) === Number(row.id)
            ? Number(existing.saprotanJumlah) || 0
            : 0;
        return stokEfektifSaprotan(row) + own;
      }
      function saprotanUntukJenis(jenis) {
        const j = String(jenis || "").trim();
        let kat = null;
        if (j === "Pemupukan") kat = ["pupuk"];
        else if (j === "Penyemprotan" || j === "Penyiangan") kat = ["pestisida"];
        else if (j === "Penanaman") kat = ["benih", "alat"];
        else if (j === "Pengairan" || j === "Panen") return [];
        else return getSaprotanList();
        return getSaprotanList().filter((r) =>
          kat.includes(String(r.kategori || "").trim().toLowerCase()),
        );
      }
      function kategoriDefaultUntukJenis(jenis) {
        switch (jenis) {
          case "Pemupukan":
            return "Pupuk";
          case "Penyemprotan":
          case "Penyiangan":
            return "Pestisida";
          case "Penanaman":
            return "Benih";
          case "Pengairan":
            return "Tenaga kerja";
          default:
            return "Benih";
        }
      }
      function nilaiStokAktivitas(a) {
        const sid = Number(a.saprotanId) || 0;
        if (!sid) return 0;
        const s = getSaprotanList().find((x) => x.id === sid);
        return (Number(a.saprotanJumlah) || 0) * (s ? Number(s.harga) || 0 : 0);
      }
      const formatAngka = (n) =>
        (Math.round((Number(n) || 0) * 10) / 10).toLocaleString("id-ID");
      function groupedClass(i, n) {
        if (n <= 1) return "grouped-single";
        if (i === 0) return "grouped-first";
        if (i === n - 1) return "grouped-last";
        return "grouped-middle";
      }

      // ============ MODE PILIH BANYAK ============
      const selectionState = { page: null, ids: new Set(), totalIds: [] };
      function renderSelectionBar(page) {
        const el = document.getElementById(page + "SelectionBar");
        if (!el) return;
        if (selectionState.page !== page) {
          el.innerHTML = "";
          return;
        }
        const count = selectionState.ids.size;
        el.innerHTML = `
    <div class="selection-bar">
      <button type="button" class="btn-ghost icon-btn" id="selCancel" aria-label="Batalkan pilihan">✕</button>
      <span class="sel-count">${count} dipilih</span>
      ${count < selectionState.totalIds.length ? `<button type="button" class="btn btn-outline btn-sm" id="selAll">Pilih semua</button>` : ""}
      <button type="button" class="btn-ghost icon-btn sel-delete" id="selDelete" aria-label="Hapus terpilih"><span class="action-icon" style="--icon:url('img/icons/filled-delete.svg');background-color:var(--danger) !important"></span></button>
    </div>`;
        el.querySelector("#selCancel").addEventListener("click", exitSelection);
        el.querySelector("#selDelete").addEventListener("click", () => confirmBulkDelete(page));
        const allBtn = el.querySelector("#selAll");
        if (allBtn) {
          allBtn.addEventListener("click", () => {
            selectionState.ids = new Set(selectionState.totalIds);
            renderCurrentPage();
          });
        }
      }
      function exitSelection() {
        selectionState.page = null;
        selectionState.ids = new Set();
        renderCurrentPage();
      }
      function bindCards(page, editFn, items) {
        selectionState.totalIds = items.map((x) => x.id);
        renderSelectionBar(page);
        const root = document.getElementById(page + "List");
        if (!root) return;
        root.querySelectorAll("[data-sel-id]").forEach((card) => {
          const id = Number(card.dataset.selId);
          if (selectionState.page === page && selectionState.ids.has(id)) {
            card.classList.add("selected-card");
          }
          // Kartu tanpa tombol di dalamnya (Aktivitas/Panen/Saprotan) dibuat
          // bisa difokuskan agar terjangkau keyboard dan hint Tridactyl/Vimium.
          if (!card.querySelector("button")) {
            card.tabIndex = 0;
            card.setAttribute("role", "button");
            card.addEventListener("keydown", (e) => {
              if (e.target !== card) return;
              if (e.key === "Enter" || e.key === " ") {
                e.preventDefault();
                card.click();
              }
            });
          }
          card.addEventListener("click", () => {
            if (selectionState.page === page) {
              if (selectionState.ids.has(id)) selectionState.ids.delete(id);
              else selectionState.ids.add(id);
              card.classList.toggle("selected-card", selectionState.ids.has(id));
              renderSelectionBar(page);
            } else if (typeof window[editFn] === "function") {
              window[editFn](id);
            }
          });
          let timer = null;
          card.addEventListener("pointerdown", () => {
            timer = setTimeout(() => {
              timer = null;
              if (selectionState.page !== page) {
                selectionState.page = page;
                selectionState.ids = new Set([id]);
              }
              renderCurrentPage();
            }, 450);
          });
          const cancel = () => {
            if (timer) {
              clearTimeout(timer);
              timer = null;
            }
          };
          card.addEventListener("pointerup", cancel);
          card.addEventListener("pointercancel", cancel);
          card.addEventListener("pointerleave", cancel);
          card.addEventListener("contextmenu", (e) => {
            if (selectionState.page === page) e.preventDefault();
          });
        });
      }
      function confirmBulkDelete(page) {
        const ids = [...selectionState.ids];
        if (!ids.length) return;
        confirmAction({
          title: "Hapus item terpilih?",
          message: ids.length + " item akan dihapus. Tindakan ini tidak bisa dibatalkan.",
          confirmText: "Hapus",
          onConfirm() {
            if (page === "lahan") {
              let firstError = null;
              ids.forEach((id) => {
                const musimList = state.data.musimTanam.filter((m) => m.lahanId === id);
                if (musimList.some((m) => m.status === "aktif")) {
                  if (!firstError) firstError = "Tidak bisa hapus: tutup musim tanam aktif terlebih dahulu";
                  return;
                }
                const musimIds = musimList.map((m) => m.id);
                state.data.musimTanam = state.data.musimTanam.filter((m) => m.lahanId !== id);
                state.data.aktivitas = state.data.aktivitas.filter((a) => !musimIds.includes(a.musimId));
                state.data.panen = state.data.panen.filter((p) => !musimIds.includes(p.musimId));
                state.data.lahan = state.data.lahan.filter((x) => x.id !== id);
                resetSelectedMusim(musimIds);
              });
              saveData();
              exitSelection();
              if (firstError) showToast(firstError, "error");
              else showToast("Item terpilih dihapus", "success");
              return;
            }
            if (page === "aktivitas") {
              state.data.aktivitas = state.data.aktivitas.filter((x) => !ids.includes(x.id));
            }
            if (page === "panen") {
              state.data.panen = state.data.panen.filter((x) => !ids.includes(x.id));
            }
            if (page === "saprotan") {
              state.data.saprotan = state.data.saprotan.filter((x) => !ids.includes(x.id));
              state.data.riwayatStok = (state.data.riwayatStok || []).filter(
                (r) => !ids.includes(Number(r.saprotanId)),
              );
            }
            saveData();
            exitSelection();
            showToast("Item terpilih dihapus", "success");
          },
        });
      }

      function getFilterLahan(page) {
        const id = state.filterLahan[page];
        if (!id) return null;
        return getLahanList().some((l) => l.id === id) ? id : null;
      }
      function setFilterLahan(page, lahanId) {
        const id = lahanId ? parseInt(lahanId) : null;
        state.filterLahan[page] =
          id && getLahanList().some((l) => l.id === id) ? id : null;
        closeModal();
        if (page === "aktivitas") renderAktivitas();
        if (page === "panen") renderPanen();
        if (page === "saprotan") renderSaprotan();
      }
      function openLahanFilter(page) {
        const lahanList = getLahanList();
        const isAktivitas = page === "aktivitas";
        const aktifId = getFilterLahan(page) || 0;
        const dates = state.dateFilter[page];
        const aktifKomoditas = state.komoditasFilter[page] || "";
        const komoditasList = Array.from(
          new Set(
            state.data.musimTanam
              .map((m) => String(m.komoditas || "").trim())
              .filter((v) => v !== ""),
          ),
        ).sort((a, b) => a.localeCompare(b));
        const options = lahanList
          .map(
            (l) =>
              `<option value="${l.id}" ${aktifId === l.id ? "selected" : ""}>${escapeHtml(l.nama)}</option>`,
          )
          .join("");
        openModal(
          "Filter " + (isAktivitas ? "Aktivitas" : "Panen"),
          `
    <div class="form-group">
      <label class="form-label">Lahan</label>
      <select class="form-select" data-change="set-filter-lahan" data-page="${page}">
        <option value="0" ${aktifId === 0 ? "selected" : ""}>Semua lahan</option>
        ${options}
      </select>
    </div>
    <div class="form-group">
      <label class="form-label">Komoditas</label>
      <select class="form-select" data-change="set-komoditas-filter" data-page="${page}">
        <option value="" ${aktifKomoditas === "" ? "selected" : ""}>Semua komoditas</option>
        ${komoditasList.map((k) => `<option value="${escapeHtml(k)}" ${aktifKomoditas === k ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
      </select>
    </div>
    <div class="form-row">
      <label class="auth-field">Dari tanggal
        <input class="form-input" type="date" value="${escapeHtml(dates.from)}" data-change="set-date-filter" data-page="${page}" data-which="from">
      </label>
      <label class="auth-field">Sampai tanggal
        <input class="form-input" type="date" value="${escapeHtml(dates.to)}" data-change="set-date-filter" data-page="${page}" data-which="to">
      </label>
    </div>
    <button type="button" class="btn btn-outline" style="width:100%;margin-top:10px;" data-action="reset-list-filter" data-page="${page}">Reset filter</button>`
        );
      }
      function setKomoditasFilter(page, value) {
        state.komoditasFilter[page] = value || "";
        closeModal();
        if (page === "aktivitas") renderAktivitas();
        if (page === "panen") renderPanen();
        if (page === "saprotan") renderSaprotan();
      }
      function resetListFilter(page) {
        setFilterLahan(page, null);
        state.komoditasFilter[page] = "";
        state.dateFilter[page] = { from: "", to: "" };
        state.search[page] = "";
        state.listLimit[page] = 50;
        const searchInput = document.getElementById("search" + (page === "aktivitas" ? "Aktivitas" : "Panen"));
        if (searchInput) searchInput.value = "";
        if (page === "aktivitas") renderAktivitas();
        if (page === "panen") renderPanen();
        if (page === "saprotan") renderSaprotan();
        closeModal();
      }
      function renderFilterLahanInfo(page, infoId, lahanId, total, shown, forceAktif) {
        const btn = document.getElementById(page + "FilterBtn");
        const lahan = lahanId ? getLahanById(lahanId) : null;
        const komoditas = state.komoditasFilter[page] || "";
        const aktif = !!lahan || !!komoditas || !!forceAktif;
        if (btn) {
          btn.textContent = "Filter";
          btn.classList.toggle("btn-primary", aktif);
          btn.classList.toggle("btn-outline", !aktif);
          btn.classList.toggle("has-filter", aktif);
          btn.setAttribute("aria-label", aktif ? "Filter aktif" : "Filter");
        }
      }
      // penjualan array dalam panen (multi-buyer). Kompatibel dengan legacy.
      const SATUAN_BERAT_KE_KG = { kg: 1, kuintal: 100, ton: 1000 };
      function faktorKeKg(satuan) {
        const k = String(satuan || "").trim().toLowerCase();
        return Object.prototype.hasOwnProperty.call(SATUAN_BERAT_KE_KG, k)
          ? SATUAN_BERAT_KE_KG[k]
          : null;
      }
      // null berarti satuan tidak bisa dikonversi (mis. kg ke ikat).
      function konversiJumlah(qty, dari, ke) {
        const a = faktorKeKg(dari);
        const b = faktorKeKg(ke);
        const n = Number(qty) || 0;
        if (a != null && b != null) return (n * a) / b;
        if (
          String(dari || "").trim().toLowerCase() ===
          String(ke || "").trim().toLowerCase()
        )
          return n;
        return null;
      }
      function satuanJualOf(sale, p) {
        const s = String((sale && sale.satuan) || "").trim();
        return s || String((p && p.satuan) || "kg");
      }
      function salesOf(p) {
        if (Array.isArray(p.penjualan) && p.penjualan.length > 0) {
          return p.penjualan;
        }
        if ((Number(p.hargaSatuan) || 0) > 0 || p.tglJual) {
          return [{
            kuantitasJual: Number(p.kuantitas) || 0,
            hargaSatuan: Number(p.hargaSatuan) || 0,
            pembeli: p.pembeli || "",
            tglJual: p.tglJual || "",
            satuan: p.satuan || "kg",
          }];
        }
        return [];
      }
      function terjualPerSatuan(p) {
        const hasil = {};
        salesOf(p).forEach((s) => {
          const u = satuanJualOf(s, p);
          hasil[u] = (hasil[u] || 0) + (Number(s.kuantitasJual) || 0);
        });
        return hasil;
      }
      function terjualKeSatuan(p, satuan) {
        return salesOf(p).reduce((sum, s) => {
          const n = konversiJumlah(s.kuantitasJual, satuanJualOf(s, p), satuan);
          return n == null ? sum : sum + n;
        }, 0);
      }
      function terjualOf(p) {
        return terjualKeSatuan(p, p.satuan || "kg");
      }
      function sisaOf(p) {
        return Math.max(0, (Number(p.kuantitas) || 0) - terjualOf(p));
      }
      function pendapatanOf(p) {
        return salesOf(p).reduce((s, x) => s + (Number(x.kuantitasJual) || 0) * (Number(x.hargaSatuan) || 0), 0);
      }
      function tambahPenjualan(p, data) {
        if (!Array.isArray(p.penjualan)) p.penjualan = [];
        // Migrasikan penjualan legacy (satu pembeli) agar tidak hilang saat
        // pembeli berikutnya ditambahkan.
        if (
          p.penjualan.length === 0 &&
          ((Number(p.hargaSatuan) || 0) > 0 || p.tglJual)
        ) {
          p.penjualan.push({
            id: nextId("penjualan"),
            penjualanId: nextId("penjualan"),
            panenId: p.id,
            tglJual: p.tglJual || "",
            pembeli: p.pembeli || "",
            kuantitasJual: Number(p.kuantitas) || 0,
            hargaSatuan: Number(p.hargaSatuan) || 0,
            satuan: p.satuan || "kg",
          });
        }
        const sale = {
          id: nextId("penjualan"),
          penjualanId: nextId("penjualan"),
          panenId: p.id,
          tglJual: data.tglJual || "",
          pembeli: String(data.pembeli || "").trim(),
          kuantitasJual: Number(data.kuantitasJual) || 0,
          hargaSatuan: Number(data.hargaSatuan) || 0,
          satuan: String(data.satuan || p.satuan || "kg").trim() || "kg",
        };
        p.penjualan.push(sale);
        // Hapus penjualan legacy agar tidak dihitung dua kali.
        p.tglJual = "";
        p.pembeli = "";
        p.hargaSatuan = 0;
        return sale;
      }
      function hitungLabaRugi(musimId) {
        const biaya = state.data.aktivitas
          .filter((a) => a.musimId === musimId)
          .reduce((s, a) => s + (Number(a.nominal) || 0) + nilaiStokAktivitas(a), 0);
        const pendapatan = state.data.panen
          .filter((p) => p.musimId === musimId)
          .reduce((s, p) => s + pendapatanOf(p), 0);
        return { biaya, pendapatan, laba: pendapatan - biaya };
      }
      function totalPanenForMusim(musimId) {
        return state.data.panen
          .filter((p) => p.musimId === musimId)
          .reduce((s, p) => s + p.kuantitas, 0);
      }

      function pageFromLocation() {
        const hash = String(locationObj.hash || "").replace(/^#/, "");
        return ["home", "lahan", "aktivitas", "panen", "saprotan", "laporan"].includes(hash)
          ? hash
          : "home";
      }

      function showApp() {
        document.getElementById("app").classList.remove("hidden");
        const initial = pageFromLocation();
        state.currentPage = initial;
        navigate(initial, true, true);
        try {
          historyObj.replaceState({ page: initial }, "", "#" + initial);
        } catch (e) {}
      }

      // ============ NAVIGATION ============
      function navigate(page, skipScroll, fromHistory) {
        if (!document.getElementById("page-" + page)) return;
        const changed = state.currentPage !== page;
        state.currentPage = page;
        document
          .querySelectorAll(".page")
          .forEach((p) => p.classList.add("hidden"));
        document.getElementById("page-" + page).classList.remove("hidden");
        document.querySelectorAll(".nav-item").forEach((n) => {
          const active = n.dataset.page === page;
          n.classList.toggle("active", active);
          if (active) n.setAttribute("aria-current", "page");
          else n.removeAttribute("aria-current");
        });
        if (changed && !fromHistory) {
          // Simpan riwayat agar tombol back Android/browser kembali ke
          // halaman sebelumnya, bukan langsung keluar aplikasi.
          try {
            historyObj.pushState({ page }, "", "#" + page);
          } catch (e) {}
        }
        if (!skipScroll) {
          browserWindow.scrollTo({ top: 0, behavior: "smooth" });
        }
        if (page === "home") renderHome();
        if (page === "lahan") renderLahan();
        if (page === "aktivitas") renderAktivitas();
        if (page === "panen") renderPanen();
        if (page === "saprotan") renderSaprotan();
        if (page === "laporan") renderLaporan();
      }

      // ============ RENDER: HOME ============
      // Kelas sudut berkelompok per posisi, cermin groupedMetricShape Android:
      // tile di atas baris terakhir semua sudut 6px; baris terakhir sudut luar bawah 28px
      // (kiri bawah-start, kanan bawah-end); tile tunggal di baris terakhir melebar penuh
      // dan mendapat kedua sudut bawah 28px.
      function musimTileGroupClass(index, count) {
        const lastRow = Math.floor((count - 1) / 2);
        const row = Math.floor(index / 2);
        if (row !== lastRow) return "";
        const col = index % 2;
        const itemsInLastRow = count - lastRow * 2;
        const bl = col === 0;
        const br = col === 1 || itemsInLastRow === 1;
        return (bl ? " grp-bl" : "") + (br ? " grp-br" : "");
      }
      function buildMusimMetricTilesHtml(items) {
        const lastRow = Math.floor((items.length - 1) / 2);
        const itemsInLastRow = items.length - lastRow * 2;
        return items
          .map((item, i) => {
            const loneLast = Math.floor(i / 2) === lastRow && itemsInLastRow === 1;
            const cls =
              "musim-tile musim-tile-click" +
              (loneLast ? " musim-tile-wide" : "") +
              musimTileGroupClass(i, items.length);
            const valueAttrs =
              (item.valueClass ? ` class="${item.valueClass}"` : "") +
              (item.valueStyle ? ` style="${item.valueStyle}"` : "");
            return `<div class="${cls}" role="button" tabindex="0" data-action="navigate" data-page="laporan">
            <div class="musim-tile-label">${item.label}</div>
            <div class="musim-stat-body">
              ${item.icon}
              <div class="musim-stat-values">
                <b${valueAttrs}>${item.value}</b>
                <span>${item.sub}</span>
              </div>
            </div>
          </div>`;
          })
          .join("\n");
      }
      function renderHome() {
        const musim = getActiveMusim();
        const musimCard = document.getElementById("activeMusimCard");
        const metricsGrid = document.getElementById("metricsGrid");

        if (!musim) {
          musimCard.innerHTML = `
      <div class="card" style="text-align:center; padding: 24px;">
        <div style="font-size: 36px; margin-bottom: 8px;">🌱</div>
        <div style="font-weight: 600; margin-bottom: 6px;">Belum ada musim tanam aktif</div>
        <div class="card-sub" style="margin-bottom: 12px;">Mulai dengan menambahkan lahan &amp; musim tanam</div>
        <button class="btn btn-primary btn-sm" data-action="navigate" data-page="lahan">Kelola Lahan</button>
      </div>`;
          metricsGrid.innerHTML = "";
        } else {
          const lahan = getLahanById(musim.lahanId);
          const { biaya, pendapatan, laba } = hitungLabaRugi(musim.id);
          const panen = totalPanenForMusim(musim.id);
          const jumlahAktivitas = state.data.aktivitas.filter((a) => a.musimId === musim.id).length;
          const panenMusim = state.data.panen.filter((p) => p.musimId === musim.id);
          const jumlahPembeli = panenMusim.reduce((n, p) => n + salesOf(p).length, 0);
          const marginTeks =
            pendapatan > 0
              ? "margin " + Math.round((laba / pendapatan) * 100) + "%"
              : "belum ada penjualan";
          const tglMulai = new Date(musim.tglMulai);
          const selisihHari = Math.floor(
            (new Date() - tglMulai) / (1000 * 60 * 60 * 24),
          );
          const hariBerjalan =
            Number.isFinite(selisihHari) && selisihHari > 0 ? selisihHari : 1;
          const foto = komoditasFoto(musim.komoditas);
          const metricItems = [
            {
              label: "Biaya",
              icon: `<svg class="musim-tile-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M19 14V6c0-1.1-.9-2-2-2H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zm-9-1c-1.66 0-3-1.34-3-3s1.34-3 3-3 3 1.34 3 3-1.34 3-3 3zm13-6v11c0 1.1-.9 2-2 2H4v-2h17V7h2z"/></svg>`,
              value: formatRupiah(biaya),
              sub: `${jumlahAktivitas} aktivitas`,
            },
            {
              label: "Panen",
              icon: `<svg class="musim-tile-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M19.5 12c.93 0 1.78.28 2.5.76V8c0-1.1-.9-2-2-2h-6.29l-1.06-1.06 1.41-1.41-.71-.71-3.53 3.53.71.71 1.41-1.41L13 6.71V9c0 1.1-.9 2-2 2h-.54A5.98 5.98 0 0 1 12 15c0 .34-.04.67-.09 1h3.14c.25-2.25 2.14-4 4.45-4z"/><path d="M19.5 13c-1.93 0-3.5 1.57-3.5 3.5s1.57 3.5 3.5 3.5 3.5-1.57 3.5-3.5-1.57-3.5-3.5-3.5zm0 5c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zM4 9h5c0-1.1-.9-2-2-2H4c-.55 0-1 .45-1 1s.45 1 1 1zm5.83 4.82-.18-.47.93-.35a4.92 4.92 0 0 0-2.31-2.43l-.4.89-.46-.21.4-.9C7.26 10.13 6.64 10 6 10c-.53 0-1.04.11-1.52.26l.34.91-.47.18-.35-.93a4.92 4.92 0 0 0-2.43 2.31l.89.4-.21.46-.9-.4C1.13 13.74 1 14.36 1 15c0 .53.11 1.04.26 1.52l.91-.34.18.47-.93.35a4.92 4.92 0 0 0 2.31 2.43l.4-.89.46.21-.4.9c.55.22 1.17.35 1.81.35.53 0 1.04-.11 1.52-.26l-.34-.91.47-.18.35.93a4.92 4.92 0 0 0 2.43-2.31l-.89-.4.21-.46.9.4c.22-.55.35-1.17.35-1.81 0-.53-.11-1.04-.26-1.52l-.91.34zm-2.68 3.95c-1.53.63-3.29-.09-3.92-1.62-.63-1.53.09-3.29 1.62-3.92 1.53-.63 3.29.09 3.92 1.62.64 1.53-.09 3.29-1.62 3.92z"/></svg>`,
              value: `${panen.toLocaleString("id-ID")} kg`,
              sub: `${panenMusim.length} catatan`,
              valueClass: "positive",
              valueStyle: "color:var(--primary)",
            },
            {
              label: "Penjualan",
              icon: `<svg class="musim-tile-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M7 18c-1.1 0-1.99.9-1.99 2S5.9 22 7 22s2-.9 2-2-.9-2-2-2zM1 2v2h2l3.6 7.59-1.35 2.45c-.16.28-.25.61-.25.96 0 1.1.9 2 2 2h12v-2H7.42c-.14 0-.25-.11-.25-.25l.03-.12 1.2-2.18h7.45c.75 0 1.41-.41 1.75-1.03L21.7 5H5.21l-.94-2H1zm16 16c-1.1 0-1.99.9-1.99 2s.89 2 1.99 2 2-.9 2-2-.9-2-2-2z"/></svg>`,
              value: formatRupiah(pendapatan),
              sub: `${jumlahPembeli} pembeli`,
            },
            {
              label: laba >= 0 ? "Laba" : "Rugi",
              icon: `<svg class="musim-tile-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="${laba >= 0 ? "m16 6 2.29 2.29-4.88 4.88-4-4L2 16.59 3.41 18l6-6 4 4 6.3-6.29L22 12V6z" : "m16 18 2.29-2.29-4.88-4.88-4 4L2 7.41 3.41 6l6 6 4-4 6.3 6.29L22 12v6z"}"/></svg>`,
              value: formatRupiah(Math.abs(laba)),
              sub: marginTeks,
              valueClass: laba >= 0 ? "positive" : "negative",
              valueStyle: `color:${laba >= 0 ? "var(--primary)" : "var(--danger)"}`,
            },
          ];
          musimCard.innerHTML = `
      <div class="musim-grid">
          <div class="musim-tile musim-tile-wide musim-tile-click musim-hero" role="button" tabindex="0"
               aria-label="Ganti lahan dan musim aktif"
               data-action="call" data-fn="openMusimSwitcher">
            ${foto ? `<div class="musim-hero-foto" style="background-image:url('img/komoditas/${foto}.jpg');background-image:image-set(url('img/komoditas/${foto}.webp') type('image/webp'), url('img/komoditas/${foto}.jpg') type('image/jpeg'))" aria-hidden="true"></div><div class="musim-hero-fade" aria-hidden="true"></div>` : ""}
            <div class="musim-hero-head">
              <span class="musim-hero-label">Musim aktif</span>
              <span class="musim-hero-switch" aria-hidden="true">⇄</span>
            </div>
            <div class="musim-hero-main">
              <span class="musim-hero-icon icon-mask" style="--icon:url('img/icons/filled-landscape.svg')" aria-hidden="true"></span>
              <div class="musim-hero-values">
                <div class="musim-hero-name">${escapeHtml(musim.komoditas)}</div>
                <div class="musim-hero-lahan">${lahan ? escapeHtml(lahan.nama) : "?"}</div>
                <div class="musim-hero-sub">Mulai ${formatTanggal(musim.tglMulai)} · hari ke-${hariBerjalan}</div>
              </div>
            </div>
          </div>
          ${buildMusimMetricTilesHtml(metricItems)}
        </div>${
        lahan && lahan.contoh
          ? '<div class="sample-note">Data contoh untuk uji tampilan, bukan data hasil penelitian lapangan.</div>'
          : ""
      }`;

          metricsGrid.innerHTML = "";
        }

        const history = buildCombinedHistory();
        const recentEl = document.getElementById("recentAktivitas");
        if (history.length === 0) {
          recentEl.innerHTML = `<div class="empty-state"><div class="empty-icon">📝</div><div class="empty-text">Belum ada riwayat tercatat</div><button class="btn btn-primary btn-sm" data-action="navigate" data-page="lahan">Kelola Lahan</button></div>`;
        } else {
          recentEl.innerHTML = history.map(renderHistoryItem).join("");
        }
      }

      const HISTORY_ICONS = {
        aktivitas: "description",
        saprotan: "inventory_2",
        panen: "agriculture",
        jual: "payments",
        lahan: "landscape",
      };
      function renderHistoryItem(item) {
        const amountClass =
          item.type === "jual" ? "income" : item.type === "saprotan" ? "saprotan" : "expense";
        const amountColor =
          amountClass === "income" ? "var(--success)" : amountClass === "saprotan" ? "var(--secondary)" : "var(--danger)";
        const amount =
          item.amount != null
            ? `<div class="list-item-amount ${amountClass}" style="color:${amountColor}">${formatRupiah(item.amount)}</div>`
            : item.detail
              ? `<div class="list-item-amount detail">${escapeHtml(item.detail)}</div>`
              : `<div class="list-item-amount">-</div>`;
        return `
        <div class="history-item history-${item.type}">
          <span class="history-icon" style="--icon:url('img/icons/filled-${HISTORY_ICONS[item.type] || "description"}.svg')" aria-hidden="true"></span>
          <div class="list-item-main">
            <div class="list-item-title">${escapeHtml(item.title)}</div>
            <div class="list-item-sub">${formatTanggal(item.tanggal)} · ${escapeHtml(item.subtitle || "-")}</div>
          </div>
          ${amount}
        </div>`;
      }

      function buildCombinedHistory() {
        const items = [];

        // Aktivitas
        getAktivitasAll().forEach((a) => {
          const m = getMusimById(a.musimId);
          const l = m ? getLahanById(m.lahanId) : null;
          items.push({
            type: "aktivitas",
            tanggal: a.tanggal,
            title: a.jenis + (a.kategori ? " · " + a.kategori : ""),
            subtitle: (l ? l.nama : "-") + (a.sarana ? " · " + a.sarana : "") + (a.jumlah ? " · " + a.jumlah + " " + a.satuan : ""),
            amount: (Number(a.nominal) || 0) + nilaiStokAktivitas(a),
            sortId: Number(a.id) || 0,
          });
        });

        // Panen
        state.data.panen.forEach((p) => {
          const m = getMusimById(p.musimId);
          const l = m ? getLahanById(m.lahanId) : null;
          items.push({
            type: "panen",
            tanggal: p.tglPanen,
            title: "Panen " + (m ? m.komoditas : ""),
            subtitle: l ? l.nama : "-",
            amount: null,
            detail: p.kuantitas + " " + p.satuan,
            sortId: Number(p.id) || 0,
          });
          // Penjualan: multi-buyer penjualan[] + legacy
          salesOf(p).forEach((s) => {
            if ((Number(s.hargaSatuan) || 0) <= 0 && !s.tglJual) return;
            items.push({
              type: "jual",
              tanggal: s.tglJual || p.tglJual || p.tglPanen,
              title: "Jual " + (m ? m.komoditas : ""),
              subtitle: (s.pembeli || "-") + " · " + (s.kuantitasJual || 0) + " " + (s.satuan || p.satuan) + " × Rp " + formatRupiah(s.hargaSatuan || 0),
              amount: (Number(s.kuantitasJual) || 0) * (Number(s.hargaSatuan) || 0),
              sortId: Number(s.id ?? p.id) || 0,
            });
          });
        });

        // Lahan events (create / close / start)
        state.data.lahan.forEach((l) => {
          // created
          items.push({
            type: "lahan",
            tanggal: (l.createdAt || today()).substring(0, 10),
            title: "Lahan dibuat",
            subtitle: l.nama + (l.luas ? " · " + l.luas + " m²" : ""),
            amount: null,
            sortId: Number(l.id) || 0,
          });
        });
        state.data.musimTanam.forEach((m) => {
          const l = getLahanById(m.lahanId);
          items.push({
            type: "lahan",
            tanggal: m.tglMulai,
            title: "Musim mulai",
            subtitle: (m.komoditas || "-") + (l ? " · " + l.nama : ""),
            amount: null,
            sortId: Number(m.id) || 0,
          });
          if (m.tglSelesai) {
            items.push({
              type: "lahan",
              tanggal: m.tglSelesai,
              title: "Musim selesai",
              subtitle: (m.komoditas || "-") + (l ? " · " + l.nama : ""),
              amount: null,
              sortId: Number(m.id) || 0,
            });
          }
        });

        // Sort desc by tanggal
        // Riwayat stok; baris yatim (item sudah dihapus) dilewati.
        const sapIds = new Set(getSaprotanList().map((s) => s.id));
        (state.data.riwayatStok || []).forEach((r) => {
          const sid = Number(r.saprotanId) || 0;
          if (sid > 0 && !sapIds.has(sid)) return;
          items.push({
            type: "saprotan",
            tanggal: r.tanggal || today(),
            title: r.nama || "Saprotan",
            subtitle:
              (r.jenis === "masuk" ? "Stok masuk" : "Koreksi stok") +
              (r.kategori ? " · " + r.kategori : ""),
            amount: Number(r.totalHarga) || 0,
            sortId: Number(r.id) || 0,
          });
        });

        // Urut utama tanggal; pada tanggal yang sama yang paling baru dicatat
        // (id terbesar, berbasis waktu pembuatan) tampil lebih dulu. Sama
        // dengan Android (Models.kt buildCombinedHistory).
        items.sort((a, b) => {
          const byDate = (b.tanggal || "").localeCompare(a.tanggal || "");
          if (byDate !== 0) return byDate;
          return (Number(b.sortId) || 0) - (Number(a.sortId) || 0);
        });
        return items;
      }

      // ============ MUSIM SWITCHER ============
      function openMusimSwitcher() {
        const lahanList = getLahanList();
        if (lahanList.length === 0) {
          showToast("Belum ada lahan", "error");
          return;
        }
        const aktifSekarang = getActiveMusim();
        const rows = lahanList
          .map((l) => {
            const aktif = state.data.musimTanam.find(
              (m) => m.lahanId === l.id && m.status === "aktif",
            );
            if (!aktif) {
              return `
        <button type="button" class="musim-option" data-action="buat-musim-dari-switcher" data-id="${l.id}">
          <span class="musim-option-main">
            <span class="musim-option-name">${escapeHtml(l.nama)}</span>
            <span class="musim-option-sub">Belum ada musim aktif</span>
          </span>
          <span class="musim-option-action">+ Buat</span>
        </button>`;
            }
            const isCurrent = aktifSekarang && aktif.id === aktifSekarang.id;
            return `
      <button type="button" class="musim-option ${isCurrent ? "selected" : ""}" data-action="pilih-musim-aktif" data-id="${aktif.id}">
        <span class="musim-option-main">
          <span class="musim-option-name">${escapeHtml(l.nama)}</span>
          <span class="musim-option-sub">${escapeHtml(aktif.komoditas)} · mulai ${formatTanggal(aktif.tglMulai)}</span>
        </span>
        <span class="musim-option-check">${isCurrent ? "✓" : "›"}</span>
      </button>`;
          })
          .join("");
        openModal(
          "Pilih Lahan &amp; Musim Aktif",
          `
    <div class="musim-option-list">${rows}</div>
    <p class="musim-option-note">Data di Beranda (biaya, panen, laba) mengikuti musim yang dipilih.</p>`,
        );
      }

      function pilihMusimAktif(musimId) {
        const m = getMusimById(musimId);
        if (!m) return;
        state.selectedMusimId = musimId;
        try {
          kvSet("taniku_active_musim", String(musimId));
        } catch (e) {}
        closeModal();
        renderHome();
        const l = getLahanById(m.lahanId);
        showToast(
          "Musim aktif: " + m.komoditas + (l ? " · " + l.nama : ""),
          "success",
        );
      }

      function buatMusimDariSwitcher(lahanId) {
        closeModal();
        openMusimModal(lahanId);
      }

      function resetSelectedMusim(musimIds) {
        if (musimIds.includes(state.selectedMusimId)) {
          state.selectedMusimId = null;
          try {
            kvRemove("taniku_active_musim");
          } catch (e) {}
        }
      }

      // ============ RENDER: LAHAN ============
      function renderLahan() {
        let lahanList = getLahanList();
        const query = state.search.lahan;
        if (query) {
          lahanList = lahanList.filter((l) =>
            [l.nama, l.lokasi, l.luas, ...getLahanMusim(l.id).map((m) => m.komoditas)]
              .join(" ")
              .toLowerCase()
              .includes(query),
          );
        }
        const f = state.lahanFilter;
        if (f.lokasi) {
          lahanList = lahanList.filter((l) =>
            String(l.lokasi || "")
              .toLowerCase()
              .includes(f.lokasi.toLowerCase()),
          );
        }
        if (f.komoditas) {
          lahanList = lahanList.filter((l) =>
            getLahanMusim(l.id).some(
              (m) => String(m.komoditas || "").toLowerCase() === f.komoditas.toLowerCase(),
            ),
          );
        }
        if (f.luasMin !== "") {
          lahanList = lahanList.filter((l) => Number(l.luas) >= Number(f.luasMin));
        }
        if (f.luasMax !== "") {
          lahanList = lahanList.filter((l) => Number(l.luas) <= Number(f.luasMax));
        }
        const filterActive = !!(f.lokasi || f.komoditas || f.luasMin !== "" || f.luasMax !== "");
        const filterBtn = document.getElementById("lahanFilterBtn");
        if (filterBtn) {
          filterBtn.classList.toggle("has-filter", filterActive);
          filterBtn.classList.toggle("btn-primary", filterActive);
          filterBtn.classList.toggle("btn-outline", !filterActive);
          filterBtn.setAttribute("aria-label", filterActive ? "Filter aktif" : "Filter");
        }
        const el = document.getElementById("lahanList");
        if (lahanList.length === 0) {
          const filtered = query || f.lokasi || f.komoditas || f.luasMin !== "" || f.luasMax !== "";
          el.innerHTML = filtered
            ? `<div class="empty-state"><div class="empty-icon">🔍</div><div class="empty-text">Tidak ada lahan yang cocok.<br>Coba ubah pencarian atau filter.</div></div>`
            : `<div class="empty-state"><div class="empty-icon">🌱</div><div class="empty-text">Belum ada lahan.<br>Tap "+ Lahan" untuk menambahkan.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openLahanModal">+ Lahan</button></div>`;
          return;
        }
        el.innerHTML = lahanList
          .map((l, i) => {
            const musim = getLahanMusim(l.id);
            const aktif = musim.find((m) => m.status === "aktif");
            const musimIds = musim.map((m) => m.id);
            const aktivitasCount = state.data.aktivitas.filter((a) =>
              musimIds.includes(a.musimId),
            ).length;
            const panenCount = state.data.panen.filter((p) =>
              musimIds.includes(p.musimId),
            ).length;
            return `
      <div class="card ${groupedClass(i, lahanList.length)}" data-sel-id="${l.id}">
        <div style="display:flex; justify-content:space-between; align-items:flex-start;">
          <div>
            <div class="card-title">${escapeHtml(l.nama)}${l.contoh ? ' <span class="chip chip-contoh">Data contoh</span>' : ""}</div>
            <div class="card-sub">${l.luas.toLocaleString("id-ID")} m² · ${escapeHtml(l.lokasi)}</div>
            <div class="card-sub" style="margin-top:4px;">${musim.length} musim · ${aktivitasCount} aktivitas · ${panenCount} panen</div>
          </div>
        </div>
        ${
          aktif
            ? `<div style="background:var(--primary-bg); border-radius:8px; padding:10px;">
               <div style="display:flex; justify-content:space-between; align-items:center; gap:8px;">
                 <div style="min-width:0;">
                   <span class="chip">Aktif</span>
                   <span style="font-weight:600; margin-left:6px; font-size:13px;">${escapeHtml(aktif.komoditas)}</span>
                   <div class="card-sub" style="margin-top:4px;">Sejak ${formatTanggal(aktif.tglMulai)}</div>
                 </div>
                 <button class="btn btn-sm btn-tonal-warning" data-action="close-musim" data-id="${aktif.id}">Tutup</button>
               </div>
             </div>`
            : `<button class="btn btn-outline btn-sm btn-block" style="margin-top:8px;" data-action="open-musim-modal" data-id="${l.id}">+ Buat Musim Tanam</button>`
        }
      </div>`;
          })
          .join("");
        bindCards("lahan", "editLahan", lahanList);
      }

      // ============ RENDER: AKTIVITAS ============
      function renderAktivitas() {
        const semua = getAktivitasAll();
        const lahanId = getFilterLahan("aktivitas");
        const list = lahanId
          ? semua.filter((a) => {
              const m = getMusimById(a.musimId);
              return m && m.lahanId === lahanId;
            })
          : semua;
        const query = state.search.aktivitas;
        const dates = state.dateFilter.aktivitas;
        let filtered = query
          ? list.filter((a) => {
              const m = getMusimById(a.musimId);
              return [a.jenis, a.sarana, a.catatan, formatTanggal(a.tanggal), m ? m.komoditas : ""]
                .join(" ")
                .toLowerCase()
                .includes(query);
            })
          : list;
        const komoditas = state.komoditasFilter.aktivitas;
        if (komoditas) {
          filtered = filtered.filter((a) => {
            const m = getMusimById(a.musimId);
            return m && String(m.komoditas || "") === komoditas;
          });
        }
        if (dates.from) filtered = filtered.filter((a) => a.tanggal >= dates.from);
        if (dates.to) filtered = filtered.filter((a) => a.tanggal <= dates.to);
        const visible = filtered.slice(0, state.listLimit.aktivitas);
        renderFilterLahanInfo(
          "aktivitas",
          "aktivitasFilterInfo",
          lahanId,
          semua.length,
          filtered.length,
          !!(dates.from || dates.to),
        );
        const el = document.getElementById("aktivitasList");
        if (filtered.length === 0) {
          const lahan = lahanId ? getLahanById(lahanId) : null;
          el.innerHTML = lahan
            ? `<div class="empty-state"><div class="empty-icon">📝</div><div class="empty-text">Belum ada aktivitas untuk ${escapeHtml(lahan.nama)}.<br>Tap "+ Catat" untuk mulai.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openAktivitasModal">+ Catat</button></div>`
            : `<div class="empty-state"><div class="empty-icon">📝</div><div class="empty-text">Belum ada aktivitas tercatat.<br>Tap "+ Catat" untuk mulai.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openAktivitasModal">+ Catat</button></div>`;
          return;
        }
        el.innerHTML = visible
          .map((a, i) => {
            const m = getMusimById(a.musimId);
            const l = m ? getLahanById(m.lahanId) : null;
            const nilaiStok = nilaiStokAktivitas(a);
            const totalAktivitas = (Number(a.nominal) || 0) + nilaiStok;
            const detail = [
              a.sarana ? escapeHtml(a.sarana) : "",
              a.jumlah ? `${a.jumlah} ${escapeHtml(a.satuan)}` : "",
              a.catatan ? escapeHtml(a.catatan) : "",
            ]
              .filter(Boolean)
              .join(" · ");
            return `
      <div class="list-item ${groupedClass(i, visible.length)}" data-sel-id="${a.id}">
        <div class="list-item-top">
          <div class="list-item-main">
            <div class="list-item-title">${escapeHtml(a.jenis)}${a.kategori ? ` <span class="chip">${escapeHtml(a.kategori)}</span>` : ""}</div>
            <div class="list-item-sub">${formatTanggal(a.tanggal)} · ${l ? escapeHtml(l.nama) : "-"}</div>
            ${detail ? `<div class="list-item-sub">${detail}</div>` : ""}
          </div>
          <div class="list-item-side">
            <div class="list-item-amount expense" style="color:var(--danger)">${formatRupiah(totalAktivitas)}</div>
            ${nilaiStok > 0 && Number(a.nominal) > 0 ? `<div class="upah-sub">upah ${formatRupiah(a.nominal)}</div>` : ""}
          </div>
        </div>
      </div>`;
          })
          .join("") +
          (filtered.length > visible.length
            ? `<button class="btn btn-outline" style="width:100%;margin-top:8px;" data-action="show-more" data-page="aktivitas">Tampilkan lebih banyak (${filtered.length - visible.length})</button>`
            : "");
        bindCards("aktivitas", "editAktivitas", filtered);
      }

      // ============ RENDER: PANEN ============
      function renderPanen() {
        const semua = getPanenAll();
        const lahanId = getFilterLahan("panen");
        const list = lahanId
          ? semua.filter((p) => {
              const m = getMusimById(p.musimId);
              return m && m.lahanId === lahanId;
            })
          : semua;
        const query = state.search.panen;
        const dates = state.dateFilter.panen;
        let filtered = query
          ? list.filter((p) => {
              const m = getMusimById(p.musimId);
              const haystack = [p.satuan, formatTanggal(p.tglPanen), m ? m.komoditas : ""];
              salesOf(p).forEach((s) => {
                haystack.push(s.pembeli, formatTanggal(s.tglJual));
              });
              return haystack.join(" ").toLowerCase().includes(query);
            })
          : list;
        const komoditas = state.komoditasFilter.panen;
        if (komoditas) {
          filtered = filtered.filter((p) => {
            const m = getMusimById(p.musimId);
            return m && String(m.komoditas || "") === komoditas;
          });
        }
        if (dates.from) filtered = filtered.filter((p) => p.tglPanen >= dates.from);
        if (dates.to) filtered = filtered.filter((p) => p.tglPanen <= dates.to);
        const visible = filtered.slice(0, state.listLimit.panen);
        renderFilterLahanInfo(
          "panen",
          "panenFilterInfo",
          lahanId,
          semua.length,
          filtered.length,
          !!(dates.from || dates.to),
        );
        const el = document.getElementById("panenList");
        if (filtered.length === 0) {
          const lahan = lahanId ? getLahanById(lahanId) : null;
          el.innerHTML = lahan
            ? `<div class="empty-state"><div class="empty-icon">🌾</div><div class="empty-text">Belum ada panen untuk ${escapeHtml(lahan.nama)}.<br>Tap "+ Catat" untuk mulai.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openPanenModal">+ Catat</button></div>`
            : `<div class="empty-state"><div class="empty-icon">🌾</div><div class="empty-text">Belum ada panen tercatat.<br>Tap "+ Catat" untuk mulai.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openPanenModal">+ Catat</button></div>`;
          return;
        }
        el.innerHTML = visible
          .map((p, i) => {
            const m = getMusimById(p.musimId);
            const l = m ? getLahanById(m.lahanId) : null;
            const sales = salesOf(p);
            const terjual = terjualOf(p);
            const sisa = sisaOf(p);
            const total = pendapatanOf(p);
            const adaPenjualan = sales.length > 0;
            const komoditas = m ? m.komoditas : "Panen";
            const namaLahan = l ? l.nama : "-";
            const totalPanen = Number(p.kuantitas) || 0;
            const persen =
              totalPanen > 0
                ? Math.min(100, (terjual / totalPanen) * 100)
                : 0;
            const habis = adaPenjualan && sisa <= 1e-9;
            const status = !adaPenjualan
              ? "Belum dijual"
              : habis
                ? "Habis"
                : "Sebagian";
            const statusClass = !adaPenjualan
              ? "chip-muted"
              : habis
                ? "chip-success"
                : "chip-warning";
            const saleLines = adaPenjualan
              ? sales
                  .slice(0, 2)
                  .map((s) => {
                    const qty = Number(s.kuantitasJual) || 0;
                    return `<div class="sale-line">${s.pembeli ? escapeHtml(s.pembeli) + " · " : ""}${formatTanggal(s.tglJual)} · ${qty.toLocaleString("id-ID")} ${escapeHtml(s.satuan || p.satuan)} × ${formatRupiah(s.hargaSatuan)}</div>`;
                  })
                  .join("") +
                (sales.length > 2
                  ? `<div class="sale-line sale-more">+${sales.length - 2} pembeli lain</div>`
                  : "")
              : `<div class="sale-line">Belum ada pembeli</div>`;
            return `
      <div class="list-item ${groupedClass(i, visible.length)}" data-sel-id="${p.id}">
        <div class="list-item-top">
          <div class="list-item-main">
            <div class="list-item-title">${escapeHtml(komoditas)} <span class="chip ${statusClass}">${status}</span></div>
            <div class="list-item-sub">Panen ${formatTanggal(p.tglPanen)} · ${escapeHtml(namaLahan)}</div>
          </div>
          <div class="list-item-side">
            <div class="list-item-amount income" style="color:var(--success)">${formatRupiah(total)}</div>
          </div>
        </div>
        <div class="harvest-progress${habis ? " done" : ""}" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${Math.round(persen)}"><span style="width:${persen}%"></span></div>
        <div class="list-item-sub" style="margin-top:4px;">Terjual <strong>${terjual.toLocaleString("id-ID")}</strong> dari <strong>${totalPanen.toLocaleString("id-ID")}</strong> ${escapeHtml(p.satuan)}${sisa > 0 && adaPenjualan ? ` · sisa <strong>${sisa.toLocaleString("id-ID")}</strong> ${escapeHtml(p.satuan)}` : ""}</div>
        ${saleLines}
      </div>`;
          })
          .join("") +
          (filtered.length > visible.length
            ? `<button class="btn btn-outline" style="width:100%;margin-top:8px;" data-action="show-more" data-page="panen">Tampilkan lebih banyak (${filtered.length - visible.length})</button>`
            : "");
        bindCards("panen", "editPanen", filtered);
      }

      // ============ RENDER: SAPROTAN ============
      function renderSaprotan() {
        const semua = sortSaprotanByUpdated(getSaprotanList());
        const query = state.search.saprotan;
        let filtered = query
          ? semua.filter((s) =>
              [s.nama, s.kategori, s.satuan].join(" ").toLowerCase().includes(query),
            )
          : semua.slice();
        const f = state.saprotanFilter;
        if (f.kategori) filtered = filtered.filter((s) => s.kategori === f.kategori);
        if (f.stok === "habis") {
          filtered = filtered.filter((s) => stokEfektifSaprotan(s) <= 0);
        } else if (f.stok === "menipis") {
          filtered = filtered.filter((s) => {
            const st = stokEfektifSaprotan(s);
            return st > 0 && Number(s.stokMin) > 0 && st <= Number(s.stokMin);
          });
        }
        const filterAktif = !!(f.kategori || f.stok);
        const filterBtn = document.getElementById("saprotanFilterBtn");
        if (filterBtn) {
          filterBtn.classList.toggle("btn-primary", filterAktif);
          filterBtn.classList.toggle("btn-outline", !filterAktif);
          filterBtn.classList.toggle("has-filter", filterAktif);
          filterBtn.setAttribute("aria-label", filterAktif ? "Filter aktif" : "Filter");
        }
        const visible = filtered.slice(0, state.listLimit.saprotan);
        const el = document.getElementById("saprotanList");
        if (!el) return;
        if (filtered.length === 0) {
          const dicari = query || filterAktif;
          el.innerHTML = dicari
            ? `<div class="empty-state"><div class="empty-icon">🔍</div><div class="empty-text">Saprotan tidak ditemukan.<br>Coba ubah pencarian atau filter.</div></div>`
            : `<div class="empty-state"><div class="empty-icon">📦</div><div class="empty-text">Belum ada saprotan.<br>Tap "+ Item" untuk menambah pupuk, pestisida, atau benih.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openSaprotanModal">+ Item</button></div>`;
          bindCards("saprotan", "editSaprotan", filtered);
          return;
        }
        el.innerHTML =
          visible
            .map((row, i) => {
              const stok = stokEfektifSaprotan(row);
              const minimum = Number(row.stokMin) || 0;
              const low = stok <= 0 || (minimum > 0 && stok <= minimum);
              const kapasitas = saprotanKapasitasOf(row);
              const persen =
                kapasitas > 0 ? Math.max(0, Math.min(100, (stok / kapasitas) * 100)) : 0;
              return `
      <div class="list-item ${groupedClass(i, visible.length)}" data-sel-id="${row.id}">
        <div class="list-item-top">
          <div class="list-item-main">
            <div class="list-item-title">${escapeHtml(row.nama)} <span class="chip">${escapeHtml(row.kategori || "Lainnya")}</span></div>
            <div class="list-item-sub${low ? " low-stock" : ""}">Stok <strong>${formatAngka(stok)}</strong> ${escapeHtml(row.satuan)}${minimum > 0 ? ` · min <strong>${formatAngka(minimum)}</strong>` : ""} · ${formatTanggal((row.updatedAt || row.createdAt || "").substring(0, 10))}</div>
          </div>
          <div class="list-item-side">
            ${Number(row.harga) > 0 ? `<div class="list-item-amount">${formatRupiah(row.harga)}</div><div class="list-item-unit">/${escapeHtml(row.satuan)}</div>` : ""}
          </div>
        </div>
        <div class="saprotan-bar${low ? " low" : ""}"><span style="width:${persen}%"></span></div>
        <div class="list-item-sub" style="margin-top:4px;">Sisa <strong>${formatAngka(stok)}</strong> dari kapasitas <strong>${formatAngka(kapasitas)}</strong> ${escapeHtml(row.satuan)}</div>
      </div>`;
            })
            .join("") +
          (filtered.length > visible.length
            ? `<button class="btn btn-outline" style="width:100%;margin-top:8px;" data-action="show-more" data-page="saprotan">Tampilkan lebih banyak (${filtered.length - visible.length})</button>`
            : "");
        bindCards("saprotan", "editSaprotan", filtered);
      }

      // ============ RENDER: LAPORAN ============
      function renderLaporan() {
        const allMusim = state.data.musimTanam.filter((m) =>
          getLahanList().some((l) => l.id === m.lahanId),
        );
        const el = document.getElementById("laporanPrintArea");
        if (allMusim.length === 0) {
          el.innerHTML = `<div class="empty-state"><div class="empty-icon">📊</div><div class="empty-text">Belum ada musim tanam untuk dilaporkan.</div><button class="btn btn-primary btn-sm" data-action="navigate" data-page="lahan">Kelola Lahan</button></div>`;
          return;
        }
        const selectedId =
          Number(kvGet("taniku_report_musim")) || el._selectedMusimId || allMusim[0].id;
        const musim = allMusim.find((m) => m.id === selectedId) || allMusim[0];
        const lahan = getLahanById(musim.lahanId);
        const { biaya, pendapatan, laba } = hitungLabaRugi(musim.id);
        const aktivitas = getAktivitasForMusim(musim.id);
        const panen = getPanenForMusim(musim.id);

        const barisPenjualan = [];
        panen.forEach((p) => {
          const sales = salesOf(p);
          if (sales.length === 0) {
            barisPenjualan.push(
              `<div class="laporan-row"><span class="label" style="color:var(--text-muted);">Belum dijual · ${p.kuantitas.toLocaleString("id-ID")} ${escapeHtml(p.satuan)}</span><span class="value">Rp 0</span></div>`,
            );
            return;
          }
          sales.forEach((s) => {
            const qty = Number(s.kuantitasJual) || 0;
            const nilai = qty * (Number(s.hargaSatuan) || 0);
            barisPenjualan.push(
              `<div class="laporan-row"><span class="label">${escapeHtml(s.pembeli || "Pembeli")} (${qty.toLocaleString("id-ID")} ${escapeHtml(s.satuan || p.satuan)})</span><span class="value">${formatRupiah(nilai)}</span></div>`,
            );
          });
        });

        const biayaByKat = {};
        aktivitas.forEach((a) => {
          const total = (Number(a.nominal) || 0) + nilaiStokAktivitas(a);
          biayaByKat[a.kategori] = (biayaByKat[a.kategori] || 0) + total;
        });

        const analitik = hitungAnalitikPanen(panen, biaya, pendapatan, laba);

        el._selectedMusimId = musim.id;
        kvSet("taniku_report_musim", String(musim.id));

        el.innerHTML = `
    <div class="card">
      <div class="form-group no-print">
        <label class="form-label">Pilih Musim Tanam</label>
        <select class="form-select" data-change="laporan-musim">
          ${allMusim
            .map((m) => {
              const l = getLahanById(m.lahanId);
              return `<option value="${m.id}" ${m.id === musim.id ? "selected" : ""}>${escapeHtml(m.komoditas)} · ${l ? escapeHtml(l.nama) : "-"} (${m.status === "aktif" ? "Aktif" : "Selesai"})</option>`;
            })
            .join("")}
        </select>
      </div>

      <div style="text-align:center; padding:12px 0; border-bottom:2px solid var(--text); margin-bottom:14px;">
        <div class="laporan-heading" style="font-size:18px; font-weight:700;">LAPORAN LABA-RUGI</div>
        <div style="font-size:14px; font-weight:600; margin-top:4px;">${escapeHtml(musim.komoditas)} · ${lahan ? escapeHtml(lahan.nama) : "-"}</div>
        <div style="font-size:12px; color:var(--text-muted); margin-top:2px;">
          Musim ${escapeHtml(String(musim.tglMulai).substring(0, 4))} · ${formatTanggal(musim.tglMulai)} s.d. ${musim.tglSelesai ? formatTanggal(musim.tglSelesai) : "sekarang"}
        </div>
      </div>

      <div class="laporan-section">
        <div style="font-weight:700; font-size:13px; text-transform:uppercase; color:var(--primary); margin-bottom:8px;">Pendapatan</div>
        ${
          barisPenjualan.length
            ? barisPenjualan.join("")
            : `<div class="laporan-row"><span class="label" style="color:var(--text-muted);">Belum ada penjualan</span><span class="value">Rp 0</span></div>`
        }
        <div class="laporan-row total"><span class="label">Total Pendapatan</span><span class="value" style="color:var(--success);">${formatRupiah(pendapatan)}</span></div>
      </div>

      <div class="laporan-section">
        <div style="font-weight:700; font-size:13px; text-transform:uppercase; color:var(--primary); margin-bottom:8px;">Biaya Produksi</div>
        ${
          Object.keys(biayaByKat).length === 0
            ? `<div class="laporan-row"><span class="label" style="color:var(--text-muted);">Belum ada biaya</span><span class="value">Rp 0</span></div>`
            : Object.entries(biayaByKat)
                .map(
                  ([kat, val]) =>
                    `<div class="laporan-row"><span class="label">${escapeHtml(kat)}</span><span class="value">${formatRupiah(val)}</span></div>`,
                )
                .join("")
        }
        <div class="laporan-row total"><span class="label">Total Biaya</span><span class="value" style="color:var(--danger);">${formatRupiah(biaya)}</span></div>
      </div>

      <div class="laba-box ${laba < 0 ? "rugi" : ""}">
        <div class="laba-label">${laba >= 0 ? "Laba Bersih" : "Rugi"}</div>
        <div class="laba-value">${formatRupiah(laba)}</div>
      </div>

      ${
        analitik.hasData
          ? `<div class="analytics-section">
        <div class="analytics-title">Analitik Panen &amp; Harga</div>
        <div class="analytics-grid">
          <div class="analytics-tile">
            <span>Biaya / ${escapeHtml(analitik.satuan)}</span>
            <b>${analitik.hpp != null ? formatRupiah(analitik.hpp) : "-"}</b>
          </div>
          <div class="analytics-tile">
            <span>Rata-rata jual / ${escapeHtml(analitik.satuan)}</span>
            <b>${analitik.avgHarga != null ? formatRupiah(analitik.avgHarga) : "-"}</b>
          </div>
          <div class="analytics-tile">
            <span>Rentang harga</span>
            <b>${analitik.minHarga != null ? `${formatRupiah(analitik.minHarga)} – ${formatRupiah(analitik.maxHarga)}` : "-"}</b>
          </div>
          <div class="analytics-tile">
            <span>Margin laba</span>
            <b style="color:${analitik.marginPct != null && analitik.marginPct < 0 ? "var(--danger)" : "var(--primary)"}">${analitik.marginPct != null ? `${analitik.marginPct}%` : "-"}</b>
          </div>
        </div>
        ${
          analitik.points.length >= 2
            ? `<div class="card chart-card no-print" style="margin-top:10px;">
          <div class="card-title">Tren Harga Jual / ${escapeHtml(analitik.satuan)}</div>
          <div class="chart-wrap"><canvas id="hargaChart"></canvas></div>
        </div>`
            : ""
        }
      </div>`
          : ""
      }

      <div class="chart-grid no-print">
        <div class="card chart-card">
          <div class="card-title">Grafik Biaya per Kategori</div>
          <div class="chart-wrap"><canvas id="biayaChart"></canvas></div>
        </div>
        <div class="card chart-card">
          <div class="card-title">Perbandingan Pendapatan vs Biaya</div>
          <div class="chart-wrap"><canvas id="pendapatanChart"></canvas></div>
        </div>
      </div>

      <div style="text-align:center; font-size:11px; color:var(--text-muted); margin-top:16px; padding-top:12px; border-top:1px dashed var(--border);">
        Dicetak: ${new Date().toLocaleString("id-ID")}
      </div>
    </div>`;
        renderLaporanCharts(biayaByKat, pendapatan, biaya, analitik.points);
      }

      function hitungAnalitikPanen(panenList, biaya, pendapatan, laba) {
        const list = Array.isArray(panenList) ? panenList : [];
        const totalPanen = list.reduce((s, p) => s + (Number(p.kuantitas) || 0), 0);
        const satuan = list.length && list[0].satuan ? String(list[0].satuan) : "kg";
        let sumQty = 0;
        let sumVal = 0;
        let minHarga = null;
        let maxHarga = null;
        const points = [];
        list.forEach((p) => {
          salesOf(p).forEach((s) => {
            const qty = Number(s.kuantitasJual) || 0;
            const harga = Number(s.hargaSatuan) || 0;
            if (qty > 0 && harga > 0) {
              sumQty += qty;
              sumVal += qty * harga;
              if (minHarga == null || harga < minHarga) minHarga = harga;
              if (maxHarga == null || harga > maxHarga) maxHarga = harga;
              points.push({
                tanggal: s.tglJual || p.tglPanen || "",
                harga,
                label: s.pembeli || "Pembeli",
              });
            }
          });
        });
        points.sort((a, b) => String(a.tanggal).localeCompare(String(b.tanggal)));
        return {
          hasData: totalPanen > 0 || points.length > 0,
          satuan,
          totalPanen,
          hpp: totalPanen > 0 ? Math.round(biaya / totalPanen) : null,
          avgHarga: sumQty > 0 ? Math.round(sumVal / sumQty) : null,
          minHarga,
          maxHarga,
          marginPct: pendapatan > 0 ? Math.round((laba / pendapatan) * 100) : null,
          points,
        };
      }

      let chartLoadCallbacks = [];
      function ensureChart(callback) {
        if (typeof Chart !== "undefined") {
          callback();
          return;
        }
        chartLoadCallbacks.push(callback);
        if (browserWindow.__tanikuChartLoading) return;
        browserWindow.__tanikuChartLoading = true;
        const script = document.createElement("script");
        script.src = "chart.umd.min.js";
        script.onload = () => {
          browserWindow.__tanikuChartLoading = false;
          const queue = chartLoadCallbacks;
          chartLoadCallbacks = [];
          queue.forEach((fn) => fn());
        };
        script.onerror = () => {
          browserWindow.__tanikuChartLoading = false;
          chartLoadCallbacks = [];
        };
        document.head.appendChild(script);
      }

      function renderLaporanCharts(biayaByKat, pendapatan, biaya, pricePoints) {
        ensureChart(() => {
          if (typeof Chart === "undefined") return;
          const labels = Object.keys(biayaByKat);
          const data = Object.values(biayaByKat);
          const dark = document.documentElement.getAttribute("data-theme") === "dark";
          const textColor = dark ? "#a8b8ad" : "#5a665c";
          const strongColor = dark ? "#e4ede5" : "#17211a";
          const gridColor = dark ? "rgba(255,255,255,.08)" : "rgba(0,0,0,.06)";
          if (dark) Chart.defaults.color = "#a8b8ad";
          // 1 warna = 1 shade (tidak banyak shade mirip). Distinct + variatif.
          const colors = dark
            ? ["#66bb6a", "#ffa726", "#ef5350", "#42a5f5", "#ba68c8", "#26c6da", "#ffee58", "#8d6e63", "#ec407a", "#5c6bc0", "#26a69a", "#9ccc65", "#78909c", "#ff7043", "#ab47bc", "#29b6f6"]
            : ["#2e7d32", "#f57c00", "#d32f2f", "#1976d2", "#8e24aa", "#0097a7", "#fbc02d", "#5d4037", "#c2185b", "#3949ab", "#00897b", "#558b2f", "#616161", "#e64a19", "#ad1457", "#0288d1"];

          const c1 = document.getElementById("biayaChart");
          if (c1) {
            if (c1._chart) c1._chart.destroy();
            const totalBiaya = data.reduce((sum, value) => sum + value, 0);
            c1._chart = new Chart(c1, {
              type: "doughnut",
              data: {
                labels,
                datasets: [
                  {
                    data,
                    backgroundColor: labels.map((_, i) => colors[i % colors.length]),
                    borderColor: dark ? "#1e2723" : "#ffffff",
                    borderWidth: 2,
                    hoverOffset: 6,
                  },
                ],
              },
              options: {
                cutout: "68%",
                layout: { padding: 4 },
                animation: false,
                maintainAspectRatio: false,
                responsive: true,
                plugins: {
                  legend: {
                    position: "bottom",
                    labels: {
                      usePointStyle: true,
                      pointStyle: "circle",
                      boxWidth: 7,
                      boxHeight: 7,
                      padding: 12,
                      color: textColor,
                    },
                  },
                  tooltip: {
                    callbacks: {
                      label: (ctx) =>
                        " " + ctx.label + ": " + formatRupiah(ctx.parsed) +
                        (totalBiaya > 0 ? " (" + Math.round((ctx.parsed / totalBiaya) * 100) + "%)" : ""),
                    },
                  },
                },
              },
              plugins: [
                {
                  id: "centerTotal",
                  afterDraw(chart) {
                    const area = chart.chartArea;
                    if (!area) return;
                    const ctx = chart.ctx;
                    const x = (area.left + area.right) / 2;
                    const y = (area.top + area.bottom) / 2;
                    ctx.save();
                    ctx.textAlign = "center";
                    ctx.fillStyle = textColor;
                    ctx.font = "600 10px sans-serif";
                    ctx.fillText("TOTAL BIAYA", x, y - 9);
                    ctx.fillStyle = strongColor;
                    ctx.font = "800 15px sans-serif";
                    ctx.fillText(formatRupiah(totalBiaya), x, y + 9);
                    ctx.restore();
                  },
                },
              ],
            });
          }

          const c2 = document.getElementById("pendapatanChart");
          if (c2) {
            if (c2._chart) c2._chart.destroy();
            const maxValue = Math.max(pendapatan, biaya, 1);
            c2._chart = new Chart(c2, {
              type: "bar",
              data: {
                labels: ["Pendapatan", "Biaya"],
                datasets: [
                  {
                    data: [pendapatan, biaya],
                    backgroundColor: dark ? ["#66bb6a", "#ef5350"] : ["#2e7d32", "#c5372f"],
                    borderRadius: 8,
                    borderSkipped: false,
                    barPercentage: 0.55,
                    categoryPercentage: 0.7,
                  },
                ],
              },
              options: {
                layout: { padding: { top: 20 } },
                animation: false,
                maintainAspectRatio: false,
                responsive: true,
                plugins: {
                  legend: { display: false },
                  tooltip: {
                    callbacks: { label: (ctx) => " " + formatRupiah(ctx.parsed.y) },
                  },
                },
                scales: {
                  x: {
                    grid: { display: false },
                    border: { display: false },
                    ticks: { color: textColor, font: { weight: "600" } },
                  },
                  y: {
                    beginAtZero: true,
                    suggestedMax: maxValue * 1.15,
                    border: { display: false },
                    grid: { color: gridColor },
                    ticks: {
                      color: textColor,
                      callback: (value) => formatRupiah(value),
                    },
                  },
                },
              },
              plugins: [
                {
                  id: "barValues",
                  afterDatasetsDraw(chart) {
                    const ctx = chart.ctx;
                    chart.getDatasetMeta(0).data.forEach((bar, index) => {
                      ctx.save();
                      ctx.textAlign = "center";
                      ctx.fillStyle = strongColor;
                      ctx.font = "800 12px sans-serif";
                      ctx.fillText(formatRupiah(chart.data.datasets[0].data[index]), bar.x, bar.y - 8);
                      ctx.restore();
                    });
                  },
                },
              ],
            });
          }

          const c3 = document.getElementById("hargaChart");
          if (c3 && Array.isArray(pricePoints) && pricePoints.length >= 2) {
            if (c3._chart) c3._chart.destroy();
            const lineColor = dark ? "#66bb6a" : "#2e7d32";
            const fillColor = dark ? "rgba(102,187,106,0.16)" : "rgba(46,125,50,0.12)";
            c3._chart = new Chart(c3, {
              type: "line",
              data: {
                labels: pricePoints.map((pt) => (pt.tanggal ? formatTanggal(pt.tanggal) : pt.label)),
                datasets: [
                  {
                    label: "Harga Jual",
                    data: pricePoints.map((pt) => pt.harga),
                    borderColor: lineColor,
                    backgroundColor: fillColor,
                    fill: true,
                    tension: 0.3,
                    pointRadius: 4,
                    pointHoverRadius: 6,
                    pointBackgroundColor: lineColor,
                  },
                ],
              },
              options: {
                animation: false,
                maintainAspectRatio: false,
                responsive: true,
                plugins: {
                  legend: { display: false },
                  tooltip: {
                    callbacks: {
                      label: (ctx) => " " + formatRupiah(ctx.parsed.y),
                    },
                  },
                },
                scales: {
                  x: {
                    grid: { display: false },
                    border: { display: false },
                    ticks: { color: textColor, maxRotation: 30, autoSkip: true },
                  },
                  y: {
                    beginAtZero: false,
                    border: { display: false },
                    grid: { color: gridColor },
                    ticks: {
                      color: textColor,
                      callback: (value) => formatRupiah(value),
                    },
                  },
                },
              },
            });
          }
        });
      }

      // ============ MODAL SYSTEM ============
      let modalLastFocus = null;
      function openModal(title, contentHTML) {
        const overlay = document.getElementById("modalOverlay");
        const modal = document.getElementById("modalContent");
        modalLastFocus = document.activeElement;
        modal.innerHTML = `
    <div class="modal-handle"></div>
    <div class="modal-header">
      <div class="modal-title" id="modalTitle" style="flex:1">${title}</div>
      <button class="modal-close" data-action="call" data-fn="closeModal" aria-label="Tutup">×</button>
    </div>
    ${contentHTML}`;
        overlay.classList.remove("hidden");
        overlay.setAttribute("aria-hidden", "false");
        overlay.setAttribute("role", "dialog");
        overlay.setAttribute("aria-modal", "true");
        overlay.setAttribute("aria-labelledby", "modalTitle");
        document.body.style.overflow = "hidden";
        const appShell = document.getElementById("app");
        if (appShell) appShell.inert = true;
        const first = modal.querySelector(
          "input:not([type=hidden]), select, textarea, button, [href]",
        );
        if (first) {
          setTimeout(() => {
            try {
              first.focus();
            } catch (e) {}
          }, 0);
        }
      }
      function closeModal() {
        state.authBusy = false;
        const overlay = document.getElementById("modalOverlay");
        if (overlay) {
          overlay.classList.add("hidden");
          overlay.setAttribute("aria-hidden", "true");
        }
        document.body.style.overflow = "";
        const appShell = document.getElementById("app");
        if (appShell) appShell.inert = false;
        browserWindow.__confirmCallback = null;
        if (modalLastFocus && typeof modalLastFocus.focus === "function") {
          try {
            modalLastFocus.focus();
          } catch (e) {}
        }
        modalLastFocus = null;
      }
      function confirmAction(opts) {
        browserWindow.__confirmCallback = opts.onConfirm;
        openModal(
          escapeHtml(opts.title || "Konfirmasi"),
          `
    <div class="confirm-message">${escapeHtml(opts.message)}</div>
    <div class="confirm-actions">
      <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">${escapeHtml(opts.cancelText || "Batal")}</button>
      <button type="button" class="btn ${opts.danger === false ? "btn-primary" : "btn-danger"}" style="flex:1;" data-action="call" data-fn="jalankanKonfirmasi">${escapeHtml(opts.confirmText || "Ya, Lanjutkan")}</button>
    </div>`,
        );
      }
      function jalankanKonfirmasi() {
        const cb = browserWindow.__confirmCallback;
        browserWindow.__confirmCallback = null;
        closeModal();
        if (typeof cb === "function") cb();
      }

      if (typeof document !== "undefined") {
        document
          .getElementById("modalOverlay")
          .addEventListener("click", (e) => {
            if (e.target.id === "modalOverlay") closeModal();
          });
        document.addEventListener("keydown", (e) => {
          if (e.key === "Escape") closeModal();
          if (e.key !== "Tab") return;
          const overlay = document.getElementById("modalOverlay");
          if (!overlay || overlay.classList.contains("hidden")) return;
          const modal = document.getElementById("modalContent");
          const focusables = Array.prototype.slice
            .call(
              modal.querySelectorAll(
                'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])',
              ),
            )
            .filter((el) => el.offsetParent !== null);
          if (focusables.length === 0) return;
          const first = focusables[0];
          const last = focusables[focusables.length - 1];
          if (e.shiftKey && document.activeElement === first) {
            e.preventDefault();
            last.focus();
          } else if (!e.shiftKey && document.activeElement === last) {
            e.preventDefault();
            first.focus();
          }
        });
      }
      if (typeof browserWindow.addEventListener === "function") {
        const syncPageFromHistory = function (event) {
          const page =
            (event && event.state && event.state.page) || pageFromLocation();
          if (page !== state.currentPage) navigate(page, true, true);
        };
        browserWindow.addEventListener("popstate", syncPageFromHistory);
        browserWindow.addEventListener("hashchange", syncPageFromHistory);
      }

      // ============ MODAL: LAHAN ============
      function toggleHomeFab() {
        const actions = document.getElementById("homeFabActions");
        const fab = document.getElementById("homeFab");
        if (actions) actions.classList.toggle("hidden");
        if (fab) fab.classList.toggle("open");
      }

      function tambahTombolHapusHeader(editId, deleteFn) {
        if (!editId) return;
        const hdr = document.querySelector("#modalContent .modal-header");
        if (!hdr) return;
        const b = document.createElement("button");
        b.type = "button";
        b.className = "modal-close modal-delete";
        b.setAttribute("aria-label", "Hapus");
        b.innerHTML = '<span class="action-icon" style="--icon:url(\'img/icons/filled-delete.svg\')"></span>';
        const ic = b.querySelector(".action-icon");
        if (ic) ic.style.setProperty("background-color", "var(--danger)", "important");
        b.addEventListener("click", () => deleteFn(editId));
        hdr.insertBefore(b, hdr.querySelector(".modal-close"));
      }

      function openLahanModal(editId = null) {
        const l = editId ? getLahanById(editId) : null;
        openModal(
          l ? "Edit Lahan" : "Tambah Lahan",
          `
    <form data-form="save-lahan" data-id="${editId || "null"}">
      <div class="form-group">
        <label class="form-label">Nama Lahan *</label>
        <input class="form-input" name="nama" required maxlength="80" value="${l ? escapeHtml(l.nama) : ""}" placeholder="Contoh: Kebun Cabai Wonorejo">
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Luas (m²) *</label>
          <input class="form-input" name="luas" type="number" inputmode="numeric" min="1" step="1" required value="${l ? l.luas : ""}" placeholder="1000">
        </div>
        <div class="form-group">
          <label class="form-label">Lokasi *</label>
          <input class="form-input" name="lokasi" required maxlength="120" value="${l ? escapeHtml(l.lokasi) : ""}" placeholder="Desa, Kec.">
        </div>
      </div>
      <div style="display:flex; gap:8px; margin-top:16px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">Batal</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Simpan</button>
      </div>
    </form>`,
        );
        tambahTombolHapusHeader(editId, deleteLahan);
      }
      function saveLahan(e, editId) {
        e.preventDefault();
        const fd = new FormData(e.target);
        const data = {
          nama: fd.get("nama").trim(),
          luas: parseFloat(fd.get("luas")),
          lokasi: fd.get("lokasi").trim(),
        };
        if (!data.nama || !Number.isFinite(data.luas) || data.luas <= 0 || !data.lokasi) {
          showToast("Lengkapi data dengan benar", "error");
          return;
        }
        const duplikat = state.data.lahan.some(
          (l) =>
            l.id !== editId &&
            String(l.nama).toLowerCase() === data.nama.toLowerCase(),
        );
        if (duplikat) {
          showToast("Nama lahan sudah ada", "error");
          return;
        }
        if (editId) {
          Object.assign(getLahanById(editId), data);
          showToast("Lahan diperbarui", "success");
        } else {
          state.data.lahan.push({ id: nextId("lahan"), ...data, createdAt: today() });
          showToast("Lahan ditambahkan", "success");
        }
        saveData();
        closeModal();
        renderLahan();
        renderHome();
      }
      function editLahan(id) {
        openLahanModal(id);
      }
      function deleteLahan(id) {
        const lahan = getLahanById(id);
        if (!lahan) return;
        const musimList = state.data.musimTanam.filter((m) => m.lahanId === id);
        const musimAktif = musimList.find((m) => m.status === "aktif");
        if (musimAktif) {
          showToast(
            "Tidak bisa hapus: tutup musim tanam aktif terlebih dahulu",
            "error",
          );
          return;
        }

        const musimIds = musimList.map((m) => m.id);
        const jmlAktivitas = state.data.aktivitas.filter((a) =>
          musimIds.includes(a.musimId),
        ).length;
        const jmlPanen = state.data.panen.filter((p) =>
          musimIds.includes(p.musimId),
        ).length;
        const ikutan = [];
        if (musimList.length) ikutan.push(musimList.length + " musim tanam");
        if (jmlAktivitas) ikutan.push(jmlAktivitas + " aktivitas");
        if (jmlPanen) ikutan.push(jmlPanen + " data panen");
        const pesan = ikutan.length
          ? 'Hapus lahan "' +
            lahan.nama +
            '" beserta ' +
            ikutan.join(", ") +
            "? Tindakan ini tidak bisa dibatalkan."
          : 'Hapus lahan "' +
            lahan.nama +
            '"? Tindakan ini tidak bisa dibatalkan.';

        confirmAction({
          title: "Hapus Lahan?",
          message: pesan,
          confirmText: "Hapus Lahan",
          onConfirm() {
            state.data.musimTanam = state.data.musimTanam.filter(
              (m) => m.lahanId !== id,
            );
            state.data.aktivitas = state.data.aktivitas.filter(
              (a) => !musimIds.includes(a.musimId),
            );
            state.data.panen = state.data.panen.filter(
              (p) => !musimIds.includes(p.musimId),
            );
            state.data.lahan = state.data.lahan.filter((l) => l.id !== id);
            resetSelectedMusim(musimIds);
            saveData();
            renderHome();
            renderLahan();
            renderAktivitas();
            renderPanen();
            renderLaporan();
            showToast("Lahan dihapus", "success");
          },
        });
      }

      // ============ MODAL: MUSIM ============
      function openMusimModal(lahanId) {
        const l = getLahanById(lahanId);
        if (!l) return;
        openModal(
          "Buat Musim Tanam",
          `
    <form data-form="save-musim" data-id="${lahanId}">
      <div class="form-group">
        <label class="form-label">Lahan</label>
        <input class="form-input" value="${escapeHtml(l.nama)}" disabled>
      </div>
      <div class="form-group">
        <label class="form-label">Komoditas *</label>
        <select class="form-input form-select" name="komoditas" required
                data-change="musim-komoditas-lainnya">
          <option value="" disabled selected>Pilih komoditas</option>
          <option value="Cabai">Cabai</option>
          <option value="Tomat">Tomat</option>
          <option value="Terong">Terong</option>
          <option value="Jagung">Jagung</option>
          <option value="Padi">Padi</option>
          <option value="Kangkung">Kangkung</option>
          <option value="Bawang Merah">Bawang Merah</option>
          <option value="Kedelai">Kedelai</option>
          <option value="Sawit">Sawit</option>
          <option value="Lainnya">Lainnya</option>
        </select>
        <div id="komoditasLainnyaWrap" class="hidden" style="margin-top:8px;">
          <input class="form-input" name="komoditasLainnya" placeholder="Tulis nama komoditas">
        </div>
      </div>
      <div class="form-group">
        <label class="form-label">Tanggal Mulai *</label>
        <input class="form-input" name="tglMulai" type="date" required value="${today()}" max="${today()}">
      </div>
      <div style="display:flex; gap:8px; margin-top:16px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">Batal</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Simpan</button>
      </div>
    </form>`,
        );
      }
      function saveMusim(e, lahanId) {
        e.preventDefault();
        const fd = new FormData(e.target);
        const pilihan = String(fd.get("komoditas") || "").trim();
        const komoditas = String(
          pilihan === "Lainnya" ? fd.get("komoditasLainnya") || "" : pilihan,
        ).trim();
        const tglMulai = fd.get("tglMulai");
        if (!komoditas || !tglMulai) {
          showToast("Lengkapi data", "error");
          return;
        }
        if (tglMulai > today()) {
          showToast("Tanggal mulai tidak boleh masa depan", "error");
          return;
        }
        const aktif = state.data.musimTanam.find(
          (m) => m.lahanId === lahanId && m.status === "aktif",
        );
        if (aktif) {
          showToast("Lahan sudah punya musim aktif", "error");
          return;
        }
        state.data.musimTanam.push({
          id: nextId("musimTanam"),
          lahanId,
          komoditas,
          tglMulai,
          tglSelesai: null,
          status: "aktif",
        });
        saveData();
        closeModal();
        renderLahan();
        renderHome();
        showToast("Musim tanam dibuat", "success");
      }
      function closeMusim(id) {
        if (!confirm("Tutup musim tanam ini? Data tetap tersimpan.")) return;
        const m = getMusimById(id);
        m.status = "selesai";
        m.tglSelesai = today();
        resetSelectedMusim([id]);
        saveData();
        renderLahan();
        renderHome();
        showToast("Musim ditutup", "success");
      }

      // ============ MODAL: AKTIVITAS ============
      function openAktivitasModal(editId = null) {
        const a = editId
          ? state.data.aktivitas.find((x) => x.id === editId)
          : null;
        if (editId && !a) {
          showToast("Aktivitas tidak ditemukan", "error");
          return;
        }
        let activeMusimList = state.data.musimTanam.filter(
          (m) =>
            getLahanList().some((l) => l.id === m.lahanId) &&
            m.status === "aktif",
        );
        if (a && !activeMusimList.some((m) => m.id === a.musimId)) {
          const mEdit = getMusimById(a.musimId);
          if (mEdit) activeMusimList = [mEdit, ...activeMusimList];
        }
        if (activeMusimList.length === 0) {
          showToast(
            getLahanList().length
              ? "Buat musim tanam dulu di menu Lahan"
              : "Tambahkan lahan dan musim tanam dulu di menu Lahan",
            "error",
          );
          return;
        }
        const jenisList = [
          "Pemupukan",
          "Penyiangan",
          "Penyemprotan",
          "Pengairan",
          "Penanaman",
          "Lainnya",
        ];
        const kategoriList = [
          "Benih",
          "Pupuk",
          "Pestisida",
          "Tenaga kerja",
          "Alat",
          "Transportasi",
          "Lainnya",
        ];
        const satuanList = ["kg", "batang", "biji", "liter", "hari", "kali", "unit", "ton"];
        const existingSatuan = a ? String(a.satuan || "") : "";
        const satuanLainValue =
          existingSatuan && !satuanList.includes(existingSatuan)
            ? existingSatuan
            : "";
        const selectedSatuan = satuanLainValue
          ? "Lainnya"
          : existingSatuan || satuanList[0];
        const jenisLainValue =
          a && a.jenis !== "Lainnya" && !jenisList.includes(a.jenis)
            ? a.jenis
            : "";
        const kategoriLainValue =
          a && a.kategori !== "Lainnya" && !kategoriList.includes(a.kategori)
            ? a.kategori
            : "";
        const selectedJenis = jenisLainValue
          ? "Lainnya"
          : a
            ? a.jenis
            : jenisList[0];
        const selectedKategori = kategoriLainValue
          ? "Lainnya"
          : a
            ? a.kategori
            : kategoriList[0];
        const jenisEfektifInit =
          selectedJenis === "Lainnya" ? jenisLainValue : selectedJenis;
        const saprotanRelevan = saprotanUntukJenis(jenisEfektifInit);
        openModal(
          a ? "Edit Aktivitas" : "Catat Aktivitas",
          `
    <form data-form="save-aktivitas" data-id="${editId || "null"}">
      <div class="form-group">
        <label class="form-label">Lahan & Musim *</label>
        <select class="form-select" name="musimId" required>
          ${activeMusimList
            .map((m) => {
              const l = getLahanById(m.lahanId);
              return `<option value="${m.id}" ${a && a.musimId === m.id ? "selected" : ""}>${escapeHtml(m.komoditas)} · ${l ? escapeHtml(l.nama) : "-"}</option>`;
            })
            .join("")}
        </select>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Jenis Aktivitas *</label>
          <select class="form-select" name="jenis" required data-change="call-change" data-fn="updateAktivitasLain">
            ${jenisList.map((j) => `<option ${j === selectedJenis ? "selected" : ""}>${escapeHtml(j)}</option>`).join("")}
          </select>
          <div class="form-group" id="jenisLainWrap" style="display:${selectedJenis === "Lainnya" ? "" : "none"};margin-top:8px;">
            <input class="form-input" name="jenisLain" maxlength="60" value="${escapeHtml(jenisLainValue)}" placeholder="Tulis jenis aktivitas">
          </div>
        </div>
        <div class="form-group">
          <label class="form-label">Tanggal *</label>
          <input class="form-input" name="tanggal" type="date" required value="${a ? a.tanggal : today()}" max="${today()}">
        </div>
      </div>
      <div class="form-group" id="saprotanWrap" style="display:${saprotanRelevan.length ? "" : "none"};">
        <label class="form-label">Saprotan (dari stok)</label>
        <select class="form-select" name="saprotanId" data-change="call-change" data-fn="updateAktivitasSaprotan">
          <option value="0">Tidak pakai stok</option>
          ${saprotanRelevan.map((s) => `<option value="${s.id}" ${a && Number(a.saprotanId) === s.id ? "selected" : ""}>${escapeHtml(s.nama)} — stok ${formatAngka(stokTersediaUntukItem(s, a))} ${escapeHtml(s.satuan)}</option>`).join("")}
        </select>
      </div>
      <div class="form-row">
        <div class="form-group" id="saranaGroup">
          <label class="form-label">Sarana</label>
          <input class="form-input" name="sarana" value="${a ? escapeHtml(a.sarana) : ""}" placeholder="Pupuk Urea">
        </div>
        <div class="form-group">
          <label class="form-label">Jumlah</label>
          <input class="form-input" name="jumlah" type="number" inputmode="decimal" min="0" step="0.1" data-input="call-input" data-fn="updateAktivitasSaprotan" value="${a && a.jumlah ? a.jumlah : ""}" placeholder="25">
        </div>
      </div>
      <div id="stokInfo" class="form-hint" style="display:none;margin-top:4px;"></div>
      <div class="form-row" id="satuanKategoriRow">
        <div class="form-group">
          <label class="form-label">Satuan</label>
          <select class="form-select" name="satuan" data-change="call-change" data-fn="updateAktivitasLain">
            ${[...satuanList, "Lainnya"].map((s) => `<option ${s === selectedSatuan ? "selected" : ""}>${escapeHtml(s)}</option>`).join("")}
          </select>
          <div class="form-group" id="satuanLainWrap" style="display:${selectedSatuan === "Lainnya" ? "" : "none"};margin-top:8px;">
            <input class="form-input" name="satuanLain" maxlength="30" value="${escapeHtml(satuanLainValue)}" placeholder="Tulis satuan">
          </div>
        </div>
        <div class="form-group" id="kategoriGroup">
          <label class="form-label">Kategori Biaya *</label>
          <select class="form-select" name="kategori" required data-change="call-change" data-fn="updateAktivitasLain">
            ${kategoriList.map((k) => `<option ${k === selectedKategori ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
          </select>
          <div class="form-group" id="kategoriLainWrap" style="display:${selectedKategori === "Lainnya" ? "" : "none"};margin-top:8px;">
            <input class="form-input" name="kategoriLain" maxlength="60" value="${escapeHtml(kategoriLainValue)}" placeholder="Tulis kategori biaya">
          </div>
        </div>
      </div>
      <div class="form-group">
        <label class="form-label" id="nominalLabel">Biaya (Rp)</label>
        <input class="form-input" name="nominal" type="number" inputmode="numeric" min="0" step="1" value="${a ? a.nominal : ""}" placeholder="150000">
      </div>
      <div class="form-group">
        <label class="form-label">Catatan</label>
        <textarea class="form-textarea" name="catatan" placeholder="Opsional">${a ? escapeHtml(a.catatan) : ""}</textarea>
      </div>
      <div style="display:flex; gap:8px; margin-top:16px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">Batal</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Simpan</button>
      </div>
    </form>`,
        );
        document.getElementById("modalContent").dataset.aktEdit = editId ? "1" : "";
        document.getElementById("modalContent").dataset.aktEditId = editId || "";
        updateAktivitasLain();
        tambahTombolHapusHeader(editId, deleteAktivitas);
      }

      function updateAktivitasLain() {
        const jenis = document.querySelector('#modalContent select[name="jenis"]');
        const jenisWrap = document.getElementById("jenisLainWrap");
        if (jenisWrap && jenis) {
          jenisWrap.style.display = jenis.value === "Lainnya" ? "" : "none";
        }
        const kategori = document.querySelector(
          '#modalContent select[name="kategori"]',
        );
        const kategoriWrap = document.getElementById("kategoriLainWrap");
        if (kategoriWrap && kategori) {
          kategoriWrap.style.display = kategori.value === "Lainnya" ? "" : "none";
        }
        const satuan = document.querySelector('#modalContent select[name="satuan"]');
        const satuanWrap = document.getElementById("satuanLainWrap");
        if (satuanWrap && satuan) {
          satuanWrap.style.display = satuan.value === "Lainnya" ? "" : "none";
        }
        updateAktivitasSaprotan(
          document.getElementById("modalContent")?.dataset.aktEdit === "1",
        );
      }

      function updateAktivitasSaprotan(isEdit) {
        const q = (n) => document.querySelector('#modalContent [name="' + n + '"]');
        const sapSel = q("saprotanId");
        const sapId = sapSel ? parseInt(sapSel.value || "0", 10) || 0 : 0;
        const saranaIn = q("sarana");
        const jumlahIn = q("jumlah");
        const satuanSel = q("satuan");
        const satuanLainIn = q("satuanLain");
        const kategoriSel = q("kategori");
        const nominalLabel = document.getElementById("nominalLabel");
        const stokInfo = document.getElementById("stokInfo");
        const saranaGroup = document.getElementById("saranaGroup");
        const rowSK = document.getElementById("satuanKategoriRow");
        const item = sapId ? getSaprotanList().find((x) => x.id === sapId) : null;
        const jenisSel = q("jenis");
        const jenisLainIn = q("jenisLain");
        const jenisEfektif =
          jenisSel && jenisSel.value === "Lainnya"
            ? String(jenisLainIn ? jenisLainIn.value : "").trim()
            : jenisSel
              ? jenisSel.value
              : "";
        const isTK =
          saranaIn &&
          (/tenaga kerja/i.test(saranaIn.value) ||
            saranaIn.value.trim().toLowerCase() === "tenaga");
        if (item) {
          if (saranaIn) saranaIn.value = item.nama;
          if (satuanSel) {
            const known = ["kg", "batang", "biji", "liter", "hari", "kali", "unit", "ton"];
            satuanSel.value = known.includes(item.satuan) ? item.satuan : "Lainnya";
            const sw = document.getElementById("satuanLainWrap");
            if (sw) sw.style.display = satuanSel.value === "Lainnya" ? "" : "none";
            if (satuanLainIn && satuanSel.value === "Lainnya") satuanLainIn.value = item.satuan;
          }
          if (kategoriSel) {
            const knownKat = ["Benih", "Pupuk", "Pestisida", "Tenaga kerja", "Alat", "Transportasi", "Lainnya"];
            kategoriSel.value = knownKat.includes(item.kategori) ? item.kategori : "Lainnya";
            const kw = document.getElementById("kategoriLainWrap");
            if (kw) kw.style.display = kategoriSel.value === "Lainnya" ? "" : "none";
            const kIn = q("kategoriLain");
            if (kIn && kategoriSel.value === "Lainnya") kIn.value = item.kategori;
          }
        }
        const sapOn = !!item;
        if (saranaGroup) saranaGroup.style.display = sapOn ? "none" : "";
        if (rowSK) rowSK.style.display = sapOn ? "none" : "";
        if (kategoriSel && !sapOn) {
          const mapped = ["Pemupukan", "Penyemprotan", "Penyiangan", "Penanaman", "Pengairan"].includes(jenisEfektif);
          if (!isEdit && (isTK || mapped)) {
            kategoriSel.disabled = true;
            kategoriSel.value = isTK ? "Tenaga kerja" : kategoriDefaultUntukJenis(jenisEfektif);
            const kw = document.getElementById("kategoriLainWrap");
            if (kw) kw.style.display = "none";
          } else {
            kategoriSel.disabled = false;
          }
        }
        if (nominalLabel) {
          nominalLabel.textContent = sapOn
            ? "Upah tenaga kerja (Rp) — opsional"
            : isTK
              ? "Upah tenaga kerja (Rp) — isi 0 bila tenaga sendiri"
              : "Biaya (Rp) — isi 0 bila tanpa biaya";
        }
        if (stokInfo) {
          if (item) {
            const editIdDataset =
              document.getElementById("modalContent")?.dataset.aktEditId;
            const existingRec = editIdDataset
              ? state.data.aktivitas.find((x) => x.id === Number(editIdDataset))
              : null;
            const avail = stokTersediaUntukItem(item, existingRec);
            const jum = jumlahIn ? parseFloat(jumlahIn.value) || 0 : 0;
            const lewat = jum > avail && jum > 0;
            stokInfo.textContent =
              "Stok tersedia: " + formatAngka(avail) + " " + item.satuan +
              (lewat ? " — jumlah melebihi stok!" : "");
            stokInfo.style.color = lewat ? "var(--danger)" : "var(--text-muted)";
            stokInfo.style.display = "";
          } else {
            stokInfo.style.display = "none";
          }
        }
      }

      function saveAktivitas(e, editId, fieldOverride = null) {
        if (e && e.preventDefault) e.preventDefault();
        const get = (key) =>
          fieldOverride ? fieldOverride[key] : new FormData(e.target).get(key);
        const fd = { get };
        let jenis = String(fd.get("jenis") || "").trim();
        let kategori = String(fd.get("kategori") || "").trim();
        if (jenis === "Lainnya") jenis = String(fd.get("jenisLain") || "").trim();
        if (kategori === "Lainnya") {
          kategori = String(fd.get("kategoriLain") || "").trim();
        }
        let satuan = String(fd.get("satuan") || "").trim();
        if (satuan === "Lainnya") {
          satuan = String(fd.get("satuanLain") || "").trim();
        }
        const sapId = parseInt(fd.get("saprotanId") || "0", 10) || 0;
        const sapItem = sapId ? getSaprotanList().find((x) => x.id === sapId) : null;
        const saranaText = String(fd.get("sarana") || "").trim();
        if (sapItem) {
          kategori = sapItem.kategori || kategori;
          satuan = sapItem.satuan || satuan;
        } else if (!editId) {
          const tk =
            /tenaga kerja/i.test(saranaText) ||
            saranaText.toLowerCase() === "tenaga";
          if (tk) kategori = "Tenaga kerja";
          else if (["Pemupukan", "Penyemprotan", "Penyiangan", "Penanaman", "Pengairan"].includes(jenis)) {
            kategori = kategoriDefaultUntukJenis(jenis);
          }
        }
        const data = {
          musimId: parseInt(fd.get("musimId")),
          tanggal: fd.get("tanggal"),
          jenis: jenis,
          sarana: sapItem ? sapItem.nama : String(fd.get("sarana") || "").trim(),
          jumlah: parseFloat(fd.get("jumlah")) || 0,
          satuan: satuan,
          kategori: kategori,
          nominal: parseFloat(fd.get("nominal")),
          catatan: String(fd.get("catatan") || "").trim(),
          saprotanId: sapItem ? sapId : 0,
          saprotanJumlah: sapItem ? parseFloat(fd.get("jumlah")) || 0 : 0,
        };
        if (!data.jenis || !data.kategori) {
          showToast("Isi jenis dan kategori aktivitas", "error");
          return;
        }
        if (data.jumlah > 0 && !data.satuan) {
          showToast("Isi satuan untuk jumlah tersebut", "error");
          return;
        }
        if (!Number.isFinite(data.nominal) || data.nominal < 0) {
          showToast("Biaya tidak boleh negatif", "error");
          return;
        }
        if (data.tanggal > today()) {
          showToast("Tanggal tidak boleh masa depan", "error");
          return;
        }
        if (editId) {
          const a = state.data.aktivitas.find((x) => x.id === editId);
          if (!a) {
            showToast("Aktivitas tidak ditemukan", "error");
            return;
          }
          Object.assign(a, data);
        } else {
          state.data.aktivitas.push({ id: nextId("aktivitas"), ...data });
        }
        const musim = getMusimById(data.musimId);
        const diLuarMusim =
          musim &&
          ((musim.tglMulai && data.tanggal < musim.tglMulai) ||
            (musim.tglSelesai && data.tanggal > musim.tglSelesai));
        saveData();
        closeModal();
        renderHome();
        renderAktivitas();
        renderLaporan();
        showToast(
          editId ? "Aktivitas diperbarui" : "Aktivitas tersimpan",
          "success",
        );
        if (diLuarMusim) {
          setTimeout(
            () => showToast("Perhatian: tanggal di luar rentang musim tanam", "error"),
            2600,
          );
        }
      }
      function editAktivitas(id) {
        openAktivitasModal(id);
      }
      function deleteAktivitas(id) {
        const a = state.data.aktivitas.find((x) => x.id === id);
        if (!a) return;
        const m = getMusimById(a.musimId);
        const l = m ? getLahanById(m.lahanId) : null;
        const pesan =
          'Hapus aktivitas "' +
          a.jenis +
          '"' +
          (l ? " di " + l.nama : "") +
          "? Tindakan ini tidak bisa dibatalkan.";
        confirmAction({
          title: "Hapus Aktivitas?",
          message: pesan,
          confirmText: "Hapus Aktivitas",
          onConfirm() {
            const backup = clone(a);
            state.data.aktivitas = state.data.aktivitas.filter(
              (x) => x.id !== id,
            );
            saveData();
            renderHome();
            renderAktivitas();
            renderLaporan();
            showToast("Aktivitas dihapus", "success", {
              label: "Urungkan",
              callback() {
                if (!state.data.aktivitas.some((x) => x.id === backup.id)) {
                  state.data.aktivitas.push(backup);
                }
                saveData();
                renderHome();
                renderAktivitas();
                renderLaporan();
                showToast("Aktivitas dipulihkan", "success");
              },
            });
          },
        });
      }

      // ============ MODAL: SAPROTAN ============
      const SAPROTAN_KATEGORI = ["Pupuk", "Pestisida", "Benih", "Alat", "Lainnya"];
      const SAPROTAN_SATUAN = ["kg", "batang", "biji", "liter", "karung", "roll", "unit", "ton", "gram"];
      // Waktu lengkap agar urutan "terakhir diubah" tidak seri dalam satu hari.
      const nowStamp = () => new Date().toISOString();
      function openSaprotanFilter() {
        const f = state.saprotanFilter;
        const kategoriSet = [
          ...new Set([
            ...SAPROTAN_KATEGORI.slice(0, 4),
            ...getSaprotanList().map((s) => s.kategori).filter(Boolean),
          ]),
        ];
        openModal(
          "Filter Saprotan",
          `
    <form data-form="close-only">
      <div class="form-group">
        <label class="form-label">Kategori</label>
        <select class="form-select" name="kategori" data-change="set-saprotan-filter" data-arg="kategori">
          <option value="" ${f.kategori === "" ? "selected" : ""}>Semua</option>
          ${kategoriSet.map((k) => `<option value="${escapeHtml(k)}" ${f.kategori === k ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
        </select>
      </div>
      <div class="form-group">
        <label class="form-label">Stok</label>
        <select class="form-select" name="stok" data-change="set-saprotan-filter" data-arg="stok">
          <option value="" ${f.stok === "" ? "selected" : ""}>Semua</option>
          <option value="menipis" ${f.stok === "menipis" ? "selected" : ""}>Menipis</option>
          <option value="habis" ${f.stok === "habis" ? "selected" : ""}>Habis</option>
        </select>
      </div>
      <div style="display:flex; gap:8px; margin-top:16px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="resetSaprotanFilter">Reset filter</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Tutup</button>
      </div>
    </form>`,
        );
      }
      function setSaprotanFilter(part, value) {
        state.saprotanFilter[part] = value || "";
        state.listLimit.saprotan = 50;
        renderSaprotan();
        openSaprotanFilter();
      }
      function resetSaprotanFilter() {
        state.saprotanFilter = { kategori: "", stok: "" };
        state.listLimit.saprotan = 50;
        renderSaprotan();
        openSaprotanFilter();
      }
      function updateSaprotanLain() {
        const k = document.querySelector('#modalContent select[name="kategori"]');
        const kw = document.getElementById("sapKategoriLainWrap");
        if (kw && k) kw.style.display = k.value === "Lainnya" ? "" : "none";
        const s = document.querySelector('#modalContent select[name="satuan"]');
        const sw = document.getElementById("sapSatuanLainWrap");
        if (sw && s) sw.style.display = s.value === "Lainnya" ? "" : "none";
      }
      function openSaprotanModal(editId = null) {
        const row = editId ? getSaprotanList().find((x) => x.id === editId) : null;
        if (editId && !row) {
          showToast("Saprotan tidak ditemukan", "error");
          return;
        }
        const existingKategori = row ? String(row.kategori || "") : "";
        const kategoriLainValue =
          existingKategori && !SAPROTAN_KATEGORI.includes(existingKategori)
            ? existingKategori
            : "";
        const selectedKategori = kategoriLainValue
          ? "Lainnya"
          : existingKategori || "Pupuk";
        const existingSatuan = row ? String(row.satuan || "") : "";
        const satuanLainValue =
          existingSatuan && !SAPROTAN_SATUAN.includes(existingSatuan)
            ? existingSatuan
            : "";
        const selectedSatuan = satuanLainValue ? "Lainnya" : existingSatuan || "kg";
        const stokSection =
          !row && getSaprotanList().length > 0
            ? `<div class="form-section-title">Tambah stok item lama</div>
      <div class="form-group">
        <label class="form-label">Item</label>
        <select class="form-select" id="stokItemId">
          <option value="">— pilih item —</option>
          ${getSaprotanList().map((s) => `<option value="${s.id}">${escapeHtml(s.nama)} · ${formatAngka(stokEfektifSaprotan(s))} ${escapeHtml(s.satuan)}</option>`).join("")}
        </select>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Jumlah masuk</label>
          <input class="form-input" id="stokMasukQty" type="number" inputmode="decimal" min="0.1" step="0.1" placeholder="0">
        </div>
        <div class="form-group">
          <label class="form-label">Harga beli</label>
          <input class="form-input" id="stokMasukHarga" type="number" inputmode="numeric" min="0" step="1" placeholder="Opsional">
        </div>
      </div>
      <button type="button" class="btn btn-outline" style="width:100%;" data-action="call" data-fn="tambahStokItemLama">Tambah stok</button>
      <div class="form-section-title" style="margin-top:16px;">Atau buat item baru</div>`
            : "";
        openModal(
          row ? "Edit Saprotan" : "Tambah Saprotan",
          `
    <form data-form="save-saprotan" data-id="${editId || "null"}">
      ${stokSection}      <div class="form-group">
        <label class="form-label">Nama *</label>
        <input class="form-input" name="nama" required maxlength="80" value="${row ? escapeHtml(row.nama) : ""}" placeholder="Contoh: Pupuk Urea">
      </div>
      <div class="form-group">
        <label class="form-label">Kategori</label>
        <select class="form-select" name="kategori" data-change="call-change" data-fn="updateSaprotanLain">
          ${SAPROTAN_KATEGORI.map((k) => `<option ${k === selectedKategori ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
        </select>
        <div class="form-group" id="sapKategoriLainWrap" style="display:${selectedKategori === "Lainnya" ? "" : "none"};margin-top:8px;">
          <input class="form-input" name="kategoriLain" maxlength="60" value="${escapeHtml(kategoriLainValue)}" placeholder="Contoh: Bahan bakar">
        </div>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Satuan *</label>
          <select class="form-select" name="satuan" data-change="call-change" data-fn="updateSaprotanLain">
            ${[...SAPROTAN_SATUAN, "Lainnya"].map((s) => `<option ${s === selectedSatuan ? "selected" : ""}>${escapeHtml(s)}</option>`).join("")}
          </select>
          <div class="form-group" id="sapSatuanLainWrap" style="display:${selectedSatuan === "Lainnya" ? "" : "none"};margin-top:8px;">
            <input class="form-input" name="satuanLain" maxlength="30" value="${escapeHtml(satuanLainValue)}" placeholder="Contoh: sak">
          </div>
        </div>
        <div class="form-group">
          <label class="form-label">Harga</label>
          <input class="form-input" name="harga" type="number" inputmode="numeric" min="0" step="1" value="${row ? row.harga : ""}" placeholder="2500">
        </div>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Stok</label>
          <input class="form-input" name="stok" type="number" inputmode="decimal" min="0" step="0.1" value="${row ? stokEfektifSaprotan(row) : ""}">
        </div>
        <div class="form-group">
          <label class="form-label">Stok minimum</label>
          <input class="form-input" name="stokMin" type="number" inputmode="decimal" min="0" step="0.1" value="${row ? row.stokMin : ""}">
        </div>
      </div>
      <div style="display:flex; gap:8px; margin-top:16px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">Batal</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Simpan</button>
      </div>
    </form>`,
        );
        tambahTombolHapusHeader(editId, deleteSaprotan);
        updateSaprotanLain();
      }
      function catatPergerakanStok(row, delta, harga) {
        if (!delta) return;
        if (!Array.isArray(state.data.riwayatStok)) state.data.riwayatStok = [];
        state.data.riwayatStok.push({
          id: nextId("riwayatStok"),
          saprotanId: row.id,
          nama: row.nama,
          kategori: row.kategori,
          tanggal: today(),
          jenis: delta > 0 ? "masuk" : "koreksi",
          jumlah: delta,
          satuan: row.satuan,
          hargaSatuan: harga,
          totalHarga: delta * harga,
        });
      }
      function saveSaprotan(e, editId) {
        e.preventDefault();
        const fd = new FormData(e.target);
        const nama = String(fd.get("nama") || "").trim();
        let kategori = String(fd.get("kategori") || "").trim();
        if (kategori === "Lainnya") {
          kategori = String(fd.get("kategoriLain") || "").trim() || "Lainnya";
        }
        let satuan = String(fd.get("satuan") || "").trim();
        if (satuan === "Lainnya") {
          satuan = String(fd.get("satuanLain") || "").trim();
        }
        const stok = parseFloat(fd.get("stok")) || 0;
        const stokMin = parseFloat(fd.get("stokMin")) || 0;
        const harga = parseFloat(fd.get("harga")) || 0;
        if (
          !nama ||
          !satuan ||
          !Number.isFinite(stok) ||
          stok < 0 ||
          !Number.isFinite(stokMin) ||
          stokMin < 0 ||
          !Number.isFinite(harga) ||
          harga < 0
        ) {
          showToast("Lengkapi data dengan benar", "error");
          return;
        }
        if (
          getSaprotanList().some(
            (x) =>
              x.id !== (editId || 0) &&
              String(x.nama || "").toLowerCase() === nama.toLowerCase(),
          )
        ) {
          showToast("Nama saprotan sudah ada", "error");
          return;
        }
        if (editId) {
          const row = getSaprotanList().find((x) => x.id === editId);
          if (!row) {
            showToast("Saprotan tidak ditemukan", "error");
            return;
          }
          const efektifSebelumnya = stokEfektifSaprotan(row);
          const dasarLama =
            row.stokDasar != null ? Number(row.stokDasar) || 0 : Number(row.stok) || 0;
          const dasar = stok + saprotanUsageOf(editId);
          row.nama = nama;
          row.kategori = kategori;
          row.satuan = satuan;
          row.stok = dasar;
          row.stokDasar = dasar;
          row.stokKapasitas =
            stok !== efektifSebelumnya
              ? stok
              : row.stokKapasitas != null
                ? Number(row.stokKapasitas) || 0
                : dasarLama;
          row.stokMin = stokMin;
          row.harga = harga;
          row.updatedAt = nowStamp();
          catatPergerakanStok(row, stok - efektifSebelumnya, harga);
        } else {
          const baru = {
            id: nextId("saprotan"),
            nama,
            kategori,
            satuan,
            stok,
            stokDasar: stok,
            stokKapasitas: stok,
            stokMin,
            harga,
            createdAt: nowStamp(),
            updatedAt: nowStamp(),
          };
          state.data.saprotan.push(baru);
          if (stok > 0) catatPergerakanStok(baru, stok, harga);
        }
        saveData();
        closeModal();
        renderSaprotan();
        renderHome();
        showToast(editId ? "Saprotan diperbarui" : "Saprotan tersimpan", "success");
      }
      function tambahStokItemLama() {
        const id = Number(document.getElementById("stokItemId")?.value || 0);
        const qty = parseFloat(document.getElementById("stokMasukQty")?.value) || 0;
        const harga = parseFloat(document.getElementById("stokMasukHarga")?.value) || 0;
        const row = getSaprotanList().find((x) => x.id === id);
        if (!row) {
          showToast("Pilih item dulu", "error");
          return;
        }
        if (!(qty > 0)) {
          showToast("Jumlah masuk harus > 0", "error");
          return;
        }
        const dasar =
          row.stokDasar != null ? Number(row.stokDasar) || 0 : Number(row.stok) || 0;
        row.stokDasar = dasar + qty;
        row.stok = row.stokDasar;
        row.stokKapasitas = row.stokDasar - saprotanUsageOf(row.id);
        if (harga > 0) row.harga = harga;
        row.updatedAt = nowStamp();
        catatPergerakanStok(row, qty, harga > 0 ? harga : Number(row.harga) || 0);
        saveData();
        closeModal();
        renderSaprotan();
        renderHome();
        showToast("Stok ditambahkan", "success");
      }
      function editSaprotan(id) {
        openSaprotanModal(id);
      }
      function deleteSaprotan(id) {
        const row = getSaprotanList().find((x) => x.id === id);
        if (!row) return;
        const tertaut = state.data.aktivitas.filter(
          (a) => Number(a.saprotanId) === id,
        ).length;
        confirmAction({
          title: "Hapus Saprotan?",
          message:
            'Hapus "' +
            row.nama +
            '" dari daftar stok?' +
            (tertaut > 0
              ? "\n\n" + tertaut + " aktivitas tercatat memakai saprotan ini; riwayat aktivitasnya tetap ada."
              : ""),
          confirmText: "Hapus",
          onConfirm() {
            state.data.saprotan = state.data.saprotan.filter((x) => x.id !== id);
            state.data.riwayatStok = (state.data.riwayatStok || []).filter(
              (r) => Number(r.saprotanId) !== id,
            );
            saveData();
            renderSaprotan();
            renderHome();
            renderAktivitas();
            renderLaporan();
            showToast("Saprotan dihapus", "success");
          },
        });
      }

      // ============ MODAL: PANEN ============
      // Satuan yang dikenal; satuan lain tetap didukung.
      const SATUAN_PANEN = ["kg", "ton", "kuintal", "ikat"];
      function openPanenModal(editId = null) {
        const p = editId ? state.data.panen.find((x) => x.id === editId) : null;
        if (editId && !p) {
          showToast("Data panen tidak ditemukan", "error");
          return;
        }
        let activeMusimList = state.data.musimTanam.filter(
          (m) =>
            getLahanList().some((l) => l.id === m.lahanId) &&
            m.status === "aktif",
        );
        if (p && !activeMusimList.some((m) => m.id === p.musimId)) {
          const mEdit = getMusimById(p.musimId);
          if (mEdit) activeMusimList = [mEdit, ...activeMusimList];
        }
        if (activeMusimList.length === 0) {
          showToast(
            getLahanList().length
              ? "Buat musim tanam dulu di menu Lahan"
              : "Tambahkan lahan dan musim tanam dulu di menu Lahan",
            "error",
          );
          return;
        }
        const satuanList = SATUAN_PANEN.slice();
        const selectedSatuan = p ? p.satuan : satuanList[0];
        if (p && !satuanList.includes(selectedSatuan))
          satuanList.push(selectedSatuan);
        const sales = p ? salesOf(p) : [];
        const hasSales = sales.length > 0;
        const perSatuanAwal = hasSales ? terjualPerSatuan(p) : {};
        const totalQtyLabel =
          Object.keys(perSatuanAwal).length > 0
            ? Object.entries(perSatuanAwal)
                .map(([u, v]) => v.toLocaleString("id-ID") + " " + u)
                .join(" + ")
            : "0 " + selectedSatuan;
        const totalRupiahAwal = hasSales ? pendapatanOf(p) : 0;
        const sisaAwal = p ? sisaOf(p) : 0;
        const saleRowsHtml = sales
          .map(
            (s) =>
              `<div class="jual-row" data-sale-id="${s.id != null ? s.id : ""}">${saleRowMarkup(s, selectedSatuan, p.tglPanen)}</div>`,
          )
          .join("");
        const summaryHtml = `
      <div class="jual-summary">
        <div class="jual-summary-row"><span>Total kuantitas</span><b id="jualTotalQty">${escapeHtml(totalQtyLabel)}</b></div>
        <div class="jual-summary-row"><span>Total penjualan</span><b id="jualTotalValue">${formatRupiah(totalRupiahAwal)}</b></div>
        <div class="jual-summary-row"><span>Sisa setelah dijual</span><b id="jualSisa">${sisaAwal.toLocaleString("id-ID")} ${escapeHtml(selectedSatuan)}</b></div>
        <div id="jualWarning" class="jual-warning hidden">Total kuantitas melebihi hasil panen.</div>
      </div>`;
        openModal(
          p ? "Edit Panen & Penjualan" : "Catat Panen & Penjualan",
          `
    <form data-form="save-panen" data-id="${editId || "null"}" id="panenForm">
      <div class="form-group">
        <label class="form-label">Lahan & Musim *</label>
        <select class="form-select" name="musimId" required>
          ${activeMusimList
            .map((m) => {
              const l = getLahanById(m.lahanId);
              return `<option value="${m.id}" ${p && p.musimId === m.id ? "selected" : ""}>${escapeHtml(m.komoditas)} · ${l ? escapeHtml(l.nama) : "-"}</option>`;
            })
            .join("")}
        </select>
      </div>
      <div class="form-section-title">Data Panen</div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Tanggal Panen *</label>
          <input class="form-input" name="tglPanen" type="date" required value="${p ? p.tglPanen : today()}" max="${today()}" data-change="call-change" data-fn="syncSaleDates">
        </div>
        <div class="form-group">
          <label class="form-label">Kuantitas *</label>
          <input class="form-input" name="kuantitas" type="number" inputmode="decimal" min="0.1" step="0.1" required value="${p ? p.kuantitas : ""}" placeholder="1000" id="panenQty" data-input="call-input" data-fn="updateJualSummary">
        </div>
      </div>
      <div class="form-group">
        <label class="form-label">Satuan *</label>
        <select class="form-select" name="satuan" required data-change="call-change" data-fn="syncSaleUnits" ${hasSales ? "disabled" : ""}>
          ${satuanList.map((s) => `<option ${s === selectedSatuan ? "selected" : ""}>${escapeHtml(s)}</option>`).join("")}
        </select>
        ${hasSales ? `<input type="hidden" name="satuan" value="${escapeHtml(selectedSatuan)}"><div class="card-sub" style="margin-top:4px;">Satuan tidak bisa diubah karena sudah ada penjualan.</div>` : ""}
      </div>
      <div class="form-section-title">Penjualan</div>
      ${
        hasSales
          ? `<div class="card-sub" style="margin-bottom:10px;">
               Sudah dijual ke ${sales.length} pembeli · total ${formatRupiah(totalRupiahAwal)}.
               Ubah rincian di bawah bila ada perubahan.
             </div>
             <div id="saleFields">
               <div id="jualRows">${saleRowsHtml}</div>
               <button type="button" class="btn btn-outline" style="width:100%;margin-bottom:12px;" data-action="call" data-fn="tambahJualRow">+ Tambah pembeli</button>
               ${summaryHtml}
               <button type="button" class="btn btn-outline" style="width:100%;margin-bottom:12px;" data-action="reset-penjualan" data-id="${p.id}">Batalkan semua penjualan</button>
             </div>`
          : `<div class="form-group">
               <label class="form-label" style="display:flex; align-items:center; gap:8px;">
                 <input type="checkbox" name="sudahDijual" id="sudahDijual" data-change="call-change" data-fn="toggleSaleFields">
                 <span>Jual sekarang / sudah dijual</span>
               </label>
               <div class="card-sub" style="margin-top:4px;">Centang untuk mencatat penjualan ke satu atau beberapa pembeli.</div>
             </div>
             <div id="saleFields" class="hidden">
               <div id="jualRows"></div>
               <button type="button" class="btn btn-outline" style="width:100%;margin-bottom:12px;" data-action="call" data-fn="tambahJualRow">+ Tambah pembeli</button>
               ${summaryHtml}
             </div>`
      }
      <div style="display:flex; gap:8px; margin-top:12px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">Batal</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Simpan</button>
      </div>
    </form>`,
        );
        renumberJualRows();
        updateJualSummary();
        tambahTombolHapusHeader(editId, deletePanen);
      }

      function saleRowMarkup(d, satuan, tglPanen) {
        const row = d || {};
        const satuanJual = row.satuan || satuan;
        const units = SATUAN_PANEN.slice();
        [satuan, satuanJual].forEach((u) => {
          if (u && !units.includes(u)) units.push(u);
        });
        return `
      <div class="jual-row-head">
        <span class="jual-row-title"></span>
        <button type="button" class="btn-ghost btn-sm icon-btn" data-action="hapus-jual-row" aria-label="Hapus pembeli">✕</button>
      </div>
      <div class="form-group">
        <label class="form-label">Pembeli *</label>
        <input class="form-input" name="pembeli[]" value="${escapeHtml(row.pembeli || "")}" placeholder="Nama pembeli / pengepul" required>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Tanggal Jual *</label>
          <input class="form-input" name="tglJual[]" type="date" value="${row.tglJual || today()}" min="${tglPanen || ""}" max="${today()}" required>
        </div>
        <div class="form-group">
          <label class="form-label">Kuantitas *</label>
          <input class="form-input" name="kuantitasJual[]" type="number" inputmode="decimal" min="0.1" step="0.1" value="${row.kuantitasJual != null ? row.kuantitasJual : ""}" placeholder="0" required data-input="call-input" data-fn="updateJualSummary">
        </div>
      </div>
      <div class="form-group">
        <label class="form-label">Satuan *</label>
        <select class="form-select" name="satuanJual[]" data-change="call-change" data-fn="syncSaleRowUnit" ${row.satuan ? 'data-touched="1"' : ""}>
          ${units.map((u) => `<option ${u === satuanJual ? "selected" : ""}>${escapeHtml(u)}</option>`).join("")}
        </select>
      </div>
      <div class="form-group">
        <label class="form-label">Harga per <span class="jual-satuan">${escapeHtml(satuanJual)}</span> (Rp) *</label>
        <input class="form-input" name="hargaSatuan[]" type="number" inputmode="numeric" min="1" step="1" value="${row.hargaSatuan ? row.hargaSatuan : ""}" placeholder="5500" required data-input="call-input" data-fn="updateJualSummary">
      </div>`;
      }

      function syncSaleUnits() {
        const form = document.getElementById("panenForm");
        if (!form) return;
        const satuanEl = form.querySelector('[name="satuan"]');
        const satuan = satuanEl ? satuanEl.value : "kg";
        Array.prototype.forEach.call(
          form.querySelectorAll('[name="satuanJual[]"]'),
          (sel) => {
            // Jangan menimpa satuan yang sudah dipilih pengguna.
            if (!sel.dataset.touched) sel.value = satuan;
          },
        );
        Array.prototype.forEach.call(
          form.querySelectorAll(".jual-row"),
          (row) => {
            const sel = row.querySelector('[name="satuanJual[]"]');
            if (!sel) return;
            Array.prototype.forEach.call(
              row.querySelectorAll(".jual-satuan"),
              (el) => {
                el.textContent = sel.value;
              },
            );
          },
        );
        updateJualSummary();
      }
      function syncSaleRowUnit(sel) {
        if (!sel) return;
        sel.dataset.touched = "1";
        const row = sel.closest(".jual-row");
        if (row) {
          Array.prototype.forEach.call(
            row.querySelectorAll(".jual-satuan"),
            (el) => {
              el.textContent = sel.value;
            },
          );
        }
        updateJualSummary();
      }

      function syncSaleDates() {
        const form = document.getElementById("panenForm");
        if (!form) return;
        const tglEl = form.querySelector('[name="tglPanen"]');
        const min = tglEl ? tglEl.value : "";
        if (!min) return;
        Array.prototype.forEach.call(
          form.querySelectorAll('[name="tglJual[]"]'),
          (el) => {
            el.min = min;
          },
        );
      }

      function toggleSaleFields() {
        const cb = document.getElementById("sudahDijual");
        const sf = document.getElementById("saleFields");
        if (!cb || !sf) return;
        sf.classList.toggle("hidden", !cb.checked);
        if (cb.checked) {
          const container = document.getElementById("jualRows");
          if (container && !container.querySelector(".jual-row")) {
            tambahJualRow();
            return;
          }
        }
        updateJualSummary();
      }

      function updateJualSummary() {
        const form = document.getElementById("panenForm");
        if (!form) return;
        const satuanEl = form.querySelector('[name="satuan"]');
        const qtyPanenEl = form.querySelector('[name="kuantitas"]');
        const satuan = satuanEl ? satuanEl.value : "kg";
        const totalPanen = parseFloat(qtyPanenEl ? qtyPanenEl.value : "") || 0;
        const qtyEls = Array.prototype.slice.call(
          form.querySelectorAll('[name="kuantitasJual[]"]'),
        );
        const hargaEls = Array.prototype.slice.call(
          form.querySelectorAll('[name="hargaSatuan[]"]'),
        );
        const unitEls = Array.prototype.slice.call(
          form.querySelectorAll('[name="satuanJual[]"]'),
        );
        let totalQty = 0; // sudah dikonversi ke satuan panen
        let totalRupiah = 0;
        const perSatuan = {};
        qtyEls.forEach((el, i) => {
          const qty = parseFloat(el.value) || 0;
          const harga = parseFloat(hargaEls[i] ? hargaEls[i].value : "") || 0;
          const u = unitEls[i] ? unitEls[i].value : satuan;
          perSatuan[u] = (perSatuan[u] || 0) + qty;
          const konv = konversiJumlah(qty, u, satuan);
          if (konv != null) totalQty += konv;
          totalRupiah += qty * harga;
        });
        const sisa = totalPanen - totalQty;
        const qtyEl = document.getElementById("jualTotalQty");
        const totalEl = document.getElementById("jualTotalValue");
        const sisaEl = document.getElementById("jualSisa");
        const warnEl = document.getElementById("jualWarning");
        const qtyLabel = Object.entries(perSatuan)
          .map(([u, v]) => v.toLocaleString("id-ID") + " " + u)
          .join(" + ");
        if (qtyEl) qtyEl.textContent = qtyLabel || "0 " + satuan;
        if (totalEl) totalEl.textContent = formatRupiah(totalRupiah);
        if (sisaEl)
          sisaEl.textContent =
            Math.max(0, sisa).toLocaleString("id-ID") + " " + satuan;
        if (warnEl) warnEl.classList.toggle("hidden", sisa >= -1e-9);
      }
      function savePanen(e, editId) {
        e.preventDefault();
        const form = e.target;
        const fd = new FormData(form);
        const existing = editId
          ? state.data.panen.find((x) => x.id === editId)
          : null;
        if (editId && !existing) {
          showToast("Data panen tidak ditemukan", "error");
          return;
        }
        const saleToggle = form.querySelector('[name="sudahDijual"]');
        // Bila form edit sudah punya penjualan, checkbox tidak dirender dan
        // baris penjualan dianggap aktif.
        const sudahDijual = saleToggle ? saleToggle.checked : true;
        const data = {
          musimId: parseInt(fd.get("musimId")),
          tglPanen: fd.get("tglPanen"),
          kuantitas: parseFloat(fd.get("kuantitas")),
          satuan: fd.get("satuan"),
          tglJual: "",
          pembeli: "",
          hargaSatuan: 0,
        };
        if (!data.kuantitas || data.kuantitas <= 0) {
          showToast("Kuantitas harus > 0", "error");
          return;
        }
        if (!data.tglPanen) {
          showToast("Tanggal panen wajib diisi", "error");
          return;
        }
        if (data.tglPanen > today()) {
          showToast("Tanggal tidak boleh masa depan", "error");
          return;
        }

        const rows = [];
        if (sudahDijual) {
          const pembeliEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="pembeli[]"]'),
          );
          const tglEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="tglJual[]"]'),
          );
          const qtyEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="kuantitasJual[]"]'),
          );
          const hargaEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="hargaSatuan[]"]'),
          );
          const unitEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="satuanJual[]"]'),
          );
          pembeliEls.forEach((el, i) => {
            const rowEl = el.closest(".jual-row");
            rows.push({
              id:
                rowEl && rowEl.dataset.saleId
                  ? Number(rowEl.dataset.saleId)
                  : null,
              pembeli: String(el.value || "").trim(),
              tglJual: tglEls[i] ? String(tglEls[i].value || "") : "",
              kuantitasJual:
                parseFloat(qtyEls[i] ? qtyEls[i].value : "") || 0,
              hargaSatuan:
                parseFloat(hargaEls[i] ? hargaEls[i].value : "") || 0,
              satuan: unitEls[i]
                ? String(unitEls[i].value || data.satuan)
                : data.satuan,
            });
          });
          const hadSales = existing ? salesOf(existing).length > 0 : false;
          if (rows.length === 0) {
            showToast(
              hadSales
                ? "Gunakan 'Batalkan semua penjualan' untuk menghapus semua penjualan"
                : "Tambahkan minimal satu pembeli atau hilangkan centang 'Jual sekarang'",
              "error",
            );
            return;
          }
          for (const row of rows) {
            if (!row.pembeli) {
              showToast("Nama pembeli wajib diisi", "error");
              return;
            }
            if (!row.tglJual) {
              showToast("Tanggal jual wajib diisi", "error");
              return;
            }
            if (row.kuantitasJual <= 0) {
              showToast("Kuantitas dijual harus > 0", "error");
              return;
            }
            if (row.hargaSatuan <= 0) {
              showToast("Harga harus > 0", "error");
              return;
            }
            if (row.tglJual < data.tglPanen) {
              showToast("Tanggal jual harus ≥ tanggal panen", "error");
              return;
            }
            if (row.tglJual > today()) {
              showToast("Tanggal jual tidak boleh masa depan", "error");
              return;
            }
          }
          let totalQty = 0;
          rows.forEach((row) => {
            const konv = konversiJumlah(
              row.kuantitasJual,
              row.satuan || data.satuan,
              data.satuan,
            );
            if (konv != null) totalQty += konv;
          });
          if (totalQty > data.kuantitas + 1e-9) {
            showToast(
              "Total kuantitas melebihi hasil panen (" +
                data.kuantitas.toLocaleString("id-ID") +
                " " +
                data.satuan +
                ")",
              "error",
            );
            return;
          }
        }

        let target = existing;
        if (!target) {
          target = { id: nextId("panen"), ...data };
          state.data.panen.push(target);
        } else {
          Object.assign(target, data);
        }
        if (!sudahDijual) {
          delete target.penjualan;
          target.tglJual = "";
          target.pembeli = "";
          target.hargaSatuan = 0;
        } else {
          applySalesRows(target, rows);
        }
        const musim = getMusimById(data.musimId);
        const sebelumMulai =
          musim && musim.tglMulai && data.tglPanen < musim.tglMulai;
        saveData();
        closeModal();
        renderHome();
        renderPanen();
        renderLaporan();
        if (sebelumMulai) {
          setTimeout(
            () => showToast("Perhatian: panen sebelum tanggal tanam", "error"),
            2600,
          );
        }
        const jumlahPembeli = sudahDijual ? rows.length : 0;
        showToast(
          jumlahPembeli > 0
            ? editId
              ? "Panen & " + jumlahPembeli + " penjualan diperbarui"
              : "Panen & " + jumlahPembeli + " penjualan tersimpan"
            : editId
              ? "Data panen diperbarui"
              : "Data panen tersimpan",
          "success",
        );
      }
      function editPanen(id) {
        openPanenModal(id);
      }
      function tambahJualRow(data) {
        const container = document.getElementById("jualRows");
        const form = document.getElementById("panenForm");
        if (!container || !form) return;
        const satuanEl = form.querySelector('[name="satuan"]');
        const tglEl = form.querySelector('[name="tglPanen"]');
        const satuan = satuanEl ? satuanEl.value : "kg";
        const tglPanen = tglEl ? tglEl.value : today();
        const d = data ? { ...data } : {};
        if (!data) {
          // Baris baru otomatis diisi sisa panen yang belum dijual.
          const qtyPanenEl = form.querySelector('[name="kuantitas"]');
          const totalPanen =
            parseFloat(qtyPanenEl ? qtyPanenEl.value : "") || 0;
          let totalDijual = 0;
          const unitEls = form.querySelectorAll('[name="satuanJual[]"]');
          Array.prototype.forEach.call(
            form.querySelectorAll('[name="kuantitasJual[]"]'),
            (el, i) => {
              const qty = parseFloat(el.value) || 0;
              const u = unitEls[i] ? unitEls[i].value : satuan;
              const konv = konversiJumlah(qty, u, satuan);
              if (konv != null) totalDijual += konv;
            },
          );
          const sisa = totalPanen - totalDijual;
          if (sisa > 0) d.kuantitasJual = sisa;
        }
        const row = document.createElement("div");
        row.className = "jual-row";
        row.dataset.saleId = d.id != null ? String(d.id) : "";
        row.innerHTML = saleRowMarkup(d, satuan, tglPanen);
        container.appendChild(row);
        renumberJualRows();
        updateJualSummary();
      }

      function renumberJualRows() {
        const container = document.getElementById("jualRows");
        if (!container) return;
        Array.prototype.forEach.call(
          container.querySelectorAll(".jual-row"),
          (row, i) => {
            const title = row.querySelector(".jual-row-title");
            if (title) title.textContent = "Pembeli " + (i + 1);
          },
        );
      }

      function hapusJualRow(button) {
        const row = button.closest(".jual-row");
        const container = document.getElementById("jualRows");
        if (!row || !container) return;
        row.remove();
        renumberJualRows();
        updateJualSummary();
      }

      function applySalesRows(p, rows) {
        const existingById = new Map(
          (Array.isArray(p.penjualan) ? p.penjualan : []).map((s) => [String(s.id), s]),
        );
        p.penjualan = rows.map((row) => {
          const old = row.id != null ? existingById.get(String(row.id)) : null;
          return {
            id: old ? old.id : nextId("penjualan"),
            penjualanId: old ? old.penjualanId : nextId("penjualan"),
            panenId: p.id,
            tglJual: row.tglJual,
            pembeli: row.pembeli,
            kuantitasJual: row.kuantitasJual,
            hargaSatuan: row.hargaSatuan,
            satuan: row.satuan || p.satuan || "kg",
          };
        });
        // Penjualan legacy tidak dipakai lagi setelah disimpan sebagai array.
        p.tglJual = "";
        p.pembeli = "";
        p.hargaSatuan = 0;
        return p.penjualan;
      }

      function resetPenjualan(panenId) {
        const p = state.data.panen.find((x) => x.id === panenId);
        if (!p) {
          showToast("Data panen tidak ditemukan", "error");
          return;
        }
        confirmAction({
          title: "Batalkan Semua Penjualan?",
          message:
            "Semua catatan pembeli untuk panen ini akan dihapus dan hasil panen dianggap belum dijual.",
          confirmText: "Batalkan Penjualan",
          onConfirm() {
            const current = state.data.panen.find((x) => x.id === panenId);
            if (!current) return;
            delete current.penjualan;
            current.tglJual = "";
            current.pembeli = "";
            current.hargaSatuan = 0;
            saveData();
            renderHome();
            renderPanen();
            renderLaporan();
            openPanenModal(panenId);
            showToast("Penjualan dibatalkan", "success");
          },
        });
      }
      function deletePanen(id) {
        const p = state.data.panen.find((x) => x.id === id);
        if (!p) return;
        const m = getMusimById(p.musimId);
        const l = m ? getLahanById(m.lahanId) : null;
        const pesan =
          "Hapus data panen " +
          (m ? m.komoditas : "") +
          " tanggal " +
          formatTanggal(p.tglPanen) +
          (l ? " di " + l.nama : "") +
          "? Tindakan ini tidak bisa dibatalkan.";
        confirmAction({
          title: "Hapus Data Panen?",
          message: pesan,
          confirmText: "Hapus Panen",
          onConfirm() {
            const backup = clone(p);
            state.data.panen = state.data.panen.filter((x) => x.id !== id);
            saveData();
            renderHome();
            renderPanen();
            renderLaporan();
            showToast("Data panen dihapus", "success", {
              label: "Urungkan",
              callback() {
                if (!state.data.panen.some((x) => x.id === backup.id)) {
                  state.data.panen.push(backup);
                }
                saveData();
                renderHome();
                renderPanen();
                renderLaporan();
                showToast("Data panen dipulihkan", "success");
              },
            });
          },
        });
      }

      // ============ APP MENU & UPDATE ============
      function isApp() {
        return (
          !!browserWindow.TanikuAndroid ||
          new URLSearchParams(locationObj.search).get("app") === "1"
        );
      }

      function openAppMenu() {
        const loggedIn = !!state.auth;
        openModal(
          "Menu Taniku",
          `
    <div class="menu-list">
      <button type="button" class="menu-item" data-action="close-and-call" data-fn="openAccountModal">
        <span class="menu-icon">👤</span><span style="flex:1;text-align:left;">Akun &amp; Sinkronisasi<small style="display:block;color:var(--text-muted);font-weight:400;">${escapeHtml(state.auth?.email || "Belum masuk")}</small></span>
      </button>
      <button type="button" class="menu-item" data-action="close-and-call" data-fn="openDataModal">
        <span class="menu-icon">💾</span><span>Cadangkan data</span>
      </button>
      <button type="button" class="menu-item" data-action="close-and-call" data-fn="openDataModal">
        <span class="menu-icon">📥</span><span>Pulihkan data</span>
      </button>
      <button type="button" class="menu-item" data-action="close-and-call" data-fn="openThemeSheet">
        <span class="menu-icon">🎨</span><span>Tema &amp; warna</span>
      </button>
      ${isApp()
        ? `<button type="button" class="menu-item" data-action="close-and-call" data-fn="checkForUpdate">
        <span class="menu-icon">⬆️</span><span>Cek update aplikasi</span>
      </button>`
        : `<button type="button" class="menu-item" data-action="close-and-call" data-fn="downloadStableApk">
        <span class="menu-icon">⬇️</span><span>Unduh aplikasi</span>
      </button>`}
      <button type="button" class="menu-item" data-action="close-and-call" data-fn="openHelpModal">
        <span class="menu-icon">ℹ️</span><span>Bantuan &amp; FAQ</span>
      </button>
      ${
        loggedIn
          ? `<button type="button" class="menu-item danger" data-action="close-and-call" data-fn="logoutAccount">
        <span class="menu-icon">🚪</span><span>Keluar akun</span>
      </button>`
          : ""
      }
    </div>`
        );
      }

      function toggleThemeFromMenu() {
        toggleTheme();
        openAppMenu();
      }


      function openExternal(url) {
        try {
          if (
            browserWindow.TanikuAndroid &&
            typeof browserWindow.TanikuAndroid.openUrl === "function"
          ) {
            browserWindow.TanikuAndroid.openUrl(url);
          } else {
            browserWindow.open(url, "_blank", "noopener");
          }
        } catch (e) {
          showToast("Tidak dapat membuka tautan", "error");
        }
      }

      // Versi aplikasi dikirim lewat query (vn/v) saat dibuka dari APK.
      // Di halaman fallback lokal, parameter itu ada di dalam "site",
      // jadi ikut dibaca agar tidak menampilkan versi palsu.
      function appVersionInfo(search) {
        const params = new URLSearchParams(
          typeof search === "string" ? search : locationObj.search,
        );
        let version = params.get("vn") || "";
        let code = params.get("v") || "";
        if (!version || !code) {
          const site = params.get("site");
          if (site) {
            try {
              const siteParams = new URL(site).searchParams;
              version = version || siteParams.get("vn") || "";
              code = code || siteParams.get("v") || "";
            } catch (e) {}
          }
        }
        return { version: version, code: code };
      }

      function openHelpModal() {
        const appVersion = appVersionInfo();
        const versionText = appVersion.version
          ? escapeHtml(appVersion.version) +
            (appVersion.code ? " (" + escapeHtml(appVersion.code) + ")" : "")
          : "Web / PWA";
        const links = [
          ["💾", "Repository GitHub", "https://github.com/itahbtw/taniku"],
          ["🐞", "Lapor masalah", "https://github.com/itahbtw/taniku/issues"],
          ["👤", "Pengembang", "https://github.com/itahbtw"],
        ];
        const faq = [
          ["Mulai dari mana?", "Buka menu Lahan, tambahkan lahan, lalu buat musim tanam. Setelah itu aktivitas, panen, dan stok saprotan bisa dicatat dari Home dan tab Saprotan."],
          ["Apa itu musim aktif?", "Musim yang dipakai untuk kartu ringkasan di Home. Kamu bisa menggantinya dengan menekan kartu Musim aktif. Ketuk kartu Biaya, Panen, Penjualan, atau Laba untuk langsung membuka Laporan dengan fokusnya."],
          ["Apa itu Saprotan?", "Stok sarana produksi — pupuk, pestisida, benih/bibit, dan alat — yang tercatat di tab Saprotan. Setiap item punya kategori, stok, stok minimum, dan harga beli per satuan."],
          ["Kenapa stok berkurang sendiri?", "Stok berkurang otomatis saat dipakai di aktivitas yang tertaut (pemilih Saprotan di form aktivitas hanya menampilkan item yang relevan dengan jenisnya). Stok juga bisa dikoreksi lewat tombol pensil, misalnya karena rusak saat penyimpanan."],
          ["Benih atau bibit, satuannya apa?", "Cabai dan tomat ditanam dari bibit (disemai dulu, lalu dipindah), dihitung per batang. Padi dan jagung dari benih per kg. Bawang merah konvensional dari umbi bibit per kg."],
          ["Kenapa biaya aktivitas Rp0 tapi tetap ada biayanya di Laporan?", "Aktivitas yang memakai stok Saprotan hanya mencatat upah tenaga kerja (boleh Rp0 bila dikerjakan sendiri). Nilai barang yang terpakai tetap dihitung sebagai biaya produksi di Laporan dari harga beli per item — misalnya terpakai 1 liter dari harga 2 liter Rp100.000, biayanya Rp50.000."],
          ["Teks terlalu kecil dibaca di kebun?", "Sesuaikan Ukuran font di Pengaturan Android (Setelan > Tampilan > Ukuran font) — aplikasi mengikutinya otomatis. Di bawah matahari terik, mode Gelap di Menu > Tema & warna juga bisa membantu."],
          ["Kenapa data tidak sinkron?", "Pastikan internet tersambung dan akun sudah masuk. Buka Menu > Akun & Sinkronisasi, lalu ketuk Sinkron sekarang. Data tetap tersimpan lokal meski sinkron gagal."],
          ["Apa arti badge Offline?", "Aplikasi sedang memakai data lokal. Saat koneksi kembali, perubahan akan dicoba disinkronkan lagi."],
          ["Bagaimana mencadangkan data?", "Buka Menu, pilih Cadangkan data. Kamu bisa mengunci file cadangan dengan kata sandi. Simpan file di tempat yang aman."],
          ["Bagaimana ikut beta?", "Beta hanya tersedia di aplikasi Android, bukan di web. Di aplikasi, buka Menu lalu pilih Cek update aplikasi, lalu aktifkan Ikut beta di dalam dialog update."],
        ];
        openModal(
          "Bantuan & FAQ",
          `
    <div class="card-sub">Langkah awal: tambahkan lahan, buat musim tanam, lalu catat aktivitas, panen, dan stok saprotan.</div>
    ${faq
      .map(
        ([q, a]) => `
    <div style="margin-top:14px;">
      <div style="font-weight:600;">${escapeHtml(q)}</div>
      <div class="card-sub" style="margin-top:3px;">${escapeHtml(a)}</div>
    </div>`,
      )
      .join("")}
    <div style="margin-top:18px;font-weight:600;">Tentang Taniku</div>
    <div class="card-sub" style="margin-top:6px;">Taniku membantu mencatat lahan, musim tanam, aktivitas, biaya, panen, dan laporan laba-rugi usahatani cabai. Data tersinkron otomatis lewat akun.</div>
    <div class="card" style="padding:12px;margin:10px 0;">
      <div style="font-size:13px;color:var(--text-muted);">Versi aplikasi</div>
      <div style="font-weight:700;">${versionText}</div>
    </div>
    <button type="button" class="btn btn-outline btn-block" style="margin-top:14px;" data-action="close-and-call" data-fn="startCoachTour">Putar ulang tur</button>
    <div class="menu-list">
      ${links
        .map(
          ([icon, label, url]) => `
        <button type="button" class="menu-item" data-action="open-external" data-arg="${url}">
          <span class="menu-icon">${icon}</span><span>${label}</span>
        </button>`,
        )
        .join("")}
    </div>
    <div class="auth-note">Dibuat sebagai aplikasi pencatatan usahatani. Kode sumber tersedia di GitHub.</div>`
        );
      }

      async function fetchUpdateInfo(silent) {
        const manifestUrl = new URL("version.json", SITE_URL).href;
        const response = await fetch(manifestUrl + "?t=" + Date.now(), {
          cache: "no-store",
        });
        const contentType = response.headers.get("content-type") || "";
        if (contentType.indexOf("json") === -1) {
          throw new Error("Server update tidak merespons JSON");
        }
        const info = await response.json();
        const current = Number(appVersionInfo().code) || 0;
        const latest = Number(info.versionCode) || 0;
        browserWindow.__tanikuApkUrl = info.apkUrl || APK_URL;
        kvSet(UPDATE_CHECK_KEY, String(Date.now()));

        if (latest <= current) {
          if (!silent) showToast("Aplikasi sudah versi terbaru", "success");
          return false;
        }

        if (silent) {
          if (kvGet(UPDATE_NOTIFIED_KEY) === String(latest)) {
            return true;
          }
          kvSet(UPDATE_NOTIFIED_KEY, String(latest));
          showToast(
            "Update tersedia: versi " +
              (info.versionName || latest) +
              " — buka Menu → Cek update",
            "success",
          );
          return true;
        }

        const changes = Array.isArray(info.changes)
          ? info.changes.map((c) => String(c || "").trim()).filter(Boolean)
          : [];
        const changelog = changes.length
          ? `<div class="card-sub" style="margin-top:10px;"><b>Changelog</b></div>
             <ul style="margin:6px 0 0 18px; padding:0; color:var(--text-muted); font-size:13px;">
               ${changes.map((c) => `<li>${escapeHtml(c)}</li>`).join("")}
             </ul>`
          : info.notes
            ? `<div class="card-sub" style="margin-top:8px;">${escapeHtml(String(info.notes))}</div>`
            : "";
        openModal(
          "Update Tersedia",
          `
    <div class="card-sub">Versi terbaru <b>${escapeHtml(String(info.versionName || ""))}</b> tersedia.</div>
    ${changelog}
    <button type="button" class="btn btn-primary" style="width:100%;margin-top:14px;" data-action="call" data-fn="downloadUpdate">
      Unduh APK
    </button>`
        );
        return true;
      }

      async function checkForUpdate() {
        if (!isApp()) {
          showToast("Cek update hanya tersedia di aplikasi", "error");
          return;
        }
        try {
          await fetchUpdateInfo(false);
        } catch (e) {
          if (locationObj.hostname === "appassets.androidplatform.net") {
            showToast("Buka aplikasi dengan internet untuk cek update", "error");
          } else {
            showToast(e.message || "Gagal mengecek update", "error");
          }
        }
      }

      async function autoCheckUpdate() {
        if (!isApp() || isOfflineFallback() || state.authBusy) return;
        const last = Number(kvGet(UPDATE_CHECK_KEY) || 0);
        if (Date.now() - last < 6 * 60 * 60 * 1000) return;
        try {
          await fetchUpdateInfo(true);
        } catch (e) {}
      }

      function downloadStableApk() {
        // Link unduh langsung dari GitHub: halaman rilis stabil terbaru
        // (APK_URL), tanpa bergantung pada server alwaysdata.
        openExternal(APK_URL);
      }

      function downloadUpdate() {
        const url = browserWindow.__tanikuApkUrl || APK_URL;
        if (
          browserWindow.TanikuAndroid &&
          typeof TanikuAndroid.openUrl === "function"
        ) {
          TanikuAndroid.openUrl(url);
        } else {
          locationObj.href = url;
        }
      }

      // ============ THEME ============
      const MOON_ICON =
        '<path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z" />';
      const SUN_ICON =
        '<circle cx="12" cy="12" r="4" />' +
        '<path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41' +
        'M2 12h2M20 12h2M4.93 19.07l1.41-1.41M17.66 6.34l1.41-1.41" />';

      function preferredTheme() {
        const saved = kvGet(THEME_KEY);
        if (saved === "dark" || saved === "light" || saved === "amoled") return saved;
        if (
          browserWindow.matchMedia &&
          browserWindow.matchMedia("(prefers-color-scheme: dark)").matches
        ) {
          return "dark";
        }
        return "light";
      }

      function applyTheme(theme) {
        const dark = theme === "dark" || theme === "amoled";
        document.documentElement.setAttribute("data-theme", dark ? "dark" : "light");
        document.documentElement.setAttribute("data-amoled", theme === "amoled" ? "1" : "0");
        const meta = document.querySelector('meta[name="theme-color"]');
        if (meta) meta.setAttribute("content", dark ? "#121814" : "#2e7d32");
        const button = document.getElementById("themeButton");
        if (button) {
          const label = dark ? "Kembali ke mode terang" : "Aktifkan mode gelap";
          button.title = label;
          button.setAttribute("aria-label", label);
          const svg = button.querySelector("svg");
          if (svg) svg.innerHTML = dark ? SUN_ICON : MOON_ICON;
        }
        state.theme = dark ? "dark" : "light";
        if (
          browserWindow.TanikuAndroid &&
          typeof TanikuAndroid.setDarkMode === "function"
        ) {
          TanikuAndroid.setDarkMode(dark);
        }
      }

      function toggleTheme() {
        const next =
          document.documentElement.getAttribute("data-theme") === "dark"
            ? "light"
            : "dark";
        kvSet(THEME_KEY, next);
        applyTheme(next);
        renderCurrentPage();
      }

      function applyPalette(key) {
        const found = PALETTES.some((p) => p.key === key) ? key : "green";
        document.documentElement.setAttribute("data-palette", found);
      }

      function pilihPalette(key) {
        kvSet(PALETTE_KEY, key);
        applyPalette(key);
        openThemeSheet();
      }

      function setThemeModeWeb(mode) {
        if (mode === "system") kvRemove(THEME_KEY);
        else kvSet(THEME_KEY, mode);
        applyTheme(mode === "system" ? preferredTheme() : mode);
        renderCurrentPage();
        openThemeSheet();
      }

      function openThemeSheet() {
        const mode = kvGet(THEME_KEY) || "system";
        const active = kvGet(PALETTE_KEY) || "green";
        const groups = [...new Set(PALETTES.map((p) => p.group))];
        openModal(
          "Tema & warna",
          `
    <div class="theme-section">
      <div class="theme-caption">Mode</div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        ${[
          ["system", "Sistem"],
          ["light", "Terang"],
          ["dark", "Gelap"],
          ["amoled", "AMOLED"],
        ]
          .map(
            ([key, label]) =>
              `<button type="button" class="btn ${mode === key ? "btn-primary" : "btn-outline"}" data-action="set-theme-mode" data-arg="${key}">${label}</button>`,
          )
          .join("")}
      </div>
    </div>
    ${groups
      .map(
        (group) => `
      <div class="theme-section" style="margin-top:16px;">
        <div class="theme-caption">${group}</div>
        <div class="menu-list">
          ${PALETTES.filter((p) => p.group === group)
            .map(
              (p, i, arr) => `
            <button type="button" class="menu-item" data-action="pilih-palette" data-arg="${p.key}">
              <span class="menu-icon" style="width:26px;height:26px;border-radius:50%;background:${p.swatch};"></span>
              <span style="flex:1;text-align:left;">${p.label}</span>
              ${active === p.key ? "<span>✓</span>" : ""}
            </button>`,
            )
            .join("")}
        </div>
      </div>`,
      )
      .join("")}`,
        );
      }

      // ============ INIT ============
      function init() {
        const downloadButton = document.getElementById("downloadApkButton");
        if (downloadButton) {
          downloadButton.href = APK_URL;
          // Nama aset APK memuat versi, jadi ambil URL terbaru dari version.json.
          fetch(new URL("version.json", SITE_URL).href + "?t=" + Date.now(), { cache: "no-store" })
            .then((response) => (response.ok ? response.json() : null))
            .then((info) => {
              if (info && info.apkUrl) downloadButton.href = info.apkUrl;
            })
            .catch(() => {});
        }
        document.body.classList.toggle("in-app", isApp());
        applyPalette(kvGet(PALETTE_KEY) || "green");
        applyTheme(preferredTheme());
        if (browserWindow.matchMedia && !kvGet(THEME_KEY)) {
          const query = browserWindow.matchMedia("(prefers-color-scheme: dark)");
          if (typeof query.addEventListener === "function") {
            query.addEventListener("change", function (event) {
              applyTheme(event.matches ? "dark" : "light");
              renderCurrentPage();
            });
          }
        }
        const offlineMode = isOfflineFallback();
        const snapshot = offlineMode ? loadOfflineSnapshot() : null;
        let adoptedOffline = 0;
        if (offlineMode) {
          state.auth = (snapshot && snapshot.auth) || loadAuth();
          // Pastikan key storage per-akun dipakai juga saat offline, agar
          // data yang diedit offline tersimpan dengan key yang sama dan tidak
          // hilang saat kembali online. Gunakan LAST_USER_KEY walau auth
          // sementara null (misal restart sambil offline).
          const offlineUserId = (state.auth && state.auth.userId)
            ? state.auth.userId
            : kvGet(LAST_USER_KEY);
          if (offlineUserId) {
            setAccountKeys(offlineUserId);
            ensureAccountDataFromLegacy(offlineUserId);
          }
          // Pilih sumber data terbaru. Snapshot native bisa lebih baru
          // daripada localStorage halaman fallback, misalnya setelah WebView
          // dibersihkan atau aplikasi diperbarui.
          const hasStoredKey = kvGet(STORAGE_KEY) !== null;
          const dataSavedAt = Number(kvGet(DATA_SAVED_AT_KEY) || 0);
          const snapshotSavedAt = snapshot
            ? Number(snapshot.savedAt) || 0
            : 0;
          const useSnapshot = !!(
            snapshot &&
            snapshot.data &&
            (!hasStoredKey || snapshotSavedAt >= dataSavedAt)
          );
          state.data = useSnapshot
            ? normalizeDataShape(clone(snapshot.data))
            : loadData();
          state.meta = loadMeta(state.data);
          if (useSnapshot && snapshot.meta) {
            state.meta = Object.assign({}, state.meta, clone(snapshot.meta));
          }
          state.savedData = clone(state.data);
          state.base = (useSnapshot && snapshot.base) || loadBase() || {
            version: 0,
            data: emptyData(),
            meta: {},
          };
          state.selectedMusimId = null;
          document.body.classList.add("offline-mode");
          const offlineBadge = document.getElementById("offlineBadge");
          if (offlineBadge) offlineBadge.classList.remove("hidden");
          updateSyncIndicator("pending", "Offline — data tersimpan di perangkat");
        } else {
          state.auth = loadAuth();
          const userId = state.auth
            ? state.auth.userId
            : kvGet(LAST_USER_KEY);
          if (userId) {
            setAccountKeys(userId);
            ensureAccountDataFromLegacy(userId);
          }
          const loaded = loadData();
          state.data = loaded;
          state.meta = loadMeta(loaded);
          state.savedData = clone(loaded);
          state.base = loadBase();
          state.selectedMusimId = parseInt(
            kvGet("taniku_active_musim"),
          ) || null;
          // Pulihkan edit yang dibuat di halaman fallback offline. Ini harus
          // terjadi sebelum snapshot ditulis ulang dan sebelum sinkronisasi.
          adoptedOffline = adoptNativeOfflineEdits();
        }
        saveOfflineSnapshot();
        renderAccountAvatar();
        showApp();
        if (offlineMode) {
          showToast("Mode offline — perubahan akan disinkronkan saat online");
        } else if (adoptedOffline > 0) {
          showToast(
            "Perubahan offline dipulihkan — menyinkronkan…",
            "success",
          );
        }
        autoCheckUpdate();
        const hasResetLink = !!resetTokenFromLocation();
        if (!offlineMode) {
          handleVerifyParam();
          handleResetParam();
        }
        updateSyncIndicator(
          "pending",
          offlineMode
            ? "Offline — data tersimpan di perangkat"
            : state.auth
              ? "Siap disinkronisasi"
              : "Data tersimpan lokal",
        );
        if (state.auth) {
          syncNow();
          maybeStartCoachTour();
        } else if (!hasResetLink && !kvGet(AUTH_SKIP_KEY)) {
          openWelcomeModal();
        }
        browserWindow.addEventListener("online", function () {
          if (state.auth) syncNow();
          autoCheckUpdate();
        });
        // Sinkron otomatis berkala agar perubahan dari perangkat lain
        // terambil tanpa perlu refresh manual. Gunakan setTimeout chain
        // agar lebih tahan terhadap throttling browser pada tab background.
        (function scheduleAutoSync() {
          setTimeout(function () {
            if (state.auth && !isOfflineFallback() && !state.authBusy) syncNow();
            scheduleAutoSync();
          }, 30000);
        })();
        // Sinkron saat tab kembali aktif / window mendapat fokus.
        browserWindow.addEventListener("focus", function () {
          if (state.auth && !isOfflineFallback() && !state.authBusy) syncNow();
        });
        // Mode fallback APK: saat koneksi kembali, buka versi online agar
        // sinkronisasi bisa memakai cookie same-origin InfinityFree.
        const siteParam = new URLSearchParams(locationObj.search).get("site");
        if (siteParam && /^https:\/\//.test(siteParam)) {
          let goingOnline = false;
          const modalIsOpen = function () {
            const overlay = document.getElementById("modalOverlay");
            return !!overlay && !overlay.classList.contains("hidden");
          };
          const tryGoOnline = function () {
            if (goingOnline) return;
            if (typeof navigator === "undefined" || !navigator.onLine) return;
            // Jangan memindahkan halaman saat pengguna sedang mengisi form;
            // perubahan yang belum disimpan bisa hilang.
            if (modalIsOpen()) return;
            // Batasi percobaan agar tidak memuat ulang terus-menerus saat
            // server membalas error (mis. 502 dari hosting gratis).
            try {
              const lastAttempt = Number(
                browserWindow.sessionStorage.getItem("taniku_online_attempt") || 0,
              );
              if (Date.now() - lastAttempt < 60000) return;
              browserWindow.sessionStorage.setItem(
                "taniku_online_attempt",
                String(Date.now()),
              );
            } catch (e) {}
            if (typeof fetch !== "function") {
              locationObj.href = siteParam;
              return;
            }
            goingOnline = true;
            const controller =
              typeof AbortController !== "undefined"
                ? new AbortController()
                : null;
            const timer = setTimeout(function () {
              if (controller) controller.abort();
            }, 6000);
            fetch(siteParam, {
              method: "HEAD",
              mode: "no-cors",
              cache: "no-store",
              signal: controller ? controller.signal : undefined,
            })
              .then(function () {
                clearTimeout(timer);
                goingOnline = false;
                locationObj.href = siteParam;
              })
              .catch(function () {
                clearTimeout(timer);
                goingOnline = false;
              });
          };
          browserWindow.addEventListener("online", tryGoOnline);
          // Fallback: cek berkala jika event 'online' tidak terpicu.
          setInterval(tryGoOnline, 10000);
        }
      }
      if (typeof document !== "undefined" && document.getElementById("app")) {
        init();
      }

      // Expose for onclick
      browserWindow.navigate = navigate;
      browserWindow.openLahanModal = openLahanModal;
      browserWindow.toggleHomeFab = toggleHomeFab;
      browserWindow.saveLahan = saveLahan;
      browserWindow.editLahan = editLahan;
      browserWindow.deleteLahan = deleteLahan;
      browserWindow.openMusimModal = openMusimModal;
      browserWindow.saveMusim = saveMusim;
      browserWindow.closeMusim = closeMusim;
      browserWindow.openAktivitasModal = openAktivitasModal;
      browserWindow.saveAktivitas = saveAktivitas;
      browserWindow.editAktivitas = editAktivitas;
      browserWindow.deleteAktivitas = deleteAktivitas;
      browserWindow.openPanenModal = openPanenModal;
      browserWindow.savePanen = savePanen;
      browserWindow.editPanen = editPanen;
      browserWindow.tambahJualRow = tambahJualRow;
      browserWindow.hapusJualRow = hapusJualRow;
      browserWindow.updateJualSummary = updateJualSummary;
      browserWindow.toggleSaleFields = toggleSaleFields;
      browserWindow.syncSaleUnits = syncSaleUnits;
      browserWindow.syncSaleRowUnit = syncSaleRowUnit;
      browserWindow.syncSaleDates = syncSaleDates;
      browserWindow.updateAktivitasLain = updateAktivitasLain;
      browserWindow.resetPenjualan = resetPenjualan;
      browserWindow.deletePanen = deletePanen;
      browserWindow.closeModal = closeModal;
      browserWindow.confirmAction = confirmAction;
      browserWindow.jalankanKonfirmasi = jalankanKonfirmasi;
      browserWindow.renderLaporan = renderLaporan;
      browserWindow.setSearch = setSearch;
      browserWindow.clearSearch = clearSearch;
      browserWindow.setDateFilter = setDateFilter;
      browserWindow.resetListFilter = resetListFilter;
      browserWindow.showMoreList = showMoreList;
      browserWindow.openLahanListFilter = openLahanListFilter;
      browserWindow.setLahanFilter = setLahanFilter;
      browserWindow.resetLahanFilter = resetLahanFilter;
      browserWindow.runToastAction = runToastAction;
      browserWindow.openMusimSwitcher = openMusimSwitcher;
      browserWindow.pilihMusimAktif = pilihMusimAktif;
      browserWindow.buatMusimDariSwitcher = buatMusimDariSwitcher;
      browserWindow.openLahanFilter = openLahanFilter;
      browserWindow.setFilterLahan = setFilterLahan;
      browserWindow.setKomoditasFilter = setKomoditasFilter;
      browserWindow.openAccountModal = openAccountModal;
      browserWindow.openAuthModal = openAuthModal;
      browserWindow.setAuthMode = setAuthMode;
      browserWindow.submitAuth = submitAuth;
      browserWindow.skipAuth = skipAuth;
      browserWindow.startCoachTour = startCoachTour;
      browserWindow.syncNow = syncNow;
      browserWindow.logoutAccount = logoutAccount;
      browserWindow.toggleTheme = toggleTheme;
      browserWindow.openThemeSheet = openThemeSheet;
      browserWindow.pilihPalette = pilihPalette;
      browserWindow.setThemeModeWeb = setThemeModeWeb;
      browserWindow.openVerificationModal = openVerificationModal;
      browserWindow.resendVerification = resendVerification;
      browserWindow.afterVerify = afterVerify;
      browserWindow.openAppMenu = openAppMenu;
      browserWindow.openAccountSettings = openAccountSettings;
      browserWindow.openForgotModal = openForgotModal;
      browserWindow.forgotPassword = forgotPassword;
      browserWindow.openResetModal = openResetModal;
      browserWindow.submitReset = submitReset;
      browserWindow.submitChangePassword = submitChangePassword;
      browserWindow.submitChangeEmail = submitChangeEmail;
      browserWindow.logoutAllDevices = logoutAllDevices;
      browserWindow.openDeleteAccount = openDeleteAccount;
      browserWindow.submitDeleteAccount = submitDeleteAccount;
      browserWindow.toggleThemeFromMenu = toggleThemeFromMenu;
      browserWindow.openHelpModal = openHelpModal;
      browserWindow.tambahStokItemLama = tambahStokItemLama;
      browserWindow.openSaprotanModal = openSaprotanModal;
      browserWindow.saveSaprotan = saveSaprotan;
      browserWindow.editSaprotan = editSaprotan;
      browserWindow.deleteSaprotan = deleteSaprotan;
      browserWindow.openSaprotanFilter = openSaprotanFilter;
      browserWindow.setSaprotanFilter = setSaprotanFilter;
      browserWindow.resetSaprotanFilter = resetSaprotanFilter;
      browserWindow.updateAktivitasSaprotan = updateAktivitasSaprotan;
      browserWindow.updateSaprotanLain = updateSaprotanLain;
      browserWindow.openDataModal = openDataModal;
      browserWindow.exportBackup = exportBackup;
      browserWindow.handleBackupFile = handleBackupFile;
      browserWindow.openExternal = openExternal;
      browserWindow.checkForUpdate = checkForUpdate;
      browserWindow.autoCheckUpdate = autoCheckUpdate;
      browserWindow.downloadUpdate = downloadUpdate;

      if (typeof module !== "undefined" && module.exports) {
        module.exports = {
          state,
          mergeData,
          computeChanges,
          computeChangesFor,
          adoptOfflineChanges,
          stampChanges,
          deviceId,
          serverNow,
          emptyData,
          clone,
          mapOf,
          uidOf,
          normalizeDataShape,
          isOfflineFallback,
          appVersionInfo,
          salesOf,
          satuanJualOf,
          konversiJumlah,
          terjualKeSatuan,
          terjualPerSatuan,
          terjualOf,
          sisaOf,
          pendapatanOf,
          tambahPenjualan,
          applySalesRows,
          nextId,
          inspectBackup,
          buildCsv,
          csvEscape,
          stokEfektifSaprotan,
          sortSaprotanByUpdated,
          saprotanKapasitasOf,
          saprotanUsageOf,
          stokTersediaUntukItem,
          hitungAnalitikPanen,
        };
      }
      // ============ TUR PANDUAN (COACH MARKS) ============
      // Selaras dengan CoachMarks.kt di aplikasi Android: diawali kartu sambutan
      // alur pencatatan, lalu area di luar target digelapkan, target diterangi
      // lubang bercahaya 24px, dan kartu penjelasan menempel di dekatnya.
      const COACH_STEPS = [
        {
          page: null,
          selector: null,
          title: "Selamat datang di Taniku",
          body: "Alur pencatatan usahatani cukup 4 langkah sederhana:",
          flow: [
            "Lahan & Musim",
            "Aktivitas & Saprotan",
            "Panen & Penjualan",
            "Laporan Laba-Rugi",
          ],
          tip: "Tips: Semua data tersimpan otomatis di perangkat dan bisa dipakai saat offline.",
        },
        {
          page: "home",
          selector: "#activeMusimCard .musim-hero",
          fallbackSelector: "#activeMusimCard",
          title: "Musim aktif",
          body: "Ini kartu musim yang sedang berjalan. Ketuk untuk mengganti musim aktif — semua ringkasan dan laporan mengikuti musim ini.",
          tip: "Tips: Kamu bisa mencatat beberapa lahan & musim sekaligus.",
        },
        {
          page: "home",
          selector: "#metricsGrid",
          fallbackSelector: "#activeMusimCard",
          title: "Ringkasan musim aktif",
          body: "Empat kartu merangkum biaya, panen, penjualan, dan laba. Ketuk kartu untuk langsung membuka Laporan.",
          tip: "Tips: Pantau margin laba untuk menilai efektivitas biaya.",
        },
        {
          page: "home",
          selector: "#homeFab",
          title: "Catat cepat",
          body: "Tombol + membuka aksi cepat: catat Lahan, Aktivitas, Panen, dan Saprotan baru tanpa berpindah tab.",
          tip: "Tips: Pilih Lahan, Aktivitas, Panen, atau Saprotan untuk langsung membuka form pencatatan.",
        },
        {
          page: "lahan",
          selector: "#page-lahan .page-header",
          fallbackSelector: "#lahanList",
          title: "Tambah lahan",
          body: "Tombol + Lahan mendaftarkan lahan baru. Isi nama, luas, dan lokasi agar catatan aktivitas serta panen bisa dipilah per lahan.",
          tip: "Tips: Cari lahan atau buka Filter untuk menyaring daftar.",
        },
        {
          page: "lahan",
          selector: "#lahanList > [data-sel-id]:first-of-type .card-title",
          fallbackSelector: "#lahanList > [data-sel-id]:first-of-type",
          title: "Daftar lahan & musim tanam",
          body: "Setelah ada lahan, tiap kartu menampilkan musim aktifnya. Tombol + Buat Musim Tanam memulai musim baru, sedangkan Tutup mengakhiri musim yang sudah selesai.",
          tip: "Tips: Tutup musim aktif lebih dulu sebelum menghapus lahannya.",
        },
        {
          page: "aktivitas",
          selector: "#page-aktivitas .page-header",
          fallbackSelector: "#aktivitasList",
          title: "Catat aktivitas & biaya",
          body: "Tombol + Catat mencatat pemupukan, penyiangan, penyemprotan, pengairan, atau tenaga kerja. Kolom pencarian dan Filter membantu menemukan catatan lama.",
          tip: "Tips: Pilih saprotan dari stok agar pemakaiannya terpotong otomatis.",
        },
        {
          page: "aktivitas",
          selector: "#aktivitasList > [data-sel-id]:first-of-type .list-item-title",
          fallbackSelector: "#aktivitasList > [data-sel-id]:first-of-type",
          title: "Daftar aktivitas",
          body: "Setelah ada catatan, nominal di tiap kartu sudah termasuk nilai stok saprotan terpakai. Ketuk kartu untuk mengedit, atau tahan untuk memilih beberapa catatan; bila masih kosong, ketuk + Catat.",
          tip: "Tips: Nilai stok terpakai ikut dihitung ke total biaya produksi.",
        },
        {
          page: "panen",
          selector: "#page-panen .page-header",
          fallbackSelector: "#panenList",
          title: "Catat panen & penjualan",
          body: "Tombol + Catat mencatat hasil panen sekaligus penjualan ke beberapa pembeli. Satu panen bisa dijual bertahap dengan satuan yang bisa dipilih.",
          tip: "Tips: Satuan yang tidak sebanding (mis. ikat vs kg) tidak dihitung ke sisa panen.",
        },
        {
          page: "panen",
          selector: "#panenList > [data-sel-id]:first-of-type .list-item-title",
          fallbackSelector: "#panenList > [data-sel-id]:first-of-type",
          title: "Sisa & progres panen",
          body: "Setelah ada panen, tiap kartu menampilkan sisa panen dan bilah progres penjualan. Ketuk kartu untuk menambah pembeli baru; bila masih kosong, ketuk + Catat.",
          tip: "Tips: Klik kartu panen untuk menambah pembeli baru atau mengubah penjualan.",
        },
        {
          page: "saprotan",
          selector: "#page-saprotan .page-header",
          fallbackSelector: "#saprotanList",
          title: "Tambah item saprotan",
          body: "Tombol + Item menambah pupuk, pestisida, benih/bibit, atau alat beserta stok, stok minimum, dan harga satuan.",
          tip: "Tips: Gunakan Filter untuk melihat stok menipis atau kategori tertentu.",
        },
        {
          page: "saprotan",
          selector: "#saprotanList > [data-sel-id]:first-of-type .list-item-title",
          fallbackSelector: "#saprotanList > [data-sel-id]:first-of-type",
          title: "Stok & gerakan saprotan",
          body: "Setelah ada item, bilah stok menunjukkan sisa terhadap kapasitas. Stok berkurang otomatis saat dipakai di aktivitas, dan tombol Tambah stok mengisi ulang; bila masih kosong, ketuk + Item.",
          tip: "Tips: Badge stok menipis muncul saat sisa di bawah batas minimum.",
        },
        {
          page: "laporan",
          selector: "#laporanPrintArea .laporan-heading",
          fallbackSelector: "#laporanPrintArea .empty-state button",
          title: "Laporan laba-rugi",
          body: "Pilih musim tanam untuk melihat pendapatan, biaya produksi, dan laba/rugi, termasuk perbandingan Pendapatan vs Biaya.",
          tip: "Tips: Tombol Cetak menghasilkan PDF yang hanya berisi area laporan.",
        },
        {
          page: "laporan",
          selector: "#laporanPrintArea .analytics-title",
          fallbackSelector: "#laporanPrintArea .chart-grid",
          fallbackSelector: "#page-laporan .page-header",
          title: "Analitik & ekspor",
          body: "Analitik Panen & Harga, Tren Harga Jual, serta grafik biaya dan pendapatan membantu menilai musim. Menu akun menyediakan Ekspor CSV dan Cetak Laporan.",
          tip: "Tips: Ekspor CSV menghasilkan empat berkas untuk Lahan, Aktivitas, Panen, dan Saprotan.",
        },
        {
          page: null,
          selector: ".bottom-nav",
          title: "Pindah tab",
          body: "Lima tab di bawah membuka Beranda, Lahan, Aktivitas, Panen, dan Saprotan. Halaman Laporan dibuka dari kartu ringkasan Beranda.",
          tip: "Tips: Tab aktif ditandai pil hijau, bukan kotak persegi.",
        },
        {
          page: null,
          selector: "#menuButton",
          title: "Menu akun & tema",
          body: "Dari titik tiga ini ada akun dan sinkron, cadangan data, ekspor CSV, Tema & warna, bantuan, dan cek update.",
          tip: "Tips: Panduan ini bisa diulang kapan saja lewat menu Bantuan.",
        },
      ];
      let coachIndex = 0;
      let coachActive = false;
      let coachEls = null;
      let coachScrollTicking = false;
      let coachLastFocus = null;
      let coachPendingNav = false;
      let coachStartPage = null;

      function coachVisibleSteps() {
        // Setiap langkah selalu tampil; bila target tidak ada di halaman aktif
        // (mis. belum ada lahan/musim), kartu ditampilkan di tengah layar.
        return COACH_STEPS.map(function (step) {
          let el = null;
          let rect = null;
          if (step.selector && (!step.page || state.currentPage === step.page)) {
            el = document.querySelector(step.selector);
            if (!el && step.fallbackSelector) {
              el = document.querySelector(step.fallbackSelector);
            }
            if (el) {
              rect = el.getBoundingClientRect();
              const cs = browserWindow.getComputedStyle(el);
              if (
                rect.width < 8 ||
                rect.height < 8 ||
                cs.display === "none" ||
                cs.visibility === "hidden"
              ) {
                el = null;
                rect = null;
              }
            }
          }
          return {
            page: step.page || null,
            title: step.title,
            body: step.body,
            flow: step.flow || null,
            tip: step.tip || "",
            el: el,
            rect: rect,
          };
        });
      }

      function ensureCoachEls() {
        if (coachEls) return coachEls;
        const backdrop = document.createElement("div");
        backdrop.id = "coachBackdrop";
        backdrop.className = "coach-backdrop";
        backdrop.hidden = true;
        const highlight = document.createElement("div");
        highlight.id = "coachHighlight";
        highlight.className = "coach-highlight";
        highlight.hidden = true;
        const card = document.createElement("div");
        card.id = "coachCard";
        card.className = "coach-card";
        card.setAttribute("role", "dialog");
        card.setAttribute("aria-modal", "true");
        card.setAttribute("aria-labelledby", "coachTitle");
        card.setAttribute("aria-live", "polite");
        card.hidden = true;
        card.innerHTML =
          '<div class="coach-head">' +
          '<h3 id="coachTitle"></h3>' +
          '<span class="coach-count" id="coachCount"></span>' +
          "</div>" +
          '<div class="coach-body" id="coachBody"></div>' +
          '<ol class="coach-flow" id="coachFlow" hidden></ol>' +
          '<div class="coach-tip" id="coachTip" hidden></div>' +
          '<div class="coach-dots" id="coachDots" role="group" aria-label="Langkah panduan"></div>' +
          '<div class="coach-actions">' +
          '<button type="button" class="btn btn-outline btn-sm" id="coachSkip">Lewati</button>' +
          '<span class="coach-spacer"></span>' +
          '<button type="button" class="btn btn-outline btn-sm" id="coachBack">Kembali</button>' +
          '<button type="button" class="btn btn-primary btn-sm" id="coachNext">Selanjutnya</button>' +
          "</div>";
        document.body.appendChild(backdrop);
        document.body.appendChild(highlight);
        document.body.appendChild(card);
        card.querySelector("#coachSkip").addEventListener("click", finishCoachTour);
        card.querySelector("#coachBack").addEventListener("click", function () {
          coachIndex = Math.max(0, coachIndex - 1);
          renderCoachStep(true);
        });
        card.querySelector("#coachNext").addEventListener("click", function () {
          const steps = coachVisibleSteps();
          if (coachIndex >= steps.length - 1) {
            finishCoachTour();
          } else {
            coachIndex += 1;
            renderCoachStep(true);
          }
        });
        coachEls = { backdrop: backdrop, highlight: highlight, card: card };
        return coachEls;
      }

      function renderCoachDots(dotsEl, total, activeIndex) {
        dotsEl.innerHTML = "";
        for (let i = 0; i < total; i += 1) {
          const dot = document.createElement("button");
          dot.type = "button";
          dot.className = "coach-dot" + (i === activeIndex ? " active" : i < activeIndex ? " done" : "");
          dot.setAttribute("aria-label", "Ke langkah " + (i + 1) + " dari " + total);
          if (i === activeIndex) dot.setAttribute("aria-current", "step");
          dot.addEventListener("click", function () {
            coachIndex = i;
            renderCoachStep(true);
          });
          dotsEl.appendChild(dot);
        }
      }

      function renderCoachStep(shouldScroll) {
        if (!coachActive || coachPendingNav) return;
        const steps = coachVisibleSteps();
        if (!steps.length) {
          finishCoachTour();
          return;
        }
        coachIndex = Math.max(0, Math.min(coachIndex, steps.length - 1));
        const step = steps[coachIndex];
        const els = ensureCoachEls();

        if (step.page && state.currentPage !== step.page) {
          coachPendingNav = true;
          navigate(step.page);
          setTimeout(function () {
            coachPendingNav = false;
            renderCoachStep(shouldScroll);
          }, 320);
          return;
        }

        if (shouldScroll && step.el && typeof step.el.scrollIntoView === "function") {
          const r = step.el.getBoundingClientRect();
          const offscreen = r.top < 16 || r.bottom > browserWindow.innerHeight - 16;
          if (offscreen) {
            step.el.scrollIntoView({ behavior: "instant", block: "center" });
            setTimeout(function () { renderCoachStep(false); }, 120);
          setTimeout(function () { renderCoachStep(false); }, 320);
          }
        }

        els.card.querySelector("#coachTitle").textContent = step.title;
        els.card.querySelector("#coachBody").textContent = step.body;
        els.card.querySelector("#coachCount").textContent =
          coachIndex + 1 + " / " + steps.length;

        const flowEl = els.card.querySelector("#coachFlow");
        if (step.flow && step.flow.length) {
          flowEl.hidden = false;
          flowEl.innerHTML = step.flow
            .map(function (label, idx) {
              return '<li><span class="coach-flow-num">' + (idx + 1) + "</span>" + label + "</li>";
            })
            .join("");
        } else {
          flowEl.hidden = true;
          flowEl.innerHTML = "";
        }

        const tipEl = els.card.querySelector("#coachTip");
        if (step.tip) {
          tipEl.hidden = false;
          tipEl.textContent = step.tip;
        } else {
          tipEl.hidden = true;
          tipEl.textContent = "";
        }

        renderCoachDots(els.card.querySelector("#coachDots"), steps.length, coachIndex);

        els.card.querySelector("#coachBack").style.display = coachIndex > 0 ? "" : "none";
        const nextBtn = els.card.querySelector("#coachNext");
        nextBtn.textContent =
          coachIndex === 0
            ? "Mulai Tur"
            : coachIndex === steps.length - 1
              ? "Selesai"
              : "Selanjutnya";
        els.card.hidden = false;

        const cardW = Math.min(350, browserWindow.innerWidth - 32);
        const cardH = els.card.offsetHeight;
        const pad = 8;
        const gap = 20;
        let target = step.el;
        if (target) {
          // Tidak ada ruang cukup di atas/bawah tanpa menabrak sorotan -> kartu tengah.
          const rect = target.getBoundingClientRect();
          const top = Math.max(0, rect.top - pad);
          const bottom = rect.bottom + pad;
          const fitsAbove = top - cardH - gap >= 16;
          const fitsBelow = bottom + gap + cardH <= browserWindow.innerHeight - 16;
          if (!cardH || (!fitsAbove && !fitsBelow)) target = null;
        }
        if (!target) {
          els.highlight.hidden = true;
          els.backdrop.hidden = false;
          els.card.classList.add("coach-card-center");
          els.card.style.left = "";
          els.card.style.top = "";
        } else {
          els.backdrop.hidden = true;
          els.card.classList.remove("coach-card-center");
          const rect = target.getBoundingClientRect();
          const left = Math.max(0, rect.left - pad);
          const top = Math.max(0, rect.top - pad);
          const width = Math.min(rect.width + pad * 2, browserWindow.innerWidth);
          const height = rect.height + pad * 2;
          const bottom = rect.bottom + pad;
          const fitsAbove = top - cardH - gap >= 16;
          const fitsBelow = bottom + gap + cardH <= browserWindow.innerHeight - 16;
          const placeBelow = fitsBelow && (!fitsAbove || (top + bottom) / 2 < browserWindow.innerHeight / 2);
          els.highlight.hidden = false;
          els.highlight.style.left = left + "px";
          els.highlight.style.top = top + "px";
          els.highlight.style.width = width + "px";
          els.highlight.style.height = height + "px";

          const cardX = Math.max(16, Math.min(left, browserWindow.innerWidth - cardW - 16));
          const cardY = placeBelow ? bottom + gap : top - cardH - gap;
          els.card.style.left = cardX + "px";
          els.card.style.top = cardY + "px";
        }
        if (shouldScroll) {
          try { nextBtn.focus({ preventScroll: true }); } catch (_) {}
        }
      }

      function coachReposition() {
        if (!coachActive || coachScrollTicking) return;
        coachScrollTicking = true;
        browserWindow.requestAnimationFrame(function () {
          coachScrollTicking = false;
          renderCoachStep(false);
        });
      }

      function coachKeydown(event) {
        if (!coachActive) return;
        if (event.key === "Escape") {
          finishCoachTour();
        } else if (event.key === "Tab" && coachEls && coachEls.card && !coachEls.card.hidden) {
          const focusables = Array.prototype.slice
            .call(
              coachEls.card.querySelectorAll(
                'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])',
              ),
            )
            .filter(function (el) { return el.offsetParent !== null; });
          if (focusables.length === 0) return;
          const first = focusables[0];
          const last = focusables[focusables.length - 1];
          if (!coachEls.card.contains(document.activeElement)) {
            event.preventDefault();
            (event.shiftKey ? last : first).focus();
          } else if (event.shiftKey && document.activeElement === first) {
            event.preventDefault();
            last.focus();
          } else if (!event.shiftKey && document.activeElement === last) {
            event.preventDefault();
            first.focus();
          }
        } else if (event.key === "ArrowRight") {
          event.preventDefault();
          const steps = coachVisibleSteps();
          if (coachIndex < steps.length - 1) {
            coachIndex += 1;
            renderCoachStep(true);
          }
        } else if (event.key === "ArrowLeft") {
          event.preventDefault();
          if (coachIndex > 0) {
            coachIndex -= 1;
            renderCoachStep(true);
          }
        }
      }

      function startCoachTour() {
        if (coachActive) return;
        coachLastFocus = document.activeElement;
        coachStartPage = state.currentPage || "home";
        if (typeof navigate === "function") navigate("home");
        const appShell = document.getElementById("app");
        if (appShell) appShell.inert = true;
        coachActive = true;
        coachIndex = 0;
        browserWindow.addEventListener("resize", coachReposition);
        browserWindow.addEventListener("scroll", coachReposition, true);
        browserWindow.addEventListener("keydown", coachKeydown);
        setTimeout(function () { renderCoachStep(true); }, 350);
      }

      function maybeStartCoachTour() {
        // Tunda singkat agar modal welcome/auth selesai menutup lebih dulu.
        setTimeout(function () {
          if (!coachActive && !kvGet(ONBOARDING_KEY)) startCoachTour();
        }, 450);
      }

      function finishCoachTour() {
        kvSet(ONBOARDING_KEY, "1");
        coachActive = false;
        coachPendingNav = false;
        if (typeof navigate === "function" && coachStartPage) {
          navigate(coachStartPage);
        }
        coachStartPage = null;
        const appShell = document.getElementById("app");
        if (appShell) appShell.inert = false;
        browserWindow.removeEventListener("resize", coachReposition);
        browserWindow.removeEventListener("scroll", coachReposition, true);
        browserWindow.removeEventListener("keydown", coachKeydown);
        if (coachEls) {
          coachEls.backdrop.hidden = true;
          coachEls.highlight.hidden = true;
          coachEls.card.hidden = true;
          coachEls.card.classList.remove("coach-card-center");
        }
        if (coachLastFocus && typeof coachLastFocus.focus === "function") {
          try { coachLastFocus.focus({ preventScroll: true }); } catch (_) {}
        }
        coachLastFocus = null;
      }
      // ============ DELEGASI EVENT (pengganti handler inline) ============
      // Klik didelegasikan dalam fase capture: elemen [data-action] di dalam
      // kartu [data-sel-id] menghentikan propagasi agar handler kartu
      // (pilih/edit) tidak ikut terpicu, sama seperti stopPropagation inline lama.
      const TANIKU_CALLS = {
        toggleTheme: () => toggleTheme(),
        openDataModal: () => openDataModal(),
        openAccountModal: () => openAccountModal(),
        openAppMenu: () => openAppMenu(),
        toggleHomeFab: () => toggleHomeFab(),
        openLahanModal: () => openLahanModal(),
        openAktivitasModal: () => openAktivitasModal(),
        openPanenModal: () => openPanenModal(),
        openSaprotanModal: () => openSaprotanModal(),
        openLahanListFilter: () => openLahanListFilter(),
        openSaprotanFilter: () => openSaprotanFilter(),
        closeModal: () => closeModal(),
        skipAuth: () => skipAuth(),
        tambahJualRow: () => tambahJualRow(),
        exportBackup: () => exportBackup(),
        exportCsvAll: () => exportCsvAll(),
        downloadUpdate: () => downloadUpdate(),
        downloadStableApk: () => downloadStableApk(),
        checkForUpdate: () => checkForUpdate(),
        afterVerify: () => afterVerify(),
        logoutAccount: () => logoutAccount(),
        logoutAllDevices: () => logoutAllDevices(),
        resendVerification: () => resendVerification(),
        openDeleteAccount: () => openDeleteAccount(),
        openForgotModal: () => openForgotModal(),
        openMusimSwitcher: () => openMusimSwitcher(),
        openThemeSheet: () => openThemeSheet(),
        openHelpModal: () => openHelpModal(),
        runToastAction: () => runToastAction(),
        jalankanKonfirmasi: () => jalankanKonfirmasi(),
        tambahStokItemLama: () => tambahStokItemLama(),
        startCoachTour: () => startCoachTour(),
        syncNow: () => syncNow(2, true),
        openAccountSettings: () => openAccountSettings(),
        resetLahanFilter: () => resetLahanFilter(),
        resetSaprotanFilter: () => resetSaprotanFilter(),
      };
      const TANIKU_ACTIONS = {
        navigate: (el) => navigate(el.dataset.page),
        call: (el) => {
          const fn = TANIKU_CALLS[el.dataset.fn];
          if (fn) fn(el);
        },
        "close-and-call": (el) => {
          closeModal();
          const fn = TANIKU_CALLS[el.dataset.fn];
          if (fn) fn(el);
        },
        "home-fab-open": (el) => {
          toggleHomeFab();
          const fn = TANIKU_CALLS[el.dataset.fn];
          if (fn) fn(el);
        },
        "clear-search": (el) => clearSearch(el.dataset.page),
        "open-lahan-filter": (el) => openLahanFilter(el.dataset.page),
        "print-page": () => window.print(),
        "set-auth-mode": (el) => setAuthMode(el.dataset.arg),
        "show-more": (el) => showMoreList(el.dataset.page),
        "reset-list-filter": (el) => resetListFilter(el.dataset.page),
        "set-theme-mode": (el) => setThemeModeWeb(el.dataset.arg),
        "pilih-palette": (el) => pilihPalette(el.dataset.arg),
        "open-external": (el) => openExternal(el.dataset.arg),
        "pick-backup-file": () => document.getElementById("backupFileInput").click(),
        "hapus-jual-row": (el) => hapusJualRow(el),
        "reset-penjualan": (el) => resetPenjualan(Number(el.dataset.id)),
        "pilih-musim-aktif": (el) => pilihMusimAktif(Number(el.dataset.id)),
        "buat-musim-dari-switcher": (el) => buatMusimDariSwitcher(Number(el.dataset.id)),
        "open-musim-modal": (el) => openMusimModal(Number(el.dataset.id)),
        "close-musim": (el) => closeMusim(Number(el.dataset.id)),
      };
      function runDelegatedAction(el, event) {
        const fn = TANIKU_ACTIONS[el.dataset.action];
        if (fn) fn(el, event);
      }
      if (typeof document !== "undefined") {
      document.addEventListener(
        "click",
        (e) => {
          const el = e.target.closest && e.target.closest("[data-action]");
          if (!el) return;
          if (el.closest("[data-sel-id]")) e.stopPropagation();
          runDelegatedAction(el, e);
        },
        true,
      );
      document.addEventListener("keydown", (e) => {
        if (e.key !== "Enter" && e.key !== " ") return;
        const el = e.target.closest && e.target.closest("[data-action]");
        if (!el) return;
        const tag = el.tagName;
        if (tag === "BUTTON" || tag === "A" || tag === "INPUT" || tag === "SELECT" || tag === "TEXTAREA") return;
        e.preventDefault();
        runDelegatedAction(el, e);
      });

      const TANIKU_CHANGE_CALLS = {
        updateAktivitasLain: (el) => updateAktivitasLain(el),
        updateSaprotanLain: (el) => updateSaprotanLain(el),
        updateAktivitasSaprotan: (el) => updateAktivitasSaprotan(el),
        syncSaleUnits: (el) => syncSaleUnits(el),
        syncSaleRowUnit: (el) => syncSaleRowUnit(el),
        syncSaleDates: (el) => syncSaleDates(el),
        toggleSaleFields: (el) => toggleSaleFields(el),
      };
      const TANIKU_INPUT_CALLS = {
        updateJualSummary: (el) => updateJualSummary(el),
        updateAktivitasSaprotan: (el) => updateAktivitasSaprotan(el),
      };
      const TANIKU_CHANGES = {
        "call-change": (el) => {
          const fn = TANIKU_CHANGE_CALLS[el.dataset.fn];
          if (fn) fn(el);
        },
        "set-filter-lahan": (el) => setFilterLahan(el.dataset.page, el.value),
        "set-komoditas-filter": (el) => setKomoditasFilter(el.dataset.page, el.value),
        "set-date-filter": (el) => setDateFilter(el.dataset.page, el.dataset.which, el.value),
        "set-lahan-filter": (el) => setLahanFilter(el.dataset.arg, el.value),
        "set-saprotan-filter": (el) => setSaprotanFilter(el.dataset.arg, el.value),
        "laporan-musim": (el) => {
          const area = document.getElementById("laporanPrintArea");
          if (area) area._selectedMusimId = parseInt(el.value);
          kvSet("taniku_report_musim", el.value);
          renderLaporan();
        },
        "musim-komoditas-lainnya": (el) => {
          const wrap = document.getElementById("komoditasLainnyaWrap");
          if (wrap) wrap.classList.toggle("hidden", el.value !== "Lainnya");
        },
        "handle-backup-file": (el) => handleBackupFile(el),
      };
      const TANIKU_INPUTS = {
        "set-search": (el) => setSearch(el.dataset.page, el.value),
        "call-input": (el) => {
          const fn = TANIKU_INPUT_CALLS[el.dataset.fn];
          if (fn) fn(el);
        },
        "set-lahan-filter": (el) => setLahanFilter(el.dataset.arg, el.value),
      };
      document.addEventListener("change", (e) => {
        const el = e.target.closest && e.target.closest("[data-change]");
        if (!el) return;
        const fn = TANIKU_CHANGES[el.dataset.change];
        if (fn) fn(el, e);
      });
      document.addEventListener("input", (e) => {
        const el = e.target.closest && e.target.closest("[data-input]");
        if (!el) return;
        const fn = TANIKU_INPUTS[el.dataset.input];
        if (fn) fn(el, e);
      });

      function delegatedFormId(form) {
        const v = form.dataset.id;
        return v && v !== "null" ? Number(v) : null;
      }
      const TANIKU_FORMS = {
        "save-lahan": (e, form) => saveLahan(e, delegatedFormId(form)),
        "save-musim": (e, form) => saveMusim(e, Number(form.dataset.id)),
        "save-aktivitas": (e, form) => saveAktivitas(e, delegatedFormId(form)),
        "save-panen": (e, form) => savePanen(e, delegatedFormId(form)),
        "save-saprotan": (e, form) => saveSaprotan(e, delegatedFormId(form)),
        "submit-auth": (e) => submitAuth(e),
        "submit-reset": (e) => submitReset(e),
        "submit-change-password": (e) => submitChangePassword(e),
        "submit-change-email": (e) => submitChangeEmail(e),
        "submit-delete-account": (e) => submitDeleteAccount(e),
        "forgot-password": (e) => forgotPassword(e),
        "close-only": (e) => {
          e.preventDefault();
          closeModal();
        },
      };
      document.addEventListener("submit", (e) => {
        const form = e.target;
        if (!form || !form.dataset || !form.dataset.form) return;
        const fn = TANIKU_FORMS[form.dataset.form];
        if (fn) fn(e, form);
      });
      }
