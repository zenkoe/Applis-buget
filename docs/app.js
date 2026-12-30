import * as L from './logic.js';
const { EXPENSE, INCOME, signed } = L;

const $ = id => document.getElementById(id);
const esc = s => String(s).replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);

// --- Enregistrement : un seul texte JSON dans le stockage de l'appareil ---
const KEY = 'mon-budget', KEY_BACKUP = 'mon-budget-derniere-sauvegarde';
let D = L.emptyData();
let today = L.iso(new Date());
const thisMonth = () => L.monthOf(today);

function load() {
  let text = null;
  try { text = localStorage.getItem(KEY); } catch { say('Le stockage est bloqué : vos saisies ne seront pas conservées.'); }
  if (!text) return L.emptyData();
  try { return L.fromBackup(text); } catch {
    // Données illisibles : on les garde de côté, on ne les écrase jamais.
    try { localStorage.setItem(`${KEY}-illisible-${Date.now()}`, text); } catch { /* plus de place */ }
    say('Vos données étaient illisibles. Restaurez une sauvegarde dans les réglages.');
    return L.emptyData();
  }
}
function update(change) {
  const next = L.applyDue(change(D), today);
  if (next === D) return;
  D = next;
  try { localStorage.setItem(KEY, JSON.stringify(D)); }
  catch { say('Enregistrement impossible : faites une sauvegarde dans les réglages.'); }
}

// --- État de l'écran ---
const U = { tab: 'home', month: thisMonth(), q: '', settings: false };
let F = null;   // formulaire ouvert (opération ou échéance)
let G = null;   // dialogue ouvert
const ios = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
const installed = navigator.standalone === true || matchMedia('(display-mode: standalone)').matches;
// Sur iPhone, l'application installée et Safari ont chacun leurs données : on propose d'installer avant de saisir.
let askInstall = ios && !installed;

// --- Textes ---
const fmt = (s, o) => new Intl.DateTimeFormat('fr-FR', o).format(L.toDate(s)).replace(/(^|\s)1 (?=\D)/, (_, a) => `${a}1er `);
const cap = s => s[0].toUpperCase() + s.slice(1);
const mName = m => cap(new Intl.DateTimeFormat('fr-FR', { month: 'long', year: 'numeric' }).format(L.toDate(m)));
const mShort = m => new Intl.DateTimeFormat('fr-FR', { month: 'short' }).format(L.toDate(m)).replace('.', '');
const dShort = s => fmt(s, { day: 'numeric', month: 'short' }), dLong = s => fmt(s, { day: 'numeric', month: 'long', year: 'numeric' });
const rel = s => s === today ? 'Aujourd’hui' : s === L.addDays(today, -1) ? 'Hier' : s === L.addDays(today, 1) ? 'Demain'
  : cap(fmt(s, { weekday: 'long', day: 'numeric', month: 'long', ...(s.slice(0, 4) !== today.slice(0, 4) && { year: 'numeric' }) }));
const money = (c, sign) => L.money(c, D.currency, sign);

