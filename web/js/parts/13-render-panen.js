      // ============ RENDER: PANEN ============
      function renderPanen() {
        const semua = getPanenAll();
        const lahanId = getFilterLahan("panen");
        const list = lahanId
          ? semua.filter((p) => {
              const m = getMusimById(p.musimId);
              return m && m.lahanId === lahanId;
            })
          : semua;
        const query = state.search.panen;
        const dates = state.dateFilter.panen;
        let filtered = query
          ? list.filter((p) => {
              const m = getMusimById(p.musimId);
              const haystack = [p.satuan, formatTanggal(p.tglPanen), m ? m.komoditas : ""];
              salesOf(p).forEach((s) => {
                haystack.push(s.pembeli, formatTanggal(s.tglJual));
              });
              return haystack.join(" ").toLowerCase().includes(query);
            })
          : list;
        const komoditas = state.komoditasFilter.panen;
        if (komoditas) {
          filtered = filtered.filter((p) => {
            const m = getMusimById(p.musimId);
            return m && String(m.komoditas || "") === komoditas;
          });
        }
        if (dates.from) filtered = filtered.filter((p) => p.tglPanen >= dates.from);
        if (dates.to) filtered = filtered.filter((p) => p.tglPanen <= dates.to);
        const visible = filtered.slice(0, state.listLimit.panen);
        renderFilterLahanInfo(
          "panen",
          "panenFilterInfo",
          lahanId,
          semua.length,
          filtered.length,
          !!(dates.from || dates.to),
        );
        const el = document.getElementById("panenList");
        if (filtered.length === 0) {
          const lahan = lahanId ? getLahanById(lahanId) : null;
          el.innerHTML = lahan
            ? `<div class="empty-state"><div class="empty-icon">🌾</div><div class="empty-text">Belum ada panen untuk ${escapeHtml(lahan.nama)}.<br>Tap "+ Catat" untuk mulai.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openPanenModal">+ Catat</button></div>`
            : `<div class="empty-state"><div class="empty-icon">🌾</div><div class="empty-text">Belum ada panen tercatat.<br>Tap "+ Catat" untuk mulai.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openPanenModal">+ Catat</button></div>`;
          return;
        }
        el.innerHTML = visible
          .map((p, i) => {
            const m = getMusimById(p.musimId);
            const l = m ? getLahanById(m.lahanId) : null;
            const sales = salesOf(p);
            const terjual = terjualOf(p);
            const sisa = sisaOf(p);
            const total = pendapatanOf(p);
            const adaPenjualan = sales.length > 0;
            const komoditas = m ? m.komoditas : "Panen";
            const namaLahan = l ? l.nama : "-";
            const totalPanen = Number(p.kuantitas) || 0;
            const persen =
              totalPanen > 0
                ? Math.min(100, (terjual / totalPanen) * 100)
                : 0;
            const habis = adaPenjualan && sisa <= 1e-9;
            const status = !adaPenjualan
              ? "Belum dijual"
              : habis
                ? "Habis"
                : "Sebagian";
            const statusClass = !adaPenjualan
              ? "chip-muted"
              : habis
                ? "chip-success"
                : "chip-warning";
            const saleLines = adaPenjualan
              ? sales
                  .slice(0, 2)
                  .map((s) => {
                    const qty = Number(s.kuantitasJual) || 0;
                    return `<div class="sale-line">${s.pembeli ? escapeHtml(s.pembeli) + " · " : ""}${formatTanggal(s.tglJual)} · ${qty.toLocaleString("id-ID")} ${escapeHtml(s.satuan || p.satuan)} × ${formatRupiah(s.hargaSatuan)}</div>`;
                  })
                  .join("") +
                (sales.length > 2
                  ? `<div class="sale-line sale-more">+${sales.length - 2} pembeli lain</div>`
                  : "")
              : `<div class="sale-line">Belum ada pembeli</div>`;
            return `
      <div class="list-item ${groupedClass(i, visible.length)}" data-sel-id="${p.id}">
        <div class="list-item-top">
          <div class="list-item-main">
            <div class="list-item-title">${escapeHtml(komoditas)} <span class="chip ${statusClass}">${status}</span></div>
            <div class="list-item-sub">Panen ${formatTanggal(p.tglPanen)} · ${escapeHtml(namaLahan)}</div>
          </div>
          <div class="list-item-side">
            <div class="list-item-amount income" style="color:var(--success)">${formatRupiah(total)}</div>
          </div>
        </div>
        <div class="harvest-progress${habis ? " done" : ""}" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${Math.round(persen)}"><span style="width:${persen}%"></span></div>
        <div class="list-item-sub" style="margin-top:4px;">Terjual <strong>${terjual.toLocaleString("id-ID")}</strong> dari <strong>${totalPanen.toLocaleString("id-ID")}</strong> ${escapeHtml(p.satuan)}${sisa > 0 && adaPenjualan ? ` · sisa <strong>${sisa.toLocaleString("id-ID")}</strong> ${escapeHtml(p.satuan)}` : ""}</div>
        ${saleLines}
      </div>`;
          })
          .join("") +
          (filtered.length > visible.length
            ? `<button class="btn btn-outline" style="width:100%;margin-top:8px;" data-action="show-more" data-page="panen">Tampilkan lebih banyak (${filtered.length - visible.length})</button>`
            : "");
        bindCards("panen", "editPanen", filtered);
      }

