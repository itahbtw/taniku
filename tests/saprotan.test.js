const test = require("node:test");
const assert = require("node:assert/strict");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const { sortSaprotanByUpdated } = require("../web/app.js");

test("saprotan diurutkan dari yang terakhir diubah", () => {
  const rows = [
    { id: 1, updatedAt: "2026-12-01" },
    { id: 2, updatedAt: "2026-12-05" },
    { id: 3, updatedAt: "2026-12-03" },
  ];
  assert.deepEqual(sortSaprotanByUpdated(rows).map((r) => r.id), [2, 3, 1]);
});

test("updatedAt sama diurutkan dari id terbesar", () => {
  const rows = [
    { id: 4, updatedAt: "2026-12-05" },
    { id: 9, updatedAt: "2026-12-05" },
    { id: 7, updatedAt: "2026-12-05" },
  ];
  assert.deepEqual(sortSaprotanByUpdated(rows).map((r) => r.id), [9, 7, 4]);
});

test("createdAt dipakai bila updatedAt kosong", () => {
  const rows = [
    { id: 1, createdAt: "2026-11-01" },
    { id: 2, createdAt: "2026-11-20" },
  ];
  assert.deepEqual(sortSaprotanByUpdated(rows).map((r) => r.id), [2, 1]);
});

test("tidak mengubah array asli", () => {
  const rows = [
    { id: 1, updatedAt: "2026-12-01" },
    { id: 2, updatedAt: "2026-12-02" },
  ];
  sortSaprotanByUpdated(rows);
  assert.deepEqual(rows.map((r) => r.id), [1, 2]);
});

test("timestamp lengkap di hari yang sama tetap urut waktu", () => {
  const rows = [
    { id: 1, updatedAt: "2026-12-05T09:00:00.000Z" },
    { id: 2, updatedAt: "2026-12-05T10:00:00.000Z" },
  ];
  assert.deepEqual(sortSaprotanByUpdated(rows).map((r) => r.id), [2, 1]);
});
