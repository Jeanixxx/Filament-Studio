// Hoy, Pedidos (lista, tablero, clientes) y Dinero. La agenda vive en agenda.js y las secciones del Taller en taller.js.
const btn = (t, a, k = 'ghost', x = '') => `<button type="button" class="b ${k}" data-a="${a}" ${x}>${t}</button>`;
const ib = (ic, a, n, x = '') => `<button type="button" class="ib press" data-a="${a}" aria-label="${n}" ${x}>${icon(ic, 24, 2.1)}</button>`;
const ck = (a, name, col = '--fill') => `<button type="button" class="ck" role="checkbox" aria-checked="false" aria-label="${esc(name)}" data-a="${a}"><span style="border-color:var(${col})">${icon('check', 18, 2.8)}</span></button>`;
const sw = (id, on, name) => `<button type="button" class="sw" role="switch" aria-checked="${!!on}" aria-label="${name}" data-a="sw:${id}"><i></i></button>`;
const group = (t, n = '', bad) => `<div class="group ${bad ? 'badg' : ''}" data-key="g-${esc(t)}"><h2>${t}</h2><span class="small mist num">${n}</span></div>`;
const chips = (l, on, a) => `<div class="chips hs">${l.map(([k, t]) => `<button type="button" class="chip" aria-pressed="${k === on}" data-a="${a}:${k}"><span>${t}</span></button>`).join('')}</div>`;
const col = p => `var(${P4[p].c})`;
const NEXT = ['Empezar', 'Está listo', 'Entregar'];
const foldbox = (k, t, n, html) => `<div class="${PE.fold[k] ? 'open' : ''}" data-key="f-${k}"><button type="button" class="foldrow press" data-a="foldbox:${k}" aria-expanded="${!!PE.fold[k]}">${t} <span class="num">${n}</span><span class="chev">${icon('chev', 20)}</span></button><div class="fold"><div>${html}</div></div></div>`;

/** Un pedido en renglón: sus capas, qué es, de quién y cuánto falta por cobrar. */
const orow = (o, right, sub) => `<button type="button" class="row press" data-key="${o.id}" data-drag="${o.id}" data-a="item:${o.id}" aria-label="${esc(o.t)}, ${esc(cli(o.c).n)}, ${ST[o.st]}, ${rel(o.day)}">${stack(o)}<span class="mid"><b class="cut">${esc(o.t)}</b><span class="small mist cut">${esc(sub || cli(o.c).n)}</span></span><span class="end num">${right !== undefined ? right : `<span style="color:var(${isLate(o) ? '--bad' : '--ink'})">${rel(o.day)}</span>${due(o) > 0 ? `<span class="small mist">${peso(due(o))}</span>` : `<span class="small" style="color:var(--ok)">${icon('check', 16, 2.6)}</span>`}`}</span></button>`;

// ---------------------------------------------------------------- Hoy
const HO = { sel: null };
const today = () => open().filter(o => o.day && o.day <= add(HOY, 1));
$('#p-hoy').innerHTML = `<div class="scroll" id="hoy-s"><div class="in">
  <div class="pad"><p class="mist" style="font-size:15px;line-height:20px">${cap(DN[dow(HOY)])} ${dnum(HOY)}</p><h1 class="show" id="hoy-h" style="font-size:30px;line-height:40px;margin-top:6px"></h1><div id="hoy-say" style="margin-top:12px"></div></div>
  <div id="hoy-pz"><div id="pzbox" data-pz></div><div id="pzside"><p class="show num" id="pz-n"></p><p class="small mist num" id="pz-g"></p><div id="pz-who" aria-live="polite"></div>
    <button type="button" class="stat press" data-a="go:dinero"><span class="small mist">Por cobrar</span><b class="num" id="st-due"></b></button><button type="button" class="stat press" data-a="go:dinero"><span class="small mist">Ganancia</span><b class="num" id="st-net"></b></button></div></div>
  <div class="cards hs" id="cards"></div>
  <div class="pad" id="tiles"></div></div></div>`;
