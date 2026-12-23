"""Abre la interfaz de la app (app/src/main/assets/interfaz) en Chrome, con un teléfono de mentira (nativo.js) y datos inventados.

    pip install playwright        # usa el Chrome instalado
    python3 acciones.py           # cada acción contra la base, y que «Deshacer» la deje igual
    python3 gestos.py [m]         # deslizar, sostener y arrastrar con el dedo; con «m», en un teléfono más chico
"""
import asyncio, sys, json, mimetypes, os
from playwright.async_api import async_playwright
AQUI=os.path.dirname(os.path.abspath(__file__))
SRC=os.path.join(AQUI,'../../app/src/main/assets/interfaz/')
class P:
    def __init__(s,pg,cdp): s.pg=pg; s.c=cdp; s.err=[]
    async def shot(s,n): await s.pg.screenshot(path=os.path.join(AQUI,n+'.png'))
    async def t(s,ty,x=None,y=None): await s.c.send('Input.dispatchTouchEvent',{'type':ty,'touchPoints':[] if x is None else [{'x':x,'y':y,'id':1}]})
    async def box(s,sel):
        b=await s.pg.evaluate('''q=>{const e=[...document.querySelectorAll(q)].find(e=>{const r=e.getBoundingClientRect();const h=document.elementFromPoint(r.left+r.width/2,r.top+r.height/2);return r.width&&h&&(e.contains(h)||h.contains(e))});if(!e)return null;const r=e.getBoundingClientRect();return [r.left+r.width/2,r.top+r.height/2,r.width,r.height]}''',sel)
        assert b,'no está '+sel; return b
    async def tap(s,sel,w=500):
        x,y,_,_=await s.box(sel); await s.t('touchStart',x,y); await s.pg.wait_for_timeout(40); await s.t('touchEnd'); await s.pg.wait_for_timeout(w)
    async def hold(s,sel,ms=480):
        x,y,_,_=await s.box(sel); await s.t('touchStart',x,y); await s.pg.wait_for_timeout(ms); s.x,s.y=x,y
    async def to(s,x,y,n=14,w=16):
        for i in range(1,n+1): await s.t('touchMove',s.x+(x-s.x)*i/n,s.y+(y-s.y)*i/n); await s.pg.wait_for_timeout(w)
        s.x,s.y=x,y
    async def up(s,w=600): await s.t('touchEnd'); await s.pg.wait_for_timeout(w)
    async def js(s,e): return await s.pg.evaluate(e)
class Q(P):
    async def open(s,db=None,pre='',w=0,skip=True):
        s.db=db; await s.pg.goto('about:blank'); await s.pg.goto('https://appassets.test/interfaz/index.html')
        if skip: await s.pg.wait_for_timeout(250); await s.js('skipIn()'); await s.pg.wait_for_timeout(900)
        await s.pg.wait_for_timeout(w)
    async def log(s,k): return await s.js("window.__log.filter(x=>x[0]===%r)"%k)
    async def errs(s): return await s.js("window.__err||[]")
async def run(fn,db='../base-de-muestra.json',pre='',w=443,h=986,dpr=2,reduced=False):
    async with async_playwright() as p:
        b=await p.chromium.launch(channel='chrome')
        c=await b.new_context(viewport=dict(width=w,height=h),device_scale_factor=dpr,has_touch=True,is_mobile=True,reduced_motion='reduce' if reduced else 'no-preference',locale='es-MX',timezone_id='America/Mexico_City')
        async def r(route):
            u=route.request.url
            if u.startswith('https://appassets.test/interfaz/'):
                f=SRC+u.split('/interfaz/')[1].split('?')[0]
                if os.path.exists(f): await route.fulfill(status=200,content_type=mimetypes.guess_type(f)[0] or 'font/woff2',body=open(f,'rb').read()); return
            print('PIDE FUERA',u); await route.abort()
        await c.route('**/*',r)
        # la base de muestra es del 23 de diciembre de 2026: el reloj de la página empieza ese día a las 10:00
        await c.add_init_script("{const D=Date,d=D.parse('2026-12-23T10:00:00-06:00')-D.now();window.Date=class extends D{constructor(...a){a.length?super(...a):super(D.now()+d)}static now(){return D.now()+d}}}")
        data='null' if db is None else open(os.path.join(AQUI,db)).read() if isinstance(db,str) else json.dumps(db)
        await c.add_init_script(('window.__DB=%s||undefined;'%data)+pre+open(os.path.join(AQUI,'nativo.js')).read())
        pg=await c.new_page(); s=Q(pg,await c.new_cdp_session(pg))
        pg.on('pageerror',lambda e:(s.err.append(str(e)),print('ERROR',str(e)[:400],(e.stack or '')[:500]))); pg.on('console',lambda m:m.type=='error' and (s.err.append(m.text), len(s.err)<6 and print('CONSOLA',m.text[:300])))
        await fn(s); print('errores:',len(s.err),'base:',await s.errs()); await b.close(); s.fin=len(s.err)
    return s.fin
def go(fn,**k): return asyncio.run(run(fn,**k))
