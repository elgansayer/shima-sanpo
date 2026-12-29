const root = document.querySelector('#library');
const voices = window.speechSynthesis;
const state = {personal:[],courses:[],catalog:[],index:0};
let messages, notice, active, paused, generation = 0;
function get(key,fallback='') {
  try { return localStorage.getItem('islands:'+key) ?? fallback; } catch { return fallback; }
}
function put(key,value) {
  try { localStorage.setItem('islands:'+key,value); } catch (e) { failure(e); }
}
function failure(e) {
  notice.textContent = messages.error+' · '+e.name+' '+e.message;
}
function el(parent,type,value) {
  const node = document.createElement(type);
  if (value !== undefined) node.textContent = value;
  parent.append(node);
  return node;
}
function action(parent,title,run,style='') {
  const button = el(parent,'button',title);
  button.className = style;
  button.onclick = async()=>{
    try { await run(); } catch (e) { failure(e); }
  };
  return button;
}
function select(parent,choices,value,change) {
  const node = el(parent,'select');
  for(const [key,name] of choices) el(node,'option',name).value = key;
  node.value = value;
  node.onchange = ()=>change(node.value);
  return node;
}
function field(parent,label,value='',multi=false) {
  const input = el(el(parent,'label',label),multi?'textarea':'input');
  input.value = value;
  input.dir = 'auto';
  if (multi) input.rows = 5;
  return input;
}
async function reload() {
  state.personal = await storage('personal','getAll');
  state.courses = await storage('courses','getAll');
  state.catalog = await storage('catalog','get','latest') || [];
  render();
}
function render() {
  const ui = get('ui','en');
  messages = locales[ui] || locales.en;
  document.documentElement.lang = messages.tag;
  document.documentElement.dir = ['ar','ur'].includes(ui)?'rtl':'ltr';
  root.replaceChildren();
  const header = el(root,'header');
  el(header,'h1','Renshuu Islands');
  select(header,Object.keys(locales).map(k=>[k,new Intl.DisplayNames([k],{type:'language'}).of(k)]),ui,
    key=>{put('ui',key);render()}).ariaLabel = 'Interface';
  notice = el(root,'output');
  if(state.pack) reader(); else library();
}
async function save(pack) {
  validate(pack);
  await storage('personal','put',pack,crypto.randomUUID());
  put('learn',pack.language);
  await reload();
}
function library() {
  const m = messages;
  const pair = el(root,'section');
  const tags = el(root,'datalist');
  tags.id = 'languages';
  for(const code of Object.keys(locales)) el(tags,'option',new Intl.DisplayNames([m.tag],{type:'language'}).of(code)).value = code;
  for(const key of ['learn','mean']) {
    const node = field(pair,m[key],get(key));
    node.setAttribute('list','languages');
    node.onchange = ()=> {
      put(key,node.value.trim());
      state.browsing = false;
      list();
    };
  }
  const tools = el(root,'section');
  const builder = el(root,'article');
  builder.hidden = true;
  action(tools,m.create,()=>{builder.hidden = !builder.hidden},'primary');
  const name = field(builder,m.title);
  const lines = field(builder,m.lines.replace(/[→←]/,'|'),'',true);
  action(builder,m.save,async()=>{
    const language = tag(get('learn')), meaning = tag(get('mean'));
    const items = lines.value.split('\n').filter(s=>s.trim()).map(row=>{
      const [text,...rest] = row.split('|');
      const value = rest.join('|');
      return {id:crypto.randomUUID(),kind:'sentence',text,translation:value?{[meaning]:value}:{}};
    });
    await save({format:'island-pack',version:2,language,app:RIPack.APP,islands:[{name:name.value,id:crypto.randomUUID(),items}]});
  });
  action(tools,m.load,()=>{
    const file = document.createElement('input');
    file.type = 'file';
    file.onchange = async()=>{
      try {
        const input = file.files[0];
        check(input.size<=24*1024*1024);
        await save(JSON.parse(await input.text()));
      } catch(e) { failure(e); }
    };
    file.click();
  });
  const shelf = el(root,'div');
  function list() {
    shelf.replaceChildren();
    const language = get('learn').toLowerCase();
    const show = (pack,features)=>{
      if (language && language!==pack.language.toLowerCase()) return;
      for (const island of pack.islands) action(el(shelf,'section'),island.name+' · '+pack.language,()=>{
        Object.assign(state,{pack,island:{...island,items:island.items.map(item=>studyLine(pack,item))},features,index:0,review:false,answer:false});
        state.index = Math.min(Number(get(progressKey(),0)),island.items.length-1);
        render();
      });
    };
    state.personal.forEach(pack=>show(pack,pack.capabilities||['read','walk','review']));
    for(const {course,payload} of state.courses) {
      if (language && language!==course.language) continue;
      if(course.id==='ja') action(shelf,m.japan,()=>{
        root.remove();
        document.documentElement.dir='ltr';
        openJapanese(payload);
      });
      else show(payload,course.capabilities);
      action(shelf,m.delete+' · '+course.title,async()=>{
        if(confirm(m.delete+'?')) { await storage('courses','delete',course.id); await reload(); }
      });
    }
    if (!language) return;
    action(el(shelf,'section'),m.courses,async()=>{
      tag(language);
      state.browsing = true;
      list();
      const res = await fetch(origin+'catalog.json',{credentials:'omit',redirect:'error'});
      check(res.ok);
      const data = await res.json();
      check(data.version===1 && Array.isArray(data.courses) && data.courses.every(c=>
        id(c.id) && tag(c.language) && text(c.title) && Array.isArray(c.meanings) && Array.isArray(c.capabilities)));
      await storage('catalog','put',data.courses,'latest');
      state.catalog = data.courses;
      list();
    });
    if(!state.browsing) return;
    const matches = state.catalog.filter(c=>c.language===language);
    if(!matches.length) el(shelf,'p',m.empty);
    for(const course of matches) {
      const size = (course.web||course).size.toLocaleString(m.tag)+' B';
      const card = el(shelf,'article');
      el(card,'h2',course.title);
      el(card,'p',m.mean+' · '+course.meanings.join(', '));
      action(card,m.download+' · '+size,async()=>{
        if(!confirm(m.download+' '+course.title+' · '+size+'?')) return;
        const payload = await fetchCourse(course);
        await storage('courses','put',{course,payload},course.id);
        await reload();
      });
    }
  }
  list();
}
function progressKey() { return JSON.stringify([state.pack.app.id,state.island.id]); }
function stop() {
  generation++;
  voices?.cancel();
  if(voices?.paused) voices.resume();
  active = paused = null;
  paint();
}
function localVoices(language) {
  return voices?.getVoices().filter(v=>v.localService &&
    v.lang.toLowerCase().split(/[-_]/)[0]===language.toLowerCase().split('-')[0]) || [];
}
function speak(form,offset,onEnd,onBoundary) {
  const n = ++generation;
  voices?.cancel();
  const available = localVoices(form.language);
  if(!available?.length) {
    notice.textContent = messages.voice+' · '+form.language;
    active = null;
    paint();
    return;
  }
  const u = new SpeechSynthesisUtterance(form.text.slice(offset));
  u.lang = form.language;
  u.voice = available.find(v=>v.voiceURI===get("voice:"+form.language)) || available.find(v=>v.lang===form.language) || available[0];
  u.rate = Number(get('rate',1));
  u.onboundary = event=>{ if(n===generation && event.name==='word') onBoundary(offset+event.charIndex); };
  u.onend = ()=>{ if(n===generation) onEnd(); };
  u.onerror = ()=>{ if(n===generation) { stop(); notice.textContent=messages.voice+' · '+form.language; } };
  voices.speak(u);
}
function current() { return state.island.items[state.index]; }
function visible() { return forms(state.pack,current()); }
function meaning() { return '@'+get('mean').toLowerCase(); }
function walk(key='text',offset=0) {
  active = {key,offset};
  paused = null;
  render();
  speak(visible().get(key),offset,()=>{
    if(key==='text' && visible().has(meaning())) walk(meaning());
    else if(state.index+1<state.island.items.length) { move(1); walk(); }
    else { stop(); render(); }
  },at=>{
    const place = active || paused;
    if (place) { place.offset=at; place.span=token(current(),key,at); paint(); }
  });
}
function move(delta) {
  stop();
  state.index=(state.index+delta+state.island.items.length)%state.island.items.length;
  put(progressKey(),state.index);
  state.answer=false;
  render();
}
function paint() {
  for (const node of root.querySelectorAll('.study')) {
    const key = node.dataset.key;
    const hit = active && (active.span?active.span[key]?.[0]===Number(node.dataset.start):
      key===active.key || (!key.startsWith('@')&&!active.key.startsWith('@')));
    node.style.background = hit && get('highlight')!=='off'?'#ffdf78':'';
    node.style.color = node.style.background?'#10191e':'';
  }
}
function enabled(area,key,form) {
  return get(area+(key.startsWith('@')?'mean':form.latin?'latin':'reading'))!=='off';
}
function display(parent,area,span,reveal=false) {
  const all = visible();
  const primary = get('main:'+state.pack.language,'text');
  const first = all.has(primary) && (!span || span[primary])?primary:'text';
  for(const key of new Set([first,...all.keys()])) {
    const form = all.get(key);
    if(key.startsWith('@') && key!==meaning() || span && !span[key]) continue;
    if(key!==first && !enabled(area,key,form) && !(reveal && key===meaning())) continue;
    const row = el(parent,'p');
    row.dir='auto';
    row.lang=form.language;
    row.style.fontSize=get(key===first?'size':'aid',key===first?30:21)+'px';
    if(area!=='line') {
      row.textContent=span?form.text.slice(...span[key]):form.text;
      continue;
    }
    const ranges=(current().spans||[]).map(s=>s[key]).filter(Boolean).sort((a,b)=>a[0]-b[0]);
    let pos=0;
    function part(start,end,linked) {
      if(end<=start) return;
      const value=form.text.slice(start,end);
      if(!value.trim()) { row.append(value); return; }
      const button=action(row,value,()=>inspect(key,linked?token(current(),key,start):null),'study');
      button.dataset.key=key;
      button.dataset.start=start;
    }
    for(const [start,end] of ranges) { part(pos,start,false); part(start,end,true); pos=end; }
    part(pos,form.text.length,false);
  }
  if(!all.has(meaning()) || span && !span[meaning()]) {
    const gloss = span && state.pack.version===1 && meaning()==='@en' &&
      current().tokens?.[current().spans.indexOf(span)]?.gloss;
    if(!gloss) el(parent,'small',messages.missing+' · '+get('mean'));
    else if(reveal || get(area+'mean')!=='off') el(parent,'p',gloss);
  }
}
function inspect(key,span) {
  if(active || paused?.native) {
    const place = active || paused;
    stop();
    paused = {...place,native:false};
    render();
  }
  const dialog=el(root,'dialog');
  const body=el(dialog,'div');
  const area=span?'word':'sentence';
  display(body,area,span);
  if(get(area+'mean')==='off') action(dialog,messages.show,()=>{body.replaceChildren();display(body,area,span,true)});
  const form={...visible().get(key)};
  if(span) form.text=form.text.slice(...span[key]);
  action(dialog,messages.listen+' · '+form.language,()=>speak(form,0,()=>{},()=>{}));
  action(dialog,messages.close,()=>dialog.close());
  dialog.onclose=()=>{generation++;voices?.cancel();dialog.remove()};
  dialog.showModal();
}
function reader() {
  const m=messages, all=visible();
  const bar=el(root,'section');
  action(bar,m.close,()=>{stop();state.pack=null;render()});
  action(bar,m.export,()=>{
    const link=document.createElement('a');
    link.href=URL.createObjectURL(new Blob([JSON.stringify(state.pack)],{type:'application/json'}));
    link.download='island-pack.json';link.click();
    setTimeout(()=>URL.revokeObjectURL(link.href),10000);
  });
  el(root,'h2',state.island.name+' · '+(state.index+1)+' / '+state.island.items.length);
  const card=el(root,'article');
  if(state.review&&!state.answer) {
    el(card,'p',(all.get(meaning())||all.get('text')).text).dir='auto';
    action(card,m.show,()=>{state.answer=true;render()});
  } else {
    display(card,'line');
    if(state.review) action(card,m.known,()=>{put(progressKey()+':'+current().id,'known');move(1)});
    if(state.features.includes('walk')) {
      const player=el(card,'section');
      action(player,active?m.pause:paused?m.resume:m.listen,()=>{
        if(active) {
          voices.pause();
          paused = {...active,native:true};
          active = null;
          render();
        } else if (paused?.native) {
          active = paused;
          paused = null;
          voices.resume();
          render();
        } else walk(paused?.key,paused?.offset);
      },'primary');
      select(player,[.75,1,1.25,1.5].map(v=>[v,v+'×']),get('rate',1),value=>{
        put('rate',value);
        if(active) walk(active.key,active.offset);
        else if(paused?.native) {
          const place=paused;
          stop();
          paused={...place,native:false};
          render();
        }
      }).ariaLabel=m.listen;
      const playing = active || paused;
      if (playing) {
        const key = playing.key;
        const spans = (current().spans||[]).map(t=>t[key]).filter(Boolean).sort((a,b)=>a[0]-b[0]);
        if(spans.length) select(player,spans.map(([start,end])=>[start,all.get(key).text.slice(start,end)]),
          playing.offset,offset=>walk(key,Number(offset))).ariaLabel=m.word;
      }
    }
  }
  const nav=el(root,'section');
  action(nav,'←',()=>move(-1));
  action(nav,m.next,()=>move(1));
  if(state.features.includes('review')) action(nav,state.review?m.close:m.review,()=>{
    stop();state.review=!state.review;state.answer=false;render();
  });
  const options=el(root,'details');
  el(options,'summary',m.display);
  const available=[...all].filter(([k])=>!k.startsWith('@'));
  const main='main:'+state.pack.language;
  select(options,available.map(([k,v])=>[k,k==='text'?m.original:v.system]),get(main,'text'),key=>{
    put(main,key);render();
  }).ariaLabel=m.original;
  for(const key of ['size','aid']) {
    const range=field(options,key==='size'?m.original:m.reading,get(key,key==='size'?30:21));
    range.type='range';range.min=14;range.max=48;
    range.onchange=()=>{put(key,range.value);render()};
  }
  function toggle(parent,key,label) {
    const input=field(parent,label);
    input.type='checkbox';input.checked=get(key)!=='off';
    input.onchange=()=>{put(key,input.checked?'on':'off');render();root.querySelector('details').open=true};
  }
  toggle(options,'highlight',m.highlight);
  for(const lang of new Set([state.pack.language,get('mean')].filter(Boolean))) {
    const choices=localVoices(lang);
    if(!choices.length) el(options,'p',m.voice+' · '+lang);
    else select(options,choices.map(v=>[v.voiceURI,v.name+' · '+v.lang]),get('voice:'+lang,choices[0].voiceURI),
      value=>put('voice:'+lang,value)).ariaLabel=m.listen+' · '+lang;
  }
  for(const area of ['line','word','sentence']) {
    const group=el(options,'section');el(group,'strong',m[area]);
    if(available.some(([k,f])=>k!==get(main,'text')&&!f.latin))toggle(group,area+'reading',m.reading);
    if(available.some(([k,f])=>k!==get(main,'text')&&f.latin))toggle(group,area+'latin',m.latin);
    if(all.has(meaning()))toggle(group,area+'mean',m.mean+' · '+get('mean'));
  }
  paint();
}
render();
reload().catch(failure);
if('serviceWorker' in navigator && location.protocol!=='file:') navigator.serviceWorker.register('./worker.js').catch(failure);
