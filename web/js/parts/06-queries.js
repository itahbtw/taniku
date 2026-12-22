      // ============ DATA QUERIES ============
      function getLahanList() {
        return state.data.lahan;
      }
      function getLahanMusim(lahanId) {
        return state.data.musimTanam.filter((m) => m.lahanId === lahanId);
      }
      // Foto komoditas untuk kartu musim aktif; null jika tidak dikenali.
      function komoditasFoto(nama) {
        const n = String(nama || "").toLowerCase();
        if (["cabai", "cabe", "lombok", "chili"].some((k) => n.includes(k))) return "cabai";
        if (n.includes("tomat")) return "tomat";
        if (n.includes("terong") || n.includes("terung")) return "terong";
        if (n.includes("jagung")) return "jagung";
        if (n.includes("padi") || n.includes("beras")) return "padi";
        if (n.includes("kangkung")) return "kangkung";
        if (n.includes("bawang") && !n.includes("putih")) return "bawang";
        if (n.includes("sawit")) return "sawit";
        return null;
      }
      function getActiveMusim() {
        const lahanIds = getLahanList().map((l) => l.id);
        const aktifList = state.data.musimTanam.filter(
          (m) => lahanIds.includes(m.lahanId) && m.status === "aktif",
        );
        if (aktifList.length === 0) return null;
        return (
          aktifList.find((m) => m.id === state.selectedMusimId) || aktifList[0]
        );
      }
      function getMusimById(id) {
        return state.data.musimTanam.find((m) => m.id === id);
      }
      function getLahanById(id) {
        return state.data.lahan.find((l) => l.id === id);
      }
      function getAktivitasForMusim(musimId) {
        return state.data.aktivitas
          .filter((a) => a.musimId === musimId)
          .sort((a, b) => b.tanggal.localeCompare(a.tanggal));
      }
      function getPanenForMusim(musimId) {
        return state.data.panen
          .filter((p) => p.musimId === musimId)
          .sort((a, b) => b.tglPanen.localeCompare(a.tglPanen));
      }
      function getAktivitasAll() {
        const musimIds = state.data.musimTanam
          .filter((m) => getLahanList().some((l) => l.id === m.lahanId))
          .map((m) => m.id);
        return state.data.aktivitas
          .filter((a) => musimIds.includes(a.musimId))
          .sort((a, b) => b.tanggal.localeCompare(a.tanggal));
      }
      function getPanenAll() {
        const musimIds = state.data.musimTanam
          .filter((m) => getLahanList().some((l) => l.id === m.lahanId))
          .map((m) => m.id);
        return state.data.panen
          .filter((p) => musimIds.includes(p.musimId))
          .sort((a, b) => b.tglPanen.localeCompare(a.tglPanen));
      }
      function getSaprotanList() {
        return state.data.saprotan || [];
      }
      function sortSaprotanByUpdated(list) {
        return list.slice().sort((a, b) => {
          const ta = String(a.updatedAt || a.createdAt || "");
          const tb = String(b.updatedAt || b.createdAt || "");
          return tb.localeCompare(ta) || (Number(b.id) || 0) - (Number(a.id) || 0);
        });
      }
      function saprotanUsageOf(id) {
        return state.data.aktivitas
          .filter((a) => Number(a.saprotanId) === id)
          .reduce((s, a) => s + (Number(a.saprotanJumlah) || 0), 0);
      }
      function stokEfektifSaprotan(row) {
        const dasar =
          row.stokDasar != null ? Number(row.stokDasar) || 0 : Number(row.stok) || 0;
        return dasar - saprotanUsageOf(row.id);
      }
      function saprotanKapasitasOf(row) {
        const k = Number(row.stokKapasitas);
        if (Number.isFinite(k) && k > 0) return k;
        return row.stokDasar != null ? Number(row.stokDasar) || 0 : Number(row.stok) || 0;
      }
      // Stok tersedia untuk item tertentu; saat mengedit aktivitas, pemakaian
      // record itu sendiri ditambahkan kembali karena sudah terpotong dari
      // stok efektif. Harus identik dengan stokTersediaUntukItem() di Android.
      function stokTersediaUntukItem(row, existing) {
        const own =
          existing && Number(existing.saprotanId) === Number(row.id)
            ? Number(existing.saprotanJumlah) || 0
            : 0;
        return stokEfektifSaprotan(row) + own;
      }
      function saprotanUntukJenis(jenis) {
        const j = String(jenis || "").trim();
        let kat = null;
        if (j === "Pemupukan") kat = ["pupuk"];
        else if (j === "Penyemprotan" || j === "Penyiangan") kat = ["pestisida"];
        else if (j === "Penanaman") kat = ["benih", "alat"];
        else if (j === "Pengairan" || j === "Panen") return [];
        else return getSaprotanList();
        return getSaprotanList().filter((r) =>
          kat.includes(String(r.kategori || "").trim().toLowerCase()),
        );
      }
      function kategoriDefaultUntukJenis(jenis) {
        switch (jenis) {
          case "Pemupukan":
            return "Pupuk";
          case "Penyemprotan":
          case "Penyiangan":
            return "Pestisida";
          case "Penanaman":
            return "Benih";
          case "Pengairan":
            return "Tenaga kerja";
          default:
            return "Benih";
        }
      }
      function nilaiStokAktivitas(a) {
        const sid = Number(a.saprotanId) || 0;
        if (!sid) return 0;
        const s = getSaprotanList().find((x) => x.id === sid);
        return (Number(a.saprotanJumlah) || 0) * (s ? Number(s.harga) || 0 : 0);
      }
      const formatAngka = (n) =>
        (Math.round((Number(n) || 0) * 10) / 10).toLocaleString("id-ID");
      function groupedClass(i, n) {
        if (n <= 1) return "grouped-single";
        if (i === 0) return "grouped-first";
        if (i === n - 1) return "grouped-last";
        return "grouped-middle";
      }

