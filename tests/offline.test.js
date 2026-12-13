const test = require("node:test");
const assert = require("node:assert/strict");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const { isOfflineFallback, emptyData } = require("../web/app.js");

test("isOfflineFallback returns true for appassets hostname", () => {
  assert.equal(isOfflineFallback({ hostname: "appassets.androidplatform.net", search: "" }), true);
});

test("isOfflineFallback returns true when site param present", () => {
  assert.equal(isOfflineFallback({ hostname: "example.com", search: "?site=https://example.com" }), true);
});

test("isOfflineFallback returns false for normal web", () => {
  assert.equal(isOfflineFallback({ hostname: "taniku.infinityfree.me", search: "" }), false);
});

test("emptyData returns correct structure", () => {
  assert.deepEqual(emptyData(), {
    lahan: [],
    musimTanam: [],
    aktivitas: [],
    panen: [],
    saprotan: [],
    riwayatStok: [],
  });
});
