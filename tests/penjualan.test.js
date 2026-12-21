const test = require("node:test");
const assert = require("node:assert/strict");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const {
  state,
  normalizeDataShape,
  computeChangesFor,
  adoptOfflineChanges,
  salesOf,
  terjualOf,
  sisaOf,
  pendapatanOf,
  konversiJumlah,
  terjualPerSatuan,
  tambahPenjualan,
  applySalesRows,
  nextId,
} = require("../web/app.js");

function panenBaru(overrides = {}) {
  return {
    id: 1000,
    musimId: 1,
    tglPanen: "2026-01-10",
    kuantitas: 100,
    satuan: "kg",
    tglJual: "",
    pembeli: "",
    hargaSatuan: 0,
    ...overrides,
  };
}

test("nextId tidak crash untuk collection yang belum ada", () => {
  const id = nextId("penjualan");
  assert.equal(typeof id, "number");
  assert.ok(Number.isFinite(id) && id > 0);
});

test("nextId menghasilkan ID berbeda untuk dua penjualan berurutan", () => {
  const a = nextId("penjualan");
  const b = nextId("penjualan");
  assert.notEqual(a, b);
});

test("tambahPenjualan memigrasikan penjualan legacy lalu menambah pembeli", () => {
  const p = panenBaru({ pembeli: "Pembeli Lama", hargaSatuan: 5000, tglJual: "2026-01-11" });
  const sale = tambahPenjualan(p, {
    tglJual: "2026-01-12",
    pembeli: "Pengepul A",
    kuantitasJual: 40,
    hargaSatuan: 6000,
  });

  assert.equal(sale.pembeli, "Pengepul A");
  assert.equal(sale.panenId, p.id);
  assert.equal(p.penjualan.length, 2);
  // Penjualan legacy tidak hilang, tetapi data legacy dibersihkan agar
  // tidak dihitung dua kali.
  assert.equal(p.penjualan[0].pembeli, "Pembeli Lama");
  assert.equal(p.penjualan[0].kuantitasJual, 100);
  assert.equal(p.pembeli, "");
  assert.equal(p.tglJual, "");
  assert.equal(p.hargaSatuan, 0);
});

test("dua pembeli dihitung terpisah dan sisa berkurang", () => {
  const p = panenBaru();
  tambahPenjualan(p, {
    tglJual: "2026-01-12",
    pembeli: "Pengepul A",
    kuantitasJual: 40,
    hargaSatuan: 6000,
  });
  tambahPenjualan(p, {
    tglJual: "2026-01-20",
    pembeli: "Pengepul B",
    kuantitasJual: 60,
    hargaSatuan: 5500,
  });

  assert.equal(salesOf(p).length, 2);
  assert.equal(terjualOf(p), 100);
  assert.equal(sisaOf(p), 0);
  assert.equal(pendapatanOf(p), 40 * 6000 + 60 * 5500);
});

test("penjualan sebagian menyisakan kuantitas untuk pembeli berikutnya", () => {
  const p = panenBaru();
  tambahPenjualan(p, {
    tglJual: "2026-01-12",
    pembeli: "Pengepul A",
    kuantitasJual: 25,
    hargaSatuan: 7000,
  });

  assert.equal(terjualOf(p), 25);
  assert.equal(sisaOf(p), 75);
  assert.equal(pendapatanOf(p), 25 * 7000);
});

test("salesOf tetap membaca data legacy satu pembeli", () => {
  const p = panenBaru({ pembeli: "Pasar", tglJual: "2026-01-15", hargaSatuan: 9000 });
  const sales = salesOf(p);
  assert.equal(sales.length, 1);
  assert.equal(sales[0].pembeli, "Pasar");
  assert.equal(sales[0].kuantitasJual, 100);
  assert.equal(pendapatanOf(p), 100 * 9000);
});

test("salesOf mengembalikan array kosong untuk panen yang belum dijual", () => {
  const p = panenBaru();
  assert.deepEqual(salesOf(p), []);
  assert.equal(terjualOf(p), 0);
  assert.equal(sisaOf(p), 100);
  assert.equal(pendapatanOf(p), 0);
});

