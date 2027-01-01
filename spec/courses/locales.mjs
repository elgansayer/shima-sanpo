import {mkdirSync,readFileSync,writeFileSync} from 'node:fs';
import assert from 'node:assert/strict';

const read = path => readFileSync(path,'utf8').trim().split('\n').map(row=>row.split('|'));
const [header,...rows] = read('web/locales/interface.txt');
const [nativeHeader,...nativeRows] = read('spec/courses/android-interface.txt');
const actions = read('spec/courses/actions.txt');
const tags = rows.map(([tag])=>tag);
assert.equal(new Set(tags).size,25);
assert.deepEqual(nativeRows.map(([tag])=>tag),tags);

const aliases = {
  choose:'chooseLanguage', continue:'continueStudy', change_language:'changeStudyLanguage',
  ui:'uiLanguage', code:'languageCode', no_language:'noLanguage', catalog_error:'catalogError',
};
const lead = [
  'choose','language_intro','continue','change_language','library_settings','offline_voices',
  'reading_island','progress','progress_loading','progress_reviewed','progress_due',
  'ui','code','all','previous','speed','add_line','edit_list','edit_pairs','remove_line',
  'no_language','catalog_error','retry','decrease','increase',
];
const keys = [...lead,...header.slice(1,header.indexOf('ruby')+1)];
const placeholders = value => value.match(/%\d+\$[ds]/g) || [];
const reference = Object.fromEntries(nativeHeader.map((name,index)=>[name,nativeRows[0][index]]));

for (const [index,row] of rows.entries()) {
  const native = nativeRows[index];
  assert.equal(row.length,header.length);
  assert.equal(native.length,nativeHeader.length);
  const tag = row[0];
  assert.equal(new Intl.Locale(tag).language,tag);
  const dir = 'android/app/src/main/res/values'+(tag==='en'?'':'-'+(tag==='id'?'in':tag));
  mkdirSync(dir,{recursive:true});
  const shared = Object.fromEntries(header.map((name,i)=>[name,row[i]]));
  const android = Object.fromEntries(nativeHeader.map((name,i)=>[name,native[i]]));
  const strings = keys.map(key=>{
    const s = android[key] ?? shared[aliases[key] ?? key];
    assert(s && !/[&<'"]/.test(s.replace(/%\d+\$[ds]/g,'')),tag+' '+key);
    assert(!/%/.test(s.replace(/%\d+\$[ds]/g,'')),tag+' '+key);
    if (key in reference) assert.deepEqual(placeholders(s),placeholders(reference[key]),tag+' '+key);
    return '    <string name="lib_'+key+'">'+s.replace(/[→←]/,'|')+'</string>';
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
