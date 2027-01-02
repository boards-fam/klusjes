/* bewaart de planner op het apparaat, zodat hij ook zonder internet opent; een nieuwe versie is er bij de volgende keer openen */
const NAME='vakantie-15';
const FILES=['./','index.html','manifest.webmanifest','icon-192.png','icon-512.png','fonts/figtree-latin-wght-normal.woff2','kaart/leaflet.js','kaart/leaflet.css','pdf/jspdf.umd.min.js','pdf/noto-Regular.ttf','pdf/noto-Bold.ttf','../fonts/baloo-2-latin-600-normal.woff2','../fonts/baloo-2-latin-800-normal.woff2'];
addEventListener('install',e=>e.waitUntil(caches.open(NAME).then(c=>c.addAll(FILES.map(f=>new Request(f,{cache:'reload'})))).then(()=>skipWaiting())));
addEventListener('activate',e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(n=>n.startsWith('vakantie-')&&n!==NAME).map(n=>caches.delete(n)))).then(()=>clients.claim())));
addEventListener('fetch',e=>{
 if(e.request.method!=='GET'||new URL(e.request.url).origin!==location.origin||e.request.url===location.href)return;
 e.respondWith(caches.open(NAME).then(async c=>{
  const old=await c.match(e.request,{ignoreSearch:true});
  const fresh=fetch(e.request.url,{cache:'no-cache'}).then(r=>{if(r.ok)c.put(e.request,r.clone());return r});
  if(old){e.waitUntil(fresh.catch(()=>{}));return old}
  return fresh;
 }));
});
