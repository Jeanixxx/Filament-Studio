// Hojas de abajo, un pedido abierto, cobrar, mensajes, crear, «Despachar» y la entrada desde el ícono.
let sheetBack = null, after = null;
function openSheet(html) {
  const s = $('#sheet'), was = s.classList.contains('on'); if (!was) sheetBack = document.activeElement; s.style.transform = ''; s.classList.remove('drag');
  s.innerHTML = `<div class="grab" data-grab></div>${html}`; s.scrollTop = 0; app.classList.add('veiled'); s.classList.add('on'); asleep(); $('#room').inert = true;
  if (was) anim(s.children[1], [{ opacity: 0, transform: 'translateX(24px)' }, { opacity: 1, transform: 'none' }], 240); s.tabIndex = -1; s.focus({ preventScroll: true });
}
function closeSheet() {
  const s = $('#sheet'); if (!s.classList.contains('on')) return; s.classList.remove('on', 'drag'); s.style.transform = ''; app.classList.remove('veiled'); $('#room').inert = false; awake(); DR = null; const f = after; after = null; if (f) f();
  if (sheetBack && sheetBack.isConnected && sheetBack.focus) sheetBack.focus({ preventScroll: true });
}
const pickOne = (l, on, a) => `<div class="chips hs opts">${l.map(t => { const [k, n] = Array.isArray(t) ? t : [t, t]; return `<button type="button" class="chip" aria-pressed="${k === on}" data-a="${a}:${esc(k)}"><span>${n}</span></button>`; }).join('')}</div>`;
const field = (id, label, v = '', type = 'text') => `<label class="fld"><span class="sr">${label}</span><input id="${id}" type="${type}" placeholder="${label}" value="${esc(v)}" autocomplete="off" enterkeyhint="done"></label>`;

