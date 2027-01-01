import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import http from 'node:http';
import os from 'node:os';
import path from 'node:path';
import { after, beforeEach, test } from 'node:test';
import { GooglePlay } from './play.mjs';
import { SpeechCache, Subscribers, Usage, createServer, readConfig } from './server.mjs';

const TOKEN = 'token-of-a-subscriber-1';
const DAY = 86_400_000;
const { privateKey, publicKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048, privateKeyEncoding: { type: 'pkcs8', format: 'pem' }, publicKeyEncoding: { type: 'spki', format: 'pem' } });
const temp = [];
const folder = () => { const d = fs.mkdtempSync(path.join(os.tmpdir(), 'plus-')); temp.push(d); return d; };
const servers = [];
after(async () => {
  await Promise.all(servers.map((s) => new Promise((done) => { s.close(done); s.closeAllConnections(); })));
  temp.forEach((d) => fs.rmSync(d, { recursive: true, force: true }));
});

async function listen(server) {
  servers.push(server);
  await new Promise((done) => server.listen(0, '127.0.0.1', done));
  return `http://127.0.0.1:${server.address().port}`;
}

/** Google Play and the paid services in one fake; [seen] records what they were asked. */
let seen;
let google;
let paid;
const fake = await listen(http.createServer(async (req, res) => {
  let body = '';
  for await (const c of req) body += c;
  seen.push({ path: req.url, method: req.method, auth: req.headers.authorization, body });
  const send = (status, data) => { res.writeHead(status, { 'Content-Type': Buffer.isBuffer(data) ? 'audio/pcm' : 'application/json' }); res.end(Buffer.isBuffer(data) ? data : JSON.stringify(data)); };
  if (req.url === '/token') {
    const [head, claim, signature] = new URLSearchParams(body).get('assertion').split('.');
    assert.ok(crypto.verify('RSA-SHA256', Buffer.from(`${head}.${claim}`), publicKey, Buffer.from(signature, 'base64url')));
    return send(200, { access_token: 'google-access', expires_in: 3600 });
  }
  if (req.url.startsWith('/androidpublisher/')) return send(...google(decodeURIComponent(req.url.split('/').pop())));
  return send(...paid(req.url, JSON.parse(body)));
}));
const asked = (part) => seen.filter((s) => s.path.includes(part));
const subscription = (over = {}) => ({
  subscriptionState: 'SUBSCRIPTION_STATE_ACTIVE',
  lineItems: [{ productId: 'plus', expiryTime: new Date(Date.now() + 20 * DAY).toISOString() }], ...over,
});

beforeEach(() => {
  seen = [];
  google = (token) => (token === TOKEN || token === `${TOKEN}-b` ? [200, subscription()] : [404, {}]);
  paid = (url) => (url === '/v1/audio/speech' ? [200, Buffer.alloc(4800, 1)] : [200, { choices: [{ message: { content: '{"jp":"はい"}' }, finish_reason: 'stop' }], usage: { secret: 1 } }]);
});

const play = () => new GooglePlay({ client_email: 'a@b', private_key: privateKey, token_uri: `${fake}/token` }, 'com.example', 'plus', fake);
const settings = (over = {}) => ({
  dir: folder(), cacheBytes: 1e6,
  text: { url: `${fake}/v1`, key: 'text-key', model: 'small', extra: { reasoning_effort: 'low' } },
  speech: { url: `${fake}/v1`, key: 'speech-key', model: 'tts', voices: { ja: 'aoi', en: 'ann' } },
  limits: { each: { text: 100, speech: 20 }, all: { text: 1000, speech: 1000 } }, ...over,
});
const start = async (config = settings()) => {
  const base = await listen(createServer(config, { play: play() }));
  return (route, body, token = TOKEN) => fetch(base + route, { method: body ? 'POST' : 'GET', headers: token ? { Authorization: `Bearer ${token}` } : {}, body: body && JSON.stringify(body) });
};
const SCHEMA = { type: 'object' };
const ask = (text) => ({ model: 'plus', messages: [{ role: 'user', content: text }] });
const say = (input, over) => ({ input, voice: 'ja', ...over });

