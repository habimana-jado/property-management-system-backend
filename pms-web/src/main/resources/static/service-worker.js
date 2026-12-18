const VERSION = 'v1';                       // bump on each deploy that changes the shell
const SHELL_CACHE = 'pms-shell-' + VERSION;
const ASSET_CACHE = 'pms-assets-' + VERSION;
const OFFLINE_URL = '/offline.html';

self.addEventListener('install', event => {
    event.waitUntil(
        caches.open(SHELL_CACHE).then(c => c.addAll([
            OFFLINE_URL,
            '/assets/images/pwa/icon-192.png'
        ]))
    );
    self.skipWaiting();
});

self.addEventListener('activate', event => {
    event.waitUntil(
        caches.keys().then(keys => Promise.all(
            keys.filter(k => k !== SHELL_CACHE && k !== ASSET_CACHE).map(k => caches.delete(k))
        )).then(() => self.clients.claim())
    );
});

self.addEventListener('fetch', event => {
    const req = event.request;
    const url = new URL(req.url);

    // Only same-origin GETs. POSTs (forms, CSRF) and everything else go straight to the server.
    if (req.method !== 'GET' || url.origin !== self.location.origin) return;

    // Full page loads: ALWAYS network (pages hold CSRF tokens and tenant data). Offline page on failure.
    if (req.mode === 'navigate') {
        event.respondWith(fetch(req).catch(() => caches.match(OFFLINE_URL)));
        return;
    }

    // Static assets: serve from cache instantly, refresh in the background.
    if (url.pathname.startsWith('/assets/')) {
        event.respondWith(
            caches.open(ASSET_CACHE).then(cache =>
                cache.match(req).then(cached => {
                    const network = fetch(req).then(res => {
                        if (res.ok) cache.put(req, res.clone());
                        return res;
                    }).catch(() => cached);
                    return cached || network;
                })
            )
        );
        return;
    }

    // Everything else (htmx fragments, /api, /logout, ...) is not touched.
});