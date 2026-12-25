/* ---------- android widget (added by android-app/prepare.mjs, only in the app) ---------- */
var wPics={};
function wPic(key,src){ // a small picture for the widget, made once
  if(!key||!src||wPics[key]!==undefined) return Promise.resolve();
  return new Promise(function(ok){ var im=new Image(); im.onload=function(){ try{
      var Z=72, w=im.width||Z, hh=im.height||Z, k=Z/Math.max(w,hh), c=document.createElement('canvas'); c.width=Z; c.height=Z; var x=c.getContext('2d'); x.imageSmoothingQuality='high';
      x.drawImage(im,(Z-w*k)/2,(Z-hh*k)/2,w*k,hh*k); wPics[key]=c.toDataURL('image/png').split(',')[1]||''; }catch(e){wPics[key]='';} ok(); };
    im.onerror=function(){wPics[key]=''; ok();}; im.src=src; });
}
function wSnap(){
  refreshHabits(); var days={}, jobs=[], used={};
  function face(it,o,extra){ // the row's picture: its own, else its icon, else the goal's or the habit's
    var key='', src='';
    if(o&&picOf(o)){key=o.pic||'';src=picOf(o);} else if(o&&o.emo&&String(o.emo).indexOf('svg:')===0){key=o.emo;src=svgSrc(o.emo.slice(4));} else if(o&&o.emo){it.e=String(o.emo);return it;} else if(extra&&extra.src){key=extra.key;src=extra.src;}
    if(key&&src){it.c=key; used[key]=1; jobs.push(wPic(key,src));} return it;
  }
  for(var i=0;i<14;i++){ (function(d){ var day=dkey(d);
    days[day]={l:WDAYS[d.getDay()]+' '+n(d.getDate())+' '+MONTHS[d.getMonth()],p:PERIODS.map(function(p){ var pk=p[0], L=[];
      todoList(day,pk).forEach(function(t){ if(hasTxt(t)) L.push(face({i:'t:'+t.id,x:remLabel(t),s:t.rm?'⏰ '+fmtTime(t.rm):'',d:taskDone(t,day)?1:0},t)); });
      daySteps(day,pk).forEach(function(o){ L.push(face({i:'s:'+o.st.id,x:remLabel(o.st),s:'🎯 '+o.g.title+(o.st.tm?' · '+fmtTime(o.st.tm):''),d:stepDoneOn(o.st,day)?1:0},o.st,{key:o.g.pic||'goal:'+o.g.img,src:goalSrc(o.g)})); });
      dayHabits(day,pk).forEach(function(hb){ L.push(face({i:'h:'+hb.id,x:hb.name,s:'عادة'+(hb.rm?' · ⏰ '+fmtTime(hb.rm):''),d:habitDoneOn(hb,day)?1:0},null,{key:hb.pic||'habit:'+hb.id,src:habitImg(hb)})); });
      dayPubs(day,pk).forEach(function(o){ L.push(face({i:'p:'+o.se.id,x:(o.se.name||'نشر')+(o.x.title?' · '+o.x.title:''),s:'نشر'+(o.x.time?' · '+fmtTime(o.x.time):''),d:o.x.done?1:0},{emo:o.se.emo||'📺'})); });
      var ord=ordersMap()[day+'|'+pk]||[]; if(ord.length) L=L.map(function(x,k){var q=ord.indexOf(x.i); return {x:x,q:q<0?1e6+k:q}}).sort(function(a,b){return a.q-b.q}).map(function(o){return o.x});
      var w=L.filter(function(x){return x.i==='h:wake'})[0]; if(w) L=[w].concat(L.filter(function(x){return x!==w}));
      return {k:pk,n:p[1],i:L}; })}; })(addDays(today(),i)); }
  return Promise.all(jobs).then(function(){ var ic={}; Object.keys(used).forEach(function(k){if(wPics[k]) ic[k]=wPics[k]}); return {snap:JSON.stringify({v:1,days:days}),icons:JSON.stringify(ic)}; });
}
function wOne(op){ // same path as the tick inside the planner, so habits, goals, publishing and rewards stay in step
  var day=op.day, dq=parseKey(day); if(!dq) return false;
  if(op.t==='add'){ var id=op.id, have=PERIODS.some(function(p){return todoList(day,p[0]).some(function(t){return t.id===id})}); if(have||!validPk(op.pk)) return false;
    var nt={id:id,text:op.x,ink:'',done:false}, ae=autoEmo(op.x); if(ae) nt.emo=ae; todoList(day,op.pk,true).push(nt); touch('todo'); return true; }
  var k=op.i.slice(0,1), id2=op.i.slice(2), v=!!op.v, hit=false;
  if(k==='h'){ var hb=HABITS.filter(function(x){return x.id===id2})[0]; if(hb&&habitDoneOn(hb,day)!==v){toggleHabit(id2,dq.getFullYear(),dq.getMonth(),dq.getDate()); hit=true; if(v) rpEarned(hb);} }
  else if(k==='s') S.goals.some(function(g){ return (g.steps||[]).some(function(st){ if(st.id!==id2) return false; if(stepDoneOn(st,day)!==v){toggleStepOn(g,st,day); hit=true;} return true; }); });
  else if(k==='p'){ if(pcDay(day.slice(0,7),day).some(function(o){return o.se.id===id2&&!!o.x.done!==v})){pcItem(day.slice(0,7),day,id2).done=v; touch('pubcal'); hit=true;} }
  else PERIODS.some(function(p){ return todoList(day,p[0]).some(function(t){ if(t.id!==id2) return false; if(taskDone(t,day)!==v){ if(t.link&&t.link.t==='habit') toggleHabit(t.link.id,dq.getFullYear(),dq.getMonth(),dq.getDate()); else {t.done=v; touch('todo');} hit=true; if(v) rpEarned(t); } return true; }); });
  return hit;
}
function wApply(ops,go2){
  refreshHabits(); var ch=ops.map(wOne).some(Boolean);
  if(go2==='todo'&&!isEditing()){ ui.todoDay=dkey(today()); if(ui.cur!=='todo') go('todo'); else {rerender(); window.scrollTo(0,0);} } else if(ch&&!isEditing()) rerender();
  if(ops.length) saveLocal(); // at once, not after the usual pause
}
if(NATIVE.on){
  NATIVE.widget({snap:wSnap,apply:wApply,ready:function(){return store.mode==='local'},editing:isEditing,toast:toast});
  var wHome=VIEWS.home; VIEWS.home=function(root,meta){ wHome(root,meta);
    root.insertBefore(h('section',{class:'card'},h('h3',{class:'block-t'},'ودجت المهام'),h('p',{class:'sub'},'مهام اليوم على شاشة جوالك. تشطبينها وتضيفين عليها بدون فتح التطبيق.'),
      h('div',{class:'row',style:'margin-top:10px'},btn('إضافة الودجت للشاشة',{icon:'plus',cls:'primary',on:function(){NATIVE.pin().then(function(ok){if(!ok) toast('اضغطي مطولًا على شاشة الجوال، ثم «الأدوات»، ثم «مخططي»')})}}))),root.lastElementChild); };
}
