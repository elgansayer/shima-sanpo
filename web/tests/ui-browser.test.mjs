import assert from 'node:assert/strict';
import {spawn, spawnSync} from 'node:child_process';
import {createHash} from 'node:crypto';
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
const media = new Map([['.woff2','font/woff2'],['.html','text/html'],['.js','text/javascript'],['.json','application/json'],['.css','text/css'],['.gz','application/gzip']]);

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
  const onEvent = method => new Promise(resolve => listeners.set(method,resolve));
  const navigate = async url => {
    const loaded = onEvent('Page.loadEventFired');
    await send('Page.navigate', {url});
    await loaded;
  };
  await send('Page.enable');
  return {socket, send, evaluate, navigate, onEvent};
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
    const {send, evaluate, navigate, onEvent} = session;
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
    const noOverflow = async () => {
      const widths=await evaluate('({page:document.documentElement.scrollWidth,viewport:innerWidth,view:document.body.dataset.riView,screen:document.querySelector("#library")?.dataset.learningScreen,dir:document.documentElement.dir})');
      assert(widths.page<=widths.viewport,JSON.stringify(widths));
    };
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
    if(capture&&!baseline) {
      // Keep this visual inventory on local pages, independent of catalog services.
      for(const [layout,width,height] of [['tablet',800,1024],['landscape',780,360]]) {
        await viewport(width,height);
        for(const page of ['islands','study','review','progress','settings']) {
          await click('#app .ri-course-nav [data-page="'+page+'"]');
          await evaluate('window.scrollTo(0,0)');
          await shot('course-'+page+'-'+layout);
        }
      }
      await viewport(1280,900);
      for(const tab of ['shadow','recall','practice','patterns','exams','kanji']) {
        await click('#app .ri-course-nav [data-page="study"]');
        await click('#app [data-action="tab"][data-tab="'+tab+'"]');
        await evaluate('window.scrollTo(0,0)');
        await shot('course-'+tab+'-desktop');
      }
      await click('#app .ri-course-nav [data-page="islands"]');
    }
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
    })`),'Island actions fit the viewport and their labels at 200%');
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
    await shot('builder-dialog-390x520');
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
      await click('.ri-course-nav [data-page="settings"]');
      const change = (selector,value) => evaluate(`(() => {
        const control = ${at(selector)};
        control.value = ${JSON.stringify(value)};
        control.dispatchEvent(new Event('input',{bubbles:true}));
        control.dispatchEvent(new Event('change',{bubbles:true}));
      })()`);
      const reading = '[data-settings-group="reading"]';
      const bold = reading+' [data-display-preference="bold"]';
      assert.equal(await evaluate(`document.querySelector('${bold}').checked`),false);
      await focus(bold);
      await key(' ', 'Space', 32);
      assert.equal(await evaluate('document.activeElement.dataset.displayPreference'), 'bold');
      assert.equal(await evaluate('document.body.dataset.studyBold'), 'true');
      const scopeURL = origin + appPath;
      const fontURL = scopeURL+'assets/atkinson-hyperlegible-next.woff2';
      assert.equal(await evaluate(`caches.match(${JSON.stringify(fontURL)}).then(Boolean)`),false,'optional fonts are outside the precache');
      await change(reading+' [data-display-preference="font"]','atkinson');
      await wait(`document.fonts.load('16px "Atkinson Hyperlegible Next"').then(faces=>faces.some(face=>face.status==="loaded"))`);
      await wait(`caches.match(${JSON.stringify(fontURL)}).then(Boolean)`);
      for(const theme of ['contrast-dark','contrast-yellow','contrast']) {
        await change(reading+' select',theme);
        const colors = await evaluate(`[getComputedStyle(document.body).color,getComputedStyle(document.body).backgroundColor]`);
        assert(contrast(...colors)>=7,theme+' preserves text contrast');
      }
      await send('Emulation.setEmulatedMedia',{features:[{name:'prefers-reduced-motion',value:'no-preference'}]});
      const motion=reading+' [data-display-preference="reduceMotion"]';
      const transition=()=>evaluate(`getComputedStyle(${at(motion)}).transitionDuration`);
      assert.notEqual(await transition(),'0s');
      await click(motion);
      assert.equal(await transition(),'0s');
      await click(motion);
      await send('Emulation.setEmulatedMedia',{features:[{name:'prefers-reduced-motion',value:'reduce'}]});
      assert.equal(await transition(),'0s');
      await change(reading+' [data-display-control="scale"]','200');
      await viewport(320,740);
      await send('Emulation.setTouchEmulationEnabled',{enabled:true});
      assert.equal(await evaluate('getComputedStyle(document.documentElement).fontSize'),'32px');
      assert.equal(await evaluate('getComputedStyle(document.querySelector(".ri-text-preview [lang=ar]")).direction'),'rtl');
      assert.equal(await evaluate('document.querySelector(".ri-text-preview [lang=ja] ruby rt").textContent'),'にほんご');
      await noOverflow();
      const navFits = await evaluate(`Array.from(document.querySelectorAll('#app .ri-course-nav button')).every(button=>{
        const bounds=button.getBoundingClientRect();
        const label=button.lastElementChild;
        const range=document.createRange();
        range.selectNodeContents(label);
        const fragments=Array.from(range.getClientRects());
        return fragments.length===1&&fragments.every(fragment=>fragment.left>=bounds.left-1&&fragment.right<=bounds.right+1
          &&fragment.top>=bounds.top-1&&fragment.bottom<=bounds.bottom+1);
      })`);
      assert.equal(navFits,true,'large navigation labels stay inside their own targets');
      await evaluate(`document.querySelector('#app .ri-course-nav').scrollIntoView({block:'start'})`);
      await shot('navigation-320-large');
      const headingRectCounts=await evaluate(`(()=>{
        const range=document.createRange();
        return ['.ri-course-settings h1','[data-settings-group="language"] > details > summary'].map(selector=>{
          range.selectNodeContents(document.querySelector(selector));
          return range.getClientRects().length;
        });
      })()`);
      assert.equal(headingRectCounts[0],1,'the Settings heading has enough room');
      assert.ok(headingRectCounts[1]>=1,'the Language heading is visible');
      assert.equal(await evaluate(`getComputedStyle(document.querySelector('[data-settings-group="language"] > details > summary')).paddingInlineEnd`),'0px');
      assert.equal(await evaluate(`getComputedStyle(document.querySelector('#app .skip-link')).clipPath`),'inset(50%)');
      await focus('#app .skip-link');
      await key('Enter','Enter',13);
      assert.equal(await evaluate('document.activeElement.id'),'main');
      await evaluate(`document.querySelector('[data-settings-group="language"]').scrollIntoView({block:'start'})`);
      await shot('display-320-contrast');
      await send('Emulation.setTouchEmulationEnabled',{enabled:false});
      await send('Network.emulateNetworkConditions', {offline:true,latency:0,downloadThroughput:0,uploadThroughput:0});
      await navigate(scopeURL);
      await openJapanese();
      await click('.ri-course-nav [data-page="settings"]');
      assert.equal(await evaluate('document.body.dataset.studyBold'),'true');
      assert.equal(await evaluate('getComputedStyle(document.documentElement).fontSize'),'32px');
      await wait(`document.fonts.load('16px "Atkinson Hyperlegible Next"').then(faces=>faces.some(face=>face.status==="loaded"))`);
      await click(reading+' [data-reset-text]');
      assert.equal(await evaluate('document.body.dataset.appAppearance'),'contrast');
      assert.equal(await evaluate('document.body.dataset.studyBold'),'false');
      assert.equal(await evaluate('getComputedStyle(document.documentElement).fontSize'),'16px');

      await send('Network.emulateNetworkConditions', {offline:false,latency:0,downloadThroughput:-1,uploadThroughput:-1});
      await evaluate(`(() => {
        localStorage.setItem('islands:learn','ar');
        localStorage.setItem('islands:entry-view-v1','library');
      })()`);
      await navigate(scopeURL);
      await wait("document.querySelector('#library')?.dataset.ready === 'true'");
      const fixture=await readFile(new URL('../../spec/display/display-samples.v1.json',import.meta.url));
      assert.equal(createHash('sha256').update(fixture).digest('hex'),'68bd0e2ee052bde19afba496fbc43df4798e902048f963bb8fb51a99abcf92c2');
      const {samples}=JSON.parse(fixture);
      const ar = samples.find(sample=>sample.lang==='ar');
      const pack = {format:'island-pack',version:2,app:{id:'display-samples'},language:'ar',islands:[{
        id:'display-samples',name:ar.text,items:[{id:'first',text:ar.longText+' '+ar.identifier,
          forms:Object.fromEntries(samples.filter(sample=>sample!==ar).map((sample,index)=>[
            'sample-'+index,{system:sample.lang,tag:sample.lang,text:sample.longText}
          ]))
        }]
      }]};
      await evaluate(`(async()=>{
        await window.RIWebSentenceTools.storage('personal','put',${JSON.stringify(pack)},'display-samples');
        localStorage.setItem('islands:recent-island:ar',JSON.stringify(['display-samples','display-samples']));
      })()`);
      await navigate(scopeURL);
      await wait("!!document.querySelector('#library .ri-learning-line-item button')");
      await click('#library .ri-learning-line-item button');
      const tags = await evaluate(`[...document.querySelectorAll('.library-reader [data-reading-form]')].map(node=>({
        lang:node.lang,dir:node.dir,direction:getComputedStyle(node).direction,text:node.textContent
      }))`);
      assert.deepEqual(tags.map(row=>row.lang).sort(),samples.map(sample=>sample.lang).sort());
      for(const sample of samples) {
        const tag=tags.find(row=>row.lang===sample.lang);
        assert.equal(tag.dir,'auto');
        if(sample.dir!=='auto')assert.equal(tag.direction,sample.dir);
        assert.equal(tag.text,sample.longText+(sample===ar?' '+sample.identifier:''));
      }
      assert.equal(await evaluate('document.documentElement.dir'),'ltr');
      await noOverflow();
      await click('[data-learning-page="settings"]');
      await change('.library-menu-language','ar');
      assert.equal(await evaluate('document.documentElement.dir'),'rtl');
      assert.equal(await evaluate('document.activeElement.className'),'library-menu-language');
      assert.equal(await evaluate(`${at('[data-reset-text]')}.textContent`),'إعادة ضبط إعدادات النص');
      await noOverflow();

      await send('Network.enable');
      await send('Network.setBlockedURLs',{urls:['https://*']});
      const fixtureFile=name=>fileURLToPath(new URL('../../spec/island-pack/examples/interop/'+name,import.meta.url));
      const fixtureJSON=async name=>JSON.parse(await readFile(fixtureFile(name),'utf8'));
      const originalPath=fixtureFile('kanapanel-ja-v1.json');
      const original=await fixtureJSON('kanapanel-ja-v1.json');
      const thai=await fixtureJSON('kanapanel-th-v2.json');
      const expectedAnki=await readFile(fixtureFile('kanapanel-ja-v1.anki.txt'),'utf8');
      const startLibrary=async language=>{
        await evaluate(`localStorage.setItem('islands:learn',${JSON.stringify(language)});
          localStorage.setItem('islands:entry-view-v1','library');
          localStorage.setItem('islands:ui','en');`);
        await navigate(scopeURL);
        await wait("document.querySelector('#library')?.dataset.ready === 'true'");
        await click('#library [data-learning-page="settings"]');
      };
      await startLibrary('ja');
      await send('Page.setInterceptFileChooserDialog',{enabled:true});
      const importFile=async(filename,expected)=>{
        const watchdog=new AbortController();
        const opening=Promise.race([
          onEvent('Page.fileChooserOpened'),
          delay(5000,null,{signal:watchdog.signal}).then(()=>{throw new Error('Import did not open the file picker');})
        ]);
        await evaluate(`(()=>{const fold=document.querySelector('#library [data-library-import]')?.closest('details');if(fold&&!fold.open)fold.open=true;})()`);
        await focus('#library [data-library-import]');
        await key('Enter','Enter',13);
        let backendNodeId;
        try {({backendNodeId}=await opening);} finally {watchdog.abort();}
        await send('DOM.setFileInputFiles',{backendNodeId,files:[filename]});
        await wait(`document.querySelector('#library .library-notice').textContent.includes(${JSON.stringify(expected)})`);
      };
      const packs = () => evaluate(`window.RIWebSentenceTools.storage('personal','getAll').then(rows=>rows.filter(pack=>pack.app.id==='kanapanel'))`);
      const rejected=async(name,message)=>{
        const before=await packs();
        await importFile(name,message);
        assert.deepEqual(await packs(),before,'rejected or interrupted import preserves every existing pack');
      };
      const invalidVersion=path.join(run,'future-pack.json');
      await writeFile(invalidVersion,JSON.stringify({...original,version:99}));
      const invalidStructure=path.join(run,'broken-pack.json');
      await writeFile(invalidStructure,JSON.stringify({...original,islands:[]}));
      await importFile(originalPath,'Imported into your library.');
      assert.deepEqual(await packs(),[original]);
      await importFile(fixtureFile('kanapanel-ja-replay-v1.json'),'already in your library');
      assert.deepEqual(await packs(),[original]);
      await rejected(fixtureFile('kanapanel-th-v1.json'),'not for learning Japanese');
      await rejected(invalidVersion,'version is not supported');
      await rejected(invalidStructure,'Nothing was changed');
      assert.equal(await evaluate(`RIPack.anki(${JSON.stringify(original)})`),expectedAnki);
      await click('#library [data-learning-page="islands"]');
      const openImported = name => evaluate(`[...document.querySelectorAll('#library .library-island-card button')]
        .find(button=>button.textContent===${JSON.stringify(name)}).click()`);
      await openImported(original.islands[0].name);
      assert.equal(await evaluate(`document.querySelector('.library-reader [data-reading-form="text"]').textContent`),original.islands[0].items[0].text);
      await shot('import-japanese-reader');
      await click('#library [data-learning-page="settings"]');
      await evaluate(`window.__testOriginalAdd=IDBObjectStore.prototype.add;
        IDBObjectStore.prototype.add=function(...args){
          if(this.name==='personal'){this.transaction.abort();return;}
          return window.__testOriginalAdd.apply(this,args);
        }`);
      await rejected(fixtureFile('kanapanel-ja-amended-v1.json'),'Transaction aborted');
      await evaluate('IDBObjectStore.prototype.add=window.__testOriginalAdd');
      await importFile(fixtureFile('kanapanel-ja-amended-v1.json'),'Imported into your library.');
      const revisions=await packs();
      assert.equal(revisions.length,2);
      assert(revisions.some(pack=>JSON.stringify(pack)===JSON.stringify(original)));
      assert(revisions.some(pack=>pack.islands[0].items[0].translation.en!==original.islands[0].items[0].translation.en));
      await importFile(fixtureFile('kanapanel-th-v2.json'),'Imported into your library.');
      assert.deepEqual((await packs()).find(pack=>pack.language==='th'),thai);
      await startLibrary('th');
      await click('#library [data-learning-page="islands"]');
      await openImported(thai.islands[0].name);
      const thaiLine=thai.islands[0].items[0];
      assert.equal(await evaluate(`document.querySelector('.library-reader [data-reading-form="text"]').lang`),'th');
      assert.equal(await evaluate(`document.querySelector('.library-reader [data-reading-form="text"]').textContent`),thaiLine.text);
      assert.equal(await evaluate(`document.querySelector('.library-reader [data-reading-form="@en"]').textContent`),thaiLine.translation.en);
      for(const [id,form] of Object.entries(thaiLine.forms)) {
        const selector=JSON.stringify('.library-reader [data-reading-form="'+id+'"]');
        assert.deepEqual(await evaluate(`(()=>{const row=document.querySelector(${selector});return [row.lang,row.textContent]})()`),
          [form.tag,form.text]);
      }
      assert.equal(await evaluate(`(()=>{
        const range=document.createRange();
        range.selectNodeContents(document.querySelector('.library-line-actions button:last-child'));
        return range.getClientRects().length;
      })()`),1,'the Review action label fits its control');
      await shot('import-thai-v2-reader');
      await click('.library-line-actions button:last-child');
      assert.equal(await evaluate("document.querySelector('.library-reader > p').textContent"),thaiLine.translation.en);
      await click('.library-reader > button');
      assert.equal(await evaluate(`document.querySelector('.library-reader [data-reading-form="text"]').textContent`),thaiLine.text);
      await click('.library-reader > button:last-of-type');
      const reviewKey=[thai.app.id,thai.islands[0].id,thaiLine.origin?.app||thai.app.id,thaiLine.origin?.id||thaiLine.id,'th','en'].join('/');
      const reviewed=`RIWebSentenceTools.storage('reviews','get',${JSON.stringify(reviewKey)}).then(row=>row?.record.correct===1)`;
      await wait(reviewed);
      await startLibrary('th');
      assert.equal(await evaluate(reviewed),true,'the exact exported line retains its grade after reopening');
      const sameApp={...thai,app:await evaluate('RIPack.APP')};
      const sameAppFile=path.join(run,'same-app-import.json');
      await writeFile(sameAppFile,JSON.stringify(sameApp));
      await importFile(sameAppFile,'Imported into your library.');
      const localTitle=JSON.stringify(thai.islands[0].name);
      const outcomes=await evaluate(`Promise.all([
        RIWebSentenceTools.addExample('ขอบคุณ','Thank you','th','en',${localTitle}),
        RIWebSentenceTools.addExample('สวัสดี','Hello','th','en',${localTitle})
      ])`);
      assert(outcomes.every(result=>!result.duplicate));
      const saved=await evaluate("RIWebSentenceTools.storage('personal','getAll')");
      assert(saved.some(pack=>JSON.stringify(pack)===JSON.stringify(thai)), 'KanaPanel source remains byte-equivalent');
      assert(saved.some(pack=>JSON.stringify(pack)===JSON.stringify(sameApp)), 're-imported Shima source remains byte-equivalent');
      const authored=saved.filter(pack=>pack.app.id===sameApp.app.id&&pack.islands[0].name===thai.islands[0].name);
      assert.equal(authored.length,2,'concurrent saves append to one locally authored island');
      assert.deepEqual(new Set(authored.find(pack=>pack.islands[0].items.length===2).islands[0].items.map(item=>item.text)),
        new Set(['ขอบคุณ','สวัสดี']));
      await send('Page.setInterceptFileChooserDialog',{enabled:false});
      await send('Network.setBlockedURLs',{urls:[]});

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
      await focus('#preview-bold');
      await key(' ', 'Space', 32);
      assert.equal(await evaluate('document.activeElement.id'),'preview-bold');
      assert.equal(await evaluate('getComputedStyle(document.querySelector(".ri-text-preview [lang=th]")).fontWeight'),'700');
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
