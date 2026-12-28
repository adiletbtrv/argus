import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { statSync } from 'node:fs';
import { test } from 'node:test';
import { languages, type Language } from '../language';
import { componentsFor } from '../data/components';
import { twinCopy } from '../components/twinCopy';
import timing from './audio/timing.json';
import { chaptersFor } from './chapters';
import { content } from './content';

function checkTranslations(source: unknown, translation: unknown, key: string) {
  if (typeof source === 'string') {
    assert.ok(typeof translation === 'string' && translation.trim(), key);
  } else if (source && typeof source === 'object') {
    assert.ok(translation && typeof translation === 'object', key);
    assert.deepEqual(Object.keys(translation).sort(), Object.keys(source).sort(), key);
    for (const [name, value] of Object.entries(source)) {
      checkTranslations(value, Reflect.get(translation, name), key + '.' + name);
    }
  }
}

for (const lang of Object.keys(languages) as Language[]) {
  test(lang + ' covers the landing, controls and all nine cane components', () => {
    checkTranslations(content.en, content[lang], lang + '.landing');
    checkTranslations(twinCopy.en, twinCopy[lang], lang + '.twin');
    const nodes = componentsFor(lang);
    assert.equal(nodes.length, 9);
    componentsFor('ru').forEach((base, i) => {
      assert.equal(nodes[i].id, base.id);
      checkTranslations(base, nodes[i], lang + '.' + base.id);
    });
  });

  test(lang + ' keeps award counts and narration aligned with the published text', () => {
    const chapters = chaptersFor(lang);
    const { starts, duration, sha256 } = timing[lang];
    const [aiu, inclusive, physical] = content[lang].awards;
    assert.equal(aiu[1], 'AIU Innovation Week');
    assert.match(aiu[2], /20.*(projects|проектов|долбоор)/);
    assert.match(inclusive[2], /70.*(participants|участников|катышуучу)/);
    assert.match(physical[0], /15/);
    assert.match(physical[2], /159 (applications|заявок|өтүнмө)/);
    assert.equal(chapters.length, starts.length);
    assert.equal(starts[0], 0);
    starts.forEach((start, i) => assert.ok(start < (starts[i+1] ?? duration)));
    assert.equal(createHash('sha256').update(JSON.stringify(chapters)).digest('hex'), sha256,
      'Review the recording and chapter positions when changing narrated content');
    const bytes = statSync(new URL('./audio/' + lang + '.mp3', import.meta.url)).size;
    assert.ok(Math.abs(bytes / 8000 - duration) < 1, 'Expected a complete 64 kbps recording');
  });
}
