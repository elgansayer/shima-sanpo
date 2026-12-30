import {segments} from "./segments.mjs";
import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
const rows = readFileSync(new URL('lessons.txt',import.meta.url),'utf8').trim().split('\n').map(row=>row.split('|'));
assert.equal(new Set(rows.map(r=>r[0])).size,25);
const aids = {
  zh: [
    ['pinyin','Pinyin','zh-Latn',true,'Nǐ hǎo!','Xièxie.','Shì de.','Bú shì.','Zàijiàn!','Huà shé tiān zú','Yì jǔ liǎng dé'],
    ['zhuyin','Zhuyin','zh-Bopo',false,'ㄋㄧˇ ㄏㄠˇ！','ㄒㄧㄝˋ ˙ㄒㄧㄝ。','ㄕˋ ˙ㄉㄜ。','ㄅㄨˊ ㄕˋ。','ㄗㄞˋ ㄐㄧㄢˋ！','ㄏㄨㄚˋ ㄕㄜˊ ㄊㄧㄢ ㄗㄨˊ','ㄧˋ ㄐㄩˇ ㄌㄧㄤˇ ㄉㄜˊ']
  ],
  ja: [
    ['kana','Kana','ja-Hira',false,'こんにちは！','ありがとうございます。','はい。','いいえ。','さようなら！','ねこのてもかりたい','かおがひろい'],
    ['romaji','Rōmaji','ja-Latn',true,'Konnichiwa!','Arigatō gozaimasu.','Hai.','Iie.','Sayōnara!','Neko no te mo karitai','Kao ga hiroi']
  ],
  ko: [['rr','Revised Romanization','ko-Latn',true,'Annyeonghaseyo!','Gamsahamnida.','Ne.','Aniyo.','Annyeonghi gaseyo!','Bari neoltta','Ibi mugeoptta']]
};
function forms(language,index) {
  return Object.fromEntries((aids[language]||[]).map(([key,system,tag,latin,...values])=>
    [key,{system,tag,latin,text:values[index]}]));
}
export function* starters() {
  for (const row of rows) {
    assert.equal(row.length,14);
    const [language] = row;
    for (const basics of [true,false]) {
      const id = language + (basics?'-basics':'-idioms');
      const name = row[basics?1:2];
      const items = (basics?[3,4,5,6,7]:[8,11]).map((field,i)=>({
        id:id+'-'+(i+1), kind:'sentence', text:row[field],
        translation:basics?Object.fromEntries(rows.map(other=>[other[0],other[field]])):{en:row[field+1],fr:row[field+2]},
        forms:forms(language,basics?i:i+5)
      }));
      for(const item of items) item.spans=segments(item,language);
      yield {id,language,title:name,meanings:Object.keys(items[0].translation),
        pack:{format:'island-pack',version:2,language,app:{id:'renshuu-islands',name:'Shima Sanpo'},islands:[{id,name,items}]}};
    }
  }
}
