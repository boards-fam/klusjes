/* bewaart het bord op het apparaat, zodat het ook zonder internet opent; een nieuwe versie is er bij de volgende keer openen */
const NAME='klusjesbord-11';
const FILES=['./','index.html','manifest.webmanifest','icon-192.png','icon-512.png','fonts/baloo-2-latin-600-normal.woff2','fonts/baloo-2-latin-800-normal.woff2','fonts/nunito-latin-600-normal.woff2','fonts/nunito-latin-800-normal.woff2'];
addEventListener('install',e=>e.waitUntil(caches.open(NAME).then(c=>c.addAll(FILES)).then(()=>skipWaiting())));
addEventListener('activate',e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(n=>n.startsWith('klusjesbord-')&&n!==NAME).map(n=>caches.delete(n)))).then(()=>clients.claim())));
addEventListener('fetch',e=>{
 if(e.request.method!=='GET'||new URL(e.request.url).origin!==location.origin)return;
 e.respondWith(caches.open(NAME).then(async c=>{
  const old=await c.match(e.request,{ignoreSearch:true});
  const fresh=fetch(e.request).then(r=>{if(r.ok)c.put(e.request,r.clone());return r});
  if(old){e.waitUntil(fresh.catch(()=>{}));return old}
  return fresh;
 }));
});