test('a subscriber is answered with the owner\'s key and model, and nothing else is passed on', async () => {
  const call = await start();
  const res = await call('/v1/chat/completions', { ...ask('hello'), model: 'most-expensive', max_tokens: 1e9, response_format: { type: 'json_schema', json_schema: { name: 'x', extra: 1, schema: SCHEMA } } });
  assert.equal(res.status, 200);
  assert.deepEqual(await res.json(), { choices: [{ index: 0, message: { role: 'assistant', content: '{"jp":"はい"}' }, finish_reason: 'stop' }] });
  const [sent] = asked('/chat/completions');
  assert.equal(sent.auth, 'Bearer text-key');
  assert.deepEqual(JSON.parse(sent.body), { reasoning_effort: 'low', model: 'small', messages: [{ role: 'user', content: 'hello' }], response_format: { type: 'json_schema', json_schema: { name: 'answer', strict: true, schema: SCHEMA } } });
  const left = await (await call('/v1/allowance')).json();
  assert.equal(left.used.text, 20 + 'hello'.length + JSON.stringify(SCHEMA).length + '{"jp":"はい"}'.length);
  assert.equal(asked('subscriptionsv2').length, 1, 'Google is asked once an hour, not for each request');
});

test('without a subscription nothing is sent to a paid service', async () => {
  const call = await start();
  for (const token of [null, 'short', 'a-token-nobody-has-bought']) assert.equal((await call('/v1/chat/completions', ask('hi'), token)).status, 401);
  assert.equal(asked('/chat/completions').length, 0);
});

