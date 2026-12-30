"""Aurora contra la base de verdad: una app de mentira (llamador/, com.aurora con la llave de prueba) le habla al Taller por su puerta.

Corre después de recorrido.py, con la app y la base de muestra ya instaladas. Cada herramienta que escribe se usa, se repite con el
mismo id y se deshace: la base debe quedar renglón por renglón como estaba. Al final, lo mismo pero con la app abierta.

Uso: aurora.py <apk del llamador>
"""
import base64, json, os, sqlite3, sys, time

from telefono import Telefono

PAQ = "mx.taller.app"
T = Telefono(PAQ, "salida/aurora"); adb, sh, js, revisa = T.adb, T.sh, T.js, T.revisa


def llama(m, id="", tool="", **args):
    j = base64.urlsafe_b64encode(json.dumps({"tool": tool, "args": args} if m == "run" else {}).encode()).decode()
    # Android congela al Taller cuando nadie lo usa, y a uno congelado no le llega la llamada. La Aurora de verdad está siempre
    # despierta y no le pasa; aquí se reintenta con el mismo id, como hace el hub si no recibe el acuse.
    for _ in range(3):
        sh(f"am unfreeze --sticky {PAQ}"); r = sh(f"am broadcast -f 32 -n com.aurora/.Llama --es m {m} --es id '{id or 'x'}' --es j {j}")
        try: return json.loads(base64.urlsafe_b64decode(r.split('data="')[1].split('"')[0]))
        except (IndexError, ValueError): print("   (no contestó; otra vez)"); time.sleep(2.5)
    return {"ok": False, "error": "sin respuesta: " + r[-400:]}


