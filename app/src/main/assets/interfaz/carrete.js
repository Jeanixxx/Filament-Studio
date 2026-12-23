// El carrete (uno solo en pantalla, y viaja), la pieza del mes que se imprime con los pedidos, y el hilo que escribe el nombre.
const spool = { el: $('#spool'), x: 0, y: 0, s: 72, off: { x: 0, y: 0, l: 0 }, vel: { x: 0, y: 0, l: 0 }, w: 13.8, z: .8, to: null, spin: 0, vs: 0, knob: 0, plus: 0, hole: 1, band: null, full: false, sky: false, back: 0, last: '' };
spool.cx = spool.el.getContext('2d');
let dark = false, SK = {};
const rgb = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
/** Colores que el lienzo necesita, según noche o día. En el inicio del teléfono siempre es de noche. */
function skin() { const d = dark || prefs.tema === 'noche'; SK = d ? { body: '40,60,70', rim: '#3D5864', edge: '#6C8894', hub: '#16252D', hole: '#0E171C', plus: '#EEF5F7', tick: '#4B6572' } : { body: '196,210,216', rim: '#A9BDC6', edge: '#7D949E', hub: '#FFFFFF', hole: '#F3F7F8', plus: '#10222A', tick: '#A9BDC6' }; spool.last = ''; }
/** Cambiar de destino no lo frena: conserva la velocidad que llevaba, y el tamaño crece en proporción. */
function spoolGo(target, { bounce = true, up = false, w = 13.8 } = {}) {
  const g = target(), o = spool; o.to = target; o.w = w; o.z = bounce ? .8 : 1;
  o.off = still() ? { x: 0, y: 0, l: 0 } : { x: o.x - g.x, y: o.y - g.y, l: Math.log(Math.max(10, o.s) / g.s) }; if (still()) o.vel = { x: 0, y: 0, l: 0 };
  if (up) app.classList.add('spoolup'); o.lower = !up;
}
const kick = v => { if (!still()) spool.vs += v; };
function spoolStep(d) {
  const o = spool, n = Math.max(1, Math.ceil(d / .004)), h = d / n;
  for (const k of ['x', 'y', 'l']) { const w = o.w * (k === 'x' ? 1.08 : 1); for (let i = 0; i < n; i++) { o.vel[k] += (-w * w * o.off[k] - 2 * o.z * w * o.vel[k]) * h; o.off[k] += o.vel[k] * h; } }
  if (Math.abs(o.off.x) + Math.abs(o.off.y) < .2 && Math.abs(o.off.l) < .002 && Math.abs(o.vel.x) + Math.abs(o.vel.y) < 3) { o.off = { x: 0, y: 0, l: 0 }; o.vel = { x: 0, y: 0, l: 0 }; }
  const g = o.to(); o.x = g.x + o.off.x; o.y = g.y + o.off.y; o.s = g.s * Math.exp(o.off.l); o.spin += o.vs * d; o.vs *= Math.pow(.18, d); if (Math.abs(o.vs) < .02) o.vs = 0;
  if (o.lower && Math.abs(o.off.l) < .06 && Math.abs(o.off.y) < 8) { app.classList.remove('spoolup'); o.lower = false; if (entering === 1) o.full = false; }
}
const spotOf = (el, size) => () => { const a = app.getBoundingClientRect(), r = el.getBoundingClientRect(); return { x: r.left - a.left + r.width / 2, y: r.top - a.top + r.height / 2, s: size || Math.min(r.height, r.width) }; };
let spots = [];
/** Dónde vive el carrete en cada ventana; entre dos ventanas sigue al dedo. */
function measure() {
  const W = app.clientWidth, H = app.clientHeight, slot = { x: W / 2, y: H - dockH() + 23, s: 74 }, e = $('#spot-cot'); let y = 0, n = e; while (n && !n.classList.contains('page')) { y += n.offsetTop; n = n.offsetParent; }
  spots = [slot, slot, e ? { x: W / 2, y: y + e.offsetHeight / 2, s: Math.min(e.offsetHeight, 292) } : slot, slot, slot]; measureNav(); lastP = ''; spool.small = spots[2].s < 175; if (e) e.classList.toggle('small', spool.small);
}
const atCot = () => entering === 1 && !LEAD.on ? clamp(1 - Math.abs(where().win - 2)) : 0;
function pagerSpot() { const p = where().win, i = Math.min(3, Math.floor(p)), f = p - i, a = spots[i], b = spots[i + 1], e = f * f * (3 - 2 * f); return { x: lerp(a.x, b.x, f), y: lerp(a.y, b.y, e), s: lerp(a.s, b.s, e) }; }
spool.to = pagerSpot;