// --- Briques ---
const I = {
  home: '<path d="M4 11l8-7 8 7v9h-5v-6H9v6H4z"/>', ops: '<path d="M5 3l2 1.500L9.500 3 12 4.500 14.500 3 17 4.500 19 3v18l-2-1.500L14.500 21 12 19.500 9.500 21 7 19.500 5 21zM9 9h6M9 14h6"/>',
  budgets: '<path d="M12 3a9 9 0 1 0 9 9M12 3v5a4 4 0 1 0 4 4h5a9 9 0 0 0-9-9z"/>', recs: '<path d="M20 10V6H4v14h7M4 10h16M8 3v4M16 3v4M20.500 15.500A3.800 3.800 0 1 0 21 19M21 14v2.500h-2.500"/>',
  gear: '<path d="M4 7h9M17 7h3M4 17h3M11 17h9"/><circle cx="15" cy="7" r="2"/><circle cx="9" cy="17" r="2"/>',
  left: '<path d="M14.500 6l-6 6 6 6"/>', right: '<path d="M9.500 6l6 6-6 6"/>', x: '<path d="M6 6l12 12M18 6L6 18"/>', plus: '<path d="M12 5v14M5 12h14"/>',
  bin: '<path d="M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13"/>', back: '<path d="M20 12H5M11 6l-6 6 6 6"/>', share: '<path d="M12 15V3M8 6.500L12 3l4 3.500M8 10H5v11h14V10h-3"/>',
};
const ic = n => `<svg viewBox="0 0 24 24" aria-hidden="true">${I[n]}</svg>`;
const btn = (a, v, html, cls = '', attrs = '') => `<button type="button" class="${cls}" data-a="${a}" data-v="${esc(v)}" ${attrs}>${html}</button>`;
const icon = (a, v, n, label) => btn(a, v, ic(n), 'ic', `aria-label="${label}"`);
const chip = (a, v, on, t) => btn(a, v, t, '', `aria-pressed="${!!on}"`);
const badge = e => `<span class="em" aria-hidden="true">${esc(e)}</span>`;
const months = () => `<div class="month">${icon('month', -1, 'left', 'Mois précédent')}<span>${mName(U.month)}</span>${icon('month', 1, 'right', 'Mois suivant')}</div>`;
const line = (a, o, sub, off) => {
  const c = L.category(D, o.categoryId, o.kind), v = signed(o);
  return btn(a, o.id, `${badge(c.emoji)}<div><span>${esc(o.label || c.name)}</span><small>${esc(sub)}</small></div><b class="${v > 0 ? 'plus' : ''}">${money(v, true)}</b>`, `row${off ? ' off' : ''}`);
};
const entry = (a, title, sub) => btn(a, '', `<div><span>${title}</span><small>${sub}</small></div>`, 'row');
function budget(c) {
  const s = L.spentIn(D, U.month, c), left = c.limit - s, ratio = c.limit ? s / c.limit : 0;
  const detail = c.kind === INCOME ? '' : !c.limit ? '<small>Pas de limite</small>'
    : `<div class="bar"><i style="width:${Math.min(ratio, 1) * 100}%;background:${left < 0 ? '#dc3c3d' : ratio >= .85 ? '#fbb315' : 'var(--in)'}"></i></div>
       <small>${left < 0 ? `Limite de ${money(c.limit)} dépassée de ${money(-left)}` : `Reste ${money(left)} sur ${money(c.limit)}`}</small>`;
  return btn('cat', c.id, `${badge(c.emoji)}<div><div class="bl"><span>${esc(c.name)}</span><b>${money(s)}</b></div>${detail}</div>`, 'row');
}
const noOps = () => `<div class="empty">Aucune opération en ${mName(U.month).toLowerCase()}.</div>`;

