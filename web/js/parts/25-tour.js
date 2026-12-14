      // ============ TUR PANDUAN (COACH MARKS) ============
      // Selaras dengan CoachMarks.kt di aplikasi Android: area di luar target
      // digelapkan, target diterangi lubang bercahaya 24px, penjelasan menempel
      // di dekatnya. Tur hanya menampilkan langkah yang targetnya terlihat.
      const COACH_STEPS = [
        {
          selector: "#activeMusimCard",
          title: "Musim aktif",
          body: "Ini kartu musim yang sedang berjalan. Ketuk untuk mengganti musim aktif — semua ringkasan dan laporan mengikuti musim ini.",
        },
        {
          selector: "#metricsGrid > *:first-child",
          title: "Biaya, panen, penjualan, laba",
          body: "Empat kartu ini ringkasan musim aktif. Ketuk Biaya, Panen, Penjualan, atau Laba untuk langsung membuka Laporan dengan fokusnya.",
        },
        {
          selector: "#homeFab",
          title: "Catat cepat",
          body: "Tombol + membuka aksi cepat: catat Lahan, Aktivitas, Panen, dan Saprotan baru tanpa berpindah tab.",
        },
        {
          selector: '.bottom-nav .nav-item[data-page="saprotan"]',
          title: "Saprotan",
          body: "Di tab ini stok pupuk, pestisida, benih/bibit, dan alat tercatat. Stok berkurang otomatis saat dipakai di aktivitas.",
        },
        {
          selector: "#menuButton",
          title: "Menu akun & tema",
          body: "Dari titik tiga ini ada akun dan sinkron, cadangan data, Tema & warna (mode terang/gelap dan pilihan warna), bantuan, dan cek update.",
        },
      ];
      let coachIndex = 0;
      let coachActive = false;
      let coachEls = null;
      let coachScrollTicking = false;

      function coachVisibleSteps() {
        const out = [];
        for (const step of COACH_STEPS) {
          const el = document.querySelector(step.selector);
          if (!el) continue;
          const rect = el.getBoundingClientRect();
          const cs = browserWindow.getComputedStyle(el);
          if (rect.width < 8 || rect.height < 8 || cs.display === "none" || cs.visibility === "hidden") {
            continue;
          }
          out.push({ title: step.title, body: step.body, el: el, rect: rect });
        }
        return out;
      }

      function ensureCoachEls() {
        if (coachEls) return coachEls;
        const highlight = document.createElement("div");
        highlight.id = "coachHighlight";
        highlight.className = "coach-highlight";
        highlight.hidden = true;
        const card = document.createElement("div");
        card.id = "coachCard";
        card.className = "coach-card";
        card.hidden = true;
        card.innerHTML =
          '<h3 id="coachTitle"></h3>' +
          '<div class="coach-body" id="coachBody"></div>' +
          '<div class="coach-actions">' +
          '<span class="coach-count" id="coachCount"></span>' +
          '<button type="button" class="btn btn-outline btn-sm" id="coachSkip">Lewati</button>' +
          '<button type="button" class="btn btn-outline btn-sm" id="coachBack">Kembali</button>' +
          '<button type="button" class="btn btn-primary btn-sm" id="coachNext">Selanjutnya</button>' +
          "</div>";
        document.body.appendChild(highlight);
        document.body.appendChild(card);
        card.querySelector("#coachSkip").addEventListener("click", finishCoachTour);
        card.querySelector("#coachBack").addEventListener("click", function () {
          coachIndex = Math.max(0, coachIndex - 1);
          renderCoachStep();
        });
        card.querySelector("#coachNext").addEventListener("click", function () {
          const steps = coachVisibleSteps();
          if (coachIndex >= steps.length - 1) {
            finishCoachTour();
          } else {
            coachIndex += 1;
            renderCoachStep();
          }
        });
        coachEls = { highlight: highlight, card: card };
        return coachEls;
      }

      function renderCoachStep() {
        if (!coachActive) return;
        const steps = coachVisibleSteps();
        if (!steps.length) {
          finishCoachTour();
          return;
        }
        coachIndex = Math.max(0, Math.min(coachIndex, steps.length - 1));
        const step = steps[coachIndex];
        const els = ensureCoachEls();
        const pad = 8;
        const left = Math.max(0, step.rect.left - pad);
        const top = Math.max(0, step.rect.top - pad);
        const width = Math.min(step.rect.width + pad * 2, browserWindow.innerWidth);
        const height = step.rect.height + pad * 2;
        els.highlight.hidden = false;
        els.highlight.style.left = left + "px";
        els.highlight.style.top = top + "px";
        els.highlight.style.width = width + "px";
        els.highlight.style.height = height + "px";
        els.card.querySelector("#coachTitle").textContent = step.title;
        els.card.querySelector("#coachBody").textContent = step.body;
        els.card.querySelector("#coachCount").textContent =
          coachIndex + 1 + " dari " + steps.length;
        els.card.querySelector("#coachBack").style.display = coachIndex > 0 ? "" : "none";
        els.card.querySelector("#coachNext").textContent =
          coachIndex === steps.length - 1 ? "Mulai" : "Selanjutnya";
        els.card.hidden = false;
        const cardW = Math.min(340, browserWindow.innerWidth - 32);
        const cardH = els.card.offsetHeight || 190;
        const placeBelow = step.rect.top < browserWindow.innerHeight / 2;
        const cardX = Math.max(16, Math.min(left, browserWindow.innerWidth - cardW - 16));
        let cardY = placeBelow
          ? top + height + 12
          : top - cardH - 12;
        cardY = Math.max(16, Math.min(cardY, browserWindow.innerHeight - cardH - 16));
        els.card.style.left = cardX + "px";
        els.card.style.top = cardY + "px";
      }

      function coachReposition() {
        if (!coachActive || coachScrollTicking) return;
        coachScrollTicking = true;
        browserWindow.requestAnimationFrame(function () {
          coachScrollTicking = false;
          renderCoachStep();
        });
      }

      function coachKeydown(event) {
        if (event.key === "Escape") finishCoachTour();
      }

      function startCoachTour() {
        if (coachActive) return;
        if (typeof navigate === "function") navigate("home");
        coachActive = true;
        coachIndex = 0;
        browserWindow.addEventListener("resize", coachReposition);
        browserWindow.addEventListener("scroll", coachReposition, true);
        browserWindow.addEventListener("keydown", coachKeydown);
        setTimeout(renderCoachStep, 400);
      }

      function maybeStartCoachTour() {
        // Tunda singkat agar modal welcome/auth selesai menutup lebih dulu.
        setTimeout(function () {
          if (!coachActive && !kvGet(ONBOARDING_KEY)) startCoachTour();
        }, 450);
      }

      function finishCoachTour() {
        kvSet(ONBOARDING_KEY, "1");
        coachActive = false;
        browserWindow.removeEventListener("resize", coachReposition);
        browserWindow.removeEventListener("scroll", coachReposition, true);
        browserWindow.removeEventListener("keydown", coachKeydown);
        if (coachEls) {
          coachEls.highlight.hidden = true;
          coachEls.card.hidden = true;
        }
      }
