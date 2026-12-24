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