function buildPiece() { const b = $('#pzbox'); b.innerHTML = pieceSVG(M0, Math.round(b.clientWidth || 240), Math.round(b.clientHeight || 260), 'pieza'); PZ.old = PZ.old || layersOf(M0).l; paintPiece($('#pieza'), M0, PZ.now, PZ.sel); PZ.live = true; }
function pick(id) {
  PZ.sel = id; const o = id && get(id), w = $('#pz-who'); paintPiece($('#pieza'), M0, PZ.now, id); $('#pzside').classList.toggle('who', !!o);
  w.innerHTML = o ? `<button type="button" class="press" data-a="item:${o.id}"><i style="background:${col(o.p)}"></i><b>${esc(o.t)}</b><span class="mist num">${peso(o.total)}</span></button>` : '';
}
function renderHoy(animate) {
  const L = layersOf(M0), m = month(M0), out = onDay(HOY).filter(o => o.st < 3).length, td = todo().length, box = $('#hoy-say');
  $('#hoy-h').textContent = out ? out === 1 ? 'Hoy sale 1' : `Hoy salen ${out}` : 'Hoy no sale nada';
  if (box.dataset.v !== String(td)) { box.dataset.v = td; box.innerHTML = td ? btn(`Despachar ${td}`, 'lead', 'pri') : `<p class="mist" style="line-height:44px">Todo despachado.</p>`; if (animate) anim(box, [{ opacity: 0, transform: 'translateY(6px)' }, { opacity: 1, transform: 'none' }], 260); }
  countTo($('#pz-n'), L.pct, v => v + ' %'); $('#pz-g').textContent = `de ${peso(L.goal)}`; countTo($('#st-due'), sum(D.orders, due)); countTo($('#st-net'), m.in - m.out); if (PZ.sel && !get(PZ.sel)) pick(null); pieceRun();
  const list = today(), cards = $('#cards'), keep = cards.scrollLeft;
  flip(cards, () => {
    cards.innerHTML = list.map(o => `<article class="card" data-key="${o.id}" style="--c:${col(o.p)}"><button type="button" class="ctop press" data-a="item:${o.id}" data-drag="${o.id}">${stack(o, 34, 44)}<span class="grow"><b class="cut">${esc(o.t)}</b><span class="small mist cut">${esc(cli(o.c).n)}</span></span></button><div class="cbot">${btn(NEXT[o.st], 'next:' + o.id, 'pri')}<span class="small num" style="color:var(${isLate(o) ? '--bad' : '--mist'})">${o.day === HOY ? due(o) > 0 ? 'Debe ' + peso(due(o)) : 'Pagado' : cap(rel(o.day))}</span></div></article>`).join('') || `<article class="card" style="width:100%;justify-content:center"><span class="show" style="font-size:22px;line-height:30px">Nada por entregar.</span></article>`;
    cards.scrollLeft = keep;
  }, animate);
  const wr = dueLeads(), pub = pubToday(), rm = rems().filter(r => r.day <= HOY), more = rems().filter(r => r.day > HOY);
  flip($('#tiles'), () => {
    $('#tiles').innerHTML = `${wr.length ? `<button type="button" class="tile press line" data-key="t-wr" data-a="room:seg">${icon('chat', 24)}<b class="grow">Escribir a ${wr.length}</b><span class="small mist cut" style="max-width:44%">${esc(wr[0].n)}</span></button>` : ''}
      ${pub.map(p => `<div class="tile line" data-key="${p.id}">${icon('heart', 24)}<button type="button" class="tt1 grow press" data-a="ed:${p.id}"><b class="cut">${esc(p.t)}</b></button>${ck('post:' + p.id, 'Ya publiqué: ' + p.t)}</div>`).join('')}
      ${rm.map(r => `<div class="tile line" data-key="${r.id}" data-drag="${r.id}">${icon('bell', 24)}<button type="button" class="tt1 grow press" data-a="ed:${r.id}"><b class="cut">${esc(r.t)}</b></button>${ck('rem:' + r.id, 'Hecho: ' + r.t)}</div>`).join('')}
      ${D.aurora.map(x => `<div class="tile line" data-key="${x.id}"><i class="aur" aria-hidden="true"></i><span class="grow"><span class="small mist">Aurora anotó</span><b class="cut" style="display:block">${esc(x.t)}</b></span>${btn('Deshacer', 'unaur:' + x.id, 'text')}</div>`).join('')}
      <button type="button" class="foldrow press" style="margin:0;color:var(--accent)" data-key="t-new" data-a="newrem">${icon('plus', 22)}Recordatorio</button>${more.length ? foldbox('later', 'Más adelante', more.length, more.map(r => `<button type="button" class="row press" data-key="${r.id}" data-drag="${r.id}" data-a="ed:${r.id}"><span class="mid"><b class="cut">${esc(r.t)}</b>${r.rep ? `<span class="small mist">${r.rep}</span>` : ''}</span><span class="end">${rel(r.day)}</span></button>`).join('')) : ''}`;
  }, animate);
}

