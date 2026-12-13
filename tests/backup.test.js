const test = require("node:test");
const assert = require("node:assert/strict");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const { inspectBackup } = require("../web/app.js");

function backup(overrides = {}) {
  return JSON.stringify({
    app: "taniku",
    format: 1,
    exportedAt: 1796549833035,
    versionName: "2.0.0",
    accountEmail: "uji@taniku.local",
    data: {
      lahan: [{ id: 1, nama: "A" }, { id: 2, nama: "B" }],
      musimTanam: [{ id: 3 }],
      aktivitas: [],
      panen: [{ id: 4 }],
    },
    meta: {},
    base: { version: 0, data: {}, meta: {} },
    ...overrides,
  });
}

test("inspectBackup membaca ringkasan cadangan Taniku", () => {
  const preview = inspectBackup(backup());
  assert.equal(preview.lahan, 2);
  assert.equal(preview.musim, 1);
  assert.equal(preview.aktivitas, 0);
  assert.equal(preview.panen, 1);
  assert.equal(preview.accountEmail, "uji@taniku.local");
  assert.equal(preview.versionName, "2.0.0");
});

test("inspectBackup menolak file yang bukan cadangan Taniku", () => {
  assert.throws(
    () => inspectBackup(JSON.stringify({ app: "lain" })),
    /bukan cadangan Taniku/,
  );
});

test("inspectBackup menolak JSON rusak", () => {
  assert.throws(() => inspectBackup("{rusak"), /tidak valid/);
});

test("inspectBackup menolak cadangan tanpa data", () => {
  assert.throws(
    () => inspectBackup(JSON.stringify({ app: "taniku" })),
    /tidak berisi data/,
  );
});
