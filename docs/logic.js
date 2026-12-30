// Calculs du budget, identiques à ceux de l'application Android (Logic.kt).
// Montants : centimes entiers positifs. Dates : « AAAA-MM-JJ ». Mois : « AAAA-MM ».
export const EXPENSE = 'EXPENSE', INCOME = 'INCOME';
const other = kind => kind === INCOME ? 'other-income' : 'other-expense';
export const isOther = id => id === 'other-income' || id === 'other-expense';

const cat = (id, name, emoji, kind = EXPENSE) => ({ id, name, emoji, kind, limit: 0 });
export const defaultCategories = () => [
  cat('housing', 'Logement', '🏠'), cat('groceries', 'Courses', '🛒'), cat('transport', 'Transport', '🚗'),
  cat('bills', 'Factures et abonnements', '💡'), cat('restaurants', 'Restaurants', '🍽️'), cat('leisure', 'Loisirs', '🎬'),
  cat('health', 'Santé', '💊'), cat('clothes', 'Vêtements', '👕'), cat('savings', 'Épargne', '🐷'), cat('other-expense', 'Autre', '📦'),
  cat('salary', 'Salaire', '💼', INCOME), cat('benefits', 'Aides et remboursements', '🤝', INCOME), cat('other-income', 'Autre revenu', '💰', INCOME),
];
export const emptyData = () => ({ version: 1, opening: null, currency: 'EUR', categories: defaultCategories(), operations: [], recurrings: [] });

// --- Dates ---
const p2 = n => String(n).padStart(2, '0');
export const toDate = s => new Date(+s.slice(0, 4), +s.slice(5, 7) - 1, +s.slice(8, 10) || 1);
export const iso = d => `${String(d.getFullYear()).padStart(4, '0')}-${p2(d.getMonth() + 1)}-${p2(d.getDate())}`;
export const addDays = (s, n) => { const d = toDate(s); d.setDate(d.getDate() + n); return iso(d); };
export const monthOf = s => s.slice(0, 7);
export const addMonths = (m, n) => iso(new Date(+m.slice(0, 4), +m.slice(5, 7) - 1 + n, 1)).slice(0, 7);
/** Jour voulu, ramené au dernier jour des mois plus courts. */
export const dayIn = (m, day) => `${m}-${p2(Math.min(day, new Date(+m.slice(0, 4), +m.slice(5, 7), 0).getDate()))}`;
export const endOf = m => dayIn(m, 31);

// --- Calculs ---
const sum = (list, f) => list.reduce((n, x) => n + f(x), 0);
export const signed = o => o.kind === INCOME ? o.cents : -o.cents;
export const category = (d, id, kind) =>
  d.categories.find(c => c.id === id) ?? d.categories.find(c => c.id === other(kind)) ?? defaultCategories().find(c => c.id === other(kind));
const byDateDesc = (a, b) => a.date < b.date ? 1 : a.date > b.date ? -1 : 0;
export const operationsIn = (d, m) => d.operations.filter(o => monthOf(o.date) === m).sort(byDateDesc);
export const total = (d, m, kind) => sum(operationsIn(d, m).filter(o => o.kind === kind), o => o.cents);
export const spentIn = (d, m, c) => sum(operationsIn(d, m).filter(o => o.kind === c.kind && category(d, o.categoryId, o.kind).id === c.id), o => o.cents);
export const advanced = r => ({ ...r, next: dayIn(addMonths(monthOf(r.next), Math.max(1, r.everyMonths)), r.day) });

/** Échéances actives pas encore enregistrées, jusqu'à `until` inclus. */
export function upcoming(d, until) {
  const out = [];
  for (let r of d.recurrings) if (r.active) for (; r.next <= until; r = advanced(r)) out.push(r);
  return out.sort((a, b) => a.next < b.next ? -1 : a.next > b.next ? 1 : 0);
}
export const balanceAt = (d, date) => (d.opening ?? 0) + sum(d.operations.filter(o => o.date <= date), signed) + sum(upcoming(d, date), signed);
export const expected = (d, until) => sum(upcoming(d, until), signed);
export const withBalance = (d, target, today) => ({ ...d, opening: target - sum(d.operations.filter(o => o.date <= today), signed) });

/** Transforme en opérations toutes les échéances arrivées à date. */
export function applyDue(d, today) {
  const made = [];
  const recurrings = d.recurrings.map(r => {
    while (r.active && r.next <= today) {
      made.push({ id: newId(), kind: r.kind, cents: r.cents, label: r.label, categoryId: r.categoryId, date: r.next, recurringId: r.id });
      r = advanced(r);
    }
    return r;
  });
  return made.length ? { ...d, operations: [...d.operations, ...made], recurrings } : d;
}
/** À la reprise, les échéances manquées pendant la pause sont sautées. */
export function resumed(r, today) {
  r = { ...r, active: true };
  while (r.next < today) r = advanced(r);
  return r;
}
export function withoutCategory(d, id) {
  const c = d.categories.find(x => x.id === id);
  if (!c || isOther(id)) return d;
  const move = x => x.categoryId === id ? { ...x, categoryId: other(c.kind) } : x;
  return { ...d, categories: d.categories.filter(x => x !== c), operations: d.operations.map(move), recurrings: d.recurrings.map(move) };
}
/** Remplace l'élément de même id, ou l'ajoute à la fin. */
export const upsert = (list, item) => list.some(x => x.id === item.id) ? list.map(x => x.id === item.id ? item : x) : [...list, item];

