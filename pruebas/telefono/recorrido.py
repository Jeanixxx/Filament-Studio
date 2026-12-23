"""Recorre la app en un teléfono virtual y comprueba que los datos sobreviven a la actualización.

1. Instala la versión publicada anterior, le pone la base de muestra (pruebas/base-de-muestra.json, nombres inventados).
2. Instala encima la versión nueva y la abre: la base se migra y la interfaz debe enseñar esos mismos datos.
3. Toca botones de verdad, toma capturas en «salida/» y al final lee la base para ver que quedó lo que se hizo.

Uso: recorrido.py <apk anterior> <apk nueva>
"""
import json, os, re, sqlite3, subprocess, sys, time

from telefono import Telefono

PAQ, AQUI = "mx.taller.app", os.path.dirname(os.path.abspath(__file__))
T = Telefono(PAQ); adb, sh, foto, js, toca, revisa = T.adb, T.sh, T.foto, T.js, T.toca, T.revisa


def bajar():
    sh(f"am force-stop {PAQ}"); time.sleep(1)
    for s in ("", "-wal", "-shm"):
        f = f"base.db{s}"
        if os.path.exists(f): os.remove(f)
        adb("pull", f"/data/data/{PAQ}/databases/taller.db{s}", f, ok=False)
    return sqlite3.connect("base.db")


TABLAS = {"pedidos": "Pedido", "pagos": "Pago", "gastos": "Gasto", "gastosFijos": "GastoFijo", "clientes": "Cliente", "recordatorios": "Recordatorio", "tareas": "Tarea", "materiales": "Material", "proveedores": "Proveedor", "mantenimientos": "Mantenimiento", "fallas": "Falla", "ferias": "Feria", "ideas": "Idea", "disenos": "Diseno", "publicaciones": "Publicacion", "textos": "Texto", "promociones": "Promocion", "prospectos": "Prospecto", "perfiles": "Perfil", "capas": "Capa", "ajustes": "Ajuste", "tarifas": "Setting"}
CAMPO = {"costo": "costoCents", "precio": "precioCents", "monto": "montoCents", "gasto": "gastoCents", "ventas": "ventasCents", "presupuesto": "presupuestoCents"}


def sembrar(c, solo=None):
    d = json.load(open(os.path.join(AQUI, "..", "base-de-muestra.json")))["datos"]
    hay = {r[0] for r in c.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    for k, t in TABLAS.items():
        if t not in hay or (solo and k not in solo): continue
        for r in d[k]: c.execute(f"INSERT OR REPLACE INTO {t} ({','.join(CAMPO.get(x, x) for x in r)}) VALUES ({','.join('?' * len(r))})", list(r.values()))
    c.commit(); c.execute("PRAGMA wal_checkpoint(TRUNCATE)"); c.close()
    dueno = sh(f"stat -c %u:%g /data/data/{PAQ}/databases").strip()
    sh(f"rm -f /data/data/{PAQ}/databases/taller.db*"); adb("push", "base.db", f"/data/data/{PAQ}/databases/taller.db")
    sh(f"chown {dueno} /data/data/{PAQ}/databases/taller.db; restorecon -R /data/data/{PAQ}/databases")


def cuentas(c): return {t: c.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0] for t in TABLAS.values() if c.execute("SELECT 1 FROM sqlite_master WHERE name=?", (t,)).fetchone()}


anterior, nueva = sys.argv[1:3]
T.prepara()
adb("install", "-r", "-g", anterior); sh(f"am start -n {PAQ}/.MainActivity"); time.sleep(14); foto("00-version-anterior")
c = bajar(); print("base anterior v", c.execute("PRAGMA user_version").fetchone()[0]); sembrar(c); antes = cuentas(sqlite3.connect("base.db")); print(antes)

print(adb("install", "-r", "-g", nueva)); sh("logcat -c"); sh(f"am start -n {PAQ}/.MainActivity")
for i in range(12): foto(f"01-entrada-{i:02}")
T.conecta(); revisa("abre en Hoy con los datos", T.espera("entering===1&&document.querySelector('#hoy-s').textContent.includes('Letreros de boda')", 60)); time.sleep(3); foto("02-hoy")
donde = lambda: js("PAGES[cur]+' '+PE.tab+' '+Math.round(pager.scrollLeft/pager.clientWidth*100)/100")
for k, n in [("pedidos", "03-lista"), ("cotizar", "07-cotizar"), ("dinero", "08-dinero"), ("taller", "09-taller")]: toca(f'#nav [data-a="go:{k}"]', 1.6); foto(n); revisa("abre " + k, js("PAGES[cur]") == k, donde())
# deslizar con el dedo recorre las ocho vistas, una por una
def desliza(hacia):
    """El emulador a veces pierde casi todo el movimiento: se vale repetir."""
    w, h = js("[innerWidth*devicePixelRatio,innerHeight*devicePixelRatio]"); y = js("cur===2?document.querySelector('#cq-mar').getBoundingClientRect().top+20:innerHeight*(cur===0?.14:.7)") * w / js("innerWidth")
    a, b = (w * .9, w * .1) if hacia == "izq" else (w * .1, w * .9)
    for _ in range(3):
        de = js("pager.scrollLeft"); sh(f"input swipe {int(a)} {int(y)} {int(b)} {int(y)} 260"); time.sleep(1.7)
        if abs(js("pager.scrollLeft") - de) > 5: break
        print("   (el emulador perdió el movimiento; otra vez)")
    return js("PAGES[cur]+(cur===1?':'+PE.tab:'')")