// ---------------------------------------------------------------- un pedido abierto
let DR = null;
/** Cambia la etapa como siempre lo ha hecho el Taller: al entregar se descuenta el material; al reabrir, regresa. */
function setSt(o, s) { if (s === 3 && o.st !== 3) material(o, -1); else if (s !== 3 && o.st === 3) material(o, 1); const q = D.queue[o.p], i = q.indexOf(o.id); if (s >= 2) { o.step = stepsOf(o).length; if (i >= 0) q.splice(i, 1); } else if (i < 0) q.push(o.id); if (s === 3) o.out = HOY; else delete o.out; o.st = s; }
const pileOf = o => stepsOf(o).map((t, i) => `<button type="button" class="lyr press ${i < o.step ? 'on' : ''}" role="checkbox" aria-checked="${i < o.step}" data-a="step:${o.id}|${i}"><span class="cut">${esc(t)}</span>${i < o.step ? icon('check', 18, 2.8) : ''}</button>`).reverse().join('');
function openOrder(id) {
  const o = get(id); if (!o) return; hap('toque'); DR = { id, day: o.day }; const d = due(o);
  openSheet(`<div style="--c:${col(o.p)}"><div style="display:flex;gap:12px;align-items:flex-start"><div class="grow"><h1>${esc(o.t)}</h1><button type="button" class="press" style="min-height:32px;color:var(--accent)" data-a="client:${o.c}">${esc(cli(o.c).n)}</button></div><span class="ptag">${P4[o.p].n}<b class="num">${o.n} pza</b></span>${ib('pen', 'ed:' + id, 'Corregir pedido', 'style="margin:-6px -10px 0 -4px;color:var(--accent)"')}</div>
    <div class="pile" id="pile">${pileOf(o)}</div>
    <div class="steprow">${icon('cal', 21)}<button type="button" class="ib press" data-a="dr:-1" aria-label="Un día antes">${icon('back', 26, 2.1)}</button><button type="button" class="val num press" id="dr-day" data-a="pickday:${id}">${cap(rel(o.day))}</button><button type="button" class="ib press" data-a="dr:1" aria-label="Un día después">${icon('chev', 26, 2.1)}</button></div>
    <div class="steprow" style="padding-right:6px">${icon('coin', 21)}<span class="grow num" style="padding-left:12px;color:var(--ink)">${d > 0 ? `<b style="font-weight:500">Debe ${peso(d)}</b> <span class="small mist">de ${peso(o.total)}</span>` : `<b style="font-weight:500">Pagado</b> <span class="small mist">${peso(o.total)}</span>`}</span>${d > 0 ? btn('Cobrar', 'pay:' + id, 'soft') : ''}</div>
    <div style="display:flex;gap:8px;margin-top:14px"><span id="dr-go" class="grow" style="display:flex"></span><button type="button" class="b ghost sq press" data-a="msg:order|${id}" aria-label="Escribirle a ${esc(cli(o.c).n)}">${icon('chat', 23)}</button><button type="button" class="b ghost sq press" data-a="del:${id}" aria-label="Borrar pedido">${icon('bin', 23)}</button></div></div>`);
  drawDR();
}
function drawDR(n) {
  const o = get(DR.id), v = $('#dr-day'), t = cap(rel(DR.day)), ch = DR.day !== o.day, g = $('#dr-go'); if (v.textContent !== t) { v.innerHTML = `<span>${t}</span>`; anim(v.firstChild, [{ opacity: 0, transform: `translateX(${n * 22}px)` }, { opacity: 1, transform: 'none' }], 220); } v.style.color = o.st < 3 && DR.day && DR.day < HOY ? 'var(--bad)' : '';
  const want = ch ? 'mv' : 'st' + o.st + o.step; if (g.dataset.v === want) return; g.dataset.v = want; g.innerHTML = ch ? btn('Mover', 'mv:' + o.id, 'pri big fillw') : o.st < 3 ? btn(NEXT[o.st], 'next:' + o.id, 'pri big fillw') : btn('Reabrir', 'back:' + o.id, 'ghost big fillw'); if (n !== undefined) anim(g.firstChild, [{ transform: 'scale(.95)' }, { transform: 'none' }], 260, SPRING);
}
/** Tocar una capa del pedido la imprime; tocar una impresa regresa hasta ahí. */
function stepOrder(id, i) {
  const o = get(id), was = o.step, to = i < was ? i : i + 1; act(to > was ? stepsOf(o)[to - 1] : 'Una capa menos', () => { o.step = to; if (o.st === 0 && to > 0) setSt(o, 1); }, { h: to > was ? 'capa' : 'no' }); const p = $('#pile'); if (!p) return; p.innerHTML = pileOf(o); $('#dr-go').dataset.v = ''; drawDR(0);
  if (to > was) $$('.lyr', p).forEach((e, k, l) => { const n = l.length - 1 - k; if (n >= was && n < to) anim(e, [{ clipPath: 'inset(0 100% 0 0 round 11px)' }, { clipPath: 'inset(0 0% 0 0 round 11px)' }], 300, EASE, { delay: (n - was) * 90 }); });
}
let pickMonth = M0;
function pickDay(id, m) {
  const o = get(id) || NW; pickMonth = m || ((DR ? DR.day : o.day) || HOY).slice(0, 7); const first = pickMonth + '-01', lead = (dow(first) + 6) % 7, n = new Date(Date.UTC(+pickMonth.slice(0, 4), +pickMonth.slice(5), 0)).getUTCDate(), keep = DR, sel = id === 'new' ? NW.day : DR ? DR.day : o.day;
  openSheet(`<div><div class="when" style="padding:0">${ib('back', `pickday:${id}|${shiftM(pickMonth, -1)}`, 'Mes anterior')}<h1 style="font-size:20px">${cap(MN[mon(first)])}${pickMonth.slice(0, 4) === HOY.slice(0, 4) ? '' : ' ' + pickMonth.slice(0, 4)}</h1>${ib('chev', `pickday:${id}|${shiftM(pickMonth, 1)}`, 'Mes siguiente')}</div><div class="month" style="margin:0 -6px">${DL.map(l => `<span>${l}</span>`).join('')}${'<i></i>'.repeat(lead)}${[...Array(n)].map((_, k) => { const d = `${pickMonth}-${String(k + 1).padStart(2, '0')}`; return `<button type="button" class="md ${d === HOY ? 'hoy' : ''} ${d === sel && d !== HOY ? 'sel' : ''}" ${d < HOY ? 'style="color:var(--edge)"' : ''} data-a="setday:${id}|${d}" aria-label="${longDay(d)}">${k + 1}<i>${onDay(d).slice(0, 3).map(x => `<u style="background:${col(x.p)}"></u>`).join('')}</i></button>`; }).join('')}</div></div>`); DR = keep;
}
function openClient(id) {
  const c = cli(id), l = D.orders.filter(o => o.c === id).sort((a, b) => (b.day || b.made).localeCompare(a.day || a.made)), d = sum(l, due), el = l.filter(o => o.st < 3).slice(-1)[0]; hap('toque');
  openSheet(`<div><div style="display:flex;align-items:center;gap:14px"><span class="ava show" style="width:52px;height:52px;font-size:22px">${esc(c.n[0])}</span><div class="grow"><h1>${esc(c.n)}</h1>${c.tel ? `<span class="small mist num">${esc(c.tel)}</span>` : id === 'c0' ? '' : `<button type="button" class="small press" style="min-height:32px;color:var(--accent)" data-a="ed:${id}">Agregar WhatsApp</button>`}</div>${id === 'c0' ? '' : ib('pen', 'ed:' + id, 'Corregir cliente', 'style="color:var(--accent)"')}</div><div class="two" style="margin:16px 0 4px"><div class="tile"><span class="small mist">Compró</span><b class="num">${peso(sum(l, o => o.total))}</b></div><div class="tile"><span class="small mist">Debe</span><b class="num" style="${d ? 'color:var(--bad)' : ''}">${peso(d)}</b></div></div>
    <div style="margin-bottom:10px">${l.slice(0, 30).map(o => orow(o, undefined, ST[o.st]).replace(/data-drag="[^"]*"/, '')).join('') || '<p class="mist" style="padding:14px 0">Sin pedidos.</p>'}</div><div style="display:flex;gap:8px">${btn('Cotizar', 'quotefor:' + id, 'pri big grow')}${l.length ? `<button type="button" class="b ghost sq press" data-a="msg:order|${(l.find(o => due(o)) || l[0]).id}" aria-label="Escribirle">${icon('chat', 23)}</button>` : ''}</div></div>`);
}

