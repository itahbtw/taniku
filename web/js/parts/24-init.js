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
