import {execFileSync} from 'node:child_process';

// This compiler runs only on the authored starter corpus. No learner text is sent to a service.
const cache = new Map();
const voices = {zh:'cmn',en:'en-us',fr:'fr-fr'};
function pcm(language,text) {
  const wav = execFileSync('espeak-ng',['-v',voices[language]||language,'-s','145','--stdout','--stdin'],
    {input:text,maxBuffer:1024*1024});
  if(wav.toString('ascii',0,4)!=='RIFF' || wav.readUInt32LE(24)!==22050 ||
    wav.readUInt16LE(22)!==1 || wav.readUInt16LE(34)!==16 || wav.toString('ascii',36,40)!=='data' ||
    wav.length<=44) throw Error('Invalid speech output for '+language);
  return wav.subarray(44);
}

function recording(language,value,spans) {
  const key=JSON.stringify([language,value,spans]);
  if(cache.has(key)) return cache.get(key);
  // Preserve the entire phrase when there are no alignments. For aligned practice cue each
  // authored segment and count its rendered PCM frames, including the natural pause.
  const starts = spans.map(range=>range[0]).sort((a,b)=>a-b);
  const data=[], marks=[];
  let samples=0;
  if(!starts.length) data.push(pcm(language,value));
  for(const [i,at] of starts.entries()) {
    const part=pcm(language,value.slice(i?at:0,starts[i+1]));
    marks.push([Math.round(samples*1000/22050),at]);
    samples+=part.length/2;
    data.push(part);
  }
  const mp3=execFileSync('lame',['--silent','-r','--little-endian','-s','22.05','-m','m','-b','48','-','-'],
    {input:Buffer.concat(data),stdio:['pipe','pipe','pipe']});
  if(!mp3.length) throw Error('Empty speech recording');
  const result={data:mp3.toString('base64'),marks};
  cache.set(key,result);
  return result;
}

export function narrated(pack) {
  for(const island of pack.islands) for(const item of island.items) {
    const forms=[['text',pack.language,item.text],...Object.entries(item.translation).map(([k,v])=>['@'+k,k,v])];
    item.audio={};
    for(const [key,language,text] of forms) {
      const spans=(item.spans||[]).map(t=>t[key]).filter(Boolean);
      const words=Object.fromEntries(spans.map(([from,to])=>
        [from,recording(language,text.slice(from,to),[]).data]));
      item.audio[key]={...recording(language,text,spans),words};
    }
  }
  return Buffer.from(JSON.stringify(pack));
}
