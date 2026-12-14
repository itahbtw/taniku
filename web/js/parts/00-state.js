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

