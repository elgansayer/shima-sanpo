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

test('v1 app, island, item and origin IDs must be strings', () => {
  const cases = [
    ['app id', '(app)', (pack, value) => { pack.app.id = value; }],
    ['island id', 'island 1 id', (pack, value) => { pack.islands[0].id = value; }],
    ['item id', 'island 1 item 1 id', (pack, value) => { pack.islands[0].items[0].id = value; }],
    ['origin app', 'island 1 item 1 origin', (pack, value) => { pack.islands[0].items[0].origin = {app:value, id:'line'}; }],
    ['origin id', 'island 1 item 1 origin', (pack, value) => { pack.islands[0].items[0].origin = {app:'reader', id:value}; }],
  ];
  for (const [field, error, set] of cases) {
    for (const value of [undefined, null, 123, true, ['id']]) {
      const pack = JSON.parse(example('kanapanel.json'));
      set(pack, value);
      assert.throws(() => RIPack.parse(JSON.stringify(pack)), e => e.message.includes(error), `${field}: ${JSON.stringify(value)}`);
    }
  }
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

const packedLine = (id, english) => ({id, kind:'sentence', kana:'おはよう。', translation:{en:english}});
const mergeIslands = (islands, state = {}, app = 'reader') => RIPack.merge(
  RIPack.parse(JSON.stringify({format:'island-pack', version:1, language:'ja', app:{id:app, name:'Reader'}, islands})),
  {customIslands:[], customSentences:[], ...state, builtinIslandIds:new Set(), builtinSentenceIds:new Set(), validateSentence:s => s}
);

test('a re-import containing a line without an ID cannot update existing learner data', () => {
  const line = {...packedLine('line', 'Good morning.'), origin:{app:'reader', id:'original'}};
  const island = {id:'greetings', name:'Greetings', items:[line]};
  const state = mergeIslands([island]);
  const before = JSON.stringify(state);
  const changed = {...line, translation:{en:'Unexpected change.'}};
  delete changed.id;
  assert.throws(() => mergeIslands([{...island, items:[changed]}], state), /island 1 item 1 id/);
  assert.equal(JSON.stringify(state), before);
  assert.equal(state.customSentences[0].english, 'Good morning.');
});

test('v1 re-import and export retain bounded foreign extensions, source time, and Anki identity', () => {
  const source = JSON.parse(example('kanapanel.json'));
  const island = source.islands[0];
  island.extra = {vendor:{illustration:'quarter'}, 'renshuu-islands':{color:'#847bad'}};
  const input = island.items[0];
  source.islands = [island];
  island.items = [input];
  input.addedAt = '2026-01-01T12:34:56.123+01:00';
  input.extra = {vendor:{hints:['庭', {seen:true, tries:3}, null]}};
  const merge = (state = {}) => RIPack.merge(RIPack.parse(JSON.stringify(source)), {
    customIslands:[], customSentences:[], ...state, builtinIslandIds:new Set(), builtinSentenceIds:new Set(),
    validateSentence:s => ({
      ...s, addedAt:RIPack.cleanAddedAt(s.addedAt), packExtensions:RIPack.cleanPackExtensions(s.packExtensions)
    }),
  });
  const first = merge();
  const again = merge(JSON.parse(JSON.stringify(first)));
  assert.equal(again.added, 0);
  assert.equal(again.updated, source.islands.length);
  assert.equal(again.customSentences.length, first.customSentences.length);
  const out = RIPack.fromIslands(again.customIslands.map(island => ({
    island, sentences:again.customSentences.filter(item => item.islandId === island.id)
  })));
  const decode = value => JSON.parse(JSON.stringify(value));
  assert.deepEqual(decode(out.islands[0].extra.vendor), island.extra.vendor);
  assert.equal(out.islands[0].extra['renshuu-islands'].color, '#847bad');
  const item = out.islands[0].items[0];
  assert.deepEqual(decode(item.extra.vendor), input.extra.vendor);
  assert.equal(item.addedAt, input.addedAt);
  assert.deepEqual(decode(item.origin), input.origin ?? {app:source.app.id, id:input.id});
  const guids = text => text.trimEnd().split('\n').slice(7).map(row => row.split('\t')[0]);
  assert.deepEqual(guids(RIPack.anki(out)), guids(RIPack.anki(source)));
});

test('foreign extensions stay inert and invalid or large metadata is omitted', () => {
  const extra = {
    ...JSON.parse('{"bad":{"child":{"__proto__":{"mutated":true}}},"constructor":{"value":1}}'),
    'too-deep':{a:{b:{c:{d:{e:{f:true}}}}}},
    'too-many':{values:Array(128).fill(null)},
    'too-large':{values:Array(5).fill('a'.repeat(500))},
    'renshuu-islands':{color:'#000000'},
    'invalid app id':{hint:'discarded'},
    list:['unexpected shape'],
    safe:{hint:'<img src=x>'},
  };
  const clean = RIPack.cleanPackExtensions(extra);
  assert.deepEqual(JSON.parse(JSON.stringify(clean)), {safe:{hint:'<img src=x>'}});
  assert.equal({}.mutated, undefined);
  extra.safe.hint = 'changed';
  assert.equal(clean.safe.hint, '<img src=x>');
  assert.equal(RIPack.cleanAddedAt('next Monday'), undefined);
  assert.equal(RIPack.cleanAddedAt('2026-01-01T00:00:00Z'), '2026-01-01T00:00:00Z');
});

test('v1 source timestamps preserve real calendar dates and numeric offsets', () => {
  for (const value of ['2024-02-29T20:15:03.123+08:45', '2000-02-29T00:00:00Z',
    '2026-01-01T23:59:59-00:00']) {
    assert.equal(RIPack.cleanAddedAt(value), value);
  }
  for (const value of ['2026-02-31T00:00:00Z', '2026-02-29T00:00:00Z', '1900-02-29T00:00:00Z',
    '2026-04-31T00:00:00+02:00', '2026-01-01T24:00:00Z', '2026-01-01T00:00:00+00:60',
    '2016-12-31T23:59:60Z']) {
    assert.equal(RIPack.cleanAddedAt(value), undefined, value);
  }
});

test('long imported island IDs stay distinct and re-import updates them even in a different order', () => {
  const prefix = 'x'.repeat(90);
  const first = {id:prefix + 'a', name:'Morning', items:[packedLine('greeting', 'Good morning.')]};
  const second = {id:prefix + 'b', name:'Afternoon', items:[packedLine('greeting', 'Good afternoon.')]};
  const state = mergeIslands([first, second]);
  assert.equal(state.added, 2);
  assert.equal(new Set(state.customIslands.map(i => i.id)).size, 2);
  assert.deepEqual(Array.from(state.customSentences, s => s.english), ['Good morning.', 'Good afternoon.']);
  const updated = mergeIslands([{...second, name:'Afternoon walk'}, first], state);
  assert.equal(updated.added, 0);
  assert.deepEqual(Array.from(updated.customIslands, i => i.name), ['Morning', 'Afternoon walk']);
  assert.deepEqual(updated.customSentences, state.customSentences);
});

test('a different pack source cannot update an island with the same combined ID', () => {
  const state = mergeIslands([{id:'a-b', name:'First', items:[packedLine('greeting', 'Good morning.')]}]);
  const updated = mergeIslands([{id:'b', name:'Second', items:[packedLine('greeting', 'Hello.')]}], state, 'reader-a');
  assert.equal(updated.added, 1);
  assert.deepEqual(Array.from(updated.customSentences, s => s.english), ['Good morning.', 'Hello.']);
});

test('an exact native ID cannot replace the truncated ID of another native island', () => {
  const prefix = 'x'.repeat(90);
  const state = mergeIslands([
    {id:prefix + 'a', name:'First', items:[packedLine('greeting', 'Good morning.')]},
    {id:prefix, name:'Second', items:[packedLine('greeting', 'Hello.')]}
  ], {}, RIPack.APP.id);
  assert.equal(state.added, 2);
  assert.deepEqual(Array.from(state.customSentences, s => s.english), ['Good morning.', 'Hello.']);
});

test('a native repack recognizes an older local island with an exact 90-character ID', () => {
  const id = 'x'.repeat(90);
  const first = {id, name:'Greetings', items:[packedLine('greeting', 'Good morning.')]};
  const olderState = mergeIslands([first], {}, RIPack.APP.id);
  delete olderState.customIslands[0].packSource;
  assert.equal(olderState.customSentences[0].origin, undefined);

  const updated = mergeIslands([{...first, items:[packedLine('greeting', 'Hello.')]}], olderState, RIPack.APP.id);
  assert.equal(updated.added, 0);
  assert.equal(updated.updated, 1);
  assert.deepEqual(Array.from(updated.customIslands, i => i.id), [id]);
  assert.deepEqual(Array.from(updated.customSentences, s => [s.id, s.english]), [['greeting', 'Hello.']]);
});

test('an exact native ID does not claim an older truncated island that shares a source item ID', () => {
  const prefix = 'x'.repeat(90);
  const truncated = {id:prefix + 'a', name:'Morning', items:[packedLine('greeting', 'Good morning.')]};
  const olderState = mergeIslands([truncated], {}, RIPack.APP.id);
  delete olderState.customIslands[0].packSource;
  assert.notEqual(olderState.customSentences[0].id, 'greeting');

  const exact = {id:prefix, name:'Afternoon', items:[packedLine('greeting', 'Hello.')]};
  const updated = mergeIslands([exact], olderState, RIPack.APP.id);
  assert.equal(updated.added, 1);
  assert.equal(updated.updated, 0);
  assert.deepEqual(Array.from(updated.customIslands, i => i.name), ['Morning', 'Afternoon']);
  assert.deepEqual(Array.from(updated.customSentences, s => s.english), ['Good morning.', 'Hello.']);
});

test('a native re-export of an imported island updates that island by its local ID', () => {
  const state = mergeIslands([{id:'greetings', name:'Greetings', items:[packedLine('greeting', 'Good morning.')]}]);
  const [island] = state.customIslands;
  const [line] = state.customSentences;
  const updated = mergeIslands([{id:island.id, name:'Morning', items:[
    {...packedLine(line.id, 'Hello.'), origin:line.origin}
  ]}], state, RIPack.APP.id);
  assert.equal(updated.added, 0);
  assert.equal(updated.customIslands[0].name, 'Morning');
  assert.deepEqual(updated.customIslands[0].packSource, island.packSource);
  assert.equal(updated.customSentences[0].id, line.id);
  assert.equal(updated.customSentences[0].english, 'Hello.');
});

test('re-import keeps each line ID with its origin and preserves unmentioned lines', () => {
  const morning = packedLine('x'.repeat(100) + 'a', 'Good morning.');
  const afternoon = packedLine('x'.repeat(100) + 'b', 'Good afternoon.');
  const first = {id:'greetings', name:'Greetings', items:[morning, afternoon]};
  const state = mergeIslands([first]);
  // Simulate an island imported before source metadata was recorded.
  delete state.customIslands[0].packSource;
  const updated = mergeIslands([{...first, items:[packedLine(afternoon.id, 'Hello.')]}], state);
  assert.equal(updated.added, 0);
  assert.deepEqual(Array.from(updated.customSentences, s => [s.id, s.english]), [
    [state.customSentences[0].id, 'Good morning.'],
    [state.customSentences[1].id, 'Hello.']
  ]);
});
