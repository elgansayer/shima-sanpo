/* Shared, disposable sentence analysis for the browser library and reader. */
(function (g) {
  'use strict';
  const VERSION = 'local-analysis-v1';
  const manifests = new Map();
  const dictionaries = new Map();
  const dictionaryRequests = new Map();
  const teaching = new Map();
  const analyses = new Map();
  let dictionaryGeneration=0;
  let optionalIndex = null;
  const bundled = location.protocol === 'capacitor:';
  const normalise = (value, language) => String(value || '').normalize('NFKC').toLocaleLowerCase(language || 'en');
  const assetUrl = path => new URL('./dictionary/'+path,location.href);

  async function asset(url, allowNetwork) {
    let cache = null;
    if (!bundled) {
      try {
        cache = await caches.open('shima-dictionaries-v1');
        const hit = await cache.match(url);
        if (hit) return hit;
      } catch {}
      try {const shell=await caches.open('renshuu-shell-v2');const hit=await shell.match(url);if(hit)return hit;} catch {}
      if (!allowNetwork) return null;
    }
    const response = await fetch(url,{credentials:'same-origin',cache:'force-cache'});
    if (!response.ok) return null;
    try { await cache?.put(url,response.clone()); } catch {}
    return response;
  }

  function segments(text, language) {
    const source = String(text || '');
    if (typeof Intl.Segmenter === 'function') {
      const out = [];
      for (const part of new Intl.Segmenter(language || 'und', {granularity:'word'}).segment(source))
        out.push({start:part.index,end:part.index+part.segment.length,text:part.segment,word:!!part.isWordLike});
      return out;
    }
    const out = [];
    const pattern = /[\p{L}\p{N}\p{M}]+|[^\p{L}\p{N}\p{M}]+/gu;
    for (const match of source.matchAll(pattern))
      out.push({start:match.index,end:match.index+match[0].length,text:match[0],word:/[\p{L}\p{N}]/u.test(match[0])});
    return out;
  }

  async function json(url, allowNetwork = false) {
    const response = await asset(url,allowNetwork);
    if (!response.ok) throw new Error('Dictionary data is unavailable offline.');
    return response.json();
  }

  async function manifest(language, meaningLanguage) {
    const key = language+':'+meaningLanguage;
    if (manifests.has(key)) return manifests.get(key);
    if (meaningLanguage !== 'en') return null;
    let file;
    if (language === 'ja') file='manifest.json';
    else {
      try {
        if(!optionalIndex) optionalIndex=await json(assetUrl('packs/index.json'),true);
        if(optionalIndex.schemaVersion!==1||!Array.isArray(optionalIndex.packs)) return null;
        file=optionalIndex.packs.find(pack=>pack.studyLanguage===language&&pack.meaningLanguage===meaningLanguage)?.manifest;
        if(!file||!/^[a-z]{2,3}-[a-z]+-en\.manifest\.json$/u.test(file)) return null;
        file='packs/'+file;
      } catch { return null; }
    }
    try {
      const data = await json(assetUrl(file),true);
      if (data.studyLanguage !== language || data.meaningLanguage !== meaningLanguage || data.schemaVersion !== 1 ||
          !Number.isInteger(data.entryCount)||data.entryCount<1||data.entryCount>200000||
          !Number.isInteger(data.compressedBytes)||data.compressedBytes<1||data.compressedBytes>25*1024*1024||
          !Number.isInteger(data.uncompressedBytes)||data.uncompressedBytes<1||data.uncompressedBytes>25*1024*1024||
          !/^[a-f0-9]{64}$/u.test(data.sha256||'')) return null;
      manifests.set(key,data);
      return data;
    } catch { return null; }
  }

  async function loadDictionary(language, meaningLanguage) {
    const key = language+':'+meaningLanguage;
    if (dictionaries.has(key)) return dictionaries.get(key);
    if (dictionaryRequests.has(key)) return dictionaryRequests.get(key);
    const request=readDictionary(language,meaningLanguage).then(dictionary=>{
      if(dictionary&&dictionaryRequests.get(key)===request) {
        dictionaries.set(key,dictionary);
        while(dictionaries.size>4)dictionaries.delete(dictionaries.keys().next().value);
      }
      return dictionary;
    });
    dictionaryRequests.set(key,request);
    try {return await request;}
    finally {if(dictionaryRequests.get(key)===request)dictionaryRequests.delete(key);}
  }

  async function readDictionary(language,meaningLanguage) {
    const info = await manifest(language, meaningLanguage);
    if (!info || typeof DecompressionStream !== 'function') return null;
    const response = await asset(assetUrl(info.path),language==='ja');
    if (!response) return null;
    const packed = await response.arrayBuffer();
    if(packed.byteLength!==info.compressedBytes||packed.byteLength>25*1024*1024)throw new Error('Dictionary pack size does not match its manifest.');
    const digest = await crypto.subtle.digest('SHA-256',packed);
    const hash = Array.from(new Uint8Array(digest),b=>b.toString(16).padStart(2,'0')).join('');
    if (hash !== info.sha256) throw new Error('Dictionary pack integrity check failed.');
    const expanded = new Blob([packed]).stream().pipeThrough(new DecompressionStream('gzip'));
    const reader = expanded.pipeThrough(new TextDecoderStream('utf-8',{fatal:true})).getReader();
    const bySurface = new Map();
    let pending = '', count = 0, expandedBytes=0;
    function add(surface, entry) {
      const normalized = normalise(surface,language);
      if (!normalized) return;
      const rows = bySurface.get(normalized) || [];
      if (!rows.some(row=>row.headword===entry.headword && row.pos===entry.pos)) rows.push(entry);
      bySurface.set(normalized,rows);
    }
    try {
      for (;;) {
        const {value,done} = await reader.read();
        if (done) break;
        expandedBytes+=new TextEncoder().encode(value).byteLength;
        if(expandedBytes>info.uncompressedBytes||expandedBytes>25*1024*1024)throw new Error('Expanded dictionary pack exceeds its size limit.');
        pending += value;
        let at;
        while ((at=pending.indexOf('\n'))>=0) {
          const line = pending.slice(0,at); pending = pending.slice(at+1);
          if (!line) continue;
          if(line.length>65536||count>=info.entryCount)throw new Error('Dictionary record exceeds its limit.');
          const row = JSON.parse(line); count++;
          if (language === 'ja') {
            if(!row||!Array.isArray(row.k)||!Array.isArray(row.r)||!Array.isArray(row.s)||row.k.length>12||row.r.length>24||row.s.length>32)throw new Error('Invalid Japanese dictionary record.');
            const entry = {headword:row.k?.[0] || row.r?.[0] || '',readings:row.r || [],pos:[...new Set((row.s||[]).flatMap(s=>s.p||[]))],senses:(row.s||[]).map(s=>s.g||[]),source:'JMdict',sourceUrl:info.sourceUrl};
            for (const surface of [...(row.k||[]),...(row.r||[])]) add(surface,entry);
          } else {
            if(!row||typeof row.w!=='string'||row.w.length>256||!Array.isArray(row.f)||row.f.length>8||!Array.isArray(row.s)||row.s.length>2||row.s.some(s=>Array.isArray(s)?s.length>2||s.some(g=>typeof g!=='string'||g.length>300):typeof s!=='string'||s.length>300))throw new Error('Invalid optional dictionary record.');
            const entry = {headword:row.w,readings:[],pos:[row.p],senses:row.s || [],source:'Kaikki / Wiktionary',sourceUrl:info.sourceUrlTemplate.replace('{encodedHeadword}',encodeURIComponent(row.w.replaceAll(' ','_')))};
            add(row.w,entry);
            for (const form of row.f || []) add(form,entry);
          }
        }
      }
      if (pending.trim()) throw new Error('Dictionary pack ends with an incomplete record.');
    } finally { reader.releaseLock(); }
    if (count !== info.entryCount||expandedBytes!==info.uncompressedBytes) throw new Error('Dictionary pack size or entry count does not match its manifest.');
    return bySurface;
  }

  function invalidateDictionary(language,meaningLanguage) {
    const key=language+':'+meaningLanguage;
    dictionaries.delete(key);
    dictionaryRequests.delete(key);
    dictionaryGeneration++;
    analyses.clear();
  }

  async function downloadDictionary(language, meaningLanguage='en') {
    const info = await manifest(language,meaningLanguage);
    if (!info) return {available:false,installed:false};
    if (bundled) return {available:true,installed:true,bytes:info.compressedBytes,manifest:info};
    const url = assetUrl(info.path);
    const response = await fetch(url,{credentials:'same-origin',cache:'no-store'});
    if (!response.ok) throw new Error('Dictionary pack could not be downloaded.');
    const bytes = await response.arrayBuffer();
    const digest = await crypto.subtle.digest('SHA-256',bytes);
    const hash = Array.from(new Uint8Array(digest),b=>b.toString(16).padStart(2,'0')).join('');
    if (hash !== info.sha256) throw new Error('Dictionary pack integrity check failed.');
    try {
      const cache = await caches.open('shima-dictionaries-v1');
      await cache.put(url,new Response(bytes,{headers:{'Content-Type':'application/gzip'}}));
    } catch { throw new Error('This browser cannot save an offline dictionary pack.'); }
    invalidateDictionary(language,meaningLanguage);
    return {available:true,installed:true,bytes:bytes.byteLength,manifest:info};
  }

  async function removeDictionary(language,meaningLanguage='en') {
    if (bundled) return false;
    const info=await manifest(language,meaningLanguage);
    if(!info)return false;
    try {
      const cache=await caches.open('shima-dictionaries-v1');
      await cache.delete(assetUrl(info.path));
    } catch {}
    invalidateDictionary(language,meaningLanguage);
    return true;
  }

  async function availability(language,meaningLanguage='en') {
    const info=await manifest(language,meaningLanguage);
    if(!info)return {dictionaryAvailable:false,offlineInstalled:false,aiExplanationAvailable:true};
    let offlineInstalled=bundled;
    if (!bundled) try {offlineInstalled=!!await asset(assetUrl(info.path),false)} catch {}
    return {dictionaryAvailable:true,offlineInstalled,bundled,aiExplanationAvailable:true,entryCount:info.entryCount,bytes:info.compressedBytes,source:info.source||'Kaikki / Wiktionary'};
  }

  async function grammar(language) {
    if (language !== 'ja') return [];
    if (teaching.has(language)) return teaching.get(language);
    try {
      const data = await json(assetUrl('ja-teaching.json'),true);
      if (data.schemaVersion !== 1 || !Array.isArray(data.entries)) return [];
      teaching.set(language,data.entries);
      return data.entries;
    } catch { return []; }
  }

  function phraseSpans(text, language, entries, tokens) {
    if (language !== 'ja') return [];
    const found = [];
    const byId = new Map(entries.map(entry=>[entry.id,entry]));
    const words=tokens.filter(token=>token.word);
    function previous(i,max) {
      let start=words[i].start, joined='';
      for(let step=1;step<=max&&i-step>=0;step++) {
        const candidate=words[i-step];
        if(candidate.end!==start)break;
        start=candidate.start;joined=candidate.text+joined;
      }
      return joined?{start,joined}:null;
    }
    function add(id,start,end) {
      const entry=byId.get(id);if(entry&&start<end)found.push({id,start,end,text:text.slice(start,end),entry});
    }
    for(let i=0;i<words.length;i++) {
      const current=words[i],next=words[i+1];
      if(current.text==='から') {const p=previous(i,3);if(p&&/(?:て|で)$/u.test(p.joined))add('ja-grammar-te-kara',p.start,current.end);}
      else if(/(?:てから|でから)$/u.test(current.text))add('ja-grammar-te-kara',current.start,current.end);
      if(current.text==='たら') {const p=previous(i,2);if(p)add('ja-grammar-tara',p.start,current.end);}
      else if(current.text.endsWith('たら'))add('ja-grammar-tara',current.start,current.end);
      if(/(?:ている|でいる)$/u.test(current.text))add('ja-grammar-te-iru',current.start,current.end);
      else if(current.text==='いる') {const p=previous(i,3);if(p&&/(?:て|で)$/u.test(p.joined))add('ja-grammar-te-iru',p.start,current.end);}
      const teForm=/^(?:て|で|して|って|んで|いて|いで|きて|ぎて|びて|みて|りて|れて|べて|めて)$/u.test(current.text);
      if(teForm&&(next?.text==='ね'||next?.text==='ください')) {
        const p=previous(i,2);add('ja-grammar-te-request',p?.start??current.start,next.end);
      } else if(teForm&&!['から','いる','ね','ください'].includes(next?.text)) {
        const p=previous(i,2);add('ja-grammar-te-request',p?.start??current.start,current.end);
      }
    }
    return [...new Map(found.map(item=>[item.start+':'+item.end,item])).values()].sort((a,b)=>a.start-b.start);
  }

  function japaneseCandidates(surface) {
    const out=[];
    const add=value=>{if(value && !out.includes(value))out.push(value);};
    let stem=surface;
    if(stem.endsWith('から')) stem=stem.slice(0,-2);
    if(stem.endsWith('たら')) stem=stem.slice(0,-2)+'た';
    if(stem.endsWith('てから')) stem=stem.slice(0,-3)+'て';
    if(stem.endsWith('でから')) stem=stem.slice(0,-3)+'で';
    if(stem.endsWith('ている')) stem=stem.slice(0,-3)+'て';
    if(stem.endsWith('てください')) stem=stem.slice(0,-5)+'て';
    if(stem.endsWith('てね')) stem=stem.slice(0,-2)+'て';
    if(stem.endsWith('ね')) stem=stem.slice(0,-1);
    if(stem.endsWith('ました')) stem=stem.slice(0,-3);
    if(stem.endsWith('ます')) stem=stem.slice(0,-2);
    if(stem.endsWith('ません')) stem=stem.slice(0,-3);
    if(stem.endsWith('ませんでした')) stem=stem.slice(0,-6);
    if(stem.endsWith('なかった')) stem=stem.slice(0,-4);
    if(stem.endsWith('かった')) stem=stem.slice(0,-3);
    const ending=stem.slice(-2);
    const root=stem.slice(0,-2);
    if(ending==='った'||ending==='って') for(const tail of ['う','つ','る'])add(root+tail);
    if(ending==='んだ'||ending==='んで') for(const tail of ['む','ぶ','ぬ'])add(root+tail);
    if(ending==='いた'||ending==='いて') add(root+'く');
    if(ending==='いだ'||ending==='いで') add(root+'ぐ');
    if(ending==='した'||ending==='して') {add(root+'する');add(root+'す');}
    if(ending==='きた'||ending==='きて') {add(root+'来る');add(root+'くる');}
    if(ending==='いた'||ending==='いて') add(root+'く');
    if(stem.endsWith('た')||stem.endsWith('て')) {
      const base=stem.slice(0,-1);add(base+'る');add(base+'う');add(base+'く');add(base+'ぐ');add(base+'す');add(base+'つ');add(base+'ぬ');add(base+'ぶ');add(base+'む');
    }
    if(stem.endsWith('り')) {const base=stem.slice(0,-1);for(const tail of ['る','う','く','ぐ','す','つ','ぬ','ぶ','む'])add(base+tail);}
    const iStem=stem.slice(-1), iRoot=stem.slice(0,-1);
    const iToU={い:'う',き:'く',ぎ:'ぐ',し:'す',ち:'つ',に:'ぬ',び:'ぶ',み:'む',り:'る'};
    if(iToU[iStem])add(iRoot+iToU[iStem]);
    if(/[えけげせぜてでねへべぺめれいきぎしじちぢにひびぴみり]$/u.test(stem))add(stem+'る');
    if(surface.endsWith('しました'))add(surface.slice(0,-4)+'する');
    if(surface.endsWith('しません')||surface.endsWith('しませんでした')) add(surface.replace(/しません(?:でした)?$/u,'する'));
    if(surface.endsWith('して')) add(surface.slice(0,-2)+'する');
    return out;
  }

  function resolve(token, dictionary, language) {
    const exact=dictionary?.get(normalise(token.text,language));
    if(exact?.length) {
      const particle=new Set(['は','が','を','に','で','へ','と','も','や','から','まで','の','ね','よ','か','な','ぞ','さ']);
      const entry=language==='ja'&&particle.has(token.text)?exact.find(row=>row.pos.some(pos=>/^(prt|particle|particle,)/i.test(pos)))||exact[0]:exact[0];
      return {entry,base:entry.headword};
    }
    if(language==='ja') for(const candidate of japaneseCandidates(token.text)) {
      const rows=dictionary?.get(normalise(candidate,language));
      if(rows?.length) return {entry:rows[0],base:rows[0].headword};
    }
    return {entry:null,base:token.text};
  }

  function enrichedTokens(sentence,tokens,dictionary,language) {
    const out=[];
    for(let i=0;i<tokens.length;i++) {
      const token=tokens[i];
      if(language==='ja'&&token.word) {
        let match=null,last=i;
        for(let j=i;j<Math.min(tokens.length,i+8);j++) {
          if(!tokens[j].word||j>i&&tokens[j-1].end!==tokens[j].start)break;
          const surface=sentence.slice(token.start,tokens[j].end);
          const resolved=resolve({text:surface},dictionary,language);
          if(resolved.entry) {match={...resolved,end:tokens[j].end,text:surface};last=j;break;}
        }
        if(match) {out.push({...token,...match,word:true,reading:match.entry.readings?.[0]||null,meaning:match.entry.senses?.[0]?.[0]||null,source:match.entry.source||'Unknown'});i=last;continue;}
      }
      const resolved=token.word?resolve(token,dictionary,language):{entry:null,base:token.text};
      const entry=resolved.entry;
      out.push({...token,base:resolved.base,reading:entry?.readings?.[0]||null,entry:entry||null,
        meaning:entry?.senses?.[0]?.[0]||null,source:entry?.source||'Unknown'});
    }
    return out;
  }

  async function analyze(text, studyLanguage, meaningLanguage) {
    const sentence = String(text || '');
    const key = keyFor(sentence,studyLanguage,meaningLanguage);
    if (analyses.has(key)) return analyses.get(key);
    const generation=dictionaryGeneration;
    const tokens = segments(sentence,studyLanguage);
    let dictionary = null, entries = [];
    try { dictionary = await loadDictionary(studyLanguage,meaningLanguage); } catch { dictionary = null; }
    const enriched = enrichedTokens(sentence,tokens,dictionary,studyLanguage);
    if (studyLanguage === 'ja') entries = await grammar(studyLanguage);
    if(generation!==dictionaryGeneration)return analyze(sentence,studyLanguage,meaningLanguage);
    const result = {version:VERSION,sentence,studyLanguage,meaningLanguage,tokens:enriched,phrases:phraseSpans(sentence,studyLanguage,entries,tokens),teaching:entries,dictionaryAvailable:!!dictionary,aiSupported:true};
    analyses.set(key,result);
    while (analyses.size > 256) analyses.delete(analyses.keys().next().value);
    return result;
  }

  function keyFor(sentence,studyLanguage,meaningLanguage) {
    return JSON.stringify([String(sentence||''),String(studyLanguage||''),String(meaningLanguage||''),VERSION]);
  }
  g.RISentenceAnalysis = {version:VERSION,segments,analyze,manifest,grammar,availability,downloadDictionary,removeDictionary,keyFor};
})(window);