test("normalizeDataShape membersihkan penjualan bersarang dari server", () => {
  const result = normalizeDataShape({
    panen: [
      {
        id: "7",
        musimId: "2",
        kuantitas: "100",
        penjualan: [
          {
            id: "11",
            pembeli: 123,
            kuantitasJual: "40",
            hargaSatuan: "6000",
            tglJual: "2026-01-12",
            fieldAsing: "abaikan",
          },
          null,
        ],
      },
    ],
  });

  const p = result.panen[0];
  assert.equal(salesOf(p).length, 1);
  assert.equal(p.penjualan[0].id, 11);
  assert.equal(p.penjualan[0].pembeli, "123");
  assert.equal(p.penjualan[0].kuantitasJual, 40);
  assert.equal(p.penjualan[0].hargaSatuan, 6000);
  assert.equal(p.penjualan[0].fieldAsing, undefined);
  assert.equal(pendapatanOf(p), 240000);
});

test("normalizeDataShape membuang penjualan kosong", () => {
  const result = normalizeDataShape({ panen: [{ id: 1, penjualan: [] }] });
  assert.equal(result.panen[0].penjualan, undefined);
});

test("applySalesRows memecah penjualan legacy menjadi beberapa pembeli", () => {
  const p = panenBaru({ pembeli: "Pembeli Lama", hargaSatuan: 8000, tglJual: "2026-01-11" });
  applySalesRows(p, [
    { id: null, tglJual: "2026-01-12", pembeli: "Pengepul A", kuantitasJual: 25, hargaSatuan: 9000 },
    { id: null, tglJual: "2026-01-13", pembeli: "Pengepul B", kuantitasJual: 75, hargaSatuan: 7000 },
  ]);

  assert.equal(salesOf(p).length, 2);
  assert.equal(terjualOf(p), 100);
  assert.equal(sisaOf(p), 0);
  assert.equal(pendapatanOf(p), 25 * 9000 + 75 * 7000);
  assert.equal(p.pembeli, "");
  assert.equal(p.tglJual, "");
  assert.equal(p.hargaSatuan, 0);
});

test("applySalesRows mempertahankan id penjualan yang sudah ada", () => {
  const p = panenBaru({
    penjualan: [
      {
        id: 11,
        penjualanId: 12,
        panenId: 1000,
        tglJual: "2026-01-11",
        pembeli: "Pengepul A",
        kuantitasJual: 40,
        hargaSatuan: 5000,
      },
    ],
  });
  applySalesRows(p, [
    { id: 11, tglJual: "2026-01-12", pembeli: "Pengepul A", kuantitasJual: 60, hargaSatuan: 6000 },
    { id: null, tglJual: "2026-01-13", pembeli: "Pengepul B", kuantitasJual: 40, hargaSatuan: 5500 },
  ]);

  assert.equal(p.penjualan[0].id, 11);
  assert.equal(p.penjualan[0].penjualanId, 12);
  assert.equal(p.penjualan[0].kuantitasJual, 60);
  assert.notEqual(p.penjualan[1].id, 11);
  assert.equal(pendapatanOf(p), 60 * 6000 + 40 * 5500);
});

