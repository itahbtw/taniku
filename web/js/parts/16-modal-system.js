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

