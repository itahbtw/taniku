      // ============ RENDER: LAHAN ============
      function renderLahan() {
        let lahanList = getLahanList();
        const query = state.search.lahan;
        if (query) {
          lahanList = lahanList.filter((l) =>
            [l.nama, l.lokasi, l.luas, ...getLahanMusim(l.id).map((m) => m.komoditas)]
              .join(" ")
              .toLowerCase()
              .includes(query),
          );
        }
        const f = state.lahanFilter;
        if (f.lokasi) {
          lahanList = lahanList.filter((l) =>
            String(l.lokasi || "")
              .toLowerCase()
              .includes(f.lokasi.toLowerCase()),
          );
        }
        if (f.komoditas) {
          lahanList = lahanList.filter((l) =>
            getLahanMusim(l.id).some(
              (m) => String(m.komoditas || "").toLowerCase() === f.komoditas.toLowerCase(),
            ),
          );
        }
        if (f.luasMin !== "") {
          lahanList = lahanList.filter((l) => Number(l.luas) >= Number(f.luasMin));
        }
        if (f.luasMax !== "") {
          lahanList = lahanList.filter((l) => Number(l.luas) <= Number(f.luasMax));
        }
        const filterActive = !!(f.lokasi || f.komoditas || f.luasMin !== "" || f.luasMax !== "");
        const filterBtn = document.getElementById("lahanFilterBtn");
        if (filterBtn) {
          filterBtn.classList.toggle("has-filter", filterActive);
          filterBtn.classList.toggle("btn-primary", filterActive);
          filterBtn.classList.toggle("btn-outline", !filterActive);
          filterBtn.setAttribute("aria-label", filterActive ? "Filter aktif" : "Filter");
        }
        const el = document.getElementById("lahanList");
        if (lahanList.length === 0) {
          const filtered = query || f.lokasi || f.komoditas || f.luasMin !== "" || f.luasMax !== "";
          el.innerHTML = filtered
            ? `<div class="empty-state"><div class="empty-icon">🔍</div><div class="empty-text">Tidak ada lahan yang cocok.<br>Coba ubah pencarian atau filter.</div></div>`
            : `<div class="empty-state"><div class="empty-icon">🌱</div><div class="empty-text">Belum ada lahan.<br>Tap "+ Lahan" untuk menambahkan.</div><button class="btn btn-primary btn-sm" onclick="openLahanModal()">+ Lahan</button></div>`;
          return;
        }
        el.innerHTML = lahanList
          .map((l, i) => {
            const musim = getLahanMusim(l.id);
            const aktif = musim.find((m) => m.status === "aktif");
            const musimIds = musim.map((m) => m.id);
            const aktivitasCount = state.data.aktivitas.filter((a) =>
              musimIds.includes(a.musimId),
            ).length;
            const panenCount = state.data.panen.filter((p) =>
              musimIds.includes(p.musimId),
            ).length;
            return `
      <div class="card ${groupedClass(i, lahanList.length)}" data-sel-id="${l.id}">
        <div style="display:flex; justify-content:space-between; align-items:flex-start;">
          <div>
            <div class="card-title">${escapeHtml(l.nama)}${l.contoh ? ' <span class="chip chip-contoh">Data contoh</span>' : ""}</div>
            <div class="card-sub">${l.luas.toLocaleString("id-ID")} m² · ${escapeHtml(l.lokasi)}</div>
            <div class="card-sub" style="margin-top:4px;">${musim.length} musim · ${aktivitasCount} aktivitas · ${panenCount} panen</div>
          </div>
        </div>
        ${
          aktif
            ? `<div style="background:var(--primary-bg); border-radius:8px; padding:10px;">
               <div style="display:flex; justify-content:space-between; align-items:center; gap:8px;">
                 <div style="min-width:0;">
                   <span class="chip">Aktif</span>
                   <span style="font-weight:600; margin-left:6px; font-size:13px;">${escapeHtml(aktif.komoditas)}</span>
                   <div class="card-sub" style="margin-top:4px;">Sejak ${formatTanggal(aktif.tglMulai)}</div>
                 </div>
                 <button class="btn btn-sm btn-tonal-warning" onclick="event.stopPropagation(); closeMusim(${aktif.id})">Tutup</button>
               </div>
             </div>`
            : `<button class="btn btn-outline btn-sm btn-block" style="margin-top:8px;" onclick="event.stopPropagation(); openMusimModal(${l.id})">+ Buat Musim Tanam</button>`
        }
      </div>`;
          })
          .join("");
        bindCards("lahan", "editLahan", lahanList);
      }

