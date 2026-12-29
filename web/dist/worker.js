const cacheName = 'renshuu-shell-v1';
self.addEventListener('install', event=>event.waitUntil(caches.open(cacheName).then(c=>c.add('./index.html'))));
self.addEventListener('fetch',event=>{
  const url = new URL(event.request.url);
  if (event.request.mode !== 'navigate' || !['./','./index.html'].some(p=>new URL(p,self.registration.scope).pathname === url.pathname)) return;
  event.respondWith((async()=>{
    const cache = await caches.open(cacheName);
    try {
      const res = await fetch(event.request);
      if (res.ok) await cache.put('./index.html',res.clone()).catch(()=>{});
      return res;
    } catch { return cache.match('./index.html'); }
  })());
});
