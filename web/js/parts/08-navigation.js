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

