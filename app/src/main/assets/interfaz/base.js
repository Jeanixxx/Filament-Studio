// Piezas compartidas: fechas, dinero, íconos, vibración, movimiento, avisos con «Deshacer» y la tira de ventanas.
const $ = (s, r = document) => r.querySelector(s), $$ = (s, r = document) => [...r.querySelectorAll(s)];
const app = $('#app'), pager = $('#pager');
const mq = matchMedia('(prefers-reduced-motion: reduce)'), still = () => mq.matches;
const EASE = 'cubic-bezier(.23,1,.32,1)', SPRING = 'cubic-bezier(.34,1.45,.64,1)', IO = 'cubic-bezier(.77,0,.175,1)', TAU = Math.PI * 2;
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v)), lerp = (a, b, t) => a + (b - a) * t, sum = (l, f = x => x) => l.reduce((a, x) => a + f(x), 0);
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const wait = ms => new Promise(r => setTimeout(r, still() ? Math.min(ms, 60) : ms)), sleep = ms => new Promise(r => setTimeout(r, ms));

const prefs = { vib: true, tema: 'noche', visto: '', qu: null };
try { Object.assign(prefs, JSON.parse(localStorage.getItem('filament') || '{}')); } catch (e) { /* sin memoria: valores de fábrica */ }
const savePrefs = () => { try { localStorage.setItem('filament', JSON.stringify(prefs)); } catch (e) { /* igual */ } };
app.dataset.themeApp = prefs.tema;

// ---------------------------------------------------------------- fechas y dinero
const DN = ['domingo', 'lunes', 'martes', 'miércoles', 'jueves', 'viernes', 'sábado'], DL = ['L', 'M', 'M', 'J', 'V', 'S', 'D'];
const MN = ['enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio', 'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre'];
const dt = d => new Date(d + 'T12:00:00Z'), iso = x => x.toISOString().slice(0, 10);
const add = (d, n) => { const x = dt(d); x.setUTCDate(x.getUTCDate() + n); return iso(x); };
const dow = d => dt(d).getUTCDay(), dnum = d => +d.slice(8), mon = d => +d.slice(5, 7) - 1, days = (a, b) => Math.round((dt(b) - dt(a)) / 864e5);
const monday = d => add(d, -((dow(d) + 6) % 7)), cap = s => s[0].toUpperCase() + s.slice(1), MA = m => MN[m].slice(0, 3);
const longDay = d => `${cap(DN[dow(d)])} ${dnum(d)} de ${MN[mon(d)]}`, shortDay = d => `${DN[dow(d)].slice(0, 3)} ${dnum(d)}`;
/** Lo más corto que se entiende: hoy, mañana, sáb 26, mar 5 ene. */
const rel = d => !d ? 'sin día' : d === HOY ? 'hoy' : d === add(HOY, 1) ? 'mañana' : d === add(HOY, -1) ? 'ayer' : shortDay(d) + (d.slice(0, 7) === HOY.slice(0, 7) ? '' : ' ' + MA(mon(d)));
const peso = x => { const c = Math.round(Math.abs(x) * 100), n = Math.floor(c / 100).toLocaleString('es-MX'), d = c % 100; return `${x < 0 && c ? '−' : ''}$${n}${d ? '.' + String(d).padStart(2, '0') : ''}`; };
const mil = x => (+(+x).toFixed(2)).toLocaleString('es-MX');

// ---------------------------------------------------------------- lo que se calcula de los pedidos
const get = id => D.orders.find(o => o.id === id), cli = id => D.clients.find(c => c.id === id) || { id, n: 'Sin nombre', tel: '' };
const got = o => sum(o.paid, p => p[1]), due = o => Math.max(0, +(o.total - got(o)).toFixed(2)), isLate = o => o.st < 3 && !!o.day && o.day < HOY;
const byDay = (a, b) => (a.day || '9').localeCompare(b.day || '9'), open = () => D.orders.filter(o => o.st < 3).sort(byDay), onDay = d => D.orders.filter(o => o.day === d);
/** Días que lleva debiendo: desde que se entregó; si aún no se entrega, no corre. */
const owes = o => o.st === 3 && due(o) > 0 ? Math.max(0, days(o.out || o.day || o.made, HOY)) : 0;
function month(m) {
  const of = D.orders.filter(o => o.made.startsWith(m)), by = {}; PK.forEach(k => { const l = of.filter(o => o.p === k); by[k] = [sum(l, o => o.total), sum(l, o => o.total - o.cost)]; });
  return { goal: D.rate.meta, by, list: of, in: sum(D.orders.flatMap(o => o.paid).filter(p => p[0].startsWith(m)), p => p[1]), out: sum(D.spend.filter(g => g.day.startsWith(m)), g => g.a), lost: sum(D.fails.filter(g => g.day.startsWith(m)), g => g.a), fair: sum(D.fairs.filter(g => g.day.startsWith(m)), g => g.in - g.out) };
}
/** El primer mes con algo guardado: hasta ahí se puede retroceder. */
const firstM = () => [HOY, ...D.orders.map(o => o.made), ...D.orders.flatMap(o => o.paid.map(p => p[0])), ...D.spend.map(g => g.day), ...D.fails.map(g => g.day), ...D.fairs.map(g => g.day)].reduce((a, b) => a < b ? a : b).slice(0, 7);
const rems = () => D.rem.filter(r => !r.done).sort(byDay);
const M0 = HOY.slice(0, 7), sales = m => sum(PK, k => month(m).by[k][0]);

