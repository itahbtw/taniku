      // ============ RENDER: LAPORAN ============
      function renderLaporan() {
        const allMusim = state.data.musimTanam.filter((m) =>
          getLahanList().some((l) => l.id === m.lahanId),
        );
        const el = document.getElementById("laporanPrintArea");
        if (allMusim.length === 0) {
          el.innerHTML = `<div class="empty-state"><div class="empty-icon">📊</div><div class="empty-text">Belum ada musim tanam untuk dilaporkan.</div><button class="btn btn-primary btn-sm" data-action="navigate" data-page="lahan">Kelola Lahan</button></div>`;
          return;
        }
        const selectedId =
          Number(kvGet("taniku_report_musim")) || el._selectedMusimId || allMusim[0].id;
        const musim = allMusim.find((m) => m.id === selectedId) || allMusim[0];
        const lahan = getLahanById(musim.lahanId);
        const { biaya, pendapatan, laba } = hitungLabaRugi(musim.id);
        const aktivitas = getAktivitasForMusim(musim.id);
        const panen = getPanenForMusim(musim.id);

        const barisPenjualan = [];
        panen.forEach((p) => {
          const sales = salesOf(p);
          if (sales.length === 0) {
            barisPenjualan.push(
              `<div class="laporan-row"><span class="label" style="color:var(--text-muted);">Belum dijual · ${p.kuantitas.toLocaleString("id-ID")} ${escapeHtml(p.satuan)}</span><span class="value">Rp 0</span></div>`,
            );
            return;
          }
          sales.forEach((s) => {
            const qty = Number(s.kuantitasJual) || 0;
            const nilai = qty * (Number(s.hargaSatuan) || 0);
            barisPenjualan.push(
              `<div class="laporan-row"><span class="label">${escapeHtml(s.pembeli || "Pembeli")} (${qty.toLocaleString("id-ID")} ${escapeHtml(s.satuan || p.satuan)})</span><span class="value">${formatRupiah(nilai)}</span></div>`,
            );
          });
        });

        const biayaByKat = {};
        aktivitas.forEach((a) => {
          const total = (Number(a.nominal) || 0) + nilaiStokAktivitas(a);
          biayaByKat[a.kategori] = (biayaByKat[a.kategori] || 0) + total;
        });

        const analitik = hitungAnalitikPanen(panen, biaya, pendapatan, laba);

        el._selectedMusimId = musim.id;
        kvSet("taniku_report_musim", String(musim.id));

        el.innerHTML = `
    <div class="card">
      <div class="form-group no-print">
        <label class="form-label">Pilih Musim Tanam</label>
        <select class="form-select" data-change="laporan-musim">
          ${allMusim
            .map((m) => {
              const l = getLahanById(m.lahanId);
              return `<option value="${m.id}" ${m.id === musim.id ? "selected" : ""}>${escapeHtml(m.komoditas)} · ${l ? escapeHtml(l.nama) : "-"} (${m.status === "aktif" ? "Aktif" : "Selesai"})</option>`;
            })
            .join("")}
        </select>
      </div>

      <div style="text-align:center; padding:12px 0; border-bottom:2px solid var(--text); margin-bottom:14px;">
        <div class="laporan-heading" style="font-size:18px; font-weight:700;">LAPORAN LABA-RUGI</div>
        <div style="font-size:14px; font-weight:600; margin-top:4px;">${escapeHtml(musim.komoditas)} · ${lahan ? escapeHtml(lahan.nama) : "-"}</div>
        <div style="font-size:12px; color:var(--text-muted); margin-top:2px;">
          Musim ${escapeHtml(String(musim.tglMulai).substring(0, 4))} · ${formatTanggal(musim.tglMulai)} s.d. ${musim.tglSelesai ? formatTanggal(musim.tglSelesai) : "sekarang"}
        </div>
      </div>

      <div class="laporan-section">
        <div style="font-weight:700; font-size:13px; text-transform:uppercase; color:var(--primary); margin-bottom:8px;">Pendapatan</div>
        ${
          barisPenjualan.length
            ? barisPenjualan.join("")
            : `<div class="laporan-row"><span class="label" style="color:var(--text-muted);">Belum ada penjualan</span><span class="value">Rp 0</span></div>`
        }
        <div class="laporan-row total"><span class="label">Total Pendapatan</span><span class="value" style="color:var(--success);">${formatRupiah(pendapatan)}</span></div>
      </div>

      <div class="laporan-section">
        <div style="font-weight:700; font-size:13px; text-transform:uppercase; color:var(--primary); margin-bottom:8px;">Biaya Produksi</div>
        ${
          Object.keys(biayaByKat).length === 0
            ? `<div class="laporan-row"><span class="label" style="color:var(--text-muted);">Belum ada biaya</span><span class="value">Rp 0</span></div>`
            : Object.entries(biayaByKat)
                .map(
                  ([kat, val]) =>
                    `<div class="laporan-row"><span class="label">${escapeHtml(kat)}</span><span class="value">${formatRupiah(val)}</span></div>`,
                )
                .join("")
        }
        <div class="laporan-row total"><span class="label">Total Biaya</span><span class="value" style="color:var(--danger);">${formatRupiah(biaya)}</span></div>
      </div>

      <div class="laba-box ${laba < 0 ? "rugi" : ""}">
        <div class="laba-label">${laba >= 0 ? "Laba Bersih" : "Rugi"}</div>
        <div class="laba-value">${formatRupiah(laba)}</div>
      </div>

      ${
        analitik.hasData
          ? `<div class="analytics-section">
        <div class="analytics-title">Analitik Panen &amp; Harga</div>
        <div class="analytics-grid">
          <div class="analytics-tile">
            <span>Biaya / ${escapeHtml(analitik.satuan)}</span>
            <b>${analitik.hpp != null ? formatRupiah(analitik.hpp) : "-"}</b>
          </div>
          <div class="analytics-tile">
            <span>Rata-rata jual / ${escapeHtml(analitik.satuan)}</span>
            <b>${analitik.avgHarga != null ? formatRupiah(analitik.avgHarga) : "-"}</b>
          </div>
          <div class="analytics-tile">
            <span>Rentang harga</span>
            <b>${analitik.minHarga != null ? `${formatRupiah(analitik.minHarga)} – ${formatRupiah(analitik.maxHarga)}` : "-"}</b>
          </div>
          <div class="analytics-tile">
            <span>Margin laba</span>
            <b style="color:${analitik.marginPct != null && analitik.marginPct < 0 ? "var(--danger)" : "var(--primary)"}">${analitik.marginPct != null ? `${analitik.marginPct}%` : "-"}</b>
          </div>
        </div>
        ${
          analitik.points.length >= 2
            ? `<div class="card chart-card no-print" style="margin-top:10px;">
          <div class="card-title">Tren Harga Jual / ${escapeHtml(analitik.satuan)}</div>
          <div class="chart-wrap"><canvas id="hargaChart"></canvas></div>
        </div>`
            : ""
        }
      </div>`
          : ""
      }

      <div class="chart-grid no-print">
        <div class="card chart-card">
          <div class="card-title">Grafik Biaya per Kategori</div>
          <div class="chart-wrap"><canvas id="biayaChart"></canvas></div>
        </div>
        <div class="card chart-card">
          <div class="card-title">Perbandingan Pendapatan vs Biaya</div>
          <div class="chart-wrap"><canvas id="pendapatanChart"></canvas></div>
        </div>
      </div>

      <div style="text-align:center; font-size:11px; color:var(--text-muted); margin-top:16px; padding-top:12px; border-top:1px dashed var(--border);">
        Dicetak: ${new Date().toLocaleString("id-ID")}
      </div>
    </div>`;
        renderLaporanCharts(biayaByKat, pendapatan, biaya, analitik.points);
      }

      function hitungAnalitikPanen(panenList, biaya, pendapatan, laba) {
        const list = Array.isArray(panenList) ? panenList : [];
        const totalPanen = list.reduce((s, p) => s + (Number(p.kuantitas) || 0), 0);
        const satuan = list.length && list[0].satuan ? String(list[0].satuan) : "kg";
        let sumQty = 0;
        let sumVal = 0;
        let minHarga = null;
        let maxHarga = null;
        const points = [];
        list.forEach((p) => {
          salesOf(p).forEach((s) => {
            const qty = Number(s.kuantitasJual) || 0;
            const harga = Number(s.hargaSatuan) || 0;
            if (qty > 0 && harga > 0) {
              sumQty += qty;
              sumVal += qty * harga;
              if (minHarga == null || harga < minHarga) minHarga = harga;
              if (maxHarga == null || harga > maxHarga) maxHarga = harga;
              points.push({
                tanggal: s.tglJual || p.tglPanen || "",
                harga,
                label: s.pembeli || "Pembeli",
              });
            }
          });
        });
        points.sort((a, b) => String(a.tanggal).localeCompare(String(b.tanggal)));
        return {
          hasData: totalPanen > 0 || points.length > 0,
          satuan,
          totalPanen,
          hpp: totalPanen > 0 ? Math.round(biaya / totalPanen) : null,
          avgHarga: sumQty > 0 ? Math.round(sumVal / sumQty) : null,
          minHarga,
          maxHarga,
          marginPct: pendapatan > 0 ? Math.round((laba / pendapatan) * 100) : null,
          points,
        };
      }

      let chartLoadCallbacks = [];
      function ensureChart(callback) {
        if (typeof Chart !== "undefined") {
          callback();
          return;
        }
        chartLoadCallbacks.push(callback);
        if (browserWindow.__tanikuChartLoading) return;
        browserWindow.__tanikuChartLoading = true;
        const script = document.createElement("script");
        script.src = "chart.umd.min.js";
        script.onload = () => {
          browserWindow.__tanikuChartLoading = false;
          const queue = chartLoadCallbacks;
          chartLoadCallbacks = [];
          queue.forEach((fn) => fn());
        };
        script.onerror = () => {
          browserWindow.__tanikuChartLoading = false;
          chartLoadCallbacks = [];
        };
        document.head.appendChild(script);
      }

      function renderLaporanCharts(biayaByKat, pendapatan, biaya, pricePoints) {
        ensureChart(() => {
          if (typeof Chart === "undefined") return;
          const labels = Object.keys(biayaByKat);
          const data = Object.values(biayaByKat);
          const dark = document.documentElement.getAttribute("data-theme") === "dark";
          const textColor = dark ? "#a8b8ad" : "#5a665c";
          const strongColor = dark ? "#e4ede5" : "#17211a";
          const gridColor = dark ? "rgba(255,255,255,.08)" : "rgba(0,0,0,.06)";
          if (dark) Chart.defaults.color = "#a8b8ad";
          // 1 warna = 1 shade (tidak banyak shade mirip). Distinct + variatif.
          const colors = dark
            ? ["#66bb6a", "#ffa726", "#ef5350", "#42a5f5", "#ba68c8", "#26c6da", "#ffee58", "#8d6e63", "#ec407a", "#5c6bc0", "#26a69a", "#9ccc65", "#78909c", "#ff7043", "#ab47bc", "#29b6f6"]
            : ["#2e7d32", "#f57c00", "#d32f2f", "#1976d2", "#8e24aa", "#0097a7", "#fbc02d", "#5d4037", "#c2185b", "#3949ab", "#00897b", "#558b2f", "#616161", "#e64a19", "#ad1457", "#0288d1"];

          const c1 = document.getElementById("biayaChart");
          if (c1) {
            if (c1._chart) c1._chart.destroy();
            const totalBiaya = data.reduce((sum, value) => sum + value, 0);
            c1._chart = new Chart(c1, {
              type: "doughnut",
              data: {
                labels,
                datasets: [
                  {
                    data,
                    backgroundColor: labels.map((_, i) => colors[i % colors.length]),
                    borderColor: dark ? "#1e2723" : "#ffffff",
                    borderWidth: 2,
                    hoverOffset: 6,
                  },
                ],
              },
              options: {
                cutout: "68%",
                layout: { padding: 4 },
                animation: false,
                maintainAspectRatio: false,
                responsive: true,
                plugins: {
                  legend: {
                    position: "bottom",
                    labels: {
                      usePointStyle: true,
                      pointStyle: "circle",
                      boxWidth: 7,
                      boxHeight: 7,
                      padding: 12,
                      color: textColor,
                    },
                  },
                  tooltip: {
                    callbacks: {
                      label: (ctx) =>
                        " " + ctx.label + ": " + formatRupiah(ctx.parsed) +
                        (totalBiaya > 0 ? " (" + Math.round((ctx.parsed / totalBiaya) * 100) + "%)" : ""),
                    },
                  },
                },
              },
              plugins: [
                {
                  id: "centerTotal",
                  afterDraw(chart) {
                    const area = chart.chartArea;
                    if (!area) return;
                    const ctx = chart.ctx;
                    const x = (area.left + area.right) / 2;
                    const y = (area.top + area.bottom) / 2;
                    ctx.save();
                    ctx.textAlign = "center";
                    ctx.fillStyle = textColor;
                    ctx.font = "600 10px sans-serif";
                    ctx.fillText("TOTAL BIAYA", x, y - 9);
                    ctx.fillStyle = strongColor;
                    ctx.font = "800 15px sans-serif";
                    ctx.fillText(formatRupiah(totalBiaya), x, y + 9);
                    ctx.restore();
                  },
                },
              ],
            });
          }

          const c2 = document.getElementById("pendapatanChart");
          if (c2) {
            if (c2._chart) c2._chart.destroy();
            const maxValue = Math.max(pendapatan, biaya, 1);
            c2._chart = new Chart(c2, {
              type: "bar",
              data: {
                labels: ["Pendapatan", "Biaya"],
                datasets: [
                  {
                    data: [pendapatan, biaya],
                    backgroundColor: dark ? ["#66bb6a", "#ef5350"] : ["#2e7d32", "#c5372f"],
                    borderRadius: 8,
                    borderSkipped: false,
                    barPercentage: 0.55,
                    categoryPercentage: 0.7,
                  },
                ],
              },
              options: {
                layout: { padding: { top: 20 } },
                animation: false,
                maintainAspectRatio: false,
                responsive: true,
                plugins: {
                  legend: { display: false },
                  tooltip: {
                    callbacks: { label: (ctx) => " " + formatRupiah(ctx.parsed.y) },
                  },
                },
                scales: {
                  x: {
                    grid: { display: false },
                    border: { display: false },
                    ticks: { color: textColor, font: { weight: "600" } },
                  },
                  y: {
                    beginAtZero: true,
                    suggestedMax: maxValue * 1.15,
                    border: { display: false },
                    grid: { color: gridColor },
                    ticks: {
                      color: textColor,
                      callback: (value) => formatRupiah(value),
                    },
                  },
                },
              },
              plugins: [
                {
                  id: "barValues",
                  afterDatasetsDraw(chart) {
                    const ctx = chart.ctx;
                    chart.getDatasetMeta(0).data.forEach((bar, index) => {
                      ctx.save();
                      ctx.textAlign = "center";
                      ctx.fillStyle = strongColor;
                      ctx.font = "800 12px sans-serif";
                      ctx.fillText(formatRupiah(chart.data.datasets[0].data[index]), bar.x, bar.y - 8);
                      ctx.restore();
                    });
                  },
                },
              ],
            });
          }

          const c3 = document.getElementById("hargaChart");
          if (c3 && Array.isArray(pricePoints) && pricePoints.length >= 2) {
            if (c3._chart) c3._chart.destroy();
            const lineColor = dark ? "#66bb6a" : "#2e7d32";
            const fillColor = dark ? "rgba(102,187,106,0.16)" : "rgba(46,125,50,0.12)";
            c3._chart = new Chart(c3, {
              type: "line",
              data: {
                labels: pricePoints.map((pt) => (pt.tanggal ? formatTanggal(pt.tanggal) : pt.label)),
                datasets: [
                  {
                    label: "Harga Jual",
                    data: pricePoints.map((pt) => pt.harga),
                    borderColor: lineColor,
                    backgroundColor: fillColor,
                    fill: true,
                    tension: 0.3,
                    pointRadius: 4,
                    pointHoverRadius: 6,
                    pointBackgroundColor: lineColor,
                  },
                ],
              },
              options: {
                animation: false,
                maintainAspectRatio: false,
                responsive: true,
                plugins: {
                  legend: { display: false },
                  tooltip: {
                    callbacks: {
                      label: (ctx) => " " + formatRupiah(ctx.parsed.y),
                    },
                  },
                },
                scales: {
                  x: {
                    grid: { display: false },
                    border: { display: false },
                    ticks: { color: textColor, maxRotation: 30, autoSkip: true },
                  },
                  y: {
                    beginAtZero: false,
                    border: { display: false },
                    grid: { color: gridColor },
                    ticks: {
                      color: textColor,
                      callback: (value) => formatRupiah(value),
                    },
                  },
                },
              },
            });
          }
        });
      }

