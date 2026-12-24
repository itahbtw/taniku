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

