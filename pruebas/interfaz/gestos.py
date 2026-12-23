from banco import *
OK=[];BAD=[]
def ck(n,c,x=''): (OK if c else BAD).append(n); print('ok ' if c else 'MAL',n,x)
async def sw(s,x0,y0,x1,y1=None,n=10,w=12,e=750):
    y1=y0 if y1 is None else y1
    await s.t('touchStart',x0,y0); s.x,s.y=x0,y0; await s.to(x1,y1,n,w); await s.up(e)
async def t(s):
    await s.open(w=1200)
    W=await s.js("[app.clientWidth,app.clientHeight]"); w,h=W; print(W)
    st=lambda: s.js("PAGES[cur]+(cur===1?':'+PE.tab:'')")
    y=h*.8 if h>700 else h*.74
    seq=[]
    for i in range(7):
        yy = await s.js("cur===2?document.querySelector('#cq-mar').getBoundingClientRect().top+20:0") or (h*.6 if i else h*.2)
        await sw(s,w*.85,yy,w*.15); seq.append(await st())
    ck('desliza a la derecha',seq==['pedidos:lis','pedidos:tab','pedidos:age','pedidos:cli','cotizar','dinero','taller'],seq)
    seq=[]
    for i in range(7):
        yy = await s.js("cur===2?document.querySelector('#cq-mar').getBoundingClientRect().top+20:0") or h*.6
        await sw(s,w*.15,yy,w*.85); seq.append(await st())
    ck('desliza de regreso',seq==['dinero','cotizar','pedidos:cli','pedidos:age','pedidos:tab','pedidos:lis','hoy'],seq)
    await s.tap('[data-a="go:taller"]',700); ck('muelle a Taller',await st()=='taller')
    await s.tap('[data-a="go:cotizar"]',900); ck('muelle a Cotizar',await st()=='cotizar',await s.js("[spool.s|0,spool.y|0]"))
    # cinta
    a=await s.js("QU.v.L.a"); x,yy,_,_=await s.box('#cq-tapes [data-tape=a]'); await sw(s,x+60,yy,x-60,None,12,14,700); b=await s.js("QU.v.L.a"); ck('jalar la cinta',b>a and await st()=='cotizar',[a,b])
    # perilla
    m=await s.js("QU.mar"); x,yy,ww,hh=await s.box('#spot-cot'); r=await s.js("spool.s*.43"); 
    await s.t('touchStart',x,yy-r); s.x,s.y=x,yy-r
    import math
    for k in range(1,16): a=-math.pi/2+k*.07; await s.t('touchMove',x+r*math.cos(a),yy+r*math.sin(a)); await s.pg.wait_for_timeout(14)
    await s.up(400); m2=await s.js("QU.mar"); ck('girar el carrete',m2>m+10 and await st()=='cotizar',[m,m2]); await s.shot('i_cot')
    await s.tap('[data-a="proc:R"]',500); await s.shot('i_res'); await s.tap('[data-a="proc:L"]',500)
    await s.tap('[data-a="key:n"]',600); await s.tap('[data-a="kp:2"]',120); await s.tap('[data-a="kp:5"]',120); await s.tap('[data-a="kpok"]',600); ck('teclado de piezas',await s.js("QU.n")==25)
    # crear
    n=await s.js("D.orders.length"); q=await s.js("D.stock.find(m=>m.id==='m1').q"); await s.tap('[data-a="neworder"]',700); await s.shot('i_new'); await s.tap('#nw-cs .chip',200); await s.tap('[data-a="nwgo"]',1700)
    ck('crear pedido',await s.js("D.orders.length")==n+1 and await st()=='pedidos:lis',[await s.js("D.orders.at(-1)"),q,await s.js("D.stock.find(m=>m.id==='m1').q")]); await s.shot('i_creado')
    await s.tap('[data-a=undo]',700); ck('deshacer crear',await s.js("D.orders.length")==n and await s.js("D.stock.find(m=>m.id==='m1').q")==q)
    # lista a la merma
    await s.hold('#pe-lis [data-key=o6]',520); await s.shot('i_hold'); await s.to(w*.5,h-50,18,16); await s.pg.wait_for_timeout(250); await s.shot('i_merma'); await s.up(700); ck('a la merma',not await s.js("!!get('o6')")); await s.tap('[data-a=undo]',700); ck('regresa',await s.js("!!get('o6') && D.queue.L.includes('o6')"))
    # tablero
    await s.tap('[data-a="tab:tab"]',700); await s.hold('#pe-tab [data-key=o3]',520); await s.to(w*.38,h*.35,14,16); await s.pg.wait_for_timeout(200); await s.shot('i_tab'); await s.up(700); ck('cambia de columna',await s.js("get('o3').st")==1)
    # agenda semana
    await s.tap('[data-a="tab:age"]',700); await s.hold('#pe-age [data-key=o6]',520); x,yy,_,_=await s.box('[data-drop="day:2026-12-25"]'); await s.to(x,yy,14,16); await s.pg.wait_for_timeout(200); await s.up(700); ck('cambia de día',await s.js("get('o6').day")=='2026-12-25')
    await s.hold('#pe-age [data-key=o2]',520); x,yy,_,_=await s.box('[data-dwell="1"]'); await s.to(x,yy,14,16); await s.pg.wait_for_timeout(900); x,yy,_,_=await s.box('[data-drop="day:2026-12-29"]'); await s.to(x,yy,10,16); await s.pg.wait_for_timeout(200); await s.up(700); ck('a otra semana',await s.js("get('o2').day")=='2026-12-29')
    await s.tap('[data-a="view:mes"]',700); await s.hold('[data-day="2026-12-22"]',460); await s.shot('i_peek'); x,yy,_,_=await s.box('[data-day="2026-12-30"]'); await s.to(x,yy,12,16); print(await s.js("document.querySelector('#float').innerText")); await s.up(300); ck('asomarse no mueve',await s.js("CAL.view")=='mes')
    await s.tap('[data-a="view:cola"]',700); await s.shot('i_cola'); await s.hold('#pe-age [data-key=o13]',520); x,yy,_,_=await s.box('#pe-age [data-key=o2]'); await s.to(x-30,yy,12,16); await s.pg.wait_for_timeout(200); await s.up(700); ck('cola',await s.js("D.queue.R.join()")=='o13,o2',await s.js("D.queue.R"))
    # hoy: pieza, siguiente, despachar
    await s.tap('[data-a="go:hoy"]',1500); await s.hold('#pzbox',420); x,yy=s.x,s.y; a=await s.js("PZ.sel"); await s.to(x,yy+90,14,18); b=await s.js("PZ.sel"); await s.shot('i_pieza'); await s.up(300); ck('recorrer la pieza',a and b and a!=b,[a,b]); 
    await s.js("pick(null);hideToast()"); await s.pg.wait_for_timeout(300); await s.tap('.card[data-key=o1] [data-a="next:o1"]',700); await s.shot('i_pago'); await s.tap('[data-a="outpaid:o1"]',900); ck('entregar y cobrar',await s.js("get('o1').st===3&&due(get('o1'))===0")); 
    await s.pg.wait_for_timeout(300); n=await s.js("todo().length"); await s.tap('[data-a=lead]',1200); k=0
    while await s.js("LEAD.n<LEAD.q.length") and k<14: 
        await s.tap('#leadbody .b.pri',800); k+=1
    await s.shot('i_fin'); await s.tap('[data-a=leadend]',900); print('quedan',await s.js("todo().length"),'de',n); ck('despachar',k==n); await s.shot('i_hoy2'); await s.tap('[data-a=undo]',900); ck('deshacer todo',await s.js("todo().length")==n)
    # taller
    await s.tap('[data-a="go:taller"]',700); await s.tap('[data-a="room:inv"]',800); await sw(s,w*.85,h*.7,w*.15); ck('desliza sección',await s.js("ROOM.k")=='man',await s.js("ROOM.k")); await sw(s,w*.15,h*.7,w*.85); await sw(s,w*.15,h*.7,w*.85); ck('regresa sección',await s.js("ROOM.k")=='seg')
    await s.tap('[data-a="rtab:man"]',800); ck('pestaña',await s.js("ROOM.k")=='man'); await s.tap('[data-a="care:k2"]',1100); ck('mantenimiento',await s.js("D.care.find(c=>c.id==='k2').h")==0)
    await s.tap('[data-a=roomback]',700); ck('cerrar sección',not await s.js("ROOM.on"))
    await s.tap('[data-a="go:dinero"]',800); n=await s.js("month(M0).in"); await s.tap('[data-a="paid:o12"]',1100); ck('cobrar en Dinero',await s.js("month(M0).in")==n+750); await s.shot('i_din'); await s.tap('[data-a="mes:-1"]',800); await s.shot('i_nov')
    print(len(OK),'bien',len(BAD),'mal',BAD)
import sys
A={'g':(443,986),'m':(412,780),'c':(360,640)}[sys.argv[1] if len(sys.argv)>1 else 'g']
sys.exit(1 if go(t,w=A[0],h=A[1]) or BAD else 0)
