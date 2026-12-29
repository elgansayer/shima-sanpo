import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import {fileURLToPath} from 'node:url';

const root = path.dirname(fileURLToPath(import.meta.url));
const read = name => fs.readFileSync(path.join(root,name),'utf8');
let html = read('src/page.html');
const css = ['style','builder','journey','academy','kanji','library'].map(n=>read('src/'+n+'.css')).join('\n');
html = html.replace('@@STYLE@@', () => '<style>\n'+css+'\n</style>');
const [fields,...rows] = read('locales/interface.txt').trim().split('\n').map(line=>line.split('|'));
const locales = Object.fromEntries(rows.map(row=>{
  if(row.length!==fields.length || row.some(x=>!x)) throw Error('Invalid interface locale '+row[0]);
  return [row[0],Object.fromEntries(fields.map((k,i)=>[k,row[i]]))];
}));
const romanizer = read('curriculum.mjs').match(/const syllables =[\s\S]*?function romanise[\s\S]*?\n}/)[0];
const code = [];
html = html.replace(/@@([A-Z]+)@@/g,(_,name)=>{
  if (!['DATA','BOOK','PAPERS','CHARACTERS','PACK','PROGRESS'].includes(name)) code.push(read('src/'+name.toLowerCase()+'.js'));
  return '';
});
const script = [
  read('src/pack.js'),read('src/progress.js'),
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
console.log('Built Renshuu Islands ('+Buffer.byteLength(html)+' bytes).');
