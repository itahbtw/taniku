      // ============ MODAL: SAPROTAN ============
      const SAPROTAN_KATEGORI = ["Pupuk", "Pestisida", "Benih", "Alat", "Lainnya"];
      const SAPROTAN_SATUAN = ["kg", "batang", "biji", "liter", "karung", "roll", "unit", "ton", "gram"];
      // Waktu lengkap agar urutan "terakhir diubah" tidak seri dalam satu hari.
      const nowStamp = () => new Date().toISOString();
      function openSaprotanFilter() {
        const f = state.saprotanFilter;
        const kategoriSet = [
          ...new Set([
            ...SAPROTAN_KATEGORI.slice(0, 4),
            ...getSaprotanList().map((s) => s.kategori).filter(Boolean),
          ]),
        ];
        openModal(
          "Filter Saprotan",
          `
    <form data-form="close-only">
      <div class="form-group">
        <label class="form-label">Kategori</label>
        <select class="form-select" name="kategori" data-change="set-saprotan-filter" data-arg="kategori">
          <option value="" ${f.kategori === "" ? "selected" : ""}>Semua</option>
          ${kategoriSet.map((k) => `<option value="${escapeHtml(k)}" ${f.kategori === k ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
        </select>
      </div>
      <div class="form-group">
        <label class="form-label">Stok</label>
        <select class="form-select" name="stok" data-change="set-saprotan-filter" data-arg="stok">
          <option value="" ${f.stok === "" ? "selected" : ""}>Semua</option>
          <option value="menipis" ${f.stok === "menipis" ? "selected" : ""}>Menipis</option>
          <option value="habis" ${f.stok === "habis" ? "selected" : ""}>Habis</option>
        </select>
      </div>
      <div style="display:flex; gap:8px; margin-top:16px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="resetSaprotanFilter">Reset filter</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Tutup</button>
      </div>
    </form>`,
        );
      }
      function setSaprotanFilter(part, value) {
        state.saprotanFilter[part] = value || "";
        state.listLimit.saprotan = 50;
        renderSaprotan();
        openSaprotanFilter();
      }
      function resetSaprotanFilter() {
        state.saprotanFilter = { kategori: "", stok: "" };
        state.listLimit.saprotan = 50;
        renderSaprotan();
        openSaprotanFilter();
      }
      function updateSaprotanLain() {
        const k = document.querySelector('#modalContent select[name="kategori"]');
        const kw = document.getElementById("sapKategoriLainWrap");
        if (kw && k) kw.style.display = k.value === "Lainnya" ? "" : "none";
        const s = document.querySelector('#modalContent select[name="satuan"]');
        const sw = document.getElementById("sapSatuanLainWrap");
        if (sw && s) sw.style.display = s.value === "Lainnya" ? "" : "none";
      }
      function openSaprotanModal(editId = null) {
        const row = editId ? getSaprotanList().find((x) => x.id === editId) : null;
        if (editId && !row) {
          showToast("Saprotan tidak ditemukan", "error");
          return;
        }
        const existingKategori = row ? String(row.kategori || "") : "";
        const kategoriLainValue =
          existingKategori && !SAPROTAN_KATEGORI.includes(existingKategori)
            ? existingKategori
            : "";
        const selectedKategori = kategoriLainValue
          ? "Lainnya"
          : existingKategori || "Pupuk";
        const existingSatuan = row ? String(row.satuan || "") : "";
        const satuanLainValue =
          existingSatuan && !SAPROTAN_SATUAN.includes(existingSatuan)
            ? existingSatuan
            : "";
        const selectedSatuan = satuanLainValue ? "Lainnya" : existingSatuan || "kg";
        const stokSection =
          !row && getSaprotanList().length > 0
            ? `<div class="form-section-title">Tambah stok item lama</div>
      <div class="form-group">
        <label class="form-label">Item</label>
        <select class="form-select" id="stokItemId">
          <option value="">— pilih item —</option>
          ${getSaprotanList().map((s) => `<option value="${s.id}">${escapeHtml(s.nama)} · ${formatAngka(stokEfektifSaprotan(s))} ${escapeHtml(s.satuan)}</option>`).join("")}
        </select>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Jumlah masuk</label>
          <input class="form-input" id="stokMasukQty" type="number" inputmode="decimal" min="0.1" step="0.1" placeholder="0">
        </div>
        <div class="form-group">
          <label class="form-label">Harga beli</label>
          <input class="form-input" id="stokMasukHarga" type="number" inputmode="numeric" min="0" step="1" placeholder="Opsional">
        </div>
      </div>
      <button type="button" class="btn btn-outline" style="width:100%;" data-action="call" data-fn="tambahStokItemLama">Tambah stok</button>
      <div class="form-section-title" style="margin-top:16px;">Atau buat item baru</div>`
            : "";
        openModal(
          row ? "Edit Saprotan" : "Tambah Saprotan",
          `
    <form data-form="save-saprotan" data-id="${editId || "null"}">
      ${stokSection}      <div class="form-group">
        <label class="form-label">Nama *</label>
        <input class="form-input" name="nama" required maxlength="80" value="${row ? escapeHtml(row.nama) : ""}" placeholder="Contoh: Pupuk Urea">
      </div>
      <div class="form-group">
        <label class="form-label">Kategori</label>
        <select class="form-select" name="kategori" data-change="call-change" data-fn="updateSaprotanLain">
          ${SAPROTAN_KATEGORI.map((k) => `<option ${k === selectedKategori ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
        </select>
        <div class="form-group" id="sapKategoriLainWrap" style="display:${selectedKategori === "Lainnya" ? "" : "none"};margin-top:8px;">
          <input class="form-input" name="kategoriLain" maxlength="60" value="${escapeHtml(kategoriLainValue)}" placeholder="Contoh: Bahan bakar">
        </div>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Satuan *</label>
          <select class="form-select" name="satuan" data-change="call-change" data-fn="updateSaprotanLain">
            ${[...SAPROTAN_SATUAN, "Lainnya"].map((s) => `<option ${s === selectedSatuan ? "selected" : ""}>${escapeHtml(s)}</option>`).join("")}
          </select>
          <div class="form-group" id="sapSatuanLainWrap" style="display:${selectedSatuan === "Lainnya" ? "" : "none"};margin-top:8px;">
            <input class="form-input" name="satuanLain" maxlength="30" value="${escapeHtml(satuanLainValue)}" placeholder="Contoh: sak">
          </div>
        </div>
        <div class="form-group">
          <label class="form-label">Harga</label>
          <input class="form-input" name="harga" type="number" inputmode="numeric" min="0" step="1" value="${row ? row.harga : ""}" placeholder="2500">
        </div>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Stok</label>
          <input class="form-input" name="stok" type="number" inputmode="decimal" min="0" step="0.1" value="${row ? stokEfektifSaprotan(row) : ""}">
        </div>
        <div class="form-group">
          <label class="form-label">Stok minimum</label>
          <input class="form-input" name="stokMin" type="number" inputmode="decimal" min="0" step="0.1" value="${row ? row.stokMin : ""}">
        </div>
      </div>
      <div style="display:flex; gap:8px; margin-top:16px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">Batal</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Simpan</button>
      </div>
    </form>`,
        );
        tambahTombolHapusHeader(editId, deleteSaprotan);
        updateSaprotanLain();
      }
      function catatPergerakanStok(row, delta, harga) {
        if (!delta) return;
        if (!Array.isArray(state.data.riwayatStok)) state.data.riwayatStok = [];
        state.data.riwayatStok.push({
          id: nextId("riwayatStok"),
          saprotanId: row.id,
          nama: row.nama,
          kategori: row.kategori,
          tanggal: today(),
          jenis: delta > 0 ? "masuk" : "koreksi",
          jumlah: delta,
          satuan: row.satuan,
          hargaSatuan: harga,
          totalHarga: delta * harga,
        });
      }
      function saveSaprotan(e, editId) {
        e.preventDefault();
        const fd = new FormData(e.target);
        const nama = String(fd.get("nama") || "").trim();
        let kategori = String(fd.get("kategori") || "").trim();
        if (kategori === "Lainnya") {
          kategori = String(fd.get("kategoriLain") || "").trim() || "Lainnya";
        }
        let satuan = String(fd.get("satuan") || "").trim();
        if (satuan === "Lainnya") {
          satuan = String(fd.get("satuanLain") || "").trim();
        }
        const stok = parseFloat(fd.get("stok")) || 0;
        const stokMin = parseFloat(fd.get("stokMin")) || 0;
        const harga = parseFloat(fd.get("harga")) || 0;
        if (
          !nama ||
          !satuan ||
          !Number.isFinite(stok) ||
          stok < 0 ||
          !Number.isFinite(stokMin) ||
          stokMin < 0 ||
          !Number.isFinite(harga) ||
          harga < 0
        ) {
          showToast("Lengkapi data dengan benar", "error");
          return;
        }
        if (
          getSaprotanList().some(
            (x) =>
              x.id !== (editId || 0) &&
              String(x.nama || "").toLowerCase() === nama.toLowerCase(),
          )
        ) {
          showToast("Nama saprotan sudah ada", "error");
          return;
        }
        if (editId) {
          const row = getSaprotanList().find((x) => x.id === editId);
          if (!row) {
            showToast("Saprotan tidak ditemukan", "error");
            return;
          }
          const efektifSebelumnya = stokEfektifSaprotan(row);
          const dasarLama =
            row.stokDasar != null ? Number(row.stokDasar) || 0 : Number(row.stok) || 0;
          const dasar = stok + saprotanUsageOf(editId);
          row.nama = nama;
          row.kategori = kategori;
          row.satuan = satuan;
          row.stok = dasar;
          row.stokDasar = dasar;
          row.stokKapasitas =
            stok !== efektifSebelumnya
              ? stok
              : row.stokKapasitas != null
                ? Number(row.stokKapasitas) || 0
                : dasarLama;
          row.stokMin = stokMin;
          row.harga = harga;
          row.updatedAt = nowStamp();
          catatPergerakanStok(row, stok - efektifSebelumnya, harga);
        } else {
          const baru = {
            id: nextId("saprotan"),
            nama,
            kategori,
            satuan,
            stok,
            stokDasar: stok,
            stokKapasitas: stok,
            stokMin,
            harga,
            createdAt: nowStamp(),
            updatedAt: nowStamp(),
          };
          state.data.saprotan.push(baru);
          if (stok > 0) catatPergerakanStok(baru, stok, harga);
        }
        saveData();
        closeModal();
        renderSaprotan();
        renderHome();
        showToast(editId ? "Saprotan diperbarui" : "Saprotan tersimpan", "success");
      }
      function tambahStokItemLama() {
        const id = Number(document.getElementById("stokItemId")?.value || 0);
        const qty = parseFloat(document.getElementById("stokMasukQty")?.value) || 0;
        const harga = parseFloat(document.getElementById("stokMasukHarga")?.value) || 0;
        const row = getSaprotanList().find((x) => x.id === id);
        if (!row) {
          showToast("Pilih item dulu", "error");
          return;
        }
        if (!(qty > 0)) {
          showToast("Jumlah masuk harus > 0", "error");
          return;
        }
        const dasar =
          row.stokDasar != null ? Number(row.stokDasar) || 0 : Number(row.stok) || 0;
        row.stokDasar = dasar + qty;
        row.stok = row.stokDasar;
        row.stokKapasitas = row.stokDasar - saprotanUsageOf(row.id);
        if (harga > 0) row.harga = harga;
        row.updatedAt = nowStamp();
        catatPergerakanStok(row, qty, harga > 0 ? harga : Number(row.harga) || 0);
        saveData();
        closeModal();
        renderSaprotan();
        renderHome();
        showToast("Stok ditambahkan", "success");
      }
      function editSaprotan(id) {
        openSaprotanModal(id);
      }
      function deleteSaprotan(id) {
        const row = getSaprotanList().find((x) => x.id === id);
        if (!row) return;
        const tertaut = state.data.aktivitas.filter(
          (a) => Number(a.saprotanId) === id,
        ).length;
        confirmAction({
          title: "Hapus Saprotan?",
          message:
            'Hapus "' +
            row.nama +
            '" dari daftar stok?' +
            (tertaut > 0
              ? "\n\n" + tertaut + " aktivitas tercatat memakai saprotan ini; riwayat aktivitasnya tetap ada."
              : ""),
          confirmText: "Hapus",
          onConfirm() {
            state.data.saprotan = state.data.saprotan.filter((x) => x.id !== id);
            state.data.riwayatStok = (state.data.riwayatStok || []).filter(
              (r) => Number(r.saprotanId) !== id,
            );
            saveData();
            renderSaprotan();
            renderHome();
            renderAktivitas();
            renderLaporan();
            showToast("Saprotan dihapus", "success");
          },
        });
      }

