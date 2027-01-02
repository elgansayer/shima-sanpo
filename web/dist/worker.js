const scope = new URL('./', self.registration.scope);
const urlFor = path => new URL(path, scope);
const shellPrefix = 'shima-website-'+encodeURIComponent(scope.pathname)+'-';
<<<<<<< HEAD
const shellName = shellPrefix+'e31b3d9354ed9c4a';
||||||| 5d0509b
const shellName = shellPrefix+'ab19eae810687a61';
=======
const shellName = shellPrefix+'06a236e1eb7e6cfc';
>>>>>>> pr108
const courseCacheName = 'shima-course-v1-'+encodeURIComponent(scope.pathname);
const dictionaryCacheName = 'shima-dictionaries-v1';
const coursePath = urlFor('./course/ja.js').pathname;
const dictionaryPath = urlFor('./dictionary/').pathname;
const buildFiles = ["./assets/icon.png","./assets/island_day.webp","./assets/island_night.webp","./assets/otter_boat.webp","./assets/otter_book.webp","./assets/nunito-latin.woff2","./assets/nunito-latin-ext.woff2","./assets/nunito-cyrillic.woff2","./assets/nunito-cyrillic-ext.woff2","./assets/nunito-vietnamese.woff2","./assets/nunito-OFL.txt"];
const optionalFiles = ["./assets/atkinson-hyperlegible-next.woff2","./assets/atkinson-hyperlegible-next-OFL.txt","./assets/biz-udpgothic-regular.woff2","./assets/biz-udpgothic-bold.woff2","./assets/biz-udpgothic-OFL.txt"];
const shellFiles = ['./index.html', ...buildFiles];

self.addEventListener('install', event => event.waitUntil((async () => {
  const cache = await caches.open(shellName);
  await cache.addAll(shellFiles.map(path => new Request(urlFor(path), {cache:'reload'})));
  await self.skipWaiting();
})()));

async function migrateShell(name) {
  const legacy = await caches.open(name);
  const requests = await legacy.keys();
  if(!requests.some(request => request.url === urlFor('./index.html').href)) return;
  for(const request of requests) {
    const url = new URL(request.url);
    if(url.origin !== scope.origin) continue;
    const targetName = url.pathname === coursePath ? courseCacheName
      : url.pathname.startsWith(dictionaryPath) ? dictionaryCacheName : null;
    if(!targetName) continue;
    const target = await caches.open(targetName);
    if(await target.match(request)) continue;
    const response = await legacy.match(request);
    if(response) await target.put(request, response);
  }
  await caches.delete(name);
}

self.addEventListener('activate', event => event.waitUntil((async () => {
  const keys = await caches.keys();
  const oldShells = keys.filter(key => key.startsWith(shellPrefix) && key !== shellName);
  await Promise.all(oldShells.map(key => caches.delete(key)));
  for(const name of keys.filter(key => key.startsWith('renshuu-shell-'))) {
    // Preserve an older shell if cache storage cannot migrate a downloaded asset.
    try { await migrateShell(name); } catch {}
  }
  await self.clients.claim();
})()));

async function navigate(request) {
  const cache = await caches.open(shellName);
  try {
    const response = await fetch(request, {cache:'no-cache'});
    if(response.ok) await cache.put('./index.html', response.clone()).catch(() => {});
    return response;
  } catch {
    return await cache.match('./index.html') || Response.error();
  }
}

async function loadCourse(request) {
  const cache = await caches.open(courseCacheName).catch(() => null);
  const exact = await cache?.match(request) || await caches.match(request);
  if(exact) return exact;
  try {
    const response = await fetch(request);
    if(response.ok && cache) {
      try {
        await cache.put(request,response.clone());
        // Keep the two latest versions for cached pages from a previous release.
        const versions = await cache.keys();
        await Promise.all(versions.slice(0,-2).map(version => cache.delete(version)));
      } catch {}
    }
    return response;
  } catch {
    return await cache?.match(request,{ignoreSearch:true})
      || await caches.match(request,{ignoreSearch:true}) || Response.error();
  }
}

self.addEventListener('fetch', event => {
  if(event.request.method !== 'GET') return;
  const url = new URL(event.request.url);
  if(url.origin !== scope.origin || !url.pathname.startsWith(scope.pathname)) return;
  if(event.request.mode === 'navigate' && ['./','./index.html'].some(path => urlFor(path).pathname === url.pathname)) {
    event.respondWith(navigate(event.request));
  } else if(url.pathname === coursePath) {
    event.respondWith(loadCourse(event.request));
  } else if(optionalFiles.some(path => urlFor(path).href === url.href)) {
    event.respondWith((async () => {
      const cache = await caches.open(shellName).catch(() => null);
      const cached = await cache?.match(event.request);
      if(cached)return cached;
      const response = await fetch(event.request);
      if(response.ok)await cache?.put(event.request,response.clone()).catch(() => {});
      return response;
    })());
  } else if(buildFiles.some(path => urlFor(path).href === url.href)) {
    event.respondWith((async () => {
      const cache = await caches.open(shellName);
      return await cache.match(event.request) || fetch(event.request);
    })());
  }
});
