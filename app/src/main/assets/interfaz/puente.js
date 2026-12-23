// El puente con el teléfono: lee la base del taller, la convierte en lo que dibuja la interfaz (D) y guarda de vuelta
// solo los renglones que cambiaron. La interfaz nunca inventa datos: si no hay pedidos, no hay pedidos.
// Del otro lado está Puente.kt; los nombres de las tablas y de sus campos son los mismos del respaldo (Respaldo.kt).
const N = window.Nativo;
const D = {};
/** Lo que la base tiene ahora mismo: tabla -> id -> renglón en texto, para comparar y mandar solo lo distinto. */
let LAST = new Map(), INFO = {};

const lower = s => String(s || '').trim().toLowerCase();
/** El cliente se reconoce por su nombre, como siempre en el Taller: mismo nombre, mismo cliente. */
const cid = name => { const s = lower(name); if (!s) return 'c0'; let a = 2166136261, b = 5381; for (let i = 0; i < s.length; i++) { const c = s.charCodeAt(i); a = Math.imul(a ^ c, 16777619); b = Math.imul(b, 33) ^ c; } return 'c' + (a >>> 0).toString(36) + (b >>> 0).toString(36); };
const kOf = s => PK.find(k => P4[k].n === s) || 'L', at = (l, v, d = 0) => { const i = l.indexOf(v); return i < 0 ? d : i; };
const cents = x => Math.round(x * 100), now = () => Date.now();
/** Un id nuevo que la base aparta de verdad: así Aurora puede anotar al mismo tiempo sin pisarse. */
const nid = (pre, table) => pre + N.siguiente(table);
/** Conserva la hora original si el día no cambió. */
const msOf = (day, old, h = 0) => old && localDay(old) === day ? old : day === HOY && h ? now() : dayMs(day, h);
const genT = p => 'Pieza de ' + P4[p].n.toLowerCase();
/** «Exposición base (s)» -> nombre y unidad. */
const splitU = s => { const m = /^(.*?)\s*\(([^()]+)\)\s*$/.exec(s); return m ? [m[1], m[2]] : [s, '']; };
const isNum = s => /^-?\d+(\.\d+)?$/.test(String(s).trim());
const stepFor = (v, u) => { const s = String(v), d = s.includes('.') ? s.split('.')[1].length : 0; return d >= 2 ? .01 : d === 1 ? .1 : u === '°C' || u === '%' || +v >= 100 ? 5 : 1; };
/** Las etapas del pedido: las suyas, o las de su máquina si nunca se le crearon. */
const stepsOf = o => o.tk && o.tk.length ? o.tk.map(t => t[1]) : P4[o.p].steps;

