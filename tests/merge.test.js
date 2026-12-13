const test = require("node:test");
const assert = require("node:assert/strict");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const { state, mergeData, emptyData, clone, uidOf, normalizeDataShape } = require("../web/app.js");

test("normalizeDataShape menangani input null/undefined", () => {
  const result = normalizeDataShape(null);
  assert.deepEqual(result.lahan, []);
  assert.deepEqual(result.musimTanam, []);
  assert.deepEqual(result.aktivitas, []);
  assert.deepEqual(result.panen, []);
});

test("normalizeDataShape memfilter non-object items", () => {
  const result = normalizeDataShape({ lahan: [null, "str", { id: 1, nama: "A" }] });
  assert.equal(result.lahan.length, 1);
  assert.equal(result.lahan[0].nama, "A");
});

test("mergeData: local change only", () => {
  state.meta = {};
  const base = { version: 1, data: emptyData(), meta: {} };
  const local = { lahan: [{ id: 1, nama: "Baru", luas: 100 }], musimTanam: [], aktivitas: [], panen: [] };
  const remote = { data: emptyData(), meta: {}, deviceId: "dev1" };
  const merged = mergeData(base, local, remote);
  assert.equal(merged.data.lahan.length, 1);
  assert.equal(merged.data.lahan[0].nama, "Baru");
});

test("mergeData: remote change only", () => {
  state.meta = {};
  const base = { version: 1, data: emptyData(), meta: {} };
  const local = emptyData();
  const remoteData = { lahan: [{ id: 2, nama: "Remote", luas: 200 }], musimTanam: [], aktivitas: [], panen: [] };
  const remote = { data: remoteData, meta: { "lahan:2": { u: Date.now() + 1000, d: 0, f: { nama: Date.now() + 1000 } } }, deviceId: "dev2" };
  const merged = mergeData(base, local, remote);
  assert.equal(merged.data.lahan.length, 1);
  assert.equal(merged.data.lahan[0].nama, "Remote");
});

test("mergeData: delete wins", () => {
  state.meta = {};
  const base = { version: 1, data: { lahan: [{ id: 1, nama: "Lama", luas: 100 }], musimTanam: [], aktivitas: [], panen: [] }, meta: { "lahan:1": { u: 1000, d: 0, f: {} } } };
  state.meta = { "lahan:1": { u: 2000, d: 1, rec: { id: 1, nama: "Lama", luas: 100 }, f: {} } };
  const local = emptyData();
  const remote = { data: { lahan: [{ id: 1, nama: "Lama", luas: 100 }], musimTanam: [], aktivitas: [], panen: [] }, meta: { "lahan:1": { u: 1000, d: 0, f: {} } }, deviceId: "dev2" };
  const merged = mergeData(base, local, remote);
  assert.equal(merged.data.lahan.length, 0);
});

test("emptyData returns all empty arrays", () => {
  const d = emptyData();
  assert.deepEqual(d.lahan, []);
  assert.deepEqual(d.musimTanam, []);
  assert.deepEqual(d.aktivitas, []);
  assert.deepEqual(d.panen, []);
});

test("clone creates deep copy", () => {
  const orig = { a: { b: [1, 2, 3] } };
  const copy = clone(orig);
  copy.a.b.push(4);
  assert.equal(orig.a.b.length, 3);
  assert.equal(copy.a.b.length, 4);
});

test("uidOf creates correct format", () => {
  assert.equal(uidOf("lahan", 123), "lahan:123");
  assert.equal(uidOf("aktivitas", 456), "aktivitas:456");
});