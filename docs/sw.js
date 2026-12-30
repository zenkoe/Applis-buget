// Garde l'application disponible sans Internet. VERSION est calculée par web/version.mjs : ne pas la modifier à la main.
const VERSION = 'bd765f42aacb';
const FILES = ['./', 'style.css', 'app.js', 'logic.js', 'manifest.webmanifest', 'icon-180.png', 'icon-192.png', 'icon-512.png'];
const PREFIX = 'mon-budget-', NAME = PREFIX + VERSION;

self.addEventListener('install', e => {
  // « reload » : sans lui, le cache du navigateur pourrait fournir d'anciens fichiers.
  e.waitUntil(caches.open(NAME).then(c => c.addAll(FILES.map(f => new Request(f, { cache: 'reload' })))).then(() => self.skipWaiting()));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys()
    .then(keys => Promise.all(keys.filter(k => k.startsWith(PREFIX) && k !== NAME).map(k => caches.delete(k))))
    .then(() => self.clients.claim()));
});
self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.origin !== location.origin) return;
  const key = e.request.mode === 'navigate' ? './' : e.request;
  e.respondWith(caches.open(NAME).then(c => c.match(key, { ignoreSearch: true })).then(hit => hit || fetch(e.request)));
});
