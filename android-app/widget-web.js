/* ---------- android widget (added by android-app/prepare.mjs, only in the app) ---------- */
var wPics={};
function wPic(key,src,big){ // a small picture for the widget, made once
  if(!key||!src||wPics[key]!==undefined) return Promise.resolve();
  return new Promise(function(ok){ var im=new Image(); im.onload=function(){ try{
      var Z=big?190:72, w=im.width||Z, hh=im.height||Z, k=Z/Math.max(w,hh), c=document.createElement('canvas'); c.width=Z; c.height=Z; var x=c.getContext('2d'); x.imageSmoothingQuality='high';
      x.drawImage(im,(Z-w*k)/2,(Z-hh*k)/2,w*k,hh*k); wPics[key]=(big?c.toDataURL('image/webp',.86):c.toDataURL('image/png')).split(',')[1]||''; }catch(e){wPics[key]='';} ok(); };
    im.onerror=function(){wPics[key]=''; ok();}; im.src=src; });
}
function wInk(it,o){ // a handwritten idea goes to the widget as a picture on white paper
  var b=o.ink&&BLOBS[o.ink]; if(!b||!b.strokes||!b.strokes.length) return '';
  var key='ink:'+o.id+':'+b.strokes.length+':'+JSON.stringify(b.strokes[b.strokes.length-1]).length; it.k=key;
  if(wPics[key]===undefined) try{ var q=inkBox(b.strokes), k=Math.min(1.5,460/q.w,300/q.h), c=document.createElement('canvas'), x=c.getContext('2d');
    c.width=Math.ceil(q.w*k)+24; c.height=Math.ceil(q.h*k)+24; x.fillStyle='#fff'; x.fillRect(0,0,c.width,c.height); drawStrokes(x,b.strokes,q.x-12/k,q.y-12/k,k,{a:'#1d2822',b:'#2f6b4f',c:'#b52468',d:'#2f5fa3'}); wPics[key]=c.toDataURL('image/png').split(',')[1]||''; }catch(e){wPics[key]='';}
  return key;
}
/* the month as a picture, like the calendar page: days, dots and short names */
var wCalKey='';
function wCal(){
  var t=today(), y=t.getFullYear(), m=t.getMonth(), mk=y+'-'+pad2(m+1), cnt=new Date(y,m+1,0).getDate(), off=new Date(y,m,1).getDay(), R=Math.ceil((off+cnt)/7), C={green:'#2f6b4f',terracotta:'#a8472f',magenta:'#b52468',violet:'#6a4fa3',teal:'#1b6f7a',gold:'#8a6212',orange:'#b4541a',blue:'#2f5fa3',rose:'#a8426c',olive:'#66761f'};
  var D=[], any=false; for(var d=1;d<=cnt;d++){ var l=pcDay(mk,mk+'-'+pad2(d)).map(function(o){return [o.se.hue||'rose',(o.x.title||'').trim()||(pcIsPub(o.se)?'':pcName(o.se)),o.x.done?1:0]}); if(l.length) any=true; D.push(l); }
  if(!any) return '';
  var key='cal:'+idHash(JSON.stringify([dkey(t),D])); if(wPics[key]!==undefined) return key; if(wCalKey) delete wPics[wCalKey]; wCalKey=key;
  try{ var W=700, cw=(W-16)/7, ch=92, H=92+R*ch+8, c=document.createElement('canvas'), x=c.getContext('2d'), ff='"IBM Plex Sans Arabic",sans-serif'; c.width=W; c.height=H; x.fillStyle='#fffdf8'; x.beginPath(); x.roundRect(0,0,W,H,26); x.fill(); x.direction='rtl'; x.textAlign='center';
    x.fillStyle='#a8426c'; x.font='700 28px '+ff; x.fillText(MONTHS[m]+' '+ar(y),W/2,38); x.fillStyle='#566559'; x.font='600 20px '+ff; ['ح','ن','ث','ر','خ','ج','س'].forEach(function(q,i){x.fillText(q,W-8-cw*(i+.5),74)});
    D.forEach(function(l,i){ var q=off+i, X=W-8-cw*(q%7+1), Y=88+Math.floor(q/7)*ch, now=i+1===t.getDate(); x.fillStyle='#fff'; x.strokeStyle=now?'#d99a1c':'#d6ded6'; x.lineWidth=now?4:1.5; x.beginPath(); x.roundRect(X+3,Y+3,cw-6,ch-6,12); x.fill(); x.stroke();
      x.fillStyle='#1d2822'; x.font='600 20px '+ff; x.fillText(ar(i+1),X+cw/2,Y+26); var n0=Math.min(4,l.length);
      for(var j=0;j<n0;j++){ x.globalAlpha=l[j][2]?.45:1; x.fillStyle=C[l[j][0]]||C.rose; x.beginPath(); x.arc(X+cw/2+(n0-1)*10-j*20,Y+42,8,0,7); x.fill(); }
      var nm=l.filter(function(o){return o[1]})[0]; if(nm){ x.globalAlpha=nm[2]?.5:1; x.fillStyle=C[nm[0]]||C.rose; x.font='600 15px '+ff; var s=nm[1], two=[]; s.split(/\s+/).forEach(function(wd){ var last=two.length-1, tr=last>=0?two[last]+' '+wd:wd; if(last>=0&&x.measureText(tr).width<=cw-12) two[last]=tr; else two.push(wd); });
        two.slice(0,2).forEach(function(s1,k){ if(k===1&&two.length>2) s1+='…'; while(s1.length>2&&x.measureText(s1).width>cw-10) s1=s1.replace(/…?$/,'').slice(0,-1)+'…'; x.fillText(s1,X+cw/2,Y+65+k*17); }); } x.globalAlpha=1; });
    wPics[key]=c.toDataURL('image/webp',.9).split(',')[1]||''; }catch(e){wPics[key]='';}
  return key;
}
function idHash(s){var h0=5381; for(var i=0;i<s.length;i++) h0=((h0<<5)+h0+s.charCodeAt(i))|0; return (h0>>>0).toString(36)}
function wPlain(o){return (o&&o.text||'').trim()}
/* What each section shows on the Home screen. n name, a/u the plus, z when empty, tick a tap finishes the row, keep finished rows stay, k the start of a new row's id. */
function wSecs(face,used,pic){
  var t=today(), td=dkey(t), out={}, GR=NATIVE.strong?{ideas:1,board:1,learn:1,shop:1,obstacles:1,rewards:1,wins:1,thoughts:1}:{}, big=false;
  function row(i,x,s,hue,o,extra,ink){ var it={i:i,x:x,s:s||'',h:hue}; if(o||extra) face(it,o,extra,big); if(ink){var k=wInk(it,ink); if(k) used[k]=1;} return it; }
  function hueOf(i){return HUE_CYCLE[i%HUE_CYCLE.length]}
  function sec(id,o){ var SB=SEC_BY[id]; o.n=SB.label; o.h=SB.hue; if(GR[id]) o.g=1; if(NATIVE.strong){ var ss=secPic(id)||(SB.img?imgSrc(SB.img):''); if(ss) o.c=pic('sec:'+id+':'+((S.imgs[id]||{}).pic||''),ss); } o.r=o.r.filter(function(x){return x.x||x.k||x.c}).slice(0,60); out[id]=o; }
  big=NATIVE.strong;
  function stars(v){v=+v||0; return v?'★★★★★'.slice(0,v)+'☆☆☆☆☆'.slice(0,5-v):'';}
  sec('ideas',{a:'فكرة جديدة',u:'اكتبي فكرتك…',z:'ما في أفكار بعد. اضغطي ＋ واكتبي أول فكرة.',k:'o:',r:S.ideas.map(function(o,i){return row('o:'+o.id,wPlain(o),'',hueOf(i),null,null,o)})});
  sec('habits',{tick:1,keep:1,z:'ما في عادات اليوم',r:HABITS.filter(habitActiveToday).map(function(hb){var it=row('h:'+hb.id,hb.name,hb.goal,hb.hue,null,{key:hb.pic||'habit:'+hb.id,src:habitImg(hb)}); it.d=habitDoneOn(hb,td)?1:0; return it;})});
  var live=S.goals.filter(function(g){return !g.done});
  sec('board',{z:'ما في أهداف بعد',r:live.map(function(g){var q=goalProg(g); return Object.assign(row('g:'+g.id,g.title,n(q.pct)+'٪'+(q.t?' · '+n(q.d)+' من '+n(q.t)+' خطوات':''),g.hue,null,{key:g.pic||'goal:'+g.img,src:goalSrc(g)}),{p:q.pct})})});
  var steps=[]; live.forEach(function(g){ realSteps(g).filter(function(st){return st.kind!=='pub'&&(st.t||st.ink)&&(st.rep?stepOnDay(st,td)&&!stepDoneOn(st,td):!st.done)}).sort(function(a,b){return (a.d||'9')<(b.d||'9')?-1:1}).slice(0,6).forEach(function(st){
    var d=!st.rep&&parseKey(st.d); steps.push(row('s:'+st.id,remLabel(st),'🎯 '+g.title+(d?' · '+fmtDate(d):''),g.hue,st)); }); });
  sec('plan',{tick:1,z:'ما في خطوات باقية',r:steps});
  var P=S.promise[dkey(weekStart(t))]||{};
  sec('promise',{one:1,z:'ما كتبتِ وعد هذا الأسبوع. اضغطي هنا لكتابته.',r:wPlain(P)||P.ink?[row('w:',wPlain(P),'مع حبي ♡'+(P.kept==='yes'?' · وفيت ✓':''),'violet',null,null,{id:'promise',ink:P.ink})]:[]});
  sec('shop',{tick:1,a:'شيء أريد شراءه',u:'ما الذي تريدين شراءه؟',z:'قائمة المشتريات فارغة',k:'b:',r:S.shop.filter(function(o){return !o.bought}).map(function(o,i){return row('b:'+o.id,wPlain(o),o.price?'السعر: '+ar(o.price):'',hueOf(i),o,null,o)})});
  sec('learn',{tick:1,a:'شيء أريد تعلّمه',u:'ما الذي تريدين تعلّمه؟',z:'ما في أشياء باقية للتعلّم',k:'l:',r:S.learn.filter(function(o){return !o.done}).map(function(o,i){var g=goalById(o.goal), lk=lkOf(o), lp=lkProg(o), it=row('l:'+o.id,wPlain(o),lk[1]+' '+lk[3]+(lp>=0?' · '+n(lp)+'٪':'')+(g?' · 🎯 '+g.title:''),hueOf(i+1),o,null,o); if(lp>=0) it.p=lp; return it;})});
  sec('obstacles',{a:'عقاب جديد',u:'اكتبي العقاب…',z:'ما في عقابات',k:'o:',r:S.obstacles.filter(function(o){return !o.solved}).map(function(o,i){return row('o:'+o.id,wPlain(o),(o.why||'').trim(),hueOf(i+8),o,null,o)})});
  sec('rewards',{a:'مكافأة جديدة',u:'اكتبي المكافأة…',z:'ما في مكافآت باقية',k:'o:',r:S.rewards.filter(function(o){return !o.got}).map(function(o,i){return row('o:'+o.id,wPlain(o),(o.when||'').trim(),hueOf(i+2),o,null,o)})});
  sec('wins',{a:'إنجاز جديد',u:'ما الذي أنجزتِه؟',z:'سجّلي أول إنجاز من ＋',k:'o:',r:S.wins.slice().sort(function(a,b){return (a.at||'')<(b.at||'')?1:-1}).slice(0,15).map(function(o,i){var d=parseKey(o.at); return row('o:'+o.id,wPlain(o),d?fmtDate(d):'',hueOf(i+3),o,null,o)})});
  sec('thoughts',{z:'الحقائق التي تكتبينها تظهر هنا',r:(Array.isArray(S.liesTruths)?S.liesTruths:[]).filter(function(o){return (o.truth||'').trim()}).map(function(o,i){return row('o:'+o.id,o.truth.trim(),(o.lie||'').trim()?'بدل: '+o.lie.trim():'',hueOf(i))})});
  var ev=[], wk=Object.keys(S.review).sort().reverse().filter(function(k){return +S.review[k].rating})[0], mo=Object.keys(S.monthly).sort().reverse(), mr=mo.filter(function(k){return +S.monthly[k].rating})[0], nx=mo.filter(function(k){return (S.monthly[k].next||'').trim()})[0];
  if(nx) ev.push(row('e:next',S.monthly[nx].next.trim(),'تركيزي بعد تقييم '+MONTHS[+nx.slice(5)-1],'teal'));
  if(wk) ev.push(row('e:week',stars(S.review[wk].rating),'آخر تقييم أسبوع: '+fmtRange(parseKey(wk)),'magenta'));
  if(mr) ev.push(row('e:month',stars(S.monthly[mr].rating),'تقييم '+MONTHS[+mr.slice(5)-1],'teal'));
  lifeData().areas.forEach(function(a){var v=areaProg(a); if(v!=null) ev.push(row('e:'+a.id,a.name,n(v)+'٪ هذا الشهر',a.hue||'gold',{emo:a.emo}));});
  sec('eval',{one:1,z:'ما في تقييم بعد',r:ev});
  var pub=[], ck=NATIVE.strong&&S.pubcal?wCal():''; if(ck){used[ck]=1; pub.push({i:'cal',x:'',k:ck,cal:1,d:1});}
  if(S.pubcal) pcKeep(dkey(addDays(t,14))); if(S.pubcal&&S.pubcal.months) for(var i=0;i<14;i++) (function(d){ var day=dkey(d); if(!S.pubcal.months[day.slice(0,7)]) return; pcDay(day.slice(0,7),day).forEach(function(o){ if(o.x.done&&i) return;
    var it=row('p:'+o.se.id,pcName(o.se)+(o.x.title?' · '+o.x.title:''),(i===0?'اليوم':i===1?'بكرة':WDAYS[d.getDay()]+' '+fmtDate(d))+(pcTm(o)?' · '+fmtTime(pcTm(o)):'')+(pcNoT(o.se,o.x)?' · بدون عنوان':''),o.se.hue||'rose',{emo:o.se.emo||'📺'}); it.day=day; it.d=o.x.done?1:0; pub.push(it); }); })(addDays(t,i));
  sec('pubcal',{tick:1,z:'ما في شيء في التقويم خلال الأسبوعين الجايين',r:pub});
  return out;
}
var W_NEW={ideas:function(){return {ink:'',ico:'idea'}},shop:function(){return {ink:'',price:'',bought:false}},learn:function(){return {kind:'skill',ink:'',done:false,d:'',tm:'',goal:''}},obstacles:function(){return {ink:'',why:'',whyInk:'',pic:'',fix:'',fixInk:'',goal:'',solved:false,d:'',tm:''}},rewards:function(){return {ink:'',when:'',got:false,pic:''}},wins:function(){return newWinDraft('goal')}};
function wSnap(){
  refreshHabits(); var days={}, jobs=[], used={}, bigs=0;
  function pic(key,src){ key+='@L'; used[key]=1; jobs.push(wPic(key,src,true)); return key; }
  function face(it,o,extra,big){ // the row's picture: its own, else its icon, else the goal's or the habit's
    var key='', src='';
    if(o&&picOf(o)){key=o.pic||'';src=picOf(o);} else if(o&&o.emo&&String(o.emo).indexOf('my:')===0){src=mySrc(o.emo);if(src)key=o.emo+':'+src.length;} else if(o&&o.emo&&String(o.emo).indexOf('svg:')===0){key=o.emo;src=svgSrc(o.emo.slice(4));} else if(o&&o.emo){it.e=String(o.emo);return it;} else if(extra&&extra.src){key=extra.key;src=extra.src;}
    if(key&&src&&big&&bigs++<160){it.c=pic(key,src); return it;}
    if(key&&src){it.c=key; used[key]=1; jobs.push(wPic(key,src));} return it;
  }
  for(var i=0;i<14;i++){ (function(d){ var day=dkey(d);
    days[day]={l:WDAYS[d.getDay()]+' '+n(d.getDate())+' '+MONTHS[d.getMonth()],p:PERIODS.map(function(p){ var pk=p[0], L=[];
      todoList(day,pk).forEach(function(t){ if(hasTxt(t)) L.push(face({i:'t:'+t.id,x:remLabel(t),s:t.rm?'⏰ '+fmtTime(t.rm):'',d:taskDone(t,day)?1:0},t)); });
      daySteps(day,pk).forEach(function(o){ L.push(face({i:'s:'+o.st.id,x:remLabel(o.st),s:'🎯 '+o.g.title+(o.st.tm?' · '+fmtTime(o.st.tm):''),d:stepDoneOn(o.st,day)?1:0},o.st,{key:o.g.pic||'goal:'+o.g.img,src:goalSrc(o.g)})); });
      dayHabits(day,pk).forEach(function(hb){ L.push(face({i:'h:'+hb.id,x:hb.name,s:'عادة'+(hb.rm?' · ⏰ '+fmtTime(hb.rm):''),d:habitDoneOn(hb,day)?1:0},null,{key:hb.pic||'habit:'+hb.id,src:habitImg(hb)})); });
      dayPubs(day,pk).forEach(function(o){ L.push(face({i:'p:'+o.se.id,x:pcName(o.se)+(o.x.title?' · '+o.x.title:''),s:(pcIsPub(o.se)?'نشر':'تقويم '+pcCalOf(o.se).name)+(pcTm(o)?' · '+fmtTime(pcTm(o)):''),d:o.x.done?1:0},{emo:o.se.emo||'📺'})); });
      var ord=ordersMap()[day+'|'+pk]||[]; if(ord.length) L=L.map(function(x,k){var q=ord.indexOf(x.i); return {x:x,q:q<0?1e6+k:q}}).sort(function(a,b){return a.q-b.q}).map(function(o){return o.x});
      var w=L.filter(function(x){return x.i==='h:wake'})[0]; if(w) L=[w].concat(L.filter(function(x){return x!==w}));
      return {k:pk,n:p[1],i:L}; })}; })(addDays(today(),i)); }
  var secs=wSecs(face,used,pic), top={m:((((S.imgs||{}).__motto||{}).text||'').trim())||'كل يوم ممكن تكون بداية جديدة'}; if(NATIVE.strong&&imgSrc('can')) top.c=pic('hero',imgSrc('can'));
  return Promise.all(jobs).then(function(){ var ic={}; Object.keys(used).forEach(function(k){if(wPics[k]) ic[k]=wPics[k]}); return {snap:JSON.stringify({v:1,top:top,days:days,secs:secs}),icons:JSON.stringify(ic)}; });
}
function wOne(op){ // same path as the tick inside the planner, so habits, goals, publishing and rewards stay in step
  if(op.t==='new'){ var mk=W_NEW[op.sec]; if(!mk||S[op.sec].some(function(o){return o.id===op.id})) return false; var nw=mk(); nw.id=op.id; nw.text=op.x; nw.at=op.day; if(op.sec==='shop'){var se=autoEmo(op.x); if(se) nw.emo=se;} S[op.sec].unshift(nw); touch(op.sec); return true; }
  var day=op.day, dq=parseKey(day); if(!dq) return false;
  if(op.t==='add'){ var id=op.id, have=PERIODS.some(function(p){return todoList(day,p[0]).some(function(t){return t.id===id})}); if(have||!validPk(op.pk)) return false;
    var nt={id:id,text:op.x,ink:'',done:false}, ae=autoEmo(op.x); if(ae) nt.emo=ae; todoList(day,op.pk,true).push(nt); touch('todo'); return true; }
  var k=op.i.slice(0,1), id2=op.i.slice(2), v=!!op.v, hit=false;
  if(k==='b'||k==='l'){ var ls=k==='b'?'shop':'learn', f=k==='b'?'bought':'done'; S[ls].forEach(function(o){ if(o.id===id2&&!!o[f]!==v){o[f]=v; touch(ls); if(k==='l') learnSyncSteps(o); hit=true;} }); }
  else if(k==='h'){ var hb=HABITS.filter(function(x){return x.id===id2})[0]; if(hb&&habitDoneOn(hb,day)!==v){toggleHabit(id2,dq.getFullYear(),dq.getMonth(),dq.getDate()); hit=true; if(v) rpEarned(hb);} }
  else if(k==='s') S.goals.some(function(g){ return (g.steps||[]).some(function(st){ if(st.id!==id2) return false; if(stepDoneOn(st,day)!==v){toggleStepOn(g,st,day); hit=true;} return true; }); });
  else if(k==='p'){ if(pcDay(day.slice(0,7),day).some(function(o){return o.se.id===id2&&!!o.x.done!==v})){pcItem(day.slice(0,7),day,id2).done=v; touch('pubcal'); hit=true;} }
  else PERIODS.some(function(p){ return todoList(day,p[0]).some(function(t){ if(t.id!==id2) return false; if(taskDone(t,day)!==v){ if(t.link&&t.link.t==='habit') toggleHabit(t.link.id,dq.getFullYear(),dq.getMonth(),dq.getDate()); else {t.done=v; touch('todo');} hit=true; if(v) rpEarned(t); } return true; }); });
  return hit;
}
function wApply(ops,go2){
  refreshHabits(); var ch=ops.map(wOne).some(Boolean);
  var to=/^sec:(\w+)(?::(\w):?([\w-]*))?$/.exec(go2||'');
  if(to&&SEC_BY[to[1]]&&!isEditing()){ var sc=to[1], one=to[3]||''; if(to[2]==='g'&&goalById(one)){ui.goal=one; sc='plan'; one='';} if(sc==='promise') ui.week=weekStart(today());
    if(ui.cur!==sc) go(sc); else rerender();
    var el=one&&document.querySelector('#view [data-id="'+one+'"]');
    if(el) setTimeout(function(){el.scrollIntoView({block:'center'}); el.style.outline='3px solid var(--c)'; el.style.outlineOffset='3px'; setTimeout(function(){el.style.outline='';},1800);},60); }
  else if(go2==='todo'&&!isEditing()){ ui.todoDay=dkey(today()); if(ui.cur!=='todo') go('todo'); else {rerender(); window.scrollTo(0,0);} } else if(ch&&!isEditing()) rerender();
  if(ops.length) saveLocal(); // at once, not after the usual pause
}
if(NATIVE.on){
  NATIVE.widget({snap:wSnap,apply:wApply,ready:function(){return store.mode==='local'},editing:isEditing,toast:toast,tick:remTick,capOff:capQuitCheck});
  document.head.append(h('style',{},'.sec-head{position:relative}.sec-head .sec-txt{padding-inline:76px;text-align:center}.wpin{border:1px solid var(--line,#d6ded6);background:none;color:var(--muted);font:inherit;font-size:12px;line-height:1;border-radius:14px;padding:7px 9px;cursor:pointer}.sec-head .wpin{position:absolute;inset-inline-end:0;top:50%;transform:translateY(-50%)}'));
  var wPin=function(kind){NATIVE.push(); NATIVE.pin(kind).then(function(ok){if(!ok) toast('اضغطي مطولًا على شاشة الجوال، ثم «الأدوات»، ثم «مخططي»')})};
  SECS.forEach(function(sc){ if(sc.id==='home') return; var was=VIEWS[sc.id]; // each section carries its own button
    VIEWS[sc.id]=function(root,meta){ was(root,meta); if(meta&&meta.embed||(sc.id!=='todo'&&NATIVE.api<2)) return;
      var b=h('button',{type:'button',class:'wpin','aria-label':'إضافة هذا القسم لشاشة الجوال',title:'إضافة هذا القسم لشاشة الجوال',onclick:function(){wPin(sc.id)}},'＋ للشاشة'), hd=root.querySelector('.sec-head');
      if(hd&&sc.id!=='todo') hd.append(b); else root.append(h('div',{style:'text-align:center'},b)); }; });
}
