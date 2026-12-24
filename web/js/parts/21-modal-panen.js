      // ============ MODAL: PANEN ============
      // Satuan yang dikenal; satuan lain tetap didukung.
      const SATUAN_PANEN = ["kg", "ton", "kuintal", "ikat"];
      function openPanenModal(editId = null) {
        const p = editId ? state.data.panen.find((x) => x.id === editId) : null;
        if (editId && !p) {
          showToast("Data panen tidak ditemukan", "error");
          return;
        }
        let activeMusimList = state.data.musimTanam.filter(
          (m) =>
            getLahanList().some((l) => l.id === m.lahanId) &&
            m.status === "aktif",
        );
        if (p && !activeMusimList.some((m) => m.id === p.musimId)) {
          const mEdit = getMusimById(p.musimId);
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
        const satuanList = SATUAN_PANEN.slice();
        const selectedSatuan = p ? p.satuan : satuanList[0];
        if (p && !satuanList.includes(selectedSatuan))
          satuanList.push(selectedSatuan);
        const sales = p ? salesOf(p) : [];
        const hasSales = sales.length > 0;
        const perSatuanAwal = hasSales ? terjualPerSatuan(p) : {};
        const totalQtyLabel =
          Object.keys(perSatuanAwal).length > 0
            ? Object.entries(perSatuanAwal)
                .map(([u, v]) => v.toLocaleString("id-ID") + " " + u)
                .join(" + ")
            : "0 " + selectedSatuan;
        const totalRupiahAwal = hasSales ? pendapatanOf(p) : 0;
        const sisaAwal = p ? sisaOf(p) : 0;
        const saleRowsHtml = sales
          .map(
            (s) =>
              `<div class="jual-row" data-sale-id="${s.id != null ? s.id : ""}">${saleRowMarkup(s, selectedSatuan, p.tglPanen)}</div>`,
          )
          .join("");
        const summaryHtml = `
      <div class="jual-summary">
        <div class="jual-summary-row"><span>Total kuantitas</span><b id="jualTotalQty">${escapeHtml(totalQtyLabel)}</b></div>
        <div class="jual-summary-row"><span>Total penjualan</span><b id="jualTotalValue">${formatRupiah(totalRupiahAwal)}</b></div>
        <div class="jual-summary-row"><span>Sisa setelah dijual</span><b id="jualSisa">${sisaAwal.toLocaleString("id-ID")} ${escapeHtml(selectedSatuan)}</b></div>
        <div id="jualWarning" class="jual-warning hidden">Total kuantitas melebihi hasil panen.</div>
      </div>`;
        openModal(
          p ? "Edit Panen & Penjualan" : "Catat Panen & Penjualan",
          `
    <form data-form="save-panen" data-id="${editId || "null"}" id="panenForm">
      <div class="form-group">
        <label class="form-label">Lahan & Musim *</label>
        <select class="form-select" name="musimId" required>
          ${activeMusimList
            .map((m) => {
              const l = getLahanById(m.lahanId);
              return `<option value="${m.id}" ${p && p.musimId === m.id ? "selected" : ""}>${escapeHtml(m.komoditas)} · ${l ? escapeHtml(l.nama) : "-"}</option>`;
            })
            .join("")}
        </select>
      </div>
      <div class="form-section-title">Data Panen</div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Tanggal Panen *</label>
          <input class="form-input" name="tglPanen" type="date" required value="${p ? p.tglPanen : today()}" max="${today()}" data-change="call-change" data-fn="syncSaleDates">
        </div>
        <div class="form-group">
          <label class="form-label">Kuantitas *</label>
          <input class="form-input" name="kuantitas" type="number" inputmode="decimal" min="0.1" step="0.1" required value="${p ? p.kuantitas : ""}" placeholder="1000" id="panenQty" data-input="call-input" data-fn="updateJualSummary">
        </div>
      </div>
      <div class="form-group">
        <label class="form-label">Satuan *</label>
        <select class="form-select" name="satuan" required data-change="call-change" data-fn="syncSaleUnits" ${hasSales ? "disabled" : ""}>
          ${satuanList.map((s) => `<option ${s === selectedSatuan ? "selected" : ""}>${escapeHtml(s)}</option>`).join("")}
        </select>
        ${hasSales ? `<input type="hidden" name="satuan" value="${escapeHtml(selectedSatuan)}"><div class="card-sub" style="margin-top:4px;">Satuan tidak bisa diubah karena sudah ada penjualan.</div>` : ""}
      </div>
      <div class="form-section-title">Penjualan</div>
      ${
        hasSales
          ? `<div class="card-sub" style="margin-bottom:10px;">
               Sudah dijual ke ${sales.length} pembeli · total ${formatRupiah(totalRupiahAwal)}.
               Ubah rincian di bawah bila ada perubahan.
             </div>
             <div id="saleFields">
               <div id="jualRows">${saleRowsHtml}</div>
               <button type="button" class="btn btn-outline" style="width:100%;margin-bottom:12px;" data-action="call" data-fn="tambahJualRow">+ Tambah pembeli</button>
               ${summaryHtml}
               <button type="button" class="btn btn-outline" style="width:100%;margin-bottom:12px;" data-action="reset-penjualan" data-id="${p.id}">Batalkan semua penjualan</button>
             </div>`
          : `<div class="form-group">
               <label class="form-label" style="display:flex; align-items:center; gap:8px;">
                 <input type="checkbox" name="sudahDijual" id="sudahDijual" data-change="call-change" data-fn="toggleSaleFields">
                 <span>Jual sekarang / sudah dijual</span>
               </label>
               <div class="card-sub" style="margin-top:4px;">Centang untuk mencatat penjualan ke satu atau beberapa pembeli.</div>
             </div>
             <div id="saleFields" class="hidden">
               <div id="jualRows"></div>
               <button type="button" class="btn btn-outline" style="width:100%;margin-bottom:12px;" data-action="call" data-fn="tambahJualRow">+ Tambah pembeli</button>
               ${summaryHtml}
             </div>`
      }
      <div style="display:flex; gap:8px; margin-top:12px;">
        <button type="button" class="btn btn-outline" style="flex:1;" data-action="call" data-fn="closeModal">Batal</button>
        <button type="submit" class="btn btn-primary" style="flex:1;">Simpan</button>
      </div>
    </form>`,
        );
        renumberJualRows();
        updateJualSummary();
        tambahTombolHapusHeader(editId, deletePanen);
      }

      function saleRowMarkup(d, satuan, tglPanen) {
        const row = d || {};
        const satuanJual = row.satuan || satuan;
        const units = SATUAN_PANEN.slice();
        [satuan, satuanJual].forEach((u) => {
          if (u && !units.includes(u)) units.push(u);
        });
        return `
      <div class="jual-row-head">
        <span class="jual-row-title"></span>
        <button type="button" class="btn-ghost btn-sm icon-btn" data-action="hapus-jual-row" aria-label="Hapus pembeli">✕</button>
      </div>
      <div class="form-group">
        <label class="form-label">Pembeli *</label>
        <input class="form-input" name="pembeli[]" value="${escapeHtml(row.pembeli || "")}" placeholder="Nama pembeli / pengepul" required>
      </div>
      <div class="form-row">
        <div class="form-group">
          <label class="form-label">Tanggal Jual *</label>
          <input class="form-input" name="tglJual[]" type="date" value="${row.tglJual || today()}" min="${tglPanen || ""}" max="${today()}" required>
        </div>
        <div class="form-group">
          <label class="form-label">Kuantitas *</label>
          <input class="form-input" name="kuantitasJual[]" type="number" inputmode="decimal" min="0.1" step="0.1" value="${row.kuantitasJual != null ? row.kuantitasJual : ""}" placeholder="0" required data-input="call-input" data-fn="updateJualSummary">
        </div>
      </div>
      <div class="form-group">
        <label class="form-label">Satuan *</label>
        <select class="form-select" name="satuanJual[]" data-change="call-change" data-fn="syncSaleRowUnit" ${row.satuan ? 'data-touched="1"' : ""}>
          ${units.map((u) => `<option ${u === satuanJual ? "selected" : ""}>${escapeHtml(u)}</option>`).join("")}
        </select>
      </div>
      <div class="form-group">
        <label class="form-label">Harga per <span class="jual-satuan">${escapeHtml(satuanJual)}</span> (Rp) *</label>
        <input class="form-input" name="hargaSatuan[]" type="number" inputmode="numeric" min="1" step="1" value="${row.hargaSatuan ? row.hargaSatuan : ""}" placeholder="5500" required data-input="call-input" data-fn="updateJualSummary">
      </div>`;
      }

      function syncSaleUnits() {
        const form = document.getElementById("panenForm");
        if (!form) return;
        const satuanEl = form.querySelector('[name="satuan"]');
        const satuan = satuanEl ? satuanEl.value : "kg";
        Array.prototype.forEach.call(
          form.querySelectorAll('[name="satuanJual[]"]'),
          (sel) => {
            // Jangan menimpa satuan yang sudah dipilih pengguna.
            if (!sel.dataset.touched) sel.value = satuan;
          },
        );
        Array.prototype.forEach.call(
          form.querySelectorAll(".jual-row"),
          (row) => {
            const sel = row.querySelector('[name="satuanJual[]"]');
            if (!sel) return;
            Array.prototype.forEach.call(
              row.querySelectorAll(".jual-satuan"),
              (el) => {
                el.textContent = sel.value;
              },
            );
          },
        );
        updateJualSummary();
      }
      function syncSaleRowUnit(sel) {
        if (!sel) return;
        sel.dataset.touched = "1";
        const row = sel.closest(".jual-row");
        if (row) {
          Array.prototype.forEach.call(
            row.querySelectorAll(".jual-satuan"),
            (el) => {
              el.textContent = sel.value;
            },
          );
        }
        updateJualSummary();
      }

      function syncSaleDates() {
        const form = document.getElementById("panenForm");
        if (!form) return;
        const tglEl = form.querySelector('[name="tglPanen"]');
        const min = tglEl ? tglEl.value : "";
        if (!min) return;
        Array.prototype.forEach.call(
          form.querySelectorAll('[name="tglJual[]"]'),
          (el) => {
            el.min = min;
          },
        );
      }

      function toggleSaleFields() {
        const cb = document.getElementById("sudahDijual");
        const sf = document.getElementById("saleFields");
        if (!cb || !sf) return;
        sf.classList.toggle("hidden", !cb.checked);
        if (cb.checked) {
          const container = document.getElementById("jualRows");
          if (container && !container.querySelector(".jual-row")) {
            tambahJualRow();
            return;
          }
        }
        updateJualSummary();
      }

      function updateJualSummary() {
        const form = document.getElementById("panenForm");
        if (!form) return;
        const satuanEl = form.querySelector('[name="satuan"]');
        const qtyPanenEl = form.querySelector('[name="kuantitas"]');
        const satuan = satuanEl ? satuanEl.value : "kg";
        const totalPanen = parseFloat(qtyPanenEl ? qtyPanenEl.value : "") || 0;
        const qtyEls = Array.prototype.slice.call(
          form.querySelectorAll('[name="kuantitasJual[]"]'),
        );
        const hargaEls = Array.prototype.slice.call(
          form.querySelectorAll('[name="hargaSatuan[]"]'),
        );
        const unitEls = Array.prototype.slice.call(
          form.querySelectorAll('[name="satuanJual[]"]'),
        );
        let totalQty = 0; // sudah dikonversi ke satuan panen
        let totalRupiah = 0;
        const perSatuan = {};
        qtyEls.forEach((el, i) => {
          const qty = parseFloat(el.value) || 0;
          const harga = parseFloat(hargaEls[i] ? hargaEls[i].value : "") || 0;
          const u = unitEls[i] ? unitEls[i].value : satuan;
          perSatuan[u] = (perSatuan[u] || 0) + qty;
          const konv = konversiJumlah(qty, u, satuan);
          if (konv != null) totalQty += konv;
          totalRupiah += qty * harga;
        });
        const sisa = totalPanen - totalQty;
        const qtyEl = document.getElementById("jualTotalQty");
        const totalEl = document.getElementById("jualTotalValue");
        const sisaEl = document.getElementById("jualSisa");
        const warnEl = document.getElementById("jualWarning");
        const qtyLabel = Object.entries(perSatuan)
          .map(([u, v]) => v.toLocaleString("id-ID") + " " + u)
          .join(" + ");
        if (qtyEl) qtyEl.textContent = qtyLabel || "0 " + satuan;
        if (totalEl) totalEl.textContent = formatRupiah(totalRupiah);
        if (sisaEl)
          sisaEl.textContent =
            Math.max(0, sisa).toLocaleString("id-ID") + " " + satuan;
        if (warnEl) warnEl.classList.toggle("hidden", sisa >= -1e-9);
      }
      function savePanen(e, editId) {
        e.preventDefault();
        const form = e.target;
        const fd = new FormData(form);
        const existing = editId
          ? state.data.panen.find((x) => x.id === editId)
          : null;
        if (editId && !existing) {
          showToast("Data panen tidak ditemukan", "error");
          return;
        }
        const saleToggle = form.querySelector('[name="sudahDijual"]');
        // Bila form edit sudah punya penjualan, checkbox tidak dirender dan
        // baris penjualan dianggap aktif.
        const sudahDijual = saleToggle ? saleToggle.checked : true;
        const data = {
          musimId: parseInt(fd.get("musimId")),
          tglPanen: fd.get("tglPanen"),
          kuantitas: parseFloat(fd.get("kuantitas")),
          satuan: fd.get("satuan"),
          tglJual: "",
          pembeli: "",
          hargaSatuan: 0,
        };
        if (!data.kuantitas || data.kuantitas <= 0) {
          showToast("Kuantitas harus > 0", "error");
          return;
        }
        if (!data.tglPanen) {
          showToast("Tanggal panen wajib diisi", "error");
          return;
        }
        if (data.tglPanen > today()) {
          showToast("Tanggal tidak boleh masa depan", "error");
          return;
        }

        const rows = [];
        if (sudahDijual) {
          const pembeliEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="pembeli[]"]'),
          );
          const tglEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="tglJual[]"]'),
          );
          const qtyEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="kuantitasJual[]"]'),
          );
          const hargaEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="hargaSatuan[]"]'),
          );
          const unitEls = Array.prototype.slice.call(
            form.querySelectorAll('[name="satuanJual[]"]'),
          );
          pembeliEls.forEach((el, i) => {
            const rowEl = el.closest(".jual-row");
            rows.push({
              id:
                rowEl && rowEl.dataset.saleId
                  ? Number(rowEl.dataset.saleId)
                  : null,
              pembeli: String(el.value || "").trim(),
              tglJual: tglEls[i] ? String(tglEls[i].value || "") : "",
              kuantitasJual:
                parseFloat(qtyEls[i] ? qtyEls[i].value : "") || 0,
              hargaSatuan:
                parseFloat(hargaEls[i] ? hargaEls[i].value : "") || 0,
              satuan: unitEls[i]
                ? String(unitEls[i].value || data.satuan)
                : data.satuan,
            });
          });
          const hadSales = existing ? salesOf(existing).length > 0 : false;
          if (rows.length === 0) {
            showToast(
              hadSales
                ? "Gunakan 'Batalkan semua penjualan' untuk menghapus semua penjualan"
                : "Tambahkan minimal satu pembeli atau hilangkan centang 'Jual sekarang'",
              "error",
            );
            return;
          }
          for (const row of rows) {
            if (!row.pembeli) {
              showToast("Nama pembeli wajib diisi", "error");
              return;
            }
            if (!row.tglJual) {
              showToast("Tanggal jual wajib diisi", "error");
              return;
            }
            if (row.kuantitasJual <= 0) {
              showToast("Kuantitas dijual harus > 0", "error");
              return;
            }
            if (row.hargaSatuan <= 0) {
              showToast("Harga harus > 0", "error");
              return;
            }
            if (row.tglJual < data.tglPanen) {
              showToast("Tanggal jual harus ≥ tanggal panen", "error");
              return;
            }
            if (row.tglJual > today()) {
              showToast("Tanggal jual tidak boleh masa depan", "error");
              return;
            }
          }
          let totalQty = 0;
          rows.forEach((row) => {
            const konv = konversiJumlah(
              row.kuantitasJual,
              row.satuan || data.satuan,
              data.satuan,
            );
            if (konv != null) totalQty += konv;
          });
          if (totalQty > data.kuantitas + 1e-9) {
            showToast(
              "Total kuantitas melebihi hasil panen (" +
                data.kuantitas.toLocaleString("id-ID") +
                " " +
                data.satuan +
                ")",
              "error",
            );
            return;
          }
        }

        let target = existing;
        if (!target) {
          target = { id: nextId("panen"), ...data };
          state.data.panen.push(target);
        } else {
          Object.assign(target, data);
        }
        if (!sudahDijual) {
          delete target.penjualan;
          target.tglJual = "";
          target.pembeli = "";
          target.hargaSatuan = 0;
        } else {
          applySalesRows(target, rows);
        }
        const musim = getMusimById(data.musimId);
        const sebelumMulai =
          musim && musim.tglMulai && data.tglPanen < musim.tglMulai;
        saveData();
        closeModal();
        renderHome();
        renderPanen();
        renderLaporan();
        if (sebelumMulai) {
          setTimeout(
            () => showToast("Perhatian: panen sebelum tanggal tanam", "error"),
            2600,
          );
        }
        const jumlahPembeli = sudahDijual ? rows.length : 0;
        showToast(
          jumlahPembeli > 0
            ? editId
              ? "Panen & " + jumlahPembeli + " penjualan diperbarui"
              : "Panen & " + jumlahPembeli + " penjualan tersimpan"
            : editId
              ? "Data panen diperbarui"
              : "Data panen tersimpan",
          "success",
        );
      }
      function editPanen(id) {
        openPanenModal(id);
      }
      function tambahJualRow(data) {
        const container = document.getElementById("jualRows");
        const form = document.getElementById("panenForm");
        if (!container || !form) return;
        const satuanEl = form.querySelector('[name="satuan"]');
        const tglEl = form.querySelector('[name="tglPanen"]');
        const satuan = satuanEl ? satuanEl.value : "kg";
        const tglPanen = tglEl ? tglEl.value : today();
        const d = data ? { ...data } : {};
        if (!data) {
          // Baris baru otomatis diisi sisa panen yang belum dijual.
          const qtyPanenEl = form.querySelector('[name="kuantitas"]');
          const totalPanen =
            parseFloat(qtyPanenEl ? qtyPanenEl.value : "") || 0;
          let totalDijual = 0;
          const unitEls = form.querySelectorAll('[name="satuanJual[]"]');
          Array.prototype.forEach.call(
            form.querySelectorAll('[name="kuantitasJual[]"]'),
            (el, i) => {
              const qty = parseFloat(el.value) || 0;
              const u = unitEls[i] ? unitEls[i].value : satuan;
              const konv = konversiJumlah(qty, u, satuan);
              if (konv != null) totalDijual += konv;
            },
          );
          const sisa = totalPanen - totalDijual;
          if (sisa > 0) d.kuantitasJual = sisa;
        }
        const row = document.createElement("div");
        row.className = "jual-row";
        row.dataset.saleId = d.id != null ? String(d.id) : "";
        row.innerHTML = saleRowMarkup(d, satuan, tglPanen);
        container.appendChild(row);
        renumberJualRows();
        updateJualSummary();
      }

      function renumberJualRows() {
        const container = document.getElementById("jualRows");
        if (!container) return;
        Array.prototype.forEach.call(
          container.querySelectorAll(".jual-row"),
          (row, i) => {
            const title = row.querySelector(".jual-row-title");
            if (title) title.textContent = "Pembeli " + (i + 1);
          },
        );
      }

      function hapusJualRow(button) {
        const row = button.closest(".jual-row");
        const container = document.getElementById("jualRows");
        if (!row || !container) return;
        row.remove();
        renumberJualRows();
        updateJualSummary();
      }

      function applySalesRows(p, rows) {
        const existingById = new Map(
          (Array.isArray(p.penjualan) ? p.penjualan : []).map((s) => [String(s.id), s]),
        );
        p.penjualan = rows.map((row) => {
          const old = row.id != null ? existingById.get(String(row.id)) : null;
          return {
            id: old ? old.id : nextId("penjualan"),
            penjualanId: old ? old.penjualanId : nextId("penjualan"),
            panenId: p.id,
            tglJual: row.tglJual,
            pembeli: row.pembeli,
            kuantitasJual: row.kuantitasJual,
            hargaSatuan: row.hargaSatuan,
            satuan: row.satuan || p.satuan || "kg",
          };
        });
        // Penjualan legacy tidak dipakai lagi setelah disimpan sebagai array.
        p.tglJual = "";
        p.pembeli = "";
        p.hargaSatuan = 0;
        return p.penjualan;
      }

      function resetPenjualan(panenId) {
        const p = state.data.panen.find((x) => x.id === panenId);
        if (!p) {
          showToast("Data panen tidak ditemukan", "error");
          return;
        }
        confirmAction({
          title: "Batalkan Semua Penjualan?",
          message:
            "Semua catatan pembeli untuk panen ini akan dihapus dan hasil panen dianggap belum dijual.",
          confirmText: "Batalkan Penjualan",
          onConfirm() {
            const current = state.data.panen.find((x) => x.id === panenId);
            if (!current) return;
            delete current.penjualan;
            current.tglJual = "";
            current.pembeli = "";
            current.hargaSatuan = 0;
            saveData();
            renderHome();
            renderPanen();
            renderLaporan();
            openPanenModal(panenId);
            showToast("Penjualan dibatalkan", "success");
          },
        });
      }
      function deletePanen(id) {
        const p = state.data.panen.find((x) => x.id === id);
        if (!p) return;
        const m = getMusimById(p.musimId);
        const l = m ? getLahanById(m.lahanId) : null;
        const pesan =
          "Hapus data panen " +
          (m ? m.komoditas : "") +
          " tanggal " +
          formatTanggal(p.tglPanen) +
          (l ? " di " + l.nama : "") +
          "? Tindakan ini tidak bisa dibatalkan.";
        confirmAction({
          title: "Hapus Data Panen?",
          message: pesan,
          confirmText: "Hapus Panen",
          onConfirm() {
            const backup = clone(p);
            state.data.panen = state.data.panen.filter((x) => x.id !== id);
            saveData();
            renderHome();
            renderPanen();
            renderLaporan();
            showToast("Data panen dihapus", "success", {
              label: "Urungkan",
              callback() {
                if (!state.data.panen.some((x) => x.id === backup.id)) {
                  state.data.panen.push(backup);
                }
                saveData();
                renderHome();
                renderPanen();
                renderLaporan();
                showToast("Data panen dipulihkan", "success");
              },
            });
          },
        });
      }