// --- Écrans ---
const V = {
  home() {
    const now = thisMonth(), cur = U.month === now, end = L.endOf(U.month);
    const inc = L.total(D, U.month, INCOME), exp = L.total(D, U.month, EXPENSE);
    const lim = D.categories.filter(c => c.kind === EXPENSE && c.limit).map(c => [c, L.spentIn(D, U.month, c) / c.limit]).sort((a, b) => b[1] - a[1]).slice(0, 3);
    const last = U.month >= L.addMonths(now, -5) && U.month <= now ? now : U.month;
    const hist = [5, 4, 3, 2, 1, 0].map(i => L.addMonths(last, -i)).map(m => [m, L.total(D, m, INCOME), L.total(D, m, EXPENSE)]);
    const max = Math.max(1, ...hist.flatMap(h => [h[1], h[2]]));
    const head = D.opening === null
      ? `<h2>Quel est le solde de votre compte ?</h2><p>Indiquez-le une fois. L’application le tient ensuite à jour avec vos opérations.</p>${btn('bal', '', 'Indiquer mon solde', 'white')}`
      : `<div class="r"><span>${cur ? 'Solde aujourd’hui' : U.month < now ? `Solde au ${dLong(end)}` : `Solde prévu au ${dLong(end)}`}</span>${cur ? btn('bal', '', 'Corriger') : ''}</div>
         <div class="big">${money(L.balanceAt(D, cur ? today : end))}</div>${cur ? `<div class="sub">${money(L.balanceAt(D, end))} prévus au ${dShort(end)}</div>` : ''}`;
    return `${months()}<section class="hero">${head}<div class="two"><div><small>Revenus</small><b>${money(inc)}</b></div><div><small>Dépenses</small><b>${money(exp)}</b></div></div></section>
      ${needsBackup() ? `<div class="card">${entry('backup', 'Pensez à faire une sauvegarde', backupText())}</div>` : ''}
      ${lim.length ? `<h3>Budgets du mois ${btn('tab', 'budgets', 'Tout voir')}</h3><div class="card">${lim.map(l => budget(l[0])).join('')}</div>` : ''}
      ${D.operations.length ? `<h3>Six derniers mois</h3><div class="card pad"><small>${mName(U.month)}</small><div class="two">
        <div class="lg" style="--c:var(--in)"><div><small>Revenus</small><b>${money(inc)}</b></div></div><div class="lg" style="--c:var(--out)"><div><small>Dépenses</small><b>${money(exp)}</b></div></div></div>
        <div class="chart">${hist.map(([m, a, b]) => btn('pick', m, `<div class="cols"><i style="height:${a / max * 100}%;background:var(--in)"></i><i style="height:${b / max * 100}%;background:var(--out)"></i></div><span>${mShort(m)}</span>`, '',
          `aria-pressed="${m === U.month}" aria-label="${mName(m)} : revenus ${money(a)}, dépenses ${money(b)}"`)).join('')}</div></div>` : ''}
      <h3>Dernières opérations ${D.operations.length ? btn('tab', 'ops', 'Tout voir') : ''}</h3>
      <div class="card">${L.operationsIn(D, U.month).slice(0, 5).map(o => line('op', o, rel(o.date))).join('') || noOps()}</div>`;
  },
  ops: () => `<label class="f"><input id="q" type="search" enterkeyhint="search" value="${esc(U.q)}" placeholder="Rechercher une opération" aria-label="Rechercher une opération" autocomplete="off"></label><div id="list">${list()}</div>`,
  budgets() {
    const exp = D.categories.filter(c => c.kind === EXPENSE), lim = exp.filter(c => c.limit);
    const all = lim.reduce((n, c) => n + c.limit, 0), left = all - lim.reduce((n, c) => n + L.spentIn(D, U.month, c), 0);
    return `${months()}<div class="card pad">${lim.length
      ? `<div class="mute">${left >= 0 ? 'Reste à dépenser' : 'Budget total dépassé de'}</div><div class="fig">${money(Math.abs(left))}</div><small>sur ${money(all)} de budgets fixés</small>`
      : '<b>Fixez une limite par catégorie</b><div class="mute">Touchez une catégorie pour choisir combien vous voulez y dépenser au maximum chaque mois.</div>'}</div>
      <h3>Dépenses ${btn('newcat', EXPENSE, 'Ajouter')}</h3><div class="card">${exp.map(budget).join('')}</div>
      <h3>Revenus ${btn('newcat', INCOME, 'Ajouter')}</h3><div class="card">${D.categories.filter(c => c.kind === INCOME).map(budget).join('')}</div>`;
  },
  recs() {
    if (!D.recurrings.length) return '<div class="empty">Salaire, loyer, abonnements : enregistrez ici ce qui revient régulièrement. Chaque opération s’ajoutera toute seule le jour prévu.</div>';
    const end = L.endOf(thisMonth()), every = n => n === 1 ? '' : n === 12 ? ', tous les ans' : `, tous les ${n} mois`;
    return `<div class="card pad"><div class="mute">Encore attendu d’ici le ${dShort(end)}</div><div class="fig">${money(L.expected(D, end), true)}</div></div>
      <div class="card">${[...D.recurrings].sort((a, b) => b.active - a.active || (a.next < b.next ? -1 : 1)).map(r => line('rec', r, r.active ? `Le ${dShort(r.next)}${every(r.everyMonths)}` : 'En pause', !r.active)).join('')}</div>`;
  },
};
function list() {
  const q = U.q.trim().toLowerCase();
  // La recherche porte sur tout l'historique, pas seulement sur le mois affiché.
  const ops = q ? D.operations.filter(o => `${o.label} ${L.category(D, o.categoryId, o.kind).name}`.toLowerCase().includes(q) || L.plain(o.cents).includes(q.replace('.', ',')))
    .sort((a, b) => a.date < b.date ? 1 : a.date > b.date ? -1 : 0) : L.operationsIn(D, U.month);
  const days = new Map();
  for (const o of ops) days.set(o.date, [...(days.get(o.date) ?? []), o]);
  const html = [...days].map(([d, items]) => `<div class="day">${rel(d)}</div><div class="card">${items.map(o => line('op', o, L.category(D, o.categoryId, o.kind).name + (o.recurringId ? ', automatique' : ''))).join('')}</div>`).join('');
  return (q ? '' : months()) + (html || (q ? `<div class="empty">Aucun résultat pour « ${esc(U.q.trim())} ».</div>` : noOps()));
}

