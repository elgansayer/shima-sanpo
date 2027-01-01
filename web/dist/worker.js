const cacheName = 'renshuu-shell-v2';
const shellFiles=['./index.html','./dictionary/manifest.json','./dictionary/ja-teaching.json','./dictionary/packs/index.json','./dictionary/packs/ja-jmdict-common.jsonl.gz'];
self.addEventListener('install', event=>event.waitUntil((async()=>{
  const cache=await caches.open(cacheName);await cache.addAll(shellFiles);
  const index=await (await cache.match('./dictionary/packs/index.json')).json();
  if(index.schemaVersion!==1||!Array.isArray(index.packs))throw Error('Invalid dictionary pack registry.');
  const manifests=index.packs.map(pack=>{
    if(!/^[a-z]{2,3}-[a-z]+-en\.manifest\.json$/.test(pack.manifest))throw Error('Invalid dictionary manifest path.');
    return './dictionary/packs/'+pack.manifest;
  });
  await cache.addAll(manifests);
})()));
self.addEventListener('activate',event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(key=>key.startsWith('renshuu-shell-')&&key!==cacheName).map(key=>caches.delete(key))))));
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
