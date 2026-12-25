      // ============ RENDER: HOME ============
      // Kelas sudut berkelompok per posisi, cermin groupedMetricShape Android:
      // tile di atas baris terakhir semua sudut 6px; baris terakhir sudut luar bawah 28px
      // (kiri bawah-start, kanan bawah-end); tile tunggal di baris terakhir melebar penuh
      // dan mendapat kedua sudut bawah 28px.
      function musimTileGroupClass(index, count) {
        const lastRow = Math.floor((count - 1) / 2);
        const row = Math.floor(index / 2);
        if (row !== lastRow) return "";
        const col = index % 2;
        const itemsInLastRow = count - lastRow * 2;
        const bl = col === 0;
        const br = col === 1 || itemsInLastRow === 1;
        return (bl ? " grp-bl" : "") + (br ? " grp-br" : "");
      }
      function buildMusimMetricTilesHtml(items) {
        const lastRow = Math.floor((items.length - 1) / 2);
        const itemsInLastRow = items.length - lastRow * 2;
        return items
          .map((item, i) => {
            const loneLast = Math.floor(i / 2) === lastRow && itemsInLastRow === 1;
            const cls =
              "musim-tile musim-tile-click" +
              (loneLast ? " musim-tile-wide" : "") +
              musimTileGroupClass(i, items.length);
            const valueAttrs =
              (item.valueClass ? ` class="${item.valueClass}"` : "") +
              (item.valueStyle ? ` style="${item.valueStyle}"` : "");
            return `<div class="${cls}" role="button" tabindex="0" data-action="navigate" data-page="laporan">
            <div class="musim-tile-label">${item.label}</div>
            <div class="musim-stat-body">
              ${item.icon}
              <div class="musim-stat-values">
                <b${valueAttrs}>${item.value}</b>
                <span>${item.sub}</span>
              </div>
            </div>
          </div>`;
          })
          .join("\n");
      }
      function renderHome() {
        const musim = getActiveMusim();
        const musimCard = document.getElementById("activeMusimCard");
        const metricsGrid = document.getElementById("metricsGrid");

        if (!musim) {
          musimCard.innerHTML = `
      <div class="card" style="text-align:center; padding: 24px;">
        <div style="font-size: 36px; margin-bottom: 8px;">🌱</div>
        <div style="font-weight: 600; margin-bottom: 6px;">Belum ada musim tanam aktif</div>
        <div class="card-sub" style="margin-bottom: 12px;">Mulai dengan menambahkan lahan &amp; musim tanam</div>
        <button class="btn btn-primary btn-sm" data-action="navigate" data-page="lahan">Kelola Lahan</button>
      </div>`;
          metricsGrid.innerHTML = "";
        } else {
          const lahan = getLahanById(musim.lahanId);
          const { biaya, pendapatan, laba } = hitungLabaRugi(musim.id);
          const panen = totalPanenForMusim(musim.id);
          const jumlahAktivitas = state.data.aktivitas.filter((a) => a.musimId === musim.id).length;
          const panenMusim = state.data.panen.filter((p) => p.musimId === musim.id);
          const jumlahPembeli = panenMusim.reduce((n, p) => n + salesOf(p).length, 0);
          const marginTeks =
            pendapatan > 0
              ? "margin " + Math.round((laba / pendapatan) * 100) + "%"
              : "belum ada penjualan";
          const tglMulai = new Date(musim.tglMulai);
          const selisihHari = Math.floor(
            (new Date() - tglMulai) / (1000 * 60 * 60 * 24),
          );
          const hariBerjalan =
            Number.isFinite(selisihHari) && selisihHari > 0 ? selisihHari : 1;
          const foto = komoditasFoto(musim.komoditas);
          const metricItems = [
            {
              label: "Biaya",
              icon: `<svg class="musim-tile-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M19 14V6c0-1.1-.9-2-2-2H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2zm-9-1c-1.66 0-3-1.34-3-3s1.34-3 3-3 3 1.34 3 3-1.34 3-3 3zm13-6v11c0 1.1-.9 2-2 2H4v-2h17V7h2z"/></svg>`,
              value: formatRupiah(biaya),
              sub: `${jumlahAktivitas} aktivitas`,
            },
            {
              label: "Panen",
              icon: `<svg class="musim-tile-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M19.5 12c.93 0 1.78.28 2.5.76V8c0-1.1-.9-2-2-2h-6.29l-1.06-1.06 1.41-1.41-.71-.71-3.53 3.53.71.71 1.41-1.41L13 6.71V9c0 1.1-.9 2-2 2h-.54A5.98 5.98 0 0 1 12 15c0 .34-.04.67-.09 1h3.14c.25-2.25 2.14-4 4.45-4z"/><path d="M19.5 13c-1.93 0-3.5 1.57-3.5 3.5s1.57 3.5 3.5 3.5 3.5-1.57 3.5-3.5-1.57-3.5-3.5-3.5zm0 5c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zM4 9h5c0-1.1-.9-2-2-2H4c-.55 0-1 .45-1 1s.45 1 1 1zm5.83 4.82-.18-.47.93-.35a4.92 4.92 0 0 0-2.31-2.43l-.4.89-.46-.21.4-.9C7.26 10.13 6.64 10 6 10c-.53 0-1.04.11-1.52.26l.34.91-.47.18-.35-.93a4.92 4.92 0 0 0-2.43 2.31l.89.4-.21.46-.9-.4C1.13 13.74 1 14.36 1 15c0 .53.11 1.04.26 1.52l.91-.34.18.47-.93.35a4.92 4.92 0 0 0 2.31 2.43l.4-.89.46.21-.4.9c.55.22 1.17.35 1.81.35.53 0 1.04-.11 1.52-.26l-.34-.91.47-.18.35.93a4.92 4.92 0 0 0 2.43-2.31l-.89-.4.21-.46.9.4c.22-.55.35-1.17.35-1.81 0-.53-.11-1.04-.26-1.52l-.91.34zm-2.68 3.95c-1.53.63-3.29-.09-3.92-1.62-.63-1.53.09-3.29 1.62-3.92 1.53-.63 3.29.09 3.92 1.62.64 1.53-.09 3.29-1.62 3.92z"/></svg>`,
              value: `${panen.toLocaleString("id-ID")} kg`,
              sub: `${panenMusim.length} catatan`,
              valueClass: "positive",
              valueStyle: "color:var(--primary)",
            },
            {
              label: "Penjualan",
              icon: `<svg class="musim-tile-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M7 18c-1.1 0-1.99.9-1.99 2S5.9 22 7 22s2-.9 2-2-.9-2-2-2zM1 2v2h2l3.6 7.59-1.35 2.45c-.16.28-.25.61-.25.96 0 1.1.9 2 2 2h12v-2H7.42c-.14 0-.25-.11-.25-.25l.03-.12 1.2-2.18h7.45c.75 0 1.41-.41 1.75-1.03L21.7 5H5.21l-.94-2H1zm16 16c-1.1 0-1.99.9-1.99 2s.89 2 1.99 2 2-.9 2-2-.9-2-2-2z"/></svg>`,
              value: formatRupiah(pendapatan),
              sub: `${jumlahPembeli} pembeli`,
            },
            {
              label: laba >= 0 ? "Laba" : "Rugi",
              icon: `<svg class="musim-tile-icon" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="${laba >= 0 ? "m16 6 2.29 2.29-4.88 4.88-4-4L2 16.59 3.41 18l6-6 4 4 6.3-6.29L22 12V6z" : "m16 18 2.29-2.29-4.88-4.88-4 4L2 7.41 3.41 6l6 6 4-4 6.3 6.29L22 12v6z"}"/></svg>`,
              value: formatRupiah(Math.abs(laba)),
              sub: marginTeks,
              valueClass: laba >= 0 ? "positive" : "negative",
              valueStyle: `color:${laba >= 0 ? "var(--primary)" : "var(--danger)"}`,
            },
          ];
          musimCard.innerHTML = `
      <div class="musim-grid">
          <div class="musim-tile musim-tile-wide musim-tile-click musim-hero" role="button" tabindex="0"
               aria-label="Ganti lahan dan musim aktif"
               data-action="call" data-fn="openMusimSwitcher">
            ${foto ? `<div class="musim-hero-foto" style="background-image:url('img/komoditas/${foto}.jpg');background-image:image-set(url('img/komoditas/${foto}.webp') type('image/webp'), url('img/komoditas/${foto}.jpg') type('image/jpeg'))" aria-hidden="true"></div><div class="musim-hero-fade" aria-hidden="true"></div>` : ""}
            <div class="musim-hero-head">
              <span class="musim-hero-label">Musim aktif</span>
              <span class="musim-hero-switch" aria-hidden="true">⇄</span>
            </div>
            <div class="musim-hero-main">
              <span class="musim-hero-icon icon-mask" style="--icon:url('img/icons/filled-landscape.svg')" aria-hidden="true"></span>
              <div class="musim-hero-values">
                <div class="musim-hero-name">${escapeHtml(musim.komoditas)}</div>
                <div class="musim-hero-lahan">${lahan ? escapeHtml(lahan.nama) : "?"}</div>
                <div class="musim-hero-sub">Mulai ${formatTanggal(musim.tglMulai)} · hari ke-${hariBerjalan}</div>
              </div>
            </div>
          </div>
          ${buildMusimMetricTilesHtml(metricItems)}
        </div>${
        lahan && lahan.contoh
          ? '<div class="sample-note">Data contoh untuk uji tampilan, bukan data hasil penelitian lapangan.</div>'
          : ""
      }`;

          const maxVal = Math.max(pendapatan, biaya, 1);
          const pctP = Math.min(100, Math.round((pendapatan / maxVal) * 100));
          const pctB = Math.min(100, Math.round((biaya / maxVal) * 100));
          metricsGrid.innerHTML = `
        <div class="card card-chart-comparison" style="margin-bottom:10px;">
          <div class="card-title">Perbandingan Pendapatan vs Biaya</div>
          <div class="compare-row">
            <div class="compare-label"><span>Pendapatan</span><b>${formatRupiah(pendapatan)}</b></div>
            <div class="compare-track"><span class="compare-fill income" style="width:${pctP}%"></span></div>
          </div>
          <div class="compare-row">
            <div class="compare-label"><span>Biaya</span><b>${formatRupiah(biaya)}</b></div>
            <div class="compare-track"><span class="compare-fill expense" style="width:${pctB}%"></span></div>
          </div>
        </div>`;
        }

        const history = buildCombinedHistory();
        const recentEl = document.getElementById("recentAktivitas");
        if (history.length === 0) {
          recentEl.innerHTML = `<div class="empty-state"><div class="empty-icon">📝</div><div class="empty-text">Belum ada riwayat tercatat</div><button class="btn btn-primary btn-sm" data-action="navigate" data-page="lahan">Kelola Lahan</button></div>`;
        } else {
          recentEl.innerHTML = history.map(renderHistoryItem).join("");
        }
      }

      const HISTORY_ICONS = {
        aktivitas: "description",
        saprotan: "inventory_2",
        panen: "agriculture",
        jual: "payments",
        lahan: "landscape",
      };
      function renderHistoryItem(item) {
        const amountClass =
          item.type === "jual" ? "income" : item.type === "saprotan" ? "saprotan" : "expense";
        const amountColor =
          amountClass === "income" ? "var(--success)" : amountClass === "saprotan" ? "var(--secondary)" : "var(--danger)";
        const amount =
          item.amount != null
            ? `<div class="list-item-amount ${amountClass}" style="color:${amountColor}">${formatRupiah(item.amount)}</div>`
            : item.detail
              ? `<div class="list-item-amount detail">${escapeHtml(item.detail)}</div>`
              : `<div class="list-item-amount">-</div>`;
        return `
        <div class="history-item history-${item.type}">
          <span class="history-icon" style="--icon:url('img/icons/filled-${HISTORY_ICONS[item.type] || "description"}.svg')" aria-hidden="true"></span>
          <div class="list-item-main">
            <div class="list-item-title">${escapeHtml(item.title)}</div>
            <div class="list-item-sub">${formatTanggal(item.tanggal)} · ${escapeHtml(item.subtitle || "-")}</div>
          </div>
          ${amount}
        </div>`;
      }

      function buildCombinedHistory() {
        const items = [];

        // Aktivitas
        getAktivitasAll().forEach((a) => {
          const m = getMusimById(a.musimId);
          const l = m ? getLahanById(m.lahanId) : null;
          items.push({
            type: "aktivitas",
            tanggal: a.tanggal,
            title: a.jenis + (a.kategori ? " · " + a.kategori : ""),
            subtitle: (l ? l.nama : "-") + (a.sarana ? " · " + a.sarana : "") + (a.jumlah ? " · " + a.jumlah + " " + a.satuan : ""),
            amount: (Number(a.nominal) || 0) + nilaiStokAktivitas(a),
            sortId: Number(a.id) || 0,
          });
        });

        // Panen
        state.data.panen.forEach((p) => {
          const m = getMusimById(p.musimId);
          const l = m ? getLahanById(m.lahanId) : null;
          items.push({
            type: "panen",
            tanggal: p.tglPanen,
            title: "Panen " + (m ? m.komoditas : ""),
            subtitle: l ? l.nama : "-",
            amount: null,
            detail: p.kuantitas + " " + p.satuan,
            sortId: Number(p.id) || 0,
          });
          // Penjualan: multi-buyer penjualan[] + legacy
          salesOf(p).forEach((s) => {
            if ((Number(s.hargaSatuan) || 0) <= 0 && !s.tglJual) return;
            items.push({
              type: "jual",
              tanggal: s.tglJual || p.tglJual || p.tglPanen,
              title: "Jual " + (m ? m.komoditas : ""),
              subtitle: (s.pembeli || "-") + " · " + (s.kuantitasJual || 0) + " " + (s.satuan || p.satuan) + " × Rp " + formatRupiah(s.hargaSatuan || 0),
              amount: (Number(s.kuantitasJual) || 0) * (Number(s.hargaSatuan) || 0),
              sortId: Number(s.id ?? p.id) || 0,
            });
          });
        });

        // Lahan events (create / close / start)
        state.data.lahan.forEach((l) => {
          // created
          items.push({
            type: "lahan",
            tanggal: (l.createdAt || today()).substring(0, 10),
            title: "Lahan dibuat",
            subtitle: l.nama + (l.luas ? " · " + l.luas + " m²" : ""),
            amount: null,
            sortId: Number(l.id) || 0,
          });
        });
        state.data.musimTanam.forEach((m) => {
          const l = getLahanById(m.lahanId);
          items.push({
            type: "lahan",
            tanggal: m.tglMulai,
            title: "Musim mulai",
            subtitle: (m.komoditas || "-") + (l ? " · " + l.nama : ""),
            amount: null,
            sortId: Number(m.id) || 0,
          });
          if (m.tglSelesai) {
            items.push({
              type: "lahan",
              tanggal: m.tglSelesai,
              title: "Musim selesai",
              subtitle: (m.komoditas || "-") + (l ? " · " + l.nama : ""),
              amount: null,
              sortId: Number(m.id) || 0,
            });
          }
        });

        // Sort desc by tanggal
        // Riwayat stok; baris yatim (item sudah dihapus) dilewati.
        const sapIds = new Set(getSaprotanList().map((s) => s.id));
        (state.data.riwayatStok || []).forEach((r) => {
          const sid = Number(r.saprotanId) || 0;
          if (sid > 0 && !sapIds.has(sid)) return;
          items.push({
            type: "saprotan",
            tanggal: r.tanggal || today(),
            title: r.nama || "Saprotan",
            subtitle:
              (r.jenis === "masuk" ? "Stok masuk" : "Koreksi stok") +
              (r.kategori ? " · " + r.kategori : ""),
            amount: Number(r.totalHarga) || 0,
            sortId: Number(r.id) || 0,
          });
        });

        // Urut utama tanggal; pada tanggal yang sama yang paling baru dicatat
        // (id terbesar, berbasis waktu pembuatan) tampil lebih dulu. Sama
        // dengan Android (Models.kt buildCombinedHistory).
        items.sort((a, b) => {
          const byDate = (b.tanggal || "").localeCompare(a.tanggal || "");
          if (byDate !== 0) return byDate;
          return (Number(b.sortId) || 0) - (Number(a.sortId) || 0);
        });
        return items;
      }

