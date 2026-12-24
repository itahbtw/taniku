      // ============ HELPERS ============
      function setSearch(key, value) {
        state.search[key] = String(value || "").toLowerCase();
        if (key === "lahan") renderLahan();
        if (key === "aktivitas") renderAktivitas();
        if (key === "panen") renderPanen();
        if (key === "saprotan") renderSaprotan();
      }

      function clearSearch(key) {
        state.search[key] = "";
        const input = document.getElementById(
          "search" + key.charAt(0).toUpperCase() + key.slice(1),
        );
        if (input) {
          input.value = "";
          input.focus();
        }
        if (key === "lahan") renderLahan();
        if (key === "aktivitas") renderAktivitas();
        if (key === "panen") renderPanen();
        if (key === "saprotan") renderSaprotan();
      }

      function setDateFilter(key, part, value) {
        state.dateFilter[key][part] = value || "";
        state.listLimit[key] = 50;
        if (key === "aktivitas") renderAktivitas();
        if (key === "panen") renderPanen();
        if (key === "saprotan") renderSaprotan();
      }

      function openLahanListFilter() {
        const f = state.lahanFilter;
        const lahanList = getLahanList();
        // Lokasi unik yang sudah ada (tanpa perlu mengetik)
        const lokasiList = Array.from(
          new Set(
            lahanList
              .map((l) => String(l.lokasi || "").trim())
              .filter((v) => v !== ""),
          ),
        ).sort((a, b) => a.localeCompare(b));
        const lokasiOptions = lokasiList
          .map(
            (loc) =>
              `<option value="${escapeHtml(loc)}" ${f.lokasi === loc ? "selected" : ""}>${escapeHtml(loc)}</option>`,
          )
          .join("");
        const komoditasList = Array.from(
          new Set(
            state.data.musimTanam
              .map((m) => String(m.komoditas || "").trim())
              .filter((v) => v !== ""),
          ),
        ).sort((a, b) => a.localeCompare(b));
        openModal(
          "Filter Lahan",
          `
    <div class="form-group">
      <label class="form-label">Lokasi</label>
      <select class="form-select" data-change="set-lahan-filter" data-arg="lokasi">
        <option value="" ${f.lokasi === "" ? "selected" : ""}>Semua lokasi</option>
        ${lokasiOptions}
      </select>
    </div>
    <div class="form-group">
      <label class="form-label">Komoditas</label>
      <select class="form-select" data-change="set-lahan-filter" data-arg="komoditas">
        <option value="" ${f.komoditas === "" ? "selected" : ""}>Semua komoditas</option>
        ${komoditasList.map((k) => `<option value="${escapeHtml(k)}" ${f.komoditas === k ? "selected" : ""}>${escapeHtml(k)}</option>`).join("")}
      </select>
    </div>
    <div class="form-row">
      <label class="auth-field">Min (m²)
        <input class="form-input" type="number" min="0" inputmode="numeric" value="${escapeHtml(f.luasMin)}" placeholder="0" data-input="set-lahan-filter" data-arg="luasMin">
      </label>
      <label class="auth-field">Maks (m²)
        <input class="form-input" type="number" min="0" inputmode="numeric" value="${escapeHtml(f.luasMax)}" placeholder="∞" data-input="set-lahan-filter" data-arg="luasMax">
      </label>
    </div>
    <button type="button" class="btn btn-outline" style="width:100%;margin-top:10px;" data-action="call" data-fn="resetLahanFilter">Reset filter</button>`
        );
      }

      function setLahanFilter(part, value) {
        state.lahanFilter[part] = value || "";
        renderLahan();
      }

      function resetLahanFilter() {
        state.lahanFilter = { lokasi: "", komoditas: "", luasMin: "", luasMax: "" };
        const search = document.getElementById("searchLahan");
        state.search.lahan = "";
        if (search) search.value = "";
        closeModal();
        renderLahan();
      }

      function showMoreList(key) {
        state.listLimit[key] = (state.listLimit[key] || 50) + 50;
        if (key === "aktivitas") renderAktivitas();
        if (key === "panen") renderPanen();
        if (key === "saprotan") renderSaprotan();
      }

      function showToast(msg, type = "", action) {
        const t = document.getElementById("toast");
        t._action = action && typeof action.callback === "function" ? action : null;
        t.innerHTML =
          "<span>" +
          escapeHtml(msg) +
          "</span>" +
          (t._action
            ? `<button type="button" class="toast-action" data-action="call" data-fn="runToastAction">${escapeHtml(t._action.label)}</button>`
            : "");
        t.className = "toast show " + (type || "");
        clearTimeout(t._timer);
        t._timer = setTimeout(() => {
          t.className = "toast " + (type || "");
          t._action = null;
        }, t._action ? 6000 : 2500);
      }

      function runToastAction() {
        const t = document.getElementById("toast");
        if (!t || !t._action) return;
        const action = t._action;
        t._action = null;
        clearTimeout(t._timer);
        t.className = "toast";
        action.callback();
      }

