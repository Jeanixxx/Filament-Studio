// Formularios cortos para crear y corregir cualquier cosa del taller. Uno solo para todo: se declara qué campos lleva
// cada cosa y aquí se dibuja, se lee y se guarda con «Deshacer». Lo poco usado queda detrás de «Más».
let FM = null;
const numIn = s => { const x = parseFloat(String(s).replace(/[^\d.-]/g, '')); return Number.isFinite(x) ? x : 0; };
const plain = x => x ? String(+(+x).toFixed(3)) : '';
/** Un campo: [clave, tipo, etiqueta, opciones]. Tipos: text, area, tel, num, peso, pick, day, sw. */
function campo([k, type, label, o = {}]) {
  const v = FM.v[k]; if (type === 'pick') return `${label ? `<p class="small mist" style="margin:14px 0 -2px">${label}</p>` : '<div style="height:6px"></div>'}<div id="fm-${k}">${pickOne(o.l.map(x => Array.isArray(x) ? [String(x[0]), esc(x[1])] : [String(x), esc(x)]), String(v ?? ''), 'fp:' + k)}</div>`;
  if (type === 'sw') return `<div class="setr"><span class="grow">${label}</span>${sw('fm|' + k, v, label)}</div>`;
  if (type === 'day') return `<div class="steprow">${icon('cal', 21)}<button type="button" class="ib press" data-a="fd:${k}|-1" aria-label="Un día antes">${icon('back', 26, 2.1)}</button><label class="val num press dayin"><span id="fm-${k}">${cap(rel(v))}</span><input type="date" data-day-of="${k}" value="${v || ''}" aria-label="${label}"></label><button type="button" class="ib press" data-a="fd:${k}|1" aria-label="Un día después">${icon('chev', 26, 2.1)}</button></div>`;
  const num = type === 'num' || type === 'peso', val = num ? plain(v) : v || '';
  return `<label class="fld lab"><span>${label}${type === 'peso' ? ' $' : ''}</span>${type === 'area' ? `<textarea id="fm-${k}" rows="${o.rows || 3}">${esc(val)}</textarea>` : `<input id="fm-${k}" type="${type === 'tel' ? 'tel' : 'text'}" ${num ? 'inputmode="decimal"' : ''} value="${esc(val)}" autocomplete="off" enterkeyhint="done">`}</label>`;
}
/** Campos cortos que caben juntos van en el mismo renglón: [['a', …], ['b', …]] */
const fila = f => Array.isArray(f[0]) ? `<div class="two" style="gap:10px">${f.map(campo).join('')}</div>` : campo(f);
function form({ title, f, more, v, ok = 'Guardar', save: fn, id, extra = '' }) {
  hap('toque'); FM = { v: { ...v }, fields: [...f, ...(more || [])].flatMap(x => Array.isArray(x[0]) ? x : [x]), fn }; const open = PE.fold.fm; PE.fold.fm = false;
  openSheet(`<div><h1>${title}</h1>${f.map(fila).join('')}${more ? foldbox('fm', 'Más', '', more.map(fila).join('') + '<div style="height:6px"></div>') : ''}<div style="display:flex;gap:8px;margin-top:16px">${btn(ok, 'fmok', 'pri big grow')}${extra}${id ? `<button type="button" class="b ghost sq press" data-a="del:${id}" aria-label="Borrar">${icon('bin', 23)}</button>` : ''}</div></div>`);
}
/** Lee lo escrito. */
function leerForma() { FM.fields.forEach(([k, type]) => { const e = $('#fm-' + k); if (!e || !['text', 'area', 'tel', 'num', 'peso'].includes(type)) return; const s = e.value.trim(); FM.v[k] = type === 'num' || type === 'peso' ? Math.max(0, numIn(s)) : s; }); return FM.v; }
function fmok() {
  const v = leerForma(), bad = FM.fields.find(([k, , , o]) => o && o.req && !v[k]); if (bad) { const e = $('#fm-' + bad[0]); hap('borra'); anim(e.closest('.fld') || e, [{ transform: 'translateX(-7px)' }, { transform: 'translateX(6px)' }, { transform: 'translateX(-3px)' }, { transform: 'none' }], 260); if (e.focus) e.focus(); return; }
  const fn = FM.fn; closeSheet(); fn(v);
}
function setDayField(k, d, n = 0) { FM.v[k] = d; const s = $('#fm-' + k); s.textContent = cap(rel(d)); $(`[data-day-of="${k}"]`).value = d; anim(s, [{ opacity: 0, transform: `translateX(${n * 22}px)` }, { opacity: 1, transform: 'none' }], 220); }

