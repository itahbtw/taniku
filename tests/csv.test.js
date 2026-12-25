const test = require("node:test");
const assert = require("node:assert/strict");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const { buildCsv, csvEscape } = require("../web/app.js");
const DATA = {
  lahan: [
    { id: 1, nama: "Kebun, Utara", luas: 1500, lokasi: "=CMD|'/c calc'!A0", createdAt: "2026-12-01" },
  ],
  musimTanam: [
    { id: 10, lahanId: 1, komoditas: "Cabai", tglMulai: "2026-12-01", status: "aktif" },
  ],
  aktivitas: [
    { id: 20, musimId: 10, tanggal: "2026-12-02", jenis: "+Pemupukan", kategori: "Pupuk",
      sarana: "Urea", jumlah: 25, satuan: "kg", nominal: 75000, catatan: "Baris\nkedua",
      saprotanId: 0, saprotanJumlah: 0 },
  ],
  panen: [
    { id: 30, musimId: 10, tglPanen: "2026-12-03", kuantitas: 100, satuan: "kg",
      penjualan: [{ id: 31, pembeli: "@Pembeli", tglJual: "2026-12-03",
        kuantitasJual: 40, hargaSatuan: 10000, satuan: "kg" }] },
  ],
  saprotan: [
    { id: 40, nama: "Pupuk Urea", kategori: "Pupuk", satuan: "kg", harga: 5000,
      stok: 50, stokDasar: 100, stokKapasitas: 100, stokMin: 2,
      createdAt: "2026-12-01", updatedAt: "2026-12-03" },
    { id: 41, nama: "-Herbisida", kategori: "Pestisida", satuan: "liter", harga: 65000,
      stok: 15, stokDasar: 15, stokKapasitas: 15, stokMin: 1,
      createdAt: "2026-12-01", updatedAt: "2026-12-02" },
  ],
  riwayatStok: [],
};

test("csvEscape mengutip koma, kutip, baris baru dan menetralisir rumus", () => {
  assert.equal(csvEscape("Kebun, Utara"), '"Kebun, Utara"');
  assert.equal(csvEscape('A "B"'), '"A ""B"""');
  assert.equal(csvEscape("a\nb"), '"a\nb"');
  assert.equal(csvEscape("=SUM(1)", true), "'=SUM(1)");
  assert.equal(csvEscape(" +cmd", true), "' +cmd");
  assert.equal(csvEscape("-1", true), "'-1");
  assert.equal(csvEscape("@SUM", true), "'@SUM");
  assert.equal(csvEscape("-1", false), "-1");
});

test("buildCsv lahan: BOM, CRLF, quoting, formula injection netral", () => {
  assert.equal(
    buildCsv(DATA, "lahan"),
    "\uFEFF" +
      "nama,luas,lokasi,dibuat\r\n" +
      '"Kebun, Utara",1500,\'=CMD|\'/c calc\'!A0,2026-12-01\r\n',
  );
});

test("buildCsv aktivitas: teks baris baru ter-kutip dan +netral", () => {
  const out = buildCsv(DATA, "aktivitas");
  assert.ok(out.includes("'+Pemupukan"), out);
  assert.ok(out.includes('"Baris\nkedua","Kebun, Utara",Cabai'), out);
});

test("buildCsv panen: multi-pembeli dan total pendapatan", () => {
  assert.ok(buildCsv(DATA, "panen").includes("100,kg,40,1,400000"), buildCsv(DATA, "panen"));
});

test("buildCsv saprotan: stok efektif berkurang pemakaian", () => {
  const out = buildCsv(DATA, "saprotan");
  assert.ok(out.includes("Pupuk Urea,Pupuk,kg,5000,100,2,100,2026-12-03"), out);
  assert.ok(out.includes("'-Herbisida,Pestisida,liter,65000,15,1,15,2026-12-02"), out);
});

test("buildCsv jenis tak dikenal mengembalikan BOM saja", () => {
  assert.equal(buildCsv(DATA, "lain"), "\uFEFF");
});
