import {narrated} from "./audio.mjs";
import {japanese} from "./japanese.mjs";
import {starters} from "./starter.mjs";
import {readFileSync, writeFileSync, mkdirSync} from 'node:fs';
import {createHash} from 'node:crypto';
import {join} from 'node:path';

const out = process.argv[2];
mkdirSync(out, {recursive:true});
const courses = [];
function artifact(id, extension, bytes) {
  const sha256 = createHash('sha256').update(bytes).digest('hex');
  const path = id + '-' + sha256 + '.' + extension;
  writeFileSync(join(out,path), bytes);
  return {size:bytes.length, sha256, path};
}
courses.push({id:'saludos', language:'es', meanings:['fr'], title:'Saludos · es → fr',
  description:'Saludos cotidianos', capabilities:['read','walk','review'], audio:'espeak-ng', schema:2, version:2,
  ...artifact('saludos','json',narrated(JSON.parse(readFileSync(new URL('hola.json',import.meta.url)))))});
for (const {pack,...info} of starters()) {
  courses.push({...info,description:info.title,capabilities:["read","walk","review"],schema:2,version:3,audio:'espeak-ng',
    ...artifact(info.id,"json",narrated(pack))});
}
if (process.argv[3]) {
  const db = process.argv[3];
  courses.push({id:'ja', language:'ja', meanings:['en'], title:'日本語 · ja → en',
    description:'N5 – N2', capabilities:['read','walk','review','dictionary','kanji','jlpt'], schema:2, version:1,
    web:artifact("ja-web","json",japanese()),
    digest:readFileSync(join(db, 'content.sha256'),'utf8').trim(),
    ...artifact('ja','db',readFileSync(join(db,'content.db')))});
}
writeFileSync(join(out,'catalog.json'), JSON.stringify({version:1,courses},null,2));