// ---------------------------------------------------------------- teclado de montos
const KP = { s: '', fresh: true, fn: null, u: '$' };
function keypad({ title, v = 0, u = '$', quick = [], ok, fn, top = '' }) {
  Object.assign(KP, { s: v ? String(v) : '', fresh: true, fn, u }); const K = ['1', '2', '3', '4', '5', '6', '7', '8', '9', '.', '0', 'x'];
  openSheet(`<div>${title ? `<h1 style="text-align:center">${title}</h1>` : ''}${top}<p class="show num kpv" id="kpv" aria-live="polite"></p>${quick.length ? `<div class="asks" style="margin-bottom:10px">${quick.map(([t, x]) => btn(t, 'kpset:' + x, 'soft sm')).join('')}</div>` : ''}<div class="keys">${K.map(k => `<button type="button" class="press num" data-a="kp:${k}" aria-label="${k === 'x' ? 'Borrar' : k === '.' ? 'Punto' : k}">${k === 'x' ? icon('del', 27, 1.8) : k}</button>`).join('')}</div>${btn(ok, 'kpok', 'pri big fillw')}</div>`); drawKP();
}
function drawKP() { const e = $('#kpv'); e.innerHTML = KP.u === '$' ? '$' + (KP.s ? Number(KP.s.split('.')[0] || 0).toLocaleString('es-MX') + (KP.s.includes('.') ? '.' + KP.s.split('.')[1] : '') : '0') : `${KP.s || '0'} <span class="mist" style="font-size:24px">${KP.u}</span>`; e.classList.toggle('mist', KP.fresh); }
function kpKey(k) { hap('tic'); if (k === 'x') { KP.s = KP.fresh ? '' : KP.s.slice(0, -1); KP.fresh = false; } else { if (KP.fresh) { KP.s = ''; KP.fresh = false; } if (k === '.' && KP.s.includes('.')) return; if (KP.s.replace(/\..*/, '').length > 5 && k !== '.' && !KP.s.includes('.') || /\.\d\d$/.test(KP.s)) return; KP.s = (KP.s === '0' && k !== '.' ? '' : KP.s) + (k === '.' && !KP.s ? '0.' : k); } drawKP(); }
function payOrder(id) { const o = get(id), d = due(o); hap('toque'); keypad({ title: esc(cli(o.c).n), v: d, quick: [['Todo', d], ['Mitad', Math.round(d / 2)]], ok: 'Cobrado', fn: v => { v = Math.min(v, d); if (v > 0) paid(id, v); } }); }
const paid = (id, v) => { kick(9); act(`Cobrado ${peso(v)}: ${cli(get(id).c).n}`, () => { get(id).paid.push([HOY, v]); }, { h: 'caja', key: id }); };
const EX = {};
function spendSheet() { hap('toque'); EX.k = 'Material'; keypad({ top: `${field('ex-t', 'Qué fue')}<div id="ex-k">${pickOne(SPENDK, EX.k, 'exk')}</div>`, ok: 'Guardar gasto', fn: v => { const t = $('#ex-t').value.trim() || EX.k; if (!(v > 0)) return; const id = nid('g', 'gastos'); act(`Gasto ${peso(v)}: ${t}`, () => D.spend.push({ id, t, a: v, k: EX.k, day: HOY }), { key: id }); } }); }
function failSheet() { hap('toque'); EX.k = 'Merma'; EX.p = 'L'; keypad({ top: `${field('ex-t', 'Qué pasó')}<div id="ex-k">${pickOne(['Merma', 'Reposición'], EX.k, 'exk')}</div><div id="ex-p">${pickOne(PK.map(k => [k, P4[k].n]), EX.p, 'exp')}</div>`, ok: 'Guardar', fn: v => { const t = $('#ex-t').value.trim() || EX.k; if (!(v > 0)) return; const id = nid('e', 'fallas'); act(`Falla ${peso(v)}: ${t}`, () => D.fails.unshift({ id, t, k: EX.k, p: EX.p, a: v, day: HOY }), { key: id }); } }); }

// ---------------------------------------------------------------- gastos fijos
function fixedSheet() { hap('toque'); openSheet(`<div><h1>Gastos fijos</h1><p class="small mist" style="margin:4px 0 6px">Cada mes los registras de un toque.</p>${D.fixed.map(f => `<button type="button" class="row press" data-key="${f.id}" data-a="ed:${f.id}"><span class="mid"><b class="cut">${esc(f.t)}</b><span class="small mist">${esc(f.k)}</span></span><span class="end num">${peso(f.a)}</span></button>`).join('')}<div style="margin-top:14px">${btn(icon('plus', 22) + 'Gasto fijo', 'nu:f', 'pri big fillw')}</div></div>`); }