// ---------------------------------------------------------------- de la base a la pantalla
function mapear(s) {
  const T = s.datos, X = s.extra || {}, L = k => T[k] || [], rest = {}, keep = (k, r) => { (rest[k] = rest[k] || []).push(r); };
  X.cola = X.cola || {}; X.tope = X.tope || {}; X.salio = X.salio || {};
  const pagos = {}, tareas = {}, ids = new Set(L('pedidos').map(r => r.id)), perf = new Set(L('perfiles').map(r => r.id));
  L('pagos').forEach(r => ids.has(r.pedidoId) ? (pagos[r.pedidoId] = pagos[r.pedidoId] || []).push(r) : keep('pagos', r));
  L('tareas').forEach(r => ids.has(r.pedidoId) ? (tareas[r.pedidoId] = tareas[r.pedidoId] || []).push(r) : keep('tareas', r));
  const d = { rest };
  d.clients = []; const seen = new Set();
  L('clientes').forEach(r => { const id = cid(r.nombre); if (seen.has(id) || id === 'c0') { keep('clientes', r); return; } seen.add(id); d.clients.push({ id, n: r.nombre, tel: r.telefono, $: r }); });
  L('pedidos').forEach(r => { const id = cid(r.cliente); if (!seen.has(id) && id !== 'c0') { seen.add(id); d.clients.push({ id, n: r.cliente.trim(), tel: '' }); } });
  d.orders = L('pedidos').map(r => {
    const p = kOf(r.proceso), st = at(STB, r.estado), tk = (tareas[r.id] || []).map(t => [t.id, t.texto, t.hecha]), len = tk.length || P4[p].steps.length, step = st >= 2 ? len : tk.filter(t => t[2]).length;
    return { id: 'o' + r.id, c: cid(r.cliente), t: r.descripcion.trim() || genT(p), p, n: r.piezas, total: r.precio / 100, cost: r.costo / 100, made: localDay(r.creado), day: r.entrega == null ? null : localDay(r.entrega), st, step, sd: step, tk,
      paid: (pagos[r.id] || []).map(g => [localDay(g.fecha), g.monto / 100, g.id, g.fecha]), org: r.origen || '', hrs: r.horasMaquina || 0, mat: r.materialId == null ? null : 'm' + r.materialId, use: r.consumo || 0, out: X.salio[r.id] || null, $: r };
  });
  d.queue = {}; PK.forEach(k => { d.queue[k] = (X.cola[k] || []).slice(); });
  d.spend = L('gastos').map(r => ({ id: 'g' + r.id, t: r.concepto, a: r.monto / 100, k: r.categoria, day: localDay(r.fecha), $: r }));
  d.fixed = L('gastosFijos').map(r => ({ id: 'f' + r.id, t: r.concepto, a: r.monto / 100, k: r.categoria, $: r }));
  d.rem = L('recordatorios').map(r => ({ id: 'r' + r.id, t: r.titulo, day: localDay(r.fecha), rep: r.repite, done: r.hecho, $: r }));
  d.stock = L('materiales').map(r => ({ id: 'm' + r.id, t: r.nombre, p: kOf(r.proceso), u: r.unidad, q: r.stock, min: r.minimo, sup: r.proveedor, top: X.tope[r.id] || 0, $: r }));
  d.sup = L('proveedores').map(r => ({ id: 's' + r.id, n: r.nombre, tel: r.telefono, note: r.notas, $: r }));
  d.care = L('mantenimientos').map(r => ({ id: 'k' + r.id, p: kOf(r.proceso), t: r.tarea, every: r.cadaHoras, since: r.desde, h: 0, $: r }));
  d.fails = L('fallas').map(r => ({ id: 'e' + r.id, t: r.descripcion || r.tipo, k: r.tipo, p: kOf(r.proceso), a: r.costo / 100, day: localDay(r.fecha), $: r }));
  d.fairs = L('ferias').map(r => ({ id: 'w' + r.id, t: r.nombre, day: localDay(r.fecha), took: r.llevado, out: r.gasto / 100, in: r.ventas / 100, $: r }));
  d.ideas = L('ideas').map(r => ({ id: 'i' + r.id, t: r.titulo, note: r.nota, st: at(IST, r.estado), $: r }));
  d.files = L('disenos').map(r => ({ id: 'd' + r.id, t: r.nombre, src: r.fuente, lic: r.licencia, $: r }));
  d.posts = L('publicaciones').map(r => ({ id: 'z' + r.id, t: r.titulo, text: r.texto, net: r.plataforma, st: at(PSTB, r.estado), day: localDay(r.fecha), mat: r.material, $: r }));
  d.copy = L('textos').map(r => ({ id: 'h' + r.id, k: r.titulo, t: r.contenido, kind: r.tipo, $: r }));
  d.season = L('promociones').map(r => ({ id: 't' + r.id, n: r.nombre, mm: r.mes, dd: r.dia, note: r.notas, lead: r.anticipoDias, $: r }));
  d.leads = L('prospectos').map(r => ({ id: 'p' + r.id, n: r.nombre, tel: r.whatsapp, w: r.producto, det: r.detalle, bud: r.presupuesto / 100, st: at(LSTB, r.etapa), hot: at(HOT, r.calor, 1), last: r.ultimoContacto, px: r.proximo, next: r.proximo == null ? null : localDay(r.proximo),
    touch: r.toques, sin: r.sinRespuesta, note: r.notas, ok: r.permiso, okAt: r.permisoFecha, no: r.noContactar, why: r.motivoPerdida, cyc: r.cicloInicio, $: r }));
  L('capas').forEach(r => perf.has(r.perfilId) || keep('capas', r)); L('ajustes').forEach(r => perf.has(r.perfilId) || keep('ajustes', r));
  d.prof = L('perfiles').map(r => ({ id: 'q' + r.id, p: kOf(r.proceso), t: r.nombre, note: r.notas, u: r.unidad, $: r,
    layers: L('capas').filter(c => c.perfilId === r.id).map(c => ({ id: c.id, tag: c.etiqueta, n: c.capa, c: c.color, m: c.modo, v: c.velocidad, w: c.potencia, out: c.salida, air: c.aire, $: c })),
    set: L('ajustes').filter(a => a.perfilId === r.id).map(a => { const [n, u] = splitU(a.nombre), num = isNum(a.valor); return { id: a.id, n, u, v: num ? +a.valor : a.valor, num, s: num ? stepFor(a.valor, u) : 0, $: a }; }) }));
  d.rate = { ...RATE0 }; L('tarifas').forEach(r => { const k = r.key === 'meta_mes' ? 'meta' : r.key; if (k in RATE0) d.rate[k] = r.value; else keep('tarifas', r); });
  d.aurora = (s.aurora || []).filter(a => localDay(a.cuando) === HOY).map(a => ({ id: 'x' + a.n, t: a.texto }));
  return d;
}