const field = (k, label, o = {}) => `<label>${label}<span class="f"><input id="f-${k}" data-f="${k}" value="${esc((o.src ?? F)[k] ?? '')}" type="${o.type ?? 'text'}" ${o.mode ? `inputmode="${o.mode}"` : ''} class="${o.huge ? 'huge' : ''}" autocomplete="off" enterkeyhint="done">${o.mode || o.unit ? L.currencies[D.currency] : ''}</span></label>`;
function form() {
  const c = L.parseAmount(F.amount), rec = F.type === 'rec';
  const past = rec && F.active && F.wasActive && F.date <= today;
  return `<div class="top sub">${icon('close', '', 'x', 'Fermer sans enregistrer')}<h1>${F.id ? 'Modifier l’' : 'Nouvelle '}${rec ? 'échéance' : 'opération'}</h1>${F.id ? icon('del', '', 'bin', 'Supprimer') : ''}</div>
  <div class="view form"><div class="seg">${chip('kind', EXPENSE, F.kind === EXPENSE, 'Dépense')}${chip('kind', INCOME, F.kind === INCOME, 'Revenu')}</div>
  ${field('amount', 'Montant', { mode: 'decimal', huge: true })}${F.tried && !(c > 0) ? '<span class="e">Saisissez un montant, par exemple 12,50</span>' : ''}
  <div class="lab">Catégorie</div><div class="chips">${D.categories.filter(x => x.kind === F.kind).map(x => chip('fcat', x.id, F.categoryId === x.id, esc(`${x.emoji}  ${x.name}`))).join('')}</div>${F.tried && !F.categoryId ? '<span class="e">Choisissez une catégorie</span>' : ''}
  ${field('label', 'Libellé (facultatif)')}${field('date', rec ? (F.id ? 'Prochaine échéance' : 'Première échéance') : 'Date', { type: 'date' })}
  ${past ? `<div class="note">${F.date === today ? 'L’opération d’aujourd’hui sera ajoutée tout de suite.' : `Les opérations dues depuis le ${dLong(F.date)} seront ajoutées tout de suite.`}</div>` : ''}
  ${rec ? `<div class="lab">Fréquence</div><div class="chips">${[[1, 'Mois'], [3, 'Trimestre'], [12, 'Année']].map(([n, t]) => chip('every', n, F.everyMonths === n, t)).join('')}</div>
  ${F.id ? `<div class="chips">${chip('active', 1, F.active, 'Active')}${chip('active', '', !F.active, 'En pause')}</div>` : ''}` : ''}</div>${btn('save', '', 'Enregistrer', 'save')}`;
}
const settings = () => `<div class="top sub">${icon('close', '', 'back', 'Retour')}<h1>Réglages</h1></div><div class="view">
  <div class="card">${entry('bal', 'Solde du compte', 'Le remettre d’accord avec celui de votre banque')}</div>
  <h3>Devise</h3><div class="chips">${Object.entries(L.currencies).map(([k, s]) => chip('cur', k, D.currency === k, s)).join('')}</div>
  <h3>Sauvegarde</h3><div class="card">${entry('backup', 'Enregistrer une sauvegarde', backupText())}${entry('restore', 'Restaurer une sauvegarde', 'Remplace les données de cet appareil')}${entry('csv', 'Exporter en tableau', 'Un fichier CSV pour Excel ou Numbers')}</div>
  <p class="note">Vos données restent sur cet appareil : rien n’est envoyé sur Internet ni à votre banque. Si vous supprimez l’application ou les données du navigateur, elles sont effacées : pensez à la sauvegarde.</p>
  <p class="note">La sauvegarde fonctionne aussi avec l’application Android, dans les deux sens.</p></div>`;
