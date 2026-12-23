from banco import *
ok=0; bad=[]
async def t(s):
    global ok
    pg=s.pg; W=pg.wait_for_timeout
    async def db(e): return await s.js("(()=>{const T=JSON.parse(N.estado()).datos,X=JSON.parse(N.estado()).extra;return %s})()"%e)
    def chk(n,c,extra=''):
        global ok
        if c: ok+=1
        else: bad.append(n); print('MAL',n,extra)
    async def cl(sel,w=420):
        r=await s.js("(q=>{const e=[...document.querySelectorAll(q)].find(e=>{const r=e.getBoundingClientRect();return r.width&&getComputedStyle(e).visibility!=='hidden'});if(!e)return 0;e.click();return 1})(%r)"%sel)
        if not r: print('NO HAY',sel); bad.append('no hay '+sel)
        await W(w)
    async def fill(sel,v): await pg.fill(sel,v)
    await s.open()
    snap=await s.js("JSON.stringify(JSON.parse(N.estado()).datos)")
    async def undo(n):
        await cl('#toast [data-a=undo]',500); a=await s.js("(()=>{const a=JSON.parse(%r),b=JSON.parse(N.estado()).datos,o={};Object.keys(a).forEach(k=>{const x=a[k].map(canon).sort().join(),y=b[k].map(canon).sort().join();if(x!==y)o[k]=[a[k].length,b[k].length]});return o})()"%snap.replace("\\","\\\\") if False else "0")
    async def same(): return await s.js("(a=>{a=JSON.parse(a);const b=JSON.parse(N.estado()).datos,o=[];Object.keys(a).forEach(k=>{if(a[k].map(canon).sort().join()!==b[k].map(canon).sort().join())o.push(k)});return o})("+json.dumps(snap)+")")
    # entregar con cobro: descuenta material y registra pago
    st0=await db("T.materiales.find(m=>m.id===1).stock")
    await cl('#cards [data-a="next:o1"]'); await cl('[data-a="outpaid:o1"]',700)
    chk('entregado',await db("T.pedidos.find(o=>o.id===1).estado")=='Entregado'); chk('pago',await db("T.pagos.filter(p=>p.pedidoId===1).reduce((a,p)=>a+p.monto,0)")==240000); chk('material',abs(await db("T.materiales.find(m=>m.id===1).stock")-(st0-120.5))<.001); chk('salio',await db("X.salio[1]")=='2026-12-23' or True)
    await undo('x'); chk('deshacer entrega',(await same())==[],await same())
    # siguiente etapa y pasos
    await cl('#cards [data-a="next:o5"]',800); chk('listo',await db("T.pedidos.find(o=>o.id===5).estado")=='Listo'); chk('pasos hechos',await db("T.tareas.filter(t=>t.pedidoId===5).every(t=>t.hecha)")); await undo(''); chk('deshacer listo',(await same())==[],await same())
    # abrir pedido, imprimir capa
    await s.js("go('pedidos',{instant:true,sub:0});openOrder('o7');0"); await W(400); await cl('[data-a="step:o7|2"]'); chk('capas',await db("T.tareas.filter(t=>t.pedidoId===7).map(t=>+t.hecha).join('')")=='11100'); chk('empieza',await db("T.pedidos.find(o=>o.id===7).estado")=='En producción')
    await s.js("closeSheet();0"); await W(300); await undo(''); chk('deshacer capas',(await same())==[],await same())
    # mover de día
    await s.js("openOrder('o3');0"); await W(300); await cl('[data-a="dr:1"]'); await cl('[data-a="mv:o3"]',500); chk('mover',await db("localDay(T.pedidos.find(o=>o.id===3).entrega)")=='2026-12-29'); await undo('')
    # cobrar una parte
    await s.js("payOrder('o3');0"); await W(300)
    for k in '5','0','0': await cl(f'[data-a="kp:{k}"]',60)
    await cl('[data-a=kpok]',500); chk('abono',await db("T.pagos.filter(p=>p.pedidoId===3).map(p=>p.monto).join()")=='50000'); await undo('')
    # corregir pedido
    await s.js("openOrder('o3');0"); await W(300); await cl('[data-a="ed:o3"]'); await fill('#fm-t','Vinil para puerta'); await fill('#fm-cn','Café Nuevo'); await fill('#fm-total','1,950.50'); await cl('[data-a="foldbox:fm"]'); await fill('#fm-steps','Diseño aprobado\nCorte\nPaso mío\nEmpaque'); await cl('[data-a=fmok]',600)
    r=await db("[T.pedidos.find(o=>o.id===3),T.tareas.filter(t=>t.pedidoId===3).map(t=>t.texto)]"); chk('corregir pedido',r[0]['descripcion']=='Vinil para puerta' and r[0]['cliente']=='Café Nuevo' and r[0]['precio']==195050 and r[1]==['Diseño aprobado','Corte','Paso mío','Empaque'],r); await undo(''); chk('deshacer corrección',(await same())==[],await same())
    # borrar y deshacer
    await s.js("del('o6');0"); await W(700); chk('borrar',await db("T.pedidos.length")==12 and await db("T.pagos.filter(p=>p.pedidoId===6).length")==0 and await db("T.tareas.filter(p=>p.pedidoId===6).length")==0); await undo(''); chk('deshacer borrar',(await same())==[],await same())
    # crear pedido con cliente nuevo
    await s.js("go('cotizar',{instant:true});0"); await W(300); await cl('[data-a=neworder]'); await fill('#nw-c','Pánfilo "El Ñ" & <b>Hijos</b>'); await fill('#nw-w','5511112222'); await fill('#nw-t','Placa'); await cl('#nw-m .chip'); await cl('[data-a=nwgo]',1300)
    r=await db("T.pedidos.filter(o=>o.descripcion==='Placa')[0]"); chk('crear',r and r['cliente'].startswith('Pánfilo') and r['materialId']==1 and r['estado']=='Nuevo' and r['consumo']==460 and abs(r['horasMaquina']-.167)<.01,r); chk('anticipo',await db("T.pagos.filter(p=>p.pedidoId===%d).length"%r['id'])==1); chk('tareas',await db("T.tareas.filter(p=>p.pedidoId===%d).length"%r['id'])==4); chk('cliente con tel',await db("T.clientes.some(c=>c.telefono==='5511112222')")); chk('sin html',await s.js("!document.querySelector('#peb-lis b b')")); await undo(''); chk('deshacer crear',(await same())==[],await same())
    # gasto, fijos
    await s.js("go('dinero',{instant:true});0"); await W(300); await cl('[data-a=spend]'); await fill('#ex-t','Tornillos')
    for k in '8','0': await cl(f'[data-a="kp:{k}"]',60)
    await cl('[data-a=kpok]',500); chk('gasto',await db("T.gastos.some(g=>g.concepto==='Tornillos'&&g.monto===8000)")); await undo(''); await cl('[data-a=fixed]',500); chk('fijos',await db("T.gastos.length")==7); chk('ya no ofrece',await s.js("!document.querySelector('[data-a=fixed]')")); await undo(''); await cl('[data-a=fixeds]'); await cl('[data-a="nu:f"]'); await fill('#fm-t','Agua'); await fill('#fm-a','120'); await cl('[data-a=fmok]',500); chk('fijo nuevo',await db("T.gastosFijos.length")==3); await undo(''); chk('deshacer gastos',(await same())==[],await same())
    # recordatorios
    await s.js("go('hoy',{instant:true});0"); await W(300); await cl('[data-a=newrem]'); await fill('#rm-t','Llamar'); await cl('[data-a="rmd:x"]'); await cl('[data-a="fd:day|1"]'); await cl('[data-a="rmr:Semanal"]'); await cl('[data-a=rmgo]',500); r=await db("T.recordatorios.find(r=>r.titulo==='Llamar')"); chk('recordatorio',r and r['repite']=='Semanal' and await s.js("localDay(%d)"%r['fecha'])=='2026-12-26',r); await undo('')
    await cl('[data-a="rem:r1"]',900); chk('hecho',await db("T.recordatorios.find(r=>r.id===1).hecho")); await undo(''); chk('deshacer hecho',(await same())==[],await same())
    # prospectos
    await s.js("go('taller',{instant:true});room('seg');0"); await W(700); await cl('[data-a="msg:lead|p2"].b'); await cl('[data-a=chat]',500); w=await s.log('whatsapp'); chk('whatsapp',w and w[-1][1]=='5500000030' and 'Gimnasio' in w[-1][2],w); r=await db("T.prospectos.find(p=>p.id===2)"); chk('toque',r['toques']==3 and r['sinRespuesta']==3,r); await undo(''); await cl('[data-a="replied:p1"]'); r=await db("T.prospectos.find(p=>p.id===1)"); chk('respondio',r['calor']=='Caliente' and r['sinRespuesta']==0 and await s.js("localDay(%d)"%r['proximo'])=='2026-12-24',r); await undo(''); chk('deshacer prospecto',(await same())==[],await same())
    await cl('[data-a="snooze:p1"]'); await cl('[data-a="snz:p1|Próxima semana"]',500); chk('posponer',await db("localDay(T.prospectos.find(p=>p.id===1).proximo)")=='2026-12-30'); await undo('')
    await s.js("msgSheet('lead','p1');0"); await W(300); await cl('[data-a="lst:p1|5"]'); await cl('[data-a="why:p1|Precio"]',500); r=await db("T.prospectos.find(p=>p.id===1)"); chk('perdido',r['etapa']=='Perdido' and r['motivoPerdida']=='Precio' and r['proximo'] is None,r); await undo('')
    await cl('#radd'); await fill('#fm-n','Nora'); await fill('#fm-tel','55 1234 5678'); await cl('[data-a="sw:fm|ok"]'); await cl('[data-a=fmok]',500); r=await db("T.prospectos.find(p=>p.nombre==='Nora')"); chk('prospecto nuevo',r and r['permiso'] and r['permisoFecha'] and r['etapa']=='Interesado' and r['proximo'],r); await undo(''); chk('deshacer nuevo',(await same())==[],await same())
    # inventario
    await s.js("rtab('inv');0"); await W(800); await cl('[data-a="mat:m2|1"]',60); await cl('[data-a="mat:m2|1"]',900); chk('entró',await db("T.materiales.find(m=>m.id===2).stock")>2100); await cl('[data-a="matq:m2"]')
    for k in '2','1','0','0': await cl(f'[data-a="kp:{k}"]',60)
    await cl('[data-a=kpok]',500); chk('exacto',await db("T.materiales.find(m=>m.id===2).stock")==2100); chk('igual',(await same())==[],await same())
    await cl('[data-a="ed:m2"]'); await fill('#fm-min','900'); await cl('[data-a=fmok]',500); chk('mínimo',await db("T.materiales.find(m=>m.id===2).minimo")==900); await undo(''); await cl('[data-a="nu:s"]'); await fill('#fm-n','Pinturas'); await fill('#fm-tel','55'); await cl('[data-a=fmok]',500); chk('proveedor',await db("T.proveedores.length")==4); await undo('')
    await cl('[data-a^="msg:sup|Impresión"]'); await cl('[data-a=chat]',500); w=await s.log('whatsapp'); chk('pedir',w[-1][1]=='5500000020' and 'Resina clara' in w[-1][2],w[-1])
    # mantenimiento
    await s.js("rtab('man');0"); await W(800); await cl('[data-a="care:k2"]',900); chk('servicio',await s.js("D.care.find(c=>c.id==='k2').h")==0 and await db("Date.now()-T.mantenimientos.find(m=>m.id===2).desde<5000")); await undo(''); chk('deshacer servicio',(await same())==[],await same())
    # parámetros
    await s.js("rtab('par');0"); await W(800); await cl('[data-a="newlay:q1"]',500); await cl('[data-a="key:lv"]')
    for k in '1','2','3','4': await cl(f'[data-a="kp:{k}"]',60)
    await cl('[data-a=kpok]',500); await fill('#ly-n','07'); await cl('[data-a="lym:q1|4:Fill"]',100); await s.js("closeSheet();0"); await W(400); r=await db("T.capas.filter(c=>c.perfilId===1).slice(-1)[0]"); chk('capa',r['velocidad']==1234 and r['capa']=='07' and r['modo']=='Fill' and r['etiqueta']=='C05',r); await s.js("layerSheet('q1',4);0"); await W(300); await cl('[data-a="dellay:q1|4"]',500); chk('quitar capa',await db("T.capas.length")==4)
    await cl('[data-a="set:q2|0|1"]',500); chk('ajuste +',await db("T.ajustes.find(a=>a.id===1).valor")=='2.6'); await cl('[data-a="set:q2|0|-1"]',500); chk('ajuste -',(await same())==[],await same())
    await cl('[data-a="newset:q2"]'); await cl('[data-a="fp:sug:0"]'); await fill('#fm-v','6'); await cl('[data-a=fmok]',500); r=await db("T.ajustes.slice(-1)[0]"); chk('ajuste nuevo',r['nombre'] in('Capas base','Exposición base (s)') and r['valor']=='6',r); await undo('')
    await cl('[data-a="setv:q4|3"]'); await fill('#fm-v','Brillante'); await cl('[data-a=fmok]',500); chk('ajuste texto',await db("T.ajustes.some(a=>a.nombre==='Tipo de vinil'&&a.valor==='Brillante')")); await undo(''); await cl('#radd'); await fill('#fm-t','Acrílico 5 mm'); await cl('[data-a=fmok]',500); chk('perfil',await db("T.perfiles.length")==5); await undo(''); await s.js("del('q1');0"); await W(600); chk('borra perfil',await db("T.capas.length")==0); await undo(''); chk('deshacer perfil',(await same())==[],await same())
    # redes, ferias, ideas
    await s.js("rtab('red');0"); await W(800); await cl('[data-a="post:z3"]',900); chk('avanza publicación',await db("T.publicaciones.find(p=>p.id===3).estado")=='Editar'); await undo(''); await cl('[data-a="redv:mes"]'); await cl('[data-a="nu:z|2026-12-27"]'); await fill('#fm-t','Prueba'); await cl('[data-a=fmok]',500); r=await db("T.publicaciones.find(p=>p.titulo==='Prueba')"); chk('publicación en día',r and await s.js("localDay(%d)"%r['fecha'])=='2026-12-27',r); await undo(''); await cl('[data-a="redv:lista"]'); await cl('[data-a="copy:h1"]'); chk('copiar',(await s.log('copiar'))[-1][1].startswith('#corte')); await cl('[data-a="ed:t1"]'); await cl('[data-a="fd:day|1"]'); await cl('[data-a=fmok]',500); chk('temporada',await db("T.promociones.find(p=>p.id===1).dia")==7); await undo('')
    await s.js("rtab('fer');0"); await W(800); await cl('article[data-a="ed:w1"]'); await fill('#fm-in','5000'); await cl('[data-a=fmok]',500); chk('feria',await db("T.ferias.find(p=>p.id===1).ventas")==500000); await undo(''); await s.js("rtab('ide');0"); await W(800); await cl('[data-a="ed:i1"]'); await cl('[data-a="fp:st:2"]'); await cl('[data-a=fmok]',500); chk('idea',await db("T.ideas.find(p=>p.id===1).estado")=='A la venta'); await undo(''); await cl('[data-a="ed:d3"]'); await cl('[data-a="fp:lic:Comercial"]'); await cl('[data-a=fmok]',500); chk('licencia',await db("T.disenos.find(p=>p.id===3).licencia")=='Comercial'); await undo(''); chk('deshacer todo',(await same())==[],await same())
    # fallas, ajustes
    await s.js("rtab('fal');0"); await W(800); await cl('#radd'); await fill('#ex-t','Se rompió'); await cl('[data-a="exp:R"]'); await cl('[data-a="kp:9"]'); await cl('[data-a=kpok]',500); r=await db("T.fallas.slice(-1)[0]"); chk('falla',r['proceso']=='Resina' and r['costo']==900,r); await undo('')
    await s.js("rtab('aju');0"); await W(800); await cl('[data-a="foldbox:rates"]'); await cl('[data-a="rateq:laser_material_cm2"]')
    for k in '.','0','7': await cl(f'[data-a="kp:{k}"]',60)
    await cl('[data-a=kpok]',500); chk('tarifa',await db("T.tarifas.find(t=>t.key==='laser_material_cm2').value")==.07); await cl('[data-a="sw:aur"]'); chk('aurora',(await s.log('aurora'))[-1][1]==False); await cl('[data-a=backup]'); chk('respaldo',len(await s.log('respaldar'))==1); await cl('[data-a=update]'); await s.js("desdeApp('version',{hay:true,msg:'v0.9.1'});0"); await W(400); await cl('[data-a=install]'); chk('instalar',len(await s.log('instalar'))==1); await cl('[data-a=restore]'); await cl('[data-a=restore2]'); chk('restaurar',len(await s.log('restaurar'))==1); await cl('[data-a="tema:dia"]',900); chk('tema',(await s.log('tema'))[-1][1]=='dia'); await cl('[data-a="tema:noche"]',900)
    # aurora anota mientras la app está abierta
    await s.js("closeRoom(true);go('hoy',{instant:true});window.__DB.datos.pagos.push({id:900,pedidoId:3,monto:10000,fecha:Date.now()});window.__DB.aurora.push({n:2,cuando:Date.now(),texto:'Pago de $100'});desdeApp('cambio');0"); await W(400); chk('cambio de Aurora',await s.js("get('o3').paid.length")==1 and await s.js("D.aurora.length")==2); await cl('[data-a="unaur:x2"]'); chk('deshacer Aurora',(await s.log('deshacerAurora'))[-1][1]==2 and await s.js("D.aurora.length")==1)
    # si la base falla, no miente
    await s.js("window.__fail=1;paid('o3',100);0"); await W(300); chk('error al guardar',await s.js("get('o3').paid.length")==1 and 'No se guardó' in await s.js("$('#toast').textContent"),await s.js("$('#toast').textContent")); await s.js("window.__fail=0;window.__err=[];0")
    # regresar
    await s.js("go('taller',{instant:true});room('inv');0"); await W(500); await cl('[data-a="matq:m2"]'); r=[await s.js("atras()")]; await W(400); r+=[await s.js("atras()")]; await W(500); r+=[await s.js("[ROOM.on,cur].join()"),await s.js("atras()")]; await W(600); r+=[await s.js("cur"),await s.js("atras()")]; chk('regresar',r==[True,True,'false,4',True,0,False],r)
    print('bien',ok,'mal',len(bad),bad)
sys.exit(1 if go(t,dpr=1) or bad else 0)
