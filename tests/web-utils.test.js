const test = require("node:test");
const assert = require("node:assert/strict");

const {
  clone,
  stableStringify,
  uidOf,
  mapOf,
  escapeHtml,
  formatRupiah,
  formatTanggal,
  today,
} = require("../web/lib/web-utils.js");

test("escapeHtml mengamankan karakter HTML", () => {
  assert.equal(escapeHtml('<a "x">&\'</a>'), "&lt;a &quot;x&quot;&gt;&amp;&#39;&lt;/a&gt;");
});

test("formatRupiah dan formatTanggal", () => {
  assert.equal(formatRupiah(1234567), "Rp 1.234.567");
  assert.equal(formatTanggal("2026-12-08"), "08/12/2026");
  assert.equal(formatTanggal(""), "-");
});

test("clone dan stableStringify tidak bergantung urutan key", () => {
  const source = { b: 2, a: { d: 4, c: 3 } };
  const copy = clone(source);
  assert.deepEqual(copy, source);
  assert.notEqual(copy, source);
  assert.equal(stableStringify(source), stableStringify({ a: { c: 3, d: 4 }, b: 2 }));
});

test("uidOf dan mapOf memetakan baris berdasarkan id", () => {
  assert.equal(uidOf("lahan", 7), "lahan:7");
  const map = mapOf([{ id: 7, nama: "A" }, { id: 8, nama: "B" }], "lahan");
  assert.equal(map.get("lahan:8").nama, "B");
});

test("today berformat YYYY-MM-DD", () => {
  assert.match(today(), /^\d{4}-\d{2}-\d{2}$/);
});
