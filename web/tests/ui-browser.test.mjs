import assert from 'node:assert/strict';
import {spawn, spawnSync} from 'node:child_process';
import {once} from 'node:events';
import {cp, mkdir, mkdtemp, readFile, rm, writeFile} from 'node:fs/promises';
import {createServer} from 'node:http';
import {homedir} from 'node:os';
import path from 'node:path';
import test from 'node:test';
import {setTimeout as delay} from 'node:timers/promises';
import {fileURLToPath} from 'node:url';
import {japanese} from '../../spec/courses/japanese.mjs';

const web = fileURLToPath(new URL('..', import.meta.url));
const chrome = spawnSync('which', ['google-chrome'], {encoding:'utf8'}).stdout?.trim();
const baseline = process.env.RI_UI_BASE_DIST;
const capture = process.env.RI_UI_CAPTURE;
const appPath = '/nested/app/';
const media = new Map([['.html','text/html'],['.js','text/javascript'],['.json','application/json'],['.css','text/css'],['.gz','application/gzip']]);

async function poll(check, label) {
  for (let i = 0; i < 120; i++) {
    const value = await check();
    if (value) return value;
    await delay(50);
  }
  assert.fail('Timed out waiting for ' + label);
}

async function connect(browser, profile) {
  const portFile = path.join(profile, 'DevToolsActivePort');
  const port = await poll(async () => {
    assert.equal(browser.exitCode, null, 'Chrome exited during startup');
    return (await readFile(portFile, 'utf8').catch(() => '')).split('\n')[0];
  }, 'Chrome debugging port');
  const target = await (await fetch(`http://127.0.0.1:${port}/json/new?about:blank`, {method:'PUT'})).json();
  const socket = new WebSocket(target.webSocketDebuggerUrl);
  await once(socket, 'open');
  const pending = new Map(), listeners = new Map();
  let sequence = 0;
  socket.addEventListener('message', event => {
    const data = JSON.parse(event.data);
    pending.get(data.id)?.(data);
    if (data.id) pending.delete(data.id);
    if (listeners.has(data.method)) {
      listeners.get(data.method)(data.params);
      listeners.delete(data.method);
    }
  });
  const send = (method, params = {}) => new Promise((resolve, reject) => {
    const id = ++sequence;
    pending.set(id, data => data.error ? reject(Error(data.error.message)) : resolve(data.result));
    socket.send(JSON.stringify({id, method, params}));
  });
  const evaluate = async expression => {
    const reply = await send('Runtime.evaluate', {expression, awaitPromise:true, returnByValue:true});
    assert(!reply.exceptionDetails, `${expression}\n${reply.exceptionDetails?.exception?.description}`);
    return reply.result.value;
  };
  const navigate = async url => {
    const loaded = new Promise(resolve => listeners.set('Page.loadEventFired', resolve));
    await send('Page.navigate', {url});
    await loaded;
  };
  await send('Page.enable');
  return {socket, send, evaluate, navigate};
}

function contrast(first, second) {
  const luminance = colour => colour.match(/\d+/g).slice(0,3).map(n => {
    const channel = Number(n) / 255;
    return channel <= .04045 ? channel / 12.92 : ((channel + .055) / 1.055) ** 2.4;
  }).reduce((total, channel, i) => total + channel * [.2126,.7152,.0722][i], 0);
  const a = luminance(first), b = luminance(second);
  return (Math.max(a,b) + .05) / (Math.min(a,b) + .05);
}

