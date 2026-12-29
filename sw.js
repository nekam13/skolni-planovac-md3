/* Offline shell for the Školníček web demo. */
const CACHE = "skolnicek-web-v9";
const ASSETS = [
  "./",
  "index.html",
  "demo.html",
  "app.html",
  "manifest.webmanifest",
  "assets/css/tokens.css",
  "assets/css/site.css",
  "assets/css/app.css",
  "assets/icons.svg",
  "assets/js/lang-cs.js",
  "assets/js/lang-en.js",
  "assets/js/i18n.js",
  "assets/js/site.js",
  "assets/js/app-data.js",
  "assets/js/app.js",
  "assets/img/icons/icon-180.png",
  "assets/img/icons/icon-192.png",
  "assets/img/icons/icon-512.png",
  "assets/img/screens/01-rozvrh.webp",
  "assets/img/screens/02-pisemky.webp",
  "assets/img/screens/03-predmety.webp",
  "assets/img/screens/04-nastaveni.webp",
  "assets/img/screens/05-uvitani.webp",
  "assets/img/screens/06-predmet.webp",
  "assets/img/screens/09-predmety-absence.webp",
  "assets/img/screens/11-rozvrh-aktivity.webp",
  "assets/img/screens/15-citat-dne.webp",
  "assets/img/screens/16-nastaveni-vzhled.webp",
  "assets/img/screens/17-nastaveni-pdf.webp",
];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches
      .open(CACHE)
      .then((cache) => cache.addAll(ASSETS))
      .then(() => self.skipWaiting())
      .catch(() => self.skipWaiting()),
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((key) => key !== CACHE).map((key) => caches.delete(key))))
      .then(() => self.clients.claim()),
  );
});

self.addEventListener("message", (event) => {
  if (event.data && event.data.type === "SKIP_WAITING") self.skipWaiting();
});

self.addEventListener("fetch", (event) => {
  const request = event.request;
  if (request.method !== "GET") return;
  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;

  if (request.mode === "navigate") {
    event.respondWith(
      fetch(request)
        .then((response) => {
          const copy = response.clone();
          caches.open(CACHE).then((cache) => cache.put(request, copy)).catch(() => {});
          return response;
        })
        .catch(async () => {
          const cached = await caches.match(request, { ignoreSearch: true });
          if (cached) return cached;
          if (url.pathname.endsWith("app.html")) return caches.match("app.html", { ignoreSearch: true });
          return caches.match("index.html", { ignoreSearch: true });
        }),
    );
    return;
  }

  event.respondWith(
    (async () => {
      // Versioned URLs (?v=) must bypass old caches, otherwise a deployed
      // update would keep serving stale JS/CSS without the search string.
      const versioned = url.searchParams.has("v");
      const cached = await caches.match(request, { ignoreSearch: !versioned });
      if (cached) return cached;
      try {
        const response = await fetch(request);
        if (!response || response.status !== 200) return response;
        const copy = response.clone();
        caches.open(CACHE).then((cache) => cache.put(request, copy)).catch(() => {});
        return response;
      } catch (_) {
        const fallback = versioned
          ? await caches.match(request, { ignoreSearch: true })
          : await caches.match("index.html", { ignoreSearch: true });
        return fallback || caches.match("index.html", { ignoreSearch: true });
      }
    })(),
  );
});