// ---------------------------------------------------------------- de la pantalla a la base
const same = (a, b) => lower(a) === lower(b);
function renglones(d) {
  const R = {}, put = (k, r) => { (R[k] = R[k] || []).push(r); return r; }, num = id => +id.slice(1), C = new Map(d.clients.map(c => [c.id, c]));
  Object.entries(d.rest).forEach(([k, l]) => l.forEach(r => put(k, r)));
  d.clients.forEach(c => { if (!c.$ && !c.tel) return; c.$ = put('clientes', { ...(c.$ || { id: N.siguiente('clientes') }), nombre: c.n, telefono: c.tel || '' }); });
  d.orders.forEach(o => {
    const r = o.$ || {}, id = num(o.id), c = C.get(o.c), n = c ? c.n : '';
    o.$ = put('pedidos', { id, cliente: r.cliente !== undefined && same(r.cliente, n) && !(c && c.ren) ? r.cliente : n, descripcion: r.descripcion !== undefined && (r.descripcion.trim() || genT(kOf(r.proceso))) === o.t ? r.descripcion : o.t === genT(o.p) ? '' : o.t,
      proceso: r.proceso && kOf(r.proceso) === o.p ? r.proceso : P4[o.p].n, piezas: o.n, costo: cents(o.cost), precio: cents(o.total), estado: r.estado && at(STB, r.estado) === o.st ? r.estado : STB[o.st], creado: msOf(o.made, r.creado, 12),
      entrega: o.day ? msOf(o.day, r.entrega) : null, origen: o.org || null, materialId: o.mat ? num(o.mat) : null, consumo: o.use || (r.consumo === 0 ? 0 : null), horasMaquina: o.hrs || (r.horasMaquina === 0 ? 0 : null) });
    o.paid.forEach(g => { if (!g[2]) { g[2] = N.siguiente('pagos'); g[3] = g[0] === HOY ? now() : dayMs(g[0], 12); } put('pagos', { id: g[2], pedidoId: id, monto: cents(g[1]), fecha: g[3] }); });
    if (!o.tk.length && o.step !== o.sd) o.tk = P4[o.p].steps.map(t => [0, t, false]);
    if (o.step !== o.sd) { o.tk.forEach((t, i) => { t[2] = i < o.step; }); o.sd = o.step; }
    o.tk.forEach(t => { if (!t[0]) t[0] = N.siguiente('tareas'); put('tareas', { id: t[0], pedidoId: id, texto: t[1], hecha: !!t[2] }); });
  });
  d.spend.forEach(x => { const r = x.$ || {}; x.$ = put('gastos', { id: num(x.id), concepto: x.t, categoria: x.k, monto: cents(x.a), fecha: msOf(x.day, r.fecha, 12) }); });
  d.fixed.forEach(x => { x.$ = put('gastosFijos', { id: num(x.id), concepto: x.t, categoria: x.k, monto: cents(x.a) }); });
  d.rem.forEach(x => { const r = x.$ || {}; x.$ = put('recordatorios', { id: num(x.id), titulo: x.t, fecha: msOf(x.day, r.fecha), repite: x.rep || '', hecho: !!x.done }); });
  d.stock.forEach(x => { const r = x.$ || {}; x.$ = put('materiales', { id: num(x.id), nombre: x.t, proceso: r.proceso && kOf(r.proceso) === x.p ? r.proceso : P4[x.p].n, unidad: x.u, stock: x.q, minimo: x.min, proveedor: x.sup || '' }); });
  d.sup.forEach(x => { x.$ = put('proveedores', { id: num(x.id), nombre: x.n, telefono: x.tel || '', notas: x.note || '' }); });
  d.care.forEach(x => { const r = x.$ || {}; x.$ = put('mantenimientos', { id: num(x.id), proceso: r.proceso && kOf(r.proceso) === x.p ? r.proceso : P4[x.p].n, tarea: x.t, cadaHoras: x.every, desde: x.since }); });
  d.fails.forEach(x => { const r = x.$ || {}; x.$ = put('fallas', { id: num(x.id), fecha: msOf(x.day, r.fecha, 12), tipo: x.k, proceso: r.proceso && kOf(r.proceso) === x.p ? r.proceso : P4[x.p].n, descripcion: r.descripcion !== undefined && (r.descripcion || r.tipo) === x.t ? r.descripcion : x.t, costo: cents(x.a) }); });
  d.fairs.forEach(x => { const r = x.$ || {}; x.$ = put('ferias', { id: num(x.id), nombre: x.t, fecha: msOf(x.day, r.fecha, 12), llevado: x.took || '', gasto: cents(x.out), ventas: cents(x.in) }); });
  d.ideas.forEach(x => { const r = x.$ || {}; x.$ = put('ideas', { id: num(x.id), titulo: x.t, nota: x.note || '', estado: r.estado && at(IST, r.estado) === x.st ? r.estado : IST[x.st], fecha: r.fecha || now() }); });
  d.files.forEach(x => { x.$ = put('disenos', { id: num(x.id), nombre: x.t, fuente: x.src || '', licencia: x.lic }); });
  d.posts.forEach(x => { const r = x.$ || {}; x.$ = put('publicaciones', { id: num(x.id), titulo: x.t, texto: x.text || '', plataforma: x.net, estado: r.estado && at(PSTB, r.estado) === x.st ? r.estado : PSTB[x.st], fecha: msOf(x.day, r.fecha), material: x.mat || '' }); });
  d.copy.forEach(x => { x.$ = put('textos', { id: num(x.id), titulo: x.k, contenido: x.t, tipo: x.kind }); });
  d.season.forEach(x => { x.$ = put('promociones', { id: num(x.id), nombre: x.n, mes: x.mm, dia: x.dd, notas: x.note || '', anticipoDias: x.lead }); });
  d.leads.forEach(x => { const r = x.$ || {}; x.$ = put('prospectos', { id: num(x.id), nombre: x.n, whatsapp: x.tel || '', producto: x.w || '', detalle: x.det || '', presupuesto: cents(x.bud || 0), etapa: r.etapa && at(LSTB, r.etapa) === x.st ? r.etapa : LSTB[x.st], calor: r.calor && at(HOT, r.calor, 1) === x.hot ? r.calor : HOT[x.hot],
    ultimoContacto: x.last || null, proximo: x.px == null ? null : x.px, toques: x.touch, sinRespuesta: x.sin, notas: x.note || '', permiso: !!x.ok, permisoFecha: x.okAt || null, noContactar: !!x.no, motivoPerdida: x.why || '', cicloInicio: x.cyc, creado: r.creado || now() }); });
  d.prof.forEach(q => {
    const r = q.$ || {}, id = num(q.id); q.$ = put('perfiles', { id, proceso: r.proceso && kOf(r.proceso) === q.p ? r.proceso : P4[q.p].n, nombre: q.t, notas: q.note || '', unidad: q.u || 'mm/min' });
    q.layers.forEach(l => { if (!l.id) l.id = N.siguiente('capas'); put('capas', { id: l.id, perfilId: id, etiqueta: l.tag, capa: l.n, color: l.c, modo: l.m, velocidad: l.v, potencia: l.w, salida: !!l.out, aire: !!l.air }); });
    q.set.forEach(a => { if (!a.id) a.id = N.siguiente('ajustes'); const s = a.$ || {}; put('ajustes', { id: a.id, perfilId: id, nombre: s.nombre || (a.u ? `${a.n} (${a.u})` : a.n), valor: s.valor !== undefined && (a.num ? +s.valor === a.v : s.valor === a.v) ? s.valor : String(a.v) }); });
  });
  const T0 = LAST.get('tarifas') || new Map(); Object.keys(RATE0).forEach(k => { const key = k === 'meta' ? 'meta_mes' : k; if (T0.has(key) || d.rate[k] !== RATE0[k]) put('tarifas', { key, value: d.rate[k] }); });
  const X = { cola: {}, tope: {}, salio: {} }; PK.forEach(k => { if (d.queue[k].length) X.cola[k] = d.queue[k]; }); d.stock.forEach(x => { if (x.top) X.tope[num(x.id)] = x.top; }); d.orders.forEach(o => { if (o.out) X.salio[num(o.id)] = o.out; }); R.extra = [{ id: 0, ...X }];
  return R;
}
const TABLAS = ['pedidos', 'pagos', 'tareas', 'clientes', 'gastos', 'gastosFijos', 'recordatorios', 'materiales', 'proveedores', 'mantenimientos', 'fallas', 'ferias', 'ideas', 'disenos', 'publicaciones', 'textos', 'promociones', 'prospectos', 'perfiles', 'capas', 'ajustes', 'tarifas', 'extra'];
const idx = l => new Map((l || []).map(r => [r.key || r.id, JSON.stringify(r)]));
/** Lo mismo en el orden de campos que sea. */
const canon = r => JSON.stringify(Object.keys(r).sort().map(k => [k, r[k]]));

