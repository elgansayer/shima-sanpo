import {mkdirSync,readFileSync,writeFileSync} from 'node:fs';
import assert from 'node:assert/strict';
const [header,...rows] = readFileSync('web/locales/interface.txt','utf8').trim().split('\n').map(row=>row.split('|'));
const tags = rows.map(([tag])=>tag);
assert.equal(new Set(tags).size,25);
for (const row of rows) {
  assert.equal(row.length,header.length);
  const tag = row[0];
  assert.equal(new Intl.Locale(tag).language,tag);
  const dir = 'android/app/src/main/res/values'+(tag==='en'?'':'-'+(tag==='id'?'in':tag));
  mkdirSync(dir,{recursive:true});
  const strings = row.slice(1).map((s,i)=>{
    assert(s && !/[&<%'"]/.test(s));
    return '    <string name="lib_'+header[i+1]+'">'+s.replace(/[→←]/,'|')+'</string>';
  });
  writeFileSync(dir+'/library.xml',['<resources>',...strings,'</resources>',''].join('\n'));
}
writeFileSync('android/app/src/main/res/values/library_languages.xml',
  '<resources>\n    <string-array name="library_languages" translatable="false">\n'+
  tags.map(tag=>'        <item>'+tag+'</item>').join('\n')+'\n    </string-array>\n</resources>\n');