const install = () => `<div class="install"><img src="icon-180.png" alt=""><h1>Installer Mon Budget</h1><p>Installez-la avant de saisir vos comptes : l’application installée ne voit pas ce que vous écrivez dans Safari.</p>
  <ol><li>Dans Safari, touchez Partager ${ic('share')}. Selon votre iPhone, ce bouton est en bas de l’écran ou dans le menu « … ».</li><li>Choisissez « Sur l’écran d’accueil ».</li><li>Touchez « Ajouter », puis ouvrez Mon Budget depuis l’écran d’accueil.</li></ol>
  ${btn('skip', '', 'Continuer dans le navigateur', 'txt')}</div>`;

function dialog() {
  const many = (n, w) => `${n} ${w}${n > 1 ? 's' : ''}`;
  const [body, ok, danger] = {
    bal: () => [`<h2>Solde du compte</h2><p>Recopiez le solde affiché aujourd’hui par votre banque. Mettez un signe moins si vous êtes à découvert.</p>${field('v', 'Solde actuel', { src: G, unit: true })}`, 'Valider'],
    cat: () => [`<h2>${G.id ? esc(G.title) : 'Nouvelle catégorie'}</h2>${G.kind === INCOME ? '' : field('v', 'Limite par mois', { src: G, mode: 'decimal' })}${field('name', 'Nom', { src: G })}${field('emoji', 'Emoji', { src: G })}
      ${G.id && !L.isOther(G.id) ? btn('delcat', '', 'Supprimer la catégorie', 'txt danger') : ''}`, 'Enregistrer'],
    delcat: () => [`<h2>Supprimer « ${esc(G.title)} » ?</h2><p>Ses opérations seront conservées et rangées dans « Autre ».</p>`, 'Supprimer', true],
    del: () => [`<h2>Supprimer ?</h2><p>${F.type === 'rec' ? 'Les opérations déjà enregistrées sont conservées.' : 'Elle sera retirée de votre solde.'}</p>`, 'Supprimer', true],
    restore: () => [`<h2>Restaurer cette sauvegarde ?</h2><p>Elle contient ${many(G.data.operations.length, 'opération')} et ${many(G.data.recurrings.length, 'échéance')}. Les données de cet appareil (${many(D.operations.length, 'opération')}) seront remplacées.</p>`, 'Restaurer'],
  }[G.t]();
  return `<div class="dim"><div class="dlg" role="dialog" aria-modal="true">${body}${G.err ? `<span class="e" role="alert">${G.err}</span>` : ''}<div class="acts">${btn('no', '', 'Annuler', 'txt')}${btn('ok', '', ok, `txt${danger ? ' danger' : ''}`)}</div></div></div>`;
}

// --- Affichage ---
const TABS = [['home', 'Accueil', 'Mon Budget'], ['ops', 'Opérations'], ['budgets', 'Budgets'], ['recs', 'Échéances']];
let shown = '';
function draw(focusId) {
  const old = document.activeElement?.dataset?.a && `[data-a="${document.activeElement.dataset.a}"][data-v="${CSS.escape(document.activeElement.dataset.v)}"]`;
  const key = F ? 'form' : U.settings ? 'settings' : U.tab, scroll = shown === key ? document.querySelector('.view')?.scrollTop ?? 0 : 0;
  shown = key;
  const add = U.tab === 'budgets' ? '' : U.tab === 'recs' ? btn('add', 'rec', `${ic('plus')}Échéance`, 'fab', 'aria-label="Ajouter une échéance"') : btn('add', 'op', `${ic('plus')}Opération`, 'fab', 'aria-label="Ajouter une opération"');
  const tab = TABS.find(t => t[0] === U.tab);
  $('app').innerHTML = (askInstall ? install() : F ? form() : U.settings ? settings()
    : `<div class="top"><h1>${tab[2] ?? tab[1]}</h1>${icon('settings', '', 'gear', 'Réglages')}</div><main class="view">${V[U.tab]()}</main>
       <nav aria-label="Écrans">${add}${TABS.map(([t, n]) => btn('tab', t, `<i>${ic(t)}</i>${n}`, '', U.tab === t ? 'aria-current="page"' : '')).join('')}</nav>`) + (G ? dialog() : '');
  const view = document.querySelector('.view');
  if (view) view.scrollTop = scroll;
  const el = focusId ? $(focusId) : old && $('app').querySelector(old);
  if (el) el.focus({ preventScroll: true });
}
let timer;
function say(text) { $('toast').textContent = text; clearTimeout(timer); timer = setTimeout(() => { $('toast').textContent = ''; }, 4000); }

