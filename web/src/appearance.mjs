export const appearanceThemes=['system','light','dark','paper','midnight','oled','matcha','sakura','ocean','contrast'];
export const appearanceRanges={
  uiScale:[80,140],menuScale:[85,200],studyScale:[80,250],translationScale:[80,200],furiganaScale:[75,200]
};
export const appearanceChoices={
  theme:appearanceThemes,density:['compact','standard','large'],
  lineSpacing:['tight','normal','relaxed'],cardSpacing:['tight','normal','relaxed'],icons:['small','medium','large']
};
export const appearanceDefaults={
  theme:'system',accent:'default',density:'standard',
  uiScale:100,menuScale:100,studyScale:100,translationScale:100,furiganaScale:100,
  lineSpacing:'normal',cardSpacing:'normal',icons:'medium'
};
export const appearancePresets={
  compact:{density:'compact',uiScale:90,menuScale:100,studyScale:100,translationScale:100,furiganaScale:100,
    lineSpacing:'tight',cardSpacing:'tight',icons:'small'},
  comfortable:{density:'standard',uiScale:100,menuScale:100,studyScale:100,translationScale:100,furiganaScale:100,
    lineSpacing:'normal',cardSpacing:'normal',icons:'medium'},
  spacious:{density:'large',uiScale:110,menuScale:110,studyScale:115,translationScale:110,furiganaScale:110,
    lineSpacing:'relaxed',cardSpacing:'relaxed',icons:'large'},
  'easy-reading':{density:'standard',uiScale:110,menuScale:135,studyScale:145,translationScale:130,furiganaScale:130,
    lineSpacing:'relaxed',cardSpacing:'normal',icons:'medium'}
};
export const legacyAccents={teal:'default',blue:'#174B99',violet:'#593589',amber:'#774400',pink:'#8C2E56'};

function validAppearanceValue(key,value) {
  if(key==='accent')return value==='default'||typeof value==='string'&&/^#[0-9a-f]{6}$/i.test(value);
  const limits=appearanceRanges[key];
  if(limits)return Number.isInteger(value)&&value>=limits[0]&&value<=limits[1];
  return Boolean(appearanceChoices[key]?.includes(value));
}

export function appearancePatch(doc) {
  if(!doc||typeof doc!=='object'||Array.isArray(doc)||doc.format!=='language-apps-appearance'||doc.version!==1)
    throw Error('Unsupported appearance file.');
  const patch={};
  for(const key of Object.keys(appearanceDefaults)) {
    if(!Object.hasOwn(doc,key))continue;
    if(!validAppearanceValue(key,doc[key]))throw Error('Invalid appearance setting: '+key);
    patch[key]=key==='accent'&&doc[key]!=='default'?doc[key].toUpperCase():doc[key];
  }
  if(!Object.keys(patch).length)throw Error('No appearance settings in this file.');
  return patch;
}

export function appearanceDocument(appearance) {
  return {format:'language-apps-appearance',version:1,...Object.fromEntries(
    Object.keys(appearanceDefaults).map(key=>[key,appearance[key]]))};
}

export function normalizeAppearance(saved) {
  const result={...appearanceDefaults};
  for(const key of Object.keys(result))if(validAppearanceValue(key,saved?.[key]))result[key]=saved[key];
  return result;
}

export function matchingAppearancePreset(settings) {
  return Object.keys(appearancePresets).find(key=>Object.entries(appearancePresets[key])
    .every(([field,value])=>settings[field]===value))||'custom';
}

export function accessibleAccent(hex, dark) {
  const bytes=hex.slice(1).match(/../g).map(byte=>Number.parseInt(byte,16));
  const luminance=channels=>channels.map(channel=>{
    const n=channel/255;
    return n<=.04045?n/12.92:((n+.055)/1.055)**2.4;
  }).reduce((value,n,i)=>value+n*[.2126,.7152,.0722][i],0);
  const base=dark?[236,248,246]:[13,23,26];
  const limit=dark ? .48 : .10;
  let tone=bytes;
  for(let amount=.1;dark?luminance(tone)<limit:luminance(tone)>limit;amount+=.1) {
    tone=bytes.map((value,i)=>Math.round(value+(base[i]-value)*Math.min(amount,1)));
  }
  return {colour:'rgb('+tone.join(',')+')',ink:dark?'#090D10':'#FFFFFF'};
}
