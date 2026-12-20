import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { ICONS } from '../../web/js/icons.js';

test('web toolbar icons match shared/tool-icons.json', () => {
  const shared = JSON.parse(readFileSync(new URL('../../shared/tool-icons.json', import.meta.url), 'utf8'));
  delete shared._about;
  assert.deepEqual(ICONS, shared);
});
