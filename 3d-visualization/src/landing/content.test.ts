import assert from 'node:assert/strict';
import { test } from 'node:test';
import { languages, type Language } from '../language';
import { componentsFor } from '../data/components';
import { twinCopy } from '../components/twinCopy';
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
}
