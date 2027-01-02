import assert from 'node:assert/strict';
import {spawn} from 'node:child_process';
import {once} from 'node:events';
import {existsSync, globSync} from 'node:fs';
import {mkdir, mkdtemp, readFile, rm, writeFile} from 'node:fs/promises';
import {createServer} from 'node:http';
import {tmpdir} from 'node:os';
import {extname, join, resolve, sep} from 'node:path';
import {setTimeout as delay} from 'node:timers/promises';
import {fileURLToPath} from 'node:url';

const out = process.argv[2];
if (!out) throw Error('Usage: node tools/visual/web.mjs OUTPUT_DIRECTORY');
const browsers = globSync('/ms-playwright/chromium_headless_shell-*/chrome-linux*/headless_shell');
if (browsers.length !== 1 || !existsSync(browsers[0])) {
  console.error('Browser runtime unavailable. Run in the pinned image in tools/visual/web.md.');
  process.exit(2);
}

const web = fileURLToPath(new URL('../../web', import.meta.url));
const types = new Map([
  ['.html', 'text/html'], ['.css', 'text/css'], ['.js', 'text/javascript'],
  ['.woff2', 'font/woff2'], ['.png', 'image/png'], ['.svg', 'image/svg'],
]);
const server = createServer(async (req, res) => {
  try {
    const pathname = decodeURIComponent(new URL(req.url, 'http://localhost').pathname);
    const file = resolve(web, '.' + pathname + (pathname.endsWith('/') ? 'index.html' : ''));
    if (!file.startsWith(web + sep)) throw Error('Outside the web directory');
    const bytes = await readFile(file);
    res.writeHead(200, {'Content-Type': types.get(extname(file)) || 'application/octet-stream'}).end(bytes);
  } catch {
    res.writeHead(404).end();
  }
});

const profile = await mkdtemp(join(tmpdir(), 'shima-gallery-'));
let browser, socket;
const timeout = setTimeout(() => {
  console.error('Timed out capturing the web gallery.');
  browser?.kill();
  process.exit(1);
}, 30_000);

try {
  await mkdir(out, {recursive: true});
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  browser = spawn(browsers[0], [
    '--no-sandbox', '--disable-gpu', '--force-color-profile=srgb', '--lang=en-GB',
    `--user-data-dir=${profile}`, '--remote-debugging-port=0', 'about:blank',
  ], {stdio: ['ignore', 'ignore', 'inherit']});

  let port;
  for (let attempt = 0; attempt < 100 && !port; attempt++) {
    assert.equal(browser.exitCode, null, 'Browser exited during startup');
    const info = await readFile(join(profile, 'DevToolsActivePort'), 'utf8').catch(() => '');
    port = info.split('\n')[0];
    if (!port) await delay(50);
  }
  assert(port, 'Browser did not open its debugging port');
  const tabs = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
  socket = new WebSocket(tabs.find(tab => tab.type === 'page').webSocketDebuggerUrl);
  await once(socket, 'open');
  let sequence = 0;
  const pending = new Map();
  socket.addEventListener('message', event => {
    const reply = JSON.parse(event.data);
    pending.get(reply.id)?.(reply);
    pending.delete(reply.id);
  });
  const send = (method, params = {}) => new Promise((resolveReply, reject) => {
    const id = ++sequence;
    pending.set(id, reply => reply.error ? reject(Error(reply.error.message)) : resolveReply(reply.result));
    socket.send(JSON.stringify({id, method, params}));
  });
  const evaluate = async expression => {
    const reply = await send('Runtime.evaluate', {expression, awaitPromise: true, returnByValue: true});
    assert(!reply.exceptionDetails, reply.exceptionDetails?.exception?.description);
    return reply.result.value;
  };
  const key = async (key, code, windowsVirtualKeyCode, text = '') => {
    const options = {key, code, windowsVirtualKeyCode};
    await send('Input.dispatchKeyEvent', {type: text ? 'keyDown' : 'rawKeyDown', text, ...options});
    await send('Input.dispatchKeyEvent', {type: 'keyUp', ...options});
  };

  await send('Page.enable');
  await send('Emulation.setLocaleOverride', {locale: 'en-GB'});
  await send('Emulation.setTimezoneOverride', {timezoneId: 'Europe/London'});

  const failures = [];
  for (const [size, width, height, deviceScaleFactor] of [
    ['wide', 800, 720, 1],
    ['narrow-2x', 320, 760, 2],
  ]) {
    await send('Emulation.setDeviceMetricsOverride', {width, height, deviceScaleFactor, mobile: false});
    for (const theme of ['light', 'dark']) {
      await send('Emulation.setEmulatedMedia', {features: [
        {name: 'prefers-reduced-motion', value: 'reduce'},
        {name: 'prefers-color-scheme', value: theme},
      ]});
      const loaded = new Promise(resolveLoad => {
        const listener = event => {
          if (JSON.parse(event.data).method !== 'Page.loadEventFired') return;
          socket.removeEventListener('message', listener);
          resolveLoad();
        };
        socket.addEventListener('message', listener);
      });
      await send('Page.navigate', {url: `http://127.0.0.1:${server.address().port}/gallery/?${size}-${theme}`});
      await loaded;
      await evaluate(`(() => {
        const appearance = document.querySelector('#theme');
        if (appearance) {
          appearance.value = '${theme}';
          appearance.dispatchEvent(new Event('change'));
          appearance.focus();
        }
      })()`);
      await key('Tab', 'Tab', 9);
      await key('Tab', 'Tab', 9);
      await key(' ', 'Space', 32, ' ');
      await key('Tab', 'Tab', 9);
      await evaluate('document.fonts.ready.then(() => new Promise(f => requestAnimationFrame(() => requestAnimationFrame(f))))');
      const {data} = await send('Page.captureScreenshot', {format: 'png', captureBeyondViewport: false});
      await writeFile(join(out, `${size}-${theme}.png`), Buffer.from(data, 'base64'));
      console.log(`Captured ${size}-${theme}`);
      const state = await evaluate(`({
        width: document.documentElement.scrollWidth,
        height: document.documentElement.scrollHeight,
        theme: document.body.dataset.theme,
        pinned: document.querySelector('#pin-island')?.getAttribute('aria-pressed') === 'true',
        focus: document.activeElement.id === 'long-action' && document.activeElement.matches(':focus-visible'),
      })`);
      if (state.width > width || state.height > height || state.theme !== theme || !state.pinned || !state.focus) {
        failures.push(`${size}-${theme}: unexpected gallery state ${JSON.stringify(state)}`);
      }
    }
  }
  assert.deepEqual(failures, []);
} finally {
  socket?.close();
  if (browser?.exitCode === null) {
    const exited = once(browser, 'exit');
    browser.kill();
    await exited;
  }
  server.close();
  server.closeAllConnections();
  clearTimeout(timeout);
  await rm(profile, {recursive: true, force: true, maxRetries: 10, retryDelay: 100});
}
