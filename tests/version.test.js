const test = require("node:test");
const assert = require("node:assert/strict");

const store = new Map();
global.localStorage = {
  getItem: (key) => (store.has(key) ? store.get(key) : null),
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
};

const { appVersionInfo } = require("../web/app.js");

test("appVersionInfo membaca versi dari query APK", () => {
  assert.deepEqual(appVersionInfo("?app=1&v=10205&vn=1.2.5"), {
    version: "1.2.5",
    code: "10205",
  });
});

test("appVersionInfo membaca versi dari parameter site fallback", () => {
  const site = encodeURIComponent(
    "https://taniku.infinityfree.me/?app=1&v=10205&vn=1.2.5&_t=1",
  );
  assert.deepEqual(appVersionInfo("?site=" + site), {
    version: "1.2.5",
    code: "10205",
  });
});

test("appVersionInfo tidak mengarang versi di web tanpa parameter", () => {
  assert.deepEqual(appVersionInfo(""), { version: "", code: "" });
});
