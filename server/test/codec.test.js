import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { parse, serialize, docJson, titleOf, previewOf } from '../../web/js/codec.js';

const cases = JSON.parse(readFileSync(new URL('../../shared/codec-cases.json', import.meta.url), 'utf8'));

test('codec matches the shared fixtures (also checked by the Kotlin tests)', () => {
  for (const c of cases) {
    assert.ok('out' in c, 'run: node scripts/update-codec-cases.js');
    const doc = parse(c.md);
    assert.deepEqual(docJson(doc), c.doc, c.md);
    assert.equal(serialize(doc), c.out, c.md);
    assert.equal(titleOf(c.md), c.title);
    assert.equal(previewOf(c.md), c.preview);
    // Saving what was read and reading it again changes nothing.
    assert.equal(serialize(parse(c.out)), c.out, c.md);
  }
});