test('only a paid and unexpired subscription to this product counts', async () => {
  const past = [{ productId: 'plus', expiryTime: new Date(Date.now() - 1000).toISOString() }];
  const cases = [
    [{ subscriptionState: 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD' }, true], [{ subscriptionState: 'SUBSCRIPTION_STATE_CANCELED' }, true],
    [{ subscriptionState: 'SUBSCRIPTION_STATE_CANCELED', lineItems: past }, false], [{ lineItems: past }, false],
    [{ subscriptionState: 'SUBSCRIPTION_STATE_ON_HOLD' }, false], [{ subscriptionState: 'SUBSCRIPTION_STATE_PENDING' }, false], [{ subscriptionState: 'SUBSCRIPTION_STATE_PAUSED' }, false],
    [{ lineItems: [{ ...subscription().lineItems[0], productId: 'other' }] }, false], [{ lineItems: undefined }, false],
  ];
  for (const [over, ok] of cases) {
    google = () => [200, subscription(over)];
    assert.equal((await play().subscription(TOKEN)).until > 0, ok, JSON.stringify(over));
  }
});

test('an outage of Google Play keeps known subscribers and refuses new ones', async () => {
  let now = Date.now();
  let until = now + 20 * DAY;
  let questions = 0;
  const fakePlay = { subscription: async () => { questions++; if (until === null) throw new Error('down'); return { until }; } };
  const subs = new Subscribers(fakePlay, new Usage(folder(), settings().limits, () => now), () => now);
  assert.ok((await subs.check(TOKEN)).until);
  until = null;
  now += 2 * 3600_000;
  assert.ok((await subs.check(TOKEN)).until, 'two hours later');
  assert.ok((await subs.check(TOKEN)).until);
  assert.equal(questions, 2, 'in an outage Google is not asked at each request');
  await assert.rejects(subs.check('some-other-token-1'), { status: 503 });
  now += DAY;
  await assert.rejects(subs.check(TOKEN), { status: 503 });
  until = 0;
  await assert.rejects(subs.check(TOKEN), { status: 401 });
  until = now + DAY;
  await assert.rejects(subs.check(TOKEN), { status: 401 });
  now += 61_000;
  assert.ok((await subs.check(TOKEN)).until, 'a late payment counts after a minute');
});

test('made-up tokens cannot flood Google Play', async () => {
  let questions = 0;
  const now = Date.now();
  const subs = new Subscribers({ subscription: async () => { questions++; return { until: 0 }; } }, new Usage(folder(), settings().limits), () => now);
  for (let i = 0; i < 1100; i++) await assert.rejects(subs.check(`made-up-token-number-${i}`));
  assert.equal(questions, 1000);
});

test('speech is paid for once, whoever asks', async () => {
  const call = await start();
  const both = await Promise.all([call('/v1/audio/speech', say('おはよう')), call('/v1/audio/speech', say('おはよう'), `${TOKEN}-b`)]);
  assert.deepEqual(both.map((r) => r.status), [200, 200]);
  assert.equal((await both[0].arrayBuffer()).byteLength, 4800);
  assert.equal((await call('/v1/audio/speech', say('おはよう'))).status, 200);
  assert.equal(asked('/audio/speech').length, 1);
  assert.deepEqual(JSON.parse(asked('/audio/speech')[0].body), { model: 'tts', voice: 'aoi', input: 'おはよう', speed: 1, response_format: 'pcm' });
  await call('/v1/audio/speech', say('Good', { voice: 'en', speed: 9 }));
  assert.deepEqual(JSON.parse(asked('/audio/speech')[1].body), { model: 'tts', voice: 'ann', input: 'Good', speed: 2, response_format: 'pcm' });
});

test('the monthly allowance and the total both stop spending', async () => {
  const call = await start();
  assert.equal((await call('/v1/audio/speech', say('あ'.repeat(15)))).status, 200);
  const res = await call('/v1/audio/speech', say('い'.repeat(15)));
  assert.equal(res.status, 402);
  assert.equal((await res.json()).error.code, 'allowance_used');
  assert.equal((await call('/v1/audio/speech', say('あ'.repeat(15)))).status, 200, 'what is already made stays free');
  assert.equal(asked('/audio/speech').length, 1);
  const full = await start(settings({ limits: { each: { text: 100, speech: 20 }, all: { text: 3, speech: 3 } } }));
  assert.equal((await full('/v1/chat/completions', ask('hello'))).status, 503);
});

test('a failed request costs nothing and does not say who failed', async () => {
  const call = await start();
  paid = () => [500, { error: 'secret-company is down' }];
  for (const res of [await call('/v1/chat/completions', ask('hello')), await call('/v1/audio/speech', say('おはよう'))]) {
    assert.equal(res.status, 502);
    assert.doesNotMatch(await res.text(), /secret-company|chat|audio/);
  }
  assert.deepEqual((await (await call('/v1/allowance')).json()).used, { text: 0, speech: 0 });
});

test('counts survive a restart and start again each month; no token is written down', () => {
  const dir = folder();
  let now = Date.UTC(2027, 0, 31);
  const first = new Usage(dir, settings().limits, () => now);
  first.take('u', 'text', 90);
  first.save();
  const second = new Usage(dir, settings().limits, () => now);
  assert.throws(() => second.take('u', 'text', 20), { status: 402 });
  now += DAY;
  second.take('u', 'text', 20);
  assert.equal(second.of('u').text, 20);
  fs.writeFileSync(path.join(dir, 'usage.json'), '{"mon');
  assert.throws(() => new Usage(dir, settings().limits), SyntaxError);
});

test('the speech cache stays under its size and survives a restart', () => {
  const dir = folder();
  const cache = new SpeechCache(dir, 2500);
  cache.put('a', Buffer.alloc(1000)); cache.put('b', Buffer.alloc(1000));
  assert.ok(cache.get('a'));
  cache.put('c', Buffer.alloc(1000));
  assert.equal(cache.get('b'), null, 'the one not used for longest goes');
  const again = new SpeechCache(dir, 2500);
  assert.equal(again.get('a').length, 1000);
  assert.equal(again.total, 2000);
});

test('bad requests are refused before they cost anything', async () => {
  const call = await start();
  const bad = [['/v1/chat/completions', { messages: [] }], ['/v1/chat/completions', { messages: [{ role: 'user', content: '' }, { role: 'user', content: 'x' }] }], ['/v1/chat/completions', { messages: [{ role: 'tool', content: 'x' }] }], ['/v1/chat/completions', { messages: [{ role: 'user', content: [{}] }] }],
    ['/v1/chat/completions', ask('x'.repeat(30_001))], ['/v1/audio/speech', say('')], ['/v1/audio/speech', say('x'.repeat(2001))]];
  for (const [route, body] of bad) assert.equal((await call(route, body)).status, 400, route);
  assert.equal((await call('/v1/audio/speech', say('x'.repeat(70_000)))).status, 413);
  assert.equal((await call('/v1/files', say('x'))).status, 404);
  assert.equal(asked('/v1/').length, 0);
});

test('settings without a spending limit are refused', () => {
  const env = { DATA_DIR: '/x', TEXT_URL: 'https://a/v1/', TEXT_MODEL: 'm', TEXT_EACH_MONTH: '10', TEXT_ALL_MONTH: '20' };
  assert.equal(readConfig(env).text.url, 'https://a/v1');
  assert.throws(() => readConfig({ ...env, TEXT_ALL_MONTH: '' }), /TEXT_ALL_MONTH/);
  assert.throws(() => readConfig({ ...env, TEXT_EACH_MONTH: 'lots' }), /TEXT_EACH_MONTH/);
  for (const quota of ['TEXT_EACH_MONTH', 'TEXT_ALL_MONTH']) {
    for (const value of ['Infinity', '1e309']) {
      assert.throws(() => readConfig({ ...env, [quota]: value }), new RegExp(quota), `${quota}=${value}`);
    }
  }
  assert.throws(() => readConfig({ DATA_DIR: '/x' }), /TEXT_URL/);
});

test('subscribing again moves the counts and ends the old token', async () => {
  const dir = folder();
  const limits = settings().limits;
  const usage = new Usage(dir, limits);
  const links = { [TOKEN]: undefined, 'token-second-time': TOKEN, 'token-third-time': 'token-second-time' };
  const fakePlay = { subscription: async (t) => ({ until: Date.now() + DAY, replaces: links[t] }) };
  const { user } = await new Subscribers(fakePlay, usage).check(TOKEN);
  usage.take(user, 'speech', 15);
  usage.save();
  // The second token was never seen by the server.
  const after = new Usage(dir, limits);
  const subs = new Subscribers(fakePlay, after);
  const third = await subs.check('token-third-time');
  assert.equal(after.of(third.user).speech, 15);
  assert.throws(() => after.take(third.user, 'speech', 10), { status: 402 });
  for (const old of [TOKEN, 'token-second-time']) await assert.rejects(subs.check(old), { status: 401 });
  after.save();
  await assert.rejects(new Subscribers(fakePlay, new Usage(dir, limits)).check(TOKEN), { status: 401 }, 'also after a restart');
});

test('work that was probably paid for is counted, also when its answer is lost', async () => {
  const config = settings({ limits: { each: { text: 20_000, speech: 1000 }, all: { text: 1e6, speech: 1000 } } });
  const call = await start(config);
  paid = () => [200, Buffer.from('{"choices": the learner wrote this')];
  const errors = [];
  const { error } = console;
  console.error = (line) => errors.push(line);
  try {
    for (const res of [await call('/v1/chat/completions', ask('hello')), await call('/v1/audio/speech', say('おはよう'))]) assert.equal(res.status, 504);
  } finally { console.error = error; }
  assert.deepEqual((await (await call('/v1/allowance')).json()).used, { text: 10_025, speech: 4 });
  assert.doesNotMatch(errors.join(), /learner/, 'logs hold no text');
});

test('a full disk stops the spending, not the server', async () => {
  const config = settings();
  const usage = new Usage(config.dir, config.limits);
  const cache = new SpeechCache(config.dir, 1e6);
  const base = await listen(createServer(config, { play: play(), usage, cache }));
  const speak = (text) => fetch(`${base}/v1/audio/speech`, { method: 'POST', headers: { Authorization: `Bearer ${TOKEN}` }, body: JSON.stringify(say(text)) });
  const { error } = console;
  console.error = () => {};
  try {
    fs.rmSync(path.join(config.dir, 'speech'), { recursive: true });
    const res = await speak('はい');
    assert.equal((await res.arrayBuffer()).byteLength, 4800, 'audio that cannot be kept is still played');
    fs.mkdirSync(path.join(config.dir, 'usage.json.part'));
    usage.save();
    assert.equal((await speak('いいえ')).status, 503);
    fs.rmdirSync(path.join(config.dir, 'usage.json.part'));
    usage.save();
    assert.equal((await speak('いいえ')).status, 200);
  } finally { console.error = error; }
});

test('characters given back after midnight do not make the new month larger', () => {
  let now = Date.UTC(2027, 0, 31, 23, 59);
  const usage = new Usage(folder(), settings().limits, () => now);
  const giveBack = usage.take('u', 'text', 50);
  now += 120_000;
  giveBack();
  assert.equal(usage.of('u').text, 0);
  assert.equal(usage.data.all.text, 0);
});

test('a reader that does not read keeps its place in the queue', async () => {
  paid = () => [200, Buffer.alloc(30_000_000)];
  const config = settings({ limits: { each: { text: 100, speech: 1000 }, all: { text: 100, speech: 1000 } }, cacheBytes: 1e9 });
  const base = await listen(createServer(config, { play: play() }));
  const headers = { Authorization: `Bearer ${TOKEN}` };
  const open = (text) => new Promise((done) => {
    const req = http.request(`${base}/v1/audio/speech`, { method: 'POST', headers, agent: false }, (res) => { res.pause(); res.on('error', () => {}); done([req, res.statusCode]); });
    req.on('error', () => {});
    req.end(JSON.stringify(say(text)));
  });
  const slow = [await open('一'), await open('二'), await open('三')];
  assert.deepEqual(slow.map((s) => s[1]), [200, 200, 200]);
  assert.equal((await open('四'))[1], 429);
  slow.forEach(([req]) => req.destroy());
  await new Promise((done) => setTimeout(done, 100));
  assert.equal((await fetch(`${base}/v1/audio/speech`, { method: 'POST', headers, body: JSON.stringify(say('五')) })).status, 200);
});
