/**
 * Shima Sanpo Plus: lets subscribers use the owner's AI and voice accounts, inside limits.
 *
 * It speaks the OpenAI interface, so the app treats it like any other service. The key is the
 * purchase token of the subscription, which only Google Play and the subscriber's phone have.
 * No accounts, no names and no text are stored: only monthly counts under a hash of the token,
 * and spoken audio under a hash of what was said. See README.md for the settings.
 */
import crypto from 'node:crypto';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { GooglePlay } from './play.mjs';

const CHECK_AGAIN_MS = 60 * 60_000;
/** After a refusal (a slow payment can still arrive) or an outage, Google is asked again this soon. */
const SOON_MS = 60_000;
/** How long a known subscriber is still served while Google Play does not answer. */
const OUTAGE_MS = 24 * 60 * 60_000;
/** For everyone together; Google allows 3,000 questions a minute. The proxy limits each address (README.md). */
const NEW_TOKENS_A_MINUTE = 1000;
const AT_ONCE = 3;
const MAX_BODY = 64 * 1024;
const MAX_TEXT = 30_000;
const MAX_SPEECH = 2_000;
/** Services also charge for the wrapping of each message. */
const EACH_MESSAGE = 20;
/** Counted for an answer that broke off or came too late: the service has probably charged for it. */
const LOST_ANSWER = 10_000;

const sha = (text) => crypto.createHash('sha256').update(text).digest('hex');
const userOf = (token) => sha(token).slice(0, 32);

class Refusal extends Error {
  constructor(status, code, message) { super(message); Object.assign(this, { status, code }); }
}

/** Monthly counts of characters, for each subscriber and for everyone together. Kept in one small file. */
export class Usage {
  constructor(dir, limits, now = Date.now) {
    Object.assign(this, { file: path.join(dir, 'usage.json'), limits, now });
    try { this.data = JSON.parse(fs.readFileSync(this.file, 'utf8')); } catch (e) {
      if (e.code !== 'ENOENT') throw e; // a damaged count must not become a free month
      this.data = { month: '', replaced: {} };
    }
    this.#month();
  }

