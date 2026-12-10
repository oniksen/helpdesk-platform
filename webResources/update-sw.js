const SW_VERSION = 5;
const GATE_CACHE = 'gate-v5';
const LEGACY_DB_NAME = 'app-updates';

self.addEventListener('install', (event) => {
    self.skipWaiting();
});

self.addEventListener('activate', (event) => {
    event.waitUntil(
        Promise.all([
            self.clients.claim(),
            cleanupLegacyState(),
        ])
    );
});

// Service Worker обслуживает только гейт (/helpdesk-app/pwa/).
// Сборки приложения лежат вне его scope и никогда не кэшируются:
// актуальную версию определяет серверный манифест перед каждым запуском.
// Миграция со старого SW: удаляем локальную базу и старые кэши сборок.
function cleanupLegacyState() {
    const deleteLegacyDb = new Promise((resolve) => {
        try {
            const request = indexedDB.deleteDatabase(LEGACY_DB_NAME);
            request.onsuccess = () => resolve();
            request.onerror = () => resolve();
            request.onblocked = () => resolve();
        } catch (_) {
            resolve();
        }
    });

    const deleteStaleCaches = caches.keys()
        .then((keys) => Promise.all(
            keys.filter((key) => key !== GATE_CACHE).map((key) => caches.delete(key))
        ))
        .catch(() => {});

    return Promise.all([deleteLegacyDb, deleteStaleCaches]);
}

self.addEventListener('fetch', (event) => {
    const url = new URL(event.request.url);

    if (event.request.method !== 'GET') return;
    if (url.origin !== self.location.origin) return;

    // Только навигация на страницу гейта: сначала сеть, офлайн — кэш страницы.
    // Остальные GET-запросы (манифест, channels.json, сборки) идут в сеть.
    if (event.request.mode === 'navigate') {
        event.respondWith(networkFirst(event.request));
    }
});

async function networkFirst(request) {
    try {
        const response = await fetch(request);
        if (response && response.ok) {
            const cache = await caches.open(GATE_CACHE);
            await cache.put(normalizeKey(request), response.clone());
        }
        return response;
    } catch (_) {
        const cached = await caches.open(GATE_CACHE)
            .then((cache) => cache.match(normalizeKey(request)));
        if (cached) return cached;

        return new Response('Нет соединения', {
            status: 503,
            headers: { 'Content-Type': 'text/plain; charset=utf-8' },
        });
    }
}

function normalizeKey(request) {
    const url = new URL(request.url);
    url.search = '';
    return url.pathname;
}
