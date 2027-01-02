import test from 'node:test';
import assert from 'node:assert/strict';
import {spawn,spawnSync} from 'node:child_process';
import {createHash} from 'node:crypto';
import {createServer} from 'node:http';
import {once} from 'node:events';
import {mkdtemp,cp,mkdir,readFile,writeFile,rm} from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {fileURLToPath} from 'node:url';

const repo=path.resolve(fileURLToPath(new URL('../..',import.meta.url)));
const chrome=spawnSync('which',['google-chrome'],{encoding:'utf8'}).stdout.trim();

<<<<<<< HEAD
async function waitForChromePort(browser, profile) {
  const portFile = path.join(profile, 'DevToolsActivePort');
  let diagnostics = '';
  browser.stderr.setEncoding('utf8').on('data', chunk => {
    diagnostics = (diagnostics + chunk).slice(-4096);
  });
  const deadline = Date.now() + 15000;
  while (Date.now() < deadline && browser.exitCode === null && browser.signalCode === null) {
    const [port] = (await readFile(portFile, 'utf8').catch(() => '')).split('\n');
    if (/^\d+$/.test(port)) return port;
    await new Promise(resolve => setTimeout(resolve, 100));
  }
  throw Error('Chrome did not open its debugging port (' + (browser.exitCode ?? browser.signalCode ?? 'timeout') + ')\n' + diagnostics);
}
||||||| 5d0509b
async function freePort() { const server=createServer();server.listen(0,'127.0.0.1');await once(server,'listening');const port=server.address().port;server.close();return port; }
async function waitFor(url,tries=100) { for(let i=0;i<tries;i++){try{const response=await fetch(url);if(response.ok)return response}catch{}await new Promise(resolve=>setTimeout(resolve,100));}throw Error('Timed out waiting for '+url); }
=======
async function chromePort(profile,browser) {
  for(let attempt=0;attempt<200;attempt++) {
    assert.equal(browser.exitCode,null,'Chrome exited before creating DevToolsActivePort');
    const contents=await readFile(path.join(profile,'DevToolsActivePort'),'utf8').catch(()=>'');
    const port=Number(contents.split('\n')[0]);
    if(port>0)return port;
    await new Promise(resolve=>setTimeout(resolve,100));
  }
  assert.fail('Chrome did not create DevToolsActivePort');
}
>>>>>>> pr108

