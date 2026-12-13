(function (root, factory) {
  if (typeof module === "object" && module.exports) module.exports = factory();
  else root.TanikuBackupCrypto = factory();
})(typeof globalThis !== "undefined" ? globalThis : this, function () {
  function backupIsEncrypted(raw) {
    try {
      const json = JSON.parse(String(raw || ""));
      return !!json && json.app === "taniku" && json.format === 2 && json.encrypted === true;
    } catch (e) {
      return false;
    }
  }

  function bytesToBase64(bytes) {
    let text = "";
    for (let i = 0; i < bytes.length; i++) text += String.fromCharCode(bytes[i]);
    return btoa(text);
  }

  function base64ToBytes(text) {
    const raw = atob(text);
    const out = new Uint8Array(raw.length);
    for (let i = 0; i < raw.length; i++) out[i] = raw.charCodeAt(i);
    return out;
  }

  async function backupKey(password, salt, iterations) {
    const subtle = globalThis.crypto && globalThis.crypto.subtle;
    if (!subtle) throw new Error("Browser tidak mendukung enkripsi cadangan");
    const base = await subtle.importKey(
      "raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveKey"],
    );
    return subtle.deriveKey(
      { name: "PBKDF2", salt, iterations, hash: "SHA-256" },
      base,
      { name: "AES-GCM", length: 256 },
      false,
      ["encrypt", "decrypt"],
    );
  }

  async function encryptBackup(plain, password) {
    const salt = globalThis.crypto.getRandomValues(new Uint8Array(16));
    const iv = globalThis.crypto.getRandomValues(new Uint8Array(12));
    const iterations = 210000;
    const key = await backupKey(password, salt, iterations);
    const payload = await globalThis.crypto.subtle.encrypt(
      { name: "AES-GCM", iv }, key, new TextEncoder().encode(plain),
    );
    return JSON.stringify({
      app: "taniku", format: 2, encrypted: true,
      kdf: "PBKDF2-SHA256", iterations,
      salt: bytesToBase64(salt), iv: bytesToBase64(iv),
      cipher: "AES-GCM", payload: bytesToBase64(new Uint8Array(payload)),
    }, null, 2);
  }

  async function decryptBackup(raw, password) {
    if (!password) throw new Error("Cadangan terkunci. Masukkan kata sandi.");
    const json = JSON.parse(raw);
    const key = await backupKey(
      password,
      base64ToBytes(json.salt),
      Number(json.iterations) || 210000,
    );
    try {
      const plain = await globalThis.crypto.subtle.decrypt(
        { name: "AES-GCM", iv: base64ToBytes(json.iv) },
        key,
        base64ToBytes(json.payload),
      );
      return new TextDecoder().decode(plain);
    } catch (e) {
      throw new Error("Kata sandi cadangan salah atau file rusak");
    }
  }

  return { backupIsEncrypted, encryptBackup, decryptBackup };
});
