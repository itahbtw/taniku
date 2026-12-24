      // ============ THEME ============
      const MOON_ICON =
        '<path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z" />';
      const SUN_ICON =
        '<circle cx="12" cy="12" r="4" />' +
        '<path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41' +
        'M2 12h2M20 12h2M4.93 19.07l1.41-1.41M17.66 6.34l1.41-1.41" />';

      function preferredTheme() {
        const saved = kvGet(THEME_KEY);
        if (saved === "dark" || saved === "light" || saved === "amoled") return saved;
        if (
          browserWindow.matchMedia &&
          browserWindow.matchMedia("(prefers-color-scheme: dark)").matches
        ) {
          return "dark";
        }
        return "light";
      }

      function applyTheme(theme) {
        const dark = theme === "dark" || theme === "amoled";
        document.documentElement.setAttribute("data-theme", dark ? "dark" : "light");
        document.documentElement.setAttribute("data-amoled", theme === "amoled" ? "1" : "0");
        const meta = document.querySelector('meta[name="theme-color"]');
        if (meta) meta.setAttribute("content", dark ? "#121814" : "#2e7d32");
        const button = document.getElementById("themeButton");
        if (button) {
          const label = dark ? "Kembali ke mode terang" : "Aktifkan mode gelap";
          button.title = label;
          button.setAttribute("aria-label", label);
          const svg = button.querySelector("svg");
          if (svg) svg.innerHTML = dark ? SUN_ICON : MOON_ICON;
        }
        state.theme = dark ? "dark" : "light";
        if (
          browserWindow.TanikuAndroid &&
          typeof TanikuAndroid.setDarkMode === "function"
        ) {
          TanikuAndroid.setDarkMode(dark);
        }
      }

      function toggleTheme() {
        const next =
          document.documentElement.getAttribute("data-theme") === "dark"
            ? "light"
            : "dark";
        kvSet(THEME_KEY, next);
        applyTheme(next);
        renderCurrentPage();
      }

      function applyPalette(key) {
        const found = PALETTES.some((p) => p.key === key) ? key : "green";
        document.documentElement.setAttribute("data-palette", found);
      }

      function pilihPalette(key) {
        kvSet(PALETTE_KEY, key);
        applyPalette(key);
        openThemeSheet();
      }

      function setThemeModeWeb(mode) {
        if (mode === "system") kvRemove(THEME_KEY);
        else kvSet(THEME_KEY, mode);
        applyTheme(mode === "system" ? preferredTheme() : mode);
        renderCurrentPage();
        openThemeSheet();
      }

      function openThemeSheet() {
        const mode = kvGet(THEME_KEY) || "system";
        const active = kvGet(PALETTE_KEY) || "green";
        const groups = [...new Set(PALETTES.map((p) => p.group))];
        openModal(
          "Tema & warna",
          `
    <div class="theme-section">
      <div class="theme-caption">Mode</div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        ${[
          ["system", "Sistem"],
          ["light", "Terang"],
          ["dark", "Gelap"],
          ["amoled", "AMOLED"],
        ]
          .map(
            ([key, label]) =>
              `<button type="button" class="btn ${mode === key ? "btn-primary" : "btn-outline"}" data-action="set-theme-mode" data-arg="${key}">${label}</button>`,
          )
          .join("")}
      </div>
    </div>
    ${groups
      .map(
        (group) => `
      <div class="theme-section" style="margin-top:16px;">
        <div class="theme-caption">${group}</div>
        <div class="menu-list">
          ${PALETTES.filter((p) => p.group === group)
            .map(
              (p, i, arr) => `
            <button type="button" class="menu-item" data-action="pilih-palette" data-arg="${p.key}">
              <span class="menu-icon" style="width:26px;height:26px;border-radius:50%;background:${p.swatch};"></span>
              <span style="flex:1;text-align:left;">${p.label}</span>
              ${active === p.key ? "<span>✓</span>" : ""}
            </button>`,
            )
            .join("")}
        </div>
      </div>`,
      )
      .join("")}`,
        );
      }

