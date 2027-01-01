import test from 'node:test';
import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import vm from 'node:vm';
import {webcrypto} from 'node:crypto';

async function analyzer(offline=false, bundled=false) {
  const base=new URL('../../dictionary/',import.meta.url);
  const files=new Map();
  const fixed=['manifest.json','ja-teaching.json','packs/index.json','packs/ja-jmdict-common.jsonl.gz'];
  for(const path of fixed)
    files.set('/nested/app/dictionary/'+path,await readFile(new URL(path,base)));
  const index=JSON.parse(await readFile(new URL('packs/index.json',base),'utf8'));
  for(const pack of index.packs){
    files.set('/nested/app/dictionary/packs/'+pack.manifest,await readFile(new URL('packs/'+pack.manifest,base)));
    const manifest=JSON.parse(await readFile(new URL('packs/'+pack.manifest,base),'utf8'));
    files.set('/nested/app/dictionary/'+manifest.path,await readFile(new URL(manifest.path,base)));
  }
  const stored=new Map();
  const requests=new Map();
  const cache={match:async key=>stored.get(String(key))?.clone(),put:async(key,value)=>stored.set(String(key),value.clone()),delete:async key=>stored.delete(String(key))};
  const location=new URL(bundled?'capacitor://localhost/nested/app/':'https://local.test/nested/app/');
  const context={window:{},location,URL,Intl,Map,Set,Promise,Response,Blob,TextDecoderStream,DecompressionStream,crypto:webcrypto,
    caches:bundled?undefined:{open:async()=>cache},TextEncoder,fetch:async url=>{if(offline&&!bundled)throw Error('offline');const pathname=new URL(url).pathname;requests.set(pathname,(requests.get(pathname)||0)+1);const bytes=files.get(pathname);return bytes?new Response(bytes):new Response('',{status:404})}};
  vm.runInNewContext(await readFile(new URL('../src/sentenceanalysis.js',import.meta.url),'utf8'),context);
  return {api:context.window.RISentenceAnalysis,stored,requests};
}

test('Japanese lookup links common inflections, particles, names, punctuation and multiword grammar',async()=>{
  const {api}=await analyzer();
  const result=await api.analyze('帰ったら電話してね。','ja','en');
  assert.equal(result.dictionaryAvailable,true);
  assert.equal(result.tokens.find(t=>t.text.startsWith('帰')).entry?.headword,'帰る');
  assert.equal(result.tokens.find(t=>t.text==='ね').entry?.pos.some(pos=>/prt|particle/i.test(pos)),true);
  assert(result.phrases.some(p=>p.text==='帰ったら'&&p.entry.id==='ja-grammar-tara'));
  assert(result.phrases.some(p=>p.text==='電話してね'&&p.entry.id==='ja-grammar-te-request'));
  const after=await api.analyze('食べてから帰る。','ja','en');
  assert(after.phrases.some(p=>p.text==='食べてから'&&p.entry.id==='ja-grammar-te-kara'));
  const drink=await api.analyze('飲んで帰る。','ja','en');
  assert.equal(drink.tokens.find(t=>t.text.startsWith('飲'))?.entry?.headword,'飲む');
  const punctuation=await api.analyze('帰ったら、電話してね！','ja','en');
  assert(punctuation.phrases.some(p=>p.text==='帰ったら'));
  const negatives=await api.analyze('あたらしい本。さよなら、とてもいい。未登録人名。','ja','en');
  assert.equal(negatives.phrases.length,0);
  assert.equal(negatives.tokens.map(t=>t.text).join(''),negatives.sentence);
  assert(negatives.tokens.some(t=>t.text.includes('未')&&!t.entry));
});

test('optional dictionaries are manifest-listed, explicit, removable and reloadable offline',async()=>{
  const {api,stored}=await analyzer();
  const samples={fr:['parlé','parler'],es:['hablado','hablar'],de:['gesprochen','sprechen'],pt:['falado','falar'],it:['parlato','parlare'],nl:['gesproken','spreken']};
  for(const [language,[surface,base]] of Object.entries(samples)){
    const avail=await api.availability(language,'en');
    assert.equal(avail.dictionaryAvailable,true,language);
    assert.equal(avail.offlineInstalled,false,language);
    assert.equal((await api.analyze(surface,language,'en')).dictionaryAvailable,false,language);
    await api.downloadDictionary(language,'en');
    assert.equal((await api.analyze(surface,language,'en')).tokens[0].base,base,language);
  }
  assert(stored.size>0);
  const reloaded=await analyzer(true);
  reloaded.stored.clear();
  for(const [key,value] of stored)reloaded.stored.set(key,value);
  for(const [language,[surface]] of Object.entries(samples))assert.equal((await reloaded.api.analyze(surface,language,'en')).dictionaryAvailable,true,language);
  assert.equal(await reloaded.api.removeDictionary('fr','en'),true);
  assert.equal((await reloaded.api.analyze('parlé','fr','en')).dictionaryAvailable,false);
  assert.equal((await api.availability('xx','en')).dictionaryAvailable,false);
});

test('the iOS bundle opens packaged optional dictionaries offline without the Cache API',async()=>{
  const {api,stored}=await analyzer(true,true);
  const info=await api.availability('fr','en');
  assert.equal(info.bundled,true);
  assert.equal(info.offlineInstalled,true);
  assert.equal((await api.analyze('parlé','fr','en')).tokens[0].base,'parler');
  assert.equal(await api.removeDictionary('fr','en'),false);
  assert.equal(stored.size,0);
});

test('simultaneous cold lookups read and decode one dictionary copy',async t=>{
  const {api,requests}=await analyzer();
  const started=performance.now();
  const results=await Promise.all(['帰ったら電話してね。','食べてから帰る。','飲んで帰る。'].map(line=>api.analyze(line,'ja','en')));
  const cold=performance.now()-started;
  assert(results.every(result=>result.dictionaryAvailable));
  const packRequests=requests.get('/nested/app/dictionary/packs/ja-jmdict-common.jsonl.gz');
  t.diagnostic(packRequests+' dictionary pack requests in '+cold.toFixed(1)+' ms for three cold lookups');
  assert.equal(packRequests,1);
  const warmStarted=performance.now();
  await api.analyze('帰ったら電話してね。','ja','en');
  t.diagnostic('Warm repeated lookup '+(performance.now()-warmStarted).toFixed(1)+' ms');
  assert.equal(requests.get('/nested/app/dictionary/packs/ja-jmdict-common.jsonl.gz'),1);
});
