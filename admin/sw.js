const CACHE = "waslayn-admin-v1";
const ASSETS = ["./", "index.html", "styles.css", "app.js", "config.js", "manifest.webmanifest"];
self.addEventListener("install", (e) => e.waitUntil(caches.open(CACHE).then((c) => c.addAll(ASSETS)).then(() => self.skipWaiting())));
self.addEventListener("activate", (e) => e.waitUntil(self.clients.claim()));
self.addEventListener("fetch", (e) => {
  if (e.request.method !== "GET" || e.request.url.includes("/admin/")) return;
  e.respondWith(caches.match(e.request).then((hit) => hit || fetch(e.request)));
});
