// Fills in the expected results in shared/codec-cases.json from the JS codec.
// Run after adding cases, then run the Android unit tests: MarkdownCodecFixtureTest checks the Kotlin
// codec gives the same answers.
import { readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { parse, serialize, docJson, titleOf, previewOf } from '../../web/js/codec.js';

const file = fileURLToPath(new URL('../../shared/codec-cases.json', import.meta.url));
const cases = JSON.parse(readFileSync(file, 'utf8')).map(({ md }) => {
  const doc = parse(md);
  return { md, out: serialize(doc), title: titleOf(md), preview: previewOf(md), doc: docJson(doc) };
});
writeFileSync(file, JSON.stringify(cases, null, 1) + '\n');
console.log(`Updated ${cases.length} cases.`);