// ---------------------------------------------------------------- íconos
const IC = {
  today: '<path d="M12 3.800l6.200 5.400v9.300a1.500 1.500 0 0 1-1.500 1.500H7.300a1.500 1.500 0 0 1-1.500-1.500V9.200z"/><path d="M9 16.500h6M9.600 13h4.800"/>',
  box: '<path d="M4.500 8L12 4l7.500 4v8L12 20l-7.500-4z"/><path d="M4.500 8L12 12l7.500-4M12 12v8"/>', tag: '<path d="M4.500 5.500a1 1 0 0 1 1-1h6l8 8-7 7-8-8z"/><circle cx="8.700" cy="8.700" r="1.100"/>',
  coin: '<circle cx="12" cy="12" r="8"/><path d="M14.800 9.300c-.7-.9-1.700-1.300-2.800-1.300-1.500 0-2.700.7-2.700 2s1.200 1.700 2.700 2 2.800.8 2.800 2.100-1.300 2-2.800 2c-1.200 0-2.300-.5-3-1.400M12 6.500v11"/>',
  tools: '<path d="M14.500 4.500a4.200 4.200 0 0 0-3.800 5.900L4.600 16.500a1.900 1.900 0 0 0 0 2.800 1.900 1.900 0 0 0 2.800 0l6.200-6.100a4.200 4.200 0 0 0 5.700-5l-2.700 2.700-2.700-.6-.6-2.700 2.700-2.700a4.200 4.200 0 0 0-1.500-.4z"/>',
  check: '<path d="M5.500 12.500l4.300 4.300 8.700-9.300"/>', plus: '<path d="M12 5.500v13M5.500 12h13"/>', minus: '<path d="M5.500 12h13"/>', x: '<path d="M6.500 6.500l11 11M17.500 6.500l-11 11"/>',
  chev: '<path d="M9.500 6l6 6-6 6"/>', back: '<path d="M14.500 6l-6 6 6 6"/>', bin: '<path d="M5 7h14M9.500 7V4.500h5V7M7 7l1 12.500h8L17 7M10.500 11v5M13.500 11v5"/>',
  chat: '<path d="M4.500 19.500l1.200-3.600A7.700 7.700 0 1 1 8.500 18.500z"/><path d="M9 11.500h.01M12 11.500h.01M15 11.500h.01"/>', copy: '<rect x="8.500" y="8.500" width="11" height="11" rx="2.500"/><path d="M15.500 5.500a1.500 1.500 0 0 0-1.500-1H6A1.500 1.500 0 0 0 4.500 6v8a1.500 1.500 0 0 0 1 1.400"/>',
  cal: '<rect x="4" y="6" width="16" height="14" rx="3"/><path d="M4 11h16M8.500 3.500v4M15.500 3.500v4"/>', find: '<circle cx="10.800" cy="10.800" r="6"/><path d="M15.300 15.300L20 20"/>', bell: '<path d="M6 17h12l-1.500-2v-5c0-4.200-9-4.200-9 0v5z"/><path d="M10.200 19.500c.5 1 3.100 1 3.600 0"/>',
  people: '<circle cx="9.500" cy="8.500" r="3.300"/><path d="M3.500 19c.8-3.300 3.100-4.800 6-4.800s5.200 1.500 6 4.800M15.500 5.500a3.200 3.200 0 0 1 0 6M17.500 14.500c1.700.7 2.700 2.200 3.200 4.500"/>',
  stock: '<path d="M5 5v14M19 5v14M5 9.500h14M5 15h14"/><path d="M8 6.500h3v3H8zM13 12h3v3h-3z"/>', gauge: '<path d="M4.500 17a8.500 8.500 0 1 1 15 0"/><path d="M12 13.500l3.700-4.200"/><circle cx="12" cy="13.800" r="1.300"/>', sliders: '<path d="M5 7.500h8M17 7.500h2M5 16.500h2M11 16.500h8"/><circle cx="15" cy="7.500" r="2"/><circle cx="9" cy="16.500" r="2"/>',
  crack: '<path d="M12 4.500l8 14.500H4z"/><path d="M12 10v4.200M12 16.500h.01"/>', heart: '<path d="M12 19.500C6 15.500 3.800 12.500 3.800 9.300a4 4 0 0 1 8.200-1 4 4 0 0 1 8.200 1c0 3.200-2.200 6.200-8.200 10.200z"/>', tent: '<path d="M4 10l2-5h12l2 5M5 10v9h14v-9"/><path d="M4 10c0 2.700 4 2.700 4 0 0 2.700 4 2.700 4 0 0 2.700 4 2.700 4 0 0 2.700 4 2.700 4 0"/>', bulb: '<path d="M8.500 15.500a6 6 0 1 1 7 0v2h-7z"/><path d="M10 20.500h4"/>', chart: '<path d="M5 19.500V11M10 19.500V6M15 19.500v-6M20 19.500V8.500"/>', gear: '<circle cx="12" cy="12" r="3"/><path d="M12 3.500v2.800M12 17.700v2.800M3.500 12h2.800M17.700 12h2.800M6 6l2 2M16 16l2 2M18 6l-2 2M8 16l-2 2"/>',
  pen: '<path d="M5 19l.8-3.800L16 5a2 2 0 0 1 3 3L8.800 18.200z"/><path d="M14 7l3 3"/>',
  down: '<path d="M12 5v14M6.500 13.500L12 19l5.500-5.500"/>', up: '<path d="M12 19V5M6.500 10.500L12 5l5.500 5.500"/>', del: '<path d="M9 6.500h10.500v11H9L4 12z"/><path d="M12 10l4 4M16 10l-4 4"/>', rep: '<path d="M5 11a7 7 0 0 1 12-3.500L19 9.500M19 5v4.500h-4.500M19 13a7 7 0 0 1-12 3.500L5 14.500M5 19v-4.500h4.500"/>', pdf: '<path d="M7 3.800h7l4 4v11.700a.8.800 0 0 1-.8.800H7a.8.800 0 0 1-.8-.8V4.600A.8.800 0 0 1 7 3.800z"/><path d="M14 4v4h4M9 12.500h6M9 16h6"/>', air: '<path d="M4 9h9.500a2.500 2.500 0 1 0-2.500-2.500M4 13h13a2.500 2.500 0 1 1-2.500 2.500M4 17h6"/>', lock: '<rect x="5.500" y="10.500" width="13" height="9" rx="2.500"/><path d="M8.500 10.500V8a3.500 3.500 0 0 1 7 0v2.500"/>',
};
const icon = (n, s = 22, w = 1.9) => `<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${IC[n]}</svg>`;
/** El avance de un pedido, dibujado como lo que es: capas impresas de abajo hacia arriba. */
function stack(o, w = 26, h = 30) { const n = stepsOf(o).length, g = h / n; return `<svg width="${w}" height="${h}" viewBox="0 0 ${w} ${h}" fill="none" stroke-linecap="round" stroke-width="${(g * .62).toFixed(1)}" aria-hidden="true">${[...Array(n)].map((_, i) => `<path d="M${g / 2} ${(h - g * (i + .5)).toFixed(1)}H${w - g / 2}" stroke="var(${i < o.step ? P4[o.p].c : '--line'})"/>`).join('')}</svg>`; }

