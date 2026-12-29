// Between forms only author alignments we know. A translation can have a
// different word order, so its audio uses independent, form-local offsets.
const readings = {
  'ja-basics-2': ['ありがとう ございます', 'ありがとう ございます', 'Arigatō gozaimasu'],
  'ja-idioms-1': ['猫 の 手 も 借りたい', 'ねこ の て も かりたい', 'Neko no te mo karitai'],
  'ja-idioms-2': ['顔 が 広い', 'かお が ひろい', 'Kao ga hiroi'],
  'zh-idioms-1': ['画 蛇 添 足', 'ㄏㄨㄚˋ ㄕㄜˊ ㄊㄧㄢ ㄗㄨˊ', 'Huà shé tiān zú'],
  'zh-idioms-2': ['一 举 两 得', 'ㄧˋ ㄐㄩˇ ㄌㄧㄤˇ ㄉㄜˊ', 'Yì jǔ liǎng dé'],
};

function parts(text, grouped) {
  let at=0;
  return grouped.split(' ').map(word=>{
    const start=text.indexOf(word,at);
    if(start<0) throw Error('Reading does not match '+text);
    at=start+word.length;
    return [start,at];
  });
}

function words(text,language) {
  return Array.from(new Intl.Segmenter(language,{granularity:'word'}).segment(text))
    .filter(s=>s.isWordLike).map(s=>[s.index,s.index+s.segment.length]);
}

export function segments(item,language) {
  const aligned=readings[item.id];
  const ranges=aligned?parts(item.text,aligned[0]):words(item.text,language);
  const result=ranges.map(text=>({text}));
  for(const [key,form] of Object.entries(item.forms)) {
    const offsets=aligned?parts(form.text,aligned[form.latin?2:1]):words(form.text,form.tag);
    if((aligned || language==='ko') && offsets.length===ranges.length)
      offsets.forEach((range,i)=>result[i][key]=range);
  }
  for(const [tag,text] of Object.entries(item.translation)) {
    for(const range of words(text,tag)) result.push({['@'+tag]:range});
  }
  return result;
}
