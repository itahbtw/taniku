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