js("go('hoy',{instant:true})"); time.sleep(1); ida = [desliza("izq") for _ in range(7)]; revisa("deslizar recorre todo", ida == ["pedidos:lis", "pedidos:tab", "pedidos:age", "pedidos:cli", "cotizar", "dinero", "taller"], ida)
vuelta = [desliza("der") for _ in range(7)]; revisa("y de regreso", vuelta == ["dinero", "cotizar", "pedidos:cli", "pedidos:age", "pedidos:tab", "pedidos:lis", "hoy"], vuelta)
toca('#nav [data-a="go:pedidos"]', 1.4)
for k, n in [("tab", "04-tablero"), ("age", "05-agenda"), ("cli", "06-clientes")]: toca(f'[data-a="tab:{k}"]', 1.4); foto(n); revisa("vista " + k, js("PE.tab") == k, donde())
toca('#nav [data-a="go:taller"]', 1.4)
for k, n in [("seg", "10-seguimiento"), ("inv", "11-inventario"), ("man", "12-mantenimiento"), ("par", "13-parametros")]:
    if js("ROOM.on"): T.regresa()
    toca(f'[data-a="room:{k}"]', 1.6); foto(n); revisa("sección " + k, js("ROOM.on&&ROOM.k") == k, js("ROOM.k"))
T.regresa(); foto("14-regresar-taller"); T.regresa(2); revisa("regresar llega a Hoy", js("PAGES[cur]") == "hoy", donde()); foto("15-regresar-hoy")

# un pedido: imprimir una capa
js("openOrder('o3')"); time.sleep(1.5); foto("16-pedido"); toca('[data-a="step:o3|0"]', 1.8); foto("17-capa"); T.regresa(1.5)
# crear uno, con teclado de verdad
toca('#nav [data-a="go:cotizar"]', 1.6); toca('[data-a="neworder"]', 1.8); foto("18-nuevo")
if toca("#nw-c", 2): sh("input text Prueba"); time.sleep(1.5); foto("19-teclado"); T.regresa(1.8)
foto("20-listo-para-crear"); toca('[data-a="nwgo"]', 3); foto("21-creado")
# tema de día
toca('#nav [data-a="go:taller"]', 1.4); toca('[data-a="room:aju"]', 1.6); foto("22-ajustes"); toca('[data-a="tema:dia"]', 2); foto("23-dia"); toca('[data-a="tema:noche"]', 2)
for _ in range(3): T.regresa(1.4)
time.sleep(1); revisa("regresar en Hoy sale de la app", not T.alfrente()); foto("24-inicio"); T.abre(); time.sleep(3); foto("25-de-vuelta")
sh(f"am force-stop {PAQ}"); T.abre("--es ir cotizar"); T.espera("entering===1"); time.sleep(2); foto("26-atajo"); revisa("atajo abre Cotizar", js("PAGES[cur]") == "cotizar", donde())

T.pelicula("enter('hoy')")
T.rehace()
T.fin()
c = bajar(); revisa("base migrada a la 7", c.execute("PRAGMA user_version").fetchone()[0] == 7); revisa("base sana", c.execute("PRAGMA integrity_check").fetchone()[0] == "ok")
ahora = cuentas(c); print(ahora); revisa("no se perdió nada", all(ahora.get(t, 0) >= n for t, n in antes.items()), {t: (n, ahora.get(t)) for t, n in antes.items() if ahora.get(t, 0) < n})
revisa("capa guardada", c.execute("SELECT SUM(hecha) FROM Tarea WHERE pedidoId=3").fetchone()[0] == 1); revisa("pasó a producción", c.execute("SELECT estado FROM Pedido WHERE id=3").fetchone()[0] == "En producción")
n = c.execute("SELECT id,cliente,estado,precioCents FROM Pedido WHERE cliente LIKE 'Prueba%'").fetchone(); revisa("pedido creado", n and n[0] == max(r[0] for r in c.execute("SELECT id FROM Pedido")), n)
if n: revisa("con su anticipo y sus pasos", c.execute("SELECT COUNT(*) FROM Pago WHERE pedidoId=?", (n[0],)).fetchone()[0] == 1 and c.execute("SELECT COUNT(*) FROM Tarea WHERE pedidoId=?", (n[0],)).fetchone()[0] == 4)
sys.exit(T.resumen())
