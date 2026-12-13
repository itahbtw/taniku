#!/bin/sh
# Merakit web/app.js dari bagian-bagian sumber di web/js/parts/*.js.
# Jalankan setelah mengubah satu bagian mana pun.
set -eu
cd "$(dirname "$0")/.."
{
  echo '// app.js dihasilkan otomatis dari web/js/parts/*.js — jangan edit berkas ini langsung.'
  echo '// Ubah bagian sumbernya, lalu jalankan: sh scripts/build-web.sh'
  cat web/js/parts/*.js
} > web/app.js
echo "web/app.js dibuat dari $(ls web/js/parts/*.js | wc -l) bagian"