// ---------------------------------------------------------------- vibración: un vocabulario corto y siempre igual
const HAP = {
  tic:   { n: 'Tic', k: 'SEGMENT_FREQUENT_TICK', p: [5], w: 'Cada marca de la cinta, del carrete y del teclado' },
  tac:   { n: 'Paso', k: 'SEGMENT_TICK', p: [9], w: 'Otra ventana, otra tarjeta u otro día' },
  toque: { n: 'Toque', k: 'VIRTUAL_KEY', p: [10], w: 'Abrir algo o presionar un botón' },
  toma:  { n: 'Lo tomaste', k: 'LONG_PRESS', p: [22], w: 'Mantener algo hasta que se despega' },
  alza:  { n: 'Va contigo', k: 'DRAG_START', p: [12, 30, 8], w: 'Empezar a arrastrar' },
  entra: { n: 'Si sueltas, pasa', k: 'GESTURE_THRESHOLD_ACTIVATE', p: [26], w: 'Llegar al punto donde el gesto cuenta' },
  sale:  { n: 'Ya no pasa', k: 'GESTURE_THRESHOLD_DEACTIVATE', p: [7], w: 'Regresar el gesto o cancelar' },
  listo: { n: 'Quedó', k: 'CONFIRM', p: [12, 60, 18], w: 'Listo, guardado o movido' },
  borra: { n: 'Borrado', k: 'REJECT', p: [34, 40, 12], w: 'Borrar algo' },
  si:    { n: 'Encendido', k: 'TOGGLE_ON', p: [14], w: 'Encender un interruptor' },
  no:    { n: 'Apagado', k: 'TOGGLE_OFF', p: [8], w: 'Apagar un interruptor' },
  capa:  { n: 'Una capa', k: 'PRIMITIVE_LOW_TICK × 3', p: [4, 22, 6, 22, 9], w: 'La pieza del mes o un pedido suben una capa' },
  caja:  { n: 'Cobrado', k: 'CONFIRM + PRIMITIVE_CLICK', p: [10, 40, 10, 40, 26], w: 'Entró dinero' },
  pide:  { n: 'Te pregunta', k: 'PRIMITIVE_TICK × 2', p: [16, 60, 16], w: 'La app necesita tu sí o tu no' },
  abre:  { n: 'Despierta', k: 'PRIMITIVE_SLOW_RISE + CLICK', p: [4, 26, 7, 22, 11, 18, 24], w: 'Abrir desde el ícono' },
};
function hap(k) { if (prefs.vib && HAP[k]) N.vibra(k); }