// ---------------------------------------------------------------- mensajes: la app los escribe, tú los envías
const firstName = n => n.trim().split(' ')[0] || 'hola';
/** Rellena una plantilla de seguimiento; lo que falte queda entre corchetes para que lo escribas. */
const fillTpl = (t, l) => t.replace(/\{nombre\}/g, firstName(l.n)).replace(/\{producto\}/g, l.w.trim() || 'lo que te interesó').replace(/\{novedad\}/g, '[escribe la novedad]').replace(/\{día\}/g, '[día]');
const TXT = {
  cot: o => `Hola ${cli(o.c).n}, te comparto tu cotización: ${o.n} pza de ${o.t}. Total ${peso(o.total)}. Para apartar tu fecha, anticipo sugerido de ${peso(o.total / 2)}. ¡Gracias!`,
  listo: o => `Hola ${cli(o.c).n}, tu pedido ya está listo. ${due(o) > 0 ? `Saldo pendiente: ${peso(due(o))}.` : 'Ya está pagado.'} ¿Cuándo pasas por él?`,
  cobro: o => `Hola ${cli(o.c).n}, te recuerdo el saldo pendiente de ${peso(due(o))} de tu pedido. ¡Gracias!`,
  quick: () => { const q = QU.price(); return `Hola, te comparto tu cotización: ${QU.n} pza a ${peso(q.each)} cada una. Total ${peso(q.total)}. Para apartar tu fecha, anticipo sugerido de ${peso(Math.round(q.total * 50) / 100)}. ¡Gracias!`; },
  sup: n => `Hola, quiero cotizar: ${low().filter(m => same(m.sup, n)).map(m => m.t).join(', ') || 'material'}. ¿Precio y disponibilidad?`,
};
/** La plantilla que toca según la etapa y los mensajes ya enviados (la elige core/Seguimiento.kt). */
const leadTpl = l => { const s = INFO.sugeridas[LSTB[l.st]] || []; return s[Math.min(l.touch, s.length - 1)] || (INFO.plantillas[0] || {}).id; };
const leadTxt = (l, id = leadTpl(l)) => { const p = INFO.plantillas.find(x => x.id === id); return p ? fillTpl(p.texto, l) : `Hola ${firstName(l.n)}, `; };
let MS = null;
function msgSheet(kind, id, k) {
  hap(k ? 'tac' : 'toque'); const o = kind === 'order' ? get(id) : kind === 'lead' ? D.leads.find(l => l.id === id) : id, name = kind === 'order' ? cli(o.c).n : kind === 'lead' ? o.n : kind === 'quote' ? 'Cotización' : id, tel = kind === 'order' ? cli(o.c).tel : kind === 'lead' ? o.tel : kind === 'sup' ? (supOf(id) || {}).tel : '';
  const L = kind === 'order' ? [['cot', 'Cotización'], ['listo', 'Listo'], ...(due(o) > 0 ? [['cobro', 'Cobro']] : [])] : kind === 'lead' ? INFO.plantillas.map(p => [p.id, esc(p.titulo)]) : []; k = k || (kind === 'order' ? o.st < 2 ? 'cot' : owes(o) ? 'cobro' : 'listo' : kind === 'lead' ? leadTpl(o) : kind === 'quote' ? 'quick' : 'sup'); MS = { kind, id, k, tel };
  openSheet(`<div><div style="display:flex;align-items:flex-start"><h1 class="grow">${esc(name)}</h1>${kind === 'lead' ? ib('pen', 'ed:' + id, 'Corregir prospecto', 'style="margin:-8px -10px 0 0;color:var(--accent)"') : ''}</div>${kind === 'lead' && (o.det || o.note || o.bud) ? `<p class="small mist">${esc([o.det, o.bud ? peso(o.bud) : '', o.note].filter(Boolean).join(' · '))}</p>` : ''}${L.length ? `<div id="ms-k" style="margin:8px -6px 0">${pickOne(L, k, `msgk:${kind}|${id}|`.slice(0, -1))}</div>` : '<div style="height:12px"></div>'}<textarea class="bub" id="bub" aria-label="Mensaje" rows="1">${esc(kind === 'lead' ? leadTxt(o, k) : TXT[k](o))}</textarea><div style="display:flex;gap:8px;margin-top:16px"><button type="button" class="b ghost sq press" data-a="copymsg" aria-label="Copiar">${icon('copy', 23)}</button>${kind === 'quote' || k === 'cot' ? `<button type="button" class="b ghost sq press" data-a="pdf:${kind}|${id}" aria-label="Mandar en PDF">${icon('pdf', 23)}</button>` : ''}${btn(icon('chat', 22) + 'Abrir chat', 'chat', 'pri big grow')}</div>${tel || kind === 'quote' ? '' : `<p class="small mist" style="text-align:center;margin-top:10px">Sin número: tú eliges a quién.</p>`}${kind === 'lead' ? `<div id="ld-h" style="margin-top:10px">${pickOne([['0', 'Frío'], ['1', 'Tibio'], ['2', 'Caliente']], String(o.hot), `hot:${id}`)}</div><div style="display:flex;gap:8px;margin-top:6px">${o.st === 4 ? '' : btn('Compró', `lst:${id}|4`, 'ghost grow')}${o.st === 5 ? btn('Retomar', `lst:${id}|1`, 'ghost grow') : btn('No compró', `lst:${id}|5`, 'ghost grow')}${o.no ? btn('Volver a escribirle', `yeswrite:${id}`, 'ghost grow') : btn('No escribirle', `nowrite:${id}`, 'ghost grow')}</div>` : ''}</div>`);
  growBub(); const on = $('#ms-k [aria-pressed="true"]'); if (on) on.parentElement.scrollLeft = on.offsetLeft - 60;
}
const growBub = () => { const b = $('#bub'); if (b) { b.style.height = 'auto'; b.style.height = b.scrollHeight + 'px'; } };
const copyTxt = t => N.copiar(t);
// Los tiempos del seguimiento salen de core/Seguimiento.kt (Cadencia), los mismos que usan los avisos.
const prox = l => { const v = N.proximo(LSTB[l.st], l.cyc, l.touch, l.sin); return v < 0 ? null : v; };
const setPx = (l, ms) => { l.px = ms; l.next = ms == null ? null : localDay(ms); };
const touched = l => { l.touch++; if (l.st !== 4) l.sin++; l.last = now(); setPx(l, prox(l)); if (l.px == null && l.st < 4) l.hot = 0; };
const replied = l => { l.sin = 0; l.hot = 2; l.last = now(); setPx(l, N.posponer('Mañana')); };
const stageLead = (l, s, why = '') => { l.st = s; l.cyc = now(); l.touch = 0; l.sin = 0; setPx(l, prox(l)); l.hot = s === 4 ? 2 : s === 5 ? 0 : l.hot; l.why = s === 5 ? why : ''; };
function chat() { const m = MS, t = $('#bub').value; closeSheet(); hap('listo'); N.whatsapp(m.tel || '', t); if (m.kind === 'lead') act('Tú envías el mensaje', () => touched(D.leads.find(l => l.id === m.id)), { h: null, key: m.id }); }
function pdf(kind, id) { hap('listo'); const q = QU.price(), o = kind === 'order' ? get(id) : { id: 'o0', c: '', t: '', p: QU.p, n: QU.n, total: q.total, day: null }; closeSheet(); N.pdf(JSON.stringify({ id: +o.id.slice(1), cliente: kind === 'order' && o.c !== 'c0' ? cli(o.c).n : '', descripcion: o.t === genT(o.p) ? '' : o.t, proceso: P4[o.p].n, piezas: o.n, precio: cents(o.total), entrega: o.day ? dayMs(o.day) : 0 })); }

