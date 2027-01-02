const root = document.querySelector('#library');
let surface=root;
let readerOptionsOpen=false;
const voices = window.speechSynthesis;
const state = {reviews:new Map(),personal:[],personalKeys:new WeakMap(),courses:[],catalog:[],index:0,createOpen:false,readerMeaningLanguage:null,choosingLanguage:false,languageCandidate:''};
let messages, notice, active, paused, generation = 0, voicePreviewGeneration = 0, voicePreviewUtterance = null;
let importingPack=false;
const draftKey='create-draft-v1';
const viewKey='entry-view-v1';
const courseLinks=new Set(['#course','#islands','#walk','#exams','#kanji']);
let createDraft=readDraft(selectedLanguage());
let explanationGeneration=0;
let activeExplanationRun=null;
let explanationCancelButton=null;
let availabilitySequence=0;
let startupReady=false;
let startupFailed=false;
let openingCourse=false;
let choosingInitialView=false;
let setupDraft=null;
let setupLearning=null;
let setupAdvancedOpen=false;
const systemAppearance=window.matchMedia('(prefers-color-scheme: dark)');
let courseLoadError;
let catalogRequest;
let catalogStatus='idle';
const learningPages=[['islands','waves'],['create','plus'],['study','book'],['review','repeat'],['progress','check'],['settings','settings']];
state.page='islands';
function get(key,fallback='') {
  try { return localStorage.getItem('islands:'+key) ?? fallback; } catch { return fallback; }
}
function put(key,value) {
  try {
    localStorage.setItem('islands:'+key,value);
    return true;
  } catch(e) {
    failure(e);
    return false;
  }
}
function baseLanguage(code) { return (code||'').toLowerCase().split('-')[0]; }
function selectedLanguage() { return get('learn'); }
function inSelectedLanguage(code) { return Boolean(code&&selectedLanguage()&&baseLanguage(code)===baseLanguage(selectedLanguage())); }
function selectedMeaning() { return get('mean:'+selectedLanguage(),get('mean','en')); }
window.RICanOpenJapanese=()=>baseLanguage(selectedLanguage())==='ja';
window.RIInterfaceLanguage=()=> (locales[get('ui','en')]||locales.en).tag;
window.RINavigationLabel=key=>locales[window.RIInterfaceLanguage()][key];
function readDraft(language) {
  if(!language)return null;
  for(const key of [draftKey,draftKey+':'+language]) {
    try {
      const draft=JSON.parse(get(key,'null'));
      if(draft?.study===language)return draft;
    } catch {}
  }
  return null;
}
function libraryStatus(message) {
  const shared=document.body.dataset.riView==='course'?document.querySelector('[data-shared-settings-notice]'):null;
  const output=shared||notice;
  if(output)output.textContent=message;
}
function failure(e) {
  libraryStatus(messages.error+' · '+e.message);
}
function explanationKey(text,study,meaning,supplied='') {
  return JSON.stringify(['ai-explanation-v1',text,study,meaning,supplied,RISentenceAnalysis.version]);
}
async function cachedExplanation(text,study,meaning,supplied='') {
  const key=explanationKey(text,study,meaning,supplied);
  const cached=await storage('analysis','get',key);
  return cached?.result||null;
}
async function storeExplanation(text,study,meaning,supplied,result) {
  const key=explanationKey(text,study,meaning,supplied);
  await storage('analysis','put',{key,createdAt:Date.now(),result},key);
  const records=await storage('analysis','entries');
  if(records.length>128) for(const [oldKey,record] of records.sort((a,b)=>a[1].createdAt-b[1].createdAt).slice(0,records.length-128)) await storage('analysis','delete',oldKey);
}
function el(parent,type,value) {
  const node = document.createElement(type);
  if (value !== undefined) node.textContent = value;
  parent.append(node);
  return node;
}
function action(parent,title,run,style='') {
  const button = el(parent,'button',title);
  button.type = 'button';
  button.className = style;
  button.onclick = async()=>{
    try { await run(); } catch (e) { failure(e); }
  };
  return button;
}
function select(parent,choices,value,change) {
  const node = el(parent,'select');
  for(const [key,name] of choices) el(node,'option',name).value = key;
  node.value = value;
  node.onchange = ()=>change(node.value);
  return node;
}
function field(parent,label,value='',multi=false) {
  const input = el(el(parent,'label',label),multi?'textarea':'input');
  input.value = value;
  input.dir = 'auto';
  if (multi) input.rows = 5;
  return input;
}
async function reload() {
  const [personal,reviews,courses,catalog]=await Promise.all([
    storage('personal','entries'),storage('reviews','getAll'),
    storage('courses','getAll'),storage('catalog','get','latest')
  ]);
  const seen=new Set();
  state.personal=[];
  state.personalKeys=new WeakMap();
  for(const [key,pack] of personal) {
    const content=packContentKey(pack);
    if(seen.has(content))continue;
    seen.add(content);
    state.personal.push(pack);
    state.personalKeys.set(pack,key);
  }
  state.reviews = new Map(reviews.map(row=>[row.key,row.record]));
  state.courses = courses;
  if(catalogStatus!=='ready')state.catalog = catalog || [];
  startupReady=true;
  startupFailed=false;
  render();
}
function render() {
  const ui = get('ui','en');
  messages = locales[ui] || locales.en;
  if(document.body.dataset.riView!=='course') {
    document.documentElement.lang = messages.tag;
    document.documentElement.dir = ['ar','ur'].includes(ui)?'rtl':'ltr';
  }
  const priorOptions=root.querySelector('.library-reader-options');
  if(priorOptions)readerOptionsOpen=priorOptions.open;
  const controls='summary,input,select,button';
  const optionFocus=priorOptions?[...priorOptions.querySelectorAll(controls)].indexOf(document.activeElement):-1;
  root.replaceChildren();
  surface=root;
  applyTypography();
  root.dataset.ready=String(startupReady);
  root.dataset.studyLanguage=selectedLanguage();
  const shell=Boolean(selectedLanguage()&&!state.choosingLanguage&&!choosingInitialView);
  const page=state.createOpen?'create':state.page;
  root.classList.toggle('ri-learning-shell',shell);
  root.dataset.learningScreen=shell?page:setupDraft?'setup':'welcome';
  if(document.body.dataset.riView==='library')applyLibraryAppearance();
  if(shell) {
    const skip=el(root,'a',messages.skipContent||'Skip to content');
    skip.className='skip-link';
    skip.href='#library-main';
    skip.onclick=event=>{event.preventDefault();surface.focus();};
  }
  const header = el(root,'header');
  header.className=shell?'library-topbar ri-course-top ri-learning-top':'library-topbar';
  el(header,'h1','Shima Sanpo').className='library-brand';
  if(shell) {
    el(header,'span',languageName(selectedLanguage())).className='ri-learning-language';
    const nav=el(root,'nav');
    nav.className='ri-course-nav ri-learning-nav';
    nav.ariaLabel=messages.learningNavigation||'Learning navigation';
    for(const [destination,icon] of learningPages){
      const button=action(nav,'',()=>goLearningPage(destination));
      button.dataset.learningPage=destination;
      if(page===destination)button.setAttribute('aria-current','page');
      const image=el(button,'span');
      image.className='ri-learning-tab-icon';
      image.dataset.icon=icon;
      image.setAttribute('aria-hidden','true');
      image.innerHTML=window.RIArt?.icon(icon,20)||'';
      el(button,'span',messages[destination]||destination);
    }
    surface=el(root,'div');
    surface.className='ri-learning-main';
    surface.id='library-main';
    surface.tabIndex=-1;
  } else interfaceLanguageControl(header);
  notice = el(surface,'output');
  notice.className='library-notice';
  if(choosingInitialView) {
    notice.textContent='Opening your islands…';
    action(header,'Library',()=>showLibrary());
    return;
  }
  if(courseLoadError)failure(courseLoadError);
  if(startupFailed)action(header,'Retry island loading',retryLibrary);
  if(setupDraft) setupAppearance();
  else if(state.choosingLanguage||!selectedLanguage()) languageChooser();
  else if(state.createOpen) createView();
  else if(state.pack&&state.readerPage===page) {
    reader();
    if(optionFocus>=0)root.querySelector('.library-reader-options')?.querySelectorAll(controls)[optionFocus]?.focus({preventScroll:true});
  }
  else if(page==='study')studyView();
  else if(page==='review')reviewView();
  else if(page==='progress')progressView();
  else if(page==='settings')settingsView();
  else library();
}
function interfaceLanguageControl(parent,refresh=render) {
  const labelText=messages.uiLanguage||'App language';
  const label=el(parent,'label');
  label.className='library-interface-language ri-setting-row';
  el(label,'span',labelText);
  const menu=select(label,Object.keys(locales).map(code=>[code,languageName(code,code)]),get('ui','en'),code=>{
    put('ui',code);
    refresh();
    document.querySelector('.library-menu-language')?.focus();
  });
  menu.className='library-menu-language';
  menu.ariaLabel=labelText;
}
<<<<<<< HEAD
const appearanceKey='appearance-v1';
const darkThemes=new Set(['dark','midnight','oled','contrast']);
function readAppearance(fallback='system') {
  let saved=null;
  try { saved=JSON.parse(get(appearanceKey,'null')); } catch {}
  const legacyTheme=get('appearance',fallback);
  return normalizeAppearance({
    theme:legacyTheme==='cream'?'paper':legacyTheme,accent:legacyAccents[get('accent')]||'default',
    density:get('density'),menuScale:Number(get('app-text-size','100')),...saved
  });
}
function saveAppearance(next) {
  if(!put(appearanceKey,JSON.stringify(normalizeAppearance(next))))return false;
  applyLibraryAppearance();
  return true;
}
function applyLibraryAppearance(legacyDark,preview) {
  const fallback=typeof legacyDark==='boolean'
    ?(legacyDark?'dark':'light')
    :(document.body.dataset.appAppearance||'system');
  const appearance=preview??setupDraft??readAppearance(fallback);
  const {theme,accent,density,lineSpacing,cardSpacing,icons}=appearance;
  const dark=darkThemes.has(theme)||theme==='system'&&systemAppearance.matches;
  const {dataset,style}=document.body;
  Object.assign(dataset,{appAppearance:theme,theme:dark?'dark':'light',density,lineSpacing,cardSpacing,icons,
    uiScale:String(appearance.uiScale),menuScale:String(appearance.menuScale),
    listLayout:get('list-layout','list'),tabletSplit:get('tablet-split','off')});
  for(const [field,property] of [['uiScale','--ui-scale'],['menuScale','--app-text-scale'],['studyScale','--study-scale'],
    ['translationScale','--translation-scale'],['furiganaScale','--furigana-scale']]) {
    style.setProperty(property,String(appearance[field]/100));
  }
  for(const [key,property,units,allowed] of [
    ['content-width','--preferred-content-width','rem',['38','55','72']],['sidebar-width','--preferred-sidebar-width','rem',['10','12','16']]
  ]) {
    const value=get(key);
    if(allowed.includes(value))style.setProperty(property,value+units);
    else style.removeProperty(property);
  }
  style.removeProperty('--custom-accent');
  style.removeProperty('--custom-on-accent');
  if(accent!=='default') {
    const palette=accessibleAccent(accent,dark);
    style.setProperty('--custom-accent',palette.colour);
    style.setProperty('--custom-on-accent',palette.ink);
  }
  dataset.accent=accent;
||||||| 5d0509b
function applyLibraryAppearance(legacyDark) {
  const fallback=typeof legacyDark==='boolean'?(legacyDark?'dark':'light'):'system';
  const appearance=get('appearance',fallback);
  const dark=appearance==='dark'||appearance==='system'&&window.matchMedia?.('(prefers-color-scheme: dark)').matches;
  document.body.dataset.appAppearance=appearance;
  document.body.dataset.theme=dark?'dark':'light';
=======
function storedAppearance(fallback) {
  const modes=['system','light','dark','cream','contrast','contrast-dark','contrast-yellow'];
  const saved=get('appearance',fallback);
  return modes.includes(saved)?saved:fallback;
}
function applyLibraryAppearance(legacyDark) {
  const fallback=typeof legacyDark==='boolean'?(legacyDark?'dark':'light'):'system';
  const appearance=storedAppearance(fallback);
  const dark=['dark','contrast-dark','contrast-yellow'].includes(appearance)||appearance==='system'&&window.matchMedia?.('(prefers-color-scheme: dark)').matches;
  document.body.dataset.appAppearance=appearance;
  document.body.dataset.theme=dark?'dark':'light';
>>>>>>> pr108
}
window.RIApplyAppearance=applyLibraryAppearance;
<<<<<<< HEAD
window.RISetAppearance=theme=>saveAppearance({...readAppearance(),theme});
systemAppearance.addEventListener('change',()=>{
  if(document.body.dataset.appAppearance==='system')applyLibraryAppearance();
});
||||||| 5d0509b
window.RISetAppearance=value=>{put('appearance',value);applyLibraryAppearance();};
=======
window.RISetAppearance=value=>{put('appearance',value);applyLibraryAppearance();};
window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change',()=>{
  if(document.body.dataset.appAppearance==='system')applyLibraryAppearance();
});
>>>>>>> pr108
function goLearningPage(page) {
  if(page!=='create')stop();
  invalidateExplanationRun();
  if(page==='create') state.createOpen=true;
  else {
    state.createOpen=false;
    if(state.page===page&&state.pack&&state.readerPage===page)state.pack=null;
    state.page=page;
  }
  render();
  window.scrollTo(0,0);
  surface.focus({preventScroll:true});
}
async function retryLibrary() {
  try { await reload(); }
  catch(error){startupReady=true;startupFailed=true;render();failure(error);}
}
function languageName(code,locale=messages.tag) {
  try { return new Intl.DisplayNames([locale],{type:'language'}).of(code); }
  catch { return code; }
}
function searchKey(value) {
  return value.trim().normalize('NFD').replace(/\p{M}/gu,'').toLowerCase();
}
function knownLanguages() {
  return [...new Set([...Object.keys(locales),selectedLanguage(),...state.personal.map(pack=>pack.language),
    ...state.courses.map(({course})=>course.language)].filter(Boolean))];
}
function changeLanguage() {
  stop();
  choosingInitialView=false;
  state.languageCandidate=selectedLanguage();
  state.choosingLanguage=true;
  render();
  window.scrollTo(0,0);
  root.querySelector('.library-language-search')?.focus();
}
function languageChooser() {
  const m=messages;
  const chooser=el(root,'section');
  chooser.className='library-chooser';
  const copy=el(chooser,'div');
  copy.className='library-chooser-copy';
  const title=el(copy,'h2',m.chooseLanguage);
  title.tabIndex=-1;
  const art=el(chooser,'div');
  art.className='library-chooser-art';
  art.setAttribute('aria-hidden','true');
  const searchLabel=el(copy,'label',m.languageSearch||'Search languages');
  const search=el(searchLabel,'input');
  search.type='search';
  search.className='library-language-search';
  search.placeholder=m.languageCode;
  search.autocomplete='off';
  const grid=el(copy,'div');
  grid.className='library-language-grid';
  grid.setAttribute('role','group');
  grid.ariaLabel=m.learn;
  const confirm=el(copy,'div');
  confirm.className='library-chooser-confirm';
  const selection=el(confirm,'p');
  selection.className='library-selection';
  selection.setAttribute('role','status');
  const actions=el(confirm,'div');
  actions.className='library-chooser-actions';
  const proceed=action(actions,m.continueStudy||'Continue',()=>{
    if(selectedLanguage())return chooseStudyLanguage(state.languageCandidate);
    setupDraft=readAppearance();
    setupLearning=readLearningPreferences(state.languageCandidate);
    setupAdvancedOpen=false;
    render();
    focusSetupHeading();
  },'primary');
  proceed.dataset.languageContinue='';
  if(selectedLanguage())action(actions,m.cancel,()=>{
    state.choosingLanguage=false;
    const returnToCourse=state.languageReturnToCourse;
    state.languageReturnToCourse=false;
    render();
    if(returnToCourse)return openBuiltInCourse('settings');
  });
  function paintSelection(){
    proceed.disabled=!state.languageCandidate;
    selection.textContent=state.languageCandidate?languageName(state.languageCandidate):'';
    for(const button of grid.querySelectorAll('button'))button.setAttribute('aria-pressed',String(button.dataset.language===state.languageCandidate));
  }
  function showChoices() {
    const query=searchKey(search.value);
    grid.replaceChildren();
    const all=knownLanguages().map(code=>({code,name:languageName(code),native:languageName(code,code)}))
      .filter(row=>[row.code,row.name,row.native].some(value=>searchKey(value).includes(query)))
      .sort((a,b)=>a.name.localeCompare(b.name,m.tag));
    if(!all.length)el(grid,'p',m.noLanguage);
    for(const {code,name,native} of all){
      const button=action(grid,name,()=>{state.languageCandidate=code;paintSelection()},'library-language-choice');
      button.dataset.language=code;
      if(native!==name)el(button,'span',native).lang=code;
    }
    paintSelection();
  }
  search.addEventListener('input',showChoices);
  showChoices();
}
function focusSetupHeading() {
  window.scrollTo({top:0,behavior:'instant'});
  root.querySelector('section h2')?.focus({preventScroll:true});
}
function setupAppearance() {
  const m=messages;
  const section=el(root,'section');
  section.className='ri-appearance-setup';
  const title=el(section,'h2',m.appearance||'Appearance');
  title.tabIndex=-1;
  const choices=el(section,'div');
  appearanceSettings(choices,{draft:setupDraft,setup:true});
  const preview=el(section,'div');
  preview.className='ri-appearance-preview';
  preview.setAttribute('aria-hidden','true');
  el(preview,'strong',m.study);
  el(preview,'span',m.listen).className='ri-appearance-preview-action';
  const learning=el(section,'details');
  el(learning,'summary',m.learningPreferences||'Learning preferences (optional)');
  learningPreferences(learning,{draft:setupLearning,language:state.languageCandidate});
  const actions=el(section,'div');
  actions.className='library-chooser-actions';
  async function finish(save) {
    if(!saveAppearance(save?setupDraft:readAppearance()))return;
    if(save&&!putLearningPreferences(state.languageCandidate,setupLearning))return;
    setupDraft=null;
    setupLearning=null;
    await chooseStudyLanguage(state.languageCandidate);
  }
  action(actions,m.back||'Back',()=>{
    setupDraft=null;
    setupLearning=null;
    render();
    focusSetupHeading();
  });
  action(actions,m.skipAppearance||'Skip',()=>finish(false)).dataset.setupSkip='';
  action(actions,m.finishSetup||'Start learning',()=>finish(true),'primary').dataset.setupFinish='';
}
async function chooseStudyLanguage(language) {
  if(!language)return;
  const previous=selectedLanguage();
  const next=tag(language);
  if(previous!==next) {
    stop();
    invalidateExplanationRun();
    state.pack=null;
    state.island=null;
    state.createOpen=false;
    state.readerMeaningLanguage=null;
    createDraft=readDraft(next);
  }
  put('learn',next);
  put(viewKey,'library');
  state.choosingLanguage=false;
  state.languageCandidate='';
  state.languageReturnToCourse=false;
  state.page='islands';
  if(!window.RICanOpenJapanese()) {
    render();
    window.scrollTo(0,0);
    root.querySelector('.library-hero h3')?.focus();
    return;
  }
  await startSelectedJapanese();
}
async function openBuiltInCourse(mode,{automatic=false}={}) {
  if(openingCourse)return;
  if(!window.RICanOpenJapanese())return;
  openingCourse=true;
  courseLoadError=undefined;
  notice.textContent='Opening the Japanese course…';
  root.setAttribute('aria-busy','true');
  try {
    if(!window.RIShowCourse) {
      try { await window.RIOpenBundledJapanese(); }
      catch(error) {
        const previousDownload=state.courses.find(({course})=>course.id==='ja');
        if(!previousDownload)throw error;
        if(!window.RIShowCourse)openJapanese(previousDownload.payload);
      }
    }
    if(automatic&&!choosingInitialView)return;
    if(!automatic||document.body.dataset.riView!=='course')window.RIShowCourse(mode,{play:mode==='player'});
    put(viewKey,'course');
    root.hidden=true;
    root.inert=true;
    notice.textContent='';
  } catch(error) {
    courseLoadError=error;
    throw error;
  } finally {
    openingCourse=false;
    root.removeAttribute('aria-busy');
  }
}
function showLibrary({mode,remember=true,focus=true}={}) {
  choosingInitialView=false;
  if(remember)put(viewKey,'library');
  document.body.dataset.riView='library';
  root.hidden=false;
  root.inert=false;
  if(mode==='create')state.createOpen=true;
  else {state.createOpen=false;state.page=mode==='settings'?'settings':'islands';}
  if(mode==='language'){state.languageReturnToCourse=true;changeLanguage();return;}
  render();
  window.scrollTo(0,0);
  if(focus&&!state.createOpen)(root.querySelector('[data-course-entry="islands"]')||surface).focus();
}
window.addEventListener('ri:show-library',event=>showLibrary({mode:event.detail?.mode}));

