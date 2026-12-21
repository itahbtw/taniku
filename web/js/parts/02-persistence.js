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