// ---------------------------------------------------------------- crear
let NW = null;
function newOrder(c) {
  hap('toque'); const q = QU.price(); if (!NW || NW.done) NW = { c: c || '', name: '', tel: '', t: '', day: add(HOY, 7), ant: 50, org: '', mat: null }; if (c) NW.c = c; drawNew();
}
function drawNew() {
  const q = QU.price(), rec = [...new Set(D.orders.slice().sort((a, b) => b.made.localeCompare(a.made)).map(o => o.c))].filter(k => k !== 'c0').slice(0, 7); if (NW.c && !rec.includes(NW.c)) rec.unshift(NW.c);
  openSheet(`<div style="--c:${col(QU.p)}"><div style="display:flex;align-items:baseline;gap:10px"><h1 class="grow show" style="font-size:30px;line-height:40px">${peso(q.total)}</h1><span class="ptag">${P4[QU.p].n}<b class="num">${QU.n} pza</b></span></div>
    <div class="two" style="gap:10px;grid-template-columns:1.25fr 1fr">${field('nw-c', 'Cliente', NW.name)}${field('nw-w', 'WhatsApp', NW.tel, 'tel')}</div>${rec.length ? `<div id="nw-cs">${pickOne(rec.map(k => [k, esc(cli(k).n)]), NW.c, 'nwc')}</div>` : ''}${field('nw-t', 'Qué es', NW.t)}
    <div class="steprow">${icon('cal', 21)}<button type="button" class="ib press" data-a="nwd:-1" aria-label="Un día antes">${icon('back', 26, 2.1)}</button><button type="button" class="val num press" id="nw-day" data-a="pickday:new">${cap(rel(NW.day))}</button><button type="button" class="ib press" data-a="nwd:1" aria-label="Un día después">${icon('chev', 26, 2.1)}</button></div>
    <div style="display:flex;align-items:center;gap:12px;margin-top:10px"><span class="mist" style="width:70px">Anticipo</span><div class="seg" id="nw-a" style="flex:1"><i style="transform:translateX(${NW.ant * 2}%)"></i>${[[0, 'Nada'], [50, 'Mitad'], [100, 'Todo']].map(([k, t]) => `<button type="button" aria-selected="${NW.ant === k}" data-a="nwa:${k}">${t}</button>`).join('')}</div></div>
    <div id="nw-o" style="margin-top:6px">${pickOne(ORGS, NW.org, 'nwo')}</div>${D.stock.some(m => m.p === QU.p) ? `<div id="nw-m">${pickOne(D.stock.filter(m => m.p === QU.p).map(m => [m.id, 'Usar ' + esc(m.t)]), NW.mat, 'nwm')}</div>` : ''}
    <div style="margin-top:12px">${btn('Crear pedido', 'nwgo', 'pri big fillw')}</div></div>`);
}
const keepNew = () => { const a = $('#nw-c'), b = $('#nw-t'), c = $('#nw-w'); if (a) NW.name = a.value; if (b) NW.t = b.value; if (c) NW.tel = c.value; };
/** Lo que gasta de material con su merma, y las horas de máquina: las mismas cuentas de siempre. */
const useOf = () => { const v = QU.v[QU.p], r = D.rate; return +(QU.n * { L: v.a * v.b * (1 + r.laser_merma / 100), R: v.g * (1 + r.resina_fallas / 100), F: v.g * (1 + r.filamento_fallas / 100), P: v.a * v.b * (1 + r.plotter_merma / 100) }[QU.p]).toFixed(3); };
const hrsOf = () => { const v = QU.v[QU.p]; return +(QU.n * { L: v.k / 60, R: v.h, F: v.h, P: v.t / 60 }[QU.p]).toFixed(3); };
async function makeOrder() {
  keepNew(); if (!NW.c && !NW.name.trim()) { hap('borra'); anim($('#nw-c').parentElement, [{ transform: 'translateX(-7px)' }, { transform: 'translateX(6px)' }, { transform: 'translateX(-3px)' }, { transform: 'none' }], 260); $('#nw-c').focus(); return; }
  const q = QU.price(), w = NW, p = QU.p; closeSheet(); await wait(180); const id = nid('o', 'pedidos'); PE.f = 'abiertos'; PE.q = ''; PE.find = false; kick(16);
  act('Pedido creado', () => { const c = w.name.trim() ? clientOf(w.name) : w.c, x = D.clients.find(z => z.id === c); if (x && w.tel.trim()) x.tel = w.tel.trim(); D.orders.push({ id, c, t: w.t.trim() || genT(p), p, n: QU.n, total: q.total, cost: +(q.cost * QU.n).toFixed(2), made: HOY, day: w.day, st: 0, step: 0, sd: 0, tk: P4[p].steps.map(t => [0, t, false]), paid: w.ant ? [[HOY, Math.round(q.total * w.ant) / 100]] : [], org: w.org, hrs: hrsOf(), mat: w.mat, use: useOf(), out: null }); }, { h: w.ant ? 'caja' : 'listo' });
  NW = null; go('pedidos', { sub: 0 }); setTimeout(() => { const e = $(`[data-key="${id}"]`, page()); if (e) e.scrollIntoView({ block: 'center', behavior: still() ? 'instant' : 'smooth' }); halo(id); }, 460);
}
const RM = {};
function remSheet() { hap('toque'); Object.assign(RM, { day: HOY, rep: '' }); openSheet(`<div><h1>Recordarme</h1>${field('rm-t', 'Qué')}<div id="rm-d">${pickOne([[HOY, 'Hoy'], [add(HOY, 1), 'Mañana'], [add(HOY, 7), 'En una semana'], ['x', 'Otro día']], RM.day, 'rmd')}</div><div id="rm-x"></div><div id="rm-r">${pickOne([['', 'Una vez'], ['Semanal', 'Cada semana'], ['Mensual', 'Cada mes']], RM.rep, 'rmr')}</div><div style="margin-top:12px">${btn('Guardar', 'rmgo', 'pri big fillw')}</div></div>`); }
let LY = null;
function layerSheet(qid, i) {
  const q = D.prof.find(x => x.id === qid), l = q.layers[i]; hap('toque'); LY = { qid, i, l };
  openSheet(`<div><div style="display:flex;align-items:center;gap:12px"><i class="lnum" id="ly-c" style="background:${hexOk(l.c)};color:${inkOn(hexOk(l.c))}">${esc(l.n)}</i><h1 class="grow cut">${esc(q.t)}</h1>${ib('bin', `dellay:${qid}|${i}`, 'Quitar capa')}</div><div style="margin:10px -6px 4px" id="ly-m">${pickOne(['Line', 'Fill', 'Fill+Line', 'Offset Fill', 'Image'], l.m, `lym:${qid}|${i}|`.slice(0, -1))}</div>${tape(['lv', 'Velocidad', '', 10, 12000, 10], l.v)}${tape(['lw', 'Potencia', '%', 0, 100, 1], l.w)}
    <div class="swc">${['#0000FF', '#00264D', '#FF0000', '#00C800', '#FF8800', '#9C27B0', '#00BCD4', '#FFD400'].map(c => `<button type="button" class="press" style="background:${c}" aria-label="Color ${c}" aria-pressed="${c === l.c}" data-a="lyc:${qid}|${i}|${c}"></button>`).join('')}</div><div class="setr"><span class="grow">Salida</span>${sw(`lyo|${qid}|${i}`, l.out, 'Salida')}</div><div class="setr"><span class="grow">Aire</span>${sw(`lya|${qid}|${i}`, l.air, 'Aire')}</div><div class="two" style="gap:10px"><label class="fld lab"><span>Nombre</span><input id="ly-tag" type="text" value="${esc(l.tag)}" autocomplete="off"></label><label class="fld lab"><span>Número</span><input id="ly-n" type="text" inputmode="numeric" value="${esc(l.n)}" autocomplete="off"></label></div></div>`); after = () => { renderRoom(false, 'par'); save(); };
  const S = $('#sheet'), b = (k, a, z, s, f) => bindTape($(`[data-tape="${k}"]`, S), { a, b: z, s, get: () => l[f], set: v => { l[f] = v; $('#tv-' + k).textContent = mil(v); later(); } }); b('lv', 10, 12000, 10, 'v'); b('lw', 0, 100, 1, 'w');
}
const wave = h => `<span class="wv">${h.p.map((v, n) => n % 2 ? `<i style="width:${Math.min(5, v / 14)}px"></i>` : `<i style="width:3px;border-radius:2px;background:currentColor;height:${clamp(5 + v * .7, 6, 28)}px"></i>`).join('')}</span>`;
function hapticsSheet() { openSheet(`<div><h1>Toca y siente</h1><div class="vibs">${Object.entries(HAP).map(([k, h]) => `<button type="button" class="press" data-hap="${k}" aria-label="${h.n}. ${h.w}">${wave(h)}<span>${h.n}</span></button>`).join('')}</div></div>`); }