// ---------------------------------------------------------------- qué lleva cada cosa
const REQ = { req: 1 }, MACH = ['p', 'pick', '', { l: PK.map(k => [k, P4[k].n]) }], supList = x => { const l = D.sup.map(s => [s.n, s.n]); if (x && !supOf(x)) l.unshift([x, x]); return [['', 'Sin proveedor'], ...l]; };
/** Mueve el material de un pedido: al entregarlo se descuenta, al reabrirlo regresa. */
const material = (o, sign) => { const m = o.mat && D.stock.find(x => x.id === o.mat); if (m && o.use) m.q = +(m.q + sign * o.use).toFixed(3); };
const FS = {
  o: { n: 'Pedido', bin: 'orders', f: () => [['t', 'text', 'Qué es'], ['cn', 'text', 'Cliente', REQ], [['n', 'num', 'Piezas'], ['total', 'peso', 'Total']]],
    more: o => [[['cost', 'peso', 'Te cuesta'], ['hrs', 'num', 'Horas de máquina']], ['mat', 'pick', 'Material', { l: [['', 'Ninguno'], ...D.stock.filter(m => m.p === o.p).map(m => [m.id, m.t])] }], ['use', 'num', `Cuánto usa, ${P4[o.p].u}`], ['org', 'pick', 'Cómo llegó', { l: ORGS }], ['steps', 'area', 'Pasos, uno por renglón', { rows: 5 }]],
    get: o => ({ ...o, t: o.t === genT(o.p) ? '' : o.t, cn: o.c === 'c0' ? '' : cli(o.c).n, steps: stepsOf(o).join('\n') }),
    set(o, v) {
      if (o.st === 3) material(o, 1); Object.assign(o, { t: v.t || genT(o.p), c: clientOf(v.cn), n: Math.max(1, Math.round(v.n)), total: v.total, cost: v.cost, hrs: v.hrs, mat: v.mat || null, use: v.use, org: v.org }); if (o.st === 3) material(o, -1);
      const l = v.steps.split('\n').map(s => s.trim()).filter(Boolean), was = stepsOf(o); if (l.length && l.join('\n') !== was.join('\n')) { const all = o.step >= was.length, old = (o.tk.length ? o.tk : was.map((t, i) => [0, t, i < o.step])).slice(); o.tk = l.map(t => { const i = old.findIndex(x => x[1] === t); return i < 0 ? [0, t, false] : old.splice(i, 1)[0]; }); const ids = o.tk.map(t => t[0]).filter(Boolean).sort((a, b) => a - b); o.tk = o.tk.map((t, i) => [ids[i] || 0, t[1], t[2]]); /* la base las ordena por id */ o.step = o.sd = all && o.st >= 2 ? l.length : o.tk.filter(t => t[2]).length; }
    } },
  c: { n: 'Cliente', bin: 'clients', f: () => [['n', 'text', 'Nombre', REQ], ['tel', 'tel', 'WhatsApp']],
    set(c, v) { const z = D.clients.find(x => x !== c && same(x.n, v.n)); c.tel = v.tel; if (z) { D.orders.forEach(o => { if (o.c === c.id) o.c = z.id; }); z.tel = z.tel || c.tel; D.clients = D.clients.filter(x => x !== c); } else if (c.n !== v.n) { c.n = v.n; c.ren = true; } } },
  g: { n: 'Gasto', bin: 'spend', table: 'gastos', f: () => [['t', 'text', 'Qué fue', REQ], ['a', 'peso', 'Cuánto', REQ], ['k', 'pick', '', { l: SPENDK }], ['day', 'day', 'Día']], nu: () => ({ k: 'Material', day: HOY }) },
  f: { n: 'Gasto fijo', bin: 'fixed', table: 'gastosFijos', f: () => [['t', 'text', 'Qué es', REQ], ['a', 'peso', 'Cuánto al mes', REQ], ['k', 'pick', '', { l: SPENDK }]], nu: () => ({ k: 'Renta' }) },
  r: { n: 'Recordatorio', bin: 'rem', table: 'recordatorios', f: () => [['t', 'text', 'Qué', REQ], ['day', 'day', 'Día'], ['rep', 'pick', '', { l: [['', 'Una vez'], ['Semanal', 'Cada semana'], ['Mensual', 'Cada mes']] }]], nu: () => ({ day: HOY, rep: '', done: false }) },
  m: { n: 'Material', bin: 'stock', table: 'materiales', f: x => [['t', 'text', 'Nombre', REQ], MACH, [['q', 'num', 'Hay'], ['min', 'num', 'Avisar en']], ['sup', 'pick', 'Proveedor', { l: supList(x && x.sup) }]], more: () => [['u', 'text', 'Unidad']], nu: () => ({ p: QU.p, q: 0, min: 0, sup: '', u: '', top: 0 }), fix: x => { if (!x.u) x.u = P4[x.p].u; if (x.top < x.q) x.top = x.q; } },
  s: { n: 'Proveedor', bin: 'sup', table: 'proveedores', f: () => [['n', 'text', 'Nombre', REQ], ['tel', 'tel', 'WhatsApp'], ['note', 'area', 'Dónde y a cuánto']], set(x, v) { const was = x.n; Object.assign(x, v); if (was && was !== v.n) D.stock.forEach(m => { if (same(m.sup, was)) m.sup = v.n; }); } },
  k: { n: 'Mantenimiento', bin: 'care', table: 'mantenimientos', f: () => [['t', 'text', 'Qué hay que hacer', REQ], MACH, ['every', 'num', 'Cada cuántas horas de uso', REQ]], nu: () => ({ p: 'R', since: now(), h: 0 }) },
  q: { n: 'Perfil', bin: 'prof', table: 'perfiles', f: x => [['t', 'text', 'Material', REQ], ...(x ? [] : [MACH]), ['note', 'area', 'Notas', { rows: 2 }], ...(x && x.p !== 'L' ? [] : [['u', 'pick', 'Velocidad del láser', { l: ['mm/min', 'mm/s'] }]])], nu: () => ({ p: 'L', u: 'mm/min', layers: [], set: [] }) },
  e: { n: 'Falla', bin: 'fails', table: 'fallas', f: () => [['t', 'text', 'Qué pasó', REQ], ['a', 'peso', 'Cuánto costó', REQ], ['k', 'pick', '', { l: ['Merma', 'Reposición'] }], MACH, ['day', 'day', 'Día']], nu: () => ({ k: 'Merma', p: 'L', day: HOY }) },
  w: { n: 'Feria', bin: 'fairs', table: 'ferias', f: () => [['t', 'text', 'Nombre', REQ], ['day', 'day', 'Día'], [['in', 'peso', 'Vendiste'], ['out', 'peso', 'Gastaste']], ['took', 'area', 'Qué llevaste', { rows: 2 }]], nu: () => ({ day: HOY, in: 0, out: 0 }) },
  i: { n: 'Idea', bin: 'ideas', table: 'ideas', f: () => [['t', 'text', 'Idea', REQ], ['note', 'area', 'Nota'], ['st', 'pick', '', { l: IST.map((t, i) => [i, t]) }]], nu: () => ({ st: 0 }), fix: x => { x.st = +x.st; }, extra: x => btn('Cotizar', 'quoteidea:' + x.id, 'soft big') },
  d: { n: 'Archivo', bin: 'files', table: 'disenos', f: () => [['t', 'text', 'Nombre', REQ], ['src', 'text', 'De dónde es'], ['lic', 'pick', 'Licencia', { l: LICS }]], nu: () => ({ lic: 'Sin revisar' }) },
  z: { n: 'Publicación', bin: 'posts', table: 'publicaciones', f: () => [['t', 'text', 'De qué', REQ], ['net', 'pick', '', { l: NETS }], ['day', 'day', 'Día'], ['st', 'pick', '', { l: PST.map((t, i) => [i, t]) }]], more: () => [['text', 'area', 'Texto'], ['mat', 'text', 'Dónde están las fotos']], nu: () => ({ net: 'Instagram', st: 0, day: HOY }), fix: x => { x.st = +x.st; }, extra: x => x.text ? `<button type="button" class="b ghost sq press" data-a="copyof:${x.id}" aria-label="Copiar texto">${icon('copy', 23)}</button>` : '' },
  h: { n: 'Texto', bin: 'copy', table: 'textos', f: () => [['k', 'text', 'Título', REQ], ['t', 'area', 'Contenido', { req: 1, rows: 4 }], ['kind', 'pick', '', { l: ['Texto', 'Hashtags'] }]], nu: () => ({ kind: 'Texto' }) },
  t: { n: 'Temporada', bin: 'season', table: 'promociones', f: () => [['n', 'text', 'Nombre', REQ], ['day', 'day', 'Día'], ['note', 'area', 'Plan']], more: () => [['lead', 'num', 'Avisar cuántos días antes']], nu: () => ({ day: HOY, lead: 30 }), get: x => ({ ...x, day: (seasons().find(s => s.id === x.id) || x).day }), set(x, v) { Object.assign(x, { n: v.n, mm: +v.day.slice(5, 7), dd: +v.day.slice(8), note: v.note, lead: Math.round(v.lead) || 30 }); } },
  p: { n: 'Prospecto', bin: 'leads', table: 'prospectos', f: () => [['n', 'text', 'Nombre', REQ], ['tel', 'tel', 'WhatsApp'], ['w', 'text', 'Qué quiere'], ['hot', 'pick', '', { l: HOT.map((t, i) => [i, t]) }], ['ok', 'sw', 'Dijo que sí le escriba']], more: () => [['st', 'pick', 'Etapa', { l: LST.map((t, i) => [i, t]) }], ['det', 'text', 'Detalle'], ['bud', 'peso', 'Presupuesto'], ['note', 'area', 'Notas']],
    nu: () => ({ st: 1, hot: 1, touch: 0, sin: 0, no: false }), set(x, v, isNew) { const st = +v.st; if (v.ok && !x.ok) x.okAt = now(); if (!v.ok) x.okAt = null; const was = x.st; Object.assign(x, { n: v.n, tel: v.tel, w: v.w, hot: +v.hot, ok: v.ok, det: v.det, bud: v.bud, note: v.note }); if (isNew || st !== was) { const h = x.hot; stageLead(x, st); if (st < 4) x.hot = h; } } },
};
/** El cliente con ese nombre; si no existe, se crea. */
function clientOf(name) { const s = name.trim(); if (!s) return 'c0'; let c = D.clients.find(x => same(x.n, s)); if (!c) { c = { id: cid(s), n: s, tel: '' }; while (D.clients.some(x => x.id === c.id)) c.id += 'x'; D.clients.push(c); } return c.id; }
/** Corregir algo que ya existe. */
function edit(id) {
  const S = FS[id[0]], x = D[S.bin].find(z => z.id === id); if (!x) return;
  form({ title: S.n, f: S.f(x), more: S.more && S.more(x), v: S.get ? S.get(x) : x, id, extra: S.extra ? S.extra(x) : '', save: v => act('Guardado', () => { const z = D[S.bin].find(q => q.id === id); if (S.set) S.set(z, v); else Object.assign(z, v); if (S.fix) S.fix(z); }, { key: id }) });
}
/** Crear algo nuevo. */
function crear(pre, init = {}) {
  const S = FS[pre], v = { ...S.nu ? S.nu() : {}, ...init };
  form({ title: S.n, f: S.f(), more: S.more && S.more(v), v, save: w => { const id = nid(pre, S.table), name = w.t || w.n || w.k; act(`${S.n}: ${name}`, () => { const z = { id, ...v }; if (S.set) S.set(z, w, true); else Object.assign(z, w); if (S.fix) S.fix(z); D[S.bin].push(z); }, { key: id }); } });
}

