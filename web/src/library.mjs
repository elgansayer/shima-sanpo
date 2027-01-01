export const origin = 'https://elgansayer.github.io/shima-courses/';
function check(ok) {
  if (!ok) throw Error('Invalid course or island pack');
}
export function tag(language) {
  check(typeof language === 'string' && Intl.getCanonicalLocales(language).length === 1);
  return language.toLowerCase();
}
const text = value => typeof value === 'string' && value.trim();
const id = value => typeof value === 'string' && /^[a-zA-Z0-9_-]{1,128}$/.test(value);

export function forms(pack, item) {
  const result = new Map([['text', {text:item.text ?? item.kana.replaceAll(' ',''), language:pack.language, system:'Original'}]]);
  if (pack.version === 1) {
    result.set('kana', {text:item.kana, language:pack.language, tag:'ja-Kana', system:'Kana'});
    if (item.romaji) result.set('romaji', {text:item.romaji, language:pack.language, tag:'ja-Latn', system:'Rōmaji', latin:true});
  }
  for (const [key, form] of Object.entries(item.forms || {})) {
    check(id(key) && key !== 'text' && text(form.system) && text(form.text));
    tag(form.tag);
    result.set(key, {...form, language:pack.language});
  }
  for (const [language, value] of Object.entries(item.translation || {})) {
    check(text(value));
    result.set('@'+tag(language), {text:value, language, system:language});
  }
  for (const [key,track] of Object.entries(item.audio || {})) {
    check(result.has(key));
    result.get(key).audio=track;
  }
  return result;
}

export function validate(pack) {
  check(pack?.format === 'island-pack');
  if(![1,2].includes(pack.version))throw new Error('This Island Pack version is not supported.');
  check(id(pack.app?.id));
  tag(pack.language);
  if (pack.version === 1) window.RIPack.check(pack);
  function entries(list, max) {
    check(Array.isArray(list) && list.length && list.length <= max &&
      list.every(x=>id(x.id)) && new Set(list.map(x=>x.id)).size === list.length);
    return list;
  }
  for (const island of entries(pack.islands,300)) {
    check(text(island.name));
    for (const item of entries(island.items,5000)) {
      check(pack.version === 1 || text(item.text));
      if(item.origin) check(id(item.origin.app) && id(item.origin.id));
      const all = forms(pack,item);
      const grouped = new Map();
      for (const span of item.spans || []) {
        for (const [key, range] of Object.entries(span)) {
          const [start,end] = range;
          const value = all.get(key).text;
          check(Number.isInteger(start) && Number.isInteger(end) && start >= 0 && start < end &&
            end <= value.length && !/[\uDC00-\uDFFF]/.test(value[start]+value[end]));
          if (!grouped.has(key)) grouped.set(key,[]);
          grouped.get(key).push(range);
        }
      }
      for (const [key,track] of Object.entries(item.audio || {})) {
        const starts = new Set((grouped.get(key)||[]).map(range=>range[0]));
        function clip(data) {
          check(typeof data==='string' && data.length<=2000000 && data.length%4===0 && /^[a-zA-Z0-9+/]+=*$/u.test(data) && !data.endsWith('==='));
        }
        clip(track.data);
        for(const [at,data] of Object.entries(track.words||{})) {
          check(starts.has(Number(at)));
          clip(data);
        }
        const marks=track.marks||[];
        check(Array.isArray(marks) && marks.every((pair,i)=>{
          const [ms,at]=pair;
          return pair.length===2 && Number.isInteger(ms) && ms>=0 && ms<=2147483647 && starts.has(at) &&
            (!i || ms>marks[i-1][0] && at>marks[i-1][1]);
        }));
      }
      for (const ranges of grouped.values()) {
        ranges.sort((a,b)=>a[0]-b[0]);
        check(ranges.every(([start],i)=>!i || start >= ranges[i-1][1]));
      }
    }
  }
  return pack;
}
export function token(item, key, at) {
  return item.spans?.find(span=>span[key] && at >= span[key][0] && at < span[key][1]);
}

