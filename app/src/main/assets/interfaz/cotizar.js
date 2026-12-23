// Cotizar: el carrete es la perilla de la ganancia y las medidas son cintas que se jalan. Fórmulas de core/Pricing.kt.
const TP = 9; // píxeles por marca de la cinta
const FIELDS = {
  L: [['a', 'Largo', 'cm', 1, 120, 1], ['b', 'Ancho', 'cm', 1, 120, 1], ['k', 'Láser', 'min', 0, 600, 1], ['t', 'Trabajo', 'min', 0, 240, 1]],
  R: [['g', 'Resina', 'ml', 5, 1500, 5], ['h', 'Impresora', 'h', 0, 72, .5], ['t', 'Trabajo', 'min', 0, 240, 1]],
  F: [['g', 'Filamento', 'g', 5, 2000, 5], ['h', 'Impresora', 'h', 0, 96, .5], ['t', 'Trabajo', 'min', 0, 240, 1]],
  P: [['a', 'Largo', 'cm', 1, 300, 1], ['b', 'Ancho', 'cm', 1, 120, 1], ['t', 'Trabajo', 'min', 0, 240, 1]],
};
const QU = {
  p: 'L', mar: 40, n: 1, v: { L: { a: 20, b: 20, k: 10, t: 5 }, R: { g: 30, h: 2, t: 10 }, F: { g: 50, h: 3, t: 5 }, P: { a: 30, b: 20, t: 10 } },
  angle(m = this.mar) { return (135 + 270 * m / 80) * Math.PI / 180; },
  /** Costo por pieza, separado en material, máquina y trabajo. En pesos; se redondea al centavo como en la app. */
  parts() {
    const r = D.rate, v = this.v[this.p], w = v.t * r.trabajo_min;
    if (this.p === 'L') return [v.a * v.b * r.laser_material_cm2 * (1 + r.laser_merma / 100), v.k * r.laser_min, w];
    if (this.p === 'R') return [v.g * r.resina_ml * (1 + r.resina_fallas / 100) + r.resina_consumibles, v.h * r.resina_hora, w];
    if (this.p === 'F') return [v.g * r.filamento_gr * (1 + r.filamento_fallas / 100), v.h * r.filamento_hora, w];
    return [v.a * v.b * (1 + r.plotter_merma / 100) * r.vinilo_cm2 + v.a * v.b * r.transfer_cm2, 0, w];
  },
  price() { const c = Math.round(sum(this.parts()) * 100), p = Math.round(c / (1 - this.mar / 100)); return { cost: c / 100, each: p / 100, total: p * this.n / 100, gain: (p - c) / 100 }; },
  cols() { const c = P4[this.p].hex; return ['#8CA6B1', mix(c, '#0E171C', .42), prefs.tema === 'dia' ? '#5B7480' : '#E3ECEF', c]; },
  bands() { const q = this.parts(), c = this.cols(), g = this.price().gain, all = sum(q) + g || 1; return [...q, g].map((x, i) => ({ v: x / all + 1e-4, c: rgb(c[i]) })); },
};
// Las últimas medidas se quedan puestas para la próxima vez.
QU.mar = clamp(Math.round(D.rate.margen), 0, 80); if (prefs.qu) { QU.p = P4[prefs.qu.p] ? prefs.qu.p : 'L'; PK.forEach(k => Object.assign(QU.v[k], (prefs.qu.v || {})[k])); }
let quT = 0; const keepQu = () => { clearTimeout(quT); quT = setTimeout(() => { prefs.qu = { p: QU.p, v: QU.v }; savePrefs(); }, 600); };
const mix = (a, b, t) => '#' + rgb(a).map((x, i) => Math.round(lerp(x, rgb(b)[i], t)).toString(16).padStart(2, '0')).join('');
/** Tinta que se lee sobre un color cualquiera. */
const inkOn = h => { const [r, g, b] = rgb(h).map(v => { v /= 255; return v <= .03928 ? v / 12.92 : ((v + .055) / 1.055) ** 2.4; }); return .2126 * r + .7152 * g + .0722 * b > .18 ? '#0E171C' : '#fff'; };
$('#p-cotizar').innerHTML = `<div class="in" id="cot"><div id="spot-cot" role="slider" tabindex="0" aria-label="Ganancia" aria-valuemin="0" aria-valuemax="80" data-knob><div id="hubtx"><b class="show num" id="cq-each"></b><span class="small mist">cada una</span></div></div>
  <div id="cq-mar">${ib('minus', 'mar:-1', 'Menos ganancia')}<b class="num"><span id="cq-m"></span><span class="small mist">ganancia</span></b>${ib('plus', 'mar:1', 'Más ganancia')}</div>
  <div id="cq-leg"></div><div class="seg4" id="cq-seg" role="tablist" aria-label="Máquina">${PK.map(k => `<button type="button" role="tab" class="press" style="--c:var(${P4[k].c})" data-a="proc:${k}">${P4[k].n}</button>`).join('')}</div>
  <div id="cq-tapes"></div><div id="cq-go">${ib('chat', 'quote', 'Mandar cotización', 'style="background:var(--surf2);color:var(--ink);width:56px;height:56px;border-radius:18px"')}<button type="button" class="b pri big grow" style="height:56px;border-radius:18px" data-a="neworder"><span>Crear pedido</span><b class="num" id="cq-tot"></b></button></div></div>`;