async function startLibrary() {
  render();
  retryLibrary();
  if(window.RICanOpenJapanese()&&(get(viewKey)==='course'||courseLinks.has(location.hash)))await startSelectedJapanese();
}
async function startSelectedJapanese() {
  choosingInitialView=true;
  render();
  try { await openBuiltInCourse('islands',{automatic:true}); }
  catch {
    if(choosingInitialView)showLibrary({remember:false,focus:false});
  } finally {
    choosingInitialView=false;
  }
}
function download(document,filename) {
  const blob = new Blob([JSON.stringify(document)],{type:'application/json'});
  check(blob.size <= 96*1024*1024);
  const link = window.document.createElement('a');
  link.href=URL.createObjectURL(blob);
  link.download=filename;
  link.click();
  setTimeout(()=>URL.revokeObjectURL(link.href),10000);
}
function downloadText(content,filename,type='text/plain;charset=utf-8') {
  const link=window.document.createElement('a');link.href=URL.createObjectURL(new Blob([content],{type}));
  link.download=filename;link.click();setTimeout(()=>URL.revokeObjectURL(link.href),10000);
}
async function save(pack) {
  let changed=true;
  if(pack?.format==='island-library')await restoreArchive(pack,state.personal,state.reviews);
  else changed=await importPersonalPack(pack);
  await reload();
  return changed;
}
function storedIslandBookmark(pack,island) {
  const key=JSON.stringify([pack.language,pack.app.id,island.id]);
  const old=JSON.stringify([pack.app.id,island.id]);
  return get(key,get(old));
}
function islandBookmark(pack,island) {
  const index=Math.trunc(Number(storedIslandBookmark(pack,island)))||0;
  return Math.max(0,Math.min(index,island.items.length-1));
}
function rememberIsland() {
  if(!state.pack||!state.island)return;
  put('recent-island:'+selectedLanguage(),JSON.stringify([state.pack.app.id,state.island.id]));
}
function openIsland(pack,island,features,{page=state.page,index,reviewRound=null,meaningCode=null}={}) {
  if(!inSelectedLanguage(pack.language))return;
  stop();
  Object.assign(state,{pack,island:{...island,items:island.items.map(item=>studyLine(pack,item))},
    features,page,readerPage:page,review:Boolean(reviewRound),reviewRound,reviewReport:null,answer:false,readerMeaningLanguage:meaningCode});
  state.index=index??islandBookmark(pack,island);
  if(!reviewRound)rememberIsland();
  render();
  window.scrollTo(0,0);
  root.querySelector('[data-library-line]')?.focus();
}
async function loadCatalog() {
  if(catalogRequest)return catalogRequest;
  catalogStatus='loading';
  const controller=new AbortController();
  const timeout=setTimeout(()=>controller.abort(),12000);
  catalogRequest=(async()=>{
    try {
      const res=await fetch(origin+'catalog.json',{credentials:'omit',redirect:'error',signal:controller.signal});
      check(res.ok);
      const data=await res.json();
      check(data.version===1 && Array.isArray(data.courses) && data.courses.every(c=>
        id(c.id) && Boolean(tag(c.language)) && text(c.title) && Array.isArray(c.meanings) && Array.isArray(c.capabilities) &&
        Number.isSafeInteger((c.web||c).size) && (c.web||c).size>0));
      state.catalog=data.courses;
      catalogStatus='ready';
      storage('catalog','put',data.courses,'latest').catch(()=>{});
    } catch {
      catalogStatus='failed';
    } finally {
      clearTimeout(timeout);
      catalogRequest=undefined;
    }
  })();
  return catalogRequest;
}
function courseSize(course) {
  return new Intl.NumberFormat(messages.tag,{style:'unit',unit:'megabyte',unitDisplay:'short',maximumFractionDigits:1})
    .format((course.web||course).size/1000000);
}
function courseTitle(course,name=course.title) {
  const type=course.id.endsWith('-basics')?messages.courseBasics:course.id.endsWith('-idioms')?messages.courseIdioms:null;
  return type&&searchKey(type)!==searchKey(name)?type+' · '+name:name;
}
async function downloadAndOpen(course,button) {
  if(button.disabled)return;
  button.disabled=true;
  const label=button.textContent;
  button.textContent=(messages.openingLesson||'Opening lesson')+'…';
  try {
    const payload=await fetchCourse(course);
    await storage('courses','put',{course,payload},course.id);
    await reload();
    if(!state.choosingLanguage&&inSelectedLanguage(payload.language))openIsland(payload,payload.islands[0],course.capabilities);
  } finally {
    button.disabled=false;
    button.textContent=label;
  }
}
function importLibrary(trigger) {
  if(importingPack)return;
  const file=document.createElement('input');
  file.type='file';
  file.accept='.json,application/json';
  file.onchange=async()=>{
    const input=file.files[0];
    if(!input||importingPack)return;
    importingPack=true;
    const startView=document.body.dataset.riView;
    const startPage=state.page;
    const returnFocus=document.activeElement===trigger;
    trigger.setAttribute('aria-busy','true');
    libraryStatus('');
    try {
      check(input.size<=96*1024*1024);
      const doc=JSON.parse(await input.text());
      check(doc?.format==='island-library'||input.size<=24*1024*1024);
      const inserted=await save(doc);
      const confirmation=inserted?messages.importedLibrary:messages.packAlreadyImported;
      libraryStatus(confirmation+(doc.language&&!inSelectedLanguage(doc.language)?' · '+languageName(doc.language):''));
      if(returnFocus&&startView===document.body.dataset.riView&&startPage===state.page&&document.activeElement===document.body) {
        document.querySelector(startView==='course'?'#app [data-library-import]':'#library [data-library-import]')?.focus({preventScroll:true});
      }
    } catch(error){failure(error);}
    finally {
      importingPack=false;
      trigger.removeAttribute('aria-busy');
    }
  };
  file.click();
}
function libraryDataActions(parent) {
  const importer=action(parent,messages.load,()=>importLibrary(importer));
  importer.dataset.libraryImport='';
  importer.disabled=!startupReady;
  const backup=action(parent,messages.backup,()=>download({format:'island-library',version:1,
    packs:state.personal,reviews:Object.fromEntries(state.reviews)},'island-library.json'));
  backup.disabled=!startupReady||startupFailed;
}
function selectedPacks() {
  return [
    ...state.personal.filter(pack=>inSelectedLanguage(pack.language)).map(pack=>({pack,features:pack.capabilities||['read','walk','review']})),
    ...state.courses.filter(({course})=>course.id!=='ja'&&inSelectedLanguage(course.language))
      .map(({course,payload})=>({pack:payload,features:course.capabilities,course}))
  ];
}
function selectedIslands() {
  return selectedPacks().flatMap(row=>row.pack.islands.map(island=>({...row,island})));
}
function recentIsland(islands=selectedIslands()) {
  const saved=get('recent-island:'+selectedLanguage());
  const explicit=saved&&islands.find(({pack,island})=>JSON.stringify([pack.app.id,island.id])===saved);
  if(explicit)return explicit;
  const bookmarks=islands.filter(({pack,island})=>storedIslandBookmark(pack,island)!=='');
  return bookmarks.length===1?bookmarks[0]:null;
}
function lessonLineTrail(parent,{pack,island,features}){
  const index=islandBookmark(pack,island);
  const list=el(parent,'ol');
  list.className='ri-learning-line-trail';
  list.ariaLabel=messages.line;
  const start=Math.max(0,Math.min(index-1,island.items.length-4));
  for(let position=start;position<Math.min(start+4,island.items.length);position++){
    const item=island.items[position],line=forms(pack,item).get('text');
    const row=el(list,'li');
    row.className='ri-learning-line-item';
    row.dataset.lineStatus=position===index?'current':position<index?'previous':'upcoming';
    const button=action(row,'',()=>openIsland(pack,island,features,{index:position}));
    if(position===index)button.setAttribute('aria-current','step');
    el(button,'span',String(position+1)).className='ri-learning-trail-marker';
    studyText(button,'span',line.text,line.tag||line.language);
  }
}
function library() {
  const m=messages,studyName=languageName(selectedLanguage()),japanese=window.RICanOpenJapanese();
  const landing=el(surface,'div');
  landing.className='library-landing';
  const collectionHeader=el(landing,'div');
  collectionHeader.className='ri-collection-header';
  el(collectionHeader,'h2',m.islands).className='ri-learning-heading';
  collectionLayoutControl(collectionHeader);
  const hero=el(landing,'section');
  hero.className='library-hero';
  const heroCopy=el(hero,'div');
  heroCopy.className='library-hero-copy';
  const heading=el(heroCopy,'h3',studyName);
  heading.tabIndex=-1;
  const note=el(heroCopy,'p');
  note.className='library-course-note';
  const heroActions=el(heroCopy,'div');
  heroActions.className='library-hero-actions';
  const art=el(hero,'div');
  art.className='library-hero-art';
  art.setAttribute('aria-hidden','true');
  const shelf=el(landing,'div');
  shelf.className='library-shelf ri-learning-trail';
  const catalog=el(landing,'section');
  catalog.className='library-catalog';
  catalog.ariaLabel=m.courses;

  async function browseCourses() {
    const task=loadCatalog();
    list();
    await task;
    if(catalog.isConnected)list();
  }
  function list() {
    heroActions.replaceChildren();
    shelf.replaceChildren();
    catalog.replaceChildren();
    const installed=state.courses.filter(({course})=>course.id!=='ja'&&inSelectedLanguage(course.language));
    const matches=state.catalog.filter(course=>course.id!=='ja'&&inSelectedLanguage(course.language));
    const localStarter=installed.find(({course})=>course.id.endsWith('-basics'))||installed[0];
    const remoteStarter=matches.find(course=>course.id.endsWith('-basics'))||matches[0];
    const recent=recentIsland();
    let preview=null;
    heading.textContent=studyName;
    note.textContent='';
    if(japanese){
      note.textContent=m.japan.split(' · ')[1]||'JLPT';
      action(heroActions,'Browse Japanese islands',()=>openBuiltInCourse('islands'),'primary').dataset.courseEntry='islands';
      action(heroActions,m.listen,()=>openBuiltInCourse('player')).dataset.courseEntry='player';
    } else if(recent) {
      const {pack,island,features,course}=recent;
      heading.textContent=course?courseTitle(course,island.name):island.name;
      note.textContent=m.line+' '+(islandBookmark(pack,island)+1)+' / '+island.items.length;
      const resume=action(heroActions,m.continueLesson||'Continue lesson',()=>openIsland(pack,island,features),'primary');
      resume.dataset.startLanguageCourse=course?.id||island.id;
      resume.dataset.continueLesson='';
      preview=recent;
    } else if(localStarter) {
      const {course,payload}=localStarter;
      heading.textContent=courseTitle(course,payload.islands[0].name);
      note.textContent=m.line+' 1 / '+payload.islands[0].items.length;
      action(heroActions,m.openLesson||'Open lesson',()=>openIsland(payload,payload.islands[0],course.capabilities),'primary').dataset.startLanguageCourse=course.id;
      preview={pack:payload,island:payload.islands[0],features:course.capabilities};
    } else if(remoteStarter) {
      heading.textContent=courseTitle(remoteStarter);
      const start=action(heroActions,(m.startLesson||'Start lesson')+' · '+courseSize(remoteStarter),()=>downloadAndOpen(remoteStarter,start),'primary');
      start.dataset.startLanguageCourse=remoteStarter.id;
    } else {
      note.textContent=catalogStatus==='loading'?(m.loadingCourse||'Finding courses')+'…':
        catalogStatus==='failed'?(m.catalogError||'Couldn’t load courses'):m.empty;
      if(catalogStatus!=='loading')action(heroActions,catalogStatus==='failed'?(m.retry||'Try again'):m.courses,browseCourses,'primary');
    }
    const due=reviewEntries().filter(row=>row.due).length;
    if(due) {
      const review=action(heroActions,m.review+' · '+new Intl.NumberFormat(m.tag).format(due),()=>goLearningPage('review'));
      review.dataset.reviewDue=String(due);
    }
    if(preview)lessonLineTrail(shelf,preview);
    if(selectedIslands().some(row=>row.island!==recent?.island))el(shelf,'h2',m.islands);
    function show(pack,features,course) {
      if(!inSelectedLanguage(pack.language))return;
      for(const island of pack.islands) {
        if(recent?.pack===pack&&recent.island===island)continue;
        const card=el(shelf,'section');
        card.className='library-island-card ri-learning-row';
        const marker=el(card,'span');
        marker.className='ri-learning-trail-marker';
        marker.setAttribute('aria-hidden','true');
        marker.innerHTML=window.RIArt?.icon('leaf',18)||'';
        action(card,course?courseTitle(course,island.name):island.name,()=>openIsland(pack,island,features));
        el(card,'p',languageName(pack.language)+' · '+island.items.length+' '+m.line);
        if(course)action(card,m.delete,async()=>{
          if(confirm(m.delete+' · '+course.title+'?')){await storage('courses','delete',course.id);await reload();}
        });
      }
    }
    state.personal.forEach(pack=>show(pack,pack.capabilities||['read','walk','review']));
    for(const {course,payload} of installed)show(payload,course.capabilities,course);
    if(startupReady) {
      const starred=el(shelf,'section');
      starred.className='saved-words';
      starred.hidden=true;
      storage('starred','entries').then(records=>{
        if(!starred.isConnected)return;
        const saved=records.filter(([,record])=>record&&inSelectedLanguage(record.studyLanguage));
        if(!saved.length)return;
        starred.hidden=false;
        el(starred,'h2','Starred words');
        for(const [key,record] of saved) {
          const card=el(starred,'article');
          card.className='saved-word';
          savedWordDetails(card,record);
          action(card,'Remove star',async()=>{await storage('starred','delete',key);list()});
        }
      }).catch(()=>{});
    }
    const optional=matches.filter(course=>!installed.some(row=>row.course.id===course.id)&&(japanese||localStarter||course.id!==remoteStarter?.id));
    const preferredMeaning=selectedMeaning().toLowerCase();
    optional.sort((a,b)=>Number(b.meanings.includes(preferredMeaning))-Number(a.meanings.includes(preferredMeaning)));
    catalog.hidden=!optional.length&&(!japanese||catalogStatus==='ready');
    if(japanese&&catalogStatus!=='ready') {
      const browse=action(catalog,catalogStatus==='failed'?(m.retry||'Try again'):m.courses,browseCourses);
      browse.disabled=catalogStatus==='loading';
    }
    if(optional.length)el(catalog,'h2',m.courses);
    for(const course of optional) {
      const card=el(catalog,'article');
      card.className='ri-learning-download-card ri-learning-row';
      const marker=el(card,'span');
      marker.className='ri-learning-trail-marker';
      marker.setAttribute('aria-hidden','true');
      marker.innerHTML=window.RIArt?.icon('download',18)||'';
      el(card,'h3',courseTitle(course));
      const preferred=course.meanings.includes(preferredMeaning)?preferredMeaning:course.meanings[0];
      const more=course.meanings.length-Number(Boolean(preferred));
      if(preferred)el(card,'p',m.mean+' · '+languageName(preferred)+(more?' +'+more:''));
      const start=action(card,(m.startLesson||'Start lesson')+' · '+courseSize(course),()=>downloadAndOpen(course,start));
      start.dataset.startLanguageCourse=course.id;
    }
  }
  if(!japanese&&catalogStatus==='idle')browseCourses();
  else if(catalogRequest)catalogRequest.then(()=>{if(catalog.isConnected)list()});
  list();
}