// ---------------------------------------------------------------- movimiento
const anim = (el, kf, ms, easing = EASE, o = {}) => el && !still() ? el.animate(kf, { duration: ms, easing, fill: 'backwards', ...o }) : null;
function stagger(els, dy = 16) { els.filter(Boolean).slice(0, 11).forEach((e, n) => anim(e, [{ opacity: 0, transform: `translateY(${dy}px)` }, { opacity: 1, transform: 'none' }], 280, EASE, { delay: n * 28 })); }
/** Cambia el contenido y lleva cada cosa de donde estaba a donde quedó. */
function flip(root, fn, animate = true) {
  if (!animate || still()) return fn();
  const old = new Map($$('[data-key]', root).map(e => [e.dataset.key, e.getBoundingClientRect()])); fn(); const box = app.getBoundingClientRect(); let fresh = 0;
  $$('[data-key]', root).forEach(e => {
    const a = old.get(e.dataset.key), b = e.getBoundingClientRect(); if (!b.width || b.top > box.bottom + 400) return;
    if (!a || !a.width) { if (fresh++ < 14) anim(e, [{ opacity: 0, transform: 'scale(.92)' }, { opacity: 1, transform: 'none' }], 300, SPRING); return; }
    const dx = a.left - b.left, dy = a.top - b.top; if (Math.abs(dx) + Math.abs(dy) > 1 && Math.abs(dy) < 900) anim(e, [{ transform: `translate(${dx}px,${dy}px)` }, { transform: 'none' }], 360);
  });
}
function halo(key) { requestAnimationFrame(() => $$(`[data-key="${key}"]`, seen()).forEach(t => { t.classList.remove('halo'); void t.offsetWidth; t.classList.add('halo'); setTimeout(() => t.classList.remove('halo'), 1350); })); }
/** Un número que cambia sube o baja contando, no salta. */
function countTo(el, v, f = peso) {
  if (!el) return; const a = el._v; el._v = v; if (a === undefined || a === v || still()) { el.textContent = f(v); return; } cancelAnimationFrame(el._r); const t0 = performance.now();
  const s = t => { const k = clamp((t - t0) / 520), e = 1 - Math.pow(1 - k, 3); el.textContent = f(k < 1 ? Math.round(lerp(a, v, e)) : v); if (k < 1) el._r = requestAnimationFrame(s); }; el._r = requestAnimationFrame(s);
}