  #month() {
    const month = new Date(this.now()).toISOString().slice(0, 7);
    if (this.data.month !== month) this.data = { month, all: { text: 0, speech: 0 }, each: {}, replaced: this.data.replaced };
  }

  of(user) { this.#month(); return this.data.each[user] ?? { text: 0, speech: 0 }; }
  knows(user) { return user in this.data.each; }
  isReplaced(user) { return user in this.data.replaced; }

  /** Subscribing again is no way to a second allowance: the counts move to the new token and the old one ends. */
  replace(old, user) {
    this.#month();
    const { text, speech } = this.of(old);
    const mine = (this.data.each[user] ??= { text: 0, speech: 0 });
    mine.text += text;
    mine.speech += speech;
    delete this.data.each[old];
    this.data.replaced[old] = true;
    this.#saveSoon(1000);
  }

  /** Counts [n] characters before they are paid for, or refuses. The returned function gives them back. */
  take(user, kind, n) {
    this.#month();
    if (this.broken) throw new Refusal(503, 'not_counting', 'The counts cannot be saved, so nothing is spent.');
    const mine = (this.data.each[user] ??= { text: 0, speech: 0 });
    if (mine[kind] + n > this.limits.each[kind]) throw new Refusal(402, 'allowance_used', 'The allowance of this month is used up.');
    if (this.data.all[kind] + n > this.limits.all[kind]) throw new Refusal(503, 'service_full', 'The service has reached its limit for this month.');
    this.add(user, kind, n);
    const month = this.data.month;
    return () => { this.#month(); if (this.data.month === month) this.add(user, kind, -n); };
  }

  add(user, kind, n) {
    this.#month();
    (this.data.each[user] ??= { text: 0, speech: 0 })[kind] += n;
    this.data.all[kind] += n;
    this.#saveSoon(1000);
  }

  #saveSoon(ms) { this.timer ??= setTimeout(() => this.save(), ms).unref(); }

  save() {
    clearTimeout(this.timer);
    this.timer = undefined;
    try {
      fs.writeFileSync(`${this.file}.part`, JSON.stringify(this.data));
      fs.renameSync(`${this.file}.part`, this.file);
      this.broken = false;
    } catch (e) {
      console.error(`counts not saved: ${e.code}`);
      this.broken = true;
      this.#saveSoon(10_000);
    }
  }
}

/** Audio that was already paid for once. The oldest goes first when [maxBytes] is reached. */
export class SpeechCache {
  constructor(dir, maxBytes) {
    this.dir = path.join(dir, 'speech');
    this.maxBytes = maxBytes;
    fs.mkdirSync(this.dir, { recursive: true });
    const names = fs.readdirSync(this.dir);
    names.filter((n) => n.endsWith('.part')).forEach((n) => fs.rmSync(path.join(this.dir, n), { force: true }));
    const files = names.filter((n) => !n.endsWith('.part')).map((name) => ({ name, stat: fs.statSync(path.join(this.dir, name)) }));
    files.sort((a, b) => a.stat.mtimeMs - b.stat.mtimeMs);
    this.sizes = new Map(files.map((f) => [f.name, f.stat.size]));
    this.total = files.reduce((n, f) => n + f.stat.size, 0);
  }

  get(key) {
    const size = this.sizes.get(key);
    if (size === undefined) return null;
    this.sizes.delete(key); // to the back of the queue
    this.sizes.set(key, size);
    try { return fs.readFileSync(path.join(this.dir, key)); } catch { this.sizes.delete(key); this.total -= size; return null; }
  }

  put(key, audio) {
    const part = path.join(this.dir, `${key}.part`);
    try {
      fs.writeFileSync(part, audio);
      fs.renameSync(part, path.join(this.dir, key));
    } catch (e) { // the learner still gets the audio
      console.error(`audio not kept: ${e.code}`);
      fs.rmSync(part, { force: true });
      return;
    }
    this.total += audio.length - (this.sizes.get(key) ?? 0);
    this.sizes.set(key, audio.length);
    for (const [old, size] of this.sizes) {
      if (this.total <= this.maxBytes) break;
      this.sizes.delete(old);
      this.total -= size;
      fs.rmSync(path.join(this.dir, old), { force: true });
    }
  }
}

/** Turns a purchase token into a subscriber, asking Google Play at most once an hour for each. */
export class Subscribers {
  #known = new Map();
  #asking = new Map();
  #minute = { start: 0, count: 0 };

  constructor(play, usage, now = Date.now) { Object.assign(this, { play, usage, now }); }

  async check(token) {
    const user = userOf(token);
    if (this.usage.isReplaced(user)) return this.#answer(user, { until: 0 });
    const known = this.#known.get(user);
    if (known?.askAgain > this.now()) return this.#answer(user, known);
    // Requests at the same moment share one question.
    if (!this.#asking.has(user)) this.#asking.set(user, this.#ask(user, token, known).finally(() => this.#asking.delete(user)));
    return this.#answer(user, await this.#asking.get(user));
  }

  #answer(user, { until }) {
    if (!until) throw new Refusal(401, 'not_subscribed', 'There is no active subscription for this key.');
    return { user, until };
  }

  async #ask(user, token, known) {
    // Made-up tokens must not use up the questions Google allows.
    if (!known?.until && !this.usage.knows(user)) {
      const minute = Math.floor(this.now() / 60_000);
      if (this.#minute.start !== minute) this.#minute = { start: minute, count: 0 };
      if (++this.#minute.count > NEW_TOKENS_A_MINUTE) throw new Refusal(429, 'busy', 'Too many new subscribers at once. Try again in a minute.');
    }
    try {
      const { until, replaces } = await this.play.subscription(token);
      const old = [];
      for (let next = until && replaces; next && old.length < 10 && !this.usage.isReplaced(userOf(next));) {
        old.push(userOf(next));
        next = (await this.play.subscription(next)).replaces;
      }
      old.forEach((o) => this.usage.replace(o, user));
      const checked = this.now();
      const entry = { until, checked, askAgain: until ? Math.min(until, checked + CHECK_AGAIN_MS) : checked + SOON_MS };
      if (this.#known.size > 50_000) this.#known.clear();
      this.#known.set(user, entry);
      return entry;
    } catch (e) {
      console.error(`subscription check failed: ${e.name === 'Error' ? e.message : e.name}`);
      if (known?.until && known.checked + OUTAGE_MS > this.now()) {
        known.askAgain = this.now() + SOON_MS;
        return known;
      }
      throw new Refusal(503, 'play_unavailable', 'Google Play could not be asked about the subscription.');
    }
  }
}

export function createServer(config, { play, usage = new Usage(config.dir, config.limits), cache = new SpeechCache(config.dir, config.cacheBytes) }) {
  const subscribers = new Subscribers(play, usage);
  const busy = new Map();
  const speaking = new Map();

  /** 502: the service did nothing, so the characters are given back. 504: it has probably charged for them. */
  async function upstream({ url, key }, route, body, read) {
    const res = await fetch(`${url}${route}`, {
      method: 'POST', signal: AbortSignal.timeout(80_000), body: JSON.stringify(body),
      headers: { 'Content-Type': 'application/json', ...(key && { Authorization: `Bearer ${key}` }) },
    }).catch((e) => { throw new Refusal(e.name === 'TimeoutError' ? 504 : 502, 'no_answer', `${route}: ${e.name}`); });
    if (!res.ok) { res.body?.cancel().catch(() => {}); throw new Refusal(502, 'no_answer', `${route}: status ${res.status}`); }
    try { return await read(res); } catch (e) { throw new Refusal(504, 'no_answer', `${route}: unusable answer (${e.name})`); }
  }

  async function chat(user, body) {
    if (!config.text) throw new Refusal(404, 'not_offered', 'This server offers no text.');
    const messages = Array.isArray(body.messages) ? body.messages : [];
    const fine = messages.length > 0 && messages.length <= 40 && messages.every((m) => ['system', 'user', 'assistant'].includes(m?.role) && typeof m.content === 'string' && m.content);
    // The shape of the answer is read by the model too, so it counts like the messages.
    const schema = body.response_format?.json_schema?.schema;
    const size = fine ? messages.reduce((n, m) => n + m.content.length + EACH_MESSAGE, schema ? JSON.stringify(schema).length : 0) : 0;
    if (!size || size > MAX_TEXT) throw new Refusal(400, 'bad_request', 'Send between 1 and 30,000 characters of messages.');
    const giveBack = usage.take(user, 'text', size);
    let answer;
    try {
      answer = await upstream(config.text, '/chat/completions', {
        ...config.text.extra, model: config.text.model, messages: messages.map(({ role, content }) => ({ role, content })),
        ...(schema && { response_format: { type: 'json_schema', json_schema: { name: 'answer', strict: true, schema } } }),
      }, async (res) => {
        const choice = (await res.json()).choices?.[0];
        return { content: String(choice?.message?.content ?? ''), finish: String(choice?.finish_reason ?? 'stop') };
      });
    } catch (e) {
      if (e.status === 502) giveBack(); else usage.add(user, 'text', LOST_ANSWER);
      throw e;
    }
    usage.add(user, 'text', answer.content.length);
    return { choices: [{ index: 0, message: { role: 'assistant', content: answer.content }, finish_reason: answer.finish }] };
  }

  async function speech(user, body) {
    if (!config.speech) throw new Refusal(404, 'not_offered', 'This server offers no voice.');
    const input = typeof body.input === 'string' ? body.input.trim() : '';
    if (!input || input.length > MAX_SPEECH) throw new Refusal(400, 'bad_request', 'Send between 1 and 2,000 characters to speak.');
    const voice = config.speech.voices[body.voice === 'en' ? 'en' : 'ja'];
    const speed = Math.min(2, Math.max(0.5, Math.round((Number(body.speed) || 1) * 100) / 100));
    const key = sha(JSON.stringify([config.speech.url, config.speech.model, voice, speed, input]));
    const cached = cache.get(key);
    if (cached) return cached;
    // A second request for the same words waits for the first instead of paying again.
    if (speaking.has(key)) return speaking.get(key);
    const giveBack = usage.take(user, 'speech', input.length);
    speaking.set(key, (async () => {
      try {
        const audio = await upstream(config.speech, '/audio/speech', { model: config.speech.model, voice, input, speed, response_format: 'pcm' }, async (res) => {
          const bytes = Buffer.from(await res.arrayBuffer());
          if (bytes.length < 1000 || res.headers.get('content-type')?.includes('json')) throw new Error('no audio');
          return bytes;
        });
        cache.put(key, audio);
        return audio;
      } catch (e) { if (e.status === 502) giveBack(); throw e; }
    })().finally(() => speaking.delete(key)));
    return speaking.get(key);
  }

  async function read(req) {
    const chunks = [];
    let size = 0;
    for await (const chunk of req) {
      size += chunk.length;
      if (size > MAX_BODY) throw new Refusal(413, 'too_large', 'The request is too large.');
      chunks.push(chunk);
    }
    let body = null;
    try { body = JSON.parse(Buffer.concat(chunks).toString('utf8')); } catch { /* refused below */ }
    if (!body || typeof body !== 'object') throw new Refusal(400, 'bad_request', 'Send JSON.');
    return body;
  }

  async function answer(req, res) {
    const route = `${req.method} ${req.url.split('?')[0]}`;
    if (route === 'GET /healthz') return { ok: true };
    const token = /^Bearer ([A-Za-z0-9._-]{16,1000})$/.exec(req.headers.authorization ?? '')?.[1];
    if (!token) throw new Refusal(401, 'not_subscribed', 'Send the purchase token as the key.');
    const { user, until } = await subscribers.check(token);
    if (route === 'GET /v1/allowance') return { until, used: usage.of(user), limit: config.limits.each };
    const work = { 'POST /v1/chat/completions': chat, 'POST /v1/audio/speech': speech }[route];
    if (!work) throw new Refusal(404, 'not_found', 'There is nothing here.');
    if ((busy.get(user) ?? 0) >= AT_ONCE) throw new Refusal(429, 'busy', 'Wait for your other requests to finish.');
    if (res.destroyed) return null;
    busy.set(user, (busy.get(user) ?? 0) + 1);
    // Until the reply has left, so that slow readers cannot fill the memory.
    res.once('close', () => { if (busy.get(user) === 1) busy.delete(user); else busy.set(user, busy.get(user) - 1); });
    return work(user, await read(req));
  }

  const server = http.createServer(async (req, res) => {
    let status = 200;
    let body;
    try { body = await answer(req, res); } catch (e) {
      const known = e instanceof Refusal;
      status = known ? e.status : 500;
      // The reason can name the company behind the service, so it goes to the log only. The message of an
      // unexpected error can quote what a learner wrote, so only its place is logged.
      if (status >= 500) console.error(`${status} ${known ? `${e.code} ${e.message}` : `${e.name} ${e.stack?.split('\n').find((l) => /^\s+at /.test(l))?.trim()}`}`);
      body = { error: { code: known ? e.code : 'internal', message: status === 502 || status === 504 || !known ? 'The service had a problem. Try again later.' : e.message } };
    }
    if (res.destroyed) return;
    const bytes = Buffer.isBuffer(body) ? body : Buffer.from(JSON.stringify(body));
    res.writeHead(status, {
      'Content-Type': Buffer.isBuffer(body) ? 'audio/pcm' : 'application/json', 'Content-Length': bytes.length, 'Cache-Control': 'no-store',
      ...(status === 413 && { Connection: 'close' }),
    });
    res.end(bytes);
  });
  server.requestTimeout = 30_000;
  server.timeout = 120_000; // longer than the slowest answer; ends readers that stopped reading
  server.on('close', () => usage.save());
  return server;
}

/** Reads the settings; every price limit must be set on purpose. */
export function readConfig(env) {
  const need = (name) => env[name] || (() => { throw new Error(`${name} is not set`); })();
  const count = (name) => {
    const n = Number(need(name));
    if (!Number.isFinite(n) || n <= 0) throw new Error(`${name} must be a finite number above 0`);
    return n;
  };
  const service = (name) => {
    const url = env[`${name}_URL`]?.replace(/\/+$/, '');
    return url ? { url, key: env[`${name}_KEY`] ?? '', model: need(`${name}_MODEL`) } : null;
  };
  const text = service('TEXT');
  const speech = service('SPEECH');
  if (!text && !speech) throw new Error('Set TEXT_URL, SPEECH_URL or both');
  if (text) text.extra = JSON.parse(env.TEXT_EXTRA || '{}');
  if (speech) speech.voices = { ja: need('SPEECH_VOICE_JA'), en: need('SPEECH_VOICE_EN') };
  const limit = (scope) => ({ text: text ? count(`TEXT_${scope}`) : 0, speech: speech ? count(`SPEECH_${scope}`) : 0 });
  return {
    dir: need('DATA_DIR'), text, speech, limits: { each: limit('EACH_MONTH'), all: limit('ALL_MONTH') },
    cacheBytes: Number(env.CACHE_MB || 8000) * 1e6, host: env.HOST || '127.0.0.1', port: Number(env.PORT || 8787),
  };
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) {
  const config = readConfig(process.env);
  fs.mkdirSync(config.dir, { recursive: true, mode: 0o700 });
  const account = JSON.parse(fs.readFileSync(process.env.PLAY_SERVICE_ACCOUNT ?? '', 'utf8'));
  const play = new GooglePlay(account, 'com.elgansayer.shimasanpo', 'plus');
  const server = createServer(config, { play });
  server.listen(config.port, config.host, () => console.log(`Shima Sanpo Plus on http://${config.host}:${config.port}`));
  for (const signal of ['SIGINT', 'SIGTERM']) process.on(signal, () => { server.close(() => process.exit(0)); setTimeout(() => process.exit(0), 5000).unref(); });
}
