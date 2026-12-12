const CACHE='ehlibeyt-boykot-v2';
const FILES=['./boykot-urunleri.html','./boykot-manifest.json','./BoykotDedektifiWeb/brands.json'];
self.addEventListener('install',event=>event.waitUntil(caches.open(CACHE).then(cache=>cache.addAll(FILES)).then(()=>self.skipWaiting())));
self.addEventListener('activate',event=>event.waitUntil(caches.keys().then(keys=>Promise.all(keys.filter(key=>key.startsWith('ehlibeyt-boykot-')&&key!==CACHE).map(key=>caches.delete(key)))).then(()=>self.clients.claim())));
self.addEventListener('fetch',event=>{
  if(event.request.method!=='GET')return;
  const url=new URL(event.request.url);
  const isFoodFacts=url.hostname==='world.openfoodfacts.org';
  if(isFoodFacts){
    event.respondWith(caches.open(CACHE).then(async cache=>{
      const cached=await cache.match(event.request);
      const update=fetch(event.request).then(response=>{if(response.ok)cache.put(event.request,response.clone());return response});
      if(cached){event.waitUntil(update.catch(()=>{}));return cached}
      return update;
    }).catch(()=>new Response('{"status":0,"error":"offline"}',{status:503,headers:{'Content-Type':'application/json'}})));
    return;
  }
  if(url.origin===self.location.origin){
    event.respondWith(caches.match(event.request).then(cached=>cached||fetch(event.request).then(response=>{if(response.ok){const copy=response.clone();caches.open(CACHE).then(cache=>cache.put(event.request,copy))}return response})));
  }
});