test('Japanese Islands actions, tags and their gallery in Chrome', {skip:!chrome, timeout:60_000}, async () => {
  const cache = path.join(process.env.XDG_CACHE_HOME || path.join(homedir(), '.cache'), 'shima-browser-test');
  await mkdir(cache, {recursive:true});
  const run = await mkdtemp(path.join(cache, 'ui-'));
  let browser, session, server;
  try {
    const dist = baseline ?? path.join(run, 'web/dist');
    if (!baseline) {
      await cp(web, path.join(run, 'web'), {recursive:true, filter:source => !source.startsWith(path.join(web, 'dist'))});
      await cp(path.join(web, '../dictionary'), path.join(run, 'dictionary'), {recursive:true});
      const build = spawnSync(process.execPath, [path.join(run, 'web/build.mjs')], {encoding:'utf8'});
      assert.equal(build.status, 0, build.stderr);
    }
    const payload = japanese();
    server = createServer(async (request, response) => {
      try {
        const {pathname} = new URL(request.url, 'http://localhost');
        if (pathname === '/fixture/ja.json') {
          response.writeHead(200, {'Content-Type':'application/json'}).end(payload);
          return;
        }
        const folder = pathname.startsWith(appPath) ? dist : web;
        const relative = folder === dist ? pathname.slice(appPath.length) : pathname.slice(1);
        const file = path.resolve(folder, relative.endsWith('/') || !relative ? relative + 'index.html' : relative);
        if (!file.startsWith(path.resolve(folder) + path.sep) || folder === web && !/^\/(?:gallery|src)\//.test(pathname)) throw Error('unexpected path');
        const bytes = await readFile(file);
        response.writeHead(200, {'Content-Type':media.get(path.extname(file)) || 'text/plain'}).end(bytes);
      } catch {
        response.writeHead(404).end();
      }
    });
    server.listen(0, '127.0.0.1');
    await once(server, 'listening');
    const origin = `http://127.0.0.1:${server.address().port}`;
    const profile = path.join(run, 'profile');
    browser = spawn(chrome, ['--headless=new','--disable-gpu','--lang=en-GB','--remote-debugging-port=0',`--user-data-dir=${profile}`,'about:blank'], {stdio:'ignore'});
    session = await connect(browser, profile);
    const {send, evaluate, navigate} = session;
    const at = selector => `document.querySelector(${JSON.stringify(selector)})`;
    const wait = expression => poll(() => evaluate(expression), expression);
    const click = selector => evaluate(`${at(selector)}.click()`);
    const focus = selector => evaluate(`${at(selector)}.focus()`);
    const key = async (name, code, number) => {
      const options = {key:name, code, windowsVirtualKeyCode:number};
      const text = name === 'Enter' ? '\r' : name === ' ' ? ' ' : '';
      await send('Input.dispatchKeyEvent', {type:text ? 'keyDown' : 'rawKeyDown', text, ...options});
      await send('Input.dispatchKeyEvent', {type:'keyUp', ...options});
    };
    const viewport = (width,height,deviceScaleFactor = 1) => send('Emulation.setDeviceMetricsOverride', {width,height,deviceScaleFactor,mobile:false});
    const shot = async name => {
      if (!capture) return;
      await evaluate('document.fonts.ready.then(() => true)');
      await mkdir(capture, {recursive:true});
      const {data} = await send('Page.captureScreenshot', {format:'png'});
      await writeFile(path.join(capture, name + '.png'), Buffer.from(data, 'base64'));
    };
    const noOverflow = async () => assert(await evaluate('document.documentElement.scrollWidth <= innerWidth'));
    await send('Emulation.setLocaleOverride', {locale:'en-GB'});
    await send('Emulation.setTimezoneOverride', {timezoneId:'Europe/London'});
    await send('Emulation.setEmulatedMedia', {features:[{name:'prefers-reduced-motion',value:'reduce'}]});
    await viewport(1280, 900);
    await navigate(origin + appPath);
    await wait("document.querySelector('#library')?.dataset.ready === 'true'");
    await evaluate(`(async () => {
      const payload = await (await fetch('/fixture/ja.json')).json();
      const course = {id:'ja',language:'ja',title:'Japanese',capabilities:[]};
      await new Promise((resolve,reject) => {
        const request = indexedDB.open('shima-library',3);
        request.onerror = () => reject(request.error);
        request.onsuccess = () => {
          const transaction = request.result.transaction('courses','readwrite');
          transaction.objectStore('courses').put({course,payload},'ja');
          transaction.oncomplete = resolve;
          transaction.onabort = () => reject(transaction.error);
          request.result.close();
        };
      });
      localStorage.setItem('renshuu-islands-v1',JSON.stringify({version:1,tab:'islands',settings:{autoAudio:false}}));
      if (document.querySelector('#library').dataset.studyLanguage !== undefined) {
        localStorage.setItem('islands:learn','ja');
        localStorage.setItem('islands:appearance','dark');
      }
      await navigator.serviceWorker.ready;
    })()`);
    const japaneseButton = `document.querySelector('[data-course-entry="islands"]') ??
      [...document.querySelectorAll('#library button')].find(button => button.textContent === 'Japanese · JLPT and kanji')`;
    const courseVisible = "document.querySelector('#app')?.hidden === false && !!document.querySelector('#app :is(.ri-course-top,#topbar)')";
    const openJapanese = async () => {
      await wait(`(${courseVisible}) || !!(${japaneseButton})`);
      if (!await evaluate(courseVisible)) {
        await evaluate(`(${japaneseButton}).click()`);
        await wait(courseVisible);
      }
    };
    const sharedNavigation = ".ri-course-nav";
    const setTheme = async theme => {
      if (await evaluate(`!!${at(sharedNavigation)}`)) {
        await click('.ri-course-nav [data-page="settings"]');
        const appearance = '[data-settings-group="reading"] select';
        await evaluate(`(() => {
          const setting = ${at(appearance)};
          setting.value = ${JSON.stringify(theme)};
          setting.dispatchEvent(new Event('change', {bubbles:true}));
        })()`);
        await click('.ri-course-nav [data-page="islands"]');
        await click('.ri-course-home [data-action="hub"][data-mode="personal"]');
      } else {
        await click('[data-action="settings"]');
        await click('[data-setting="dark"]');
        await key('Escape', 'Escape', 27);
      }
    };
    const manual = '.island-toolbar [data-modal="manual"]';
    const builder = '.island-toolbar [data-modal="builder"]';
    await navigate(origin + appPath);
    await openJapanese();
    if (await evaluate(`!!${at(sharedNavigation)}`)) {
      await click('.ri-course-home [data-action="hub"][data-mode="personal"]');
    }
    await wait(`!!${at(manual)}`);
    await shot('wide-dark');
    if (!baseline) {
      const selector = '[data-action="import-pack"]';
      const fixture = {format:'island-pack',version:1,language:'ja',app:{id:'test-writer',name:'Test Writer'},
        islands:[{id:'quota',name:'Quota fixture',items:[{id:'line',kind:'sentence',kana:'とり が います。',
          translation:{en:'There is a bird.'},extra:{'test-writer':{hint:'x'.repeat(500)}}}]}]};
      const original = await evaluate("localStorage.getItem('renshuu-islands-v1')");
      // Fill real browser storage up to quota and simulate one selected pack file.
      const filled = await evaluate(`(() => {
        let size=262144, index=0;
        while(size>=1 && index<256) {
          try { localStorage.setItem('test-quota-'+index,'x'.repeat(size)); index++; }
          catch(error) { if(error.name!=='QuotaExceededError')throw error; size=Math.floor(size/2); }
        }
        const click=HTMLInputElement.prototype.click;
        HTMLInputElement.prototype.click=function(){
          HTMLInputElement.prototype.click=click;
          const files=new DataTransfer();
          files.items.add(new File([${JSON.stringify(JSON.stringify(fixture))}],'quota.json',{type:'application/json'}));
          this.files=files.files;
          this.dispatchEvent(new Event('change'));
        };
        return index;
      })()`);
      assert(filled>0);
      await click(selector);
      await wait("document.querySelector('#toast.visible')?.textContent === 'This island pack could not be saved on this device. Nothing was changed.'");
      assert.equal(await evaluate("localStorage.getItem('renshuu-islands-v1')"),original);
      assert(!await evaluate("document.querySelector('#app').textContent.includes('Quota fixture')"));
      await evaluate(`for(let i=0;i<${filled};i++)localStorage.removeItem('test-quota-'+i)`);
    }
    if (!baseline) {
      const {root} = await send('DOM.getDocument');
      const {nodeId} = await send('DOM.querySelector', {nodeId:root.nodeId,selector:manual});
      const {nodes:[action]} = await send('Accessibility.getPartialAXTree', {nodeId,fetchRelatives:false});
      assert.equal(action.role.value, 'button');
      assert.equal(action.name.value, 'Add sentence');
    }
    const pressed = '[data-action="hub"][data-mode="personal"]';
    assert.equal(await evaluate(`${at(pressed)}.getAttribute('aria-pressed')`), 'true');
    await focus('#island-search');
    await key('Tab', 'Tab', 9);
    assert(await evaluate(`document.activeElement === ${at(manual)}`));
    await key('Tab', 'Tab', 9);
    assert(await evaluate(`document.activeElement === ${at(builder)}`));
    assert(await evaluate(`${at(builder)}.matches(':focus-visible')`));
    assert.equal(await evaluate("getComputedStyle(document.activeElement).outlineWidth"), '3px');
    await key('Enter', 'Enter', 13);
    await wait("!!document.querySelector('#overlay [role=dialog]')?.contains(document.activeElement)");
    assert.equal(await evaluate('document.activeElement.getAttribute("aria-label")'), 'Close island builder');
    await key('Escape', 'Escape', 27);
    await wait("!document.querySelector('#overlay [role=dialog]')");
    assert(await evaluate(`document.activeElement === ${baseline ? 'document.body' : at(builder)}`));

    await setTheme('light');
    assert.equal(await evaluate('document.body.dataset.theme'), 'light');
    const layoutMetrics = () => evaluate('[innerWidth, innerHeight, devicePixelRatio]');
    const actionLabelPixels = () => evaluate(`parseFloat(getComputedStyle(${at(manual)}).fontSize) * devicePixelRatio`);
    assert.deepEqual(await layoutMetrics(), [1280, 900, 1]);
    const wideLabelPixels = await actionLabelPixels();
    await shot('wide-light');
    await viewport(390, 844);
    await noOverflow();
    await shot('narrow-light');
    // At 200%, the same physical window contains half as many CSS pixels in each dimension.
    await viewport(640, 450, 2);
    assert.deepEqual(await layoutMetrics(), [640, 450, 2]);
    assert.equal(await actionLabelPixels(), wideLabelPixels * 2);
    assert(await evaluate(`Array.from(document.querySelectorAll('.island-toolbar button')).every(button => {
      const control = button.getBoundingClientRect();
      const range = document.createRange();
      range.selectNodeContents(button.lastChild);
      const label = range.getBoundingClientRect();
      return label.width > 0 && label.left >= control.left && label.right <= control.right
        && label.top >= control.top && label.bottom <= control.bottom
        && control.right <= innerWidth && control.bottom <= innerHeight;
    })`));
    await noOverflow();
    await shot('zoom-light');
    await viewport(390, 844);
    await setTheme('dark');
    await click('[data-action="hub-more"]');
    await click('[data-action="hub"][data-mode="jlpt"]');
    await wait("document.querySelector('main h1')?.innerText === 'Extra practice'");
    const tag = '.island-meta span:first-child';
    assert.deepEqual(await evaluate(`[...document.querySelectorAll('${tag}')].map(element => element.textContent)`), ['N5','N4']);
    if (!baseline) {
      assert(await evaluate(`${at(tag)}.matches('span.ri-tag') && ${at(manual)}.matches('button.ri-action[type=button]')`));
      assert.equal(await evaluate(`getComputedStyle(${at(manual)}).columnGap`), '8px');
      assert.equal(await evaluate(`getComputedStyle(${at(manual)}).borderTopLeftRadius`), '8px');
    }
    await noOverflow();
    await shot('narrow-dark-extra');
    for (const theme of ['dark','light']) {
      await evaluate(`document.body.dataset.theme = '${theme}'`);
      await focus(manual);
      await key('Tab', 'Tab', 9);
      assert(await evaluate(`${at(builder)}.matches(':focus-visible')`));
      const styles = selector => evaluate(`(() => { const style = getComputedStyle(${at(selector)}); return [style.color, style.backgroundColor, style.outlineColor]; })()`);
      assert(contrast(...(await styles('body')).slice(0,2)) >= 6);
      assert(contrast(...(await styles(manual)).slice(0,2)) >= 6);
      assert(contrast(...(await styles(builder)).slice(0,2)) >= 6);
      assert(contrast(...(await styles(tag)).slice(0,2)) >= 4.5);
      const [,,outline] = await styles(builder);
      assert(contrast(outline, (await styles('body'))[1]) >= 3);
    }
    await evaluate("document.body.dataset.theme = 'dark'");
    await viewport(390, 520);
    await key('Enter', 'Enter', 13);
    const dialog = '#overlay [role=dialog]';
    await wait(`!!${at(dialog)}?.contains(document.activeElement)`);
    assert(await evaluate(`(() => { const modal = ${at(dialog)}; modal.scrollTop = modal.scrollHeight; return modal.scrollTop > 0; })()`));
    await key('Escape', 'Escape', 27);
    assert(await evaluate(`!${at(dialog)} && document.activeElement === ${baseline ? 'document.body' : at(builder)}`));
    await viewport(390, 844);
    await focus(manual);
    await key('Enter', 'Enter', 13);
    await wait("!!document.querySelector('#manual-form') && document.querySelector('#overlay').contains(document.activeElement)");
    await evaluate(`document.querySelector('#manual-english').value = 'The test garden is quiet.';
      document.querySelector('#manual-kana').value = 'にわ は しずか です。';`);
    await click('#manual-form [type="submit"]');
    await wait("JSON.parse(localStorage.getItem('renshuu-islands-v1')).customSentences.some(item => item.english === 'The test garden is quiet.')");
    await click('.island-card[data-id="n4"]');
    await wait("JSON.parse(localStorage.getItem('renshuu-islands-v1')).activeIslandId === 'n4'");

    await send('Network.enable');
    await send('Network.emulateNetworkConditions', {offline:true,latency:0,downloadThroughput:0,uploadThroughput:0});
    await navigate(origin + appPath);
    assert(await evaluate('!!navigator.serviceWorker.controller && !navigator.onLine'));
    await openJapanese();
    if (await evaluate(`!!${at(sharedNavigation)}`)) {
      assert(await evaluate("JSON.parse(localStorage.getItem('renshuu-islands-v1')).activeIslandId === 'n4'"));
    } else {
      assert(await evaluate("document.querySelector('.island-trigger').getAttribute('aria-label').includes('N4 connections')"));
    }
    assert(await evaluate("JSON.parse(localStorage.getItem('renshuu-islands-v1')).customSentences.some(item => item.english === 'The test garden is quiet.')"));

    if (!baseline) {
      await send('Network.emulateNetworkConditions', {offline:false,latency:0,downloadThroughput:-1,uploadThroughput:-1});
      await navigate(origin + appPath + 'gallery/');
      assert(!await evaluate("document.querySelector('h1')?.textContent.includes('component gallery')"));
      await navigate(origin + '/gallery/');
      await wait(`!!${at('#pin-island')}`);
      const learnerState = await evaluate('JSON.stringify(localStorage)');
      await focus('#theme');
      await key('Tab', 'Tab', 9);
      assert(await evaluate("document.activeElement.id === 'open-island'"));
      await key('Tab', 'Tab', 9);
      assert(await evaluate("document.activeElement.id === 'pin-island' && document.activeElement.matches(':focus-visible')"));
      await key(' ', 'Space', 32);
      assert.equal(await evaluate(`${at('#pin-island')}.getAttribute('aria-pressed')`), 'true');
      assert.equal(await evaluate(`${at('#action-status')}.value`), 'Island pinned in the example.');
      await key('Tab', 'Tab', 9);
      assert(await evaluate("document.activeElement.id === 'long-action'"));
      await noOverflow();
      await shot('gallery-dark');
      await key('Enter', 'Enter', 13);
      assert.equal(await evaluate(`${at('#action-status')}.value`), 'Island opened in the example.');
      // Choice controls: accessible radio group, arrow navigation skips disabled option.
      await focus('input[name="voice-source"][value="device"]');
      await key('ArrowRight', 'ArrowRight', 39);
      assert(await evaluate(`${at('input[name="voice-source"][value="downloaded"]')}.checked`));
      assert.equal(await evaluate(`${at('#choice-status')}.value`), 'Selected voice source: downloaded');
      assert(await evaluate(`${at('input[name="voice-source"][value="unavailable"]')}.disabled`));
      await key('ArrowRight', 'ArrowRight', 39);
      assert(await evaluate(`${at('input[name="voice-source"][value="device"]')}.checked`));
      // Empty state optional action button.
      await click('#reset-filter');
      assert.equal(await evaluate(`${at('#action-status')}.value`), 'Filter reset in the example.');
      // Scrollable native dialog: initial focus, scrolling on short viewport, Escape dismissal, focus return.
      await viewport(390, 420);
      await focus('#open-dialog');
      await key('Enter', 'Enter', 13);
      await wait(`!!${at('#notes-dialog')}.open`);
      assert(await evaluate("document.activeElement.id === 'close-dialog-top'"));
      assert(await evaluate(`(() => { const b = ${at('.ri-dialog-body')}; b.scrollTop = b.scrollHeight; return b.scrollTop > 0; })()`));
      await noOverflow();
      await key('Escape', 'Escape', 27);
      await wait(`!${at('#notes-dialog')}.open`);
      assert(await evaluate("document.activeElement.id === 'open-dialog'"));
      await viewport(390, 844);
      await evaluate(`${at('#theme')}.value = 'light'; ${at('#theme')}.dispatchEvent(new Event('change'))`);
      assert.equal(await evaluate('document.body.dataset.theme'), 'light');
      assert(await evaluate('!navigator.serviceWorker.controller'));
      assert.equal(await evaluate('JSON.stringify(localStorage)'), learnerState);
      await shot('gallery-light');
      await evaluate("document.body.removeAttribute('data-theme')");
      assert.equal(await evaluate('getComputedStyle(document.body).colorScheme'), 'dark');
    }
  } finally {
    session?.socket.close();
    if (browser?.exitCode === null) {
      const exited = once(browser, 'exit');
      browser.kill();
      await exited;
    }
    server?.close();
    server?.closeAllConnections();
    await rm(run, {recursive:true, force:true, maxRetries:10, retryDelay:100});
  }
});
