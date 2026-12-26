// Tes kontrak analitik panen & harga web (JS) x Android (Kotlin).
// Kasus dibaca dari tests/fixtures/analitik-contract.json yang sama dengan
// AnalitikContractTest.kt di sisi Android.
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

const { hitungAnalitikPanen } = require("../web/app.js");

const fixture = JSON.parse(
  fs.readFileSync(path.join(__dirname, "fixtures", "analitik-contract.json"), "utf8"),
);

for (const c of fixture.cases) {
  test(`kontrak analitik: ${c.name}`, () => {
    const actual = hitungAnalitikPanen(c.panen, c.biaya, c.pendapatan, c.laba);
    assert.deepEqual(actual, c.expected);
  });
}