function learningPage(title) {
  const page=el(surface,'section');
  page.className='ri-learning-page';
  el(page,'h2',title).className='ri-learning-heading';
  return page;
}
function learningRow(parent,title,detail,run,{primary=false,icon='book'}={}) {
  const row=el(parent,'article');
  row.className='ri-learning-row';
  const button=action(row,'',run,primary?'primary':'');
  const image=el(button,'span');
  image.className='ri-learning-trail-marker';
  image.setAttribute('aria-hidden','true');
  image.innerHTML=window.RIArt?.icon(icon,18)||'';
  el(button,'span',title);
  if(detail)el(row,'p',detail);
  return row;
}
function studyView() {
  const m=messages,page=learningPage(m.study);
  const list=el(page,'div');
  list.className='ri-learning-list';
  const entries=selectedIslands();
  if(!entries.length) {
    el(page,'p',m.empty);
    action(page,m.courses,()=>goLearningPage('islands'),'primary');
    return;
  }
  for(const [index,row] of entries.entries()) {
    const {pack,island,features,course}=row;
    const title=course?courseTitle(course,island.name):island.name;
    const count=m.line+' '+(islandBookmark(pack,island)+1)+' / '+island.items.length;
    learningRow(list,title,count,()=>openIsland(pack,island,features,{page:'study'}),{primary:index===0});
    if(index===0&&features.includes('review'))action(list,m.recallCards||m.review,()=>startReview(reviewEntries().filter(item=>item.island===island)));
  }
}
function today() {
  const date=new Date();
  return new Date(date.getTime()-date.getTimezoneOffset()*60000).toISOString().slice(0,10);
}
function reviewEntries() {
  const day=today(),meaningCode=selectedMeaning();
  return selectedIslands().filter(({features})=>features.includes('review')).flatMap(row=>row.island.items.map((item,index)=>{
    const key=reviewKey(row.pack,row.island,item,meaningCode);
    const record=state.reviews.get(key);
    return {...row,index,key,record,due:Boolean(!record?.parked&&record?.nextReview&&record.nextReview<=day)};
  }));
}
function startReview(entries) {
  const size=Number(readerSetting('review-size','5'));
  if(!entries.length)return;
  const round={entries:entries.slice(0,size),position:0,correct:0,missed:[]};
  showReviewEntry(round);
}
function showReviewEntry(round) {
  const {pack,island,features,index}=round.entries[round.position];
  openIsland(pack,island,features,{page:'review',index,reviewRound:round});
}
function reviewView() {
  const m=messages,page=learningPage(m.review);
  const entries=reviewEntries(),due=entries.filter(row=>row.due);
  if(state.reviewReport) {
    const report=el(page,'article');
    report.className='ri-learning-stats';
    el(report,'strong',m.roundComplete||'Review complete');
    el(report,'p',state.reviewReport.correct+' / '+state.reviewReport.entries.length+' · '+(m.known||'Remembered'));
    if(state.reviewReport.missed.length)action(report,m.again||'Try again',()=>startReview(state.reviewReport.missed),'primary');
  }
  const count=el(page,'p',due.length+' · '+(m.dueReview||'Due for review'));
  count.dataset.reviewDue=String(due.length);
  if(due.length)action(page,m.startReview||m.review,()=>startReview(due),'primary');
  else if(entries.length)action(page,m.recallCards||m.review,()=>startReview(entries),'primary');
  else action(page,m.study,()=>goLearningPage('study'),'primary');
}
function progressView() {
  const m=messages,page=learningPage(m.progress),entries=reviewEntries(),day=today();
  const stats=el(page,'dl');
  stats.className='ri-learning-stats';
  const heard=entries.filter(row=>row.record?.listens>0).length;
  const reviewed=entries.filter(row=>row.record?.attempts>0).length;
  const due=entries.filter(row=>row.due).length;
  const practiced=entries.filter(row=>row.record?.lastSeen===day).length;
  const goal=readerSetting('daily-goal','2');
  for(const [label,value] of [[m.todayProgress||'Today',practiced+' / '+goal],[m.linesHeard||'Lines listened to',heard],
    [m.reviewedLines||'Lines reviewed',reviewed],[m.dueReview||'Due for review',due]]) {
    el(stats,'dt',label);el(stats,'dd',String(value));
  }
  if(due)action(page,m.review,()=>goLearningPage('review'),'primary').dataset.reviewDue=String(due);
  else action(page,m.study,()=>goLearningPage('study'),'primary');
}
function settingsSection(parent,group,title) {
  const section=el(parent,'section');
  section.className='ri-settings-section';
  section.dataset.settingsGroup=group;
  const fold=el(section,'details');
  el(fold,'summary',title);
  const key='settings-open:'+group;
  fold.open=get(key,['language','reading'].includes(group)?'on':'off')==='on';
  fold.ontoggle=()=>{const next=fold.open?'on':'off';if(get(key)!==next)put(key,next);};
  return el(fold,'div');
}
function settingChoice(parent,label,choices,value,change) {
  const row=el(parent,'label');
  row.className='ri-setting-row';
  el(row,'span',label);
  return select(row,choices,value,change);
}
function settingToggle(parent,label,key,on='on') {
  const row=el(parent,'label');
  row.className='ri-setting-row';
  el(row,'span',label);
  const input=el(row,'input');
  input.type='checkbox';
  input.setAttribute('role','switch');
  input.checked=readerSetting(key,on)==='on';
  input.onchange=()=>putReaderSetting(key,input.checked?'on':'off');
  return input;
}
function rangeSetting(parent,label,{min,max,step=1,value,format,preview,apply,key}) {
  const row=el(parent,'label');
  row.className='ri-setting-row';
  const caption=el(row,'span',label);
  const output=el(row,'span');
  output.className='ri-setting-value';
  output.setAttribute('aria-hidden','true');
  const range=el(row,'input');
  range.type='range';
  range.min=min;range.max=max;range.step=step;
  range.dataset.displayControl=key;
  range.value=value;
  const labelId='display-label-'+ ++displayLabelId;
  caption.id=labelId;
  range.setAttribute('aria-labelledby',labelId);
  function update(){
    output.textContent=format(Number(range.value));
    range.setAttribute('aria-valuetext',output.textContent);
  }
  range.oninput=()=>{update();preview?.(Number(range.value));};
  range.onchange=()=>{update();apply(Number(range.value));};
  update();
  return {reset(value){range.value=value;update();}};
}
function settingRange(parent,label,key,fallback) {
  const size=key==='meaning-size'?readerSetting(key,readerSetting('aid',fallback)):readerSetting(key,fallback);
  return rangeSetting(parent,label,{
    min:14,max:48,value:size,format:value=>value+' px',key,
    preview:value=>setReaderTypeSize(key,value),
    apply:value=>{
      if(key==='aid'&&readerSetting('meaning-size')==='')putReaderSetting('meaning-size',readerSetting('aid',21));
      putReaderSetting(key,value);
      setReaderTypeSize(key,value);
    }
  });
}
let displayLabelId=0;
const coursePartDefaults={courseMeaningScale:100,courseRomajiScale:100,courseFuriganaScale:100};
const displayDefaults={
  scale:100,bold:false,font:'system',japaneseFont:'system',reduceMotion:false,
  courseMeaning:true,playerRomaji:null,playerFurigana:null,...coursePartDefaults
};
function validPartScale(value) {
  return Number.isInteger(value)&&value>=80&&value<=200?value:100;
}
function typography() {
  let saved;
  try {saved=JSON.parse(get('typography','null'));} catch {}
  return {
    scale:Number.isInteger(saved?.scale)&&saved.scale>=85&&saved.scale<=200?saved.scale:100,
    bold:saved?.bold===true,
    font:saved?.font==='atkinson'?'atkinson':'system',
    japaneseFont:saved?.japaneseFont==='biz'?'biz':'system',
    reduceMotion:saved?.reduceMotion===true,
    courseMeaning:saved?.courseMeaning!==false,
    courseMeaningScale:validPartScale(saved?.courseMeaningScale),
    courseRomajiScale:validPartScale(saved?.courseRomajiScale),
    courseFuriganaScale:validPartScale(saved?.courseFuriganaScale),
    playerRomaji:typeof saved?.playerRomaji==='boolean'?saved.playerRomaji:null,
    playerFurigana:typeof saved?.playerFurigana==='boolean'?saved.playerFurigana:null
  };
}
function setReaderTypeSize(key,pixels) {
  document.documentElement.style.setProperty('--ri-reading-'+key,pixels/16+'rem');
}
function applyReaderTypeSizes() {
  for(const [key,fallback] of [['size',30],['aid',21],['meaning-size',readerSetting('aid',21)]]) {
    const value=Number(readerSetting(key,fallback));
    const pixels=value>=14&&value<=48?value:key==='size'?30:21;
    setReaderTypeSize(key,pixels);
  }
}
function applyTypography(settings=typography()) {
  const {scale,bold,font,japaneseFont,reduceMotion,courseMeaning}=settings;
  const meaningChanged=document.body.dataset.courseMeaning!==String(courseMeaning);
  document.documentElement.style.setProperty('--ri-app-scale',scale/100);
  for(const role of ['meaning','romaji','furigana'])setCoursePartScale(role,settings[coursePartKey(role)]);
  applyPlayerWriting(settings);
  Object.assign(document.body.dataset,{
    studyBold:String(bold),appFont:font,japaneseFont,reduceMotion:String(reduceMotion),
    courseMeaning:String(courseMeaning),largeText:String(scale>=150)
  });
  applyReaderTypeSizes();
  if(meaningChanged)syncCourseMeaning(courseMeaning);
}
function coursePartKey(role) {return 'course'+role[0].toUpperCase()+role.slice(1)+'Scale';}
function setCoursePartScale(role,value) {
  document.documentElement.style.setProperty('--ri-course-'+role+'-scale',value/100);
}
function applyPlayerWriting(settings) {
  const defaults=document.getElementById('app')?.dataset;
  document.body.dataset.playerRomaji=String(settings.playerRomaji??(defaults?.defaultPlayerRomaji==='true'));
  document.body.dataset.playerFurigana=String(settings.playerFurigana??(defaults?.defaultPlayerFurigana!=='false'));
}
window.RIApplyPlayerWriting=()=>applyPlayerWriting(typography());
function syncCourseMeaning(shown) {
  for(const disclosure of document.querySelectorAll('[data-course-optional-meaning]'))disclosure.open=shown;
}
window.RISyncCourseMeaning=()=>syncCourseMeaning(typography().courseMeaning);
function studyText(parent,type,value,language) {
  const node=el(parent,type,value);
  if(language)node.lang=language;
  node.dir='auto';
  node.dataset.studyText='';
  return node;
}
function mountTextSettings(parent,{japanese=false,compact=false,courseText}={}) {
  let value=typography();
  const m=messages;
  const percent=new Intl.NumberFormat(m.tag,{style:'percent'});
  const numberFormat=new Intl.NumberFormat(m.tag);
  function set(key,next) {
    value={...value,[key]:next};
    put('typography',JSON.stringify(value));
    applyTypography(value);
  }
  const example=el(parent,'div');
  example.className='ri-text-preview';
  el(example,'p',m.textPreview||'Text preview');
  const sample=compact&&state.pack&&state.island?{pack:state.pack,island:state.island}:selectedIslands()[0];
  if(sample&&!japanese) {
    const item=sample.island.items[sample.island===state.island?state.index:islandBookmark(sample.pack,sample.island)]||sample.island.items[0];
    const form=forms(sample.pack,item).get('text');
    studyText(example,'p',form.text,form.tag||form.language);
  } else {
    const line=studyText(example,'p','','ja');
    const ruby=el(line,'ruby','日本語');
    el(ruby,'rt','にほんご');
    line.append('を読みます。');
  }
  studyText(example,'p','น้ำ เก้าอี้','th');
  studyText(example,'p','درس ٣ — Island A (12:40)','ar');
  if(courseText) {
    example.dataset.coursePreview='';
    studyText(example,'p','Nihongo o yomimasu.','ja-Latn').dataset.playerRomajiLine='';
    studyText(example,'p','I read Japanese.','en').dataset.courseMeaningPreview='';
  }
  const scale=rangeSetting(parent,m.appTextSize||'App text size',{
    min:85,max:200,step:5,value:value.scale,format:number=>percent.format(number/100),key:'scale',
    preview:next=>applyTypography({...value,scale:next}),apply:next=>set('scale',next)
  });
  const toggles={};
  const switches=[['bold',m.boldStudy||'Bold study text'],['reduceMotion',m.reduceMotion||'Reduce motion']];
  if(courseText)switches.push(['courseMeaning',m.mean],['playerRomaji','Rōmaji · '+m.listen],['playerFurigana',m.ruby+' · '+m.listen]);
  for(const [key,label] of switches) {
    const row=el(parent,'label');
    row.className='ri-setting-row';
    el(row,'span',label);
    const input=el(row,'input');
    input.type='checkbox';
    input.setAttribute('role','switch');
    input.dataset.displayPreference=key;
    input.checked=value[key]??courseText?.[key]??false;
    input.onchange=()=>set(key,input.checked);
    toggles[key]=input;
  }
  const font=settingChoice(parent,m.appFont||'App font',[
    ['system',m.systemTheme||'System'],['atkinson','Atkinson Hyperlegible Next']
  ],value.font,next=>set('font',next));
  font.dataset.displayPreference='font';
  const japaneseFont=japanese||baseLanguage(selectedLanguage())==='ja'?
    settingChoice(parent,m.japaneseFont||'Japanese font',[
      ['system',m.systemTheme||'System'],['biz','BIZ UDPGothic']
    ],value.japaneseFont,next=>set('japaneseFont',next)):null;
  if(japaneseFont)japaneseFont.dataset.displayPreference='japaneseFont';
  const bodySize=courseText?rangeSetting(parent,m.japaneseTextSize||'Japanese text size',{
    min:30,max:68,step:2,value:courseText.size,format:number=>numberFormat.format(number)+' px',preview:courseText.preview,apply:courseText.apply,key:'courseSize'
  }):null;
  const meaningLabel=m.mean+' · '+(m.textSize||'Text size');
  const coursePartControls=courseText?[
    ['meaning',meaningLabel],['romaji','Rōmaji · '+m.textSize],['furigana',m.ruby+' · '+m.textSize]
  ].map(([role,label])=>{
    const key=coursePartKey(role);
    const control=rangeSetting(parent,label,{
      min:80,max:200,step:10,value:value[key],key,format:number=>percent.format(number/100),
      preview:next=>setCoursePartScale(role,next),apply:next=>set(key,next)
    });
    return {control,key};
  }):[];
  const sizes=!courseText?[
    settingRange(parent,m.original+' · '+(m.textSize||'Text size'),'size',30),
    settingRange(parent,m.reading+' · '+(m.textSize||'Text size'),'aid',21),
    settingRange(parent,meaningLabel,'meaning-size',21)
  ]:[];
  const reset=action(parent,m.resetText||'Reset text preferences',()=>{
    value={...displayDefaults,reduceMotion:value.reduceMotion,...(!courseText?{
      courseMeaning:value.courseMeaning,courseMeaningScale:value.courseMeaningScale,
      courseRomajiScale:value.courseRomajiScale,courseFuriganaScale:value.courseFuriganaScale,
      playerRomaji:value.playerRomaji,playerFurigana:value.playerFurigana
    }:{})};
    put('typography',JSON.stringify(value));
    scale.reset(value.scale);
    font.value=value.font;
    if(japaneseFont)japaneseFont.value=value.japaneseFont;
    for(const [key,input] of Object.entries(toggles))input.checked=value[key]??courseText?.[key]??false;
    if(courseText){
      bodySize.reset(44);
      for(const {control,key} of coursePartControls)control.reset(value[key]);
      courseText.apply(44);
    }
    if(sizes.length){
      putReaderSetting('size',30);putReaderSetting('aid',21);putReaderSetting('meaning-size',21);
      sizes[0].reset(30);sizes[1].reset(21);sizes[2].reset(21);
    }
    applyTypography(value);
    status.textContent=m.textReset||'Text preferences restored.';
  });
  reset.dataset.resetText='';
  const status=el(parent,'output');
  status.className='ri-text-settings-status';
  status.setAttribute('role','status');
}
function writingAssistance(parent) {
  const m=messages,ai=el(parent,'details');
  el(ai,'summary',m.aiTranslation||'AI and translation');
  const key=field(ai,m.geminiSessionKey||'Gemini key for this session','');
  key.type='password';
  key.autocomplete='off';
  const status=el(ai,'output');
  function update() {
    status.textContent=RI_AI.hasGeminiKeyForSession()?(m.geminiReady||'AI explanations are ready for this session'):'';
  }
  key.oninput=()=>{RI_AI.setGeminiKeyForSession(key.value.trim());update();};
  action(ai,m.clearAIKey||'Forget key',()=>{key.value='';RI_AI.setGeminiKeyForSession('');update();});
  update();
}
function dictionarySettings(parent) {
  const m=messages,study=baseLanguage(selectedLanguage()),meaningCode=baseLanguage(selectedMeaning());
  const row=el(parent,'div');
  row.className='ri-setting-row';
  row.hidden=true;
  async function update() {
    const info=await RISentenceAnalysis.availability(study,meaningCode);
    if(!row.isConnected||!info.dictionaryAvailable)return;
    row.replaceChildren();
    row.hidden=false;
    el(row,'span',(m.offlineDictionary||'Offline dictionary')+' · '+languageName(study));
    if(info.bundled)el(row,'small',m.offlineReady||'Available offline');
    else action(row,info.offlineInstalled?(m.removeDictionary||'Remove dictionary'):
      (m.downloadDictionary||m.download)+' · '+new Intl.NumberFormat(m.tag,{style:'unit',unit:'megabyte',maximumFractionDigits:1}).format(info.bytes/1000000),async()=>{
      if(info.offlineInstalled)await RISentenceAnalysis.removeDictionary(study,meaningCode);
      else await RISentenceAnalysis.downloadDictionary(study,meaningCode);
      await update();
    });
  }
  update().catch(()=>{});
}
function appearanceSettings(parent,{draft,setup=false,quick=false}={}) {
  const m=messages;
<<<<<<< HEAD
  const current=draft??readAppearance(document.body.dataset.appAppearance||'system');
  const themes=[m.systemTheme||'System',m.lightTheme||'Light',m.darkTheme||'Dark',m.paper||'Paper',
    m.midnight||'Midnight','OLED',m.matcha||'Matcha',m.sakura||'Sakura',m.ocean||'Ocean',m.contrastTheme||'High contrast'];
  const colours=[m.teal||'Teal',m.blue||'Blue',m.violet||'Violet',m.amber||'Amber',m.pink||'Pink'];
  const presetLabels=[m.compact||'Compact',m.comfortable||'Comfortable',m.spacious||'Spacious',m.easyReading||'Easy Reading',m.custom||'Custom'];
  const controls={};
  let presetButtons=[],advanced,accentSelect;
  function sync() {
    for(const [key,controller] of Object.entries(controls))controller(current[key]);
    const preset=matchingAppearancePreset(current);
    for(const button of presetButtons)button.setAttribute('aria-pressed',String(button.dataset.preset===preset));
  }
  function update(patch,{persist=true,refresh=true}={}) {
    Object.assign(current,patch);
    if(draft||!persist)applyLibraryAppearance(undefined,current);
    else if(!saveAppearance(current))return false;
    if(refresh)sync();
    return true;
  }
  function choice(container,key,label,items,tag=key) {
    const control=settingChoice(container,label,items,current[key],value=>update({[key]:value}));
    control.dataset.appearanceSetting=tag;
    controls[key]=value=>{control.value=value;};
    return control;
  }
  function slider(container,key,label,tag=key) {
    const row=el(container,'label');
    row.className='ri-setting-row ri-appearance-text-size';
    el(row,'span',label);
    const output=el(row,'output');
    output.setAttribute('aria-hidden','true');
    const range=el(row,'input');
    range.type='range';
    [range.min,range.max]=appearanceRanges[key];
    range.step=1;
    range.dataset.appearanceSetting=tag;
    function show(value) {
      output.value=new Intl.NumberFormat(m.tag,{style:'percent'}).format(value/100);
      range.setAttribute('aria-valuetext',output.value);
    }
    controls[key]=value=>{range.value=value;show(value);};
    range.oninput=()=>{show(Number(range.value));update({[key]:Number(range.value)},{persist:false,refresh:false});};
    range.onchange=()=>update({[key]:Number(range.value)});
  }
  const readerFields=['studyScale','translationScale','furiganaScale','lineSpacing'];
  function readingControls(container) {
    slider(container,'studyScale',m.studyTextSize||'Study text size');
    slider(container,'translationScale',m.translationTextSize||'Translation text size');
    slider(container,'furiganaScale',m.furiganaSize||'Furigana and reading aids');
    choice(container,'lineSpacing',m.lineSpacing||'Line spacing',
      [['tight',m.tight||'Tight'],['normal',m.normal||'Normal'],['relaxed',m.relaxed||'Relaxed']]);
  }
  if(quick) {
    readingControls(parent);
    action(parent,m.resetReadingAppearance||'Reset reading appearance',()=>update(Object.fromEntries(
      readerFields.map(key=>[key,appearanceDefaults[key]]))),'btn');
    sync();
    return;
  }
  const presets=el(parent,'div');
  presets.className='ri-appearance-presets';
  const keys=[...Object.keys(appearancePresets),'custom'];
  presetButtons=keys.map((key,i)=>{
    const button=action(presets,'',()=>{
      if(key==='custom') {
        if(advanced)advanced.open=true;
        if(setup)setupAdvancedOpen=true;
        for(const item of presetButtons)item.setAttribute('aria-pressed',String(item===button));
      } else update(appearancePresets[key]);
    });
    button.dataset.preset=key;
    const sample=el(button,'span');
    sample.setAttribute('aria-hidden','true');
    sample.className='ri-preset-sample';
    el(sample,'i');el(sample,'i');el(sample,'i');
    el(button,'span',presetLabels[i]);
    return button;
  });
  choice(parent,'theme',m.theme||'Theme',appearanceThemes.map((key,i)=>[key,themes[i]]),'appearance');
  const named=Object.values(legacyAccents).map((value,i)=>[value,colours[i]]);
  accentSelect=settingChoice(parent,m.accentColour||'Accent colour',[...named,['custom',m.custom||'Custom']],
    current.accent,value=>{
      update({accent:value==='custom'?'#2563EB':value});
      if(value==='custom')colour.focus();
    });
  accentSelect.dataset.appearanceSetting='accent';
  const colourRow=el(parent,'label');
  colourRow.className='ri-setting-row';
  el(colourRow,'span',m.customColour||'Custom accent colour');
  const colour=el(colourRow,'input');
  colour.type='color';
  colour.oninput=()=>update({accent:colour.value.toUpperCase()},{persist:false,refresh:false});
  colour.onchange=()=>update({accent:colour.value.toUpperCase()});
  controls.accent=value=>{
    const namedAccent=named.some(([key])=>key===value);
    accentSelect.value=namedAccent?value:'custom';
    colourRow.hidden=namedAccent;
    colour.value=value==='default'?'#2563eb':value;
  };
  advanced=el(parent,'details');
  advanced.className='ri-appearance-advanced';
  el(advanced,'summary',m.customizeAppearance||'Fine-tune appearance');
  if(setup) {
    advanced.open=setupAdvancedOpen;
    advanced.ontoggle=()=>{setupAdvancedOpen=advanced.open;};
  } else {
    advanced.open=get('appearance-advanced')==='on';
    advanced.ontoggle=()=>put('appearance-advanced',advanced.open?'on':'off');
  }
  choice(advanced,'density',m.interfaceSize||'Interface size',
    [['compact',m.compact||'Compact'],['standard',m.standard||'Standard'],['large',m.large||'Large']]);
  slider(advanced,'uiScale',m.interfaceScale||'Interface scale');
  slider(advanced,'menuScale',m.appTextSize||'App text size','app-text-size');
  readingControls(advanced);
  choice(advanced,'cardSpacing',m.cardSpacing||'Card spacing',
    [['tight',m.tight||'Tight'],['normal',m.normal||'Normal'],['relaxed',m.relaxed||'Relaxed']]);
  choice(advanced,'icons',m.iconSize||'Icon size',[['small',m.small||'Small'],['medium',m.standard||'Standard'],['large',m.large||'Large']]);
  if(!setup) {
    layoutPreferences(advanced);
    const transfer=el(advanced,'div');
    transfer.className='ri-appearance-transfer';
    action(transfer,m.exportAppearance||'Export appearance',()=>
      download(appearanceDocument(readAppearance()),'language-apps-appearance.json'),'btn');
    action(transfer,m.importAppearance||'Import appearance',()=>{
      const input=document.createElement('input');
      input.type='file';
      input.accept='.json,application/json';
      input.hidden=true;
      input.dataset.appearanceFile='';
      transfer.querySelector('[data-appearance-file]')?.remove();
      transfer.append(input);
      input.onchange=async()=>{
        const item=input.files[0];
        input.remove();
        if(!item)return;
        try {
          if(item.size>8192)throw Error(m.appearanceTooLarge||'Appearance file is too large.');
          const patch=appearancePatch(JSON.parse(await item.text()));
          if(!update(patch))throw Error(m.error);
          result.textContent=m.appearanceImported||'Appearance imported.';
        } catch(error) {
          result.textContent=(m.appearanceInvalid||'Could not import appearance')+' · '+error.message;
        }
      };
      input.click();
    },'btn');
    const result=el(transfer,'p');
    result.setAttribute('role','status');
  }
  sync();
||||||| 5d0509b
  settingChoice(parent,m.appearance||'Appearance',[
    ['system',m.systemTheme||'System'],['light',m.lightTheme||'Light'],['dark',m.darkTheme||'Dark'],
    ['cream',m.creamTheme||'Cream'],['contrast',m.contrastTheme||'High contrast']
  ],get('appearance',fallback),window.RISetAppearance);
=======
  settingChoice(parent,m.appearance||'Appearance',[
    ['system',m.systemTheme||'System'],['light',m.lightTheme||'Light'],['dark',m.darkTheme||'Dark'],
    ['cream',m.creamTheme||'Cream'],['contrast',m.contrastTheme||'High contrast'],
    ['contrast-dark',(m.contrastTheme||'High contrast')+' · '+(m.darkTheme||'Dark')],
    ['contrast-yellow',m.yellowOnBlackTheme||'Yellow on black']
  ],storedAppearance(fallback),window.RISetAppearance);
>>>>>>> pr108
}

