// Tes kontrak bersama web (JS) x Android (Kotlin) — fase 3.
// Kasus dan expected dibaca dari tests/fixtures/shared-contract.json yang
// sama dengan yang dipakai SharedContractTest.kt di sisi Android. Bila salah
// satu platform berubah perilakunya, tes di platform itu gagal.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const {
  state,
  mergeData,
  computeChangesFor,
  emptyData,
  clone,
  stokEfektifSaprotan,
  saprotanKapasitasOf,
  stokTersediaUntukItem,
  terjualOf,
  sisaOf,
  pendapatanOf,
} = require("../web/app.js");

const fixture = JSON.parse(
  fs.readFileSync(path.join(__dirname, "fixtures", "shared-contract.json"), "utf8"),
);

function normFieldMap(f) {
  const out = {};
  Object.keys(f || {})
    .sort()
    .forEach((k) => {
      out[k] = "T";
    });
  return out;
}
function normChanges(changes) {
  return changes
    .map((ch) => ({
      uid: ch.uid,
      key: ch.key,
      id: ch.id,
      d: ch.d,
      rec: ch.rec,
      f: normFieldMap(ch.f),
    }))
    .sort((a, b) => a.uid.localeCompare(b.uid));
}
function normMeta(meta) {
  const out = {};
  Object.keys(meta)
    .sort()
    .forEach((uid) => {
      const e = meta[uid] || {};
      out[uid] = { u: "T", d: e.d || 0, f: normFieldMap(e.f) };
      if (e.rec) out[uid].rec = e.rec;
    });
  return out;
}

test("kontrak: emptyData lengkap enam koleksi", () => {
  assert.deepEqual(emptyData(), fixture.emptyData);
});

for (const c of fixture.merge) {
  test(`kontrak merge: ${c.name}`, () => {
    state.meta = clone(c.local.meta);
    const merged = mergeData(clone(c.base), clone(c.local.data), {
      data: clone(c.remote.data),
      meta: clone(c.remote.meta),
      deviceId: c.remote.deviceId,
    });
    assert.deepEqual(merged.data, c.expected.data);
    assert.deepEqual(merged.meta, c.expected.meta);
  });
}

for (const c of fixture.stok) {
  test(`kontrak stok: ${c.name}`, () => {
    state.data = Object.assign(emptyData(), clone(c.data));
    assert.equal(stokEfektifSaprotan(clone(c.row)), c.expectedStok);
    assert.equal(saprotanKapasitasOf(clone(c.row)), c.expectedKapasitas);
  });
}

for (const c of fixture.penjualan) {
  test(`kontrak penjualan: ${c.name}`, () => {
    assert.equal(terjualOf(clone(c.panen)), c.expected.terjual);
    assert.equal(sisaOf(clone(c.panen)), c.expected.sisa);
    assert.equal(pendapatanOf(clone(c.panen)), c.expected.pendapatan);
  });
}

for (const c of fixture.stokUntukEdit || []) {
  test(`kontrak stok-untuk-edit: ${c.name}`, () => {
    state.data = Object.assign(emptyData(), clone(c.data));
    assert.equal(
      stokTersediaUntukItem(clone(c.row), c.existing ? clone(c.existing) : null),
      c.expectedTersedia,
    );
  });
}

for (const c of fixture.computeChanges) {
  test(`kontrak computeChanges: ${c.name}`, () => {
    const meta = clone(c.meta);
    const changes = computeChangesFor(
      clone(c.data),
      meta,
      { meta: clone(c.baseMeta) },
    );
    assert.deepEqual(normChanges(changes), c.expected.changes);
    assert.deepEqual(normMeta(meta), c.expected.meta);
  });
}
