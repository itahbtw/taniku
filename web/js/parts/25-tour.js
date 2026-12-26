      // ============ TUR PANDUAN (COACH MARKS) ============
      // Selaras dengan CoachMarks.kt di aplikasi Android: diawali kartu sambutan
      // alur pencatatan, lalu area di luar target digelapkan, target diterangi
      // lubang bercahaya 24px, dan kartu penjelasan menempel di dekatnya.
      const COACH_STEPS = [
        {
          selector: null,
          title: "Selamat datang di Taniku",
          body: "Alur pencatatan usahatani cukup 4 langkah sederhana:",
          flow: [
            "Lahan & Musim",
            "Aktivitas & Saprotan",
            "Panen & Penjualan",
            "Laporan Laba-Rugi",
          ],
          tip: "Tips: Semua data tersimpan otomatis di perangkat dan bisa dipakai saat offline.",
        },
        {
          selector: "#activeMusimCard .musim-hero",
          fallbackSelector: "#activeMusimCard",
          title: "Musim aktif",
          body: "Ini kartu musim yang sedang berjalan. Ketuk untuk mengganti musim aktif — semua ringkasan dan laporan mengikuti musim ini.",
          tip: "Tips: Kamu bisa mencatat beberapa lahan & musim sekaligus.",
        },
        {
          selector: "#activeMusimCard .musim-grid .musim-tile:nth-child(2)",
          title: "Biaya, panen, penjualan, laba",
          body: "Empat kartu ini merangkum performa musim aktif. Ketuk Biaya, Panen, Penjualan, atau Laba untuk langsung membuka Laporan.",
          tip: "Tips: Pantau margin laba untuk menilai efektivitas biaya.",
        },
        {
          selector: "#homeFab",
          title: "Catat cepat",
          body: "Tombol + membuka aksi cepat: catat Lahan, Aktivitas, Panen, dan Saprotan baru tanpa berpindah tab.",
          tip: "Tips: Pilih Lahan, Aktivitas, Panen, atau Saprotan untuk langsung membuka form pencatatan.",
        },
        {
          selector: '.bottom-nav .nav-item[data-page="saprotan"]',
          title: "Saprotan",
          body: "Di tab ini stok pupuk, pestisida, benih/bibit, dan alat tercatat. Stok berkurang otomatis saat dipakai di aktivitas.",
          tip: "Tips: Nilai stok terpakai ikut dihitung ke total biaya produksi.",
        },
        {
          selector: "#menuButton",
          title: "Menu akun & tema",
          body: "Dari titik tiga ini ada akun dan sinkron, cadangan data, ekspor CSV, Tema & warna, bantuan, dan cek update.",
          tip: "Tips: Panduan ini bisa diulang kapan saja lewat menu Bantuan.",
        },
      ];
      let coachIndex = 0;
      let coachActive = false;
      let coachEls = null;
      let coachScrollTicking = false;
      let coachLastFocus = null;

      function coachVisibleSteps() {
        const out = [];
        for (const step of COACH_STEPS) {
          if (!step.selector) {
            out.push({
              title: step.title,
              body: step.body,
              flow: step.flow || null,
              tip: step.tip || "",
              el: null,
              rect: null,
            });
            continue;
          }
          let el = document.querySelector(step.selector);
          if (!el && step.fallbackSelector) {
            el = document.querySelector(step.fallbackSelector);
          }
          if (!el) continue;
          const rect = el.getBoundingClientRect();
          const cs = browserWindow.getComputedStyle(el);
          if (rect.width < 8 || rect.height < 8 || cs.display === "none" || cs.visibility === "hidden") {
            continue;
          }
          out.push({
            title: step.title,
            body: step.body,
            flow: step.flow || null,
            tip: step.tip || "",
            el: el,
            rect: rect,
          });
        }
        return out;
      }

      function ensureCoachEls() {
        if (coachEls) return coachEls;
        const backdrop = document.createElement("div");
        backdrop.id = "coachBackdrop";
        backdrop.className = "coach-backdrop";
        backdrop.hidden = true;
        const highlight = document.createElement("div");
        highlight.id = "coachHighlight";
        highlight.className = "coach-highlight";
        highlight.hidden = true;
        const card = document.createElement("div");
        card.id = "coachCard";
        card.className = "coach-card";
        card.setAttribute("role", "dialog");
        card.setAttribute("aria-modal", "true");
        card.setAttribute("aria-labelledby", "coachTitle");
        card.setAttribute("aria-live", "polite");
        card.hidden = true;
        card.innerHTML =
          '<div class="coach-head">' +
          '<h3 id="coachTitle"></h3>' +
          '<span class="coach-count" id="coachCount"></span>' +
          "</div>" +
          '<div class="coach-body" id="coachBody"></div>' +
          '<ol class="coach-flow" id="coachFlow" hidden></ol>' +
          '<div class="coach-tip" id="coachTip" hidden></div>' +
          '<div class="coach-dots" id="coachDots" role="group" aria-label="Langkah panduan"></div>' +
          '<div class="coach-actions">' +
          '<button type="button" class="btn btn-outline btn-sm" id="coachSkip">Lewati</button>' +
          '<span class="coach-spacer"></span>' +
          '<button type="button" class="btn btn-outline btn-sm" id="coachBack">Kembali</button>' +
          '<button type="button" class="btn btn-primary btn-sm" id="coachNext">Selanjutnya</button>' +
          "</div>";
        document.body.appendChild(backdrop);
        document.body.appendChild(highlight);
        document.body.appendChild(card);
        card.querySelector("#coachSkip").addEventListener("click", finishCoachTour);
        card.querySelector("#coachBack").addEventListener("click", function () {
          coachIndex = Math.max(0, coachIndex - 1);
          renderCoachStep(true);
        });
        card.querySelector("#coachNext").addEventListener("click", function () {
          const steps = coachVisibleSteps();
          if (coachIndex >= steps.length - 1) {
            finishCoachTour();
          } else {
            coachIndex += 1;
            renderCoachStep(true);
          }
        });
        coachEls = { backdrop: backdrop, highlight: highlight, card: card };
        return coachEls;
      }

      function renderCoachDots(dotsEl, total, activeIndex) {
        dotsEl.innerHTML = "";
        for (let i = 0; i < total; i += 1) {
          const dot = document.createElement("button");
          dot.type = "button";
          dot.className = "coach-dot" + (i === activeIndex ? " active" : i < activeIndex ? " done" : "");
          dot.setAttribute("aria-label", "Ke langkah " + (i + 1) + " dari " + total);
          if (i === activeIndex) dot.setAttribute("aria-current", "step");
          dot.addEventListener("click", function () {
            coachIndex = i;
            renderCoachStep(true);
          });
          dotsEl.appendChild(dot);
        }
      }

      function renderCoachStep(shouldScroll) {
        if (!coachActive) return;
        const steps = coachVisibleSteps();
        if (!steps.length) {
          finishCoachTour();
          return;
        }
        coachIndex = Math.max(0, Math.min(coachIndex, steps.length - 1));
        const step = steps[coachIndex];
        const els = ensureCoachEls();

        if (shouldScroll && step.el && typeof step.el.scrollIntoView === "function") {
          const r = step.el.getBoundingClientRect();
          const offscreen = r.top < 16 || r.bottom > browserWindow.innerHeight - 16;
          if (offscreen) {
            step.el.scrollIntoView({ behavior: "smooth", block: "center" });
            setTimeout(function () { renderCoachStep(false); }, 320);
          }
        }

        els.card.querySelector("#coachTitle").textContent = step.title;
        els.card.querySelector("#coachBody").textContent = step.body;
        els.card.querySelector("#coachCount").textContent =
          coachIndex + 1 + " / " + steps.length;

        const flowEl = els.card.querySelector("#coachFlow");
        if (step.flow && step.flow.length) {
          flowEl.hidden = false;
          flowEl.innerHTML = step.flow
            .map(function (label, idx) {
              return '<li><span class="coach-flow-num">' + (idx + 1) + "</span>" + label + "</li>";
            })
            .join("");
        } else {
          flowEl.hidden = true;
          flowEl.innerHTML = "";
        }

        const tipEl = els.card.querySelector("#coachTip");
        if (step.tip) {
          tipEl.hidden = false;
          tipEl.textContent = step.tip;
        } else {
          tipEl.hidden = true;
          tipEl.textContent = "";
        }

        renderCoachDots(els.card.querySelector("#coachDots"), steps.length, coachIndex);

        els.card.querySelector("#coachBack").style.display = coachIndex > 0 ? "" : "none";
        const nextBtn = els.card.querySelector("#coachNext");
        nextBtn.textContent =
          coachIndex === 0
            ? "Mulai Tur"
            : coachIndex === steps.length - 1
              ? "Selesai"
              : "Selanjutnya";
        els.card.hidden = false;

        if (!step.el) {
          els.highlight.hidden = true;
          els.backdrop.hidden = false;
          els.card.classList.add("coach-card-center");
          els.card.style.left = "";
          els.card.style.top = "";
        } else {
          els.backdrop.hidden = true;
          els.card.classList.remove("coach-card-center");
          const rect = step.el.getBoundingClientRect();
          const pad = 8;
          const left = Math.max(0, rect.left - pad);
          const top = Math.max(0, rect.top - pad);
          const width = Math.min(rect.width + pad * 2, browserWindow.innerWidth);
          const height = rect.height + pad * 2;
          els.highlight.hidden = false;
          els.highlight.style.left = left + "px";
          els.highlight.style.top = top + "px";
          els.highlight.style.width = width + "px";
          els.highlight.style.height = height + "px";

          const cardW = Math.min(350, browserWindow.innerWidth - 32);
          const cardH = els.card.offsetHeight || 220;
          const placeBelow = rect.top + rect.height / 2 < browserWindow.innerHeight / 2;
          const cardX = Math.max(16, Math.min(left, browserWindow.innerWidth - cardW - 16));
          let cardY = placeBelow ? top + height + 14 : top - cardH - 14;
          cardY = Math.max(16, Math.min(cardY, browserWindow.innerHeight - cardH - 16));
          els.card.style.left = cardX + "px";
          els.card.style.top = cardY + "px";
        }
        if (shouldScroll) {
          try { nextBtn.focus({ preventScroll: true }); } catch (_) {}
        }
      }

      function coachReposition() {
        if (!coachActive || coachScrollTicking) return;
        coachScrollTicking = true;
        browserWindow.requestAnimationFrame(function () {
          coachScrollTicking = false;
          renderCoachStep(false);
        });
      }

      function coachKeydown(event) {
        if (!coachActive) return;
        if (event.key === "Escape") {
          finishCoachTour();
        } else if (event.key === "Tab" && coachEls && coachEls.card && !coachEls.card.hidden) {
          const focusables = Array.prototype.slice
            .call(
              coachEls.card.querySelectorAll(
                'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])',
              ),
            )
            .filter(function (el) { return el.offsetParent !== null; });
          if (focusables.length === 0) return;
          const first = focusables[0];
          const last = focusables[focusables.length - 1];
          if (!coachEls.card.contains(document.activeElement)) {
            event.preventDefault();
            (event.shiftKey ? last : first).focus();
          } else if (event.shiftKey && document.activeElement === first) {
            event.preventDefault();
            last.focus();
          } else if (!event.shiftKey && document.activeElement === last) {
            event.preventDefault();
            first.focus();
          }
        } else if (event.key === "ArrowRight") {
          event.preventDefault();
          const steps = coachVisibleSteps();
          if (coachIndex < steps.length - 1) {
            coachIndex += 1;
            renderCoachStep(true);
          }
        } else if (event.key === "ArrowLeft") {
          event.preventDefault();
          if (coachIndex > 0) {
            coachIndex -= 1;
            renderCoachStep(true);
          }
        }
      }

      function startCoachTour() {
        if (coachActive) return;
        coachLastFocus = document.activeElement;
        if (typeof navigate === "function") navigate("home");
        const appShell = document.getElementById("app");
        if (appShell) appShell.inert = true;
        coachActive = true;
        coachIndex = 0;
        browserWindow.addEventListener("resize", coachReposition);
        browserWindow.addEventListener("scroll", coachReposition, true);
        browserWindow.addEventListener("keydown", coachKeydown);
        setTimeout(function () { renderCoachStep(true); }, 350);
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
        const appShell = document.getElementById("app");
        if (appShell) appShell.inert = false;
        browserWindow.removeEventListener("resize", coachReposition);
        browserWindow.removeEventListener("scroll", coachReposition, true);
        browserWindow.removeEventListener("keydown", coachKeydown);
        if (coachEls) {
          coachEls.backdrop.hidden = true;
          coachEls.highlight.hidden = true;
          coachEls.card.hidden = true;
          coachEls.card.classList.remove("coach-card-center");
        }
        if (coachLastFocus && typeof coachLastFocus.focus === "function") {
          try { coachLastFocus.focus({ preventScroll: true }); } catch (_) {}
        }
        coachLastFocus = null;
      }
