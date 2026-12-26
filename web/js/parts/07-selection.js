      // ============ MODE PILIH BANYAK ============
      const selectionState = { page: null, ids: new Set(), totalIds: [] };
      function renderSelectionBar(page) {
        const el = document.getElementById(page + "SelectionBar");
        if (!el) return;
        if (selectionState.page !== page) {
          el.innerHTML = "";
          return;
        }
        const count = selectionState.ids.size;
        el.innerHTML = `
    <div class="selection-bar">
      <button type="button" class="btn-ghost icon-btn" id="selCancel" aria-label="Batalkan pilihan">✕</button>
      <span class="sel-count">${count} dipilih</span>
      ${count < selectionState.totalIds.length ? `<button type="button" class="btn btn-outline btn-sm" id="selAll">Pilih semua</button>` : ""}
      <button type="button" class="btn-ghost icon-btn sel-delete" id="selDelete" aria-label="Hapus terpilih"><span class="action-icon" style="--icon:url('img/icons/filled-delete.svg');background-color:var(--danger) !important"></span></button>
    </div>`;
        el.querySelector("#selCancel").addEventListener("click", exitSelection);
        el.querySelector("#selDelete").addEventListener("click", () => confirmBulkDelete(page));
        const allBtn = el.querySelector("#selAll");
        if (allBtn) {
          allBtn.addEventListener("click", () => {
            selectionState.ids = new Set(selectionState.totalIds);
            renderCurrentPage();
          });
        }
      }
      function exitSelection() {
        selectionState.page = null;
        selectionState.ids = new Set();
        renderCurrentPage();
      }
      function bindCards(page, editFn, items) {
        selectionState.totalIds = items.map((x) => x.id);
        renderSelectionBar(page);
        const root = document.getElementById(page + "List");
        if (!root) return;
        root.querySelectorAll("[data-sel-id]").forEach((card) => {
          const id = Number(card.dataset.selId);
          if (selectionState.page === page && selectionState.ids.has(id)) {
            card.classList.add("selected-card");
          }
          // Kartu tanpa tombol di dalamnya (Aktivitas/Panen/Saprotan) dibuat
          // bisa difokuskan agar terjangkau keyboard dan hint Tridactyl/Vimium.
          if (!card.querySelector("button")) {
            card.tabIndex = 0;
            card.setAttribute("role", "button");
            card.addEventListener("keydown", (e) => {
              if (e.target !== card) return;
              if (e.key === "Enter" || e.key === " ") {
                e.preventDefault();
                card.click();
              }
            });
          }
          card.addEventListener("click", () => {
            if (selectionState.page === page) {
              if (selectionState.ids.has(id)) selectionState.ids.delete(id);
              else selectionState.ids.add(id);
              card.classList.toggle("selected-card", selectionState.ids.has(id));
              renderSelectionBar(page);
            } else if (typeof window[editFn] === "function") {
              window[editFn](id);
            }
          });
          let timer = null;
          card.addEventListener("pointerdown", () => {
            timer = setTimeout(() => {
              timer = null;
              if (selectionState.page !== page) {
                selectionState.page = page;
                selectionState.ids = new Set([id]);
              }
              renderCurrentPage();
            }, 450);
          });
          const cancel = () => {
            if (timer) {
              clearTimeout(timer);
              timer = null;
            }
          };
          card.addEventListener("pointerup", cancel);
          card.addEventListener("pointercancel", cancel);
          card.addEventListener("pointerleave", cancel);
          card.addEventListener("contextmenu", (e) => {
            if (selectionState.page === page) e.preventDefault();
          });
        });
      }
      function confirmBulkDelete(page) {
        const ids = [...selectionState.ids];
        if (!ids.length) return;
        confirmAction({
          title: "Hapus item terpilih?",
          message: ids.length + " item akan dihapus. Tindakan ini tidak bisa dibatalkan.",
          confirmText: "Hapus",
          onConfirm() {
            if (page === "lahan") {
              let firstError = null;
              ids.forEach((id) => {
                const musimList = state.data.musimTanam.filter((m) => m.lahanId === id);
                if (musimList.some((m) => m.status === "aktif")) {
                  if (!firstError) firstError = "Tidak bisa hapus: tutup musim tanam aktif terlebih dahulu";
                  return;
                }
                const musimIds = musimList.map((m) => m.id);
                state.data.musimTanam = state.data.musimTanam.filter((m) => m.lahanId !== id);
                state.data.aktivitas = state.data.aktivitas.filter((a) => !musimIds.includes(a.musimId));
                state.data.panen = state.data.panen.filter((p) => !musimIds.includes(p.musimId));
                state.data.lahan = state.data.lahan.filter((x) => x.id !== id);
                resetSelectedMusim(musimIds);
              });
              saveData();
              exitSelection();
              if (firstError) showToast(firstError, "error");
              else showToast("Item terpilih dihapus", "success");
              return;
            }
            if (page === "aktivitas") {
              state.data.aktivitas = state.data.aktivitas.filter((x) => !ids.includes(x.id));
            }
            if (page === "panen") {
              state.data.panen = state.data.panen.filter((x) => !ids.includes(x.id));
            }
            if (page === "saprotan") {
              state.data.saprotan = state.data.saprotan.filter((x) => !ids.includes(x.id));
              state.data.riwayatStok = (state.data.riwayatStok || []).filter(
                (r) => !ids.includes(Number(r.saprotanId)),
              );
            }
            saveData();
            exitSelection();
            showToast("Item terpilih dihapus", "success");
          },
        });
      }

      function getFilterLahan(page) {
        const id = state.filterLahan[page];
        if (!id) return null;
        return getLahanList().some((l) => l.id === id) ? id : null;
      }
      function setFilterLahan(page, lahanId) {
        const id = lahanId ? parseInt(lahanId) : null;
        state.filterLahan[page] =
          id && getLahanList().some((l) => l.id === id) ? id : null;
        closeModal();
        if (page === "aktivitas") renderAktivitas();
        if (page === "panen") renderPanen();
        if (page === "saprotan") renderSaprotan();
      }
      function openLahanFilter(page) {
        const lahanList = getLahanList();
        const isAktivitas = page === "aktivitas";
        const aktifId = getFilterLahan(page) || 0;
        const dates = state.dateFilter[page];
        const aktifKomoditas = state.komoditasFilter[page] || "";
        const komoditasList = Array.from(
          new Set(
            state.data.musimTanam
              .map((m) => String(m.komoditas || "").trim())
              .filter((v) => v !== ""),
          ),
        ).sort((a, b) => a.localeCompare(b));
        const options = lahanList
          .map(
            (l) =>
              `<option value="${l.id}" ${aktifId === l.id ? "selected" : ""}>${escapeHtml(l.nama)}</option>`,
          )
          .join("");
        openModal(
          "Filter " + (isAktivitas ? "Aktivitas" : "Panen"),
          `
    <div class="form-group">
      <label class="form-label">Lahan</label>
      <select class="form-select" data-change="set-filter-lahan" data-page="${page}">
        <option value="0" ${aktifId === 0 ? "selected" : ""}>Semua lahan</option>
        ${options}
      </select>
    </div>
    <div class="form-group">
      <label class="form-label">Komoditas</label>
      <select class="form-select" data-change="set-komoditas-filter" data-page="${page}">
        <option value="" ${aktifKomoditas === "" ? "selected" : ""}>Semua komoditas</option>
        ${komoditasList.map((k) => `<option value="${escapeHtml(k)}" ${aktifKomoditas === k ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
      </select>
    </div>
    <div class="form-row">
      <label class="auth-field">Dari tanggal
        <input class="form-input" type="date" value="${escapeHtml(dates.from)}" data-change="set-date-filter" data-page="${page}" data-which="from">
      </label>
      <label class="auth-field">Sampai tanggal
        <input class="form-input" type="date" value="${escapeHtml(dates.to)}" data-change="set-date-filter" data-page="${page}" data-which="to">
      </label>
    </div>
    <button type="button" class="btn btn-outline" style="width:100%;margin-top:10px;" data-action="reset-list-filter" data-page="${page}">Reset filter</button>`
        );
      }
      function setKomoditasFilter(page, value) {
        state.komoditasFilter[page] = value || "";
        closeModal();
        if (page === "aktivitas") renderAktivitas();
        if (page === "panen") renderPanen();
        if (page === "saprotan") renderSaprotan();
      }
      function resetListFilter(page) {
        setFilterLahan(page, null);
        state.komoditasFilter[page] = "";
        state.dateFilter[page] = { from: "", to: "" };
        state.search[page] = "";
        state.listLimit[page] = 50;
        const searchInput = document.getElementById("search" + (page === "aktivitas" ? "Aktivitas" : "Panen"));
        if (searchInput) searchInput.value = "";
        if (page === "aktivitas") renderAktivitas();
        if (page === "panen") renderPanen();
        if (page === "saprotan") renderSaprotan();
        closeModal();
      }
      function renderFilterLahanInfo(page, infoId, lahanId, total, shown, forceAktif) {
        const btn = document.getElementById(page + "FilterBtn");
        const lahan = lahanId ? getLahanById(lahanId) : null;
        const komoditas = state.komoditasFilter[page] || "";
        const aktif = !!lahan || !!komoditas || !!forceAktif;
        if (btn) {
          btn.textContent = "Filter";
          btn.classList.toggle("btn-primary", aktif);
          btn.classList.toggle("btn-outline", !aktif);
          btn.classList.toggle("has-filter", aktif);
          btn.setAttribute("aria-label", aktif ? "Filter aktif" : "Filter");
        }
      }
      // penjualan array dalam panen (multi-buyer). Kompatibel dengan legacy.
      const SATUAN_BERAT_KE_KG = { kg: 1, kuintal: 100, ton: 1000 };
      function faktorKeKg(satuan) {
        const k = String(satuan || "").trim().toLowerCase();
        return Object.prototype.hasOwnProperty.call(SATUAN_BERAT_KE_KG, k)
          ? SATUAN_BERAT_KE_KG[k]
          : null;
      }
      // null berarti satuan tidak bisa dikonversi (mis. kg ke ikat).
      function konversiJumlah(qty, dari, ke) {
        const a = faktorKeKg(dari);
        const b = faktorKeKg(ke);
        const n = Number(qty) || 0;
        if (a != null && b != null) return (n * a) / b;
        if (
          String(dari || "").trim().toLowerCase() ===
          String(ke || "").trim().toLowerCase()
        )
          return n;
        return null;
      }
      function satuanJualOf(sale, p) {
        const s = String((sale && sale.satuan) || "").trim();
        return s || String((p && p.satuan) || "kg");
      }
      function salesOf(p) {
        if (Array.isArray(p.penjualan) && p.penjualan.length > 0) {
          return p.penjualan;
        }
        if ((Number(p.hargaSatuan) || 0) > 0 || p.tglJual) {
          return [{
            kuantitasJual: Number(p.kuantitas) || 0,
            hargaSatuan: Number(p.hargaSatuan) || 0,
            pembeli: p.pembeli || "",
            tglJual: p.tglJual || "",
            satuan: p.satuan || "kg",
          }];
        }
        return [];
      }
      function terjualPerSatuan(p) {
        const hasil = {};
        salesOf(p).forEach((s) => {
          const u = satuanJualOf(s, p);
          hasil[u] = (hasil[u] || 0) + (Number(s.kuantitasJual) || 0);
        });
        return hasil;
      }
      function terjualKeSatuan(p, satuan) {
        return salesOf(p).reduce((sum, s) => {
          const n = konversiJumlah(s.kuantitasJual, satuanJualOf(s, p), satuan);
          return n == null ? sum : sum + n;
        }, 0);
      }
      function terjualOf(p) {
        return terjualKeSatuan(p, p.satuan || "kg");
      }
      function sisaOf(p) {
        return Math.max(0, (Number(p.kuantitas) || 0) - terjualOf(p));
      }
      function pendapatanOf(p) {
        return salesOf(p).reduce((s, x) => s + (Number(x.kuantitasJual) || 0) * (Number(x.hargaSatuan) || 0), 0);
      }
      function tambahPenjualan(p, data) {
        if (!Array.isArray(p.penjualan)) p.penjualan = [];
        // Migrasikan penjualan legacy (satu pembeli) agar tidak hilang saat
        // pembeli berikutnya ditambahkan.
        if (
          p.penjualan.length === 0 &&
          ((Number(p.hargaSatuan) || 0) > 0 || p.tglJual)
        ) {
          p.penjualan.push({
            id: nextId("penjualan"),
            penjualanId: nextId("penjualan"),
            panenId: p.id,
            tglJual: p.tglJual || "",
            pembeli: p.pembeli || "",
            kuantitasJual: Number(p.kuantitas) || 0,
            hargaSatuan: Number(p.hargaSatuan) || 0,
            satuan: p.satuan || "kg",
          });
        }
        const sale = {
          id: nextId("penjualan"),
          penjualanId: nextId("penjualan"),
          panenId: p.id,
          tglJual: data.tglJual || "",
          pembeli: String(data.pembeli || "").trim(),
          kuantitasJual: Number(data.kuantitasJual) || 0,
          hargaSatuan: Number(data.hargaSatuan) || 0,
          satuan: String(data.satuan || p.satuan || "kg").trim() || "kg",
        };
        p.penjualan.push(sale);
        // Hapus penjualan legacy agar tidak dihitung dua kali.
        p.tglJual = "";
        p.pembeli = "";
        p.hargaSatuan = 0;
        return sale;
      }
      function hitungLabaRugi(musimId) {
        const biaya = state.data.aktivitas
          .filter((a) => a.musimId === musimId)
          .reduce((s, a) => s + (Number(a.nominal) || 0) + nilaiStokAktivitas(a), 0);
        const pendapatan = state.data.panen
          .filter((p) => p.musimId === musimId)
          .reduce((s, p) => s + pendapatanOf(p), 0);
        return { biaya, pendapatan, laba: pendapatan - biaya };
      }
      function totalPanenForMusim(musimId) {
        return state.data.panen
          .filter((p) => p.musimId === musimId)
          .reduce((s, p) => s + p.kuantitas, 0);
      }

      function pageFromLocation() {
        const hash = String(locationObj.hash || "").replace(/^#/, "");
        return ["home", "lahan", "aktivitas", "panen", "saprotan", "laporan"].includes(hash)
          ? hash
          : "home";
      }

      function showApp() {
        document.getElementById("app").classList.remove("hidden");
        const initial = pageFromLocation();
        state.currentPage = initial;
        navigate(initial, true, true);
        try {
          historyObj.replaceState({ page: initial }, "", "#" + initial);
        } catch (e) {}
      }

