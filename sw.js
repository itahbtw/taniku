// Service Worker for Taniku PWA
// network-first agar update selalu kepakai; cache hanya fallback offline.
const CACHE_NAME = "taniku-v10";
const STATIC_ASSETS = [
  "/",
  "/index.html",
  "/styles.css",
  "/styles-app.css",
  "/styles-expressive.css",
  "/app.js",
  "/lib/web-utils.js",
  "/lib/backup-crypto.js",
  "/chart.umd.min.js",
  "/favicon.svg",
  "/favicon.png",
  "/icon-192.png",
  "/icon-512.png",
  "/manifest.json",
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(STATIC_ASSETS).catch(() => {}))
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

self.addEventListener("fetch", (event) => {
  const url = new URL(event.request.url);
  if (event.request.method !== "GET") return;

  // API: network-first, tidak cache
  if (url.pathname.startsWith("/api/")) {
    event.respondWith(
      fetch(event.request).catch(() =>
        new Response(JSON.stringify({ ok: false, message: "Offline" }), {
          headers: { "Content-Type": "application/json" },
        })
      )
    );
    return;
  }

  // App shell + assets: NETWORK-FIRST agar update langsung kepakai.
  // no-store: lewati cache HTTP InfinityFree (max-age 1 jam) supaya deploy
  // baru tidak tertahan versi lama.
  event.respondWith(
    fetch(event.request, { cache: "no-store" })
      .then((response) => {
        if (response && response.ok) {
          const clone = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
        }
        return response;
      })
      .catch(() => caches.match(event.request).then((cached) => cached || caches.match("/")))
  );
});