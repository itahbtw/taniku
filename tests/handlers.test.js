const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const source = fs.readFileSync(
  path.join(__dirname, "..", "web", "app.js"),
  "utf8",
);

function handlersFromMarkup() {
  const names = new Set();
  const re = /on(?:click|change|input|submit)="([a-zA-Z_$][\w$]*)\(/g;
  let match;
  while ((match = re.exec(source))) {
    names.add(match[1]);
  }
  return [...names];
}

function exportedNames() {
  const names = new Set();
  const re = /browserWindow\.([a-zA-Z_$][\w$]*)\s*=/g;
  let match;
  while ((match = re.exec(source))) {
    names.add(match[1]);
  }
  return names;
}

test("semua handler inline onclick/onchange diekspos ke window", () => {
  const exported = exportedNames();
  const missing = handlersFromMarkup().filter((name) => !exported.has(name));
  assert.deepEqual(missing, [], `handler belum diekspos: ${missing.join(", ")}`);
});