// ---------------------------------------------------------------- ajustes de un perfil
const SUGS = { L: [['Pasadas', ''], ['Foco', 'mm'], ['Intervalo de líneas', 'mm']], R: [['Exposición base', 's'], ['Exposición por capa', 's'], ['Altura de capa', 'mm'], ['Capas base', ''], ['Curado', 'min']], F: [['Temp. boquilla', '°C'], ['Temp. cama', '°C'], ['Velocidad', 'mm/s'], ['Retracción', 'mm'], ['Ventilador', '%']], P: [['Fuerza', 'g'], ['Velocidad', 'cm/s'], ['Offset de cuchilla', ''], ['Pasadas', ''], ['Tipo de vinil', '']] };
function setForm(qid, i) {
  const q = D.prof.find(x => x.id === qid), s = i === undefined ? null : q.set[i], left = SUGS[q.p].filter(([n]) => !q.set.some(z => same(z.n, n)));
  form({ title: esc(q.t), v: s ? { n: s.n, u: s.u, v: String(s.v) } : { n: '', u: '', v: '' }, f: [...(!s && left.length ? [['sug', 'pick', '', { l: left.map(([n, u], k) => [k, n]) }]] : []), ['n', 'text', 'Ajuste', REQ], [['v', 'text', 'Valor', REQ], ['u', 'text', 'Unidad']]],
    extra: s ? `<button type="button" class="b ghost sq press" data-a="delset:${qid}|${i}" aria-label="Quitar">${icon('bin', 23)}</button>` : '',
    save: v => act('Guardado', () => { const z = D.prof.find(x => x.id === qid), num = isNum(v.v), r = { n: v.n, u: v.u, v: num ? +v.v : v.v, num, s: num ? stepFor(v.v, v.u) : 0 }; if (s) z.set[i] = { ...r, id: z.set[i].id }; else z.set.push(r); }, { key: qid }) }); FM.sug = left;
}
