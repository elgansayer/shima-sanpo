import {mkdirSync,readFileSync,writeFileSync} from 'node:fs';
import assert from 'node:assert/strict';
const [header,...rows] = readFileSync('web/locales/interface.txt','utf8').trim().split('\n').map(row=>row.split('|'));
const tags = rows.map(([tag])=>tag);
assert.equal(new Set(tags).size,25);
const actions = readFileSync('spec/courses/actions.txt','utf8').trim().split('\n').map(r=>r.split('|'));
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
  if (tag!=='en') {
    const labels = actions.find(r=>r[0]===tag);
    assert.equal(labels.length,5);
    ['playback_channel','cmd_replay_line','cmd_next_island','import_pack'].forEach((key,i)=>
      strings.push('    <string name="'+key+'">'+labels[i+1]+'</string>'));
  }
  writeFileSync(dir+'/library.xml',['<resources>',...strings,'</resources>',''].join('\n'));
}
writeFileSync('android/app/src/main/res/values/library_languages.xml',
  '<resources>\n    <string-array name="library_languages" translatable="false">\n'+
  tags.map(tag=>'        <item>'+tag+'</item>').join('\n')+'\n    </string-array>\n</resources>\n');