// --- Montants ---
export const currencies = { EUR: '€', CHF: 'CHF', CAD: '$', USD: '$US', GBP: '£', XOF: 'FCFA', MAD: 'DH', DZD: 'DA', TND: 'DT' };
export function money(cents, currency, sign = false) {
  const a = Math.abs(cents), whole = String(Math.floor(a / 100)).replace(/\B(?=(\d{3})+$)/g, '\u202f');
  // Le franc CFA n'a pas de centimes en pratique.
  const dec = currency === 'XOF' && a % 100 === 0 ? '' : ',' + p2(a % 100);
  return (cents < 0 ? '−' : sign && cents > 0 ? '+' : '') + whole + dec + '\u00a0' + currencies[currency];
}
export const plain = c => `${c < 0 ? '-' : ''}${Math.floor(Math.abs(c) / 100)},${p2(Math.abs(c) % 100)}`;
/** Accepte « 12 », « 12,5 », « 12.50 », « 1 234,56 » ; null si ce n'est pas un montant. */
export function parseAmount(text) {
  const m = /^([-−]?)(\d{0,9})(?:[.,](\d{0,2}))?$/.exec(String(text).replace(/\s/g, ''));
  if (!m || !(m[2] || m[3])) return null;
  const c = (+m[2] || 0) * 100 + +(m[3] || '').padEnd(2, '0');
  return m[1] && c ? -c : c;
}

// --- Sauvegarde (même format que l'application Android) et tableau ---
export const newId = () => globalThis.crypto?.randomUUID?.() ?? `${Date.now().toString(36)}-${Math.random().toString(36).slice(2)}`;
export const toBackup = d => JSON.stringify(d, null, 4);

/** Relit une sauvegarde en vérifiant chaque champ. Lève une erreur si quelque chose ne va pas. */
export function fromBackup(text) {
  const need = ok => { if (!ok) throw new Error('sauvegarde invalide'); };
  const str = v => { need(typeof v === 'string'); return v; };
  const int = v => { need(Number.isSafeInteger(v)); return v; };
  const amount = v => { need(int(v) >= 0); return v; };
  const kind = v => { need(v === EXPENSE || v === INCOME); return v; };
  const date = v => { need(/^(19|20|21)\d\d-\d\d-\d\d$/.test(v) && iso(toDate(v)) === v); return v; };
  const list = (v, f) => { need(Array.isArray(v)); return v.map(x => { need(x && typeof x === 'object'); return f(x); }); };
  const j = JSON.parse(text);
  need(j && Array.isArray(j.operations) && Array.isArray(j.categories));
  return {
    version: 1,
    opening: j.opening == null ? null : int(j.opening),
    currency: Object.hasOwn?.(currencies, j.currency) ?? j.currency in currencies ? j.currency : 'EUR',
    categories: list(j.categories, c => ({ id: str(c.id), name: str(c.name), emoji: str(c.emoji), kind: kind(c.kind), limit: amount(c.limit ?? 0) })),
    operations: list(j.operations, o => ({
      id: str(o.id), kind: kind(o.kind), cents: amount(o.cents), label: str(o.label), categoryId: str(o.categoryId), date: date(o.date),
      recurringId: o.recurringId == null ? null : str(o.recurringId),
    })),
    recurrings: list(j.recurrings ?? [], r => {
      need(int(r.day) >= 1 && r.day <= 31 && int(r.everyMonths ?? 1) >= 1);
      return {
        id: str(r.id), kind: kind(r.kind), cents: amount(r.cents), label: str(r.label), categoryId: str(r.categoryId), day: r.day,
        next: date(r.next), everyMonths: r.everyMonths ?? 1, active: r.active !== false,
      };
    }),
  };
}
export function toCsv(d) {
  // L'apostrophe évite qu'un tableur prenne un libellé pour une formule.
  const cell = s => `"${(/^[=+\-@]/.test(s) ? "'" + s : s).replace(/"/g, '""')}"`;
  const rows = [...d.operations].sort((a, b) => -byDateDesc(a, b)).map(o =>
    [o.date, o.kind === INCOME ? 'Revenu' : 'Dépense', cell(category(d, o.categoryId, o.kind).name), cell(o.label), plain(signed(o))].join(';'));
  return '\uFEFF' + ['Date;Type;Catégorie;Libellé;Montant', ...rows].map(r => r + '\r\n').join('');
}
