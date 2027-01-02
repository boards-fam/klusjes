/* koppelt openen, delen en opslaan van bestanden aan Android; een WebView kan dat zelf niet */
(()=>{
 if(window.__app)return;window.__app=1;
 const A=window.AndroidApp,STEP=3*262144;
 const b64=b=>new Promise((ok,no)=>{const r=new FileReader;r.onload=()=>ok(r.result.slice(r.result.indexOf(',')+1));r.onerror=()=>no(r.error);r.readAsDataURL(b)});
 let line=Promise.resolve();
 const send=(blob,name,how)=>line=line.then(async()=>{
  let ok=A.begin(name||'document');
  for(let n=0;ok&&n<blob.size;n+=STEP)ok=A.part(await b64(blob.slice(n,n+STEP)));
  if(!ok||!A.end(how,blob.type||'application/octet-stream'))throw 0;
 }).catch(()=>window.toast?.('Dit bestand kan niet worden geopend.'));
 /* of een reservekopie echt is opgeslagen, meldt Android zelf */
 const page=window.toast;window.toast=(m,undo)=>m==='De reservekopie is gemaakt.'?undefined:page(m,undo);
 window.give=(blob,name)=>{send(blob,name,'save')};
 window.openFile=(blob,name)=>{send(blob,name,'open')};
 navigator.canShare=d=>!!d?.files?.length;
 navigator.share=d=>send(d.files[0],d.files[0].name,'share');
 addEventListener('click',e=>{
  const a=e.target.closest?.('a[href^="blob:"]');if(!a)return;
  e.preventDefault();e.stopPropagation();
  let name=a.download;if(!name)try{name=filesOf(trip()).find(f=>urls.get(f.file)===a.href).fname}catch{name='document'}
  fetch(a.href).then(r=>r.blob()).then(b=>send(b,name,a.download?'save':'open')).catch(()=>window.toast?.('Dit bestand kan niet worden geopend.'));
 },true);
 const m=document.querySelector('meta[name=theme-color]');
 window.__balk=()=>A.bar(m.content);__balk();
 new MutationObserver(__balk).observe(m,{attributes:true});
})();