const tape = ([k, n, u, a, b, s], v) => `<div class="tape" data-key="tp-${k}"><span class="tn">${n}</span><div class="tt" data-tape="${k}" role="slider" tabindex="0" aria-label="${n}" aria-valuemin="${a}" aria-valuemax="${b}" aria-valuenow="${v}"><div style="width:${(b - a) / s * TP}px"></div></div><button type="button" class="tv num press" data-a="key:${k}" aria-label="Escribir ${n}"><b id="tv-${k}">${mil(v)}</b>${u ? `<span class="mist">${u}</span>` : ''}</button></div>`;
const PCS = ['n', 'Piezas', '', 1, 2000, 1], fieldsOf = () => [...FIELDS[QU.p], PCS], valOf = k => k === 'n' ? QU.n : QU.v[QU.p][k];
/** Una cinta: se jala con el dedo y cada marca que pasa da un tic. */
function bindTape(t, { a, b, s, get, set }) {
  const at = v => (v - a) / s * TP; t._put = v => { t._ok = 0; t.scrollLeft = at(v); t.setAttribute('aria-valuenow', v); clearTimeout(t._t); t._t = setTimeout(() => { t._ok = 1; }, 90); }; t._put(get());
  t.addEventListener('scroll', () => { if (!t._ok) return; const v = clamp(+(a + Math.round(t.scrollLeft / TP) * s).toFixed(2), a, b); if (v === get()) return; t.setAttribute('aria-valuenow', v); hap('tic'); set(v); }, { passive: true });
  t.addEventListener('keydown', e => { const d = { ArrowRight: 1, ArrowUp: 1, ArrowLeft: -1, ArrowDown: -1, PageUp: 10, PageDown: -10 }[e.key]; if (!d) return; e.preventDefault(); const v = clamp(get() + d * s, a, b); hap('tic'); set(v); t._put(v); });
}
function renderTapes(animate) {
  const box = $('#cq-tapes'); box.innerHTML = fieldsOf().map(f => tape(f, valOf(f[0]))).join('');
  fieldsOf().forEach(([k, , , a, b, s]) => bindTape($(`[data-tape="${k}"]`, box), { a, b, s, get: () => valOf(k), set: v => setVal(k, v, true) })); if (animate) stagger([...box.children], 12);
}
function setVal(k, v, fromTape) { if (k === 'n') QU.n = v; else QU.v[QU.p][k] = v; $('#tv-' + k).textContent = mil(v); if (!fromTape) { $(`#cq-tapes [data-tape="${k}"]`)._put(v); hap('tic'); } price(); }
function setMar(m, quiet) { m = clamp(Math.round(m), 0, 80); if (m === QU.mar) return; QU.mar = m; if (!quiet) hap(m % 10 ? 'tic' : 'tac'); price(); }
function price() {
  keepQu();
  const q = QU.price(), p = QU.parts(), c = QU.cols(), e = $('#cq-each'), s = peso(q.each); e.textContent = s; e.style.fontSize = (s.length > 8 ? 19 : s.length > 6 ? 23 : 28) * (spool.small ? .66 : 1) + 'px';
  $('#cq-m').textContent = QU.mar + ' %'; $('#cq-tot').textContent = peso(q.total); $('#spot-cot').setAttribute('aria-valuenow', QU.mar); $('#spot-cot').setAttribute('aria-valuetext', `${QU.mar} por ciento, ${s} cada una`);
  $('#cq-leg').innerHTML = [['Material', p[0]], ['Máquina', p[1]], ['Trabajo', p[2]], ['Ganas', q.gain]].map(([n, v], i) => `<span><i style="background:${c[i]}"></i>${n}<b class="num">${peso(Math.round(v))}</b></span>`).join('');
}
function renderCot() { $$('#cq-seg button').forEach(b => b.setAttribute('aria-selected', b.dataset.a === 'proc:' + QU.p)); if ($('#cq-tapes').dataset.p !== QU.p) { $('#cq-tapes').dataset.p = QU.p; renderTapes(); } price(); }
function proc(k) { if (k === QU.p) return; hap('tac'); const was = PK.indexOf(QU.p); QU.p = k; $('#cq-tapes').dataset.p = k; $$('#cq-seg button').forEach(b => b.setAttribute('aria-selected', b.dataset.a === 'proc:' + k)); renderTapes(true); price(); measure(); kick(PK.indexOf(k) > was ? 5 : -5); }