/** Las vueltas del hilo: en el muelle son las ventas del mes por máquina; al cotizar son de qué está hecho el precio. */
function bandGoal() {
  const k = atCot(), m = month(M0).by, tot = sum(PK, q => m[q][0]) || 1, A = PK.map(q => ({ v: Math.max(.04, m[q][0] / tot), c: rgb(P4[q].hex) })); if (k < .01) return A;
  const B = QU.bands(); return A.map((a, i) => ({ v: lerp(a.v, B[i].v, k), c: a.c.map((x, j) => lerp(x, B[i].c[j], k)) }));
}
function drawSpool(dtm) {
  const o = spool, goal = bandGoal(), soft = still() ? 1 : Math.min(1, dtm * 11);
  if (!o.band) o.band = goal.map(b => ({ v: b.v, c: [...b.c] })); else o.band.forEach((b, i) => { b.v += (goal[i].v - b.v) * soft; b.c = b.c.map((x, j) => x + (goal[i].c[j] - x) * soft); });
  const k = atCot(), home = entering === 1 && !LEAD.on && o.s < 110, rate = Math.min(1, dtm * 9); o.knob += (k - o.knob) * (still() ? 1 : rate * 2); o.plus += ((home ? 1 - Math.min(1, k * 3) : 0) - o.plus) * (still() ? 1 : rate);
  const box = Math.max(24, o.s * 1.16), key = [o.x.toFixed(1), o.y.toFixed(1), o.s.toFixed(1), o.spin.toFixed(3), o.knob.toFixed(2), o.plus.toFixed(2), QU.mar.toFixed(2), o.band.map(b => b.v.toFixed(3) + b.c.map(x => x | 0)).join()].join('|'); if (key === o.last) return; o.last = key; // quieto no gasta batería
  const g = o.cx, moving = o.off.l || o.off.x || o.off.y; let cx, cy, dpr, f = 1;
  if (o.full && (o.sky || box > 470)) { // mientras llena la pantalla, el lienzo es la pantalla entera: así no se estira a medio camino
    const W = app.clientWidth, H = app.clientHeight; dpr = Math.min(1.25, devicePixelRatio || 1); const id = W + 'x' + H;
    if (o.back !== id) { o.back = id; o.el.width = Math.round(W * dpr); o.el.height = Math.round(H * dpr); o.el.style.width = W + 'px'; o.el.style.height = H + 'px'; o.el.style.transform = 'none'; }
    cx = o.x; cy = o.y; g.setTransform(dpr, 0, 0, dpr, 0, 0); g.clearRect(0, 0, W, H);
  } else {
    const tier = b => b < 100 ? 100 : b < 210 ? 210 : b < 330 ? 330 : 470; let need = tier(box); if (moving && o.back > need) need = Math.min(o.back, tier(box * 1.5)); dpr = Math.min(need > 330 ? 1.75 : 2.5, devicePixelRatio || 1);
    if (o.back !== need) { o.back = need; o.el.width = o.el.height = Math.round(need * dpr); o.el.style.width = o.el.style.height = need + 'px'; }
    o.el.style.transform = `translate(${o.x - need / 2}px,${o.y - need / 2}px) scale(${box / need})`; f = need / box; cx = cy = need / 2; g.setTransform(dpr, 0, 0, dpr, 0, 0); g.clearRect(0, 0, need, need);
  }
  const r = o.s / 2 * .9 * f, hub = r * lerp(.36, o.small ? .64 : .5, o.knob), out = r * .9, inn = hub + r * .035;
  const ring = (rad, w, c, a0 = 0, a1 = TAU) => { g.lineWidth = w; g.strokeStyle = c; g.beginPath(); g.arc(cx, cy, Math.max(.1, rad), a0, a1); g.stroke(); };
  g.lineCap = 'butt'; g.fillStyle = `rgb(${SK.body})`; g.beginPath(); g.arc(cx, cy, r, 0, TAU); g.arc(cx, cy, Math.max(.1, hub * .98), 0, TAU, true); g.fill();
  // vueltas de hilo, cada una con su sombra y su brillo
  const n = Math.max(6, Math.round((out - inn) / clamp(r * .06, 2.3, 15))), p = (out - inn) / n, all = sum(o.band, b => b.v); let acc = 0, bi = 0, edge = o.band[0].v / all;
  for (let i = 0; i < n; i++) { const t = (i + .5) / n; while (t > edge && bi < 3) { bi++; edge += o.band[bi].v / all; } const c = o.band[bi].c, R = inn + p * (i + .5), sh = q => `rgb(${c.map(x => Math.round(clamp(x * q, 0, 255))).join()})`; ring(R, p + .4, sh(.52)); ring(R, p * .72, sh(1)); ring(R - p * .13, p * .2, `rgba(255,255,255,.34)`); }
  if (g.createConicGradient) { const q = g.createConicGradient(-Math.PI * .75, cx, cy); [[0, 'rgba(255,255,255,.30)'], [.14, 'rgba(255,255,255,0)'], [.3, 'rgba(0,0,0,.26)'], [.42, 'rgba(255,255,255,0)'], [.5, 'rgba(255,255,255,.20)'], [.62, 'rgba(255,255,255,0)'], [.78, 'rgba(0,0,0,.26)'], [.9, 'rgba(255,255,255,0)'], [1, 'rgba(255,255,255,.30)']].forEach(s => q.addColorStop(...s)); g.fillStyle = q; g.beginPath(); g.arc(cx, cy, out, 0, TAU); g.arc(cx, cy, Math.max(.1, inn), 0, TAU, true); g.fill(); }
  // la tapa: tres brazos que dejan ver el hilo y hacen visible el giro
  const kn = o.knob, a0 = lerp(o.spin, QU.angle(), kn > .5 ? 1 : 0), arm = 1 - kn;
  if (arm > .02) { g.fillStyle = `rgba(${SK.body},${(.86 * arm).toFixed(2)})`; for (let i = 0; i < 3; i++) { const a = a0 + i * TAU / 3, w0 = .34, w1 = .13; g.beginPath(); g.arc(cx, cy, hub, a - w0, a + w0); g.arc(cx, cy, out + 1, a + w1, a - w1, true); g.closePath(); g.fill(); } }
  ring(r * .95, r * .1, SK.rim); ring(r * .995, Math.max(1, r * .012), SK.edge); ring(r * .9, Math.max(.6, r * .01), 'rgba(0,0,0,.25)');
  // al centro: el signo de más en el muelle, el hueco del eje en la entrada, y al cotizar queda libre para el precio
  if (kn < .98) { g.globalAlpha = 1 - kn; g.fillStyle = SK.hub; g.beginPath(); g.arc(cx, cy, hub, 0, TAU); g.fill(); const h = (1 - o.plus) * (1 - kn); if (h > .02) { g.globalAlpha = h; g.fillStyle = SK.hole; g.beginPath(); g.arc(cx, cy, hub * .52, 0, TAU); g.fill(); g.fillStyle = SK.hub; for (let i = 0; i < 3; i++) { const a = o.spin + i * TAU / 3 + .5; g.beginPath(); g.arc(cx + Math.cos(a) * hub * .52, cy + Math.sin(a) * hub * .52, hub * .13, 0, TAU); g.fill(); } } g.globalAlpha = 1; }
  ring(hub, Math.max(1, r * .03), SK.rim);
  if (o.plus > .02) { g.globalAlpha = clamp(o.plus); g.strokeStyle = SK.plus; g.lineWidth = r * .075; g.lineCap = 'round'; const q = hub * .46; g.beginPath(); g.moveTo(cx - q, cy); g.lineTo(cx + q, cy); g.moveTo(cx, cy - q); g.lineTo(cx, cy + q); g.stroke(); g.globalAlpha = 1; }
  if (kn > .02) { // la perilla del margen: marcas alrededor y el nudo que se gira
    g.globalAlpha = kn; g.lineCap = 'round'; for (let i = 0; i <= 16; i++) { const a = QU.angle(i * 5), on = i * 5 <= QU.mar + .01, R0 = r * 1.045, R1 = r * (i % 4 ? 1.075 : 1.1); g.lineWidth = Math.max(1.4, r * .016); g.strokeStyle = on ? '#FF9F40' : SK.tick; g.beginPath(); g.moveTo(cx + Math.cos(a) * R0, cy + Math.sin(a) * R0); g.lineTo(cx + Math.cos(a) * R1, cy + Math.sin(a) * R1); g.stroke(); }
    const a = QU.angle(); g.fillStyle = '#FF9F40'; g.beginPath(); g.arc(cx + Math.cos(a) * r * .95, cy + Math.sin(a) * r * .95, r * .085, 0, TAU); g.fill(); g.lineWidth = r * .02; g.strokeStyle = SK.hub; g.stroke(); g.globalAlpha = 1;
  }
}

