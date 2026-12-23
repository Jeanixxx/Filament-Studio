"""Recorre la app en un teléfono virtual y comprueba que los datos sobreviven a la actualización.

1. Instala la versión publicada anterior, le pone la base de muestra (pruebas/base-de-muestra.json, nombres inventados).
2. Instala encima la versión nueva y la abre: la base se migra y la interfaz debe enseñar esos mismos datos.
3. Toca botones de verdad, toma capturas en «salida/» y al final lee la base para ver que quedó lo que se hizo.

Uso: recorrido.py <apk anterior> <apk nueva>
"""
import json, os, re, sqlite3, subprocess, sys, time

PAQ, AQUI = "mx.taller.app", os.path.dirname(os.path.abspath(__file__))
SALIDA = "salida"
os.makedirs(SALIDA, exist_ok=True)
fallas, bien = [], 0


def adb(*a, ok=True, bin=False):
    r = subprocess.run(["adb", *a], capture_output=True)
    if ok and r.returncode: raise SystemExit(f"adb {' '.join(a)}: {r.stderr.decode()} {r.stdout.decode()}")
    return r.stdout if bin else r.stdout.decode("utf-8", "replace")


def sh(c, ok=False): return adb("shell", c, ok=ok)
def foto(n): open(f"{SALIDA}/{n}.png", "wb").write(adb("exec-out", "screencap", "-p", bin=True)); print("foto", n)
def abrir(extra=""): sh(f"am start -n {PAQ}/.MainActivity {extra}")


def revisa(que, si, extra=""):
    global bien
    if si: bien += 1
    else: fallas.append(que)
    print("bien" if si else "MAL ", que, extra)


def pantalla():
    for _ in range(4):
        sh("uiautomator dump /sdcard/v.xml"); x = sh("cat /sdcard/v.xml")
        if "<node" in x: return x
        time.sleep(1)
    return ""


def nodos(): return [(m["t"] or m["d"], tuple(map(int, re.findall(r"\d+", m["b"])))) for m in re.finditer(r'<node[^>]*? text="(?P<t>[^"]*)"[^>]*? content-desc="(?P<d>[^"]*)"[^>]*? bounds="(?P<b>[^"]*)"', pantalla())]


def espera(texto, seg=40):
    fin = time.time() + seg
    while time.time() < fin:
        for t, b in nodos():
            if texto.lower() in t.lower() and b[2] > b[0]: return t, b
        time.sleep(1)
    return None


def toca(texto, seg=25, pausa=1.6):
    n = espera(texto, seg)
    if not n: revisa(f"encontrar «{texto}»", False, [t for t, _ in nodos() if t][:40]); return False
    x0, y0, x1, y1 = n[1]; sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(pausa); return True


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
adb("root", ok=False); time.sleep(3); adb("wait-for-device")
sh("settings put global window_animation_scale 1"); sh("date 122310202026.00", ok=False)
print("fecha", sh("date").strip())
adb("install", "-r", "-g", anterior); abrir(); time.sleep(14); foto("00-version-anterior")
c = bajar(); print("base anterior v", c.execute("PRAGMA user_version").fetchone()[0]); sembrar(c); antes = cuentas(sqlite3.connect("base.db")); print(antes)

print(adb("install", "-r", "-g", nueva)); sh("logcat -c")
abrir()
for i in range(7): foto(f"01-entrada-{i}"); time.sleep(.15)
revisa("abre en Hoy con los datos", espera("Letreros de boda", 90)); time.sleep(3); foto("02-hoy")
for t, n in [("Pedidos", "03-lista"), ("Tablero", "04-tablero"), ("Agenda", "05-agenda"), ("Clientes", "06-clientes"), ("Cotizar", "07-cotizar"), ("Dinero", "08-dinero"), ("Taller", "09-taller")]:
    toca(t); foto(n)
