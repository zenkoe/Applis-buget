// node --test web/logic.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import * as L from '../docs/logic.js';

const today = '2026-12-15';
const op = (cents, date = today, kind = L.EXPENSE, categoryId = 'groceries') => ({ id: L.newId(), kind, cents, label: 'x', categoryId, date, recurringId: null });
const rec = (cents, next, kind = L.EXPENSE, everyMonths = 1) => ({ id: L.newId(), kind, cents, label: 'r', categoryId: 'bills', day: +next.slice(8), next, everyMonths, active: true });
const data = o => ({ ...L.emptyData(), ...o });

test('montants', () => {
  for (const [t, c] of [['12,5', 1250], ['12.50', 1250], ['1\u202f234,56', 123456], [',5', 50], ['-42', -4200], ['0', 0]]) assert.equal(L.parseAmount(t), c, t);
  for (const t of ['', ',', '-', 'abc', '1,234', '1,2,3']) assert.equal(L.parseAmount(t), null, t);
  assert.equal(L.money(123456705, 'EUR'), '1\u202f234\u202f567,05\u00a0€');
  assert.equal(L.money(-50, 'EUR'), '−0,50\u00a0€');
  assert.equal(L.money(150000, 'XOF'), '1\u202f500\u00a0FCFA');
  for (const c of [0, 5, 100, -99999]) assert.equal(L.parseAmount(L.plain(c)), c);
});
test('le solde saisi est celui affiché, puis suit les opérations', () => {
  const d = L.withBalance(data({ operations: [op(1000), op(500, '2026-12-18')] }), 10000, today);
  assert.equal(L.balanceAt(d, today), 10000);
  assert.equal(L.balanceAt(d, '2026-12-18'), 9500);
});
test('le 31 passe au 28 février puis revient au 31', () => {
  let r = rec(1, '2027-01-31'); const seen = [];
  for (let i = 0; i < 4; i++, r = L.advanced(r)) seen.push(r.next);
  assert.deepEqual(seen, ['2027-01-31', '2027-02-28', '2027-03-31', '2027-04-30']);
});
test('les échéances dues sont ajoutées une seule fois', () => {
  const d = L.applyDue(data({ recurrings: [rec(1000, '2026-10-05')] }), today);
  assert.deepEqual(d.operations.map(o => o.date), ['2026-10-05', '2026-11-05', '2026-12-05']);
  assert.equal(d.recurrings[0].next, '2027-01-05');
  assert.equal(L.applyDue(d, today), d);
});
test('le solde prévu est le même avant et après enregistrement des échéances', () => {
  const d = data({ opening: 50000, recurrings: [rec(10000, '2026-12-20'), rec(200000, '2026-12-28', L.INCOME), rec(30000, '2027-01-10', L.EXPENSE, 12)] });
  assert.equal(L.balanceAt(d, '2027-01-31'), 50000 - 20000 + 400000 - 30000);
  assert.equal(L.balanceAt(L.applyDue(d, '2027-01-05'), '2027-01-31'), L.balanceAt(d, '2027-01-31'));
});
test('une pause saute les échéances manquées', () => {
  const r = { ...rec(1, '2026-09-10'), active: false };
  assert.equal(L.applyDue(data({ recurrings: [r] }), today).operations.length, 0);
  assert.equal(L.resumed(r, today).next, '2027-01-10');
});
test('supprimer une catégorie garde ses opérations', () => {
  const d = L.withoutCategory(data({ operations: [op(700)] }), 'groceries');
  assert.equal(L.spentIn(d, '2026-12', d.categories.find(c => c.id === 'other-expense')), 700);
  assert.equal(L.withoutCategory(d, 'other-expense'), d);
});
test('sauvegarde relue à l’identique, fichiers abîmés refusés', () => {
  const d = data({ opening: 1, operations: [op(1234)], recurrings: [rec(5, today)] });
  assert.deepEqual(L.fromBackup(L.toBackup(d)), d);
  const bad = f => { const x = JSON.parse(L.toBackup(d)); f(x); return JSON.stringify(x); };
  for (const t of ['', '{}', '[]', '{"autre":1}', bad(x => { x.operations[0].cents = -1; }), bad(x => { x.operations[0].cents = '<b>'; }), bad(x => { x.operations[0].date = '2026-02-31'; }),
    bad(x => { x.recurrings[0].everyMonths = 0; }), bad(x => { x.categories[0].kind = 'AUTRE'; }), bad(x => { x.operations = [null]; })]) assert.throws(() => L.fromBackup(t), undefined, t);
});
test('tableau CSV', () => {
  const d = data({ operations: [{ ...op(1234), label: '=A1;"x"' }] });
  assert.ok(L.toCsv(d).includes('2026-12-15;Dépense;"Courses";"\'=A1;""x""";-12,34\r\n'));
});
// Le même fichier et les mêmes nombres sont vérifiés côté Android dans LogicTest.kt.
test('sauvegarde commune avec Android', () => {
  const d = L.fromBackup(readFileSync(new URL('exemple-sauvegarde.json', import.meta.url), 'utf8'));
  assert.equal(L.balanceAt(d, '2026-12-31'), 110711);
  assert.equal(L.balanceAt(d, '2027-03-31'), 412703);
  assert.equal(L.applyDue(d, '2027-03-31').operations.length, 12);
});