// ---------------------------------------------------------------- despachar: una pregunta a la vez, tú decides
const LEAD = { on: false };
function todo() {
  const o = open().filter(x => x.day && x.day <= HOY), R = [];
  o.filter(x => x.st === 2).forEach(x => R.push({ k: 'out', id: x.id, p: x.p, t: x.t, s: cli(x.c).n + (due(x) ? `, debe ${peso(due(x))}` : ''), q: '¿Ya lo entregaste?', a: due(x) ? [['Sí, y me pagó', 'outpaid'], ['Sí, aún debe', 'out'], ['Mañana', 'tom']] : [['Sí', 'out'], ['Mañana', 'tom']] }));
  o.filter(x => x.st < 2).forEach(x => R.push({ k: 'mk', id: x.id, p: x.p, t: x.t, s: cli(x.c).n, q: '¿Sale hoy?', a: [['Ya está listo', 'ready'], ['Mañana', 'tom']] }));
  rems().filter(r => r.day <= HOY).forEach(r => R.push({ k: 'rem', id: r.id, t: r.t, s: '', q: '¿Ya quedó?', a: [['Sí', 'did'], ['Mañana', 'tom']] }));
  pubToday().forEach(p => R.push({ k: 'post', id: p.id, t: p.t, s: p.net, q: '¿Ya lo publicaste?', a: [['Sí', 'did'], ['Mañana', 'tom']] }));
  dueLeads().forEach(l => R.push({ k: 'lead', id: l.id, t: l.n, s: l.w ? cap(l.w) : LST[l.st], q: '¿Le escribes?', m: leadTxt(l), tel: l.tel, a: [['Abrir chat', 'chat'], ['Ya respondió', 'did']] }));
  D.orders.filter(x => owes(x) > 30).forEach(x => R.push({ k: 'owe', id: x.id, p: x.p, t: cli(x.c).n, s: `${peso(due(x))}, ${owes(x)} días`, q: '¿Ya te pagó?', m: TXT.cobro(x), tel: cli(x.c).tel, a: [['Sí', 'paid'], ['Recordárselo', 'chat']] }));
  D.care.filter(c => c.h / c.every >= .9).forEach(c => R.push({ k: 'care', id: c.id, p: c.p, t: c.t, s: `${P4[c.p].n}, ${mil(c.h)} de ${mil(c.every)} h`, q: '¿Ya lo hiciste?', a: [['Sí', 'did']] })); return R;
}
function lead() {
  const q = todo(); hideToast(); closeSheet(); if (!q.length) return; Object.assign(LEAD, { on: true, q, n: 0, before: photo(), did: 0, back: document.activeElement }); const L = $('#lead');
  L.innerHTML = `<button type="button" class="ib press" data-a="leadend" aria-label="Dejarlo aquí" style="position:absolute;right:12px;top:calc(var(--st) - 2px);z-index:2">${icon('x', 26, 2.1)}</button><div id="leadspot"></div><div class="laid">${q.map(x => `<i style="--c:${x.p ? P4[x.p].hex : '#8CA6B1'}"></i>`).join('')}</div><div id="leadbody" class="grow"></div>`;
  L.classList.add('on'); app.classList.add('nodock', 'lifted-toast'); asleep(); spoolGo(spotOf($('#leadspot')), { up: true }); hap('pide'); kick(7); L.tabIndex = -1; L.focus({ preventScroll: true }); leadStep();
}
function leadStep() {
  const x = LEAD.q[LEAD.n]; if (!x) return leadDone(); const b = $('#leadbody'), [y, ...r] = x.a;
  b.innerHTML = `<div style="margin:auto 0;padding:10px 0"><p class="show" id="leadq">${x.q}</p><p id="leadt">${esc(x.t)}</p>${x.s ? `<p class="mist num" style="text-align:center;margin-top:2px">${esc(x.s)}</p>` : ''}${x.m ? `<p class="bub" style="margin:18px auto 0;max-width:340px">${esc(x.m)}</p>` : ''}</div><div class="leadb">${btn(y[0], 'lead1:' + y[1], 'pri big fillw')}<div style="display:flex;gap:10px">${r.map(z => btn(z[0], 'lead1:' + z[1], 'ghost big grow')).join('')}${btn('Después', 'lead1:skip', 'ghost big grow')}</div></div>`;
  stagger([...b.firstElementChild.children, ...b.lastElementChild.children], 18);
}
async function leadNext(w) {
  if (LEAD.busy) return; LEAD.busy = true; const x = LEAD.q[LEAD.n], o = get(x.id), id = x.id, F = k => D[k].find(z => z.id === id); let h = 'listo';
  if (w === 'skip') h = 'tac'; else {
    LEAD.did++; if (w === 'tom') { h = 'tac'; (o || F(x.k === 'rem' ? 'rem' : 'posts')).day = add(HOY, 1); }
    else if (x.k === 'out') { if (w === 'outpaid') { o.paid.push([HOY, due(o)]); h = 'caja'; } setSt(o, 3); } else if (x.k === 'mk') { setSt(o, 2); h = 'capa'; }
    else if (x.k === 'rem') doneRem(F('rem')); else if (x.k === 'post') F('posts').st = 4;
    else if (x.k === 'lead') { if (w === 'chat') touched(F('leads')); else replied(F('leads')); } else if (x.k === 'owe') { if (w === 'paid') { o.paid.push([HOY, due(o)]); h = 'caja'; } } else if (x.k === 'care') F('care').since = now();
  }
  save(); hap(h); kick(w === 'skip' ? 2.5 : 8); const s = $$('.laid i')[LEAD.n]; if (s) s.classList.add(w === 'skip' ? 'sk' : 'on'); if (w === 'chat') N.whatsapp(x.tel || '', x.m); await wait(w === 'skip' ? 140 : 260); const a = anim($('#leadbody'), [{ opacity: 1, transform: 'none' }, { opacity: 0, transform: 'translateX(-30px)' }], 160); if (a) await a.finished; LEAD.n++; LEAD.busy = false; if (LEAD.on) leadStep();
}
function leadDone() { $('#leadbody').innerHTML = `<div style="margin:auto 0"><p class="show" style="font-size:38px;line-height:50px;text-align:center">${LEAD.did === LEAD.q.length ? 'Todo despachado' : LEAD.did ? `${LEAD.did} de ${LEAD.q.length}` : 'Quedan para después'}</p></div><div class="leadb">${btn('Listo', 'leadend', 'pri big fillw')}</div>`; hap('listo'); kick(14); stagger([...$('#leadbody').children], 18); }
function leadClose() {
  if (!LEAD.on) return; const n = LEAD.did, b = LEAD.before; LEAD.on = false; LEAD.busy = false; hideToast(); $('#lead').classList.remove('on'); app.classList.remove('nodock', 'lifted-toast'); awake(); spoolGo(pagerSpot); PZ.now = Math.min(PZ.now, PZ.goal); refresh(); if (LEAD.back && LEAD.back.isConnected) LEAD.back.focus({ preventScroll: true });
  if (n) toast(`${n} ${n === 1 ? 'movimiento' : 'movimientos'}`, () => { restore(b); save(); hap('sale'); refresh(); });
}
/** Hecho: los que se repiten se pasan solos a la siguiente vez. */
function doneRem(r) { if (!r.rep) { r.done = true; return; } do r.day = add(r.day, r.rep === 'Semanal' ? 7 : 30); while (r.day <= HOY); }