let saveT = 0;
/** Guarda ya: compara con la base y manda solo lo distinto, todo o nada. */
function save() {
  clearTimeout(saveT); saveT = 0; const R = renglones(D), ops = [], next = new Map();
  TABLAS.forEach(k => { const a = LAST.get(k) || new Map(), b = idx(R[k]); next.set(k, b); b.forEach((s, id) => { if (a.get(id) !== s && !(a.has(id) && canon(JSON.parse(a.get(id))) === canon(JSON.parse(s)))) ops.push({ t: k, g: JSON.parse(s) }); }); a.forEach((_, id) => { if (!b.has(id)) ops.push({ t: k, b: id }); }); });
  if (!ops.length) return true; const err = N.aplicar(JSON.stringify(ops)); if (err) { leer(true); toast('No se guardó: ' + err); hap('borra'); return false; } LAST = next; return true;
}
/** Guarda en un momento: para cintas y botones que se tocan muchas veces seguidas. */
function later() { clearTimeout(saveT); saveT = setTimeout(save, 300); }
/** Lee la base. Si algo cambió por fuera (Aurora anotó, se restauró un respaldo), la pantalla se acomoda. */
function leer(force) {
  if (saveT) save(); const s = JSON.parse(N.estado()), L = new Map(TABLAS.map(k => [k, idx(k === 'extra' ? [{ id: 0, cola: {}, tope: {}, salio: {}, ...(s.extra || {}) }] : s.datos[k])])), sig = JSON.stringify(s.aurora || []) + s.auroraActiva;
  const eq = !force && LAST.size && sig === INFO.sig && TABLAS.every(k => { const a = LAST.get(k), b = L.get(k); if (a.size !== b.size) return false; for (const [i, v] of b) { const w = a.get(i); if (w !== v && (!w || canon(JSON.parse(w)) !== canon(JSON.parse(v)))) return false; } return true; });
  INFO = { version: s.version, auroraActiva: s.auroraActiva, auroraUltima: s.auroraUltima, plantillas: s.plantillas || [], sugeridas: s.sugeridas || {}, sig }; if (eq) return false;
  const d = mapear(s); Object.keys(D).forEach(k => { delete D[k]; }); Object.assign(D, d); LAST = L; derive(); return true;
}
/** Lo que se calcula: horas de cada máquina desde su último servicio, la cola y el tope de cada material. */
function derive() {
  D.care.forEach(c => { c.h = +D.orders.filter(o => o.p === c.p && o.st >= 2 && madeMs(o) >= c.since).reduce((a, o) => a + o.hrs, 0).toFixed(1); });
  PK.forEach(k => { const on = D.orders.filter(o => o.p === k && o.st < 2), ids = new Set(on.map(o => o.id)), q = D.queue[k].filter(id => ids.has(id)), has = new Set(q); on.filter(o => !has.has(o.id)).sort((a, b) => (a.day || '9').localeCompare(b.day || '9')).forEach(o => q.push(o.id)); D.queue[k] = q; });
  D.stock.forEach(m => { m.top = Math.max(m.top || 0, m.q, m.min * 2); m.by = niceStep(m.top); });
}
const madeMs = o => o.$ && localDay(o.$.creado) === o.made ? o.$.creado : o.made === HOY ? now() : dayMs(o.made, 12);
const niceStep = top => { const x = Math.max(1, top / 20), e = 10 ** Math.floor(Math.log10(x)), f = x / e; return (f < 1.5 ? 1 : f < 3.5 ? 2 : f < 7.5 ? 5 : 10) * e; };
leer(true);
