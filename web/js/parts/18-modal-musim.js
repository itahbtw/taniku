      // ============ MODAL: MUSIM ============
      function openMusimModal(lahanId) {
        const l = getLahanById(lahanId);
        if (!l) return;
        openModal(
          "Buat Musim Tanam",
          `
    <form onsubmit="saveMusim(event, ${lahanId})">
      <div class="form-group">
        <label class="form-label">Lahan</label>
        <input class="form-input" value="${escapeHtml(l.nama)}" disabled>
      </div>
      <div class="form-group">
        <label class="form-label">Komoditas *</label>
        <select class="form-input form-select" name="komoditas" required
                onchange="document.getElementById('komoditasLainnyaWrap').classList.toggle('hidden', this.value !== 'Lainnya')">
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

