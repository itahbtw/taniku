      // ============ MODAL: AKTIVITAS ============
      function openAktivitasModal(editId = null) {
        const a = editId
          ? state.data.aktivitas.find((x) => x.id === editId)
          : null;
        if (editId && !a) {
          showToast("Aktivitas tidak ditemukan", "error");
          return;
        }
        let activeMusimList = state.data.musimTanam.filter(
          (m) =>
            getLahanList().some((l) => l.id === m.lahanId) &&
            m.status === "aktif",
        );
        if (a && !activeMusimList.some((m) => m.id === a.musimId)) {
          const mEdit = getMusimById(a.musimId);
          if (mEdit) activeMusimList = [mEdit, ...activeMusimList];
        }
        if (activeMusimList.length === 0) {
          showToast(
            getLahanList().length
              ? "Buat musim tanam dulu di menu Lahan"
              : "Tambahkan lahan dan musim tanam dulu di menu Lahan",
            "error",
          );
          return;
        }
        const jenisList = [
          "Pemupukan",
          "Penyiangan",
          "Penyemprotan",
          "Pengairan",
          "Penanaman",
          "Lainnya",
        ];
        const kategoriList = [
          "Benih",
          "Pupuk",
          "Pestisida",
          "Tenaga kerja",
          "Alat",
          "Transportasi",
          "Lainnya",
        ];
        const satuanList = ["kg", "batang", "biji", "liter", "hari", "kali", "unit", "ton"];
        const existingSatuan = a ? String(a.satuan || "") : "";
        const satuanLainValue =
          existingSatuan && !satuanList.includes(existingSatuan)
            ? existingSatuan
            : "";
        const selectedSatuan = satuanLainValue
          ? "Lainnya"
          : existingSatuan || satuanList[0];
        const jenisLainValue =
          a && a.jenis !== "Lainnya" && !jenisList.includes(a.jenis)
            ? a.jenis
            : "";
        const kategoriLainValue =
          a && a.kategori !== "Lainnya" && !kategoriList.includes(a.kategori)
            ? a.kategori
            : "";
        const selectedJenis = jenisLainValue
          ? "Lainnya"
          : a
            ? a.jenis
            : jenisList[0];
        const selectedKategori = kategoriLainValue
          ? "Lainnya"
          : a
            ? a.kategori
            : kategoriList[0];
        const jenisEfektifInit =
          selectedJenis === "Lainnya" ? jenisLainValue : selectedJenis;
        const saprotanRelevan = saprotanUntukJenis(jenisEfektifInit);
        openModal(
          a ? "Edit Aktivitas" : "Catat Aktivitas",
          `
    <form data-form="save-aktivitas" data-id="${editId || "null"}">
      <div class="form-group">
        <label class="form-label">Lahan & Musim *</label>
        <select class="form-select" name="musimId" required>
          ${activeMusimList
            .map((m) => {
              const l = getLahanById(m.lahanId);
              return `<option value="${m.id}" ${a && a.musimId === m.id ? "selected" : ""}>${escapeHtml(m.komoditas)} · ${l ? escapeHtml(l.nama) : "-"}</option>`;
            })
            .join("")}
        </select>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Jenis Aktivitas *</label>
          <select class="form-select" name="jenis" required data-change="call-change" data-fn="updateAktivitasLain">
            ${jenisList.map((j) => `<option ${j === selectedJenis ? "selected" : ""}>${escapeHtml(j)}</option>`).join("")}
          </select>
          <div class="form-group" id="jenisLainWrap" style="display:${selectedJenis === "Lainnya" ? "" : "none"};margin-top:8px;">
            <input class="form-input" name="jenisLain" maxlength="60" value="${escapeHtml(jenisLainValue)}" placeholder="Tulis jenis aktivitas">
          </div>
        </div>
        <div class="form-group">
          <label class="form-label">Tanggal *</label>
          <input class="form-input" name="tanggal" type="date" required value="${a ? a.tanggal : today()}" max="${today()}">
        </div>
      </div>
      <div class="form-group" id="saprotanWrap" style="display:${saprotanRelevan.length ? "" : "none"};">
        <label class="form-label">Saprotan (dari stok)</label>
        <select class="form-select" name="saprotanId" data-change="call-change" data-fn="updateAktivitasSaprotan">
          <option value="0">Tidak pakai stok</option>
          ${saprotanRelevan.map((s) => `<option value="${s.id}" ${a && Number(a.saprotanId) === s.id ? "selected" : ""}>${escapeHtml(s.nama)} — stok ${formatAngka(stokTersediaUntukItem(s, a))} ${escapeHtml(s.satuan)}</option>`).join("")}
        </select>
      </div>
      <div class="form-row">
        <div class="form-group" id="saranaGroup">
          <label class="form-label">Sarana</label>
          <input class="form-input" name="sarana" value="${a ? escapeHtml(a.sarana) : ""}" placeholder="Pupuk Urea">
        </div>
        <div class="form-group">
          <label class="form-label">Jumlah</label>
          <input class="form-input" name="jumlah" type="number" inputmode="decimal" min="0" step="0.1" data-input="call-input" data-fn="updateAktivitasSaprotan" value="${a && a.jumlah ? a.jumlah : ""}" placeholder="25">
        </div>
      </div>
      <div id="stokInfo" class="form-hint" style="display:none;margin-top:4px;"></div>
      <div class="form-row" id="satuanKategoriRow">
        <div class="form-group">
          <label class="form-label">Satuan</label>
          <select class="form-select" name="satuan" data-change="call-change" data-fn="updateAktivitasLain">
            ${[...satuanList, "Lainnya"].map((s) => `<option ${s === selectedSatuan ? "selected" : ""}>${escapeHtml(s)}</option>`).join("")}
          </select>
          <div class="form-group" id="satuanLainWrap" style="display:${selectedSatuan === "Lainnya" ? "" : "none"};margin-top:8px;">
            <input class="form-input" name="satuanLain" maxlength="30" value="${escapeHtml(satuanLainValue)}" placeholder="Tulis satuan">
          </div>
        </div>
        <div class="form-group" id="kategoriGroup">
          <label class="form-label">Kategori Biaya *</label>
          <select class="form-select" name="kategori" required data-change="call-change" data-fn="updateAktivitasLain">
            ${kategoriList.map((k) => `<option ${k === selectedKategori ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
          </select>
          <div class="form-group" id="kategoriLainWrap" style="display:${selectedKategori === "Lainnya" ? "" : "none"};margin-top:8px;">
            <input class="form-input" name="kategoriLain" maxlength="60" value="${escapeHtml(kategoriLainValue)}" placeholder="Tulis kategori biaya">
          </div>
        </div>
      </div>
      <div class="form-group">
        <label class="form-label" id="nominalLabel">Biaya (Rp)</label>
        <input class="form-input" name="nominal" type="number" inputmode="numeric" min="0" step="1" value="${a ? a.nominal : ""}" placeholder="150000">
      </div>
      <div class="form-group">
        <label class="form-label">Catatan</label>
        <textarea class="form-textarea" name="catatan" placeholder="Opsional">${a ? escapeHtml(a.catatan) : ""}</textarea>
      </div>
      <div style="display:flex; gap:8px; margin-top:16px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">Batal</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Simpan</button>
      </div>
    </form>`,
        );
        document.getElementById("modalContent").dataset.aktEdit = editId ? "1" : "";
        document.getElementById("modalContent").dataset.aktEditId = editId || "";
        updateAktivitasLain();
        tambahTombolHapusHeader(editId, deleteAktivitas);
      }

      function updateAktivitasLain() {
        const jenis = document.querySelector('#modalContent select[name="jenis"]');
        const jenisWrap = document.getElementById("jenisLainWrap");
        if (jenisWrap && jenis) {
          jenisWrap.style.display = jenis.value === "Lainnya" ? "" : "none";
        }
        const kategori = document.querySelector(
          '#modalContent select[name="kategori"]',
        );
        const kategoriWrap = document.getElementById("kategoriLainWrap");
        if (kategoriWrap && kategori) {
          kategoriWrap.style.display = kategori.value === "Lainnya" ? "" : "none";
        }
        const satuan = document.querySelector('#modalContent select[name="satuan"]');
        const satuanWrap = document.getElementById("satuanLainWrap");
        if (satuanWrap && satuan) {
          satuanWrap.style.display = satuan.value === "Lainnya" ? "" : "none";
        }
        updateAktivitasSaprotan(
          document.getElementById("modalContent")?.dataset.aktEdit === "1",
        );
      }

      function updateAktivitasSaprotan(isEdit) {
        const q = (n) => document.querySelector('#modalContent [name="' + n + '"]');
        const sapSel = q("saprotanId");
        const sapId = sapSel ? parseInt(sapSel.value || "0", 10) || 0 : 0;
        const saranaIn = q("sarana");
        const jumlahIn = q("jumlah");
        const satuanSel = q("satuan");
        const satuanLainIn = q("satuanLain");
        const kategoriSel = q("kategori");
        const nominalLabel = document.getElementById("nominalLabel");
        const stokInfo = document.getElementById("stokInfo");
        const saranaGroup = document.getElementById("saranaGroup");
        const rowSK = document.getElementById("satuanKategoriRow");
        const item = sapId ? getSaprotanList().find((x) => x.id === sapId) : null;
        const jenisSel = q("jenis");
        const jenisLainIn = q("jenisLain");
        const jenisEfektif =
          jenisSel && jenisSel.value === "Lainnya"
            ? String(jenisLainIn ? jenisLainIn.value : "").trim()
            : jenisSel
              ? jenisSel.value
              : "";
        const isTK =
          saranaIn &&
          (/tenaga kerja/i.test(saranaIn.value) ||
            saranaIn.value.trim().toLowerCase() === "tenaga");
        if (item) {
          if (saranaIn) saranaIn.value = item.nama;
          if (satuanSel) {
            const known = ["kg", "batang", "biji", "liter", "hari", "kali", "unit", "ton"];
            satuanSel.value = known.includes(item.satuan) ? item.satuan : "Lainnya";
            const sw = document.getElementById("satuanLainWrap");
            if (sw) sw.style.display = satuanSel.value === "Lainnya" ? "" : "none";
            if (satuanLainIn && satuanSel.value === "Lainnya") satuanLainIn.value = item.satuan;
          }
          if (kategoriSel) {
            const knownKat = ["Benih", "Pupuk", "Pestisida", "Tenaga kerja", "Alat", "Transportasi", "Lainnya"];
            kategoriSel.value = knownKat.includes(item.kategori) ? item.kategori : "Lainnya";
            const kw = document.getElementById("kategoriLainWrap");
            if (kw) kw.style.display = kategoriSel.value === "Lainnya" ? "" : "none";
            const kIn = q("kategoriLain");
            if (kIn && kategoriSel.value === "Lainnya") kIn.value = item.kategori;
          }
        }
        const sapOn = !!item;
        if (saranaGroup) saranaGroup.style.display = sapOn ? "none" : "";
        if (rowSK) rowSK.style.display = sapOn ? "none" : "";
        if (kategoriSel && !sapOn) {
          const mapped = ["Pemupukan", "Penyemprotan", "Penyiangan", "Penanaman", "Pengairan"].includes(jenisEfektif);
          if (!isEdit && (isTK || mapped)) {
            kategoriSel.disabled = true;
            kategoriSel.value = isTK ? "Tenaga kerja" : kategoriDefaultUntukJenis(jenisEfektif);
            const kw = document.getElementById("kategoriLainWrap");
            if (kw) kw.style.display = "none";
          } else {
            kategoriSel.disabled = false;
          }
        }
        if (nominalLabel) {
          nominalLabel.textContent = sapOn
            ? "Upah tenaga kerja (Rp) — opsional"
            : isTK
              ? "Upah tenaga kerja (Rp) — isi 0 bila tenaga sendiri"
              : "Biaya (Rp) — isi 0 bila tanpa biaya";
        }
        if (stokInfo) {
          if (item) {
            const editIdDataset =
              document.getElementById("modalContent")?.dataset.aktEditId;
            const existingRec = editIdDataset
              ? state.data.aktivitas.find((x) => x.id === Number(editIdDataset))
              : null;
            const avail = stokTersediaUntukItem(item, existingRec);
            const jum = jumlahIn ? parseFloat(jumlahIn.value) || 0 : 0;
            const lewat = jum > avail && jum > 0;
            stokInfo.textContent =
              "Stok tersedia: " + formatAngka(avail) + " " + item.satuan +
              (lewat ? " — jumlah melebihi stok!" : "");
            stokInfo.style.color = lewat ? "var(--danger)" : "var(--text-muted)";
            stokInfo.style.display = "";
          } else {
            stokInfo.style.display = "none";
          }
        }
      }

      function saveAktivitas(e, editId, fieldOverride = null) {
        if (e && e.preventDefault) e.preventDefault();
        const get = (key) =>
          fieldOverride ? fieldOverride[key] : new FormData(e.target).get(key);
        const fd = { get };
        let jenis = String(fd.get("jenis") || "").trim();
        let kategori = String(fd.get("kategori") || "").trim();
        if (jenis === "Lainnya") jenis = String(fd.get("jenisLain") || "").trim();
        if (kategori === "Lainnya") {
          kategori = String(fd.get("kategoriLain") || "").trim();
        }
        let satuan = String(fd.get("satuan") || "").trim();
        if (satuan === "Lainnya") {
          satuan = String(fd.get("satuanLain") || "").trim();
        }
        const sapId = parseInt(fd.get("saprotanId") || "0", 10) || 0;
        const sapItem = sapId ? getSaprotanList().find((x) => x.id === sapId) : null;
        const saranaText = String(fd.get("sarana") || "").trim();
        if (sapItem) {
          kategori = sapItem.kategori || kategori;
          satuan = sapItem.satuan || satuan;
        } else if (!editId) {
          const tk =
            /tenaga kerja/i.test(saranaText) ||
            saranaText.toLowerCase() === "tenaga";
          if (tk) kategori = "Tenaga kerja";
          else if (["Pemupukan", "Penyemprotan", "Penyiangan", "Penanaman", "Pengairan"].includes(jenis)) {
            kategori = kategoriDefaultUntukJenis(jenis);
          }
        }
        const data = {
          musimId: parseInt(fd.get("musimId")),
          tanggal: fd.get("tanggal"),
          jenis: jenis,
          sarana: sapItem ? sapItem.nama : String(fd.get("sarana") || "").trim(),
          jumlah: parseFloat(fd.get("jumlah")) || 0,
          satuan: satuan,
          kategori: kategori,
          nominal: parseFloat(fd.get("nominal")),
          catatan: String(fd.get("catatan") || "").trim(),
          saprotanId: sapItem ? sapId : 0,
          saprotanJumlah: sapItem ? parseFloat(fd.get("jumlah")) || 0 : 0,
        };
        if (!data.jenis || !data.kategori) {
          showToast("Isi jenis dan kategori aktivitas", "error");
          return;
        }
        if (data.jumlah > 0 && !data.satuan) {
          showToast("Isi satuan untuk jumlah tersebut", "error");
          return;
        }
        if (!Number.isFinite(data.nominal) || data.nominal < 0) {
          showToast("Biaya tidak boleh negatif", "error");
          return;
        }
        if (data.tanggal > today()) {
          showToast("Tanggal tidak boleh masa depan", "error");
          return;
        }
        if (editId) {
          const a = state.data.aktivitas.find((x) => x.id === editId);
          if (!a) {
            showToast("Aktivitas tidak ditemukan", "error");
            return;
          }
          Object.assign(a, data);
        } else {
          state.data.aktivitas.push({ id: nextId("aktivitas"), ...data });
        }
        const musim = getMusimById(data.musimId);
        const diLuarMusim =
          musim &&
          ((musim.tglMulai && data.tanggal < musim.tglMulai) ||
            (musim.tglSelesai && data.tanggal > musim.tglSelesai));
        saveData();
        closeModal();
        renderHome();
        renderAktivitas();
        renderLaporan();
        showToast(
          editId ? "Aktivitas diperbarui" : "Aktivitas tersimpan",
          "success",
        );
        if (diLuarMusim) {
          setTimeout(
            () => showToast("Perhatian: tanggal di luar rentang musim tanam", "error"),
            2600,
          );
        }
      }
      function editAktivitas(id) {
        openAktivitasModal(id);
      }
      function deleteAktivitas(id) {
        const a = state.data.aktivitas.find((x) => x.id === id);
        if (!a) return;
        const m = getMusimById(a.musimId);
        const l = m ? getLahanById(m.lahanId) : null;
        const pesan =
          'Hapus aktivitas "' +
          a.jenis +
          '"' +
          (l ? " di " + l.nama : "") +
          "? Tindakan ini tidak bisa dibatalkan.";
        confirmAction({
          title: "Hapus Aktivitas?",
          message: pesan,
          confirmText: "Hapus Aktivitas",
          onConfirm() {
            const backup = clone(a);
            state.data.aktivitas = state.data.aktivitas.filter(
              (x) => x.id !== id,
            );
            saveData();
            renderHome();
            renderAktivitas();
            renderLaporan();
            showToast("Aktivitas dihapus", "success", {
              label: "Urungkan",
              callback() {
                if (!state.data.aktivitas.some((x) => x.id === backup.id)) {
                  state.data.aktivitas.push(backup);
                }
                saveData();
                renderHome();
                renderAktivitas();
                renderLaporan();
                showToast("Aktivitas dipulihkan", "success");
              },
            });
          },
        });
      }