// ---------------------------------------------------------------- Pedidos
$('#p-pedidos').innerHTML = `<div id="perail"><div id="petop"><div class="tabs" role="tablist" aria-label="Vistas de Pedidos">${SUB.map((k, i) => `<button type="button" role="tab" class="press" aria-selected="false" data-a="tab:${k}">${SUBN[i]}</button>`).join('')}<i id="tabline"></i></div></div></div>${SUB.map((k, i) => `<section class="page sub" id="pe-${k}" aria-label="${SUBN[i]}"><div class="scroll" id="pes-${k}"><div class="in" id="peb-${k}"></div></div></section>`).join('')}`;
const VIEW = {
  lis() {
    const q = PE.q.trim().toLowerCase(), hit = o => !q || (o.t + ' ' + cli(o.c).n + ' ' + P4[o.p].n).toLowerCase().includes(q), l = open().filter(o => hit(o) && (PE.f === 'abiertos' || o.p === PE.f)), done = D.orders.filter(o => o.st === 3 && hit(o) && (PE.f === 'abiertos' || o.p === PE.f)).sort((a, b) => (b.day || b.made).localeCompare(a.day || a.made));
    const wk = add(monday(HOY), 6), G = [['Atrasado', l.filter(isLate), true], ['Hoy', l.filter(o => o.day === HOY)], ['Esta semana', l.filter(o => o.day > HOY && o.day <= wk)], ['Después', l.filter(o => o.day > wk)], ['Sin día', l.filter(o => !o.day)]];
    return `<div class="findbar ${PE.find ? 'on' : ''}"><div class="grow">${PE.find ? `<label class="sr" for="find">Buscar</label><input id="find" type="search" placeholder="Cliente o pedido" value="${esc(PE.q)}" enterkeyhint="search">` : chips([['abiertos', 'Todos'], ...PK.map(k => [k, `<i class="dotp" style="background:${col(k)}"></i>${P4[k].n}`])], PE.f, 'filter')}</div>${ib(PE.find ? 'x' : 'find', 'find', PE.find ? 'Cerrar búsqueda' : 'Buscar')}</div>
      <div class="pad">${G.filter(g => g[1].length).map(([t, x, b]) => group(t, peso(sum(x, due)), b) + x.map(o => orow(o)).join('')).join('') || `<p class="none show">${D.orders.length ? 'Nada por aquí.' : 'Tu primer pedido sale de Cotizar.'}</p>`}${done.length ? foldbox('done', 'Entregados', done.length, done.slice(0, 80).map(o => orow(o)).join('')) : ''}</div>`;
  },
  tab() {
    return `<div class="board">${ST.map((t, i) => { const l = D.orders.filter(o => o.st === i).sort(i === 3 ? (a, b) => (b.day || b.made).localeCompare(a.day || a.made) : byDay).slice(0, i === 3 ? 6 : 60); return `<div class="bc" data-drop="st:${i}"><h2>${t}</h2>${l.map(o => `<button type="button" class="bcard press" style="--c:${col(o.p)}" data-key="${o.id}" data-drag="${o.id}" data-a="item:${o.id}" aria-label="${esc(o.t)}, ${ST[i]}"><b lang="es">${esc(o.t)}</b><small class="num" style="${isLate(o) ? 'color:var(--bad)' : ''}">${rel(o.day)}</small></button>`).join('')}</div>`; }).join('')}</div>`;
  },
  age: () => CAL.html(),
  cli() {
    const q = lower(PE.find ? PE.q : ''), l = D.clients.filter(c => !q || lower(c.n).includes(q)).map(c => { const o = D.orders.filter(x => x.c === c.id); return { c, n: o.length, buy: sum(o, x => x.total), due: sum(o, due), o: o.some(x => x.st < 3) }; }).sort((a, b) => b.due - a.due || b.buy - a.buy);
    const r = ({ c, n, buy, due: d }) => `<button type="button" class="row press" data-key="${c.id}" data-drag="${c.id}" data-a="client:${c.id}" aria-label="${esc(c.n)}, compró ${peso(buy)}${d ? ', debe ' + peso(d) : ''}"><span class="ava show" aria-hidden="true">${esc(c.n[0])}</span><span class="mid"><b class="cut">${esc(c.n)}</b><span class="small mist num">${n === 1 ? '1 pedido' : n + ' pedidos'}, ${peso(buy)}</span></span>${d ? `<span class="end num" style="font-size:16px;color:var(${D.orders.some(o => o.c === c.id && owes(o) > 30) ? '--bad' : '--ink'})">${peso(d)}</span>` : ''}</button>`, A = l.filter(x => x.due), B = l.filter(x => !x.due);
    return `<div class="findbar ${PE.find ? 'on' : ''}"><div class="grow">${PE.find ? `<label class="sr" for="findc">Buscar</label><input id="findc" type="search" placeholder="Cliente" value="${esc(PE.q)}" enterkeyhint="search">` : `<span class="mist" style="padding-left:20px">${D.clients.length === 1 ? '1 cliente' : D.clients.length + ' clientes'}</span>`}</div>${ib(PE.find ? 'x' : 'find', 'find', PE.find ? 'Cerrar búsqueda' : 'Buscar')}</div><div class="pad">${A.length ? group('Deben', peso(sum(A, x => x.due))) + A.map(r).join('') : ''}${B.length ? group('Al día') + B.map(r).join('') : ''}</div>`;
  },
};
const peB = k => $('#peb-' + k), peS = () => $('#pes-' + PE.tab);
function renderTab(k, animate) { const b = peB(k); flip(b, () => { b.innerHTML = VIEW[k](); }, animate && cur === 1 && PE.tab === k); }
function renderPedidos(animate) { SUB.forEach(k => renderTab(k, animate)); }

