const test = require("node:test");
const assert = require("node:assert/strict");

const { backupIsEncrypted, encryptBackup, decryptBackup } = require("../web/lib/backup-crypto.js");

test("cadangan terenkripsi bisa dibuka dengan kata sandi yang sama", async () => {
  const plain = JSON.stringify({ app: "taniku", data: { lahan: [{ id: 1 }] } });
  const locked = await encryptBackup(plain, "sandi-uji");
  assert.equal(backupIsEncrypted(locked), true);
  assert.equal(await decryptBackup(locked, "sandi-uji"), plain);
});

test("cadangan menolak kata sandi yang salah", async () => {
  const locked = await encryptBackup("rahasia", "benar");
  await assert.rejects(() => decryptBackup(locked, "salah"), /salah atau file rusak/);
});
