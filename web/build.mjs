import fs from 'node:fs';
import {createHash} from 'node:crypto';
import {courseScript,paperScript} from './curriculum.mjs';
import path from 'node:path';
import vm from 'node:vm';
import {fileURLToPath} from 'node:url';

const root = path.dirname(fileURLToPath(import.meta.url));
const read = name => fs.readFileSync(path.join(root,name),'utf8');
let html = read('src/page.html');
<<<<<<< HEAD
const css = ['ui-tokens','style','builder','journey','academy','kanji','library','library-detail','language-chooser','course','learning-shell','learning-pages','learning-settings','learning-reader','appearance'].map(n=>read('src/'+n+'.css')).join('\n');
||||||| 5d0509b
const css = ['ui-tokens','style','builder','journey','academy','kanji','library','library-detail','language-chooser','course','learning-shell','learning-pages','learning-settings','learning-reader'].map(n=>read('src/'+n+'.css')).join('\n');
=======
const css = ['ui-tokens','style','builder','journey','academy','kanji','library','library-detail','language-chooser','course','learning-shell','learning-pages','learning-settings','learning-reader','display'].map(n=>read('src/'+n+'.css')).join('\n');
>>>>>>> pr108
html = html.replace('@@STYLE@@', () => '<style>\n'+css+'\n</style>');
const [fields,...rows] = read('locales/interface.txt').trim().split('\n').map(line=>line.split('|'));
const appearanceLocales = JSON.parse(read('locales/appearance.json'));
const locales = Object.fromEntries(rows.map(row=>{
  if(row.length!==fields.length || row.some(x=>!x)) throw Error('Invalid interface locale '+row[0]);
  return [row[0],{...Object.fromEntries(fields.map((k,i)=>[k,row[i]])),...appearanceLocales[row[0]]}];
}));
// The Japanese course uses the same local sources as the Android data exporter.
const dist = path.join(root,'dist');
const assets = [
  'icon.png','island_day.webp','island_night.webp','otter_boat.webp','otter_book.webp',
  'nunito-latin.woff2','nunito-latin-ext.woff2','nunito-cyrillic.woff2','nunito-cyrillic-ext.woff2',
  'nunito-vietnamese.woff2','nunito-OFL.txt'
];
const optionalAssets = [
  'atkinson-hyperlegible-next.woff2','atkinson-hyperlegible-next-OFL.txt',
  'biz-udpgothic-regular.woff2','biz-udpgothic-bold.woff2','biz-udpgothic-OFL.txt'
];
const dictionarySource = path.resolve(root,'..','dictionary');
const dictionaryShell = ['manifest.json','ja-teaching.json','packs/index.json','packs/ja-jmdict-common.jsonl.gz'];
const bundledCourse = [read('src/data.js'),courseScript(),paperScript(),read('src/characters.js')].join('\n;\n');
new vm.Script(bundledCourse);
const courseVersion = createHash('sha256').update(bundledCourse).digest('hex').slice(0,16);
const courseUrl = './course/ja.js?v='+courseVersion;
const romanizer = read('curriculum.mjs').match(/const syllables =[\s\S]*?function romanise[\s\S]*?\n}/)[0];
const code = [];
html = html.replace(/@@([A-Z]+)@@/g,(_,name)=>{
  if (!['DATA','BOOK','PAPERS','CHARACTERS','PACK','PROGRESS','SENTENCEANALYSIS','ENGINE','ART'].includes(name)) code.push(read('src/'+name.toLowerCase()+'.js'));
  return '';
});
const script = [
  read('src/pack.js'),read('src/progress.js'),read('src/sentenceanalysis.js'),read('src/engine.js'),read('src/art.js'),
  'window.openJapanese = function(data){',
  'for(const k of ["RI_DATA","RI_BOOK","RI_WORDS","RI_PAPERS","RI_CHARACTERS","RI_EXTRA_WORDS"]) window[k]=data[k];',
  romanizer,'window.RIRomanise=romanise;', ...code, '};',
  read('src/course-loader.js').replace('__COURSE_URL__',courseUrl),
  '(()=>{const locales='+JSON.stringify(locales)+';',
  read('src/library.mjs').replace(/^export /gm,''),read('src/appearance.mjs').replace(/^export /gm,''),read('src/home.js'), '})();'
].join('\n;\n');
new vm.Script(script);
html = html.replace('</body>',()=>'<main id="library"></main><script>'+script.replace(/<\/script/gi,'<\\/script')+'</script></body>');
fs.mkdirSync(path.join(dist,'assets'),{recursive:true});
fs.mkdirSync(path.join(dist,'course'),{recursive:true});
fs.writeFileSync(path.join(dist,'index.html'),html);
fs.writeFileSync(path.join(dist,'course','ja.js'),bundledCourse);
for(const name of [...assets,...optionalAssets]) fs.copyFileSync(path.join(root,'assets',name),path.join(dist,'assets',name));
const workerTemplate = read('src/worker.js');
const versionHash = createHash('sha256').update(html).update(courseVersion).update(workerTemplate);
for(const name of [...assets,...optionalAssets]) versionHash.update(fs.readFileSync(path.join(root,'assets',name)));
for(const name of dictionaryShell) versionHash.update(fs.readFileSync(path.join(dictionarySource,name)));
const version = versionHash.digest('hex').slice(0,16);
const shellAssets = assets.map(name=>'./assets/'+name);
const worker = workerTemplate.replace('__BUILD_VERSION__',version)
  .replace('/* __BUILD_ASSETS__ */',shellAssets.map(url=>JSON.stringify(url)).join(','))
  .replace('/* __OPTIONAL_ASSETS__ */',optionalAssets.map(name=>JSON.stringify('./assets/'+name)).join(','));
fs.writeFileSync(path.join(dist,'worker.js'),worker);
const dictionaryTarget = path.join(dist,'dictionary');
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
