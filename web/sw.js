// Service Worker for Taniku PWA
// network-first untuk app shell agar update selalu kepakai;
// cache-first + revalidasi latar belakang untuk aset statis (gambar, ikon, Chart.js).
const CACHE_NAME = "taniku-v42";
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

function isStaticAsset(pathname) {
  return (
    pathname.startsWith("/img/") ||
    pathname === "/chart.umd.min.js" ||
    pathname === "/favicon.svg" ||
    pathname === "/favicon.png" ||
    pathname === "/icon-192.png" ||
    pathname === "/icon-512.png"
  );
}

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
  if (event.request.method !== "GET") return;
  const url = new URL(event.request.url);
  // Abaikan request non-HTTP(S) (mis. ekstensi browser) atau lintas origin.
  if (url.protocol !== "http:" && url.protocol !== "https:") return;
  if (url.origin !== self.location.origin) return;

  // API: network-first, tidak di-cache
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

  // Aset statis/media: stale-while-revalidate agar ringan & instan.
  if (isStaticAsset(url.pathname)) {
    event.respondWith(
      caches.open(CACHE_NAME).then((cache) =>
        cache.match(event.request).then((cached) => {
          const networkFetch = fetch(event.request)
            .then((response) => {
              if (response && response.ok && response.type === "basic") {
                cache.put(event.request, response.clone());
              }
              return response;
            })
            .catch(() => cached);
          return cached || networkFetch;
        })
      )
    );
    return;
  }

  // App shell (HTML/CSS/JS): NETWORK-FIRST agar deploy baru langsung kepakai.
  event.respondWith(
    fetch(event.request, { cache: "no-store" })
      .then((response) => {
        if (response && response.ok && response.type === "basic") {
          const clone = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
        }
        return response;
      })
      .catch(() => caches.match(event.request).then((cached) => cached || caches.match("/")))
  );
});