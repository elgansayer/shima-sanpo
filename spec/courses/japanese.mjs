import vm from 'node:vm';
import {readFileSync} from 'node:fs';
import {courseScript,paperScript} from '../../web/curriculum.mjs';

// Execute only the local compiler output. The distributed artifact is plain data.
export function japanese() {
  const source = name=>readFileSync(new URL('../../web/src/'+name+'.js',import.meta.url),'utf8');
  const window = {};
  const context = vm.createContext(window);
  context.window = context;
  for (const script of [source('data'),courseScript(),paperScript(),source('characters')])
    vm.runInContext(script,context);
  const {RI_DATA,RI_BOOK,RI_WORDS,RI_PAPERS,RI_CHARACTERS,RI_EXTRA_WORDS} = window;
  return Buffer.from(JSON.stringify({version:2,RI_DATA,RI_BOOK,RI_WORDS,RI_PAPERS,RI_CHARACTERS,RI_EXTRA_WORDS}));
}