// ---------------------------------------------------------------- cambios con «Deshacer»
let toastTimer = 0, undoFn = null;
function toast(msg, undo) {
  const t = $('#toast'); undoFn = undo || null; t.classList.remove('run'); const [head, ...more] = msg.split(': ');
  t.innerHTML = `<span class="grow">${esc(head)}${more.length ? `<span class="sr">: ${esc(more.join(': '))}</span>` : ''}</span>${undo ? '<button type="button" class="press" data-a="undo">Deshacer</button>' : ''}`;
  void t.offsetWidth; t.classList.add('on', 'run'); clearTimeout(toastTimer); toastTimer = setTimeout(hideToast, 4800);
}
function hideToast() { $('#toast').classList.remove('on', 'run'); undoFn = null; }
const photo = () => JSON.stringify(D);
function restore(s) { const o = JSON.parse(s); Object.keys(o).forEach(k => { D[k] = o[k]; }); }
/** Todo cambio pasa por aquí: guarda cómo estaba, redibuja con movimiento y deja la puerta para regresar. */
function act(msg, fn, { h = 'listo', key, quiet } = {}) {
  const before = photo(); fn(); if (!save()) { refresh(); return before; } if (h) hap(h); refresh(); if (key) halo(key);
  if (!quiet) toast(msg, () => { restore(before); save(); hap('sale'); refresh(); if (key) halo(key); }); return before;
}