export async function fetchCourse(course, request = fetch) {
  const file = course.web || course;
  check(course.schema === 2 && /^[a-z0-9-]+\.json$/.test(file.path) &&
    Number.isSafeInteger(file.size) && file.size > 0 && file.size <= 64*1024*1024);
  const response = await request(origin+file.path,{redirect:'error',credentials:'omit'});
  check(response.ok);
  const reader = response.body.getReader();
  const bytes = new Uint8Array(file.size);
  let offset = 0;
  try {
    for (;;) {
      const {done,value} = await reader.read();
      if (done) break;
      bytes.set(value,offset);
      offset += value.length;
    }
  } finally { await reader.cancel(); }
  check(offset === bytes.length);
  const hash = await crypto.subtle.digest('SHA-256',bytes);
  check(Array.from(new Uint8Array(hash),b=>b.toString(16).padStart(2,'0')).join('') === file.sha256);
  const payload = JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(bytes));
  if (course.id === 'ja') {
    check(payload.version === 2 && payload.RI_BOOK.units.length === 620 &&
      payload.RI_BOOK.sentences.length === 9300 && payload.RI_DATA.sentences.length === 9380 &&
      payload.RI_PAPERS && payload.RI_CHARACTERS && payload.RI_WORDS);
  } else {
    validate(payload);
    check(payload.version === course.schema && tag(payload.language) === tag(course.language));
  }
  return payload;
}

// Each write resolves only after transaction commit. Aborts leave the previous record untouched.
function transaction(stores, mode, run) {
  return new Promise((resolve,reject)=>{
    const open = indexedDB.open('shima-library',3);
    open.onupgradeneeded = ()=> {
      for (const name of ['personal','courses','catalog','reviews','analysis','starred'])
        if(!open.result.objectStoreNames.contains(name)) open.result.createObjectStore(name);
    };
    open.onerror = ()=>reject(open.error);
    open.onsuccess = ()=>{
      const db = open.result;
      let tx;
      try {
        tx = db.transaction(stores,mode);
        const req = run(tx);
        tx.oncomplete = ()=>resolve(Array.isArray(req)?req[0].result.map((key,index)=>[key,req[1].result[index]]):req?.result);
        tx.onabort = ()=>reject(tx.error || new Error('Transaction aborted'));
      } catch(error) { tx?.abort(); reject(error); }
      finally { db.close(); }
    };
  });
}

export function storage(store, operation, ...args) {
  return transaction(store,operation==='entries'||operation.startsWith('get')?'readonly':'readwrite',
    tx=>operation==='entries'?[tx.objectStore(store).getAllKeys(),tx.objectStore(store).getAll()]:tx.objectStore(store)[operation](...args));
}

// Export times do not identify a new copy. Keep every other field, including
// unknown fields and unchanged original writing, when comparing content.
export function packContentKey(pack) {
  const {exportedAt,...content}=pack;
  return JSON.stringify(content);
}

const authoredPrefix = 'authored:';

export function authoredPackKey() {
  return authoredPrefix+crypto.randomUUID();
}

