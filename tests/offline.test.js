const test = require("node:test");
const assert = require("node:assert/strict");

// Test the isOfflineFallback logic independently
function isOfflineFallback(locationObj) {
  return (
    locationObj.hostname === "appassets.androidplatform.net" ||
    new URLSearchParams(locationObj.search).has("site")
  );
}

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
  const emptyData = () => ({ lahan: [], musimTanam: [], aktivitas: [], panen: [] });
  assert.deepEqual(emptyData(), { lahan: [], musimTanam: [], aktivitas: [], panen: [] });
});