def base():
    """Todos los renglones de la base, tal como están ahora, y el día en que salió cada pedido (lo guarda la interfaz)."""
    for s in ("", "-wal", "-shm"):
        if os.path.exists(f"a.db{s}"): os.remove(f"a.db{s}")
        adb("pull", f"/data/data/{PAQ}/databases/taller.db{s}", f"a.db{s}", ok=False)
    c = sqlite3.connect("a.db"); t = [r[0] for r in c.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'room_%' AND name NOT LIKE 'android_%'")]
    d = {k: sorted(map(repr, c.execute(f"SELECT * FROM {k}"))) for k in t}; c.close()
    x = sh(f"cat /data/data/{PAQ}/shared_prefs/interfaz.xml"); d["salio"] = x.split("salio&quot;:{")[1].split("}")[0] if "salio&quot;:{" in x else ""
    return d


def distinto(a, b): return {k: (sorted(set(a[k]) - set(b[k]))[:3], sorted(set(b[k]) - set(a[k]))[:3]) if isinstance(a[k], list) else (a[k], b[k]) for k in a if a[k] != b[k]}


CASOS = [
    ("crear_pedido", dict(cliente="Lupe Mora", pieza="Portallaves", material="PLA negro", gramos=50, horas=3, cantidad=2, fecha_entrega="mañana", anticipo=20, whatsapp="5512345678")),
    ("crear_cliente", dict(nombre="Lupe Mora")), ("registrar_pago", dict(pedido=5, monto="100")), ("agregar_paso", dict(pedido="5", paso="Barniz")), ("crear_prospecto", dict(nombre="Memo Gil", producto="trofeos", permiso=True)),
    ("registrar_gasto", dict(concepto="Taxi", monto=80.5)), ("crear_gasto_fijo", dict(concepto="Agua", monto=90)), ("registrar_gastos_fijos", dict(gasto_fijo="internet")), ("nuevo_recordatorio", dict(titulo="Pedir cajas", cuando="mañana")),
    ("crear_material", dict(nombre="PETG gris", maquina="filamento", hay="1.5 kilos")), ("crear_proveedor", dict(nombre="Hilos Rey")), ("crear_mantenimiento", dict(tarea="Engrasar ejes", maquina="filamento", cada_horas=200)),
    ("registrar_falla", dict(que_paso="Se atoró", costo=50, maquina="filamento")), ("crear_feria", dict(nombre="Tianguis")), ("apuntar_idea", dict(titulo="Maceta «ñ»; con, signos | raros")), ("guardar_diseno", dict(nombre="Zorro")),
    ("crear_publicacion", dict(titulo="Video de láser")), ("crear_promocion", dict(nombre="Día del Niño", dia="30/4")), ("guardar_texto", dict(titulo="Gracias", contenido="Gracias por tu compra")), ("crear_perfil", dict(nombre="Acrílico 5 mm", maquina="láser")),
    ("avanzar_pedido", dict(pedido="5")), ("entregar_pedido", dict(pedido="2")), ("regresar_pedido", dict(pedido="12")), ("cambiar_pedido", dict(pedido="5", precio=999, fecha_entrega="sin fecha", etapa="entregado")), ("completar_paso", dict(pedido="7")),
    ("cambiar_cliente", dict(cliente="Café Brújula", nombre="Café La Brújula")), ("cambiar_prospecto", dict(prospecto="Karla", etapa="perdido", motivo="precio")), ("avanzar_prospecto", dict(prospecto="Rodrigo")), ("ya_le_escribi", dict(prospecto="Titán")),
    ("prospecto_respondio", dict(prospecto="Lupita")), ("convertir_prospecto", dict(prospecto="Florería", precio=1200, maquina="láser")), ("reponer_material", dict(material="PLA blanco", cantidad="1 kilo")), ("descontar_material", dict(material="PLA blanco", cantidad=0.1)),
    ("cambiar_material", dict(material="Transfer", minimo=1)), ("cambiar_proveedor", dict(proveedor="Viniles", nombre="Viniles MX")), ("mantenimiento_hecho", dict(mantenimiento="FEP")), ("cambiar_mantenimiento", dict(mantenimiento="cuchilla", cada_horas=33)),
    ("cambiar_falla", dict(falla="esfera", costo=12)), ("cambiar_gasto", dict(gasto="película", monto=150)), ("cambiar_gasto_fijo", dict(gasto_fijo="internet", monto=333)), ("completar_recordatorio", dict(recordatorio="cinta")), ("cambiar_recordatorio", dict(recordatorio="cinta", repite="cada semana")),
    ("cambiar_feria", dict(feria="barrio", ventas=1500)), ("cambiar_idea", dict(idea="incienso", etapa="prueba")), ("cambiar_diseno", dict(diseno="búho", licencia="comercial")), ("cambiar_publicacion", dict(publicacion="medallas", red="tiktok")), ("avanzar_publicacion", dict(publicacion="medallas")),
    ("cambiar_promocion", dict(promocion="reyes", dia="5/1")), ("cambiar_texto", dict(texto="Resina", contenido="#resina")), ("cambiar_perfil", dict(perfil="Vinil", notas="hoja nueva")), ("poner_ajuste", dict(perfil="PLA", ajuste="boquilla", valor=215)), ("poner_capa", dict(perfil="MDF", velocidad=3000, potencia=20)),
    ("cambiar_tarifa", dict(tarifa="filamento por gramo", valor=0.75)), ("cancelar_pedido", dict(pedido="12")), ("borrar_pago", dict(pedido="6")), ("borrar", dict(que="perfil", cual="Resina gris")),
]

adb("root", ok=False); time.sleep(2); adb("wait-for-device"); adb("install", "-r", sys.argv[1]); sh("logcat -c")
otro = sh("content call --uri content://mx.taller.app.aurora --method tools"); revisa("a quien no es Aurora no le contesta", "Solo Aurora puede usar el Taller" in otro, otro)
c = llama("tools"); tools = {t["name"]: t for t in c.get("tools", [])}; revisa("entrega su catálogo", c.get("ok") and len(tools) > 70, str(c)[:500])
escriben = {n for n, t in tools.items() if t["effect"] == "write"} - {"deshacer_aurora"}; revisa("toda herramienta que escribe se prueba aquí", escriben == {n for n, _ in CASOS}, escriben ^ {n for n, _ in CASOS})
# La versión anterior no tenía perfiles: se ponen unos para tener qué cambiar.
for i, (n, a) in enumerate([("crear_perfil", dict(nombre="MDF 3 mm", maquina="láser")), ("crear_perfil", dict(nombre="PLA negro", maquina="filamento")), ("crear_perfil", dict(nombre="Resina gris", maquina="resina")), ("crear_perfil", dict(nombre="Vinil negro", maquina="plotter")),
                            ("poner_ajuste", dict(perfil="PLA", ajuste="Boquilla", valor=210, unidad="°C")), ("poner_ajuste", dict(perfil="Resina", ajuste="Curado", valor=5, unidad="min")), ("poner_capa", dict(perfil="MDF", velocidad=600, potencia=80))]):
    r = llama("run", f"s{i}", n, **a); revisa("prepara " + n, r.get("ok"), r)
def diag(t):
    print("=====", t); print(sh("logcat -d -b all | grep -iE 'freez|froze|frozen|com.aurora|AuroraProvider|am_kill|am_proc_start|binder' | grep -v chromium | tail -40")); print(sh(f"dumpsys activity processes | grep -E -A28 'APP. (UID|.*(mx.taller|com.aurora))' | grep -iE 'APP|adj|froz|curProc|setAdj|conProv|pubProv' | head -40")); print(sh("dumpsys activity processes | grep -iE 'freezer|frozen|useFreezer' | head"))
def prueba(): return llama_1("run", tool="ver_tarifas").get("ok")
def llama_1(m, id="", tool="", **args):
    j = base64.urlsafe_b64encode(json.dumps({"tool": tool, "args": args}).encode()).decode(); r = sh(f"am broadcast -f 32 -n com.aurora/.Llama --es m {m} --es id x --es j {j}")
    try: return json.loads(base64.urlsafe_b64decode(r.split('data="')[1].split('"')[0]))
    except (IndexError, ValueError): return {}
print("unfreeze dice:", sh(f"am unfreeze --sticky {PAQ}"), sh("getprop ro.build.version.release"), sh("device_config get activity_manager_native_boot use_freezer"))
for i in range(40):
    if not prueba(): break
    time.sleep(.5)
print("fallo en la vuelta", i); diag("al fallar")
time.sleep(4); print("tras 4 s:", prueba()); time.sleep(25); print("tras 25 s:", prueba()); diag("despues")
print("unfreeze:", sh(f"am unfreeze {PAQ}"), prueba())
sh("am force-stop com.aurora"); print("tras matar a la de mentira:", prueba()); time.sleep(30); print("30 s despues:", prueba())
sh("am force-stop " + PAQ); print("tras matar al taller:", prueba()); diag("fin")
raise SystemExit(1)
antes = base()
for n in (n for n, t in tools.items() if t["effect"] == "read"):
    r = llama("run", tool=n, **{"cotizar": dict(gramos=50, horas=2), "ver_pedido": dict(pedido="5")}.get(n, {})); revisa("lee " + n, r.get("ok") and r.get("message"), r); print("     ", str(r.get("message"))[:260])
revisa("leer no cambia nada", base() == antes, distinto(antes, base()))
for i, (n, a) in enumerate(CASOS):
    r = llama("run", f"p{i}", n, **a); hecho = base(); otra = llama("run", f"p{i}", n, **a); igual = base() == hecho; d = llama("run", f"d{i}", "deshacer_aurora"); fin = base()
    revisa(n, r.get("ok") and hecho != antes and otra == r and igual and d.get("ok") and fin == antes, dict(r=r, repite=otra == r and igual, deshace=d, queda=distinto(antes, fin))); print("     ", str(r.get("message") or r.get("error"))[:260])
r = llama("run", "amb", "reponer_material", material="resina", cantidad=5); revisa("lo ambiguo se pregunta", not r.get("ok") and r.get("error", "").endswith("?") and base() == antes, r)

# ----- con la app abierta: la pantalla se entera, no reescribe lo de Aurora, y su botón «Deshacer» funciona
T.abre(); T.espera("entering===1", 60); time.sleep(2)
r = llama("run", "v1", "crear_pedido", cliente="Nora Paz", pieza="Farol", maquina="resina", precio=350, anticipo=100); revisa("la pantalla ve el pedido nuevo", r.get("ok") and T.espera("D.orders.some(o=>o.t==='Farol'&&o.total===350&&due(o)===250&&o.tk.length===6)", 15), r)
hecho = base(); js("save();leer(true);save();0"); time.sleep(1); revisa("la pantalla no reescribe lo que anotó Aurora", base() == hecho, distinto(hecho, base())); T.foto("anotado")
revisa("sale en Hoy", js("document.querySelector('#tiles').textContent.includes('Farol')"), js("document.querySelector('#tiles').textContent")[:300])
if T.toca('[data-a^="unaur:"]', 2): revisa("«Deshacer» de Hoy lo quita completo", base() == antes and not js("D.orders.some(o=>o.t==='Farol')"), distinto(antes, base()))
r = llama("run", "v2", "deshacer_aurora"); revisa("ya deshecho, Aurora lo dice", not r.get("ok") and "ya estaba deshecho" in r.get("error", ""), r)
r = llama("run", "v3", "entregar_pedido", pedido="5"); revisa("la pantalla ve la entrega", r.get("ok") and T.espera("get('o5').st===3&&get('o5').out===HOY", 15), r); hecho = base(); js("save();leer(true);save();0"); time.sleep(1); revisa("y tampoco la reescribe", base() == hecho, distinto(hecho, base()))
js("(()=>{const o=get('o5');act('x',()=>{o.total=777})})()"); time.sleep(1); llama("run", "v4", "cambiar_pedido", pedido="5", precio=800); js("leer();get('o5').total=801;save();0"); time.sleep(1)
r = llama("run", "v5", "deshacer_aurora"); revisa("no pisa lo que cambiaste después", not r.get("ok") and js("leer();get('o5').total") == 801, r)
T.fin(); sys.exit(T.resumen())
