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
        openForgotModal: () => openForgotModal(),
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
        "duplicate-aktivitas": (el) => duplicateAktivitas(Number(el.dataset.id)),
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