export async function savePersonalExample({language,meaning,name,text,translation,app}) {
  const item={id:crypto.randomUUID(),kind:'sentence',text,translation:translation?{[meaning]:translation}:{}};
  const pair=line=>JSON.stringify([line.text.normalize('NFKC').trim(),
    String(line.translation?.[meaning]||'').normalize('NFKC').trim()]);
  const pairKey=pair(item);
  let result;
  await transaction('personal','readwrite',tx=>{
    const store=tx.objectStore('personal');
    const scan=store.openCursor();
    let destination;
    scan.onsuccess=()=>{
      const cursor=scan.result;
      if(!cursor) {
        if(destination) {
          const {key, pack, island}=destination;
          const updated={...island,items:[...island.items,item]};
          const saved={...pack,islands:pack.islands.map(candidate=>candidate===island?updated:candidate)};
          store.put(saved,key);
          result={pack:saved,island:updated};
        } else {
          const island={id:crypto.randomUUID(),name,items:[item]};
          const pack={format:'island-pack',version:2,language,app,islands:[island]};
          store.add(pack,authoredPackKey());
          result={pack,island};
        }
        return;
      }
      const pack=cursor.value;
      if(pack.version===2&&pack.app.id===app.id&&pack.language.toLowerCase()===language) {
        const island=pack.islands.find(candidate=>candidate.name===name&&
          candidate.items.every(line=>Object.keys(line.translation||{}).every(key=>key.toLowerCase()===meaning)));
        if(island?.items.some(line=>pair(line)===pairKey)) {
          result={pack,island,duplicate:true};
          return;
        }
        if(!destination&&island&&island.items.length<5000&&String(cursor.key).startsWith(authoredPrefix)) {
          destination={key:cursor.key,pack,island};
        }
      }
      cursor.continue();
    };
  });
  return result;
}

export async function importPersonalPack(pack) {
  validate(pack);
  const incoming=packContentKey(pack);
  let inserted=false;
  await transaction('personal','readwrite',tx=>{
    const store=tx.objectStore('personal');
    const scan=store.openCursor();
    scan.onsuccess=()=>{
      const cursor=scan.result;
      if(!cursor) {
        store.add(pack,crypto.randomUUID());
        inserted=true;
        return;
      }
      const existing=cursor.value;
      if(existing?.version===pack.version&&existing.language===pack.language&&existing.app?.id===pack.app.id
        &&packContentKey(existing)===incoming)return;
      cursor.continue();
    };
  });
  return inserted;
}

export function restoreArchive(document,existing,local) {
  check(document.format==='island-library' && document.version===1 && Array.isArray(document.packs));
  const seen = new Set(existing.map(packContentKey));
  const packs = document.packs.map(validate).filter(pack=>{
    const key=packContentKey(pack);
    if(seen.has(key)) return false;
    seen.add(key);
    return true;
  });
  const reviews=[];
  for(const [key,record] of Object.entries(document.reviews)) {
    check(key.length<=1024 && key.split('/').length===6 && record && typeof record==='object' && !Array.isArray(record));
    if(!local.has(key)) reviews.push({key,record:RIProgress.normalise({records:{item:record}},['item']).records.item});
  }
  return transaction(['personal','reviews'],'readwrite',tx=>{
    for(const pack of packs) tx.objectStore('personal').put(pack,crypto.randomUUID());
    for(const row of reviews) tx.objectStore('reviews').add(row,row.key);
  });
}

export function reviewKey(pack,island,item,meaning) {
  const app=item.origin?.app || pack.app.id;
  const id=item.origin?.id || item.id;
  return [pack.app.id,island.id,app,id,tag(pack.language),meaning.toLowerCase()].join('/');
}

// Never rewrite a v1 source document. Derive alignment only for forms matching every token.
export function studyLine(pack,item) {
  if(pack.version!==1 || !item.tokens?.length) return item;
  const all=forms(pack,item);
  const spans=item.tokens.map(()=>({}));
  for(const key of ['text','kana','romaji']) {
    const value=all.get(key)?.text;
    if(!value) continue;
    let offset=0;
    const ranges=[];
    for(const t of item.tokens) {
      const part=key==='text'?(t.surface||t.kana):t[key];
      while(offset<value.length && /\s/.test(value[offset])) offset++;
      if(!part || !value.startsWith(part,offset)) break;
      ranges.push([offset,offset+part.length]);
      offset+=part.length;
    }
    if(ranges.length===spans.length && !/[\p{L}\p{N}]/u.test(value.slice(offset)))
      ranges.forEach((r,i)=>spans[i][key]=r);
  }
  return {...item,spans};
}