// --- Fichiers ---
const lastBackup = () => { try { return localStorage.getItem(KEY_BACKUP); } catch { return null; } };
const backupText = () => { const d = lastBackup(); return d ? `Dernière sauvegarde : ${rel(d).toLowerCase()}` : 'Aucune sauvegarde pour l’instant'; };
const needsBackup = () => D.operations.length >= 15 && !(lastBackup() >= L.addDays(today, -30));
/** Vrai si le fichier a été remis à l'utilisateur, faux s'il a annulé. */
async function give(name, type, text) {
  const file = new File([text], name, { type });
  // Sur iPhone, le menu Partager est le chemin fiable vers « Enregistrer dans Fichiers ».
  if (ios && navigator.canShare?.({ files: [file] })) {
    try { await navigator.share({ files: [file] }); return true; }
    catch (e) { if (e.name === 'AbortError') return false; }
  }
  const a = Object.assign(document.createElement('a'), { href: URL.createObjectURL(file), download: name });
  document.body.append(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 60000);
  return true;
}
$('file').addEventListener('change', async e => {
  const f = e.target.files[0];
  e.target.value = '';
  if (!f) return;
  try { G = { t: 'restore', data: L.fromBackup(await f.text()) }; } catch { say('Ce fichier n’est pas une sauvegarde de Mon Budget.'); }
  draw();
});

// --- Actions ; une valeur renvoyée est l'id du champ à activer ---
function open(type, o) {
  F = o ? { type, id: o.id, kind: o.kind, amount: L.plain(o.cents), categoryId: o.categoryId, label: o.label, date: o.date ?? o.next, everyMonths: o.everyMonths, active: o.active, wasActive: o.active, recurringId: o.recurringId }
    : { type, kind: EXPENSE, amount: '', categoryId: '', label: '', date: type === 'op' && U.month !== thisMonth() ? `${U.month}-01` : today, everyMonths: 1, active: true, wasActive: true };
}
const A = {
  skip() { askInstall = false; },
  tab(v) { U.tab = v; }, month(v) { U.month = L.addMonths(U.month, +v); }, pick(v) { U.month = v; },
  settings() { U.settings = true; }, close() { if (F) F = null; else U.settings = false; },
  add(v) { open(v); return 'f-amount'; },
  op(v) { open('op', D.operations.find(o => o.id === v)); }, rec(v) { open('rec', D.recurrings.find(r => r.id === v)); },
  kind(v) { if (F.kind !== v) { F.kind = v; F.categoryId = ''; } }, fcat(v) { F.categoryId = v; }, every(v) { F.everyMonths = +v; }, active(v) { F.active = !!v; },
  cur(v) { update(d => ({ ...d, currency: v })); },
  bal() { G = { t: 'bal', v: D.opening === null ? '' : L.plain(L.balanceAt(D, today)) }; return 'f-v'; },
  cat(v) { const c = D.categories.find(x => x.id === v); G = { t: 'cat', id: v, title: c.name, kind: c.kind, v: c.limit ? L.plain(c.limit) : '', name: c.name, emoji: c.emoji }; return c.kind === INCOME ? 'f-name' : 'f-v'; },
  newcat(v) { G = { t: 'cat', kind: v, v: '', name: '', emoji: '' }; return 'f-name'; },
  delcat() { G = { ...G, t: 'delcat', err: '' }; }, del() { G = { t: 'del' }; }, no() { G = null; },
  async backup() {
    if (await give(`mon-budget-${today}.json`, 'application/json', L.toBackup(D))) { try { localStorage.setItem(KEY_BACKUP, today); } catch { /* sans gravité */ } say('Sauvegarde prête.'); draw(); }
  },
  csv() { give(`mon-budget-${today}.csv`, 'text/csv', L.toCsv(D)); },
  restore() { $('file').click(); },
  ok() {
    const g = G;
    if (g.t === 'bal') {
      const c = L.parseAmount(g.v);
      if (c === null) { g.err = 'Montant non valide'; return 'f-v'; }
      update(d => L.withBalance(d, c, today));
    } else if (g.t === 'cat') {
      const limit = g.v.trim() ? L.parseAmount(g.v) : 0;
      if (limit === null || limit < 0) { g.err = 'Montant non valide'; return 'f-v'; }
      if (!g.name.trim()) { g.err = 'Donnez un nom à la catégorie'; return 'f-name'; }
      const c = { id: g.id ?? L.newId(), name: g.name.trim(), emoji: g.emoji.trim().slice(0, 12) || '🏷️', kind: g.kind, limit };
      update(d => ({ ...d, categories: L.upsert(d.categories, c) }));
    } else if (g.t === 'delcat') update(d => L.withoutCategory(d, g.id));
    else if (g.t === 'del') {
      const k = F.type === 'rec' ? 'recurrings' : 'operations', id = F.id;
      update(d => ({ ...d, [k]: d[k].filter(x => x.id !== id) }));
      F = null;
    } else if (g.t === 'restore') { update(() => g.data); U.settings = false; U.tab = 'home'; U.month = thisMonth(); say('Sauvegarde restaurée.'); }
    G = null;
  },
  save() {
    const cents = L.parseAmount(F.amount);
    F.tried = true;
    if (!(cents > 0)) return 'f-amount';
    if (!F.categoryId) return;
    const date = F.date || today, base = { id: F.id ?? L.newId(), kind: F.kind, cents, label: F.label.trim(), categoryId: F.categoryId };
    if (F.type === 'op') {
      const o = { ...base, date, recurringId: F.recurringId ?? null };
      update(d => ({ ...d, operations: [...d.operations.filter(x => x.id !== o.id), o] }));
    } else {
      const old = D.recurrings.find(r => r.id === F.id);
      // Une échéance du 31 affichée au 28 février reste au 31 si la date n'a pas été changée.
      const r = { ...base, day: old && old.next === date ? old.day : +date.slice(8), next: date, everyMonths: F.everyMonths, active: F.active };
      const done = old && !old.active && r.active ? L.resumed(r, today) : r;
      update(d => ({ ...d, recurrings: L.upsert(d.recurrings, done) }));
    }
    F = null;
  },
};
function act(a, v) { const f = A[a](v); draw(typeof f === 'string' ? f : undefined); }

