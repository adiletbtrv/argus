import assert from 'node:assert/strict';
import { test } from 'node:test';
import { getLanguage } from './language';

test('an explicit language wins over the offline default and unrelated simulator options', () => {
  assert.equal(getLanguage('?view=accessible&lang=ky', 'ru'), 'ky');
  assert.equal(getLanguage('?lang=en&demo=1', 'ru'), 'en');
});

test('invalid or absent parameters fall back to the document language', () => {
  assert.equal(getLanguage('?lang=de', 'ru'), 'ru');
  assert.equal(getLanguage('', 'ky'), 'ky');
  assert.equal(getLanguage('', 'en'), 'en');
  assert.equal(getLanguage('?lang=constructor', ''), 'en');
});
