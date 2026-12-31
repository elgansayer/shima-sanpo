import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

// The island pack spec's conformance files: every implementation must turn each example pack
// into exactly its .anki.txt file. The Android app runs the same check in IslandPackTest.
const context = vm.createContext({});
context.window = context;
for (const name of ['builder', 'pack']) vm.runInContext(readFileSync(new URL(`../src/${name}.js`, import.meta.url), 'utf8'), context);
const { RIPack } = context;
const example = name => readFileSync(new URL(`../../spec/island-pack/examples/${name}`, import.meta.url), 'utf8');

for (const name of ['kanapanel', 'renshuu-islands']) {
  test(`${name} example pack gives exactly its Anki conformance file`, () => {
    assert.equal(RIPack.anki(RIPack.parse(example(`${name}.json`))), example(`${name}.anki.txt`));
  });
}

test('files that are not usable version 1 Japanese packs are refused whole', () => {
  const ok = example('kanapanel.json');
  RIPack.parse('\uFEFF' + ok);
  const rejects = (text, message) => assert.throws(() => RIPack.parse(text), e => e.message.includes(message), text.slice(0, 60));
  rejects('{}', 'not an island pack');
  rejects('not json', 'not an island pack');
  rejects(ok.replace('"version": 1', '"version": 2'), 'newer version');
  rejects(ok.replace('"language": "ja"', '"language": "ko"'), 'not for learning Japanese');
  rejects(ok.replace('"id": "kaze-to-ki"', '"id": "hoshi-no-machi"'), 'island 2 id');
  rejects(ok.replace('"translation": { "en": "star" }', '"translation": {}'), 'island 1 item 2 translation');
  rejects(ok.replace('"kind": "word"', '"kind": "phrase"'), 'island 1 item 2 kind');
  rejects(ok.replace('"id": "kanapanel"', '"id": "Kana Panel"'), '(app)');
});

test('version 2 multilingual Anki export keeps each language label, escapes HTML, and leaves untranslated backs empty',()=>{
  const pack={format:'island-pack',version:2,language:'fr',app:{id:'renshuu-islands',name:'Renshuu Islands'},islands:[{id:'greeting',name:'Greetings',items:[
    {id:'bonjour',text:'Bonjour <ami>',translation:{en:'Hello & welcome',de:'Hallo'}},
    {id:'raw',text:'Au revoir',translation:{}}
  ]}]};
  const lines=RIPack.anki(pack).split('\n');
  assert(lines.at(-3).includes('<div lang="fr">Bonjour &lt;ami&gt;</div>'));
  assert(lines.at(-3).includes('<span lang="en">Hello &amp; welcome</span>'));
  assert(lines.at(-3).includes('<span lang="de">Hallo</span>'));
  assert.equal(lines.at(-2).split('\t')[4],'');
});

test('the same GUID is written once', () => {
  const pack = RIPack.parse(example('renshuu-islands.json'));
  const twice = { ...pack, islands: [...pack.islands, ...pack.islands.map(i => ({ ...i, id: 'copy' }))] };
  assert.equal(RIPack.anki(twice), RIPack.anki(pack));
});

test('Anki fields escape HTML and keep tabs and line breaks out of the columns', () => {
  const pack = RIPack.parse(example('kanapanel.json'));
  const item = pack.islands[1].items[0];
  item.note = 'a\tb\r\nc "d" & <e>';
  pack.islands[1].name = 'Wind\t::: "Trees"';
  const line = RIPack.anki(pack).split('\n').find(l => l.startsWith('kanapanel:' + item.id));
  const [, deck, , , back] = line.split('\t');
  assert.equal(deck, "KanaPanel::Wind : 'Trees'");
  assert.ok(back.endsWith('<small>a b<br>c &quot;d&quot; &amp; &lt;e&gt;</small>'), back);
});

const greeting = (color, track = 'personal') => RIPack.fromIslands([{
  island: { id: 'custom-greetings', name: 'Greetings', track, color },
  sentences: [{ id: 's1', kana: 'おはよう。', english: 'Good morning.' }]
}]);

test('only a valid personal island colour travels with an exported island', () => {
  const pack = greeting('#A02fc4');
  assert.equal(pack.islands[0].extra['renshuu-islands'].color, '#A02fc4');
  assert.equal(greeting('#A02fc4', 'course').islands[0].extra, undefined);
  assert.equal(greeting('red').islands[0].extra, undefined);
  assert.equal(RIPack.anki(pack), RIPack.anki(greeting(undefined)));
});

test('a new island takes its pack colour and an existing island keeps its local choice', () => {
  const imported = (pack, customIslands = []) => RIPack.merge(RIPack.parse(RIPack.stringify(pack)), {
    customIslands, customSentences: [], builtinIslandIds: new Set(), builtinSentenceIds: new Set(),
    validateSentence: s => s
  }).customIslands[0];
  const pack = greeting('#A02fc4');
  const first = imported(pack);
  assert.equal(first.color, '#A02fc4');
  assert.equal(imported(pack, [{ ...first, color: '#135a6d' }]).color, '#135a6d');
  assert.equal(imported(greeting(undefined)).color, '#9dbb8d');
  for (const color of ['#abc', '#ffffff00', 'red', ['#135a6d']]) {
    pack.islands[0].extra['renshuu-islands'].color = color;
    assert.equal(imported(pack).color, '#9dbb8d');
  }
});
