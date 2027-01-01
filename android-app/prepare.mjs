// يبني www لتطبيق أندرويد من index.html الخاص بالموقع نفسه، دون تعديل نسخة الموقع.
import fs from 'node:fs';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';
const here = path.dirname(fileURLToPath(import.meta.url)), out = path.join(here, 'www');
const web = path.resolve(process.env.WEB_DIR || path.join(here, '..'));
fs.rmSync(out, { recursive: true, force: true }); fs.mkdirSync(out);
fs.copyFileSync(path.join(web, 'icon-192.png'), path.join(out, 'icon-192.png'));
let links = '';
for (const [pkg, weights] of [['ibm-plex-sans-arabic', [400, 500, 600]], ['baloo-bhaijaan-2', [600, 800]], ['amiri-quran', [400]]]) {
  for (const w of weights) links += `<link rel="stylesheet" href="fonts/${pkg}/${w}.css">`;
  if (process.env.PAGE_ONLY) continue;
  const src = path.join(here, 'node_modules/@fontsource', pkg), dst = path.join(out, 'fonts', pkg);
  if (!fs.existsSync(src)) { if (process.env.CI) throw new Error('missing font ' + pkg); continue; }
  fs.mkdirSync(path.join(dst, 'files'), { recursive: true });
  for (const w of weights) {
    const css = fs.readFileSync(path.join(src, w + '.css'), 'utf8').replace(/,\s*url\([^)]*\.woff\)\s*format\([^)]*\)/g, '');
    for (const m of css.matchAll(/files\/([^)'"]+)/g)) fs.copyFileSync(path.join(src, 'files', m[1]), path.join(dst, 'files', m[1]));
    fs.writeFileSync(path.join(dst, w + '.css'), css);
  }
}
let h = fs.readFileSync(path.join(web, 'index.html'), 'utf8');
// كل تعديل يجب أن يجد موضعه مرة واحدة، وإلا يتوقف البناء بدل إخراج نسخة ناقصة
const swap = (a, b) => { const n = h.split(a).length - 1; if (n !== 1) throw new Error(`expected 1 match, found ${n}: ${a.slice(0, 70)}`); h = h.replace(a, () => b); };
const cut = (re, b) => { const n = [...h.matchAll(new RegExp(re, 'g'))].length; if (n !== 1) throw new Error(`expected 1 match, found ${n}: ${re}`); h = h.replace(re, () => b); };
cut(/<link href="https:\/\/fonts\.googleapis\.com\/css2[^>]*>/, links);
cut(/<link rel="preconnect" href="https:\/\/fonts\.googleapis\.com">/, ''); cut(/<link rel="preconnect" href="https:\/\/fonts\.gstatic\.com" crossorigin>/, '');
cut(/<link rel="manifest" href="manifest\.webmanifest">/, `<script>${fs.readFileSync(path.join(here, 'native.js'), 'utf8')}</script>`);
h = h.replace(/env\(safe-area-inset-(\w+)(,\s*0px)?\)/g, (m, s) => `var(--safe-area-inset-${s},env(safe-area-inset-${s},0px))`);
swap('function saveFile(name,blob){', 'function saveFile(name,blob){ if(NATIVE.on) return NATIVE.save(name,blob);');
swap('function saveLocal(){', 'function saveLocal(){ NATIVE.changed();');
swap("store.mode='local'; appShown=true; setNote('تُحفظ على هذا الجهاز فقط'); render();", "store.mode='local'; appShown=true; setNote('تُحفظ على هذا الجهاز فقط'); render(); NATIVE.changed(); if(NATIVE.on) remTick();");
swap('function startReminders(){', 'function startReminders(){ NATIVE.watch(function(){return reminderItems(dkey(today()),dkey(addDays(today(),13)))});');
swap('function startRinging(){', 'function startRinging(){ if(NATIVE.on&&NATIVE.strong){NATIVE.ring(); return;} if(NATIVE.on&&document.hidden) return; NATIVE.hush();');
swap('function stopRinging(){', 'function stopRinging(){ if(NATIVE.on&&NATIVE.strong) NATIVE.ringOff(); NATIVE.hush();');
swap('function capFinish(c,quiet,full){', 'function capFinish(c,quiet,full){ if(!quiet) NATIVE.late({at:c.end,lead:0});');
swap('function showNote(it){', 'function showNote(it){ NATIVE.late(it);');
swap('function capSchedEnd(c){', 'function capSchedEnd(c){ if(NATIVE.on){NATIVE.capEnd(c); return;}');
swap('if(v) capSchedEnd(v); else capOutsideClear();}', 'if(v) capSchedEnd(v); else {capOutsideClear(); if(NATIVE.on) NATIVE.capEnd(null);}}');
swap("capReg().then(function(r){ if(!r||!r.showNotification) return;\n    r.showNotification('⏳ كبسولة: '", "if(NATIVE.on){NATIVE.capRun(c,c.paused?body:'تنتهي '+capEndTxt(c)); return;}\n  capReg().then(function(r){ if(!r||!r.showNotification) return;\n    r.showNotification('⏳ كبسولة: '");
swap('function capNoteClose(tag){', "function capNoteClose(tag){ if(NATIVE.on){ if(tag==='cap-run') NATIVE.capRunOff(); else NATIVE.capEnd(null); return; }");
swap("accept:'application/json,.json'", "accept:'*/*'");
swap("if('serviceWorker' in navigator && /^https?:$/.test(location.protocol)){", 'if(false){');
swap("var standalone=matchMedia('(display-mode: standalone)').matches||navigator.standalone===true;", 'var standalone=true;');
cut(/\nrender\(\);\ninitStore\(\);\n/, '\n' + fs.readFileSync(path.join(here, 'widget-web.js'), 'utf8') + 'render();\ninitStore();\n');
if (process.env.MARK) swap('</title>', process.env.MARK + '</title>');
fs.writeFileSync(path.join(out, 'index.html'), h);
const sha256 = createHash('sha256').update(h).digest('hex'), v = sha256.slice(0, 12);
fs.writeFileSync(path.join(out, 'version.json'), JSON.stringify({ v, sha256, ts: Date.now() }));
if (process.env.PAGE_ONLY) fs.renameSync(path.join(out, 'index.html'), path.join(out, `index.${v}.html`));
console.log('www ready');
