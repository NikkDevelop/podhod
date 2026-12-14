/* Service worker приложения «Подход».
   Меняй CACHE_VERSION вместе с APP_VERSION в app.js и version в version.json. */

const CACHE_VERSION = "v0.5";
const CACHE_NAME = "podhod-" + CACHE_VERSION;

const SHELL = [
  "./",
  "./index.html",
  "./app.js",
  "./manifest.webmanifest",
  "./version.json",
  "./icons/icon-192.png",
  "./icons/icon-512.png"
];

const NETWORK_FIRST = ["/", "/index.html", "/app.js", "/version.json"];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => Promise.all(SHELL.map((url) => cache.add(url).catch(() => null))))
      .catch(() => null)
  );
});

self.addEventListener("activate", (event) => {
  event.waitUntil((async () => {
    const keys = await caches.keys();
    await Promise.all(keys.filter((key) => key !== CACHE_NAME).map((key) => caches.delete(key)));
    await self.clients.claim();
  })());
});

self.addEventListener("message", (event) => {
  if (event.data === "SKIP_WAITING") self.skipWaiting();
});

async function networkFirst(request, cacheKey){
  const cache = await caches.open(CACHE_NAME);
  try {
    const fresh = await fetch(request);
    if (fresh && fresh.ok) cache.put(cacheKey || request, fresh.clone());
    return fresh;
  } catch (e){
    const cached = await caches.match(cacheKey || request);
    if (cached) return cached;
    throw e;
  }
}

async function cacheFirst(request){
  const cached = await caches.match(request);
  if (cached){
    fetch(request).then((fresh) => {
      if (fresh && fresh.ok) caches.open(CACHE_NAME).then((cache) => cache.put(request, fresh));
    }).catch(() => null);
    return cached;
  }
  try {
    const fresh = await fetch(request);
    if (fresh && fresh.ok) caches.open(CACHE_NAME).then((cache) => cache.put(request, fresh.clone()));
    return fresh;
  } catch (e){
    const fallback = await caches.match("./index.html");
    if (fallback) return fallback;
    throw e;
  }
}

self.addEventListener("fetch", (event) => {
  const request = event.request;
  if (request.method !== "GET") return;

  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;
  if (url.pathname.startsWith("/api/")) return;

  if (request.mode === "navigate"){
    event.respondWith((async () => {
      try {
        return await networkFirst(request, "./index.html");
      } catch (e){
        const cached = await caches.match("./index.html");
        if (cached) return cached;
        return new Response("Нет сети и нет сохранённой копии", {
          status: 503,
          headers: {"Content-Type": "text/plain; charset=utf-8"}
        });
      }
    })());
    return;
  }

  if (NETWORK_FIRST.indexOf(url.pathname) >= 0){
    event.respondWith(networkFirst(request).catch(async () => {
      const cached = await caches.match(request);
      if (cached) return cached;
      return new Response("", {status: 504});
    }));
    return;
  }

  event.respondWith(cacheFirst(request));
});