test('the bundled course and multilingual Create work under a subdirectory', {skip:!chrome}, async t=>{
  const cache=path.join(process.env.XDG_CACHE_HOME||path.join(os.homedir(),'.cache'),'shima-browser-test');
  await mkdir(cache,{recursive:true});
  const dir=await mkdtemp(path.join(cache,'run-'));
  const server=createServer(async(req,res)=>{
    try {
      const url=new URL(req.url,'http://localhost');
      const relative=url.pathname.startsWith('/nested/app/')?url.pathname.slice('/nested/app/'.length):'';
      const file=path.resolve(dir,'web','dist',relative||'index.html');
      if(!file.startsWith(path.resolve(dir,'web','dist')+path.sep))throw Error('bad path');
      const body=await readFile(file);res.writeHead(200,{'Content-Type':file.endsWith('.gz')?'application/gzip':file.endsWith('.js')?'text/javascript':'text/html'});res.end(body);
    } catch {res.writeHead(404);res.end('not found');}
  });
  let browser,ws,target;
  try {
    await cp(path.join(repo,'web'),path.join(dir,'web'),{recursive:true});
    await cp(path.join(repo,'dictionary'),path.join(dir,'dictionary'),{recursive:true});
    const build=spawnSync(process.execPath,[path.join(dir,'web','build.mjs')],{encoding:'utf8'});
    assert.equal(build.status,0,build.stderr);
    server.listen(0,'127.0.0.1');await once(server,'listening');
<<<<<<< HEAD
    const httpPort=server.address().port;
    const profile=path.join(dir,'profile');
    browser=spawn(chrome,['--headless=new','--disable-gpu','--remote-debugging-port=0',`--user-data-dir=${profile}`,'about:blank'],{stdio:['ignore','ignore','pipe']});
    const debugPort=await waitForChromePort(browser,profile);
||||||| 5d0509b
    const httpPort=server.address().port,debugPort=await freePort();
    browser=spawn(chrome,['--headless=new','--disable-gpu',`--remote-debugging-port=${debugPort}`,`--user-data-dir=${path.join(dir,'profile')}`,'about:blank'],{stdio:'ignore'});
    await waitFor(`http://127.0.0.1:${debugPort}/json/version`);
=======
    const httpPort=server.address().port;
    const profile=path.join(dir,'profile');
    browser=spawn(chrome,['--headless=new','--disable-gpu','--remote-debugging-port=0',`--user-data-dir=${profile}`,'about:blank'],{stdio:'ignore'});
    const debugPort=await chromePort(profile,browser);
>>>>>>> pr108
    target=await (await fetch(`http://127.0.0.1:${debugPort}/json/new?${encodeURIComponent('about:blank')}`,{method:'PUT'})).json();
    ws=new WebSocket(target.webSocketDebuggerUrl);
    await once(ws,'open');
    let next=0;const pending=new Map(),eventWaiters=new Map();
    ws.onmessage=event=>{const data=JSON.parse(event.data);if(data.id&&pending.has(data.id)){pending.get(data.id)(data);pending.delete(data.id);}else if(data.method&&eventWaiters.has(data.method)){const waiters=eventWaiters.get(data.method);eventWaiters.delete(data.method);for(const resolve of waiters)resolve(data.params);}};
    const cdp=(method,params={})=>new Promise((resolve,reject)=>{const id=++next;pending.set(id,data=>data.error?reject(Error(data.error.message)):resolve(data.result));ws.send(JSON.stringify({id,method,params}));});
    const evaluate=async expression=>{try{const result=await cdp('Runtime.evaluate',{expression,awaitPromise:true,returnByValue:true});if(result.exceptionDetails)throw Error(result.exceptionDetails.text);return result.result.value}catch(error){throw Error(`evaluate failed: ${expression.slice(0,180)} · ${error.message}`)}};
    const waitForEvent=method=>new Promise(resolve=>{const waiters=eventWaiters.get(method)||[];waiters.push(resolve);eventWaiters.set(method,waiters)});
    const reloadAndWait=async()=>{const loaded=waitForEvent('Page.loadEventFired');await cdp('Page.reload');await loaded;};
    const waitForPredicate=async(expression,label=expression,timeout=15000)=>{const deadline=Date.now()+timeout;while(Date.now()<deadline){if(await evaluate(expression))return true;await new Promise(resolve=>setTimeout(resolve,50));}let details='unavailable';try{details=JSON.stringify(await evaluate(`({url:location.href,ready:document.readyState,title:document.title,body:document.body?.innerText?.slice(-500),status:document.querySelector('.create-status')?.textContent,key:window.RI_AI?.hasGeminiKeyForSession?.(),requests:window.__aiRequests?.length,consents:window.__consents?.length,idb:window.__idbLog,selected:document.querySelector('.create-line.selected')?.textContent,target:document.querySelector('[aria-label=\"Destination island\"]')?.value,options:[...(document.querySelector('[aria-label=\"Destination island\"]')?.options||[])].map(option=>[option.value,option.textContent])})`))}catch(error){details=error.message}throw Error(`Timed out waiting for ${label}; state=${details}`);};
    const buttonExpr=text=>`[...document.querySelectorAll('#library button')].find(b=>b.textContent.trim()===${JSON.stringify(text)}&&b.isConnected&&!b.disabled)`;
    const clickButton=async(text)=>{assert.equal(await waitForPredicate(`!!(${buttonExpr(text)})`,`enabled button “${text}”`),true);await evaluate(`(${buttonExpr(text)}).click()`);};
    const clickButtonStarting=async(text)=>{const expression=`[...document.querySelectorAll('#library button')].find(b=>b.textContent.trim().startsWith(${JSON.stringify(text)})&&b.isConnected&&!b.disabled)`;assert.equal(await waitForPredicate(`!!(${expression})`,`enabled button starting “${text}”`),true);await evaluate(`(${expression}).click()`);};
    const clickSelector=async(selector,label=selector)=>{const expression=`(()=>{const e=document.querySelector(${JSON.stringify(selector)});return !!e&&e.isConnected&&!e.disabled})()`;assert.equal(await waitForPredicate(expression,`enabled control ${label}`),true);await evaluate(`document.querySelector(${JSON.stringify(selector)}).click()`);};
    const clickScopedButton=async(container,text)=>{const expression=`!![...document.querySelectorAll(${JSON.stringify(container)}+' button')].find(b=>b.textContent.trim()===${JSON.stringify(text)}&&b.isConnected&&!b.disabled)`;assert.equal(await waitForPredicate(expression,`enabled “${text}” button in ${container}`),true);await evaluate(`([...document.querySelectorAll(${JSON.stringify(container)}+' button')].find(b=>b.textContent.trim()===${JSON.stringify(text)}&&b.isConnected&&!b.disabled)).click()`);};
    const waitForStoreReady=async store=>assert.equal(await waitForPredicate(`new Promise(resolve=>{const request=indexedDB.open('shima-library',3);request.onerror=()=>resolve(false);request.onsuccess=()=>{const tx=request.result.transaction(${JSON.stringify(store)},'readonly');const get=tx.objectStore(${JSON.stringify(store)}).get('__readiness_probe__');tx.oncomplete=()=>resolve(get.result===undefined);tx.onabort=()=>resolve(false)}})`,`IndexedDB ${store} transaction readiness`),true);
    const chinesePack=JSON.stringify({format:'island-pack',version:2,language:'zh',app:{id:'shima-courses'},islands:[{
      id:'zh-basics',name:'基础',items:[
        {id:'zh-1',kind:'sentence',text:'你好！',translation:{en:'Hello!'},forms:{
          pinyin:{system:'Pinyin',tag:'zh-Latn',latin:true,text:'Nǐ hǎo!'},
          zhuyin:{system:'Zhuyin',tag:'zh-Bopo',latin:false,text:'ㄋㄧˇ ㄏㄠˇ！'}
        }},
        {id:'zh-2',kind:'sentence',text:'谢谢！',translation:{en:'Thank you!'},forms:{
          pinyin:{system:'Pinyin',tag:'zh-Latn',latin:true,text:'Xièxie!'},
          zhuyin:{system:'Zhuyin',tag:'zh-Bopo',latin:false,text:'ㄒㄧㄝˋ ˙ㄒㄧㄝ！'}
        }}
      ]}]});
    const chineseCourse={id:'zh-basics',title:'基础',language:'zh',meanings:['en'],capabilities:['read','walk','review'],schema:2,
      path:'zh-basics-fixture.json',size:Buffer.byteLength(chinesePack),sha256:createHash('sha256').update(chinesePack).digest('hex')};
    await cdp('Page.enable');await cdp('Runtime.enable');
    const catalogFixture=await cdp('Page.addScriptToEvaluateOnNewDocument',{source:`
      const actualFetch=window.fetch.bind(window);
      window.__courseRequests=[];
      window.fetch=(input,options)=>{
        const url=String(input);
        if(url.endsWith('/catalog.json')||url.endsWith('/zh-basics-fixture.json')) {
          window.__courseRequests.push(url);
          return Promise.resolve(new Response(url.endsWith('/catalog.json')?
            ${JSON.stringify(JSON.stringify({version:1,courses:[chineseCourse]}))}:${JSON.stringify(chinesePack)}));
        }
        return actualFetch(input,options);
      };
    `});
    const initialLoad=waitForEvent('Page.loadEventFired');await cdp('Page.navigate',{url:`http://127.0.0.1:${httpPort}/nested/app/`});await initialLoad;
    assert.equal(await waitForPredicate(`document.body?.dataset.riView==='library'&&!!document.querySelector('.library-chooser')`,'fresh visit asks for a learning language'),true);
    assert.equal(await evaluate(`localStorage.getItem('islands:learn')`),null);
    assert.equal(await evaluate(`document.querySelector('[data-language-continue]').disabled&&window.__courseRequests.length===0&&!window.RI_BOOK`),true);
    await waitForPredicate(`!!navigator.serviceWorker?.controller`,'shared service worker controls the app');
    assert.equal(await evaluate(`!performance.getEntriesByType('resource').some(entry=>entry.name.includes('/course/ja.js'))`),true);
    await evaluate(`(()=>{const search=document.querySelector('.library-language-search');search.value='中文';search.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    await clickSelector('[data-language="zh"]');
    const browserTextSize=await evaluate(`parseFloat(getComputedStyle(document.documentElement).fontSize)`);
    assert.equal(await evaluate(`parseFloat(getComputedStyle(document.querySelector('[data-language="zh"]')).minHeight)`),
      browserTextSize*3.25);
    await clickSelector('[data-language-continue]');
    assert.equal(await waitForPredicate(`document.querySelector('#library')?.dataset.learningScreen==='setup'&&document.activeElement===document.querySelector('.ri-appearance-setup h2')`,'appearance setup receives focus'),true);
    assert.equal(await evaluate(`document.body.dataset.density==='standard'&&localStorage.getItem('islands:learn')===null&&
      document.querySelector('[data-appearance-setting="app-text-size"]').value==='100'`),true);
    const previewHeight=`document.querySelector('.ri-appearance-preview-action').getBoundingClientRect().height`;
    const standardHeight=await evaluate(previewHeight);
    await clickSelector('[data-preset="compact"]');
    const compactHeight=await evaluate(previewHeight);
    assert.ok(compactHeight>=44&&compactHeight<standardHeight);
    await clickScopedButton('.ri-appearance-setup','Back');
    assert.equal(await evaluate(`document.querySelector('[data-language="zh"]').getAttribute('aria-pressed')`),'true');
    await clickSelector('[data-language-continue]');
    await clickSelector('[data-preset="easy-reading"]');
    assert.equal(await evaluate(`document.body.style.getPropertyValue('--study-scale')==='1.45'&&
      document.querySelector('[data-preset="easy-reading"]').getAttribute('aria-pressed')==='true'`),true);
    await clickSelector('[data-preset="comfortable"]');
    await clickSelector('[data-preset="custom"]');
    assert.equal(await evaluate(`document.querySelector('.ri-appearance-advanced').open`),true);
    await evaluate(`(()=>{for(const [key,value] of [['appearance','dark'],['accent','#174B99'],['density','large'],['app-text-size','130']]){
      const input=document.querySelector('[data-appearance-setting="'+key+'"]');
      input.value=value;
      input.dispatchEvent(new Event(input.type==='range'?'input':'change',{bubbles:true}));
    }})()`);
    assert.equal(await evaluate(`document.body.dataset.theme==='dark'&&document.body.dataset.accent==='#174B99'&&
      document.body.dataset.density==='large'&&parseFloat(getComputedStyle(document.querySelector('.ri-appearance-preview')).fontSize)>20&&
      localStorage.getItem('islands:appearance-v1')===null`),true);
    assert.ok(await evaluate(previewHeight)>standardHeight);
    await cdp('Emulation.setDeviceMetricsOverride',{width:320,height:640,deviceScaleFactor:1,mobile:true});
    await evaluate(`(()=>{const language=document.querySelector('.library-menu-language');
      language.value='ar';language.dispatchEvent(new Event('change',{bubbles:true}));
      const size=document.querySelector('[data-appearance-setting="app-text-size"]');
      size.value='200';size.dispatchEvent(new Event('input',{bubbles:true}));
    })()`);
    assert.equal(await evaluate(`document.documentElement.dir==='rtl'&&
      document.querySelector('.ri-appearance-setup h2').textContent==='المظهر'&&
      document.documentElement.scrollWidth===320&&document.querySelector('[data-setup-finish]').getBoundingClientRect().left>=0`),true);
    await cdp('Emulation.setDeviceMetricsOverride',{width:360,height:700,deviceScaleFactor:1,mobile:true});
    await evaluate(`(()=>{const language=document.querySelector('.library-menu-language');
      language.value='th';language.dispatchEvent(new Event('change',{bubbles:true}));
    })()`);
    assert.equal(await evaluate(`document.querySelector('[data-preset="easy-reading"]').textContent==='อ่านง่าย'&&
      document.querySelector('.ri-appearance-advanced').open&&document.documentElement.scrollWidth===360`),true);
    await evaluate(`(()=>{const language=document.querySelector('.library-menu-language');
      language.value='en';language.dispatchEvent(new Event('change',{bubbles:true}));
      const size=document.querySelector('[data-appearance-setting="app-text-size"]');
      size.value='130';size.dispatchEvent(new Event('input',{bubbles:true}));
    })()`);
    await cdp('Emulation.clearDeviceMetricsOverride');
    await evaluate(`(()=>{for(const [key,value] of [['level','beginner'],['goal','listening'],['minutes','15']]){
      const input=document.querySelector('[data-learning-preference="'+key+'"]');
      input.value=value;input.dispatchEvent(new Event('change',{bubbles:true}));
    }})()`);
    await clickSelector('[data-setup-finish]');
    assert.equal(await waitForPredicate(`document.querySelector('.library-hero-copy h3')?.textContent==='Basics · 基础'`,'course title explains the localized type'),true);
    await clickSelector('[data-start-language-course="zh-basics"]');
    assert.equal(await waitForPredicate(`document.querySelector('#library [data-library-line]')?.textContent.includes('基础')&&document.querySelector('[data-reading-form="pinyin"]')?.textContent==='Nǐ hǎo!'&&document.querySelector('[data-reading-form="zhuyin"]')?.textContent==='ㄋㄧˇ ㄏㄠˇ！'`,'Chinese lesson shows its Pinyin and Zhuyin'),true);
    assert.equal(await evaluate(`localStorage.getItem('islands:learn')==='zh'&&!window.RI_BOOK&&window.__courseRequests.length===2`),true);
    assert.deepEqual(await evaluate(`JSON.parse(localStorage.getItem('islands:learning-preferences:zh'))`),
      {level:'beginner',goal:'listening',minutes:'15'});
    assert.equal(await evaluate(`(()=>{const a=JSON.parse(localStorage.getItem('islands:appearance-v1'));
      return a.density==='large'&&a.accent==='#174B99'&&a.menuScale===130;
    })()`),true);
    await clickSelector('.ri-quick-appearance summary');
    await evaluate(`(()=>{const size=document.querySelector('[data-appearance-setting="studyScale"]');
      size.value='150';size.dispatchEvent(new Event('change',{bubbles:true}));
    })()`);
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('[data-reading-form="text"]')).fontSize`),'45px');
    await clickScopedButton('.ri-quick-appearance','Reset reading appearance');
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('[data-reading-form="text"]')).fontSize`),'30px');
    await clickSelector('.library-reader-options summary');
    await clickSelector('[data-reading-option="line/form/pinyin"]');
    assert.equal(await evaluate(`!document.querySelector('[data-reading-form="pinyin"]')&&!!document.querySelector('[data-reading-form="zhuyin"]')&&!document.querySelector('[data-reading-form="kana"]')`),true);
    assert.equal(await evaluate(`document.querySelectorAll('#library [data-learning-page]').length===6&&!document.querySelector('[data-change-study-language]')`),true);
    await clickButton('Next');
    await clickSelector('[data-learning-page="study"]');
    assert.equal(await waitForPredicate(`document.querySelector('.ri-learning-heading')?.textContent==='Study'&&document.querySelector('.ri-learning-list').textContent.includes('基础')`,'Study shows the installed Chinese lesson'),true);
    await clickSelector('[data-learning-page="review"]');
    await clickButton('Recall cards');
    await clickButton('Reveal');
    await clickButton('Remembered');
    await waitForPredicate(`document.querySelector('.library-reader .ri-learning-stats')?.textContent==='2 / 2'`,'review writes the answer and advances');
    await clickSelector('[data-learning-page="progress"]');
    assert.equal(await waitForPredicate(`[...document.querySelectorAll('.ri-learning-stats dt')].some(node=>node.textContent==='Lines reviewed'&&node.nextElementSibling.textContent==='1')`,'Progress reflects a real Chinese review result'),true);
    await clickSelector('[data-learning-page="settings"]');
    assert.equal(await evaluate(`document.querySelectorAll('.ri-settings-section').length===6`),true);
    await evaluate(`(()=>{
      const appearance=document.querySelector('[data-settings-group="reading"] select');
      appearance.value='dark';appearance.dispatchEvent(new Event('change',{bubbles:true}));
<<<<<<< HEAD
      const size=document.querySelector('[data-settings-group="reading"] input[type=range]:not([data-appearance-setting])');
||||||| 5d0509b
      const size=document.querySelector('[data-settings-group="reading"] input[type=range]');
=======
      const size=document.querySelector('[data-settings-group="reading"] [data-display-control="size"]');
>>>>>>> pr108
      size.value='34';size.dispatchEvent(new Event('change',{bubbles:true}));
      for(const [key,value] of [['aid','26'],['meaning-size','38']]){
        const range=document.querySelector('[data-settings-group="reading"] [data-display-control="'+key+'"]');
        range.value=value;range.dispatchEvent(new Event('change',{bubbles:true}));
      }
      const speed=document.querySelector('[data-settings-group="playback"] select');
      speed.value='1.25';speed.dispatchEvent(new Event('change',{bubbles:true}));
      const language=document.querySelector('.library-menu-language');
      language.value='zh';language.dispatchEvent(new Event('change',{bubbles:true}));
    })()`);
    assert.equal(await evaluate(`document.querySelector('[data-learning-page="settings"]').textContent==='设置'`),true);
    await evaluate(`localStorage.removeItem('islands:recent-island:zh')`);
    await reloadAndWait();
    assert.equal(await waitForPredicate(`document.querySelector('[data-continue-lesson]')?.textContent==='继续课程'&&document.body?.dataset.theme==='dark'&&document.body?.dataset.accent==='#174B99'&&document.body?.dataset.density==='large'`,'appearance and interface language persist after reload'),true);
    await clickSelector('[data-continue-lesson]');
<<<<<<< HEAD
    assert.equal(await evaluate(`document.querySelector('[data-library-line]').textContent.includes('2 / 2')&&getComputedStyle(document.querySelector('.library-reader [data-reading-form=text]')).fontSize==='34px'&&document.querySelector('.library-reader select').value==='1.25'&&!document.querySelector('[data-reading-form=pinyin]')`),true);
||||||| 5d0509b
    assert.equal(await evaluate(`document.querySelector('[data-library-line]').textContent.includes('2 / 2')&&document.querySelector('.library-reader [data-reading-form=text]').style.fontSize==='34px'&&document.querySelector('.library-reader select').value==='1.25'&&!document.querySelector('[data-reading-form=pinyin]')`),true);
=======
    assert.equal(await evaluate(`document.querySelector('[data-library-line]').textContent.includes('2 / 2')&&getComputedStyle(document.querySelector('.library-reader [data-reading-form=text]')).fontSize==='34px'&&document.querySelector('.library-reader select').value==='1.25'&&!document.querySelector('[data-reading-form=pinyin]')`),true);
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.library-reader [data-reading-form="@en"]')).fontSize`),'38px');
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.library-reader [data-reading-form="@en"]')).getPropertyValue('--ri-reading-aid').trim()`),'1.625rem');
>>>>>>> pr108
    await clickSelector('[data-learning-page="settings"]');
    await evaluate(`(()=>{
      const language=document.querySelector('.library-menu-language');
      language.value='en';language.dispatchEvent(new Event('change',{bubbles:true}));
      const density=document.querySelector('[data-appearance-setting="density"]');
      density.value='compact';density.dispatchEvent(new Event('change',{bubbles:true}));
    })()`);
    const importAppearance=async payload=>{
      await clickScopedButton('[data-settings-group="reading"]','Import appearance');
      await evaluate(`(()=>{const input=document.querySelector('[data-appearance-file]');
        const file=new File([${JSON.stringify(JSON.stringify(payload))}],'appearance.json',{type:'application/json'});
        const transfer=new DataTransfer();transfer.items.add(file);input.files=transfer.files;
        input.dispatchEvent(new Event('change',{bubbles:true}));
      })()`);
    };
    const presetFile={format:'language-apps-appearance',version:1,theme:'ocean',accent:'#2563EB',translationScale:135};
    await importAppearance(presetFile);
    await waitForPredicate(`document.body.dataset.appAppearance==='ocean'&&document.body.dataset.accent==='#2563EB'&&
      document.body.style.getPropertyValue('--translation-scale')==='1.35'&&document.body.dataset.menuScale==='130'&&
      localStorage.getItem('islands:learn')==='zh'`,'partial import changes only appearance fields present');
    await importAppearance({...presetFile,studyScale:999});
    await waitForPredicate(`document.querySelector('.ri-appearance-transfer [role=status]')?.textContent.includes('Could not import appearance')
      &&document.body.style.getPropertyValue('--study-scale')==='1'`,'invalid portable file leaves appearance unchanged');
    const exportedAppearance=await evaluate(`(async()=>{
      const createUrl=URL.createObjectURL,click=HTMLAnchorElement.prototype.click;
      let saved;
      URL.createObjectURL=blob=>{saved=blob;return createUrl(blob)};
      HTMLAnchorElement.prototype.click=function(){};
      try {
        [...document.querySelectorAll('.ri-appearance-transfer button')].find(b=>b.textContent==='Export appearance').click();
        return JSON.parse(await saved.text());
      } finally {URL.createObjectURL=createUrl;HTMLAnchorElement.prototype.click=click;}
    })()`);
    assert.equal(exportedAppearance.format,'language-apps-appearance');
    assert.equal(exportedAppearance.translationScale,135);
    assert.equal(exportedAppearance.accent,'#2563EB');
    assert.equal(exportedAppearance.learningPreferences,undefined);
    await evaluate(`(()=>{const set=(selector,value)=>{
      const control=document.querySelector(selector);control.value=value;
      control.dispatchEvent(new Event('change',{bubbles:true}));
    };set('[data-collection-layout]','grid');set('[data-layout-setting="tablet-split"]','on');
      set('[data-layout-setting="content-width"]','55');set('[data-layout-setting="sidebar-width"]','16');
      document.querySelector('[data-settings-group="reading"] > details').open=false;
    })()`);
    await waitForPredicate(`localStorage.getItem('islands:settings-open:reading')==='off'&&document.body.dataset.listLayout==='grid'
      &&document.body.style.getPropertyValue('--preferred-sidebar-width')==='16rem'`,'settings layout and collapsed state are remembered');
    await clickSelector('[data-settings-group="language"] [data-change-study-language]');
    await clickSelector('[data-language="ja"]');
    await clickSelector('[data-language-continue]');
    await cdp('Page.removeScriptToEvaluateOnNewDocument',{identifier:catalogFixture.identifier});
    assert.equal(await waitForPredicate(`document.body?.dataset.riView==='course'&&document.querySelector('#app h1')?.textContent==='Islands'&&window.RI_BOOK?.units?.length===620`,'choosing Japanese opens its bundled course'),true);
    assert.equal(await evaluate(`document.querySelector('#library').hidden&&document.querySelector('#library').inert&&
      document.body.dataset.density==='compact'&&JSON.parse(localStorage.getItem('islands:appearance-v1')).density==='compact'`),true);
    assert.equal(await evaluate(`document.querySelectorAll('#app .ri-course-list-item [lang="ja"]').length`),5);
    assert.equal(await evaluate(`document.querySelector('#app [data-collection-layout]').value==='grid'`),true);
    await clickSelector('#app .ri-course-card [data-action="walk-island"]');
    assert.equal(await waitForPredicate(`document.querySelector('#app .journey h1')?.textContent.includes('Meeting your neighbours')`,'reading opens the island lesson'),true);
    for(const destination of ['study','review','progress','settings','islands']){
      const tab=`#app .ri-course-nav [data-page="${destination}"]`;
      await clickSelector(tab);
      assert.equal(await evaluate(`document.querySelector(${JSON.stringify(tab)}).getAttribute('aria-current')`),'page');
    }
    await evaluate(`(()=>{
      window.__savedCourseSpeech=RIEngine.prototype.speak;
      window.__courseVoiceAttempts=[];
      RIEngine.prototype.speak=async(text,options)=>{
        window.__courseVoiceAttempts.push([text,options.lang]);
        return {completed:false};
      };
    })()`);
    await clickSelector('#app .ri-course-card [data-action="walk-start"]');
    assert.equal(await waitForPredicate(`document.querySelector('#app')?.dataset.riCourseScreen==='player'&&!!document.querySelector('#app .walk-card [data-action="settings"]')`,'player shows voice recovery after speech is unavailable'),true);
    assert.equal(await evaluate(`window.__courseVoiceAttempts[0]?.[1]==='ja-JP'&&!document.querySelector('#app .ri-course-nav')`),true);
    await cdp('Emulation.setDeviceMetricsOverride',{width:820,height:480,deviceScaleFactor:1,mobile:true});
    assert.equal(await evaluate(`(()=>{const sidebar=document.querySelector('#app .ri-reader-sidebar');
      return getComputedStyle(sidebar).display==='grid'&&sidebar.querySelectorAll('button').length>1&&
      document.documentElement.scrollWidth===820&&!!document.querySelector('#app .ri-quick-appearance');
    })()`),true);
    await clickSelector('#app .ri-quick-appearance summary');
    await evaluate(`(()=>{const size=document.querySelector('#app .ri-quick-appearance [data-appearance-setting="studyScale"]');
      size.value='140';size.dispatchEvent(new Event('change',{bubbles:true}));
    })()`);
    assert.equal(await evaluate(`document.body.style.getPropertyValue('--study-scale')==='1.4'`),true);
    await clickScopedButton('#app .ri-quick-appearance','Reset reading appearance');
    await cdp('Emulation.clearDeviceMetricsOverride');
    await evaluate(`(()=>{
      const slider=document.querySelector('#app [data-player-seek]');
      slider.value='1';
      slider.dispatchEvent(new Event('change',{bubbles:true}));
    })()`);
    assert.match(await evaluate(`document.querySelector('#app [data-player-seek]').getAttribute('aria-valuetext')`),/^Line 2 of /);
    await clickSelector('#app [data-player-display] > summary');
    const courseDisplayBefore=await evaluate(`({
      line:document.querySelector('#app [data-player-seek]').value,
      speed:window.RenshuuIslands.getSnapshot().settings.speed,
      size:parseFloat(getComputedStyle(document.querySelector('#app .walk-script .english')).fontSize)
    })`);
    assert.equal(await evaluate(`document.querySelector('[data-course-optional-meaning]').open`),true);
    await clickSelector('#app [data-display-preference="courseMeaning"]');
    assert.equal(await evaluate(`document.querySelector('[data-course-optional-meaning]').open`),false);
    await clickSelector('#app [data-course-optional-meaning] > summary');
    assert.equal(await evaluate(`document.querySelector('[data-course-optional-meaning]').open`),true);
    await evaluate(`(()=>{
      const range=document.querySelector('#app [data-display-control="courseMeaningScale"]');
      range.value='150';range.dispatchEvent(new Event('change',{bubbles:true}));
    })()`);
    const courseDisplayAfter=await evaluate(`({
      line:document.querySelector('#app [data-player-seek]').value,
      speed:window.RenshuuIslands.getSnapshot().settings.speed,
      size:parseFloat(getComputedStyle(document.querySelector('#app .walk-script .english')).fontSize)
    })`);
    assert.equal(courseDisplayAfter.line,courseDisplayBefore.line);
    assert.equal(courseDisplayAfter.speed,courseDisplayBefore.speed);
    assert(Math.abs(courseDisplayAfter.size/courseDisplayBefore.size-1.5)<.001,'the English transcript changes size independently');
    const aidSwitch=key=>clickSelector('#app [data-display-preference="'+key+'"]');
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('.walk-script [data-player-romaji-line]')).display`),'none');
    await aidSwitch('playerRomaji');
    assert.notEqual(await evaluate(`getComputedStyle(document.querySelector('.walk-script [data-player-romaji-line]')).display`),'none');
    await aidSwitch('playerFurigana');
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('[data-course-preview] rt')).display`),'none');
    await aidSwitch('playerFurigana');
    const readingAidSizes=()=>evaluate(`[
      parseFloat(getComputedStyle(document.querySelector('.walk-script [data-player-romaji-line]')).fontSize),
      parseFloat(getComputedStyle(document.querySelector('[data-course-preview] rt')).fontSize),
      parseFloat(getComputedStyle(document.querySelector('.walk-script .kana')).fontSize)
    ]`);
    const aidSizesBefore=await readingAidSizes();
    await evaluate(`(()=>{
      for(const [key,value] of [['courseRomajiScale','150'],['courseFuriganaScale','180']]){
        const input=document.querySelector('#app [data-display-control="'+key+'"]');
        input.value=value;input.dispatchEvent(new Event('change',{bubbles:true}));
      }
    })()`);
    const aidSizesAfter=await readingAidSizes();
    assert.deepEqual(aidSizesAfter,[aidSizesBefore[0]*1.5,aidSizesBefore[1]*1.8,aidSizesBefore[2]]);
    assert.equal(await evaluate(`document.querySelector('#app [data-player-seek]').value`),courseDisplayBefore.line);


    await clickSelector('#app .ri-course-player-top [data-page="islands"]');
    assert.match(await evaluate(`document.querySelector('#app .ri-course-card').textContent`),/Line 2 of /);
    await evaluate(`RIEngine.prototype.speak=window.__savedCourseSpeech`);
    await reloadAndWait();
    assert.equal(await waitForPredicate(`document.body?.dataset.riView==='course'&&/Line 2 of /.test(document.querySelector('#app .ri-course-card')?.textContent)`,'course entry and line bookmark restored after reload'),true);
    assert.equal(await evaluate(`document.body.dataset.courseMeaning`),'false');
    assert.equal(await evaluate(`document.body.dataset.playerRomaji`),'true');
    assert.equal(await evaluate(`document.documentElement.style.getPropertyValue('--ri-course-furigana-scale')`),'1.8');
    assert.equal(await evaluate(`document.documentElement.style.getPropertyValue('--ri-course-meaning-scale')`),'1.5');
    await clickSelector('[data-action="show-library"]');
    assert.equal(await waitForPredicate(`document.body?.dataset.riView==='library'&&document.querySelector('#app')?.hidden&&document.activeElement?.dataset.courseEntry==='islands'`,'keyboard focus returns to the Japanese course link'),true);
    await reloadAndWait();
    assert.equal(await waitForPredicate(`document.body?.dataset.riView==='library'&&document.querySelector('.library-brand')?.textContent==='Shima Sanpo'&&document.querySelector('#library')?.dataset.ready==='true'&&!!${buttonExpr('Create')}`,'explicit library selection persists after reload'),true);
    assert.equal(await evaluate(`localStorage.getItem('islands:learn')`),'ja');
    await evaluate(`document.querySelector('#library .skip-link').click()`);
    assert.equal(await evaluate('document.activeElement.id'),'library-main');
    await clickButton('Create');
    assert.equal(await waitForPredicate(`document.activeElement===document.querySelector('#library textarea')`,'focused sentence paste field'),true);
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('#library .skip-link')).clipPath`),'inset(50%)');
    await evaluate(`window.__aiRequests=[];window.__consents=[];window.confirm=message=>(window.__consents.push(message),true);window.fetch=async(url,init)=>{if(String(url).includes('/interactions')){window.__aiRequests.push({body:JSON.parse(init.body),key:init.headers['x-goog-api-key']});return new Response(JSON.stringify({steps:[{type:'model_output',content:[{type:'text',text:JSON.stringify({naturalMeaning:'Call me when you get home, okay?',structure:'A time condition followed by a soft request.',grammar:[{text:'帰ったら',explanation:'Marks the time condition.',sourceStart:0,sourceEnd:4},{text:'電話して',explanation:'A casual request.',sourceStart:4,sourceEnd:8},{text:'ね',explanation:'Softens the request.',sourceStart:8,sourceEnd:9}],register:'Casual.',ambiguity:''})}]}]}),{headers:{'Content-Type':'application/json'}})}throw Error('unexpected request')}`);
    await evaluate(`(()=>{const selects=document.querySelectorAll('.create-languages select');selects[0].value='ja';selects[0].dispatchEvent(new Event('change',{bubbles:true}));selects[1].value='en';selects[1].dispatchEvent(new Event('change',{bubbles:true}));const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | Call me when you get home, okay?\\n食べてから帰ります。 | I will go home after eating.';t.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    assert.equal(await waitForPredicate(`document.querySelectorAll('.create-line').length===2&&document.querySelector('.create-line.selected')?.textContent.includes('帰ったら電話してね。')`,'two pasted sentence previews'),true);
    await waitForStoreReady('analysis');
    await evaluate(`window.__idbLog=[];const originalTransaction=IDBDatabase.prototype.transaction;IDBDatabase.prototype.transaction=function(...args){const tx=originalTransaction.apply(this,args);tx.addEventListener('complete',()=>window.__idbLog.push({store:args[0],event:'complete'}));tx.addEventListener('abort',()=>window.__idbLog.push({store:args[0],event:'abort'}));return tx};`);
    await clickButton('Explain sentence');
    assert.equal(await waitForPredicate(`document.querySelector('.create-status')?.textContent.includes('Enter a Gemini key')`,'missing Gemini key status'),true);
    await evaluate(`(()=>{const d=document.querySelector('#library details');d.open=true;const k=[...d.querySelectorAll('input')].find(input=>input.type==='password');k.value='fixture-session-key';k.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    await clickButton('Explain sentence');
    assert.equal(await waitForPredicate(`document.querySelector('.create-status')?.textContent.includes('Explanation ready')`,'AI explanation completion'),true);
    assert.equal(await evaluate(`window.__consents.length`),1);
    assert.equal(await evaluate(`window.__aiRequests.length`),1);
    assert.equal(await evaluate(`window.__aiRequests[0].key`),'fixture-session-key');
    assert.equal(await evaluate(`sessionStorage.length`),0);
    assert.equal(await evaluate(`Object.keys(localStorage).some(key=>localStorage.getItem(key).includes('fixture-session-key'))`),false);
    assert.match(await evaluate(`window.__aiRequests[0].body.input`),/帰ったら電話してね。/);
    assert.match(await evaluate(`window.__aiRequests[0].body.input`),/studyLanguage/);
    await evaluate(`(()=>{const input=document.querySelector('.create-line input');input.value='changed meaning';input.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    assert.equal(await waitForPredicate(`!document.querySelector('.create-line .explanation-output')`,'meaning edit invalidation'),true);
    await evaluate(`window.__savedFixtureFetch=window.fetch;window.__networkGates=[];window.fetch=async(url,init)=>{if(String(url).includes('/interactions'))await new Promise(resolve=>window.__networkGates.push(resolve));return window.__savedFixtureFetch(url,init)}`);
    await clickButton('Explain sentence');
    assert.equal(await waitForPredicate(`!!document.querySelector('[aria-label="Cancel explanation"]')&&window.__networkGates.length===1`,'in-flight single explanation'),true);
    await evaluate(`(()=>{const input=document.querySelector('.create-line input');input.value='edited while request is running';input.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    await evaluate(`window.__networkGates.shift()()`);
    await evaluate(`window.__staleExplanation`);
    assert.equal(await evaluate(`!!document.querySelector('.create-line .explanation-output')`),false);
    await evaluate(`window.fetch=window.__savedFixtureFetch`);
    await clickButton('Explain sentence');
    assert.equal(await waitForPredicate(`document.querySelector('.create-status')?.textContent.includes('Explanation ready')`,'single explanation retry'),true);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | edited while request is running\\n帰ったら電話してね。 | Bulk second\\n帰ったら電話してね。 | Bulk third';t.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    await evaluate(`window.__networkGates=[];window.fetch=async(url,init)=>{if(String(url).includes('/interactions'))await new Promise(resolve=>window.__networkGates.push(resolve));return window.__savedFixtureFetch(url,init)}`);
    const beforeBulk=await evaluate(`window.__aiRequests.length`);
    await clickButton('Explain all 3 lines');
    assert.equal(await waitForPredicate(`!!document.querySelector('[aria-label="Cancel explanation"]')&&window.__networkGates.length===1`,'first bulk request in flight'),true);
    await clickSelector('[aria-label="Cancel explanation"]','cancel explanation');
    await evaluate(`window.__networkGates.shift()()`);
    assert.equal(await waitForPredicate(`!document.querySelector('[aria-label="Cancel explanation"]')`,'cancelled bulk request settled'),true);
    assert.equal(await evaluate(`window.__aiRequests.length`),beforeBulk+1);
    await clickButton('Explain all 3 lines');
    assert.equal(await waitForPredicate(`!!document.querySelector('[aria-label="Cancel explanation"]')&&window.__networkGates.length===1`,'bulk request before draft edit'),true);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | edited while request is running\\n帰ったら電話してね。 | Bulk second\\nUnconfirmed new sentence | New after consent';t.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    await evaluate(`window.__networkGates.shift()()`);
    assert.equal(await waitForPredicate(`!document.querySelector('[aria-label="Cancel explanation"]')`,'edited bulk request discarded'),true);
    assert.equal(await evaluate(`window.__aiRequests.length`),beforeBulk+2);
    assert.match(await evaluate(`window.__aiRequests.at(-1).body.input`),/Bulk second/);
    assert.doesNotMatch(await evaluate(`window.__aiRequests.at(-1).body.input`),/New after consent/);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | edited while request is running\\n帰ったら電話してね。 | Bulk second\\n帰ったら電話してね。 | Bulk third';t.dispatchEvent(new Event('input',{bubbles:true}));window.fetch=window.__savedFixtureFetch})()`);
    await clickButton('Explain all 3 lines');
    assert.equal(await waitForPredicate(`window.__aiRequests.length===${beforeBulk+4}&&document.querySelector('.create-status')?.textContent.includes('Bulk explanation finished')`,'bulk retry completion'),true);
    const consentCount=await evaluate(`window.__consents.length`);
    await evaluate(`(()=>{const d=document.querySelector('#library details'),key=[...d.querySelectorAll('input')].find(input=>input.type==='password');key.value='';key.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    await cdp('Network.enable');
    await cdp('Network.emulateNetworkConditions',{offline:true,latency:0,downloadThroughput:0,uploadThroughput:0});
    await clickButton('Explain sentence');
    assert.equal(await waitForPredicate(`(document.querySelector('.create-status')?.textContent||'').toLowerCase().includes('restored from this device')`,'offline explanation cache restoration'),true);
    assert.equal(await evaluate(`window.__consents.length`),consentCount);
    await cdp('Network.emulateNetworkConditions',{offline:false,latency:0,downloadThroughput:0,uploadThroughput:0});
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value=Array.from({length:500},(_,i)=>'line '+i+' | meaning '+i).join('\\n');t.dispatchEvent(new Event('input',{bubbles:true}));document.querySelector('[aria-label="Choose selected sentence"]').value='499';document.querySelector('[aria-label="Choose selected sentence"]').dispatchEvent(new Event('change',{bubbles:true}));})()`);
    assert.equal(await waitForPredicate(`document.querySelectorAll('.create-line').length===5`,'bounded list preview'),true);
    assert.match(await evaluate(`document.querySelector('.create-line p').textContent`),/^line 499/);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | Call me when you get home, okay?\\n食べてから帰ります。 | I will go home after eating.';t.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    assert.equal(await waitForPredicate(`document.querySelectorAll('.create-line').length===2`,'two sentence previews after bulk fixture'),true);
    await evaluate(`(()=>{const chooser=document.querySelector('[aria-label=\"Choose selected sentence\"]');chooser.value='0';chooser.dispatchEvent(new Event('change',{bubbles:true}))})()`);
    assert.equal(await waitForPredicate(`document.querySelector('.create-line.selected')?.textContent.includes('帰ったら電話してね。')`,'first sentence selected after bulk fixture'),true);
    await evaluate(`document.querySelector('.create-line').scrollIntoView()`);
    await cdp('Emulation.setDeviceMetricsOverride',{width:1280,height:900,deviceScaleFactor:1,mobile:false});
    const desktopMetrics=await cdp('Page.getLayoutMetrics');
    await cdp('Page.captureScreenshot',{format:'png',captureBeyondViewport:true,clip:{x:0,y:0,width:1280,height:Math.min(4500,desktopMetrics.cssContentSize.height),scale:1}}).then(image=>writeFile(path.join(cache,'create-desktop.png'),Buffer.from(image.data,'base64')));
    const ax=await cdp('Accessibility.getFullAXTree');
    assert(ax.nodes.some(node=>node.name?.value==='Explain sentence'));
    assert(await evaluate(`Math.abs(document.querySelector('#library textarea').getBoundingClientRect().width-document.querySelector('#library textarea').parentElement.getBoundingClientRect().width)<2`));
    assert.equal(await evaluate(`document.querySelector('#library textarea').value.includes('帰ったら電話してね。'),true`),true);
    const speechFixture=await cdp('Page.addScriptToEvaluateOnNewDocument',{source:`window.__speechUtterances=[];window.__fakeSpeech={paused:false,speaking:false,getVoices:()=>[{lang:'ja',localService:true,voiceURI:'test',name:'test'}],speak(utterance){window.__speechUtterances.push(utterance);this.speaking=true},cancel(){this.speaking=false;this.paused=false},pause(){this.paused=true},resume(){this.paused=false}};Object.defineProperty(window,'speechSynthesis',{configurable:true,value:window.__fakeSpeech});window.SpeechSynthesisUtterance=class{constructor(text){this.text=text;this.lang='';this.voice=null;this.rate=1}};`});await reloadAndWait();await cdp('Page.removeScriptToEvaluateOnNewDocument',{identifier:speechFixture.identifier});
    await clickButton('Create');
    assert.equal(await waitForPredicate(`document.querySelector('#library textarea')?.value.includes('帰ったら電話してね。')`,'durable draft restored'),true);
    assert.equal(await evaluate(`document.querySelector('#library textarea').value`),'帰ったら電話してね。 | Call me when you get home, okay?\n食べてから帰ります。 | I will go home after eating.');
    assert.equal(await waitForPredicate(`document.querySelectorAll('.create-line').length===2&&[...document.querySelectorAll('.create-line input')].map(input=>input.value).join('|')==='Call me when you get home, okay?|I will go home after eating.'`,'restored meanings and save preview ready'),true);
    await clickButton('Save island');
    assert.equal(await waitForPredicate(`[...document.querySelectorAll('#library button')].some(b=>b.textContent.trim().startsWith('Start listening')&&!b.disabled)`,'saved island and start-listening offer'),true);
    await evaluate(`window.speechSynthesis.getVoices=()=>[{lang:'ja',localService:true,voiceURI:'test',name:'test'}];window.__speechUtterances=[];localStorage.setItem('islands:mean','fr');`);
    await clickButtonStarting('Start listening');
    assert.equal(await waitForPredicate(`[...document.querySelectorAll('#library button')].some(b=>b.textContent==='Pause')`,'walk playback started'),true);
    assert.equal(await waitForPredicate(`document.querySelector('#library').innerText.includes('Call me when you get home, okay?')`,'new island meaning language preferred on explicit switch'),true);
    assert.equal(await evaluate(`localStorage.getItem('islands:mean')`),'fr');
    await evaluate(`window.__speechUtterances[0].onboundary({name:'word',charIndex:4})`);
    await clickSelector('.library-reader-options summary','open display options without interrupting playback');
    const displayBefore=await evaluate(`({
      utterances:window.__speechUtterances.length,
      line:document.querySelector('[data-library-line]').textContent,
      rate:document.querySelector('.library-reader select').value,
      progress:document.querySelector('.ri-reading-progress').value
    })`);
    await evaluate(`document.querySelector('[data-display-preference="bold"]').focus()`);
    await clickSelector('[data-display-preference="bold"]','stronger study text while listening');
    assert.deepEqual(await evaluate(`({
      utterances:window.__speechUtterances.length,
      line:document.querySelector('[data-library-line]').textContent,
      rate:document.querySelector('.library-reader select').value,
      progress:document.querySelector('.ri-reading-progress').value
    })`),displayBefore);
    assert.equal(await evaluate(`window.__fakeSpeech.speaking && document.activeElement.dataset.displayPreference==='bold'`),true);
    assert.equal(await evaluate(`getComputedStyle(document.querySelector('[data-reading-form="text"]')).fontWeight`),'700');

    await clickButton('Create');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create view opened for voice checkpoint'),true);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | Call me when you get home, okay?';t.dispatchEvent(new Event('input',{bubbles:true}))})()`);
    assert.equal(await waitForPredicate(`!!${buttonExpr('Preview voice')}`,'enabled voice preview control'),true);
    assert.match(await evaluate(`document.querySelector('.voice-preview-help').textContent`),/bookmark stay here/);
    const beforePreview=await evaluate(`window.__speechUtterances.length`);
    await clickButton('Preview voice');
    assert.equal(await waitForPredicate(`window.__speechUtterances.length===${beforePreview+1}`,'voice preview started'),true);
    assert.match(await evaluate(`window.__speechUtterances.at(-1).text`),/^帰ったら電話してね。/);
    await evaluate(`window.__speechUtterances.at(-1).onend()`);
    assert.match(await evaluate(`window.__speechUtterances.at(-1).text`),/^電話してね。/);
    await clickButton('Back to islands');
    assert.equal(await waitForPredicate(`[...document.querySelectorAll('#library button')].some(b=>b.textContent==='Pause')`,'same walk resumes after preview'),true);
    await clickButton('Create');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create for stale preview test'),true);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | Call me when you get home, okay?';t.dispatchEvent(new Event('input',{bubbles:true}))})()`);
    await clickButton('Preview voice');
    const staleCount=await evaluate(`window.__speechUtterances.length`);
    await clickButton('Back to islands');
    await evaluate(`window.__speechUtterances.at(-1).onend()`);
    assert.equal(await evaluate(`window.__speechUtterances.length`),staleCount);
    assert.equal(await evaluate(`[...document.querySelectorAll('#library button')].some(b=>b.textContent==='Resume')`),true);
    await clickButton('Resume');
    await clickButton('Pause');
    await clickButton('Create');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create for paused-preview test'),true);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | Call me when you get home, okay?';t.dispatchEvent(new Event('input',{bubbles:true}))})()`);
    await clickButton('Preview voice');
    const pausedCount=await evaluate(`window.__speechUtterances.length`);
    await evaluate(`window.__speechUtterances.at(-1).onend()`);
    assert.equal(await evaluate(`window.__speechUtterances.length`),pausedCount);
    await clickButton('Back to islands');
    assert.equal(await evaluate(`[...document.querySelectorAll('#library button')].some(b=>b.textContent==='Resume')`),true);
    await clickButton('Resume');
    await clickButton('Pause');
    await clickButton('Create');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create before canceling preview'),true);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | Call me when you get home, okay?';t.dispatchEvent(new Event('input',{bubbles:true}))})()`);
    await clickButton('Preview voice');
    await clickButton('Back to islands');
    assert.equal(await evaluate(`[...document.querySelectorAll('#library button')].some(b=>b.textContent==='Resume')`),true);
    await clickSelector('.study','study word detail');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library dialog[open]')`,'reader analysis dialog open'),true);
    await clickButton('Explain sentence');
    assert.equal(await waitForPredicate(`document.querySelector('.sentence-explanation')?.innerText.includes('restored from this device')`,'reader reuses Create explanation cache'),true);
    assert.equal(await evaluate(`RI_AI.hasGeminiKeyForSession()`),false);
    await cdp('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
    await cdp('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
    assert.equal(await waitForPredicate(`!document.querySelector('#library dialog[open]')`,'reader analysis dialog closed'),true);
    await clickButton('Create');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create view reopened for append test'),true);
    await evaluate(`(()=>{const selects=document.querySelectorAll('.create-languages select');selects[0].value='ja';selects[0].dispatchEvent(new Event('change',{bubbles:true}));selects[1].value='en';selects[1].dispatchEvent(new Event('change',{bubbles:true}));const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | Call me when you get home, okay?\\n今日は練習します。 | I am practicing today.\\n今日は練習します。 | I am practicing today.\\n今日は練習します。 | I study today.';t.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    assert.equal(await waitForPredicate(`!!document.querySelector('[aria-label="Destination island"] option[value]:not([value="new"])')`,'append destination available'),true);
    await evaluate(`(()=>{const s=document.querySelector('[aria-label="Destination island"]');s.value=[...s.options].find(o=>o.textContent.startsWith('Append to My sentences')).value;s.dispatchEvent(new Event('change',{bubbles:true}));})()`);
    assert.equal(await waitForPredicate(`document.querySelector('[aria-label="Destination island"]')?.value!=='new'`,'append destination selected'),true);
    const appendTarget=await evaluate(`document.querySelector('[aria-label="Destination island"]').value`);
    await clickButton('Save island');
    assert.equal(await waitForPredicate(`document.querySelector('.create-status')?.textContent.includes('Saved.')`,'append save completion'),true);
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create form reset for duplicate retry'),true);
    await evaluate(`(()=>{const selects=document.querySelectorAll('.create-languages select');selects[0].value='ja';selects[0].dispatchEvent(new Event('change',{bubbles:true}));selects[1].value='en';selects[1].dispatchEvent(new Event('change',{bubbles:true}));const t=document.querySelector('#library textarea');t.value='帰ったら電話してね。 | Call me when you get home, okay?\\n今日は練習します。 | I am practicing today.\\n今日は練習します。 | I am practicing today.\\n今日は練習します。 | I study today.';t.dispatchEvent(new Event('input',{bubbles:true}));})()`);
    assert.equal(await waitForPredicate(`document.querySelectorAll('.create-line').length===4`,'four rows before retry save'),true);
    await evaluate(`(()=>{const s=document.querySelector('[aria-label="Destination island"]');s.value=${JSON.stringify(appendTarget)};s.dispatchEvent(new Event('change',{bubbles:true}));})()`);
    assert.equal(await waitForPredicate(`document.querySelector('[aria-label="Destination island"]')?.value===${JSON.stringify(appendTarget)}`,'same append destination restored'),true);
    await clickButton('Save island');
    assert.equal(await waitForPredicate(`document.querySelector('.create-status')?.textContent.includes('Every line is already in this island')`,'idempotent retry save completion'),true);
    const saved=await evaluate(`new Promise((resolve,reject)=>{const r=indexedDB.open('shima-library',3);r.onsuccess=()=>{const db=r.result,tx=db.transaction('personal','readonly'),q=tx.objectStore('personal').getAll();q.onsuccess=()=>resolve(q.result);q.onerror=()=>reject(q.error)}})`);
    assert.equal(saved.length,1);
    assert.equal(saved[0].islands[0].items.length,5);
    assert.equal(saved[0].islands[0].items.filter(item=>item.text.trim()==='今日は練習します。'&&item.translation.en==='I am practicing today.').length,2,JSON.stringify(saved[0].islands[0].items));
    assert.equal(new Set(saved[0].islands[0].items.map(item=>item.id)).size,5);
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create view for word star'),true);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='帰ったら連絡します。 | I will contact you after I get home.';t.dispatchEvent(new Event('input',{bubbles:true}));document.querySelector('.create-line')?.scrollIntoView()})()`);
    assert.equal(await waitForPredicate(`!!document.querySelector('.create-analysis .word-chip')`,'inflected search word rendered'),true);
    await clickSelector('.create-analysis .word-chip','inflected search word');
    await clickButton('Find in islands');
    assert.equal(await waitForPredicate(`!![...document.querySelectorAll('.occurrence-row button')].find(button=>button.textContent.includes('帰ったら電話してね。'))`,'surface occurrence found by dictionary form'),true);
    const beforeOccurrenceVoice=await evaluate(`window.__speechUtterances.length`);
    await clickButtonStarting('Play occurrence');
    assert.equal(await waitForPredicate(`window.__speechUtterances.length===${beforeOccurrenceVoice+1}`,'occurrence playback started'),true);
    assert.match(await evaluate(`window.__speechUtterances.at(-1).text`),/帰ったら電話してね。/);
    await evaluate(`window.__speechUtterances.at(-1).onend()`);
    await clickButtonStarting('Open My sentences · 帰ったら電話してね。');
    assert.equal(await waitForPredicate(`document.querySelector('#library h2')?.textContent==='My sentences · 1 / 5'`,'occurrence opened at matching island line'),true);
    await evaluate(`window.prompt=()=> 'My sentences'`);
    await evaluate(`localStorage.setItem('islands:wordmean','off')`);
    await evaluate(`(()=>{
      window.__savedAnalyze=RISentenceAnalysis.analyze;
      document.querySelector('.study').focus();
      RISentenceAnalysis.analyze=(...args)=>new Promise(resolve=>{
        window.__releaseLookup=()=>resolve(window.__savedAnalyze(...args));
      });
    })()`);
    const inspectionStart=performance.now();
    await clickSelector('.study','open lookup while dictionary result is held');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library dialog[open]') && !!window.__releaseLookup`,'inspection opens before dictionary lookup resolves'),true);
    t.diagnostic('Inspection ready in '+(performance.now()-inspectionStart).toFixed(1)+' ms with the lookup held');
    assert.match(await evaluate(`document.querySelector('#library dialog [role="status"]').textContent`),/Looking up words/);
    await cdp('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
    await cdp('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
    assert.equal(await waitForPredicate(`!document.querySelector('#library dialog') && document.activeElement.matches('.study')`,'Escape restores the original word action while lookup is pending'),true);
    await evaluate(`(async()=>{RISentenceAnalysis.analyze=window.__savedAnalyze;window.__releaseLookup();await new Promise(resolve=>setTimeout(resolve,0))})()`);
    assert.equal(await evaluate(`!!document.querySelector('#library dialog')`),false);
    await clickSelector('.study','course reader line for teaching example');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library dialog[open]')`,'course analysis dialog for example'),true);
    await clickSelector('.grammar-chip','course grammar phrase');
    assert.equal(await evaluate(`!document.querySelector('.analysis-detail')?.innerText.includes('Call me when you get home.')`),true,'hidden translation setting hides bilingual teaching example text');
    await clickButton('Star word with source sentence');
    assert.equal(await waitForPredicate(`document.querySelector('.analysis-detail [role="status"]')?.textContent.includes('Saved with its source')`,'saved item announces durable success'),true);
    assert.equal(await evaluate(`window.RIWebSentenceTools.storage('starred','getAll').then(records=>records.some(record=>record.sourceContext?.item&&record.sourceSentence.trim()==='帰ったら電話してね。'&&record.meaning===''))`),true,'star keeps source identity but excludes hidden meanings');
    await clickButton('View starred words');
    await clickSelector('[data-open-star-source]','open the source from the saved word');
    assert.equal(await waitForPredicate(`document.activeElement?.hasAttribute('data-library-line') && document.activeElement.textContent==='My sentences · 1 / 5'`,'return to the same source line and focus its heading'),true);
    assert.match(await evaluate(`document.querySelector('.library-reader [data-reading-form="@en"]').textContent`),/Call me when you get home/);
    await clickSelector('.study','reopen the source lookup');
    await clickSelector('.grammar-chip','open the same phrase');
    await waitForPredicate(`[...document.querySelectorAll('.analysis-detail button')].some(button=>button.textContent==='Remove star')`,'existing star is available after reopening');
    await clickScopedButton('.analysis-detail','Remove star');
    assert.equal(await waitForPredicate(`document.querySelector('.analysis-detail [role="status"]')?.textContent==='Star removed.'`,'star deletion is complete'),true);
    await clickButton('Add this example to a personal island');
    assert.equal(await waitForPredicate(`new Promise(resolve=>{const r=indexedDB.open('shima-library',3);r.onsuccess=()=>{const q=r.result.transaction('personal','readonly').objectStore('personal').getAll();q.onsuccess=()=>resolve(q.result.some(p=>p.islands.some(i=>i.name==='My sentences'&&i.items.length===6)));q.onerror=()=>resolve(false)}})`,'teaching example appended to matching personal island'),true);
    assert.equal(await evaluate(`new Promise(resolve=>{const r=indexedDB.open('shima-library',3);r.onsuccess=()=>{const q=r.result.transaction('personal','readonly').objectStore('personal').getAll();q.onsuccess=()=>{const item=q.result.flatMap(p=>p.islands).find(i=>i.name==='My sentences').items.at(-1);resolve(!item.translation?.en)};q.onerror=()=>resolve(false)}})`),true,'hidden translation is not copied into the personal example');
    assert.equal(await evaluate(`window.RIWebSentenceTools.addExample('帰ったら電話してね。','','ja','en','My sentences').then(result=>result.duplicate)`),true,'re-adding the exact example pair is reported as a duplicate');
    assert.equal(await waitForPredicate(`new Promise(resolve=>{const r=indexedDB.open('shima-library',3);r.onsuccess=()=>{const q=r.result.transaction('personal','readonly').objectStore('personal').getAll();q.onsuccess=()=>resolve(q.result.some(p=>p.islands.some(i=>i.name==='My sentences'&&i.items.length===6)));q.onerror=()=>resolve(false)}})`,'identical teaching example was not duplicated'),true);
    await cdp('Input.dispatchKeyEvent',{type:'keyDown',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
    await cdp('Input.dispatchKeyEvent',{type:'keyUp',key:'Escape',code:'Escape',windowsVirtualKeyCode:27});
    assert.equal(await waitForPredicate(`!document.querySelector('#library dialog[open]')`,'course detail dismissed after example save'),true);
    await evaluate(`localStorage.setItem('islands:wordmean','on')`);
    await clickButton('Create');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create reopened after occurrence jump'),true);
    await evaluate(`(()=>{const t=document.querySelector('#library textarea');t.value='今日は練習します。 | I will study today.';t.dispatchEvent(new Event('input',{bubbles:true}));document.querySelector('.create-line')?.scrollIntoView()})()`);
    assert.equal(await waitForPredicate(`!!document.querySelector('.create-analysis .word-chip')`,'local word analysis rendered'),true);
    await clickSelector('.create-analysis .word-chip','starred word chip');
    await clickButton('Star word with source sentence');
    assert.equal(await waitForPredicate(`new Promise(resolve=>{const r=indexedDB.open('shima-library',3);r.onsuccess=()=>{const q=r.result.transaction('starred','readonly').objectStore('starred').getAll();q.onsuccess=()=>resolve(q.result.length>0);q.onerror=()=>resolve(false)}})`,'word star persisted'),true);
    const starred=await evaluate(`new Promise(resolve=>{const r=indexedDB.open('shima-library',3);r.onsuccess=()=>{const q=r.result.transaction('starred','readonly').objectStore('starred').getAll();q.onsuccess=()=>resolve(q.result)}})`);
    t.diagnostic('starred records: '+JSON.stringify(starred));
    await clickButton('View starred words');
    assert.equal(await waitForPredicate(`document.querySelector('.starred-detail')?.innerText.includes('今日は練習します。')`,'starred source sentence shown'),true);
    await clickScopedButton('.starred-detail','Remove star');
    assert.equal(await waitForPredicate(`document.querySelector('.starred-detail')?.innerText.includes('No starred words yet')`,'star removal reflected in UI'),true);
    await evaluate(`document.querySelector('.starred-detail')?.remove();document.querySelector('.analysis-detail')?.remove()`);
    await evaluate(`document.querySelector('.create-line').scrollIntoView()`);
    await cdp('Emulation.setDeviceMetricsOverride',{width:360,height:780,deviceScaleFactor:1,mobile:true});
    const mobileMetrics=await cdp('Page.getLayoutMetrics');
    await cdp('Page.captureScreenshot',{format:'png',captureBeyondViewport:true,clip:{x:0,y:0,width:360,height:Math.min(4500,mobileMetrics.cssContentSize.height),scale:1}}).then(image=>writeFile(path.join(cache,'create-mobile.png'),Buffer.from(image.data,'base64')));
    assert(await evaluate(`!!document.querySelector('.create-line')`));
    const languageSamples={fr:['parlé','parler'],es:['hablado','hablar'],de:['gesprochen','sprechen'],pt:['falado','falar'],it:['parlato','parlare'],nl:['gesproken','spreken']};
    for(const language of Object.keys(languageSamples))await evaluate(`RISentenceAnalysis.downloadDictionary(${JSON.stringify(language)},'en')`);
    await cdp('Network.enable');
    await cdp('Network.emulateNetworkConditions',{offline:true,latency:0,downloadThroughput:0,uploadThroughput:0});
    await reloadAndWait();
    for(const [language,[surface,base]] of Object.entries(languageSamples)){
      const result=await evaluate(`RISentenceAnalysis.analyze(${JSON.stringify(surface)},${JSON.stringify(language)},'en').then(result=>({available:result.dictionaryAvailable,base:result.tokens[0].base,source:result.tokens[0].entry?.sourceUrl}))`);
      assert.equal(result.available,true,language);assert.equal(result.base,base,language);assert.match(result.source,/wiktionary\.org\/wiki\//,language);
    }
    await evaluate(`(()=>{const key='islands:create-draft-v1',draft=JSON.parse(localStorage.getItem(key));draft.study='ja';draft.meaning='en';draft.source='帰ったら電話してね。 | edited while request is running';draft.selected=0;draft.explanations={};localStorage.setItem(key,JSON.stringify(draft));})()`);
    await reloadAndWait();
    assert.equal(await waitForPredicate(`document.readyState==='complete'&&document.querySelector('#library')?.dataset.ready==='true'&&!!document.querySelector('#library button')`),true,'new offline document booted the library');
    await clickSelector('[data-course-entry="islands"]');
    assert.equal(await waitForPredicate(`document.body?.dataset.riView==='course'&&window.RI_BOOK?.units?.length===620`,'bundled Japanese course opens from the offline cache'),true);
    await clickSelector('[data-action="show-library"]');
    await evaluate(`window.__offlineConsents=0;window.confirm=()=>{window.__offlineConsents++;return true};window.__offlineRequests=0;window.fetch=async()=>{window.__offlineRequests++;throw Error('offline fixture')};`);
    assert.equal(await waitForPredicate(`[...document.querySelectorAll('#library button')].some(b=>b.textContent==='Create')`),true,'Create destination rendered after offline reload');
    await clickButton('Create');
    assert.equal(await waitForPredicate(`!!document.querySelector('#library textarea')`,'Create destination after offline startup'),true);
    assert.equal(await waitForPredicate(`document.querySelectorAll('.create-line').length===1&&document.querySelector('.create-line')?.innerText.includes('帰ったら電話してね。')`,'restored draft preview after offline startup'),true);
    await waitForStoreReady('analysis');
    await clickButton('Explain sentence');
    await waitForPredicate(`(document.querySelector('.create-status')?.textContent||'').toLowerCase().includes('restored from this device')`);
    const restoredStatus=await evaluate(`document.querySelector('.create-status').textContent`);
    assert.match(restoredStatus,/restored from this device/i,'expected an explanation cache hit after a completed offline reload');
    assert.equal(await evaluate(`window.__offlineConsents`),0);
    assert.equal(await evaluate(`window.__offlineRequests`),0);
    await evaluate(`['learn','appearance','accent','density','app-text-size','appearance-v1'].forEach(key=>localStorage.removeItem('islands:'+key))`);
    await reloadAndWait();
    await clickSelector('[data-language="ja"]');
    await clickSelector('[data-language-continue]');
    await evaluate(`(()=>{const density=document.querySelector('[data-appearance-setting="density"]');
      density.value='large';density.dispatchEvent(new Event('change',{bubbles:true}));
    })()`);
    await clickSelector('[data-setup-skip]');
    assert.equal(await waitForPredicate(`document.body.dataset.riView==='course'&&document.body.dataset.density==='standard'&&
      document.body.dataset.appAppearance==='system'&&localStorage.getItem('islands:learn')==='ja'&&
      JSON.parse(localStorage.getItem('islands:appearance-v1')).density==='standard'&&document.body.style.getPropertyValue('--app-text-scale')==='1'`,'skipping preview uses Standard and device text size in the Japanese course'),true);
    t.diagnostic('screenshots: '+path.join(cache,'create-desktop.png')+' and create-mobile.png');
  } finally {
    try{ws?.close()}catch{};
    if(target)await fetch(`http://127.0.0.1:${(new URL(target.webSocketDebuggerUrl)).port}/json/close/${target.id}`).catch(()=>{});
    if(browser){browser.kill('SIGTERM');await Promise.race([once(browser,'exit'),new Promise(resolve=>setTimeout(resolve,1000))]);}
    server.close();await rm(dir,{recursive:true,force:true,maxRetries:5,retryDelay:200});
  }
});
