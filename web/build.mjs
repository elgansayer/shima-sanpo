import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import {fileURLToPath} from 'node:url';

const root = path.dirname(fileURLToPath(import.meta.url));
const read = name => fs.readFileSync(path.join(root,name),'utf8');
let html = read('src/page.html');
const css = ['ui-tokens','style','builder','journey','academy','kanji','library'].map(n=>read('src/'+n+'.css')).join('\n');
html = html.replace('@@STYLE@@', () => '<style>\n'+css+'\n</style>');
const [fields,...rows] = read('locales/interface.txt').trim().split('\n').map(line=>line.split('|'));
const locales = Object.fromEntries(rows.map(row=>{
  if(row.length!==fields.length || row.some(x=>!x)) throw Error('Invalid interface locale '+row[0]);
  return [row[0],Object.fromEntries(fields.map((k,i)=>[k,row[i]]))];
}));
const romanizer = read('curriculum.mjs').match(/const syllables =[\s\S]*?function romanise[\s\S]*?\n}/)[0];
const code = [];
html = html.replace(/@@([A-Z]+)@@/g,(_,name)=>{
  if (!['DATA','BOOK','PAPERS','CHARACTERS','PACK','PROGRESS','SENTENCEANALYSIS','ENGINE'].includes(name)) code.push(read('src/'+name.toLowerCase()+'.js'));
  return '';
});
const script = [
  read('src/pack.js'),read('src/progress.js'),read('src/sentenceanalysis.js'),read('src/engine.js'),
  'window.openJapanese = function(data){',
  'for(const k of ["RI_DATA","RI_BOOK","RI_WORDS","RI_PAPERS","RI_CHARACTERS","RI_EXTRA_WORDS"]) window[k]=data[k];',
  romanizer,'window.RIRomanise=romanise;', ...code, '};',
  '(()=>{const locales='+JSON.stringify(locales)+';',
  read('src/library.mjs').replace(/^export /gm,''),read('src/home.js'), '})();'
].join('\n;\n');
new vm.Script(script);
html = html.replace('</body>',()=>'<main id="library"></main><script>'+script.replace(/<\/script/gi,'<\\/script')+'</script></body>');
fs.mkdirSync(path.join(root,'dist'),{recursive:true});
fs.writeFileSync(path.join(root,'dist','index.html'),html);
fs.copyFileSync(path.join(root,'src','worker.js'),path.join(root,'dist','worker.js'));
const dictionarySource = path.resolve(root,'..','dictionary');
const dictionaryTarget = path.join(root,'dist','dictionary');
fs.mkdirSync(path.join(dictionaryTarget,'packs'),{recursive:true});
for (const file of ['manifest.json','ja-teaching.json','NOTICE.txt'])
  fs.copyFileSync(path.join(dictionarySource,file),path.join(dictionaryTarget,file));
const packSource=path.join(dictionarySource,'packs');
const packIndex=JSON.parse(fs.readFileSync(path.join(packSource,'index.json'),'utf8'));
if(packIndex.schemaVersion!==1||!Array.isArray(packIndex.packs))throw Error('Invalid dictionary pack registry.');
fs.copyFileSync(path.join(packSource,'index.json'),path.join(dictionaryTarget,'packs','index.json'));
const assetFiles=new Set(['ja-jmdict-common.jsonl.gz']);
for(const pack of packIndex.packs){
  if(!/^[a-z]{2,3}-[a-z]+-en\.manifest\.json$/.test(pack.manifest))throw Error('Invalid dictionary manifest path.');
  const manifest=JSON.parse(fs.readFileSync(path.join(packSource,pack.manifest),'utf8'));
  if(manifest.studyLanguage!==pack.studyLanguage||manifest.meaningLanguage!==pack.meaningLanguage||
     !/^(?:packs\/)?[a-z]{2,3}-[a-z]+-en\.jsonl\.gz$/.test(manifest.path))throw Error('Dictionary registry and manifest disagree.');
  assetFiles.add(pack.manifest);assetFiles.add(path.basename(manifest.path));
}
for(const file of assetFiles)fs.copyFileSync(path.join(packSource,file),path.join(dictionaryTarget,'packs',file));
console.log('Built Renshuu Islands ('+Buffer.byteLength(html)+' bytes).');