test("computeChangesFor mendeteksi perubahan dan penghapusan dari snapshot offline", () => {
  const base = {
    version: 3,
    data: { lahan: [{ id: 1, nama: "A" }], musimTanam: [], aktivitas: [], panen: [] },
    meta: { "lahan:1": { u: 1000, d: 0, f: { nama: 1000 } } },
  };
  const data = {
    lahan: [{ id: 1, nama: "B" }],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  const meta = {
    "lahan:1": { u: 2000, d: 0, f: { nama: 2000 } },
    "lahan:2": { u: 2000, d: 1, rec: { id: 2, nama: "Dihapus" } },
  };

  const changes = computeChangesFor(data, meta, base);
  assert.equal(changes.length, 2);
  const byId = new Map(changes.map((change) => [change.id, change]));
  assert.equal(byId.get(1).rec.nama, "B");
  assert.equal(byId.get(2).d, 1);
  assert.equal(byId.get(2).rec.nama, "Dihapus");
});

test("adoptOfflineChanges menerapkan edit offline ke state online", () => {
  const saved = {
    auth: state.auth,
    data: state.data,
    meta: state.meta,
    base: state.base,
    savedData: state.savedData,
  };
  const empty = { lahan: [], musimTanam: [], aktivitas: [], panen: [] };
  const baseData = { ...empty, lahan: [{ id: 1, nama: "A" }] };
  try {
    state.auth = { userId: 7 };
    state.data = {
      ...empty,
      lahan: [
        { id: 1, nama: "Online" },
        { id: 2, nama: "Akan dihapus" },
      ],
    };
    state.meta = {
      "lahan:1": { u: 2000, d: 0, f: { nama: 2000 } },
      "lahan:2": { u: 1000, d: 0, f: { nama: 1000 } },
    };
    state.base = {
      version: 5,
      data: baseData,
      meta: { "lahan:1": { u: 1000, d: 0, f: { nama: 1000 } } },
    };
    state.savedData = cloneForTest(state.data);

    const snapshot = {
      auth: { userId: 7 },
      savedAt: 3000,
      data: { ...empty, lahan: [{ id: 1, nama: "Offline" }] },
      meta: {
        "lahan:1": { u: 3000, d: 0, f: { nama: 3000 } },
        "lahan:2": { u: 3000, d: 1, rec: { id: 2, nama: "Akan dihapus" } },
      },
      base: {
        version: 6,
        data: baseData,
        meta: { "lahan:1": { u: 1000, d: 0, f: { nama: 1000 } } },
      },
    };

    const applied = adoptOfflineChanges(snapshot);
    assert.equal(applied, 2);
    assert.equal(state.data.lahan.length, 1);
    assert.equal(state.data.lahan[0].id, 1);
    assert.equal(state.data.lahan[0].nama, "Offline");
    assert.equal(state.base.version, 6);
    assert.deepEqual(state.savedData, state.data);

    // Perubahan online yang lebih baru tidak boleh ditimpa snapshot lama.
    state.meta["lahan:1"] = { u: 5000, d: 0, f: { nama: 5000 } };
    state.data.lahan[0].nama = "Online Baru";
    const skipped = adoptOfflineChanges({
      ...snapshot,
      data: { ...empty, lahan: [{ id: 1, nama: "Offline Lama" }] },
      meta: { "lahan:1": { u: 3000, d: 0, f: { nama: 3000 } } },
    });
    assert.equal(skipped, 0);
    assert.equal(state.data.lahan[0].nama, "Online Baru");
  } finally {
    Object.assign(state, saved);
  }
});

function cloneForTest(value) {
  return JSON.parse(JSON.stringify(value));
}

test("adoptOfflineChanges menolak snapshot milik akun lain", () => {
  const saved = {
    auth: state.auth,
    data: state.data,
    meta: state.meta,
    base: state.base,
    savedData: state.savedData,
  };
  try {
    state.auth = { userId: 7 };
    state.data = { lahan: [], musimTanam: [], aktivitas: [], panen: [] };
    state.meta = {};
    state.base = { version: 1, data: state.data, meta: {} };
    const applied = adoptOfflineChanges({
      auth: { userId: 8 },
      data: { lahan: [{ id: 1, nama: "Akun lain" }], musimTanam: [], aktivitas: [], panen: [] },
      meta: { "lahan:1": { u: 2000, d: 0, f: { nama: 2000 } } },
      base: { version: 1, data: { lahan: [], musimTanam: [], aktivitas: [], panen: [] }, meta: {} },
    });
    assert.equal(applied, 0);
    assert.equal(state.data.lahan.length, 0);
  } finally {
    Object.assign(state, saved);
  }
});

test("satuan jual berbeda dikonversi ke satuan panen", () => {
  const p = panenBaru({
    kuantitas: 2,
    satuan: "ton",
    penjualan: [
      { id: 1, kuantitasJual: 500, hargaSatuan: 10000, satuan: "kg" },
      { id: 2, kuantitasJual: 1, hargaSatuan: 5000000, satuan: "ton" },
    ],
  });
  assert.equal(terjualOf(p), 1.5);
  assert.equal(sisaOf(p), 0.5);
  assert.equal(pendapatanOf(p), 10000000);
});

test("satuan tak sebanding tidak dihitung ke sisa", () => {
  const p = panenBaru({
    penjualan: [{ id: 3, kuantitasJual: 3, hargaSatuan: 2000, satuan: "ikat" }],
  });
  assert.equal(terjualOf(p), 0);
  assert.equal(sisaOf(p), 100);
  assert.deepEqual(terjualPerSatuan(p), { ikat: 3 });
  assert.equal(konversiJumlah(1, "ikat", "kg"), null);
});

test("applySalesRows menyimpan satuan per penjualan", () => {
  const p = panenBaru();
  applySalesRows(p, [
    { id: null, tglJual: "2026-01-12", pembeli: "A", kuantitasJual: 2, hargaSatuan: 5000, satuan: "ikat" },
  ]);
  assert.equal(p.penjualan[0].satuan, "ikat");
});
