// الجسر بين «مخططي» وأندرويد: المنبهات، حفظ الملفات، وزر الرجوع. لا يحتوي أي بيانات شخصية.
(function(){
'use strict';
var C=window.Capacitor, P=(C&&C.Plugins)||{}, LN=P.LocalNotifications, CH='alarm_v1', CAP_RUN=900001, CAP_END=900002;
var perm='default', items=null, timer=null, lastSig='', asked=false, cap=null, queue=Promise.resolve();
var HAS=((C&&C.PluginHeaders)||[]).some(function(x){return x.name==='Planner'&&(x.methods||[]).some(function(m){return m.name==='ringStart'})}); // APK with real alarms and the focus lock
var PL=null, W=null, wT=null, wSig='', wQ=Promise.resolve(), started=Date.now(), checkedAt=0;
function later(f){queue=queue.then(f).catch(function(e){console.error('NATIVE',e&&e.message||e)}); return queue;}
function mapPerm(r){var d=r&&r.display; return d==='granted'?'granted':d==='denied'?'denied':'default';}
function readPerm(){return LN.checkPermissions().then(function(r){perm=mapPerm(r); return perm;});}
function idOf(s){var x=2166136261; for(var i=0;i<s.length;i++){x^=s.charCodeAt(i); x=Math.imul(x,16777619);} return 1000000+((x>>>0)%2000000000);}
function note(id,title,body,at,extra){var o={id:id,title:title,body:body,channelId:CH,extra:extra||{}}; if(at) o.schedule={at:new Date(at),allowWhileIdle:true}; return o;}

function sync(){
  if(!items||!LN) return Promise.resolve();
  var now=Date.now(), L=items().map(function(it){return {it:it,at:it.at-it.lead*60000};}).filter(function(x){return x.at>now+1000;}).sort(function(a,b){return a.at-b.at;}).slice(0,200);
  return readPerm().then(function(){
    if(perm==='default'&&L.length&&!asked){asked=true; return LN.requestPermissions().then(function(r){perm=mapPerm(r);});}
  }).then(function(){
    if(perm!=='granted') return;
    var sig=JSON.stringify(L.map(function(x){return [x.it.key,x.at,x.it.title,x.it.body];})); if(sig===lastSig) return;
    if(HAS) return LN.getPending().then(function(r){ // the old short notifications give way to real alarms
      return r.notifications.length?LN.cancel({notifications:r.notifications.map(function(x){return {id:x.id};})}):null;
    }).then(function(){ return PL.alarms({which:'list',list:JSON.stringify(L.map(function(x){return {key:x.it.key,at:x.at,title:(x.it.loud?'⏰ ':'تذكير: ')+x.it.title,body:x.it.body};}))}); }).then(function(){lastSig=sig;});
    return LN.getPending().then(function(r){
      var old=r.notifications.filter(function(x){return x.id>=1000000;}).map(function(x){return {id:x.id};});
      return old.length?LN.cancel({notifications:old}):null;
    }).then(function(){
      return L.length?LN.schedule({notifications:L.map(function(x){return note(idOf(x.it.key),(x.it.loud?'⏰ ':'تذكير: ')+x.it.title,x.it.body,x.at,{key:x.it.key});})}):null;
    }).then(function(){lastSig=sig;});
  });
}

/* التطبيق يستعمل Notification للإذن والتجربة فقط. المواعيد يجدولها أندرويد نفسه، فترن والتطبيق مغلق. */
function N(title,o){ if(/^test:/.test(o&&o.tag||'')) later(function(){return LN.schedule({notifications:[note(900003,title,o.body)]});}); }
N.requestPermission=function(cb){return LN.requestPermissions().then(function(r){perm=mapPerm(r); lastSig=''; NATIVE.changed(); if(cap) NATIVE.capEnd(cap); if(cb) cb(perm); return perm;});};
Object.defineProperty(N,'permission',{get:function(){return perm;}});

/* الودجت: ننقل ما شُطب أو أضيف فيه إلى التطبيق أولًا، ثم نرسل له آخر حالة. */
function wLater(f){wQ=wQ.then(f).catch(function(e){console.error('WIDGET',e&&e.message||e)}); return wQ;}
function push(){ clearTimeout(wT); if(!PL||!W||!W.ready()) return Promise.resolve(); return wLater(function(){ return W.snap().then(function(d){ var sig=d.snap+d.icons.length; if(sig===wSig) return; return PL.widget(d).then(function(){wSig=sig;}); }); }); }
function pull(){ if(!PL||!W) return Promise.resolve(); if(!W.ready()){ setTimeout(pull,300); return Promise.resolve(); }
  return wLater(function(){ return PL.ops().then(function(r){ NATIVE.api=r.api||1; var L=JSON.parse(r.ops||'[]'); if(!L.length&&!r.go) return; W.apply(L,r.go); wSig='';
    if(L.length) return new Promise(function(ok){setTimeout(ok,500);}).then(function(){return PL.opsDone({upTo:String(L[L.length-1].n)});}); }); }).then(push); }
/* تعديلات «مخططي» تنزل وحدها. إن وصلت والتطبيق فُتح للتو نعرضها فورًا، وإلا فعند الفتح التالي. */
function update(){ if(!PL||Date.now()-checkedAt<18e5||navigator.onLine===false) return; checkedAt=Date.now(); PL.update({}).then(function(r){ if(!r.ready||!W) return;
  if(Date.now()-started<12000&&W.ready()&&!W.editing()&&!document.querySelector('.alarmov')) pull().then(function(){PL.reload();}); else W.toast('وصل تحديث لمخططي، يظهر عند فتح التطبيق المرة القادمة'); }).catch(function(){}); }

var NATIVE=window.NATIVE={
  on:!!(C&&C.isNativePlatform&&C.isNativePlatform()&&LN),
  watch:function(f){items=f;},
  changed:function(){ if(!this.on) return; clearTimeout(timer); timer=setTimeout(function(){later(sync);},1200); clearTimeout(wT); wT=setTimeout(push,900); },
  widget:function(o){W=o;},
  api:1,
  pin:function(kind){return PL&&PL.pin?PL.pin({kind:kind||'tasks'}).then(function(r){return r.ok;}).catch(function(){return false;}):Promise.resolve(false);},
  push:push, pull:pull,
  strong:HAS,
  late:function(it){ this.isLate=HAS&&Date.now()-(it.at-it.lead*60000)>20000; }, // Android has rung for it already
  ring:function(){ var l=this.isLate; this.isLate=false; if(!l&&!document.hidden) PL.ringStart({title:'منبه مخططي'}).catch(function(){}); },
  ringOff:function(){ PL.ringStop().catch(function(){}); },
  canLock:function(){return HAS?PL.state().then(function(r){return !!r.canLock;}).catch(function(){return false;}):Promise.resolve(false);},
  quitAt:function(c){return HAS?PL.state().then(function(r){return String(c.end)===r.quitEnd?+r.quitAt:0;}).catch(function(){return 0;}):Promise.resolve(0);}, // when the emergency button ended this capsule
  askLock:function(){return PL.askLock();}, appInfo:function(){return PL.appInfo();},
  gtoken:((C&&C.PluginHeaders)||[]).some(function(x){return x.name==='Planner'&&(x.methods||[]).some(function(m){return m.name==='gtoken'})})?function(ask){return PL.gtoken({ask:!!ask});}:null, // Google sign-in for the phone and tablet
  gclear:function(t){return PL.gclear({token:t}).catch(function(){});},
  hush:function(){ if(this.on&&!document.hidden) LN.removeAllDeliveredNotifications().catch(function(){}); },
  capEnd:function(c){ if(!c&&document.hidden) return; cap=c; if(HAS){ var go=c&&!c.paused&&c.end>Date.now();
      later(function(){return PL.alarms({which:'cap',list:JSON.stringify(go?[{key:'cap',at:c.end,title:'انتهت الكبسولة',body:c.text}]:[])});});
      later(function(){return PL.lock(go&&c.lock?{end:String(c.end),total:String(c.m*60000),text:c.text}:{end:'0'});}); return; }
    later(function(){
    return LN.cancel({notifications:[{id:CAP_END}]}).then(function(){
      if(c&&!c.paused&&perm==='granted'&&c.end>Date.now()) return LN.schedule({notifications:[note(CAP_END,'انتهت الكبسولة',c.text,c.end)]});
    }); }); },
  capRun:function(c,body){ if(perm==='granted') later(function(){ var x=note(CAP_RUN,'⏳ كبسولة: '+c.text,body); x.channelId='timer_v1'; return LN.schedule({notifications:[x]}); }); },
  capRunOff:function(){ if(this.on) later(function(){return LN.removeDeliveredNotifications({notifications:[{id:CAP_RUN,title:'',body:''}]});}); },
  save:function(name,blob){
    return new Promise(function(ok,no){var r=new FileReader(); r.onload=function(){ok(String(r.result).split(',')[1]||'')}; r.onerror=no; r.readAsDataURL(blob);}).then(function(data){
      var F=P.Filesystem, d=new Date(), stamp='-'+d.getHours()+'-'+d.getMinutes()+'-'+d.getSeconds();
      function keep(nm){return F.writeFile({path:'مخططي/'+nm,data:data,directory:'DOCUMENTS',recursive:true});}
      return keep(name).catch(function(){return keep(name.replace(/(\.\w+)$/,stamp+'$1'));}).then(function(){return true;},function(){return false;}).then(function(kept){
        return F.writeFile({path:name,data:data,directory:'CACHE'}).then(function(f){return P.Share.share({title:name,files:[f.uri]});}).catch(function(e){ if(!kept){ if(/cancel/i.test(e&&e.message||'')) e.code='declined'; throw e; } });
      });
    });
  }
};
if(!NATIVE.on) return;
window.Notification=N;
LN.createChannel({id:CH,name:'المنبهات والتذكيرات',importance:5,visibility:1,sound:'alarm.ogg',vibration:true}).catch(function(){});
LN.createChannel({id:'timer_v1',name:'الكبسولة الجارية',importance:2,visibility:1}).catch(function(){});
readPerm().catch(function(){});
PL=C.registerPlugin?C.registerPlugin('Planner'):P.Planner;
if(PL){ PL.addListener('ops',function(){pull();});
  if(HAS){ PL.addListener('focusoff',function(){ if(W&&W.capOff) W.capOff(); });
    PL.addListener('ring',function(){ if(!document.hidden&&W&&W.tick) W.tick(); });
    PL.addListener('ringoff',function(){ var o=document.querySelector('.alarmov[role="alertdialog"]'); if(o&&!o.querySelector('.mhpic')) o.remove(); }); }
  addEventListener('load',function(){ setTimeout(pull,50); setTimeout(function(){PL.booted(); update();},1500); });
  document.addEventListener('visibilitychange',function(){ if(document.hidden) push(); else {pull(); update();} }); }
document.addEventListener('visibilitychange',function(){if(!document.hidden) readPerm().then(function(){NATIVE.changed();});});
P.App.addListener('backButton',function(e){
  var pad=document.querySelector('#overlay');
  if(document.querySelector('.alarmov')) return;
  if(document.querySelector('.tpop')){document.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true})); return;}
  if(pad&&pad.firstChild){ // لوحة القلم: زر «إلغاء» فيها يسأل قبل تجاهل الرسم
    var b=[].filter.call(pad.querySelectorAll('button'),function(x){return /^(إلغاء|إغلاق|تجاهل)/.test(x.textContent.trim());})[0]; if(b) b.click(); return; }
  if(e.canGoBack) history.back(); else P.App.minimizeApp();
});
})();
