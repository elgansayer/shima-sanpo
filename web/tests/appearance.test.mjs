import test from 'node:test';
import assert from 'node:assert/strict';
import {
  accessibleAccent, appearanceDefaults, appearanceDocument, appearancePatch, appearancePresets,
  matchingAppearancePreset, normalizeAppearance
} from '../src/appearance.mjs';

const fixture={
  format:'language-apps-appearance',version:1,theme:'ocean',accent:'#2563EB',density:'standard',
  uiScale:100,menuScale:115,studyScale:125,translationScale:110,furiganaScale:90,
  lineSpacing:'normal',cardSpacing:'tight',icons:'small'
};

test('the paired appearance fixture round trips without device or study data',()=>{
  const imported=appearancePatch({...fixture,account:'ignored',progress:{ignored:true}});
  assert.deepEqual(appearanceDocument(imported),fixture);
  assert.deepEqual(appearancePatch({format:fixture.format,version:1,menuScale:150}),{menuScale:150});
  assert.equal(appearancePatch({...fixture,accent:'#abcdee'}).accent,'#ABCDEE');
});

test('invalid values and unsupported transfer files fail before settings change',()=>{
  for(const change of [
    {format:'island-library'},{version:2},{uiScale:79},{uiScale:141},{menuScale:'100'},
    {menuScale:84},{studyScale:251},{translationScale:201},{furiganaScale:74},{theme:'unknown'},
    {accent:'red'},{density:'small'},{lineSpacing:'extra'},{cardSpacing:'wide'},{icons:'none'}
  ])assert.throws(()=>appearancePatch({...fixture,...change}));
  assert.throws(()=>appearancePatch({format:fixture.format,version:1}));
});

test('comfortable keeps device defaults and the standalone controls compose',()=>{
  assert.deepEqual(normalizeAppearance({uiScale:999,menuScale:1}),appearanceDefaults);
  assert.equal(matchingAppearancePreset(appearanceDefaults),'comfortable');
  assert.equal(matchingAppearancePreset({...appearanceDefaults,...appearancePresets.compact}),'compact');
  assert.equal(matchingAppearancePreset({...appearanceDefaults,studyScale:190}),'custom');
  for(const color of ['#FFFFFF','#000000','#FF0000','#2563EB','#FDE047']) {
    assert.equal(accessibleAccent(color,false).ink,'#FFFFFF');
    assert.equal(accessibleAccent(color,true).ink,'#090D10');
    assert.match(accessibleAccent(color,false).colour,/^rgb\(\d+,\d+,\d+\)$/);
  }
});
