// Donne à sw.js une version qui change dès qu'un fichier du site change : c'est ce qui déclenche la mise à jour.
//   node web/version.mjs          met à jour docs/sw.js
//   node web/version.mjs --check  échoue si on a oublié de le faire
import { createHash } from 'node:crypto';
import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
const docs = new URL('../docs/', import.meta.url), sw = new URL('sw.js', docs);
const text = readFileSync(sw, 'utf8'), line = /const VERSION = '.*';/;
const h = createHash('sha256').update(text.replace(line, ''));
for (const f of readdirSync(docs).filter(f => f !== 'sw.js' && !f.startsWith('.')).sort()) h.update(f).update(readFileSync(new URL(f, docs)));
const next = text.replace(line, `const VERSION = '${h.digest('hex').slice(0, 12)}';`);
if (next === text) console.log('version à jour');
else if (process.argv.includes('--check')) { console.error('Lancez : node web/version.mjs'); process.exit(1); }
else { writeFileSync(sw, next); console.log('version mise à jour'); }