$('phone').addEventListener('click', e => {
  const b = e.target.closest('[data-a]');
  if (b) act(b.dataset.a, b.dataset.v);
  else if (e.target.className === 'dim') act('no');
});
$('phone').addEventListener('input', e => {
  const t = e.target;
  if (t.id === 'q') { U.q = t.value; $('list').innerHTML = list(); } else if (t.dataset.f) (G ?? F)[t.dataset.f] = t.value;
});
$('phone').addEventListener('change', e => { if (e.target.id === 'f-date') draw(); });
addEventListener('keydown', e => {
  if (e.key === 'Enter' && e.target.dataset?.f) act(G ? 'ok' : 'save');
  else if (e.key === 'Enter' && e.target.id === 'q') e.target.blur();
  else if (e.key === 'Escape') { if (G) act('no'); else if (F || U.settings) act('close'); }
});

// Le clavier de l'iPhone recouvre la page : on réduit l'application à la partie visible.
const vv = window.visualViewport;
if (vv) {
  const fit = () => {
    const open = innerHeight - vv.height > 120;
    $('phone').style.height = open ? `${vv.height}px` : '';
    $('phone').style.top = open ? `${vv.offsetTop}px` : '';
  };
  vv.addEventListener('resize', fit); vv.addEventListener('scroll', fit);
}

// Retour dans l'application : le jour a pu changer, une nouvelle version a pu sortir.
let registration;
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState !== 'visible') return;
  const d = L.iso(new Date());
  if (d !== today) { if (U.month === thisMonth()) U.month = L.monthOf(d); today = d; update(x => x); if (!F && !G) draw(); }
  registration?.update().catch(() => {});
});
// Un autre onglet a modifié les données.
addEventListener('storage', e => { if (e.key === KEY) { D = load(); if (!F && !G) draw(); } });

D = load();
update(d => d);
draw();
navigator.storage?.persist?.().catch(() => {});
if ('serviceWorker' in navigator) {
  const hadVersion = !!navigator.serviceWorker.controller;
  navigator.serviceWorker.register('sw.js').then(r => { registration = r; }).catch(() => {});
  // Nouvelle version prête : on recharge, sauf si une saisie est en cours (elle s'appliquera à la prochaine ouverture).
  navigator.serviceWorker.addEventListener('controllerchange', () => { if (hadVersion && !F && !G) location.reload(); });
}