// ---------------------------------------------------------------- la pieza del mes
// Cada capa es dinero vendido, con el color de la máquina que lo hizo. La silueta completa es la meta.
const smooth = (a, b, x) => { const t = clamp((x - a) / (b - a)); return t * t * (3 - 2 * t); };
const SHAPE = {
  pino: t => t < .1 ? .15 : t < .43 ? lerp(1, .40, (t - .1) / .33) : t < .72 ? lerp(.74, .27, (t - .43) / .29) : lerp(.48, .03, (t - .72) / .28),
  florero: t => .46 + .42 * Math.sin(Math.PI * clamp(t * 1.12)) ** 1.4 - .16 * smooth(.62, .86, t) + .26 * smooth(.84, 1, t),
  calabaza: t => t > .84 ? lerp(.16, .1, (t - .84) / .16) : .3 + .7 * Math.sin(Math.PI * clamp(.06 + t * 1.06)) ** .6,
};
const shapeOf = m => ({ 11: 'pino', 9: 'calabaza' }[+m.slice(5) - 1] || 'florero');
const PZ = { N: 52, now: 0, goal: 0, sel: null, col: [] };
/** De qué pedido es cada capa. */
function layersOf(m) {
  const q = month(m), l = q.list.map(o => ({ id: o.id, p: o.p, v: o.total })), all = sum(l, x => x.v), full = Math.max(q.goal, all, 1), n = Math.round(PZ.N * all / full), out = []; let i = 0, acc = l[0] ? l[0].v : 0;
  for (let k = 0; k < n; k++) { const at = (k + .5) / PZ.N * full; while (at > acc && i < l.length - 1) acc += l[++i].v; out.push(l[i]); } return { l: out, pct: q.goal ? Math.round(all / q.goal * 100) : 0, all, goal: q.goal };
}
function pieceSVG(m, W, H, id) {
  const f = SHAPE[shapeOf(m)], N = PZ.N, g = (H - 26) / N, X = W * .43, cx = W / 2, y = i => H - 5 - g * (i + .5), hw = i => Math.max(3, X * f((i + .5) / N)), L = layersOf(m); let s = '', gh = '';
  for (let i = 0; i < N; i++) { const w = hw(i), d = `M${(cx - w).toFixed(1)} ${y(i).toFixed(1)}q${w.toFixed(1)} ${(w * .09).toFixed(1)} ${(w * 2).toFixed(1)} 0`; gh += `<path d="${d}"/>`; s += `<path d="${d}" data-l="${i}"/>`; }
  return `<svg id="${id}" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}" fill="none" stroke-linecap="round" role="img" aria-label="Meta del mes: ${L.pct} por ciento"><defs><linearGradient id="${id}g" x1="0" x2="1" y1="0" y2="0"><stop offset="0" stop-color="#fff" stop-opacity=".22"/><stop offset=".32" stop-color="#fff" stop-opacity=".10"/><stop offset=".6" stop-color="#000" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".34"/></linearGradient></defs>
    <path d="M${cx - X * 1.02} ${H - 2}H${cx + X * 1.02}" stroke="var(--edge)" stroke-width="2.5"/><g class="gh" stroke="var(--ghost)" stroke-width="${(g * .5).toFixed(2)}">${gh}</g><g class="ly" stroke-width="${(g * .84).toFixed(2)}">${s}</g>
    <g class="nz" style="opacity:0"><path d="M0 -${H}V-19" stroke="#FF9F40" stroke-width="2"/><path d="M-9 -19h18v9l-6 5v3h-6v-3l-6-5z" fill="var(--mist)"/><path d="M-9 -14.500h18" stroke="var(--bg)" stroke-width="1.5"/></g></svg>`;
}
function paintPiece(sv, m, upto, sel) {
  const L = layersOf(m), ls = $$('.ly path', sv), k = Math.floor(upto), f = upto - k; sv.setAttribute('aria-label', `Meta del mes: ${L.pct} por ciento`);
  ls.forEach((p, i) => { const o = L.l[i] || (i < upto && PZ.old && PZ.old[i]), on = o && i <= k && i < upto; p.style.display = on ? '' : 'none'; if (!on) return; p.setAttribute('stroke', P4[o.p].hex); p.style.opacity = sel && o.id !== sel ? .22 : 1; const full = i < k; p.style.strokeDasharray = full ? '' : '1000 1000'; if (!full) { const n = p.getTotalLength(); p.style.strokeDasharray = `${n} ${n + 40}`; p.style.strokeDashoffset = (i % 2 ? -1 : 1) * n * (1 - f); } else p.style.strokeDashoffset = ''; });
  const nz = $('.nz', sv), i = clamp(k, 0, PZ.N - 1), b = ls[i].getAttribute('d').match(/M([\d.]+) ([\d.]+)q[\d.]+ [\d.]+ ([\d.]+)/), dir = i % 2 ? 1 - f : f; nz.style.transform = `translate(${+b[1] + b[3] * (upto >= PZ.N ? .5 : dir)}px,${+b[2] - (upto >= PZ.N ? 10 : 2)}px)`;
}
/** Manda imprimir (o despegar) lo que falta para llegar a las ventas de ahora. */
function pieceRun(fresh) { const L = layersOf(M0); if (fresh) PZ.now = 0; PZ.goal = L.l.length; PZ.live = true; }
let capT = 0;
function pieceFrame(t, d) {
  const sv = $('#pieza'); if (!sv || !PZ.live || cur !== 0) return; const gap = PZ.goal - PZ.now;
  if (Math.abs(gap) < .001 || still()) { PZ.now = PZ.goal; PZ.live = false; PZ.old = layersOf(M0).l; paintPiece(sv, M0, PZ.now, PZ.sel); $('.nz', sv).style.opacity = PZ.goal >= PZ.N ? 0 : 1; return; }
  const v = Math.abs(gap) > 14 || PZ.fast ? 46 : 11; PZ.fast = v > 20; PZ.now += Math.sign(gap) * Math.min(Math.abs(gap), v * d); if (Math.abs(PZ.goal - PZ.now) < .001) PZ.fast = false;
  if (v < 20 && t - capT > 240) { capT = t; hap(gap > 0 ? 'capa' : 'tic'); } $('.nz', sv).style.opacity = 1; paintPiece(sv, M0, PZ.now, null);
}