// ---------------------------------------------------------------- ventanas
// Una sola tira: Hoy, [Lista, Tablero, Agenda, Clientes], Cotizar, Dinero, Taller.
// Fuera de Pedidos el dedo cambia de ventana; dentro recorre sus cuatro vistas, y al pasar la primera o la última sale a la vecina.
const PAGES = ['hoy', 'pedidos', 'cotizar', 'dinero', 'taller'], NAMES = ['Hoy', 'Pedidos', 'Cotizar', 'Dinero', 'Taller'], NAVI = ['today', 'box', 'tag', 'coin', 'tools'], SUB = ['lis', 'tab', 'age', 'cli'], SUBN = ['Lista', 'Tablero', 'Agenda', 'Clientes'], LASTRAW = 7;
const PE = { tab: 'lis', f: 'abiertos', q: '', find: false, fold: {} };
/** Lo que mide una ventana de verdad: con la densidad del Motorola son 443.6 puntos, y redondear se notaba en la última. */
let ANCHO = 0; const ancho = () => ANCHO || (ANCHO = parseFloat(getComputedStyle(pager).width) || 0);
let cur = 0, slide = null;
const dockH = () => $('#dock').offsetHeight;
const page = () => cur === 1 ? $('#pe-' + PE.tab) : $('#p-' + PAGES[cur]);
/** Lo que se ve de verdad: una sección abierta del Taller tapa a la ventana. */
const seen = () => ROOM.on ? $('#rp-' + ROOM.k) : page();
const strip = () => $$('.page', pager), rawOf = (i, s) => i < 1 ? 0 : i === 1 ? 1 + s : i + 3;
/** Dónde va el dedo: win entre las cinco ventanas, sub entre las cuatro vistas de Pedidos. */
function where() { if (slide) return slide.m; const r = ancho() ? clamp(pager.scrollLeft / ancho(), 0, LASTRAW) : 0; return { win: r <= 1 ? r : r >= 4 ? r - 3 : 1, sub: clamp(r - 1, 0, 3) }; }
$('#nav').innerHTML = PAGES.map((p, i) => `<button type="button" class="press" data-a="go:${p}"><span class="${p === 'cotizar' ? 'slot' : ''}">${icon(NAVI[i], 24)}${p === 'taller' ? '<b class="badge" id="badge"></b>' : ''}</span>${NAMES[i]}</button>`).join('');
let navx = [], tabx = [];
function measureNav() { navx = $$('#nav button').map(b => b.offsetLeft + b.offsetWidth / 2); tabx = $$('#petop [role=tab]').map(b => [b.offsetLeft, b.offsetWidth]); }
function endSlide() { if (!slide) return; cancelAnimationFrame(slide.id); const s = slide; slide = null; s.hid.forEach(e => { e.style.display = ''; }); pager.scrollLeft = s.b * ancho(); pager.classList.remove('auto'); lastP = ''; }
/** Tocar un botón: aunque el destino esté lejos, viaja una sola pantalla. */
function go(name, { instant, sub } = {}) {
  endSlide(); const i = PAGES.indexOf(name), s = i === 1 ? (sub === undefined ? SUB.indexOf(PE.tab) : sub) : where().sub, w = ancho(), b = rawOf(i, s), a = pager.scrollLeft / w, n = Math.round(a);
  if (instant || still() || Math.abs(a - b) < .002) { pager.scrollLeft = b * w; lastP = ''; arrive(i, s, instant); return; }
  const all = strip(), hid = all.slice(Math.min(n, b) + 1, Math.max(n, b)), from = where(); if (SUB.every(k => hid.includes($('#pe-' + k)))) hid.push($('#p-pedidos'));
  if (i === 1 && cur !== 1) from.sub = s; pager.classList.add('auto'); hid.forEach(e => { e.style.display = 'none'; });
  const S0 = ((b > n ? n : b + 1) + a - n) * w, S1 = (b > n ? n + 1 : b) * w, t0 = performance.now(), ms = 380; pager.scrollLeft = S0; slide = { b, hid, m: from, id: 0 }; arrive(i, s);
  const step = t => { const k = clamp((t - t0) / ms), e = 1 - Math.pow(1 - k, 3.6); pager.scrollLeft = lerp(S0, S1, e); slide.m = { win: lerp(from.win, i, e), sub: lerp(from.sub, s, e) }; if (k < 1) slide.id = requestAnimationFrame(step); else endSlide(); };
  slide.id = requestAnimationFrame(step);
}
pager.addEventListener('pointerdown', endSlide);
/** Solo la ventana que ves recibe toques y lector de pantalla. */
function awake() { const on = page(); strip().forEach(p => { p.inert = p !== on; }); $('#petop').inert = cur !== 1; pager.inert = ROOM.on; $('#dock').inert = false; }
function asleep() { pager.inert = true; $('#dock').inert = true; }
function arrive(i, s, quiet) {
  const was = cur + PE.tab; cur = i; if (i === 1) PE.tab = SUB[s]; if (cur + PE.tab === was && !quiet) return;
  $$('#nav button').forEach((b, n) => n === i ? b.setAttribute('aria-current', 'page') : b.removeAttribute('aria-current')); $$('#petop [role=tab]').forEach((b, n) => b.setAttribute('aria-selected', SUB[n] === PE.tab));
  if (!pager.inert) awake(); if (!quiet) hap('tac'); if (i === 0 && !quiet) pieceRun();
}
let lastP = '', lastL = null;
function follow() {
  const m = where(), w = ancho(), key = pager.scrollLeft + '|' + m.win.toFixed(3) + '|' + m.sub.toFixed(3); if (key === lastP || !navx.length) return; lastP = key;
  $('#perail').style.visibility = m.win > .002 && m.win < 1.998 ? '' : 'hidden'; // fuera de la vista no se dibuja: un WebView viejo la dejaba asomada al volver a la app
  const i = clamp(Math.floor(m.win), 0, 3), x = lerp(navx[i], navx[i + 1], m.win - i), mid = navx[2], L = x - mid;
  $('#hilo').style.transform = `translateX(${mid}px) scaleX(${L})`; $('#cabo').style.transform = `translateX(${x}px) scale(${clamp(Math.abs(L) / 30)})`;
  if (lastL !== null) spool.spin += (L - lastL) / 27; lastL = L; // el hilo que sale del carrete lo hace girar de verdad
  let n = 0; strip().forEach(el => { if (el.style.display) return; const d = pager.scrollLeft / w - n++, k = $('.in', el); if (Math.abs(d) >= 1.02 || !k) return; const at = Math.abs(d) < .002; k.style.transform = at ? '' : `translateX(${-d * 40}px)`; k.style.opacity = at ? '' : 1 - .5 * Math.abs(d); });
  const j = clamp(Math.floor(m.sub), 0, 2), q = m.sub - j, A = tabx[j], B = tabx[j + 1]; if (A) $('#tabline').style.transform = `translateX(${lerp(A[0], B[0], q)}px) scaleX(${lerp(A[1], B[1], q)})`;
  const c = $('#nav .slot'), o = clamp(1 - Math.abs(m.win - 2) * 2.4); c.style.opacity = o; c.style.transform = `scale(${.6 + .4 * o})`;
  if (!slide) arrive(Math.round(m.win), Math.round(m.sub));
}
let prev = 0;
function frame(t) { const d = prev ? Math.min(.05, (t - prev) / 1000) : .016; prev = t; follow(); spoolStep(d); if (window.onFrame) window.onFrame(t, d); drawSpool(d); requestAnimationFrame(frame); }