for t, n in [("Seguimiento", "10-seguimiento"), ("Inventario", "11-inventario"), ("Mantenimiento", "12-mantenimiento"), ("Parámetros", "13-parametros")]:
    toca(t); foto(n)
sh("input keyevent BACK"); time.sleep(1.5); foto("14-regresar-taller"); sh("input keyevent BACK"); time.sleep(2.5); foto("15-regresar-hoy")
revisa("regresar llega a Hoy", espera("Hoy sale", 10))

# un pedido: imprimir una capa
toca("Pedidos"); toca("Lista"); toca("Vinil para ventana", pausa=2); foto("16-pedido"); toca("Diseño aprobado", pausa=2); foto("17-capa"); sh("input keyevent BACK"); time.sleep(1.5)
# crear uno, con teclado de verdad
toca("Cotizar", pausa=2.5); toca("Crear pedido", pausa=2.5); foto("18-nuevo")
if toca("Cliente", pausa=2): sh("input text Prueba"); time.sleep(2); foto("19-teclado"); sh("input keyevent BACK"); time.sleep(2)
foto("20-listo-para-crear"); toca("Crear pedido", pausa=4); foto("21-creado")
# tema de día
toca("Taller", pausa=2); toca("Ajustes", pausa=2.5); foto("22-ajustes"); toca("Día", pausa=2.5); foto("23-dia"); toca("Noche", pausa=2)
sh("input keyevent BACK"); time.sleep(1.5); sh("input keyevent BACK"); time.sleep(2); sh("input keyevent BACK"); time.sleep(3)
revisa("regresar en Hoy sale de la app", PAQ not in sh("dumpsys window | grep -E mCurrentFocus")); foto("24-inicio")
abrir(); time.sleep(3); foto("25-de-vuelta")
sh(f"am force-stop {PAQ}"); abrir("--es ir cotizar"); revisa("atajo abre Cotizar", espera("Crear pedido", 60)); time.sleep(2); foto("26-atajo")

registro = sh(f"logcat -d"); open(f"{SALIDA}/registro.txt", "w").write("\n".join(l for l in registro.splitlines() if re.search(r"chromium|AndroidRuntime|taller|FATAL|WebView", l)))
revisa("sin cierres inesperados", "FATAL EXCEPTION" not in registro)
errores = [l for l in registro.splitlines() if "CONSOLE" in l]; revisa("sin errores en la interfaz", not errores, errores[:6])
c = bajar(); revisa("base migrada a la 7", c.execute("PRAGMA user_version").fetchone()[0] == 7); revisa("base sana", c.execute("PRAGMA integrity_check").fetchone()[0] == "ok")
ahora = cuentas(c); print(ahora); revisa("no se perdió nada", all(ahora.get(t, 0) >= n for t, n in antes.items()), {t: (n, ahora.get(t)) for t, n in antes.items() if ahora.get(t, 0) < n})
revisa("capa guardada", c.execute("SELECT SUM(hecha) FROM Tarea WHERE pedidoId=3").fetchone()[0] == 1); revisa("pasó a producción", c.execute("SELECT estado FROM Pedido WHERE id=3").fetchone()[0] == "En producción")
n = c.execute("SELECT id,cliente,estado,precioCents FROM Pedido WHERE cliente LIKE 'Prueba%'").fetchone(); revisa("pedido creado", n and n[0] == max(r[0] for r in c.execute("SELECT id FROM Pedido")), n)
if n: revisa("con su anticipo y sus pasos", c.execute("SELECT COUNT(*) FROM Pago WHERE pedidoId=?", (n[0],)).fetchone()[0] == 1 and c.execute("SELECT COUNT(*) FROM Tarea WHERE pedidoId=?", (n[0],)).fetchone()[0] == 4)
print(f"\n{bien} bien, {len(fallas)} mal", fallas); open(f"{SALIDA}/resultado.txt", "w").write(f"{bien} bien, {len(fallas)} mal\n" + "\n".join(fallas) + "\n"); sys.exit(1 if fallas else 0)
