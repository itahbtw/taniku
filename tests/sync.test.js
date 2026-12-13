const test = require("node:test");
const assert = require("node:assert/strict");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const { state, mergeData, computeChanges, stampChanges, deviceId, uidOf } = require("../web/app.js");

test("deviceId stabil dan unik per perangkat", () => {
  const a = deviceId();
  assert.ok(a && a.length > 4);
  assert.equal(deviceId(), a);
});

test("stampChanges menandai record baru, diubah, dan dihapus", () => {
  state.meta = {};
  const previous = {
    lahan: [{ id: 1, nama: "Lama", luas: 100 }],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  const next = {
    lahan: [
      { id: 1, nama: "Baru", luas: 100 },
      { id: 2, nama: "Tambah", luas: 200 },
    ],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  stampChanges(previous, next);
  assert.equal(state.meta[uidOf("lahan", 1)].d, 0);
  assert.equal(state.meta[uidOf("lahan", 2)].d, 0);
  assert.ok(state.meta[uidOf("lahan", 1)].u > 0);

  stampChanges(next, previous);
  assert.equal(state.meta[uidOf("lahan", 2)].d, 1);
  assert.equal(state.meta[uidOf("lahan", 2)].rec.nama, "Tambah");
});

test("mergeData menggabungkan perubahan dari dua sisi", () => {
  state.meta = { "lahan:1": { u: 10, d: 0 } };
  const base = {
    data: { lahan: [{ id: 1, nama: "Awal", luas: 100 }], musimTanam: [], aktivitas: [], panen: [] },
    meta: { "lahan:1": { u: 5, d: 0 } },
  };
  const local = {
    lahan: [{ id: 1, nama: "Dari HP", luas: 100 }],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  state.meta["lahan:1"].u = 10;
  const remote = {
    deviceId: "perangkat-lain",
    meta: { "lahan:1": { u: 8, d: 0 } },
    lahan: [{ id: 1, nama: "Awal", luas: 200 }],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  const merged = mergeData(base, local, remote);
  const row = merged.data.lahan[0];
  assert.equal(row.nama, "Dari HP");
  assert.equal(row.luas, 100);
});

test("computeChanges mendeteksi perubahan lokal sebelum base diperbarui", () => {
  state.base = {
    version: 1,
    data: { lahan: [{ id: 1, nama: "Lama" }], musimTanam: [], aktivitas: [], panen: [] },
    meta: { "lahan:1": { u: 5, d: 0, f: { nama: 5 } } },
  };
  state.data = {
    lahan: [{ id: 1, nama: "Baru" }],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  state.meta = { "lahan:1": { u: 10, d: 0, f: { nama: 10 } } };
  const changes = computeChanges();
  assert.equal(changes.length, 1);
  assert.equal(changes[0].rec.nama, "Baru");
});

test("field berbeda dari dua perangkat digabung", () => {
  state.meta = {
    "lahan:7": { u: 100, d: 0, f: { nama: 100, luas: 0 } },
  };
  const base = {
    data: {
      lahan: [{ id: 7, nama: "Awal", luas: 100, lokasi: "X" }],
      musimTanam: [],
      aktivitas: [],
      panen: [],
    },
    meta: { "lahan:7": { u: 5, d: 0, f: { nama: 5, luas: 5 } } },
  };
  const local = {
    lahan: [{ id: 7, nama: "Dari HP A", luas: 100, lokasi: "X" }],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  const remote = {
    deviceId: "hp-b",
    meta: {
      "lahan:7": { u: 200, d: 0, f: { nama: 0, luas: 200 } },
    },
    lahan: [{ id: 7, nama: "Awal", luas: 250, lokasi: "X" }],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  const merged = mergeData(base, local, remote);
  assert.equal(merged.data.lahan[0].nama, "Dari HP A");
  assert.equal(merged.data.lahan[0].luas, 250);
});

test("tombstone lokal mengalahkan record server", () => {
  state.meta = { "lahan:1": { u: 10, d: 1, rec: { id: 1, nama: "Hapus" } } };
  const base = {
    data: { lahan: [{ id: 1, nama: "Awal" }], musimTanam: [], aktivitas: [], panen: [] },
    meta: { "lahan:1": { u: 5, d: 0 } },
  };
  const local = { lahan: [], musimTanam: [], aktivitas: [], panen: [] };
  const remote = {
    deviceId: "server",
    meta: { "lahan:1": { u: 5, d: 0 } },
    lahan: [{ id: 1, nama: "Awal" }],
    musimTanam: [],
    aktivitas: [],
    panen: [],
  };
  const merged = mergeData(base, local, remote);
  assert.equal(merged.data.lahan.length, 0);
  assert.equal(merged.meta["lahan:1"].d, 1);
});