// ---------------------------------------------------------------- el nombre escrito con hilo
const WORD = ['M38 14C24 8 16 16 16 32V100M2 54H34', 'M54 54V100', 'M78 8V84C78 95 84 101 92 99', 'M150 76A24 24 0 1 0 126 100A24 24 0 0 0 150 76M150 54V100', 'M172 100V54M172 74C172 60 180 53 190 53C200 53 206 60 206 74V100M206 74C206 60 214 53 224 53C234 53 240 60 240 74V100', 'M260 77H307C307 62 297 53 283.500 53A24 24 0 1 0 301 93', 'M328 100V54M328 74C328 60 337 53 347 53C358 53 365 60 365 74V100', 'M390 26V84C390 96 397 102 407 99M378 54H407'];
$('#word').innerHTML = `<g fill="none" stroke="#FF9F40" stroke-width="11" stroke-linecap="round" stroke-linejoin="round">${WORD.map(d => `<path d="${d}"/>`).join('')}</g><g fill="none" stroke="#FFD9AE" stroke-width="2.200" stroke-linecap="round" stroke-linejoin="round" opacity=".75" transform="translate(-1.600 -1.800)">${WORD.map(d => `<path d="${d}"/>`).join('')}</g><circle cx="54" cy="33" r="7" fill="#FF9F40"/>`;
const WP = $$('#word g:first-child path'), WH = $$('#word g:nth-child(2) path'), WL = WP.map(p => p.getTotalLength()), WT = sum(WL);
let WBOX = { x: 0, y: 0, w: 300 };
function measureWord() { const r = $('#word').getBoundingClientRect(), a = app.getBoundingClientRect(); WBOX = { x: r.left - a.left, y: r.top - a.top, w: r.width }; }
/** p: cuánto del nombre está escrito. El hilo baja tirante desde la punta hasta el carrete. */
function writeWord(p, slack = 0) {
  let left = p * WT, tip = null, dot = 0;
  WP.forEach((e, i) => { const n = clamp(left, 0, WL[i]); [e, WH[i]].forEach(q => { q.style.display = n > .5 ? '' : 'none'; q.style.strokeDasharray = `${n} ${WL[i] + 60}`; }); if (n > 0) tip = [e, n]; if (i === 1) dot = n / WL[1]; left -= WL[i]; });
  $('#word circle').style.transform = `scale(${dot})`; const f = $('#feed path'); if (!tip || p <= 0) { f.style.display = 'none'; return; }
  const q = tip[0].getPointAtLength(tip[1]), W = WBOX, k = W.w / 432, x = W.x + (q.x + 10) * k, y = W.y + (q.y + 10) * k, r = spool.s * .45, sx = spool.x + r * .3, sy = spool.y - r * .95; f.style.display = '';
  f.setAttribute('d', `M${x.toFixed(1)} ${y.toFixed(1)}Q${lerp(x, sx, .5) + slack} ${lerp(y, sy, .55)} ${sx.toFixed(1)} ${sy.toFixed(1)}`);
}
writeWord(0);
