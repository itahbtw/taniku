(function (root, factory) {
  if (typeof module === "object" && module.exports) module.exports = factory();
  else root.TanikuWebUtils = factory();
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  function clone(value) {
    return JSON.parse(JSON.stringify(value));
  }

  function stableStringify(value) {
    if (value === null || typeof value !== "object") return JSON.stringify(value);
    if (Array.isArray(value)) {
      const items = value.map(stableStringify).sort();
      return "[" + items.join(",") + "]";
    }
    return "{" + Object.keys(value).sort().map(k => JSON.stringify(k) + ":" + stableStringify(value[k])).join(",") + "}";
  }

  function uidOf(key, id) {
    return key + ":" + id;
  }

  function mapOf(items, key) {
    const map = new Map();
    (Array.isArray(items) ? items : []).forEach((row) => {
      if (row && row.id !== undefined && row.id !== null) {
        map.set(uidOf(key, row.id), row);
      }
    });
    return map;
  }

  function escapeHtml(value) {
    return String(value == null ? "" : value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function formatRupiah(n) {
    return "Rp " + Math.round(n).toLocaleString("id-ID");
  }

  function formatTanggal(s) {
    if (!s) return "-";
    const [y, m, d] = String(s).slice(0, 10).split("-");
    if (!y || !m || !d) return escapeHtml(s);
    return `${d.padStart(2, "0")}/${m.padStart(2, "0")}/${y}`;
  }

  function today() {
    const d = new Date();
    const local = new Date(d.getTime() - d.getTimezoneOffset() * 60000);
    return local.toISOString().split("T")[0];
  }

  return {
    clone,
    stableStringify,
    uidOf,
    mapOf,
    escapeHtml,
    formatRupiah,
    formatTanggal,
    today,
  };
});
