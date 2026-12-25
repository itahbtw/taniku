      // ============ CADANGAN & PEMULIHAN DATA ============
      // Format file sama dengan aplikasi Android (app: "taniku"), sehingga
      // cadangan dari website bisa dipulihkan di APK dan sebaliknya.
      function backupSnapshot() {
        return {
          app: "taniku",
          format: 1,
          exportedAt: Date.now(),
          versionName: appVersionInfo().version || "web",
          accountEmail: state.auth && state.auth.email ? state.auth.email : "",
          data: clone(state.data),
          meta: clone(state.meta),
          base: {
            version: Number(state.base && state.base.version) || 0,
            data: clone((state.base && state.base.data) || emptyData()),
            meta: clone((state.base && state.base.meta) || {}),
          },
        };
      }

      const BackupCrypto =
        typeof module !== "undefined" && module.exports
          ? require("./lib/backup-crypto.js")
          : browserWindow.TanikuBackupCrypto;
      const { backupIsEncrypted, encryptBackup, decryptBackup } = BackupCrypto;

      async function inspectBackupAsync(raw, password) {
        if (!backupIsEncrypted(raw)) return inspectBackup(raw);
        return inspectBackup(await decryptBackup(raw, password));
      }

      async function exportBackup() {
        try {
          const password = browserWindow.prompt
            ? browserWindow.prompt("Kata sandi cadangan (opsional):", "") || ""
            : "";
          let content = JSON.stringify(backupSnapshot(), null, 2);
          if (password) content = await encryptBackup(content, password);
          const blob = new Blob([content], {
            type: "application/json",
          });
          const url = URL.createObjectURL(blob);
          const d = new Date();
          const pad = (n) => String(n).padStart(2, "0");
          const stamp =
            d.getFullYear().toString() +
            pad(d.getMonth() + 1) +
            pad(d.getDate()) +
            "-" +
            pad(d.getHours()) +
            pad(d.getMinutes());
          const link = document.createElement("a");
          link.href = url;
          link.download = "taniku-cadangan-" + stamp + ".json";
          document.body.appendChild(link);
          link.click();
          link.remove();
          setTimeout(() => URL.revokeObjectURL(url), 4000);
          showToast("Cadangan tersimpan", "success");
        } catch (e) {
          showToast("Gagal menyimpan cadangan", "error");
        }
      }

      // ============ EKSPOR CSV (sama dengan buildCsv di Android) ============
      // Escape satu bidang CSV (RFC 4180). Bila spreadsheetText dan teks diawali
      // =, +, -, atau @ (setelah spasi/tab), tambahkan awalan ' agar tidak dibaca
      // sebagai rumus spreadsheet (formula injection).
      function csvEscape(value, spreadsheetText = false) {
        let v = String(value ?? "");
        if (spreadsheetText && /^[ \t]*[=+\-@]/.test(v)) v = "'" + v;
        return /[",\n\r]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
      }
      function csvNum(v) {
        const n = Number(v);
        return Number.isFinite(n) ? String(n) : "null";
      }
      function buildCsv(data, kind) {
        const lines = [];
        const row = (fields) => lines.push(fields.join(","));
        const musimById = (id) => (data.musimTanam || []).find((m) => m.id === id);
        const lahanById = (id) => (data.lahan || []).find((l) => l.id === id);
        if (kind === "lahan") {
          row(["nama", "luas", "lokasi", "dibuat"]);
          (data.lahan || []).forEach((l) => {
            row([
              csvEscape(l.nama || "", true),
              csvNum(l.luas),
              csvEscape(l.lokasi || "", true),
              csvEscape(l.createdAt || ""),
            ]);
          });
        } else if (kind === "aktivitas") {
          row(["tanggal", "jenis", "kategori", "sarana", "jumlah", "satuan", "nominal", "catatan", "lahan", "komoditas"]);
          (data.aktivitas || []).forEach((a) => {
            const m = musimById(a.musimId);
            const l = m ? lahanById(m.lahanId) : null;
            row([
              csvEscape(a.tanggal || ""),
              csvEscape(a.jenis || "", true),
              csvEscape(a.kategori || "", true),
              csvEscape(a.sarana || "", true),
              csvNum(a.jumlah),
              csvEscape(a.satuan || "", true),
              csvNum(a.nominal),
              csvEscape(a.catatan || "", true),
              csvEscape(l ? l.nama : "-"),
              csvEscape(m ? m.komoditas : "-"),
            ]);
          });
        } else if (kind === "panen") {
          row(["tanggal", "komoditas", "lahan", "kuantitas", "satuan", "terjual", "jumlah_pembeli", "pendapatan"]);
          (data.panen || []).forEach((p) => {
            const m = musimById(p.musimId);
            const l = m ? lahanById(m.lahanId) : null;
            row([
              csvEscape(p.tglPanen || ""),
              csvEscape(m ? m.komoditas : "-"),
              csvEscape(l ? l.nama : "-"),
              csvNum(p.kuantitas),
              csvEscape(p.satuan || "", true),
              csvNum(terjualOf(p)),
              csvNum(salesOf(p).length),
              csvNum(pendapatanOf(p)),
            ]);
          });
        } else if (kind === "saprotan") {
          row(["nama", "kategori", "satuan", "harga", "stok_efektif", "stok_minimal", "stok_kapasitas", "diperbarui"]);
          (data.saprotan || []).forEach((r) => {
            row([
              csvEscape(r.nama || "", true),
              csvEscape(r.kategori || "", true),
              csvEscape(r.satuan || "", true),
              csvNum(r.harga),
              csvNum(stokEfektifSaprotan(r)),
              csvNum(r.stokMin),
              csvNum(saprotanKapasitasOf(r)),
              csvEscape(r.updatedAt || r.createdAt || ""),
            ]);
          });
        } else {
          return "\uFEFF";
        }
        return "\uFEFF" + lines.join("\r\n") + "\r\n";
      }
      async function exportCsvAll() {
        const kinds = ["lahan", "aktivitas", "panen", "saprotan"];
        const d = new Date();
        const pad = (n) => String(n).padStart(2, "0");
        const stamp =
          d.getFullYear().toString() +
          pad(d.getMonth() + 1) +
          pad(d.getDate()) +
          "-" +
          pad(d.getHours()) +
          pad(d.getMinutes());
        kinds.forEach((kind, i) => {
          setTimeout(() => {
            const blob = new Blob([buildCsv(state.data, kind)], {
              type: "text/csv;charset=utf-8",
            });
            const url = URL.createObjectURL(blob);
            const link = document.createElement("a");
            link.href = url;
            link.download = "taniku-" + kind + "-" + stamp + ".csv";
            document.body.appendChild(link);
            link.click();
            link.remove();
            setTimeout(() => URL.revokeObjectURL(url), 4000);
          }, i * 300);
        });
        showToast("CSV tersimpan (4 berkas)", "success");
      }

      function inspectBackup(raw) {
        let json;
        try {
          json = JSON.parse(String(raw || ""));
        } catch (e) {
          throw new Error("File cadangan tidak valid");
        }
        if (!json || typeof json !== "object" || json.app !== "taniku") {
          throw new Error("File ini bukan cadangan Taniku");
        }
        if (!json.data || typeof json.data !== "object") {
          throw new Error("File cadangan tidak berisi data");
        }
        const data = normalizeDataShape(json.data);
        const count = (key) => (Array.isArray(data[key]) ? data[key].length : 0);
        return {
          json,
          exportedAt: Number(json.exportedAt) || 0,
          accountEmail: typeof json.accountEmail === "string" ? json.accountEmail : "",
          versionName: typeof json.versionName === "string" ? json.versionName : "",
          lahan: count("lahan"),
          musim: count("musimTanam"),
          aktivitas: count("aktivitas"),
          panen: count("panen"),
        };
      }

      function openDataModal() {
        openModal(
          "Cadangkan &amp; Pulihkan",
          `
    <div class="card-sub" style="margin-bottom:14px;">
      Simpan data ke file JSON atau pulihkan dari cadangan. File yang sama bisa dipakai di aplikasi Android Taniku. Saat menyimpan, kamu bisa mengisi kata sandi untuk mengunci file.
    </div>
    <button type="button" class="btn btn-primary" style="width:100%;margin-bottom:8px;" data-action="call" data-fn="exportBackup">Cadangkan data</button>
    <button type="button" class="btn btn-outline" style="width:100%;margin-bottom:8px;" data-action="call" data-fn="exportCsvAll">Ekspor CSV (4 berkas)</button>
    <button type="button" class="btn btn-outline" style="width:100%;" data-action="pick-backup-file">Pulihkan data</button>
    <input id="backupFileInput" type="file" accept="application/json,.json" style="display:none" data-change="handle-backup-file" />
    <div class="auth-note">Pemulihan mengganti data yang sedang aktif setelah konfirmasi.</div>`,
        );
      }

      function handleBackupFile(input) {
        const file = input && input.files && input.files[0];
        if (!file) return;
        const reader = new FileReader();
        reader.onload = async function () {
          const raw = String(reader.result || "");
          let preview;
          let password = "";
          try {
            if (backupIsEncrypted(raw)) {
              password = browserWindow.prompt
                ? browserWindow.prompt("Kata sandi cadangan:", "") || ""
                : "";
            }
            preview = await inspectBackupAsync(raw, password);
          } catch (e) {
            showToast(e && e.message ? e.message : "File cadangan tidak valid", "error");
            input.value = "";
            return;
          }
          const tanggal = preview.exportedAt
            ? new Date(preview.exportedAt).toLocaleString("id-ID")
            : "-";
          confirmAction({
            title: "Pulihkan Cadangan?",
            message:
              "Cadangan dibuat " + tanggal +
              (preview.accountEmail ? " · " + preview.accountEmail : "") +
              ". Isi: " + preview.lahan + " lahan, " + preview.musim + " musim, " +
              preview.aktivitas + " aktivitas, " + preview.panen + " panen. Data saat ini akan diganti.",
            confirmText: "Pulihkan",
            onConfirm() { applyBackup(raw, password); },
          });
          input.value = "";
        };
        reader.onerror = function () {
          showToast("Gagal membaca file", "error");
          input.value = "";
        };
        reader.readAsText(file);
      }

      async function applyBackup(raw, password = "") {
        const preview = await inspectBackupAsync(raw, password);
        const backup = preview.json;
        const data = normalizeDataShape(backup.data);
        const meta =
          backup.meta && typeof backup.meta === "object" ? clone(backup.meta) : {};
        const now = serverNow();
        COLLECTIONS.forEach((key) => {
          (data[key] || []).forEach((row) => {
            const uid = uidOf(key, row.id);
            if (!meta[uid]) {
              const fields = {};
              Object.keys(row).forEach((field) => {
                if (field !== "id") fields[field] = now;
              });
              meta[uid] = { u: now, d: 0, f: fields };
            }
          });
        });
        const baseRaw =
          backup.base && typeof backup.base === "object" ? backup.base : null;
        state.data = data;
        state.meta = meta;
        state.savedData = clone(data);
        state.base = baseRaw
          ? {
              version: Number(baseRaw.version) || 0,
              data: normalizeDataShape(baseRaw.data || emptyData()),
              meta:
                baseRaw.meta && typeof baseRaw.meta === "object"
                  ? clone(baseRaw.meta)
                  : {},
            }
          : { version: 0, data: emptyData(), meta: {} };
        kvSet(STORAGE_KEY, JSON.stringify(state.data));
        kvSet(META_KEY, JSON.stringify(state.meta));
        kvSet(BASE_KEY, JSON.stringify(state.base));
        saveOfflineSnapshot();
        scheduleSync();
        renderCurrentPage();
        renderAccountAvatar();
        showToast("Data dipulihkan", "success");
      }

      // Urutan kecil agar dua ID yang dibuat pada milidetik yang sama tidak
      // bertabrakan (mis. id penjualan dan penjualanId).
      let idSequence = Math.floor(Math.random() * 1000);
      function nextId(key) {
        const arr = Array.isArray(state.data[key]) ? state.data[key] : [];
        const maxExisting = arr.length
          ? Math.max(...arr.map((x) => Number(x.id) || 0))
          : 0;
        // ID berbasis waktu + urutan agar tidak bentrok antar perangkat offline.
        idSequence = (idSequence + 1) % 1000;
        const remoteSafeId = Date.now() * 1000 + idSequence;
        return Math.max(remoteSafeId, maxExisting + 1);
      }

      // ============ DUPLIKAT CEPAT AKTIVITAS ============
      function duplicateAktivitas(id) {
        const a = state.data.aktivitas.find((x) => x.id === id);
        if (!a) {
          showToast("Aktivitas tidak ditemukan", "error");
          return;
        }
        confirmAction({
          title: "Duplikat Aktivitas?",
          message:
            'Catat ulang "' +
            a.jenis +
            '" sebagai entri baru tanggal ' +
            formatTanggal(today()) +
            "? Pemakaian stok mengikuti aturan simpan biasa.",
          confirmText: "Duplikat",
          onConfirm() {
            const fields = {
              musimId: a.musimId,
              tanggal: today(),
              jenis: a.jenis,
              sarana: a.sarana || "",
              jumlah: Number(a.jumlah) || 0,
              satuan: a.satuan || "",
              kategori: a.kategori || "",
              nominal: Number(a.nominal) || 0,
              catatan: a.catatan || "",
            };
            const err = saveAktivitas(null, null, fields);
            if (err) showToast(err, "error");
          },
        });
      }