// ---------------------------------------------------------------- Dinero: el mes en hilos, cada uno tan largo como su monto
let MES = M0;
const strand = (v, max, c, thin) => `<svg class="str" height="${thin ? 9 : 14}" aria-hidden="true"><path pathLength="1" d="" data-k="${(v / Math.max(1, max)).toFixed(4)}" stroke="${c}" stroke-width="${thin ? 5 : 10}"/></svg>`;
/** Los hilos crecen desde donde estaban. */
const STR = {};
function strands(root, animate) { $$('.str', root).forEach((s, i) => { const p = s.firstElementChild, w = s.clientWidth || 200, h = +s.getAttribute('height'), k = +p.dataset.k, id = root.id + i, a = STR[id] ?? 0; STR[id] = k; const y = h / 2, x = r => h / 2 + Math.max(.01, r) * (w - h), d = r => `M${h / 2} ${y}H${x(r).toFixed(1)}`; p.setAttribute('d', d(k)); if (animate !== false && !still() && a !== k) { const t0 = performance.now(), f = t => { const q = clamp((t - t0) / 560), e = 1 - Math.pow(1 - q, 3); p.setAttribute('d', d(lerp(a, k, e))); if (q < 1) requestAnimationFrame(f); }; f(t0); } }); }
$('#p-dinero').innerHTML = `<div class="scroll" id="din-s"><div class="in" id="din"></div></div>`;
const shiftM = (m, n) => { const x = dt(m + '-01'); x.setUTCMonth(x.getUTCMonth() + n); return iso(x).slice(0, 7); };
const monthbar = a => `<div class="when">${MES > firstM() ? ib('back', a + ':-1', 'Mes anterior') : '<span class="ib"></span>'}<h1 aria-live="polite">${cap(MN[mon(MES + '-01')])}${MES.slice(0, 4) === HOY.slice(0, 4) ? '' : ' ' + MES.slice(0, 4)}</h1>${MES < M0 ? ib('chev', a + ':1', 'Mes siguiente') : '<span class="ib"></span>'}</div>`;
/** Los fijos que este mes todavía no se registran. */
const fixedLeft = () => { const has = new Set(D.spend.filter(g => g.day.startsWith(M0)).map(g => lower(g.t))); return D.fixed.filter(f => !has.has(lower(f.t))); };
function renderDinero(animate) {
  const m = month(MES), now = MES === M0, root = $('#din'), net = m.in - m.out, mx = Math.max(m.in, m.out), bm = Math.max(...PK.map(k => m.by[k][0])), owe = now ? D.orders.filter(o => due(o) > 0).sort((a, b) => owes(b) - owes(a) || byDay(a, b)) : [], sp = D.spend.filter(g => g.day.startsWith(MES)).sort((a, b) => b.day.localeCompare(a.day)), fx = now ? fixedLeft() : [];
  const org = {}; m.list.forEach(o => { const k = o.org || 'Sin decir'; org[k] = (org[k] || 0) + o.total; }); const ol = Object.entries(org).sort((a, b) => b[1] - a[1]), tot = sum(ol, x => x[1]) || 1, was = $('#net', root) && $('#net', root)._v;
  flip(root, () => {
    root.innerHTML = `${monthbar('mes')}<div class="pad"><p class="show num" id="net" style="font-size:50px;line-height:62px;text-align:center"></p>
      <div class="two"><div>${strand(m.in, mx, '#FF9F40')}<span class="small mist">Entró</span><b class="num">${peso(m.in)}</b></div><div>${strand(m.out, mx, 'var(--edge)')}<span class="small mist">Salió</span><b class="num">${peso(m.out)}</b></div></div>
      <div class="tile bym">${PK.map(k => `<div><span class="grow">${P4[k].n}</span><b class="num">${peso(m.by[k][0])}</b>${strand(m.by[k][0], bm, col(k))}<span class="small mist num">gana ${peso(m.by[k][1])}</span></div>`).join('')}</div>
      ${owe.length ? group('Por cobrar', peso(sum(owe, due))) + owe.map(o => `<div class="row" data-key="${o.id}">${ck('paid:' + o.id, 'Ya pagó ' + cli(o.c).n)}<button type="button" class="mid press" data-a="item:${o.id}"><b class="cut">${esc(cli(o.c).n)}</b><span class="small mist cut">${esc(o.t)}</span></button><span class="end num"><span>${peso(due(o))}</span>${owes(o) ? `<span class="small" style="color:var(${owes(o) > 30 ? '--bad' : '--mist'})">${owes(o)} días</span>` : ''}</span></div>`).join('') : ''}
      <div class="group" data-key="g-gastos"><h2>Gastos</h2>${now ? `<span style="display:flex;gap:8px">${btn('Fijos', 'fixeds', 'text')}${btn(icon('plus', 20) + 'Gasto', 'spend', 'soft sm')}</span>` : `<span class="small mist num">${peso(m.out)}</span>`}</div>
      ${fx.length ? `<button type="button" class="late press" data-key="fixed" data-a="fixed">${icon('rep', 20)}<span class="grow cut">${fx.map(f => esc(f.t)).join(', ')}</span><b class="num">${peso(sum(fx, f => f.a))}</b>${icon('plus', 22, 2.2)}</button>` : ''}
      ${sp.map(g => `<button type="button" class="row press" data-key="${g.id}" data-drag="${g.id}" data-a="ed:${g.id}"><span class="mid"><b class="cut">${esc(g.t)}</b><span class="small mist">${esc(g.k)}</span></span><span class="end num"><span>${peso(g.a)}</span><span class="small mist">${rel(g.day)}</span></span></button>`).join('')}
      ${ol.length ? foldbox('org', 'De dónde llegan', '', ol.map(([k, v]) => `<div class="orgr"><span class="grow">${esc(k)}</span>${strand(v, ol[0][1], 'var(--mist)', true)}<span class="num mist">${Math.round(v / tot * 100)} %</span></div>`).join('')) : ''}</div>`;
    const n = $('#net', root); n._v = was; countTo(n, net);
  }, animate);
  strands(root, animate);
}

// ---------------------------------------------------------------- todo junto
function refresh() { derive(); renderHoy(true); renderPedidos(true); renderDinero(true); renderCot(); renderTaller(true); if (ROOM.on) renderRoom(true); awake(); measure(); }