// ---------------------------------------------------------------- la entrada
let entering = 0;
const WR = { p: 0, a: 0, b: 0, t0: 0, ms: 1, ease: x => x, live: false };
const writeTo = (b, ms, ease) => { Object.assign(WR, { a: WR.p, b, ms, t0: performance.now(), ease, live: true }); };
function writeFrame(t) { if (!WR.live) return; const k = clamp((t - WR.t0) / WR.ms); WR.p = lerp(WR.a, WR.b, WR.ease(k)); writeWord(WR.p, 10 * Math.sin(t / 210) * (1 - k) * (WR.b ? 1 : 0)); if (k >= 1 && WR.b === 0) WR.live = false; }
/** Antes de la película: el carrete quieto, igual al ícono con que arranca Android. */
function quieta() {
  const S = $('#splash'), W = app.clientWidth, H = app.clientHeight; S.style.opacity = 1; S.style.visibility = 'visible'; asleep(); app.classList.add('spoolup');
  Object.assign(spool, { x: W / 2, y: H / 2, s: 96, spin: -Math.PI / 2 }); spoolGo(() => ({ x: W / 2, y: H / 2, s: 96 }), { up: true, bounce: false });
}
/** Un solo movimiento: el hilo del carrete escribe el nombre, el carrete lo recoge y baja a trabajar. La primera vez del día va completa; después, corta. */
async function enter(to = 'hoy') {
  const me = entering = Date.now(), first = prefs.visto !== HOY, S = $('#splash'), W = app.clientWidth, H = app.clientHeight, io = k => k < .5 ? 2 * k * k : 1 - Math.pow(-2 * k + 2, 2) / 2; prefs.visto = HOY; savePrefs(); enter.to = to; S.style.opacity = 1; S.style.visibility = 'visible'; asleep(); if (still()) { await wait(1); return finishIn(); }
  const t0 = performance.now(), T = () => (performance.now() - t0) / 1000; hap('abre'); app.classList.add('spoolup'); $('#words').style.visibility = 'visible'; measureWord(); kick(first ? 3.4 : 9);
  Object.assign(spool, { x: W / 2, y: H / 2, s: 96 }); // nace donde Android deja el ícono
  if (first) {
    spool.full = spool.sky = true; spoolGo(() => ({ x: W / 2 + 12 * Math.sin(T() * .8), y: H * .5 + Math.max(W * 1.3, 540) - 12 * T(), s: Math.max(W * 2.5, 1020) * (1 + .03 * T()) }), { up: true, bounce: false, w: 6.4 });
    await sleep(430); if (entering !== me) return; writeTo(1, 1250, io); await sleep(1330); if (entering !== me) return; spool.sky = false;
  } else { writeTo(1, 620, io); }
  spoolGo(() => ({ x: W / 2, y: H * .57 - 4 * Math.sin(T() * 1.7), s: (first ? 200 : 170) * (1 + .012 * Math.sin(T() * 2.1)) }), { up: true, bounce: false, w: first ? 7 : 9 }); $('#studio').animate([{ opacity: 0, transform: 'translateY(14px)' }, { opacity: 1, transform: 'none' }], { duration: 600, delay: first ? 260 : 120, easing: 'cubic-bezier(.2,.7,.2,1)', fill: 'both' }); $('#firma').animate([{ opacity: 0, transform: 'translateY(14px)' }, { opacity: 1, transform: 'none' }], { duration: 600, delay: first ? 420 : 180, easing: 'cubic-bezier(.2,.7,.2,1)', fill: 'both' });
  await sleep(first ? 1150 : 640); if (entering !== me) return; hap('capa'); kick(-24); writeTo(0, 520, k => k * k * (2.2 - 1.2 * k)); await sleep(330); if (entering === me) finishIn();
}
function skipIn() { if (entering && entering !== 1) finishIn(); }
function finishIn() {
  entering = 1; dark = false; skin(); const S = $('#splash'), to = enter.to || 'hoy', w = { cobrar: 'dinero', cotizar: 'cotizar' }[to] || 'hoy'; spool.sky = false; go(w, { instant: true }); follow(); awake(); spoolGo(pagerSpot, { w: 7.6, bounce: false }); const st = $('#studio'), so = +getComputedStyle(st).opacity, fi = $('#firma'), fo = +getComputedStyle(fi).opacity;
  const end = () => { S.style.visibility = 'hidden'; $('#words').style.visibility = 'hidden'; WR.live = false; WR.p = 0; writeWord(0); };
  if (still()) end(); else {
    if (WR.b !== 0) writeTo(0, 340, k => k); st.getAnimations().forEach(a => a.cancel()); if (so > .02) st.animate([{ opacity: so }, { opacity: 0, transform: 'translateY(14px)' }], { duration: 240, easing: 'ease', fill: 'forwards' }); fi.getAnimations().forEach(a => a.cancel()); if (fo > .02) fi.animate([{ opacity: fo }, { opacity: 0 }], { duration: 240, easing: 'ease', fill: 'forwards' });
    S.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 560, easing: 'cubic-bezier(.4,0,.3,1)', fill: 'forwards' }).onfinish = e => { end(); e.target.cancel(); [st, fi].forEach(q => q.getAnimations().forEach(a => a.cancel())); };
  }
  anim($('#dock'), [{ transform: 'translateY(100%)' }, { transform: 'none' }], 680, 'cubic-bezier(.2,.8,.2,1)', { delay: 60 });
  if (cur === 0) { pieceRun(true); stagger([...$('#hoy-s').firstElementChild.children], 22); } else stagger([...$('.in', page()).children]); if (to === 'despachar') setTimeout(lead, 620); N.tema(prefs.tema);
}
