      // ============ RENDER: AKTIVITAS ============
      function renderAktivitas() {
        const semua = getAktivitasAll();
        const lahanId = getFilterLahan("aktivitas");
        const list = lahanId
          ? semua.filter((a) => {
              const m = getMusimById(a.musimId);
              return m && m.lahanId === lahanId;
            })
          : semua;
        const query = state.search.aktivitas;
        const dates = state.dateFilter.aktivitas;
        let filtered = query
          ? list.filter((a) => {
              const m = getMusimById(a.musimId);
              return [a.jenis, a.sarana, a.catatan, formatTanggal(a.tanggal), m ? m.komoditas : ""]
                .join(" ")
                .toLowerCase()
                .includes(query);
            })
          : list;
        const komoditas = state.komoditasFilter.aktivitas;
        if (komoditas) {
          filtered = filtered.filter((a) => {
            const m = getMusimById(a.musimId);
            return m && String(m.komoditas || "") === komoditas;
          });
        }
        if (dates.from) filtered = filtered.filter((a) => a.tanggal >= dates.from);
        if (dates.to) filtered = filtered.filter((a) => a.tanggal <= dates.to);
        const visible = filtered.slice(0, state.listLimit.aktivitas);
        renderFilterLahanInfo(
          "aktivitas",
          "aktivitasFilterInfo",
          lahanId,
          semua.length,
          filtered.length,
          !!(dates.from || dates.to),
        );
        const el = document.getElementById("aktivitasList");
        if (filtered.length === 0) {
          const lahan = lahanId ? getLahanById(lahanId) : null;
          el.innerHTML = lahan
            ? `<div class="empty-state"><div class="empty-icon">📝</div><div class="empty-text">Belum ada aktivitas untuk ${escapeHtml(lahan.nama)}.<br>Tap "+ Catat" untuk mulai.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openAktivitasModal">+ Catat</button></div>`
            : `<div class="empty-state"><div class="empty-icon">📝</div><div class="empty-text">Belum ada aktivitas tercatat.<br>Tap "+ Catat" untuk mulai.</div><button class="btn btn-primary btn-sm" data-action="call" data-fn="openAktivitasModal">+ Catat</button></div>`;
          return;
        }
        el.innerHTML = visible
          .map((a, i) => {
            const m = getMusimById(a.musimId);
            const l = m ? getLahanById(m.lahanId) : null;
            const nilaiStok = nilaiStokAktivitas(a);
            const totalAktivitas = (Number(a.nominal) || 0) + nilaiStok;
            const detail = [
              a.sarana ? escapeHtml(a.sarana) : "",
              a.jumlah ? `${a.jumlah} ${escapeHtml(a.satuan)}` : "",
              a.catatan ? escapeHtml(a.catatan) : "",
            ]
              .filter(Boolean)
              .join(" · ");
            return `
      <div class="list-item ${groupedClass(i, visible.length)}" data-sel-id="${a.id}">
        <div class="list-item-top">
          <div class="list-item-main">
            <div class="list-item-title">${escapeHtml(a.jenis)}${a.kategori ? ` <span class="chip">${escapeHtml(a.kategori)}</span>` : ""}</div>
            <div class="list-item-sub">${formatTanggal(a.tanggal)} · ${l ? escapeHtml(l.nama) : "-"}</div>
            ${detail ? `<div class="list-item-sub">${detail}</div>` : ""}
          </div>
          <div class="list-item-side">
            <div class="list-item-amount expense" style="color:var(--danger)">${formatRupiah(totalAktivitas)}</div>
            ${nilaiStok > 0 && Number(a.nominal) > 0 ? `<div class="upah-sub">upah ${formatRupiah(a.nominal)}</div>` : ""}
            <button type="button" class="btn btn-outline btn-sm" style="margin-top:4px;" data-action="duplicate-aktivitas" data-id="${a.id}">Duplikat</button>
          </div>
        </div>
      </div>`;
          })
          .join("") +
          (filtered.length > visible.length
            ? `<button class="btn btn-outline" style="width:100%;margin-top:8px;" data-action="show-more" data-page="aktivitas">Tampilkan lebih banyak (${filtered.length - visible.length})</button>`
            : "");
        bindCards("aktivitas", "editAktivitas", filtered);
      }

