      // ============ TUR PANDUAN (COACH MARKS) ============
      // Selaras dengan CoachMarks.kt di aplikasi Android: diawali kartu sambutan
      // alur pencatatan, lalu area di luar target digelapkan, target diterangi
      // lubang bercahaya 24px, dan kartu penjelasan menempel di dekatnya.
      const COACH_STEPS = [
        {
          page: null,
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
          page: "home",
          selector: "#activeMusimCard .musim-hero",
          fallbackSelector: "#activeMusimCard",
          title: "Musim aktif",
          body: "Ini kartu musim yang sedang berjalan. Ketuk untuk mengganti musim aktif — semua ringkasan dan laporan mengikuti musim ini.",
          tip: "Tips: Kamu bisa mencatat beberapa lahan & musim sekaligus.",
        },
        {
          page: "home",
          selector: "#metricsGrid",
          fallbackSelector: "#activeMusimCard",
          title: "Ringkasan musim aktif",
          body: "Empat kartu merangkum biaya, panen, penjualan, dan laba. Ketuk kartu untuk langsung membuka Laporan.",
          tip: "Tips: Pantau margin laba untuk menilai efektivitas biaya.",
        },
        {
          page: "home",
          selector: "#homeFab",
          title: "Catat cepat",
          body: "Tombol + membuka aksi cepat: catat Lahan, Aktivitas, Panen, dan Saprotan baru tanpa berpindah tab.",
          tip: "Tips: Pilih Lahan, Aktivitas, Panen, atau Saprotan untuk langsung membuka form pencatatan.",
        },
        {
          page: "lahan",
          selector: "#page-lahan .page-header",
          fallbackSelector: "#lahanList",
          title: "Tambah lahan",
          body: "Tombol + Lahan mendaftarkan lahan baru. Isi nama, luas, dan lokasi agar catatan aktivitas serta panen bisa dipilah per lahan.",
          tip: "Tips: Cari lahan atau buka Filter untuk menyaring daftar.",
        },
        {
          page: "lahan",
          selector: "#lahanList > [data-sel-id]:first-of-type .card-title",
          fallbackSelector: "#lahanList > [data-sel-id]:first-of-type",
          title: "Daftar lahan & musim tanam",
          body: "Setelah ada lahan, tiap kartu menampilkan musim aktifnya. Tombol + Buat Musim Tanam memulai musim baru, sedangkan Tutup mengakhiri musim yang sudah selesai.",
          tip: "Tips: Tutup musim aktif lebih dulu sebelum menghapus lahannya.",
        },
        {
          page: "aktivitas",
          selector: "#page-aktivitas .page-header",
          fallbackSelector: "#aktivitasList",
          title: "Catat aktivitas & biaya",
          body: "Tombol + Catat mencatat pemupukan, penyiangan, penyemprotan, pengairan, atau tenaga kerja. Kolom pencarian dan Filter membantu menemukan catatan lama.",
          tip: "Tips: Pilih saprotan dari stok agar pemakaiannya terpotong otomatis.",
        },
        {
          page: "aktivitas",
          selector: "#aktivitasList > [data-sel-id]:first-of-type .list-item-title",
          fallbackSelector: "#aktivitasList > [data-sel-id]:first-of-type",
          title: "Daftar aktivitas",
          body: "Setelah ada catatan, nominal di tiap kartu sudah termasuk nilai stok saprotan terpakai. Ketuk kartu untuk mengedit, atau tahan untuk memilih beberapa catatan; bila masih kosong, ketuk + Catat.",
          tip: "Tips: Nilai stok terpakai ikut dihitung ke total biaya produksi.",
        },
        {
          page: "panen",
          selector: "#page-panen .page-header",
          fallbackSelector: "#panenList",
          title: "Catat panen & penjualan",
          body: "Tombol + Catat mencatat hasil panen sekaligus penjualan ke beberapa pembeli. Satu panen bisa dijual bertahap dengan satuan yang bisa dipilih.",
          tip: "Tips: Satuan yang tidak sebanding (mis. ikat vs kg) tidak dihitung ke sisa panen.",
        },
        {
          page: "panen",
          selector: "#panenList > [data-sel-id]:first-of-type .list-item-title",
          fallbackSelector: "#panenList > [data-sel-id]:first-of-type",
          title: "Sisa & progres panen",
          body: "Setelah ada panen, tiap kartu menampilkan sisa panen dan bilah progres penjualan. Ketuk kartu untuk menambah pembeli baru; bila masih kosong, ketuk + Catat.",
          tip: "Tips: Klik kartu panen untuk menambah pembeli baru atau mengubah penjualan.",
        },
        {
          page: "saprotan",
          selector: "#page-saprotan .page-header",
          fallbackSelector: "#saprotanList",
          title: "Tambah item saprotan",
          body: "Tombol + Item menambah pupuk, pestisida, benih/bibit, atau alat beserta stok, stok minimum, dan harga satuan.",
          tip: "Tips: Gunakan Filter untuk melihat stok menipis atau kategori tertentu.",
        },
        {
          page: "saprotan",
          selector: "#saprotanList > [data-sel-id]:first-of-type .list-item-title",
          fallbackSelector: "#saprotanList > [data-sel-id]:first-of-type",
          title: "Stok & gerakan saprotan",
          body: "Setelah ada item, bilah stok menunjukkan sisa terhadap kapasitas. Stok berkurang otomatis saat dipakai di aktivitas, dan tombol Tambah stok mengisi ulang; bila masih kosong, ketuk + Item.",
          tip: "Tips: Badge stok menipis muncul saat sisa di bawah batas minimum.",
        },
        {
          page: "laporan",
          selector: "#laporanPrintArea .laporan-heading",
          fallbackSelector: "#laporanPrintArea .empty-state button",
          title: "Laporan laba-rugi",
          body: "Pilih musim tanam untuk melihat pendapatan, biaya produksi, dan laba/rugi, termasuk perbandingan Pendapatan vs Biaya.",
          tip: "Tips: Tombol Cetak menghasilkan PDF yang hanya berisi area laporan.",
        },
        {
          page: "laporan",
          selector: "#laporanPrintArea .analytics-title",
          fallbackSelector: "#laporanPrintArea .chart-grid",
          fallbackSelector: "#page-laporan .page-header",
          title: "Analitik & ekspor",
          body: "Analitik Panen & Harga, Tren Harga Jual, serta grafik biaya dan pendapatan membantu menilai musim. Menu akun menyediakan Ekspor CSV dan Cetak Laporan.",
          tip: "Tips: Ekspor CSV menghasilkan empat berkas untuk Lahan, Aktivitas, Panen, dan Saprotan.",
        },
        {
          page: null,
          selector: ".bottom-nav",
          title: "Pindah tab",
          body: "Lima tab di bawah membuka Beranda, Lahan, Aktivitas, Panen, dan Saprotan. Halaman Laporan dibuka dari kartu ringkasan Beranda.",
          tip: "Tips: Tab aktif ditandai pil hijau, bukan kotak persegi.",
        },
        {
          page: null,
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
      let coachPendingNav = false;
      let coachStartPage = null;

      function coachVisibleSteps() {
        // Setiap langkah selalu tampil; bila target tidak ada di halaman aktif
        // (mis. belum ada lahan/musim), kartu ditampilkan di tengah layar.
        return COACH_STEPS.map(function (step) {
          let el = null;
          let rect = null;
          if (step.selector && (!step.page || state.currentPage === step.page)) {
            el = document.querySelector(step.selector);
            if (!el && step.fallbackSelector) {
              el = document.querySelector(step.fallbackSelector);
            }
            if (el) {
              rect = el.getBoundingClientRect();
              const cs = browserWindow.getComputedStyle(el);
              if (
                rect.width < 8 ||
                rect.height < 8 ||
                cs.display === "none" ||
                cs.visibility === "hidden"
              ) {
                el = null;
                rect = null;
              }
            }
          }
          return {
            page: step.page || null,
            title: step.title,
            body: step.body,
            flow: step.flow || null,
            tip: step.tip || "",
            el: el,
            rect: rect,
          };
        });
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
        if (!coachActive || coachPendingNav) return;
        const steps = coachVisibleSteps();
        if (!steps.length) {
          finishCoachTour();
          return;
        }
        coachIndex = Math.max(0, Math.min(coachIndex, steps.length - 1));
        const step = steps[coachIndex];
        const els = ensureCoachEls();

        if (step.page && state.currentPage !== step.page) {
          coachPendingNav = true;
          navigate(step.page);
          setTimeout(function () {
            coachPendingNav = false;
            renderCoachStep(shouldScroll);
          }, 320);
          return;
        }

        if (shouldScroll && step.el && typeof step.el.scrollIntoView === "function") {
          const r = step.el.getBoundingClientRect();
          const offscreen = r.top < 16 || r.bottom > browserWindow.innerHeight - 16;
          if (offscreen) {
            step.el.scrollIntoView({ behavior: "instant", block: "center" });
            setTimeout(function () { renderCoachStep(false); }, 120);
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

        const cardW = Math.min(350, browserWindow.innerWidth - 32);
        const cardH = els.card.offsetHeight;
        const pad = 8;
        const gap = 20;
        let target = step.el;
        if (target) {
          // Tidak ada ruang cukup di atas/bawah tanpa menabrak sorotan -> kartu tengah.
          const rect = target.getBoundingClientRect();
          const top = Math.max(0, rect.top - pad);
          const bottom = rect.bottom + pad;
          const fitsAbove = top - cardH - gap >= 16;
          const fitsBelow = bottom + gap + cardH <= browserWindow.innerHeight - 16;
          if (!cardH || (!fitsAbove && !fitsBelow)) target = null;
        }
        if (!target) {
          els.highlight.hidden = true;
          els.backdrop.hidden = false;
          els.card.classList.add("coach-card-center");
          els.card.style.left = "";
          els.card.style.top = "";
        } else {
          els.backdrop.hidden = true;
          els.card.classList.remove("coach-card-center");
          const rect = target.getBoundingClientRect();
          const left = Math.max(0, rect.left - pad);
          const top = Math.max(0, rect.top - pad);
          const width = Math.min(rect.width + pad * 2, browserWindow.innerWidth);
          const height = rect.height + pad * 2;
          const bottom = rect.bottom + pad;
          const fitsAbove = top - cardH - gap >= 16;
          const fitsBelow = bottom + gap + cardH <= browserWindow.innerHeight - 16;
          const placeBelow = fitsBelow && (!fitsAbove || (top + bottom) / 2 < browserWindow.innerHeight / 2);
          els.highlight.hidden = false;
          els.highlight.style.left = left + "px";
          els.highlight.style.top = top + "px";
          els.highlight.style.width = width + "px";
          els.highlight.style.height = height + "px";

          const cardX = Math.max(16, Math.min(left, browserWindow.innerWidth - cardW - 16));
          const cardY = placeBelow ? bottom + gap : top - cardH - gap;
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
        coachStartPage = state.currentPage || "home";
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
        coachPendingNav = false;
        if (typeof navigate === "function" && coachStartPage) {
          navigate(coachStartPage);
        }
        coachStartPage = null;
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