function collectionLayoutControl(parent) {
  const m=locales[get('ui','en')]||locales.en;
  const control=settingChoice(parent,m.collectionLayout||'Collection layout',
    [['list',m.listLayout||'List'],['grid',m.gridLayout||'Grid']],get('list-layout','list'),value=>{
      put('list-layout',value);
      applyLibraryAppearance();
    });
  control.dataset.collectionLayout='';
}
window.RIMountCollectionLayout=collectionLayoutControl;

function layoutPreferences(parent) {
  const m=messages;
  collectionLayoutControl(parent);
  for(const [key,label,items] of [
    ['tablet-split',m.tabletLayout||'Tablet layout',[['off',m.standard||'Standard'],['on',m.splitLayout||'Split view']]],
    ['content-width',m.contentWidth||'Reading width',[['',m.standard||'Standard'],['38',m.narrow||'Narrow'],['55',m.medium||'Medium'],['72',m.wide||'Wide']]],
    ['sidebar-width',m.sidebarWidth||'Sidebar width',[['',m.standard||'Standard'],['10',m.narrow||'Narrow'],['12',m.medium||'Medium'],['16',m.wide||'Wide']]]
  ]) {
    const control=settingChoice(parent,label,items,get(key,items[0][0]),value=>{put(key,value);applyLibraryAppearance();});
    control.dataset.layoutSetting=key;
  }
}

function readLearningPreferences(language) {
  const defaults={level:'',goal:'',minutes:'0'};
  try { return {...defaults,...JSON.parse(get('learning-preferences:'+language,'null'))}; } catch { return defaults; }
}

function putLearningPreferences(language,preferences) {
  return put('learning-preferences:'+language,JSON.stringify(preferences));
}

function learningPreferences(parent,{draft,language=selectedLanguage()}={}) {
  const m=messages,current=draft??readLearningPreferences(language);
  const levels=[['',m.notSure||'Not sure'],['beginner',m.beginner||'Beginner'],
    ['intermediate',m.intermediate||'Intermediate'],['advanced',m.advanced||'Advanced']];
  if(baseLanguage(language)==='ja')for(const code of ['N5','N4','N3','N2'])levels.push([code.toLowerCase(),code]);
  for(const [key,label,items] of [
    ['level',m.learningLevel||'Learning level',levels],
    ['goal',m.mainGoal||'Main goal',[['',m.notSure||'Not sure'],['listening',m.listen],['reading',m.readingGoal||'Reading'],['review',m.review]]],
    ['minutes',m.dailyPractice||'Daily practice',[[0,m.off||'Off'],...[5,10,15,30,45,60].map(n=>
      [n,new Intl.NumberFormat(m.tag,{style:'unit',unit:'minute',unitDisplay:'short'}).format(n)])]]
  ]) {
    const control=settingChoice(parent,label,items,current[key],value=>{current[key]=value;if(!draft)putLearningPreferences(language,current);});
    control.dataset.learningPreference=key;
  }
}

