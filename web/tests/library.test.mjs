import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {fetchCourse,forms,storage,token,validate,studyLine} from '../src/library.mjs';
import {starters} from '../../spec/courses/starter.mjs';

const bytes = readFileSync(new URL('../../spec/courses/hola.json',import.meta.url));
const course = {language:'es',schema:2,path:'hola.json',size:bytes.length,
  sha256:createHash('sha256').update(bytes).digest('hex')};

test('all starter packs have a menu locale and stable item IDs',()=>{
  const menus = readFileSync(new URL('../locales/interface.txt',import.meta.url),'utf8').trim().split('\n');
  const tags = menus.slice(1).map(s=>s.split('|')[0]);
  const packs = [...starters()];
  assert.equal(packs.length,50);
  const ids = new Set();
  for(const tag of tags) {
    const pair = packs.filter(c=>c.language===tag);
    assert.equal(pair.length,2);
    for(const {pack} of pair) {
      for(const item of validate(pack).islands[0].items) {
        assert(!ids.has(item.id));
        ids.add(item.id);
        assert(item.translation.fr && item.translation.en);
        if(item.id.includes('basics')) assert.deepEqual(Object.keys(item.translation).sort(),[...tags].sort());
      }
    }
  }
});

test('alignment follows the voiced form, including reordered meanings and punctuation',()=>{
  const [a,b,c] = validate(JSON.parse(bytes)).islands[0].items;
  assert.equal(token(a,'text',5),undefined);
  assert.deepEqual(token(b,'@fr',0).text,[7,14]);
  assert.equal(token(c,'text',1),undefined);
  const pack = [...starters()].find(c=>c.id==='zh-basics').pack;
  const all = forms(pack,pack.islands[0].items[0]);
  assert.equal(all.get('pinyin').text,'Nǐ hǎo!');
  assert.equal(all.get('zhuyin').language,'zh');
});

test('a truncated body, wrong schema, or bad checksum never reaches installation',async()=>{
  const good = async()=>new Response(bytes);
  await assert.rejects(fetchCourse(course,async()=>new Response(bytes.subarray(0,20))));
  await assert.rejects(fetchCourse({...course,schema:3},good));
  await assert.rejects(fetchCourse({...course,sha256:'bad'},good));
  assert.deepEqual(await fetchCourse(course,good),JSON.parse(bytes));
});

test('unavailable browser storage reports failure',async()=>{
  await assert.rejects(storage('courses','put',{},'ja'),ReferenceError);
});

test('Japanese v1 authored spans align without altering portable identity',()=>{
  const pack = JSON.parse(readFileSync(new URL('../../spec/island-pack/examples/renshuu-islands.json',import.meta.url)));
  const original=structuredClone(pack);
  const line=studyLine(pack,pack.islands[0].items[0]);
  assert.deepEqual(token(line,'text',0).romaji,[0,6]);
  assert.deepEqual(token(line,'kana',0).text,[0,2]);
  assert.deepEqual(pack,original);
});

test('narration is scoped to a form and uses authored word offsets',()=>{
  const pack=JSON.parse(bytes);
  const item=pack.islands[0].items[0];
  const track={data:'YWJj',marks:[[0,1],[505,7]],words:{1:'YWJj'}};
  item.audio={text:track};
  assert.equal(forms(validate(pack),item).get('text').audio,track);
  assert.equal(forms(pack,item).get('@fr').audio,undefined);
  for(const marks of [[[0,0]],[[0,1],[0,7]],[[0,7],[25,1]]]) {
    item.audio.text={...track,marks};
    assert.throws(()=>validate(pack));
  }
});

test('starter timing spans keep translations independent and align Japanese readings',()=>{
  const packs=[...starters()];
  const item=packs.find(p=>p.id==='ja-idioms').pack.islands[0].items[0];
  assert.deepEqual(token(item,'text',2).kana,[3,4]);
  assert.deepEqual(token(item,'text',2).romaji,[8,10]);
  assert.equal(token(item,'@en',0).text,undefined);
  for(const {pack} of packs)
    for(const line of pack.islands[0].items) {
      assert(line.spans.some(s=>s.text));
      for(const tag of Object.keys(line.translation)) assert(line.spans.some(s=>s['@'+tag]));
    }
});
