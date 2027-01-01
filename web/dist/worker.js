const cacheName = 'renshuu-shell-44e96d00371df984';
const buildFiles = ["./course/ja.js?v=7cebc771d51a7ba6","./assets/icon.png","./assets/island_day.webp","./assets/island_night.webp","./assets/otter_boat.webp"];
const shellFiles = [
  './index.html',
  './dictionary/manifest.json',
  './dictionary/ja-teaching.json',
  './dictionary/packs/index.json',
  './dictionary/packs/ja-jmdict-common.jsonl.gz',
  ...buildFiles
];
const urlFor = path => new URL(path, self.registration.scope);

self.addEventListener('install', event => event.waitUntil((async () => {
  const cache = await caches.open(cacheName);
  await cache.addAll(shellFiles.map(path => new Request(urlFor(path), {cache:'reload'})));
  const index = await (await cache.match('./dictionary/packs/index.json')).json();
  if(index.schemaVersion !== 1 || !Array.isArray(index.packs)) throw Error('Invalid dictionary pack registry.');
  const manifests = index.packs.map(pack => {
    if(!/^[a-z]{2,3}-[a-z]+-en\.manifest\.json$/.test(pack.manifest)) throw Error('Invalid dictionary manifest path.');
    return new Request(urlFor('./dictionary/packs/'+pack.manifest), {cache:'reload'});
  });
  await cache.addAll(manifests);
  await self.skipWaiting();
})()));

self.addEventListener('activate', event => event.waitUntil((async () => {
  const keys = await caches.keys();
  await Promise.all(keys.filter(key => key.startsWith('renshuu-shell-') && key !== cacheName).map(key => caches.delete(key)));
  await self.clients.claim();
})()));

self.addEventListener('fetch', event => {
  if(event.request.method !== 'GET') return;
  const url = new URL(event.request.url);
  const scope = urlFor('./');
  if(url.origin !== scope.origin || !url.pathname.startsWith(scope.pathname)) return;
  if(event.request.mode === 'navigate' && ['./','./index.html'].some(path => urlFor(path).pathname === url.pathname)) {
    event.respondWith((async () => {
      const cache = await caches.open(cacheName);
      try {
        const response = await fetch(event.request, {cache:'no-cache'});
        if(response.ok) await cache.put('./index.html', response.clone()).catch(() => {});
        return response;
      } catch {
        return await cache.match('./index.html') || Response.error();
      }
    })());
  } else if(buildFiles.some(path => urlFor(path).href === url.href) || url.pathname.startsWith(urlFor('./dictionary/').pathname)) {
    event.respondWith((async () => {
      const cache = await caches.open(cacheName);
      return await cache.match(event.request) || fetch(event.request);
    })());
  }
});
