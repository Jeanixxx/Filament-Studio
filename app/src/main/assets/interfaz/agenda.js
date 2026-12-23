// La agenda de entregas: Semana, Mes y la cola de cada máquina.
const CAL = window.CAL = {
  view: 'semana', day: HOY,
  html() {
    const v = this.view, V = ['semana', 'mes', 'cola'], n = V.indexOf(v), a = monday(this.day), b = add(a, 6), now = v === 'cola' || (v === 'semana' ? a === monday(HOY) : this.day.slice(0, 7) === M0);
    const title = v === 'semana' ? `${dnum(a)}${mon(a) === mon(b) ? '' : ' ' + MA(mon(a))} – ${dnum(b)} ${MA(mon(b))}` : cap(MN[mon(this.day)]) + (this.day.slice(0, 4) === HOY.slice(0, 4) ? '' : ' ' + this.day.slice(0, 4)), what = v === 'semana' ? 'semana' : 'mes';
    return `<div class="calhead"><div style="display:flex;gap:8px;padding:12px 20px 0"><div class="seg" role="tablist" aria-label="Vista"><i style="transform:translateX(${n * 100}%)"></i>${[['semana', 'Semana'], ['mes', 'Mes'], ['cola', 'Máquinas']].map(([k, t]) => `<button type="button" role="tab" aria-selected="${v === k}" data-a="view:${k}">${t}</button>`).join('')}</div><button type="button" class="b ghost" style="height:48px;border-radius:17px;${now ? 'opacity:.45' : ''}" data-a="hoy">Hoy</button></div>
      ${v === 'cola' ? '<div style="height:12px"></div>' : `<div class="when"><button type="button" class="ib press" data-a="step:-1" data-dwell="-1" aria-label="${what} anterior">${icon('back', 26, 2.1)}</button><h1 id="cal-title" aria-live="polite">${title}</h1><button type="button" class="ib press" data-a="step:1" data-dwell="1" aria-label="${what} siguiente">${icon('chev', 26, 2.1)}</button></div>`}</div><div id="cal-view">${this[v]()}</div>`;
  },
  semana() {
    const a = monday(this.day);
    return `<div class="week">${DL.map((L, n) => { const d = add(a, n), l = onDay(d); return `<div class="wd ${d === HOY ? 'hoy' : ''}" data-drop="day:${d}"><button type="button" class="press" data-a="month:${d}" aria-label="${longDay(d)}, ${l.length === 1 ? '1 entrega' : l.length + ' entregas'}">${L}<b class="num">${dnum(d)}</b></button>${l.map(o => `<button type="button" lang="es" class="wc press ${o.st === 3 ? 'done' : ''}" style="--c:${col(o.p)}" data-key="${o.id}" data-drag="${o.id}" data-a="item:${o.id}" aria-label="${esc(o.t)}, ${ST[o.st]}">${stack(o, 20, 18)}<span>${esc(o.t)}</span></button>`).join('')}</div>`; }).join('')}</div>${this.later()}`;
  },
  later() { const b = add(monday(this.day), 6), l = open().filter(o => o.day > b).slice(0, 5), z = open().filter(o => !o.day); return l.length || z.length ? `<div class="pad">${l.length ? group('Después') + l.map(o => orow(o)).join('') : ''}${z.length ? group('Sin día') + z.map(o => orow(o)).join('') : ''}</div>` : ''; },
  mes() {
    const y = this.day.slice(0, 7), first = y + '-01', lead = (dow(first) + 6) % 7, n = new Date(Date.UTC(+y.slice(0, 4), +y.slice(5), 0)).getUTCDate(), dd = [...Array(n)].map((_, k) => `${y}-${String(k + 1).padStart(2, '0')}`), busy = dd.filter(d => onDay(d).some(o => o.st < 3));
    return `<div class="month">${DL.map(l => `<span>${l}</span>`).join('')}${'<i></i>'.repeat(lead)}${dd.map(d => { const l = onDay(d), late = l.some(isLate); return `<button type="button" class="md ${late ? 'lateday' : ''} ${d === HOY ? 'hoy' : ''}" data-drop="day:${d}" data-day="${d}" data-a="peek:${d}" aria-label="${longDay(d)}, ${l.length === 1 ? '1 entrega' : l.length + ' entregas'}">${dnum(d)}<i>${l.slice(0, 3).map(o => `<u style="background:${o.st === 3 ? 'var(--edge)' : col(o.p)}"></u>`).join('')}</i></button>`; }).join('')}</div>
      <div class="pad" style="padding-top:8px">${busy.map(d => `<section class="cd ${d === HOY ? 'hoy' : ''}" data-key="cd-${d}" id="cd-${d}"><span class="cdn" style="${d < HOY ? 'color:var(--bad)' : ''}">${DN[dow(d)].slice(0, 3)}<b class="num">${dnum(d)}</b></span><div class="grow">${onDay(d).filter(o => o.st < 3).map(o => orow(o, due(o) ? peso(due(o)) : `<span style="color:var(--ok)">${icon('check', 17, 2.6)}</span>`)).join('')}</div></section>`).join('') || '<p class="none show">Libre.</p>'}</div>`;
  },
  /** La cola: un hilo por máquina, cada trabajo tan largo como sus horas. */
  cola() {
    const top = Math.max(1, ...PK.map(k => sum(D.queue[k].map(get).filter(o => o && o.st < 2), o => o.hrs)));
    return `<div class="pad" style="display:flex;flex-direction:column;gap:10px">${PK.map(k => { const q = D.queue[k].map(get).filter(o => o && o.st < 2), h = sum(q, o => o.hrs); return `<section class="lane" style="--c:${col(k)}" data-key="lane-${k}"><h2><span class="grow">${P4[k].n}</span><span class="mist num">${q.length ? h ? mil(h) + ' h' : q.length + ' en cola' : 'Libre'}</span></h2><div class="q hs">${q.map((o, i) => `<button type="button" class="qi press" style="width:max(158px, calc((100% - 30px) * ${(o.hrs / top).toFixed(3)}))" data-key="${o.id}" data-drag="${o.id}" data-drop="q:${k}|${i}" data-a="item:${o.id}" aria-label="${esc(o.t)}, lugar ${i + 1} en ${P4[k].n}"><b>${esc(o.t)}</b><small class="num">${o.hrs ? mil(o.hrs) + ' h · ' : ''}${rel(o.day)}</small></button>`).join('')}<span class="qe" data-drop="q:${k}|99"></span></div></section>`; }).join('')}</div>`;
  },
  peek(d) { const l = onDay(d); return `<b>${cap(DN[dow(d)])} ${dnum(d)}</b>${l.map(o => `<span class="fl" style="${o.st === 3 ? 'opacity:.6' : ''}"><span class="cut">${esc(o.t)}</span><span class="num">${due(o) ? peso(due(o)) : ''}</span></span>`).join('') || 'Libre'}`; },
  show(change, { origin, dir, back } = {}) {
    const o = origin && origin.getBoundingClientRect(); change(); $('#pes-age').scrollTop = 0; renderTab('age'); const v = $('#cal-view'); if (!v || still()) return;
    if (o) { const r = v.getBoundingClientRect(); v.style.transformOrigin = `${o.left + o.width / 2 - r.left}px ${o.top + o.height / 2 - r.top}px`; anim(v, [{ opacity: 0, transform: 'scale(.86)' }, { opacity: 1, transform: 'none' }], 340); }
    else if (back) { v.style.transformOrigin = '50% 30%'; anim(v, [{ opacity: 0, transform: 'scale(1.08)' }, { opacity: 1, transform: 'none' }], 300); }
    else if (dir) { anim(v, [{ opacity: 0, transform: `translateX(${dir * 44}px)` }, { opacity: 1, transform: 'none' }], 280); anim($('#cal-title'), [{ opacity: 0, transform: `translateX(${dir * 16}px)` }, { opacity: 1, transform: 'none' }], 280); }
  },
  setView(k) { if (k === this.view) return; const O = ['semana', 'mes', 'cola'], a = O.indexOf(this.view), b = O.indexOf(k); hap('tac'); this.show(() => { this.view = k; }, k === 'semana' ? { origin: $(`[data-day="${this.day}"]`) || $('.seg', peB('age')) } : k === 'mes' && a === 0 ? { back: true } : { dir: b > a ? 1 : -1 }); anim($('.seg i', peB('age')), [{ transform: `translateX(${a * 100}%)` }, { transform: `translateX(${b * 100}%)` }], 340, SPRING); },
  step(n) { hap('tac'); this.show(() => { if (this.view === 'semana') this.day = add(this.day, 7 * n); else { const m = shiftM(this.day.slice(0, 7), n); this.day = m === M0 ? HOY : m + '-01'; } }, { dir: n }); },
  today() { if (this.day === HOY || this.view === 'cola') return; const d = this.day > HOY ? -1 : 1; hap('tac'); this.show(() => { this.day = HOY; }, { dir: d }); },
};
/** Cambiar la entrega de un pedido. */
function moveDay(id, day) { const o = get(id); if (!o || o.day === day) { hap('sale'); return; } act(`${cap(rel(day))}: ${o.t}`, () => { o.day = day; }, { key: id }); }
function moveQueue(id, k, i) { const o = get(id), q = D.queue[k], a = q.indexOf(id); if (o.p !== k || a < 0) return false; const t = i > 90 ? q.length - 1 : i; if (t === a) return false; act(t ? `Lugar ${t + 1}: ${o.t}` : `Va primero: ${o.t}`, () => { const l = D.queue[k]; l.splice(l.indexOf(id), 1); l.splice(t, 0, id); }, { key: id }); return true; }
