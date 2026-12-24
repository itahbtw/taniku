      // ============ RENDER: SAPROTAN ============
      function renderSaprotan() {
        const semua = sortSaprotanByUpdated(getSaprotanList());
        const query = state.search.saprotan;
        let filtered = query
          ? semua.filter((s) =>
              [s.nama, s.kategori, s.satuan].join(" ").toLowerCase().includes(query),
            )
          : semua.slice();
        const f = state.saprotanFilter;
        if (f.kategori) filtered = filtered.filter((s) => s.kategori === f.kategori);
        if (f.stok === "habis") {
          filtered = filtered.filter((s) => stokEfektifSaprotan(s) <= 0);
        } else if (f.stok === "menipis") {
          filtered = filtered.filter((s) => {
            const st = stokEfektifSaprotan(s);
            return st > 0 && Number(s.stokMin) > 0 && st <= Number(s.stokMin);
          });
        }
        const filterAktif = !!(f.kategori || f.stok);
        const filterBtn = document.getElementById("saprotanFilterBtn");
        if (filterBtn) {
          filterBtn.classList.toggle("btn-primary", filterAktif);
          filterBtn.classList.toggle("btn-outline", !filterAktif);
          filterBtn.classList.toggle("has-filter", filterAktif);
          filterBtn.setAttribute("aria-label", filterAktif ? "Filter aktif" : "Filter");
        }
        const visible = filtered.slice(0, state.listLimit.saprotan);
        const el = document.getElementById("saprotanList");
        if (!el) return;
        if (filtered.length === 0) {
          const dicari = query || filterAktif;
          el.innerHTML = dicari
            ? `<div class="empty-state"><div class="empty-icon">🔍</div><div class="empty-text">Saprotan tidak ditemukan.<br>Coba ubah pencarian atau filter.</div></div>`
            : `<div class="empty-state"><div class="empty-icon">📦</div><div class="empty-text">Belum ada saprotan.<br>Tap "+ Item" untuk menambah pupuk, pestisida, atau benih.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openSaprotanModal">+ Item</button></div>`;
          bindCards("saprotan", "editSaprotan", filtered);
          return;
        }
        el.innerHTML =
          visible
            .map((row, i) => {
              const stok = stokEfektifSaprotan(row);
              const minimum = Number(row.stokMin) || 0;
              const low = stok <= 0 || (minimum > 0 && stok <= minimum);
              const kapasitas = saprotanKapasitasOf(row);
              const persen =
                kapasitas > 0 ? Math.max(0, Math.min(100, (stok / kapasitas) * 100)) : 0;
              return `
      <div class="list-item ${groupedClass(i, visible.length)}" data-sel-id="${row.id}">
        <div class="list-item-top">
          <div class="list-item-main">
            <div class="list-item-title">${escapeHtml(row.nama)} <span class="chip">${escapeHtml(row.kategori || "Lainnya")}</span></div>
            <div class="list-item-sub${low ? " low-stock" : ""}">Stok <strong>${formatAngka(stok)}</strong> ${escapeHtml(row.satuan)}${minimum > 0 ? ` · min <strong>${formatAngka(minimum)}</strong>` : ""} · ${formatTanggal((row.updatedAt || row.createdAt || "").substring(0, 10))}</div>
          </div>
          <div class="list-item-side">
            ${Number(row.harga) > 0 ? `<div class="list-item-amount">${formatRupiah(row.harga)}</div><div class="list-item-unit">/${escapeHtml(row.satuan)}</div>` : ""}
          </div>
        </div>
        <div class="saprotan-bar${low ? " low" : ""}"><span style="width:${persen}%"></span></div>
        <div class="list-item-sub" style="margin-top:4px;">Sisa <strong>${formatAngka(stok)}</strong> dari kapasitas <strong>${formatAngka(kapasitas)}</strong> ${escapeHtml(row.satuan)}</div>
      </div>`;
            })
            .join("") +
          (filtered.length > visible.length
            ? `<button class="btn btn-outline" style="width:100%;margin-top:8px;" data-action="show-more" data-page="saprotan">Tampilkan lebih banyak (${filtered.length - visible.length})</button>`
            : "");
        bindCards("saprotan", "editSaprotan", filtered);
      }