function mountQuickAppearance(parent) {
  messages=locales[get('ui','en')]||locales.en;
  const quick=el(parent,'details');
  quick.className='ri-quick-appearance';
  const summary=el(quick,'summary','Aa');
  summary.setAttribute('aria-label',messages.readingAppearance||'Reading appearance');
  const content=el(quick,'div');
  appearanceSettings(content,{quick:true});
}
window.RIMountQuickAppearance=mountQuickAppearance;
function languageSettings(parent,{course=false}={}) {
  const ui=get('ui','en'),m=locales[ui]||locales.en;
  const group=settingsSection(parent,'language',m.languageSettings||m.learn);
  const switcher=action(group,m.changeStudyLanguage+' · '+languageName(selectedLanguage(),ui),
    ()=>course?window.RIShowLibrary('language'):changeLanguage());
  switcher.dataset.changeStudyLanguage='';
  settingChoice(group,m.mean,knownLanguages().map(code=>[code,languageName(code,ui)]),selectedMeaning(),
    code=>put('mean:'+selectedLanguage(),code));
  interfaceLanguageControl(group,course?()=>window.RIRenderCourse?.():render);
  learningPreferences(group);
}
window.RIMountSharedSettings=(parent,{compact=false,courseText}={})=>{
  messages=locales[get('ui','en')]||locales.en;
  parent.lang=messages.tag;
  parent.dir=['ar','ur'].includes(messages.tag)?'rtl':'ltr';
  const status=el(parent,'output');
  status.dataset.sharedSettingsNotice='';
<<<<<<< HEAD
  languageSettings(parent,{course:true});
  appearanceSettings(settingsSection(parent,'reading',messages.readingAppearance||messages.display));
||||||| 5d0509b
  languageSettings(parent,{course:true});
  appearanceSetting(settingsSection(parent,'reading',messages.readingAppearance||messages.display),document.body.dataset.theme);
=======
  if(!compact)languageSettings(parent,{course:true});
  const reading=settingsSection(parent,'reading',messages.readingAppearance||messages.display);
  appearanceSetting(reading,document.body.dataset.theme);
  mountTextSettings(reading,{japanese:true,compact,courseText});
  if(compact)return;
>>>>>>> pr108
  writingAssistance(settingsSection(parent,'analysis',messages.practice||messages.study));
  dictionarySettings(settingsSection(parent,'downloads',messages.downloads||messages.download));
  libraryDataActions(settingsSection(parent,'data',messages.yourData||messages.backup));
  for(const [index,section] of [...parent.parentElement.querySelectorAll(':scope > .settings-section')].entries()) {
    const title=section.querySelector(':scope > h3');
    if(!title)continue;
    const content=[...section.childNodes].filter(node=>node!==title);
    const fold=el(section,'details');
    el(fold,'summary',title.textContent);
    title.remove();
    fold.append(...content);
    const key='settings-open:japanese-'+index;
    fold.open=get(key,'off')==='on';
    fold.ontoggle=()=>put(key,fold.open?'on':'off');
  }
};
function settingsView() {
  const m=messages,page=learningPage(m.settings);
  page.classList.add('ri-learning-settings');
  const packs=selectedPacks(),study=selectedLanguage(),meaningCode=selectedMeaning();
  languageSettings(page);
  const reading=settingsSection(page,'reading',m.readingAppearance||m.display);
<<<<<<< HEAD
  appearanceSettings(reading);
  settingRange(reading,m.original+' · '+(m.textSize||'Text size'),'size',30);
  settingRange(reading,m.reading+' · '+(m.textSize||'Text size'),'aid',21);
||||||| 5d0509b
  appearanceSetting(reading);
  settingRange(reading,m.original+' · '+(m.textSize||'Text size'),'size',30);
  settingRange(reading,m.reading+' · '+(m.textSize||'Text size'),'aid',21);
=======
  appearanceSetting(reading);
  mountTextSettings(reading);
>>>>>>> pr108
  settingToggle(reading,m.highlight,'highlight');
  const installedForms=new Map();
  for(const {pack} of packs)for(const island of pack.islands)for(const item of island.items) {
    for(const [key,detail] of forms(pack,item))
      if(key!=='text'&&!key.startsWith('@'))installedForms.set(key,detail);
    if(installedForms.size>10)break;
  }
  if(baseLanguage(study)==='zh'&&!installedForms.size) {
    installedForms.set('pinyin',{system:'Pinyin',latin:true});
    installedForms.set('zhuyin',{system:'Zhuyin',latin:false});
  }
  for(const [key,detail] of installedForms) {
    const preference=formPreference('line',key);
    settingToggle(reading,detail.system,preference,legacyReadingPreference('line',detail)).dataset.readingOption=preference;
  }
  settingToggle(reading,m.mean,'linemean');
  if(installedForms.has('kana'))settingToggle(reading,m.ruby,'ruby','off');
  settingToggle(reading,m.spacing,'spacing','off');
  settingToggle(reading,m.markers,'markers','off');

  const playback=settingsSection(page,'playback',m.playbackVoices||m.listen);
  settingChoice(playback,m.playbackSpeed||'Playback speed',[.75,1,1.25,1.5].map(rate=>[rate,rate+'×']),
    readerSetting('rate',1),value=>putReaderSetting('rate',value));
  settingToggle(playback,m.playMeanings||m.mean,'walk-meaning');
  const firstLine=(language)=>{
    for(const {pack} of packs)for(const island of pack.islands)for(const item of island.items) {
      const options=forms(pack,item);
      const match=baseLanguage(language)===baseLanguage(pack.language)?options.get('text'):options.get('@'+language);
      if(match)return match;
    }
    return null;
  };
  for(const code of new Set([study,meaningCode])) {
    const line=firstLine(code);
    const voices=localVoices(code).map(voice=>[voice.voiceURI,voice.name]);
    if(line?.audio)voices.unshift(['',m.recordedVoice||'Recorded voice']);
    if(voices.length)settingChoice(playback,languageName(code),voices,readerSetting('voice:'+code,voices[0][0]),
      value=>putReaderSetting('voice:'+code,value));
    else el(playback,'p',m.voice+' · '+languageName(code));
    if(line&&voices.length)action(playback,m.listen+' · '+languageName(code),()=>speak(line,0,()=>{},()=>{}));
  }

  const practice=settingsSection(page,'practice',m.practice||m.study);
  settingChoice(practice,m.dailyGoal||'Daily goal',[2,5,10,20].map(count=>[count,String(count)]),
    readerSetting('daily-goal','2'),value=>putReaderSetting('daily-goal',value));
  settingChoice(practice,m.reviewSize||'Review round size',[2,5,10,20].map(count=>[count,String(count)]),
    readerSetting('review-size','5'),value=>putReaderSetting('review-size',value));
  writingAssistance(practice);

  const downloads=settingsSection(page,'downloads',m.downloads||m.download);
  dictionarySettings(downloads);
  for(const {course} of packs)if(course)action(downloads,m.delete+' · '+courseTitle(course),async()=>{
    if(confirm(m.delete+' · '+course.title+'?')){await storage('courses','delete',course.id);await reload();}
  });
  action(downloads,m.courses,()=>goLearningPage('islands'));
  const data=settingsSection(page,'data',m.yourData||m.backup);
  libraryDataActions(data);
  if(typeof navigator.storage?.persist==='function')action(data,m.protectStorage||'Protect saved data',async()=>{
    const protectedStorage=await navigator.storage.persist();
    notice.textContent=protectedStorage?(m.storageProtected||'Storage protection enabled'):(m.storageUnprotected||'Keep a backup of your learning data');
  });
}

function freshDraft() { return {operationId:crypto.randomUUID(),storageKey:authoredPackKey(),study:selectedLanguage(),meaning:selectedMeaning(),name:'My sentences',source:'',selected:0,rows:[],explanations:{}}; }
function persistDraft() {
  try {
    const saved=JSON.stringify(createDraft);
    localStorage.setItem('islands:'+draftKey,saved);
    localStorage.setItem('islands:'+draftKey+':'+createDraft.study,saved);
  }
  catch (e) { failure(e); }
}
function invalidateExplanationRun() {
  explanationGeneration++;
  if(activeExplanationRun){activeExplanationRun.cancelled=true;activeExplanationRun.controller?.abort();}
  activeExplanationRun=null;
  explanationCancelButton?.remove();explanationCancelButton=null;
}
function parseDraft() {
  const previous=createDraft.rows||[], used=new Set();
  const rows=(createDraft.source||'').split(/\r?\n/).filter(raw=>raw.trim()).map(raw=>{
    const at=raw.indexOf('|');
    return {text:at<0?raw:raw.slice(0,at),meaning:at<0?'':raw.slice(at+1).trim()};
  }).filter(row=>row.text.trim());
  for(const row of rows) {
    const match=previous.find(old=>!used.has(old.id)&&old.text===row.text&&old.meaning===row.meaning);
    row.id=match?.id||createDraft.operationId+'-'+crypto.randomUUID();
    if(match)used.add(match.id);
  }
  const ids=new Set(rows.map(row=>row.id));
  for(const id of Object.keys(createDraft.explanations||{}))if(!ids.has(id))delete createDraft.explanations[id];
  createDraft.rows=rows;
  createDraft.selected=Math.max(0,Math.min(createDraft.selected,rows.length-1));
}
function createView() {
  invalidateExplanationRun();
  if(!createDraft) createDraft=freshDraft();
  if(!createDraft.operationId)createDraft.operationId=createDraft.id||crypto.randomUUID();
  parseDraft();
  const page=el(surface,'section');
  const bar=el(page,'nav');bar.setAttribute('aria-label','Create navigation');
  action(bar,'Back to islands',()=>{clearTimeout(assistTimer);invalidateExplanationRun();if(voicePreviewUtterance){voicePreviewGeneration++;voices?.cancel();voicePreviewUtterance=null;}state.createOpen=false;render()});
  el(page,'h2','Create sentences');
  el(page,'p','Paste one sentence or a dialogue. Use one line per sentence; add an optional meaning after |. Your draft stays on this device.');
  const langs=el(page,'div');langs.className='create-languages';
  const languageChoices=knownLanguages().map(code=>[code,languageName(code)+' · '+code]);
  for(const [key,label] of [['study','Study language'],['meaning','Meaning language']]) {
    const wrapper=el(langs,'label');el(wrapper,'span',label);
    const choices=key==='study'?[[selectedLanguage(),languageName(selectedLanguage())]]:languageChoices;
    const input=select(wrapper,choices,createDraft[key],value=>{if(createDraft[key]!==value){invalidateExplanationRun();createDraft[key]=value;createDraft.explanations={};persistDraft();paintPreview();refreshDictionary()}});
    if(key==='study') input.disabled=true;
    input.setAttribute('aria-label',label);
  }
  const dictionaryRow=el(page,'p');dictionaryRow.className='dictionary-availability';
  async function refreshDictionary() {
    const sequence=++availabilitySequence;
    const pairStudy=createDraft.study,pairMeaning=createDraft.meaning;
    const info=await RISentenceAnalysis.availability(pairStudy,pairMeaning);
    if(sequence!==availabilitySequence||!dictionaryRow.isConnected||pairStudy!==createDraft.study||pairMeaning!==createDraft.meaning)return;
    dictionaryRow.replaceChildren();
    const aiState=RI_AI.hasGeminiKeyForSession()?'AI explanations ready for this session':'AI needs Gemini setup in this session';
    if(pairStudy==='ja'&&pairMeaning==='en') {el(dictionaryRow,'span','Dictionary: Japanese common entries available offline · '+aiState);return;}
    if(!info.dictionaryAvailable) {el(dictionaryRow,'span','Dictionary: unavailable for this language pair · '+aiState);return;}
    if(info.bundled) {el(dictionaryRow,'span','Dictionary: '+info.entryCount.toLocaleString()+' entries available offline · '+aiState);return;}
    el(dictionaryRow,'span','Dictionary: '+info.entryCount.toLocaleString()+' entries · '+aiState);
    const button=action(dictionaryRow,info.offlineInstalled?'Remove offline dictionary':'Download offline dictionary · '+info.bytes.toLocaleString()+' bytes',async()=>{
      if(info.offlineInstalled)await RISentenceAnalysis.removeDictionary(pairStudy,pairMeaning);
      else await RISentenceAnalysis.downloadDictionary(pairStudy,pairMeaning);
      refreshDictionary();
    });button.className='dictionary-pack-action';
  }
  refreshDictionary().catch(error=>{dictionaryRow.textContent='Dictionary status unavailable. AI explanations remain available. '+error.message});
  const source=field(page,'Sentences · one per line · optional meaning after |',createDraft.source,true);
  source.parentElement.style.width='100%';source.parentElement.style.flex='0 0 100%';
  source.rows=4;source.style.width='100%';source.style.minHeight='8rem';source.setAttribute('aria-label','Sentences, one per line, optional meaning after vertical bar');
  source.placeholder='帰ったら電話してね。 | Call me when you get home, okay?';
  let assistTimer=null;
  const scheduleAssistedExplanation=()=>{clearTimeout(assistTimer);assistTimer=setTimeout(()=>{if(aiEnabled.checked)explainLine(createDraft.selected)},650)};
  source.oninput=()=>{invalidateExplanationRun();createDraft.source=source.value;parseDraft();persistDraft();paintPreview();scheduleAssistedExplanation()};
  requestAnimationFrame(()=>{if(source.isConnected)source.focus({preventScroll:true})});
  const name=field(page,'Island name',createDraft.name);name.oninput=()=>{invalidateExplanationRun();createDraft.name=name.value;persistDraft()};
  const aiSettings=el(page,'details');el(aiSettings,'summary','AI-assisted creation');
  const aiEnabled=field(aiSettings,'Enable sentence explanations after confirming what is sent');aiEnabled.type='checkbox';aiEnabled.checked=!!createDraft.aiEnabled;
  aiEnabled.onchange=()=>{clearTimeout(assistTimer);createDraft.aiEnabled=aiEnabled.checked;if(!aiEnabled.checked)invalidateExplanationRun();persistDraft();paintPreview();if(aiEnabled.checked)explainLine(createDraft.selected)};
  const geminiKey=field(aiSettings,'Gemini API key · kept in memory for this session only');geminiKey.type='password';geminiKey.autocomplete='off';geminiKey.setAttribute('aria-describedby','create-ai-privacy');geminiKey.oninput=()=>{invalidateExplanationRun();RI_AI.setGeminiKeyForSession(geminiKey.value);refreshDictionary()};
  el(aiSettings,'p','The key is not saved, backed up, or included in island exports. It is sent only to Google Gemini after you confirm an explanation request.').id='create-ai-privacy';
  const status=el(page,'p');status.setAttribute('role','status');status.className='create-status';
  const preview=el(page,'section');preview.setAttribute('aria-label','Sentence preview');preview.className='create-preview';preview.style.width='100%';preview.style.flex='0 0 100%';
  function paintPreview() {
    preview.replaceChildren();
    parseDraft();
    if(!createDraft.rows.length) {el(preview,'p','Paste a sentence to preview it.');return;}
    const heading=el(preview,'h3','Preview · '+createDraft.rows.length+' line'+(createDraft.rows.length===1?'':'s'));
    if(createDraft.rows.length>1){
      const chooser=select(preview,createDraft.rows.map((row,index)=>[String(index),String(index+1)+'. '+row.text.slice(0,52)]),String(createDraft.selected),value=>{invalidateExplanationRun();createDraft.selected=Number(value);persistDraft();paintPreview();scheduleAssistedExplanation()});
      chooser.setAttribute('aria-label','Choose selected sentence');
    }
    const displayIndices=createDraft.rows.length<=5?createDraft.rows.map((_,index)=>index):[createDraft.selected,...Array.from({length:4},(_,offset)=>(createDraft.selected+offset+1)%createDraft.rows.length)];
    for(const index of displayIndices) {const row=createDraft.rows[index];
      const card=el(preview,'article');card.className='create-line';
      card.style.width='100%';card.style.flex='0 0 100%';
      card.classList.toggle('selected',index===createDraft.selected);
      if(createDraft.rows.length>1){
        const selectLine=action(card,(index===createDraft.selected?'Selected sentence · ':'Choose sentence · ')+(index+1),()=>{invalidateExplanationRun();createDraft.selected=index;persistDraft();paintPreview();scheduleAssistedExplanation()});
        selectLine.setAttribute('aria-pressed',String(index===createDraft.selected));
        selectLine.setAttribute('aria-label',(index===createDraft.selected?'Selected sentence ':'Select sentence ')+(index+1));
      }
      const sentence=studyText(card,'p',row.text,createDraft.study);
      const voice=action(card,'Preview voice',()=>previewVoice(row.text,createDraft.study));
      voice.setAttribute('aria-label','Play sentence '+(index+1));
      if(active||paused){voice.title='Preview while keeping the current walk cue and bookmark.';voice.setAttribute('aria-description','The walk cue and bookmark are preserved; an active cue resumes after the preview.');const reason=el(card,'small','The walk cue and bookmark stay here. An active cue resumes after the preview.');reason.className='voice-preview-help';}
      const tokenArea=el(card,'div');tokenArea.className='create-analysis';
      RISentenceAnalysis.analyze(row.text,createDraft.study,createDraft.meaning).then(result=>{
        const analysis={...result,sourceItemId:row.id};
        if(!card.isConnected||!createDraft.rows.some(candidate=>candidate.id===row.id&&candidate.text===row.text))return;
        for(const token of analysis.tokens.filter(value=>value.word)) {
          const button=action(tokenArea,token.text,()=>showAnalysis(card,token,analysis));
          button.className='word-chip';button.lang=createDraft.study;
          button.setAttribute('aria-label',token.text+(token.reading?' · '+token.reading:'')+(token.meaning?' · '+token.meaning:''));
        }
        for(const phrase of analysis.phrases) {
          const button=action(tokenArea,phrase.text,()=>showAnalysis(card,phrase,analysis));
          button.className='word-chip grammar-chip';button.setAttribute('aria-label','Grammar phrase '+phrase.text);
        }
        el(card,'small',analysis.dictionaryAvailable?'Local dictionary available · '+createDraft.meaning:'No local dictionary for this language · AI explanation may still be available').className='dictionary-status';
      }).catch(()=>{});
      const meaning=field(card,'Meaning',row.meaning);meaning.oninput=()=>{if(row.meaning!==meaning.value){invalidateExplanationRun();row.meaning=meaning.value;delete createDraft.explanations[row.id];card.querySelector('.explanation-output')?.remove();createDraft.source=createDraft.rows.map(x=>x.text+(x.meaning?' | '+x.meaning:'')).join('\n');source.value=createDraft.source;persistDraft();scheduleAssistedExplanation()}};
      const result=createDraft.explanations?.[row.id];
      if(result) {
        const output=el(card,'div');output.className='explanation-output';
        el(output,'p',result.naturalMeaning).className='explanation-meaning';
        el(output,'p',result.structure);
        for(const point of result.grammar||[]) el(output,'p',point.text+' · '+point.explanation);
        action(output,'Use suggested meaning',()=>{invalidateExplanationRun();row.meaning=result.naturalMeaning;createDraft.source=createDraft.rows.map(x=>x.text+(x.meaning?' | '+x.meaning:'')).join('\n');source.value=createDraft.source;persistDraft();paintPreview()});
      }
    }
    const actions=el(preview,'div');actions.className='create-actions';
    const explain=action(actions,'Explain sentence',()=>explainLine(createDraft.selected));
    explain.setAttribute('aria-label','Explain selected sentence');
    if(createDraft.rows.length>1) {
      const bulk=action(actions,'Explain all '+createDraft.rows.length+' lines',()=>explainAll());
    }
    const target=select(actions,[['new','Save to a new island'],...state.personal.filter(p=>p.version===2&&p.language.toLowerCase()===createDraft.study.toLowerCase()).flatMap(p=>p.islands.filter(i=>{
      const pairs=new Set(i.items.flatMap(item=>Object.keys(item.translation||{})));
      return pairs.size===0||pairs.size===1&&pairs.has(createDraft.meaning.toLowerCase());
    }).map(i=>[String(state.personalKeys.get(p))+'::'+i.id,'Append to '+i.name]))],'new',value=>{invalidateExplanationRun();createDraft.target=value;persistDraft()});
    target.setAttribute('aria-label','Destination island');
    target.value=createDraft.target||'new';
    action(actions,'Save island',()=>saveDraft(target.value),'primary');
  }
  function makeExplanationRun(order) {
    const run={version:++explanationGeneration,study:createDraft.study,meaning:createDraft.meaning,
      rows:createDraft.rows.map(row=>({id:row.id,text:row.text,meaning:row.meaning})),order:[...order],controller:null,cancelled:false};
    activeExplanationRun=run;return run;
  }
  function explanationRunCurrent(run) {
    return activeExplanationRun===run&&!run.cancelled&&run.version===explanationGeneration&&
      run.study===createDraft.study&&run.meaning===createDraft.meaning&&run.rows.length===createDraft.rows.length&&
      run.rows.every((row,index)=>row.id===createDraft.rows[index]?.id&&row.text===createDraft.rows[index]?.text&&row.meaning===createDraft.rows[index]?.meaning);
  }
  function finishExplanationRun(run) {
    if(activeExplanationRun!==run)return;
    activeExplanationRun=null;
    explanationCancelButton?.remove();explanationCancelButton=null;
  }
  function installExplanation(run,row,result,message='Explanation ready. Review and edit the meaning before saving.') {
    if(!explanationRunCurrent(run))return false;
    createDraft.explanations={...(createDraft.explanations||{}),[row.id]:result};persistDraft();status.textContent=message;paintPreview();
    return explanationRunCurrent(run);
  }
  async function cachedForRun(run,row) {
    let cached=null;
    try {cached=await cachedExplanation(row.text,tag(run.study),tag(run.meaning),row.meaning)} catch {}
    if(!explanationRunCurrent(run))return {stale:true,cached:null};
    return {stale:false,cached};
  }
  async function requestExplanation(run,index) {
    if(!explanationRunCurrent(run))return false;
    const row=run.rows[index];if(!row)return false;
    const controller=new AbortController();run.controller=controller;
    status.textContent='Explaining line '+(index+1)+'…';
    const cancel=action(page,'Cancel explanation',()=>{status.textContent='Explanation cancelled. Manual editing and saving remain available.';invalidateExplanationRun()});
    explanationCancelButton=cancel;cancel.setAttribute('aria-label','Cancel explanation');
    try {
      const result=await window.RIExplainSentence(row.text,tag(run.study),tag(run.meaning),row.meaning,controller.signal);
      if(!explanationRunCurrent(run)||controller.signal.aborted)return false;
      try {await storeExplanation(row.text,tag(run.study),tag(run.meaning),row.meaning,result)} catch {}
      if(!explanationRunCurrent(run)||controller.signal.aborted)return false;
      return installExplanation(run,row,result);
    } catch(error) {
      if(explanationRunCurrent(run))status.textContent=(controller.signal.aborted?'Explanation cancelled. ':error.message+' ' )+'Manual editing and saving remain available.';
      return false;
    } finally {
      if(run.controller===controller)run.controller=null;
      cancel.remove();if(explanationCancelButton===cancel)explanationCancelButton=null;
    }
  }
  async function explainLine(index) {
    invalidateExplanationRun();
    if(!createDraft.rows[index])return false;
    const run=makeExplanationRun([index]),row=run.rows[index];
    try {
      const hit=await cachedForRun(run,row);
      if(hit.stale){finishExplanationRun(run);return false;}
      if(hit.cached){const installed=installExplanation(run,row,hit.cached,'Explanation restored from this device. Review and edit the meaning before saving.');finishExplanationRun(run);return installed;}
      if(!RI_AI.hasGeminiKeyForSession()){status.textContent='Enter a Gemini key in AI-assisted creation above. Manual meaning and saving work without AI.';finishExplanationRun(run);return false;}
      if(!confirm('Send only the selected sentence, study language, meaning language, and its supplied meaning (if present) to Gemini?')){finishExplanationRun(run);return false;}
      const succeeded=await requestExplanation(run,index);finishExplanationRun(run);return succeeded;
    } catch(error) {if(explanationRunCurrent(run))status.textContent=error.message+' Manual editing and saving remain available.';finishExplanationRun(run);return false;}
  }
  async function explainAll() {
    invalidateExplanationRun();
    if(!createDraft.rows.length)return;
    const order=[createDraft.selected,...createDraft.rows.map((_,i)=>i).filter(i=>i!==createDraft.selected)];
    const run=makeExplanationRun(order),missing=[];let restored=0;
    for(const index of run.order){
      const row=run.rows[index],hit=await cachedForRun(run,row);
      if(hit.stale){finishExplanationRun(run);return;}
      if(hit.cached){if(!installExplanation(run,row,hit.cached,'Restored local explanation. Review and edit the meaning before saving.')){finishExplanationRun(run);return;}restored++;}
      else missing.push(index);
    }
    if(!missing.length){status.textContent='All '+run.order.length+' explanations were restored from this device.';finishExplanationRun(run);return;}
    if(!RI_AI.hasGeminiKeyForSession()){status.textContent=restored?'Restored '+restored+' local explanations. Enter a Gemini key for the remaining lines.':'Enter a Gemini key in AI-assisted creation above. Manual meaning and saving work without AI.';finishExplanationRun(run);return;}
    if(!confirm('Explain all '+run.order.length+' lines? '+missing.length+' uncached sentence'+(missing.length===1?'':'s')+' and their supplied meanings will be sent to Gemini; '+restored+' will be restored on this device.')){finishExplanationRun(run);return;}
    if(!explanationRunCurrent(run)){finishExplanationRun(run);return;}
    let failed=false;
    for(const index of missing){
      if(!explanationRunCurrent(run))break;
      if(!await requestExplanation(run,index)){failed=true;break;}
      if(!explanationRunCurrent(run))break;
    }
    if(explanationRunCurrent(run)&&!failed)status.textContent='Bulk explanation finished. Review and edit each meaning before saving.';
    finishExplanationRun(run);
  }
  async function saveDraft(destination) {
    clearTimeout(assistTimer);invalidateExplanationRun();
    parseDraft();if(!createDraft.rows.length)throw Error('Add at least one sentence first.');
    const study=tag(createDraft.study),meaning=tag(createDraft.meaning);
    const items=createDraft.rows.map(row=>({id:row.id,kind:'sentence',text:row.text,translation:row.meaning?{[meaning]:row.meaning}:{}}));
    let pack,island,writeKey=createDraft.storageKey;
    if(destination&&destination!=='new') {
      const [storageKey,islandId]=destination.split('::');
      pack=state.personal.find(p=>String(state.personalKeys.get(p))===storageKey);island=pack?.islands.find(i=>i.id===islandId);
      if(!pack||!island||pack.language.toLowerCase()!==study)throw Error('Choose a matching editable personal island.');
      const existingIds=new Set(island.items.map(item=>item.id));
      const pairKey=item=>JSON.stringify([item.text.normalize('NFKC').trim(),String(item.translation?.[meaning]||'').normalize('NFKC').trim()]);
      const existingPairs=new Set(island.items.map(pairKey));
      const additions=items.filter(item=>!existingIds.has(item.id)&&!existingPairs.has(pairKey(item)));
      if(!additions.length) {status.textContent='Every line is already in this island. No duplicates were added.';return;}
      pack={...pack,islands:pack.islands.map(i=>i.id===islandId?{...i,items:[...i.items,...additions]}:i)};
      writeKey=storageKey;
    } else {
      island={id:crypto.randomUUID(),name:createDraft.name||'My sentences',items};
      pack={format:'island-pack',version:2,language:study,app:RIPack.APP,islands:[island]};
    }
    await storage('personal','put',pack,writeKey);
    const prior=state.personal.findIndex(p=>state.personalKeys.get(p)===writeKey);
    if(prior<0)state.personal.push(pack);else state.personal[prior]=pack;
    state.personalKeys.set(pack,writeKey);
    const saved=pack;
    const savedIsland=saved.islands.find(i=>i.id===island.id)||saved.islands.at(-1);
    state.savedDestination={pack:saved,island:savedIsland};
    status.textContent='Saved. Your current walk and bookmark are unchanged until you choose Start listening.';
    action(page,'Start listening to '+savedIsland.name,()=>{stop();state.createOpen=false;state.readerMeaningLanguage=meaning;state.pack=saved;state.island=savedIsland;state.page=state.readerPage='islands';state.review=false;state.reviewRound=null;rememberIsland();state.features=saved.capabilities||['read','walk','review'];state.index=0;render();walk()},'primary');
    createDraft=freshDraft();persistDraft();source.value='';name.value=createDraft.name;
    for(const [index,key] of ['study','meaning'].entries())langs.querySelectorAll('select')[index].value=createDraft[key];
    paintPreview();
  }
  requestAnimationFrame(()=>source.focus({preventScroll:true}));
  paintPreview();
}
function previewVoice(text,language) {
  if(!voices||typeof SpeechSynthesisUtterance==='undefined') {notice.textContent='Voice preview is unavailable in this browser.';return;}
  const checkpoint=active||paused;
  const resumeAfterPreview=!!active;
  const place=checkpoint?{...checkpoint,time:media?.currentTime}:null;
  const checkpointPack=state.pack, checkpointIsland=state.island, checkpointIndex=state.index;
  const preview=++voicePreviewGeneration;
  if(place) {
    silence();
    active=null;
    paused={...place,native:false};
    paint();
  } else voices.cancel();
  const utterance=new SpeechSynthesisUtterance(text);utterance.lang=language;
  const voice=localVoices(language).find(item=>item.voiceURI===readerSetting('voice:'+language));if(voice)utterance.voice=voice;
  const sameCheckpoint=()=>!!place&&paused&&!active&&paused.key===place.key&&paused.offset===place.offset&&paused.time===place.time;
  const finish=()=>{
    if(preview!==voicePreviewGeneration)return;
    voicePreviewUtterance=null;
    if(resumeAfterPreview&&state.createOpen&&state.pack===checkpointPack&&state.island===checkpointIsland&&state.index===checkpointIndex&&sameCheckpoint())walk(place.key,place.offset,place.time);
  };
  utterance.onend=finish;
  utterance.onerror=()=>{notice.textContent='Voice preview failed. Saving and reading remain available.';finish()};
  voicePreviewUtterance=utterance;
  voices.speak(utterance);
}
function savedWordDetails(row,record) {
  studyText(row,'strong',record.word,record.studyLanguage);
  if(record.reading)studyText(row,'p',record.reading,record.studyLanguage);
  studyText(row,'p',record.sourceSentence,record.studyLanguage);
  if(record.meaning) {
    const reveal=()=>studyText(row,'p',record.meaning,record.meaningLanguage);
    if(readerSetting('wordmean')!=='off')reveal();
    else {
      const control=action(row,messages.show,()=>{control.remove();reveal();});
    }
  }
  action(row,'Play source sentence',()=>previewVoice(record.sourceSentence,record.studyLanguage));
  const context=record.sourceContext;
  if(!context||!inSelectedLanguage(record.studyLanguage))return;
  for(const {pack,island,features} of selectedIslands()) {
    if(pack.app.id!==context.app||island.id!==context.island)continue;
    const index=island.items.findIndex(item=>item.id===context.item&&forms(pack,item).get('text').text===record.sourceSentence);
    if(index<0)continue;
    action(row,messages.openLesson||'Open source line',()=>{
      row.closest('dialog')?.close();
      openIsland(pack,island,features,{index,meaningCode:record.meaningLanguage||null});
    }).dataset.openStarSource='';
    break;
  }
}
function showAnalysis(parent, item, analysis) {
  let panel=parent.querySelector('.analysis-detail');
  if(panel)panel.remove();
  panel=el(parent,'section');panel.className='analysis-detail';panel.setAttribute('aria-label','Word or grammar details');
  const entry=item.entry||null;
  el(panel,'h4',item.text+(entry?.headword&&entry.headword!==item.text?' · '+entry.headword:''));
  if(item.reading)el(panel,'p','Reading: '+item.reading);
  const meaningVisible=!analysis.reader||readerSetting('wordmean')!=='off';
  if(item.meaning&&meaningVisible)studyText(panel,'p',item.meaning,analysis.meaningLanguage);
  if(item.base&&item.base!==item.text)el(panel,'p','Dictionary form: '+item.base);
  if(item.explanation)el(panel,'p',item.explanation);
  if(!entry)el(panel,'p','No local dictionary entry. The original word stays in the sentence.');
  else {
    action(panel,'Dictionary details',()=>{
      const details=el(panel,'div');details.className='dictionary-details';
      if(entry.pos?.length)el(details,'p','Part of speech: '+entry.pos.join(', '));
      for(const sense of entry.senses||[])el(details,'p',Array.isArray(sense)?sense.join('; '):String(sense));
      const source=entry.sourceUrl||entry.sourceUrlTemplate;
      if(source) {const link=el(details,'a','Source · '+(entry.source||'dictionary'));link.href=source;link.target='_blank';link.rel='noopener noreferrer';}
      const teaching=analysis.teaching?.find(value=>value.id===item.id);
      if(teaching) {
        if(teaching.formation)el(details,'p','Formation: '+teaching.formation);
        if(teaching.contrast)el(details,'p','Usage comparison: '+teaching.contrast);
        for(const example of teaching.examples||[]) {
          const exampleRow=el(details,'div');el(exampleRow,'p',example.ja).lang='ja';if(readerSetting('wordmean')!=='off')el(exampleRow,'p',example.en).lang='en';
          action(exampleRow,'Play Japanese example',()=>speak({text:example.ja,language:'ja'},0,()=>{},()=>{}));
          action(exampleRow,'Add example to a personal island',()=>addExampleToPersonal(panel,analysis,example.ja,example.en));
        }
      }
    });
  }
  const starKey=JSON.stringify([analysis.studyLanguage,item.base||item.text]);
  const sentence=analysis.sentence;
  let savingStar=false,starChanged=false;
  const star=action(panel,'Star word with source sentence',async()=>{
    if(savingStar)return;
    savingStar=true;
    starChanged=true;
    star.setAttribute('aria-busy','true');
    try {
      if(await storage('starred','get',starKey)) {
        await storage('starred','delete',starKey);
        star.textContent='Star word with source sentence';
        starStatus.textContent='Star removed.';
        return;
      }
      const record={
        studyLanguage:analysis.studyLanguage,meaningLanguage:analysis.meaningLanguage,
        word:item.base||item.text,reading:item.reading||'',sourceSentence:sentence,
        meaning:meaningVisible?item.meaning||'':'',sourceContext:analysis.sourceContext,createdAt:Date.now()
      };
      await storage('starred','put',record,starKey);
      star.textContent='Remove star';
      starStatus.textContent='Saved with its source sentence.';
    } catch {
      starStatus.textContent='Could not update this star. Try again.';
    } finally {
      savingStar=false;
      star.removeAttribute('aria-busy');
    }
  });
  const starStatus=el(panel,'output');
  starStatus.setAttribute('role','status');
  storage('starred','get',starKey).then(record=>{
    if(record&&star.isConnected&&!starChanged)star.textContent='Remove star';
  }).catch(()=>{});
  action(panel,'View starred words',async()=>{
    let saved=parent.querySelector('.starred-detail');if(saved)saved.remove();
    saved=el(parent,'section');saved.className='starred-detail';saved.setAttribute('aria-label','Starred words');
    el(saved,'h4','Starred words');
    const records=await storage('starred','entries');
    const rows=records.map(([key,record])=>({record,key})).filter(value=>value.record.studyLanguage===analysis.studyLanguage);
    if(!rows.length)el(saved,'p','No starred words yet.');
    for(const value of rows){
      const row=el(saved,'article');
      savedWordDetails(row,value.record);
      action(row,'Remove star',async()=>{await storage('starred','delete',value.key);row.remove();const toggle=[...parent.querySelectorAll('.analysis-detail button')].find(button=>button.textContent==='Remove star');if(toggle)toggle.textContent='Star word with source sentence';if(!saved.querySelector('article'))el(saved,'p','No starred words yet.');});
    }
  });
  const occurrencePanel=el(panel,'section');occurrencePanel.className='occurrence-search';
  el(occurrencePanel,'h5','Other occurrences in your islands');
  const occurrenceStatus=el(occurrencePanel,'p','Search personal and imported islands in '+analysis.studyLanguage+'.');occurrenceStatus.setAttribute('role','status');
  let findOccurrences;
  findOccurrences=action(occurrencePanel,'Find in islands',async()=>{
    occurrenceStatus.textContent='Searching your personal islands…';
    const lines=[];
    for(const pack of state.personal)if(pack.language.toLowerCase()===analysis.studyLanguage.toLowerCase())for(const island of pack.islands)for(const line of island.items)
      if(line.id!==analysis.sourceItemId)lines.push({pack,island,line});
    for(const {course,payload} of state.courses)if(course.language.toLowerCase()===analysis.studyLanguage.toLowerCase()&&Array.isArray(payload.islands))for(const island of payload.islands)for(const line of island.items)
      if(line.id!==analysis.sourceItemId)lines.push({pack:payload,island,line});
    const wanted=new Set([item.text,item.base,item.entry?.headword].filter(Boolean).map(value=>String(value).normalize('NFKC').toLocaleLowerCase()));
    const occurrences=[];let cursor=0;
    const worker=async()=>{while(cursor<lines.length&&occurrences.length<8&&occurrencePanel.isConnected){const hit=lines[cursor++];let found=false;
      try{const result=await RISentenceAnalysis.analyze(hit.line.text,hit.pack.language,analysis.meaningLanguage);found=result.tokens.some(token=>[token.text,token.base,token.entry?.headword].filter(Boolean).some(value=>wanted.has(String(value).normalize('NFKC').toLocaleLowerCase())))}catch{found=wanted.has(hit.line.text.normalize('NFKC').toLocaleLowerCase())}
      if(found)occurrences.push(hit);
    }};
    findOccurrences.disabled=true;
    try{
      await Promise.all(Array.from({length:Math.min(4,lines.length)},worker));
      if(!occurrencePanel.isConnected)return;
      if(!occurrences.length){occurrenceStatus.textContent='No other occurrences found in your personal islands.';return;}
      occurrenceStatus.textContent='Found '+occurrences.length+' occurrence'+(occurrences.length===1?'':'s')+'.';
      for(const hit of occurrences.slice(0,8)){
        const row=el(occurrencePanel,'div');row.className='occurrence-row';
        action(row,'Open '+hit.island.name+' · '+hit.line.text,()=>{
          invalidateExplanationRun();state.createOpen=false;state.pack=hit.pack;state.island=hit.island;state.features=hit.pack.capabilities||['read','walk','review'];
          state.index=hit.island.items.indexOf(hit.line);render();
        });
        action(row,'Play occurrence',()=>previewVoice(hit.line.text,hit.pack.language));
      }
    }catch{if(occurrencePanel.isConnected)occurrenceStatus.textContent='Occurrence search is unavailable right now.'}
    finally{if(findOccurrences.isConnected)findOccurrences.disabled=false}
  });
  if(state.pack&&sentence) action(panel,'Add this example to a personal island',()=>addExampleToPersonal(panel,analysis,sentence,visible().get(meaning())?.text||''));
  const close=action(panel,'Close details',()=>panel.remove());close.setAttribute('aria-label','Close word details');
}
async function addExampleToPersonal(panel,analysis,text,translation='') {
  const name=window.prompt('Personal island for this example','Useful examples');
  if(name===null)return;
  try {
    const meaningVisible=readerSetting('wordmean')!=='off';
    const result=await window.RIWebSentenceTools.addExample(text,meaningVisible?translation:'',analysis.studyLanguage,analysis.meaningLanguage,name);
    if(panel.isConnected)el(panel,'small',result.duplicate?'This example is already in that personal island.':'Example added to your personal island.');
  } catch(error) {
    if(panel.isConnected)el(panel,'small','Could not save this example. Try again when storage is available.');
    failure(error);
  }
}
function progressKey() { return JSON.stringify([state.pack.language,state.pack.app.id,state.island.id]); }
function readerSetting(key,fallback='') {
  return get('reader:'+selectedLanguage()+':'+key,get(key,fallback));
}
function putReaderSetting(key,value) {
  put('reader:'+selectedLanguage()+':'+key,value);
}
let media;
function silence() {
  generation++;
  media?.pause();
  media=null;
  voices?.cancel();
}
function stop() {
  voicePreviewGeneration++;
  voicePreviewUtterance=null;
  silence();
  if(voices?.paused) voices.resume();
  active = paused = null;
  paint();
}
function localVoices(language) {
  const match=baseLanguage(language);
  return voices?.getVoices().filter(voice=>{
    const code=voice.lang.toLowerCase().replaceAll('_','-');
    return voice.localService&&baseLanguage(code)===match&&(language!=='zh'||code!=='zh-hk');
  })||[];
}
function speak(form,offset,onEnd,onBoundary,time) {
  silence();
  const n = generation;
  const available = localVoices(form.language);
  const preferred = available.find(v=>v.voiceURI===readerSetting("voice:"+form.language));
  function failed() {
    if(n!==generation) return;
    const skip = active?.key.startsWith('@');
    if(skip) onEnd();
    else { stop(); render(); }
    notice.textContent=messages.voice+' · '+form.language;
  }
  if(form.audio && !preferred) {
    const marks=form.audio.marks||[];
    const player=media=new Audio('data:audio/mpeg;base64,'+form.audio.data);
    player.playbackRate=Number(readerSetting('rate',1));
    const start=time ?? (marks.find(([,at])=>at===offset)?.[0]||0)/1000;
    if(start) player.currentTime=start;
    let last;
    function sync() {
      if(n!==generation) return;
      const at=marks.findLast(([ms])=>ms<=player.currentTime*1000)?.[1];
      if(last!==at) { last=at; onBoundary(at); }
    }
    player.onseeked=player.onpause=sync;
    player.ontimeupdate=sync;
    player.onplaying=()=>{
      function frame() {
        if(n!==generation || player.paused) return;
        sync();
        requestAnimationFrame(frame);
      }
      frame();
    };
    player.onended=()=>{ if(n===generation) onEnd(); };
    player.play().catch(failed);
    return;
  }
  if(!available?.length) {
    return failed();
  }
  const u = new SpeechSynthesisUtterance(form.text.slice(offset));
  u.lang = form.language;
  u.voice = preferred || available.find(v=>v.lang===form.language) || available[0];
  u.rate = Number(readerSetting('rate',1));
  u.onboundary = event=>{ if(n===generation && event.name==='word') onBoundary(offset+event.charIndex); };
  u.onend = ()=>{ if(n===generation) onEnd(); };
  u.onerror = failed;
  voices.speak(u);
}
function current() { return state.island.items[state.index]; }
function visible() { return forms(state.pack,current()); }
function meaningLanguage() {
  return state.readerMeaningLanguage||selectedMeaning()||Object.keys(current().translation||{})[0]||'en';
}
function meaning() { return '@'+meaningLanguage().toLowerCase(); }
function walk(key='text',offset=0,time) {
  voicePreviewGeneration++;
  voicePreviewUtterance=null;
  active = {key,offset};
  paused = null;
  render();
  speak(visible().get(key),offset,()=>{
    if(key==='text') {
      const {day,keys,ids,progress}=schedule();
      const index=state.index,recordKey=keys[index];
      const record=RIProgress.recordListen(progress,ids[index],day).records[ids[index]];
      state.reviews.set(recordKey,record);
      storage('reviews','put',{key:recordKey,record},recordKey).catch(failure);
    }
    if(key==='text'&&readerSetting('walk-meaning','on')==='on'&&visible().has(meaning()))walk(meaning());
    else if(state.index+1<state.island.items.length) { move(1); walk(); }
    else { stop(); render(); }
  },at=>{
    const place = active || paused;
    if (place) { place.offset=at??0; place.boundary=at; place.span=token(current(),key,at); paint(); }
  },time);
}
function move(delta) {
  stop();
  state.index=(state.index+delta+state.island.items.length)%state.island.items.length;
  put(progressKey(),state.index);
  rememberIsland();
  state.answer=false;
  render();
}
function paint() {
  const playing=active||paused;
  const seek=root.querySelector('select[data-seek]');
  if(seek && playing?.span?.[playing.key] && document.activeElement!==seek)
    seek.value=String(playing.span[playing.key][0]);
  for (const node of root.querySelectorAll('.library-reader .study[data-key]')) {
    const key = node.dataset.key;
    const place=playing;
    const ownWord=place?.key===key && place.boundary!=null && node.dataset.end;
    const hit = ownWord ? Number(node.dataset.start)<=place.boundary && place.boundary<Number(node.dataset.end)
      : place && (place.span?.[key]?place.span[key][0]===Number(node.dataset.start):
      key===place.key || (!key.startsWith('@')&&!place.key.startsWith('@')));
    node.style.background = hit && readerSetting('highlight')!=='off'?'#ffdf78':'';
    node.style.color = node.style.background?'#10191e':'';
  }
}
function formPreference(area,key) {return area+'/form/'+key;}
function legacyReadingPreference(area,form) {return readerSetting(area+(form.latin?'latin':'reading'),'on');}
function enabled(area,key,form) {
  if(key.startsWith('@'))return readerSetting(area+'mean')!=='off';
  return readerSetting(formPreference(area,key),legacyReadingPreference(area,form))!=='off';
}
function hasRuby(all) {
  return all.has('kana') && all.get('text').language.split('-')[0]==='ja' &&
    current().spans?.some(t=>t.text) && current().spans.every(t=>!t.text||t.kana);
}
function display(parent,area,span,reveal=false) {
  const all = visible();
  const primary = get('main:'+state.pack.language,'text');
  const first = all.has(primary) && (!span || span[primary])?primary:'text';
  const ruby = area==='line' && first==='text' && readerSetting('ruby')==='on' &&
    hasRuby(all) && enabled('line','kana',all.get('kana'));
  for(const key of new Set([first,...all.keys()])) {
    if(ruby && key==='kana') continue;
    const form = all.get(key);
    if(key.startsWith('@') && key!==meaning() || span && !span[key]) continue;
    if(key!==first && !enabled(area,key,form) && !(reveal && key===meaning())) continue;
    const row = studyText(parent,'p',undefined,form.tag||form.language);
    row.dataset.readingForm=key;
<<<<<<< HEAD
    row.style.setProperty('--line-base-size',readerSetting(key===first?'size':'aid',key===first?30:21)+'px');
    row.style.fontSize='calc(var(--line-base-size) * var(--line-text-scale, 1))';
    row.dataset.appearanceType=key.startsWith('@')?'translation':key==='text'?'study':'reading';
||||||| 5d0509b
    row.style.fontSize=readerSetting(key===first?'size':'aid',key===first?30:21)+'px';
=======
    row.dataset.readingSize=key===first?'size':key.startsWith('@')?'meaning-size':'aid';
>>>>>>> pr108
    if(area!=='line') {
      row.textContent=span?form.text.slice(...span[key]):form.text;
      continue;
    }
    const ranges=(current().spans||[]).map(s=>s[key]).filter(Boolean).sort((a,b)=>a[0]-b[0]);
    // Device boundaries are enough to follow the spoken form on personal
    // islands. They do not establish translations or enable word lookup.
    const inferred=!ranges.length && typeof Intl.Segmenter==='function';
    if(inferred) {
      const segmenter=new Intl.Segmenter(form.language,{granularity:'word'});
      for(const part of segmenter.segment(form.text))
        if(part.isWordLike) ranges.push([part.index,part.index+part.segment.length]);
    }
    let pos=0;
    function part(start,end,linked) {
      if(end<=start) return;
      const value=form.text.slice(start,end);
      if(!value.trim()) { row.append(value); return; }
      const button=action(row,value,()=>inspect(key,linked?token(current(),key,start):null,button),'study');
      if(ruby && key==='text' && linked) {
        const range=token(current(),key,start).kana;
        const reading=all.get('kana').text.slice(...range);
        if(reading!==value) {
          button.replaceChildren();
          const base=el(button,'ruby',value);
          el(base,'rt',reading).lang='ja-Kana';
        }
      }
      button.dataset.key=key;
      button.dataset.start=start;
      if(inferred) button.dataset.end=end;
    }
    for(const [start,end] of ranges) {
      part(pos,start,false);
      if(pos && readerSetting('markers')==='on') row.append('·');
      if(pos && readerSetting('spacing')==='on') row.append('\u2002');
      part(start,end,!inferred);
      pos=end;
    }
    part(pos,form.text.length,false);
  }
  if(!all.has(meaning()) || span && !span[meaning()]) {
    const gloss = span && state.pack.version===1 && meaning()==='@en' &&
      current().tokens?.[current().spans.indexOf(span)]?.gloss;
    if(!gloss) el(parent,'small',messages.missing+' · '+meaningLanguage());
    else if(reveal || readerSetting(area+'mean')!=='off') el(parent,'p',gloss);
  }
}
async function inspect(key,span,trigger) {
  if(active || paused?.native) {
    const place = {...(active || paused),time:media?.currentTime};
    stop();
    paused = {...place,native:false};
    render();
  }
  const dialog=el(root,'dialog');
  const title=el(dialog,'h2',messages[span?'word':'sentence']);
  title.id='library-inspection-title';
  dialog.setAttribute('aria-labelledby',title.id);
  const body=el(dialog,'div');
  if(span && (!span.text || visible().has(meaning()) && !span[meaning()] &&
    !(meaning()==='@en' && current().tokens?.[current().spans.indexOf(span)]?.gloss))) span=null;
  const area=span?'word':'sentence';
  title.textContent=messages[area];
  display(body,area,span);
  const sourceSentence=visible().get('text')?.text||current().text||'';
  const choices=el(dialog,'section');
  choices.className='reader-analysis';
  const lookupStatus=el(choices,'output');
  lookupStatus.setAttribute('role','status');
  lookupStatus.textContent=messages.dictionaryLoading;
  if(readerSetting(area+'mean')==='off') action(dialog,messages.show,()=>{body.replaceChildren();display(body,area,span,true)});
  let sentenceController=null,explanationRequest=0;
  const sentenceContext={pack:state.pack,island:state.island,index:state.index,id:current().id,source:sourceSentence,study:state.pack.language};
  const sentenceCurrent=()=>dialog.isConnected&&state.pack===sentenceContext.pack&&state.island===sentenceContext.island&&state.index===sentenceContext.index&&current().id===sentenceContext.id&&visible().get('text')?.text===sentenceContext.source&&state.pack.language===sentenceContext.study;
  action(dialog,'Explain sentence',async()=>{
    sentenceController?.abort();
    const request=++explanationRequest;
    const source=visible().get('text')?.text||current().text||'';
    const supplied=visible().get(meaning())?.text||'';
    const study=state.pack.language,meaningLang=meaningLanguage();
    const output=el(dialog,'section');output.className='sentence-explanation';output.setAttribute('aria-live','polite');
    const stillCurrent=()=>request===explanationRequest&&sentenceCurrent()&&source===sentenceContext.source&&study===sentenceContext.study&&meaningLang===meaningLanguage()&&supplied===(visible().get(meaning())?.text||'');
    let cached=null;
    try{cached=await cachedExplanation(source,study,meaningLang,supplied)}catch{}
    if(!stillCurrent())return;
    if(cached){
      const result=cached;output.setAttribute('data-source','local AI cache');
      const renderCached=()=>{if(!stillCurrent())return;output.replaceChildren();el(output,'h4','AI explanation · restored from this device');el(output,'p',result.naturalMeaning);el(output,'p',result.structure);for(const point of result.grammar){const row=el(output,'p');el(row,'strong',point.text+' · ');el(row,'span',point.explanation)}if(result.register)el(output,'p','Register: '+result.register);if(result.ambiguity)el(output,'p','Ambiguity: '+result.ambiguity)};
      if(readerSetting('sentencemean')==='off')action(output,messages.show,renderCached);else renderCached();return;
    }
    if(!RI_AI.hasGeminiKeyForSession()){el(output,'p','Enter a Gemini key in AI-assisted creation above. Manual study and listening remain available.');return;}
    if(!confirm('Send only this sentence, the study and meaning languages, and the supplied meaning (if present) to Gemini?')){output.remove();return;}
    if(!stillCurrent()){output.remove();return;}
    const controller=new AbortController();sentenceController=controller;
    const cancel=action(output,'Cancel explanation',()=>{controller.abort();output.replaceChildren();el(output,'p','Explanation cancelled. Manual study and listening remain available.')});
    try {
      const result=await window.RIExplainSentence(source,study,meaningLang,supplied,controller.signal);
      if(controller.signal.aborted||!stillCurrent())return;
      try{await storeExplanation(source,study,meaningLang,supplied,result)}catch{}
      if(controller.signal.aborted||!stillCurrent())return;
      cancel.remove();output.replaceChildren();output.classList.add('sentence-explanation');
      const renderResult=()=>{if(!stillCurrent())return;el(output,'h4','AI explanation');el(output,'p',result.naturalMeaning);el(output,'p',result.structure);for(const point of result.grammar){const row=el(output,'p');el(row,'strong',point.text+' · ');el(row,'span',point.explanation)}if(result.register)el(output,'p','Register: '+result.register);if(result.ambiguity)el(output,'p','Ambiguity: '+result.ambiguity)};
      if(readerSetting('sentencemean')==='off')action(output,messages.show,renderResult);else renderResult();
    } catch(error) { if(!controller.signal.aborted&&stillCurrent()){cancel.remove();el(output,'p',error.message+' Listening and manual study remain available.');} }
    finally{if(sentenceController===controller)sentenceController=null;}
  });
  const allForms=visible(),requested=allForms.get(key);
  const spokenKey=(requested.latin||requested.tag?.endsWith('-Bopo'))?'text':key;
  const form={...allForms.get(spokenKey)};
  if(span?.[spokenKey]) {
    form.text=form.text.slice(...span[spokenKey]);
    const data=form.audio?.words?.[span[spokenKey][0]];
    form.audio=data?{data}:null;
  }
  action(dialog,messages.listen+' · '+form.language,()=>speak(form,0,()=>{},()=>{}));
  const close=action(dialog,messages.close,()=>dialog.close());
  close.autofocus=true;
  dialog.onclose=()=>{
    const returnFocus=sentenceCurrent();
    sentenceController?.abort();
    explanationRequest++;
    silence();
    dialog.remove();
    if(returnFocus) {
      const matching=[...root.querySelectorAll('[data-key][data-start]')].find(node=>
        node.dataset.key===trigger?.dataset.key&&node.dataset.start===trigger?.dataset.start);
      (trigger?.isConnected?trigger:matching||root.querySelector('[data-library-line]'))?.focus({preventScroll:true});
    }
  };
  dialog.showModal();
  try {
    const result=await RISentenceAnalysis.analyze(sourceSentence,sentenceContext.study,meaningLanguage());
    if(!dialog.open||!sentenceCurrent())return;
    const analysis={...result,sourceItemId:sentenceContext.id,reader:true,sourceContext:{
      app:sentenceContext.pack.app.id,island:sentenceContext.island.id,item:sentenceContext.id
    }};
    const words=analysis.tokens.filter(item=>item.word);
    const start=span?.[key]?.[0];
    for(const item of (span?words.filter(value=>value.start<=start&&value.end>start):words)) {
      const choice=action(choices,item.text,()=>showAnalysis(body,item,analysis),'study');
      choice.lang=analysis.studyLanguage;
      choice.dir='auto';
    }
    for(const phrase of analysis.phrases) {
      const choice=action(choices,phrase.text,()=>showAnalysis(body,phrase,analysis),'grammar-chip');
      choice.lang=analysis.studyLanguage;
      choice.dir='auto';
    }
    lookupStatus.textContent=analysis.dictionaryAvailable?
      'Dictionary data · '+sentenceContext.study+' → '+meaningLanguage():'No dictionary data for this pair · AI explanation remains available';
  } catch {
    if(dialog.open&&sentenceCurrent())lookupStatus.textContent=messages.dictionaryUnavailable;
  }
}
function schedule() {
  const day=today();
  const keys=state.island.items.map(item=>reviewKey(state.pack,state.island,item,meaningLanguage()));
  const ids=keys.map((_,i)=>String(i));
  const records=Object.fromEntries(keys.map((key,i)=>[ids[i],state.reviews.get(key)]));
  const progress=RIProgress.normalise({records},ids);
  return {day,keys,ids,progress};
}
async function grade(correct) {
  const {day,keys,ids,progress}=schedule();
  const at=state.index;
  const key=keys[at];
  const round=state.reviewRound;
  if(round?.saving)return;
  const next=RIProgress.recordCheck(progress,ids[at],{day,correct,mode:'recall',hinted:false});
  const record=next.records[ids[at]];
  if(round)round.saving=true;
  try { await storage('reviews','put',{key,record},key); }
  finally { if(round)round.saving=false; }
  state.reviews.set(key,record);
  if(round) {
    if(state.reviewRound!==round||state.page!=='review'||state.createOpen||!state.pack||state.index!==at||schedule().keys[at]!==key) {
      if(document.body.dataset.riView==='library'&&!state.createOpen&&!state.choosingLanguage&&
        ['islands','review','progress'].includes(state.page)&&(!state.pack||state.readerPage!==state.page)) {
        const focused=document.activeElement?.dataset.learningPage;
        render();
        if(focused)root.querySelector('[data-learning-page="'+focused+'"]')?.focus({preventScroll:true});
      }
      return;
    }
    if(correct)round.correct++;
    else round.missed.push(round.entries[round.position]);
    round.position++;
    if(round.position<round.entries.length)showReviewEntry(round);
    else {
      state.reviewReport=round;
      state.reviewRound=null;
      state.pack=null;
      render();
      surface.focus({preventScroll:true});
    }
    return;
  }
  if(state.pack && state.review && state.index===at && schedule().keys[at]===key) {
    const order=ids.slice(at+1).concat(ids.slice(0,at+1));
    move(Number(RIProgress.rank(next,order,day)[0])-at);
  }
}
function reader() {
  const m=messages, all=visible();
  surface.classList.add('ri-reader-surface');
  const bar=el(surface,'section');
  bar.className='library-reader-tools';
  action(bar,m.close,()=>{stop();state.pack=null;state.reviewRound=null;state.readerMeaningLanguage=null;render()});
  mountQuickAppearance(bar);
  const more=el(bar,'details');
  more.className='library-reader-more';
  el(more,'summary',m.more);
  const moreTools=el(more,'div');
  const create=action(moreTools,m.create,()=>{state.createOpen=true;render()});create.disabled=!startupReady;
  action(moreTools,m.export,()=>download(state.pack,'island-pack.json'));
  action(moreTools,'Export to Anki',()=>downloadText(RIPack.anki(state.pack),'island-anki.txt'));
  const heading=el(surface,'h2');
  el(heading,'bdi',state.island.name).lang=state.pack.language;
  heading.append(' · '+(state.index+1)+' / '+state.island.items.length);
  heading.dataset.libraryLine='';
  heading.tabIndex=-1;
  if(!state.review&&get('tablet-split')==='on') {
    const sidebar=el(surface,'aside');
    sidebar.className='ri-reader-sidebar';
    sidebar.ariaLabel=m.lines;
    const first=Math.max(0,state.index-4);
    for(const [offset,item] of state.island.items.slice(first,first+9).entries()) {
      const index=first+offset;
      const button=action(sidebar,index+1+' · '+item.text,()=>{
        move(index-state.index);
        root.querySelector('[data-library-line]')?.focus();
      });
      button.lang=state.pack.language;
      if(index===state.index)button.setAttribute('aria-current','step');
    }
  }
  const card=el(surface,'article');
  card.className='library-reader';
  const position=el(card,'progress');
  position.className='ri-reading-progress';
  position.value=state.index+1;
  position.max=state.island.items.length;
  position.ariaLabel=m.line+' '+position.value+' / '+position.max;
  if(state.reviewRound)el(card,'p',(state.reviewRound.position+1)+' / '+state.reviewRound.entries.length).className='ri-learning-stats';
  if(state.review&&!state.answer) {
<<<<<<< HEAD
    const question=el(card,'p',(all.get(meaning())||all.get('text')).text);
    question.dir='auto';
    question.className='ri-reader-question';
||||||| 5d0509b
    el(card,'p',(all.get(meaning())||all.get('text')).text).dir='auto';
=======
    const cardForm=all.get(meaning())||all.get('text');
    studyText(card,'p',cardForm.text,cardForm.tag||cardForm.language).dataset.readingSize=all.has(meaning())?'meaning-size':'size';
>>>>>>> pr108
    action(card,m.show,()=>{state.answer=true;render()});
  } else {
    display(card,'line');
    if(state.review) {
      action(card,m.again,()=>grade(false));
      action(card,m.known,()=>grade(true));
    }
    if(state.features.includes('walk')) {
      const player=el(card,'section');
      action(player,active?m.pause:paused?m.resume:m.listen,()=>{
        voicePreviewGeneration++;
        if(active) {
          if(media) media.pause(); else voices.pause();
          paused = {...active,native:true};
          active = null;
          render();
        } else if (paused?.native) {
          active = paused;
          paused = null;
          if(media) media.play().catch(failure); else voices.resume();
          render();
        } else walk(paused?.key,paused?.offset,paused?.time);
      },'primary');
      select(player,[.75,1,1.25,1.5].map(v=>[v,v+'×']),readerSetting('rate',1),value=>{
        putReaderSetting('rate',value);
        if(media) media.playbackRate=Number(value);
        else if(active) walk(active.key,active.offset);
        else if(paused?.native) {
          const place=paused;
          stop();
          paused={...place,native:false};
          render();
        }
      }).ariaLabel=m.listen;
      const playing = active || paused;
      if (playing) {
        const key = playing.key;
        const spans = (current().spans||[]).map(t=>t[key]).filter(Boolean).sort((a,b)=>a[0]-b[0]);
        if(spans.length) {
          const seek=select(player,spans.map(([start,end])=>[start,all.get(key).text.slice(start,end)]),
          playing.offset,offset=>{
            const mark=all.get(key).audio?.marks?.find(([,at])=>at===Number(offset));
            if(media && mark) media.currentTime=mark[0]/1000;
            else if(paused) {
              stop();
              paused={key,offset:Number(offset),span:token(current(),key,Number(offset))};
              render();
            } else walk(key,Number(offset));
          });
          seek.ariaLabel=m.word;
          seek.dataset.seek=key;
        }
      }
    }
  }
  const nav=el(surface,'section');
  nav.className='library-line-actions';
  if(!state.reviewRound) {
    const previous=action(nav,document.documentElement.dir==='rtl'?'→':'←',()=>move(-1));
    previous.ariaLabel=m.previous||'Previous line';
    action(nav,m.next,()=>move(1));
  }
  if(state.features.includes('review')&&!state.reviewRound) action(nav,state.review?m.close:m.review,()=>{
    stop();
    if(!state.review) {
      const {progress,ids,day}=schedule();
      state.index=Number(RIProgress.rank(progress,ids,day)[0]);
    }
    state.review=!state.review;state.answer=false;render();
  });
  const options=el(surface,'details');
  options.className='library-reader-options';
  options.open=readerOptionsOpen;
  el(options,'summary',m.display);
  const textOptions=el(options,'section');
  textOptions.className='ri-settings-section';
  mountTextSettings(textOptions,{compact:true});
  const available=[...all].filter(([k])=>!k.startsWith('@'));
  const main='main:'+state.pack.language;
  select(options,available.map(([k,v])=>[k,k==='text'?m.original:v.system]),get(main,'text'),key=>{
    put(main,key);render();
  }).ariaLabel=m.original;
  function toggle(parent,key,label,fallback=['markers','spacing','ruby'].includes(key)?'off':'on') {
    const input=settingToggle(parent,label,key,fallback);
    input.dataset.readingOption=key;
    input.onchange=()=>{
      putReaderSetting(key,input.checked?'on':'off');
      render();
    };
  }
  toggle(options,'highlight',m.highlight);
  if(current().spans?.length>1) {
    toggle(options,'spacing',m.spacing);
    toggle(options,'markers',m.markers);
  }
  if(hasRuby(all) && get(main,'text')==='text') toggle(options,'ruby',m.ruby);
  for(const lang of new Set([state.pack.language,...(all.has(meaning())?[meaningLanguage()]:[])])) {
    const choices=localVoices(lang).map(v=>[v.voiceURI,v.name+' · '+v.lang]);
    if([...all.values()].some(f=>f.language===lang && f.audio)) choices.unshift(['','MP3 · '+lang]);
    if(!choices.length) el(options,'p',m.voice+' · '+lang);
    else select(options,choices,readerSetting('voice:'+lang,choices[0][0]),
      value=>putReaderSetting('voice:'+lang,value)).ariaLabel=m.listen+' · '+lang;
  }
  for(const area of ['line','word','sentence']) {
    const group=el(options,'section');el(group,'strong',m[area]);
    const alternateForms=available.filter(([key])=>key!=='text'&&key!==get(main,'text'));
    for(const [key,form] of alternateForms)toggle(group,formPreference(area,key),form.system,legacyReadingPreference(area,form));
    if(all.has(meaning()))toggle(group,area+'mean',m.mean+' · '+meaningLanguage());
  }
  paint();
}
window.RIWebSentenceTools={cachedExplanation,storeExplanation,storage,async addExample(text,translation,studyLanguage='ja',meaningLanguage='en',name='Useful examples'){
  const source=String(text||'').trim();if(!source)throw new Error('Choose a sentence example first.');
  const language=tag(studyLanguage),meaning=tag(meaningLanguage);
  const islandName=String(name||'Useful examples').trim()||'Useful examples';
  const result=await savePersonalExample({language,meaning,name:islandName,text:source,translation:String(translation||''),app:RIPack.APP});
  if(!result.duplicate)await reload();
  return result;
}};
document.body.dataset.riView='library';
startLibrary();
if('serviceWorker' in navigator && ['http:', 'https:'].includes(location.protocol)) navigator.serviceWorker.register('./worker.js',{updateViaCache:'none'}).catch(failure);
