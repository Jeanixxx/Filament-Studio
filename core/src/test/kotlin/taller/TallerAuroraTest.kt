package taller

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Cada herramienta que el Taller le da a Aurora: hace lo que dice, se deshace exacto, no se repite y, con dudas, no cambia nada. */
class TallerAuroraTest {
    /** Una orden buena de cada herramienta que escribe, lo que debe quedar en la base y lo que debe decir. */
    private class Caso(vararg val datos: Pair<String, Any?>, val dice: String, val queda: TallerDePrueba.() -> Boolean)

    private val casos: Map<String, Caso> = mapOf(
        "crear_pedido" to Caso("cliente" to "Lupe Mora", "pieza" to "Portallaves", "maquina" to "láser", "cantidad" to 3, "precio" to "450", "fecha_entrega" to "el viernes", "anticipo" to 200, "whatsapp" to "5512345678", dice = "Creé el pedido #22 de Lupe Mora: 3 de Portallaves en láser por \$450, para el viernes 25 de diciembre. Dejó \$200 y debe \$250. También di de alta a Lupe Mora.") {
            uno("pedidos", 22)!!.let { it.ent("precio") == 45_000L && it.ent("piezas") == 3L && it.txt("estado") == "Nuevo" && it.ent("entrega") == dia(hoy.plusDays(3)) } && leer("tareas").count { it.ent("pedidoId") == 22L } == 4 &&
                leer("pagos").single { it.ent("pedidoId") == 22L }.ent("monto") == 20_000L && leer("clientes").single { it.txt("nombre") == "Lupe Mora" }.txt("telefono") == "5512345678"
        },
        "crear_cliente" to Caso("nombre" to "Lupe Mora", "whatsapp" to 5512345678L, dice = "Anoté el cliente «Lupe Mora» (5512345678).") { uno("clientes", 3)!!.txt("telefono") == "5512345678" },
        "registrar_pago" to Caso("pedido" to 12, "monto" to "100", dice = "Anoté \$100 al pedido #12 de Ana López. Le quedan \$200.") { uno("pagos", 4)!!.ent("monto") == 10_000L },
        "agregar_paso" to Caso("pedido" to "12", "paso" to "Barniz", dice = "Agregué el paso «Barniz» al pedido #12 de Ana López.") { uno("tareas", 8)!!.let { it.ent("pedidoId") == 12L && !it.si("hecha") } },
        "crear_prospecto" to Caso("nombre" to "Memo Gil", "producto" to "trofeos", "presupuesto" to 800, "interes" to "caliente", dice = "Anoté a Memo Gil como prospecto: trofeos, interesado, caliente, toca escribirle mañana.") { uno("prospectos", 4)!!.let { it.ent("presupuesto") == 80_000L && it.txt("calor") == "Caliente" && it.txt("etapa") == "Interesado" && !it.si("permiso") } },
        "registrar_gasto" to Caso("concepto" to "Filamento", "monto" to 260, "categoria" to "material", "dia" to "ayer", dice = "Anoté el gasto «Filamento» (\$260, Material, ayer).") { uno("gastos", 3)!!.let { it.ent("monto") == 26_000L && it.ent("fecha") == dia(hoy.minusDays(1), 12) } },
        "crear_gasto_fijo" to Caso("concepto" to "Internet", "monto" to "400", dice = "Anoté el gasto fijo «Internet» (\$400 al mes, Otros).") { uno("gastosFijos", 3)!!.ent("monto") == 40_000L },
        "registrar_gastos_fijos" to Caso(dice = "Registré \$1,500 de gastos fijos: Renta del local, \$1,500.") { leer("gastos").size == 3 && uno("gastos", 3)!!.txt("concepto") == "Renta del local" },
        "nuevo_recordatorio" to Caso("titulo" to "Pedir cajas", "cuando" to "mañana", "repite" to "cada mes", dice = "Anoté el recordatorio «Pedir cajas» (mañana, cada mes).") { uno("recordatorios", 3)!!.let { it.ent("fecha") == dia(hoy.plusDays(1)) && it.txt("repite") == "Mensual" } },
        "crear_material" to Caso("nombre" to "PETG negro", "maquina" to "filamento", "hay" to "1.5 kilos", "minimo" to 200, dice = "Anoté el material «PETG negro» (filamento, hay 1,500 g).") { uno("materiales", 5)!!.let { it.num("stock") == 1500.0 && it.num("minimo") == 200.0 && it.txt("unidad") == "g" } },
        "crear_proveedor" to Caso("nombre" to "Acrílicos Rey", "notas" to "Centro", dice = "Anoté el proveedor «Acrílicos Rey» (Centro).") { uno("proveedores", 3)!!.txt("notas") == "Centro" },
        "crear_mantenimiento" to Caso("tarea" to "Engrasar ejes", "maquina" to "filamento", "cada_horas" to 200, dice = "Anoté el mantenimiento «Engrasar ejes» (filamento, lleva 0 de 200 horas).") { uno("mantenimientos", 3)!!.num("cadaHoras") == 200.0 },
        "registrar_falla" to Caso("que_paso" to "Se atoró", "costo" to 50, "maquina" to "filamento", dice = "Anoté la falla «Se atoró» (\$50, merma, filamento, hoy).") { uno("fallas", 2)!!.ent("costo") == 5_000L },
        "crear_feria" to Caso("nombre" to "Tianguis", "dia" to "el sábado", dice = "Anoté la feria «Tianguis» (el sábado 26 de diciembre, vendió \$0, gastó \$0).") { uno("ferias", 2)!!.ent("fecha") == dia(hoy.plusDays(4)) },
        "apuntar_idea" to Caso("titulo" to "Maceta geométrica", "nota" to "en resina", dice = "Anoté la idea «Maceta geométrica» (en resina).") { uno("ideas", 2)!!.txt("estado") == "Idea" },
        "guardar_diseno" to Caso("nombre" to "Zorro", "licencia" to "comercial", dice = "Anoté el diseño «Zorro» (licencia comercial).") { uno("disenos", 2)!!.txt("licencia") == "Comercial" },
        "crear_publicacion" to Caso("titulo" to "Video de láser", "red" to "tiktok", "dia" to "2026-12-24", "fotos" to "carpeta láser", dice = "Anoté la publicación «Video de láser» (TikTok, el jueves 24 de diciembre, idea).") { uno("publicaciones", 2)!!.txt("material") == "carpeta láser" },
        "crear_promocion" to Caso("nombre" to "Día del Niño", "dia" to "30/4", dice = "Anoté la promoción «Día del Niño» (el viernes 30 de abril, faltan 129 días, avisa 30 días antes).") { uno("promociones", 2)!!.let { it.ent("mes") == 4L && it.ent("dia") == 30L } },
        "guardar_texto" to Caso("titulo" to "Gracias", "contenido" to "Gracias por tu compra", dice = "Anoté el texto «Gracias» (Gracias por tu compra).") { uno("textos", 2)!!.txt("tipo") == "Texto" },
        "crear_perfil" to Caso("nombre" to "Acrílico 3 mm", "maquina" to "láser", dice = "Anoté el perfil «Acrílico 3 mm» (láser).") { uno("perfiles", 3)!!.txt("unidad") == "mm/min" },
        "avanzar_pedido" to Caso("pedido" to "12", dice = "El pedido #12 de Ana López pasó a listo.") { uno("pedidos", 12)!!.txt("estado") == "Listo" && leer("tareas").filter { it.ent("pedidoId") == 12L }.all { it.si("hecha") } },
        "entregar_pedido" to Caso("pedido" to "jose", dice = "El pedido #20 de José Pérez pasó a entregado. Todavía debe \$900.") { uno("pedidos", 20)!!.txt("estado") == "Entregado" && uno("materiales", 2)!!.num("stock") == 650.0 && uno("salio", 20)!!.txt("dia") == "2026-12-22" },
        "regresar_pedido" to Caso("pedido" to 21, dice = "El pedido #21 de Rita Mar regresó de entregado a listo.") { uno("pedidos", 21)!!.txt("estado") == "Listo" && uno("materiales", 3)!!.num("stock") == 130.0 && uno("salio", 21) == null },
        "cambiar_pedido" to Caso("pedido" to "12", "precio" to 500, "fecha_entrega" to "2026-12-28", "cantidad" to 12, dice = "Pedido #12 de Ana López: cantidad 12 (antes 10); precio \$500 (antes \$400); entrega el lunes 28 de diciembre (antes hoy).") { uno("pedidos", 12)!!.let { it.ent("precio") == 50_000L && it.ent("piezas") == 12L && it.ent("entrega") == dia(hoy.plusDays(6)) } },
        "completar_paso" to Caso("pedido" to "15", dice = "Pedido #15 de Ana López: quedó hecho «Archivo»; van 1 de 3 pasos. Pasó a producción.") { uno("tareas", 5)!!.si("hecha") && uno("pedidos", 15)!!.txt("estado") == "En producción" },
        "cambiar_cliente" to Caso("cliente" to "Ana López", "nombre" to "Ana Lopes", dice = "En el cliente «Ana López»: nombre Ana Lopes (antes Ana López).") { uno("clientes", 1)!!.txt("nombre") == "Ana Lopes" && leer("pedidos").count { it.txt("cliente") == "Ana Lopes" } == 2 },
        "cambiar_prospecto" to Caso("prospecto" to "Carla Ruiz", "etapa" to "perdido", "motivo" to "precio", dice = "Prospecto Carla Ruiz: etapa perdido (antes interesado), porque precio.") { uno("prospectos", 1)!!.let { it.txt("etapa") == "Perdido" && it.txt("motivoPerdida") == "precio" && it["proximo"] == null && it.txt("calor") == "Frío" } },
        "avanzar_prospecto" to Caso("prospecto" to "Carla Ruiz", dice = "Carla Ruiz pasó de interesado a cotización enviada. Toca escribirle mañana.") { uno("prospectos", 1)!!.txt("etapa") == Etapas.COTIZADO },
        "ya_le_escribi" to Caso("prospecto" to "Carla Ruiz", dice = "Anoté que ya le escribiste a Carla Ruiz. El siguiente toca el jueves 24 de diciembre.") { uno("prospectos", 1)!!.let { it.ent("toques") == 1L && it.ent("sinRespuesta") == 1L } },
        "prospecto_respondio" to Caso("prospecto" to "Carla Soto", dice = "Anoté que Carla Soto respondió; quedó caliente y toca escribirle mañana.") { uno("prospectos", 2)!!.let { it.txt("calor") == "Caliente" && it.ent("proximo") == dia(hoy.plusDays(1), 9) } },
        "convertir_prospecto" to Caso("prospecto" to "Óscar", "precio" to 1200, "maquina" to "láser", dice = "Óscar Vela quedó como ganado. Creé el pedido #22 de Óscar Vela: 1 de letrero en láser por \$1,200, sin fecha de entrega.") { uno("prospectos", 3)!!.txt("etapa") == "Ganado" && uno("clientes", 3)!!.txt("telefono") == "5500000011" && uno("pedidos", 22)!!.txt("cliente") == "Óscar Vela" },
        "reponer_material" to Caso("material" to "PLA rojo", "cantidad" to "1 kilo", dice = "Sumé 1,000 g a PLA rojo; quedan 1,700 g.") { uno("materiales", 2)!!.num("stock") == 1700.0 },
        "descontar_material" to Caso("material" to "pla rojo", "cantidad" to 550.5, dice = "Desconté 550.5 g de PLA rojo; quedan 149.5 g. Ya está en su mínimo.") { uno("materiales", 2)!!.num("stock") == 149.5 },
        "cambiar_material" to Caso("material" to "resina", "hay" to "1 litro", "proveedor" to "Hilos MX", dice = "En el material «Resina gris»: hay 1,000 (antes 90); proveedor Hilos MX (antes nada).") { uno("materiales", 3)!!.let { it.num("stock") == 1000.0 && it.txt("proveedor") == "Hilos MX" } },
        "cambiar_proveedor" to Caso("proveedor" to "hilos", "nombre" to "Hilos y Más", dice = "En el proveedor «Hilos MX»: nombre Hilos y Más (antes Hilos MX).") { leer("materiales").count { it.txt("proveedor") == "Hilos y Más" } == 2 },
        "mantenimiento_hecho" to Caso("mantenimiento" to "fep", dice = "Anoté que ya se hizo «Revisar FEP» en resina; llevaba 6 horas y vuelve a tocar en 5.") { uno("mantenimientos", 2)!!.ent("desde") > dia(hoy) },
        "cambiar_mantenimiento" to Caso("mantenimiento" to "boquilla", "cada_horas" to "80", dice = "En el mantenimiento «Limpiar boquilla»: cada cuántas horas 80 (antes 100).") { uno("mantenimientos", 1)!!.num("cadaHoras") == 80.0 },
        "cambiar_falla" to Caso("falla" to "despegada", "tipo" to "reposición", dice = "En la falla «Figura despegada»: tipo Reposición (antes Merma).") { uno("fallas", 1)!!.txt("tipo") == "Reposición" },
        "cambiar_gasto" to Caso("gasto" to "boquillas", "monto" to 150, dice = "En el gasto «Boquillas»: monto \$150 (antes \$120).") { uno("gastos", 2)!!.ent("monto") == 15_000L },
        "cambiar_gasto_fijo" to Caso("gasto_fijo" to "renta", "monto" to "1,800", dice = "En el gasto fijo «Renta del local»: monto \$1,800 (antes \$1,500).") { uno("gastosFijos", 1)!!.ent("monto") == 180_000L },
        "completar_recordatorio" to Caso("recordatorio" to "camas", dice = "Listo, «Limpiar camas» quedó hecho; vuelve a tocar el lunes 28 de diciembre.") { uno("recordatorios", 2)!!.let { !it.si("hecho") && it.ent("fecha") == dia(hoy.plusDays(6)) } },
        "cambiar_recordatorio" to Caso("recordatorio" to "cinta", "cuando" to "pasado mañana", dice = "En el recordatorio «Comprar cinta»: cuando el jueves 24 de diciembre (antes hoy).") { uno("recordatorios", 1)!!.ent("fecha") == dia(hoy.plusDays(2)) },
        "cambiar_feria" to Caso("feria" to "bazar", "ventas" to 1500, dice = "En la feria «Bazar del Parque»: ventas \$1,500 (antes \$1,200).") { uno("ferias", 1)!!.ent("ventas") == 150_000L },
        "cambiar_idea" to Caso("idea" to "luna", "etapa" to "a la venta", dice = "En la idea «Lámpara de luna»: etapa A la venta (antes Idea).") { uno("ideas", 1)!!.txt("estado") == "A la venta" },
        "cambiar_diseno" to Caso("diseno" to "dragon", "licencia" to "personal", dice = "En el diseño «Dragón articulado»: licencia Personal (antes Sin revisar).") { uno("disenos", 1)!!.txt("licencia") == "Personal" },
        "cambiar_publicacion" to Caso("publicacion" to "tazas", "dia" to "mañana", dice = "En la publicación «Tazas nuevas»: día mañana (antes hoy).") { uno("publicaciones", 1)!!.ent("fecha") == dia(hoy.plusDays(1)) },
        "avanzar_publicacion" to Caso("publicacion" to "tazas", dice = "La publicación «Tazas nuevas» pasó de grabar a editar.") { uno("publicaciones", 1)!!.txt("estado") == "Editar" },
        "cambiar_promocion" to Caso("promocion" to "san valentin", "dia" to "13/2", "notas" to "corazones", dice = "En la promoción «San Valentín»: cae el sábado 13 de febrero; notas corazones (antes nada).") { uno("promociones", 1)!!.let { it.ent("dia") == 13L && it.ent("mes") == 2L } },
        "cambiar_texto" to Caso("texto" to "hashtags", "contenido" to "#laser #regalos", dice = "En el texto «Hashtags láser»: contenido #laser #regalos (antes #laser).") { uno("textos", 1)!!.txt("contenido") == "#laser #regalos" },
        "cambiar_perfil" to Caso("perfil" to "mdf", "notas" to "con aire", dice = "En el perfil «MDF 3 mm»: notas con aire (antes nada).") { uno("perfiles", 1)!!.txt("notas") == "con aire" },
        "poner_ajuste" to Caso("perfil" to "PLA", "ajuste" to "boquilla", "valor" to 215, dice = "En el perfil «PLA», Temp. boquilla (°C) quedó en 215 (antes 210).") { uno("ajustes", 1)!!.let { it.txt("valor") == "215" && it.txt("nombre") == "Temp. boquilla (°C)" } },
        "poner_capa" to Caso("perfil" to "mdf", "velocidad" to 3000, "potencia" to 20, "modo" to "relleno", dice = "En el perfil «MDF 3 mm» agregué la capa 01 Fill a 3,000 mm/min y 20%.") { uno("capas", 2)!!.let { it.txt("etiqueta") == "C02" && it.num("velocidad") == 3000.0 } },
        "cambiar_tarifa" to Caso("tarifa" to "ganancia", "valor" to 45, dice = "Margen por defecto (%) quedó en 45 (antes 50).") { uno("tarifas", "margen")!!.num("value") == 45.0 },
        "cancelar_pedido" to Caso("pedido" to "12", dice = "Borré el pedido #12 de Ana López, Llaveros láser, con sus pagos por \$100.") { uno("pedidos", 12) == null && leer("pagos").none { it.ent("pedidoId") == 12L } && leer("tareas").none { it.ent("pedidoId") == 12L } },
        "borrar_pago" to Caso("pedido" to "rita", "monto" to 50, dice = "Borré el pago de \$50 del pedido #21 de Rita Mar. Ahora debe \$230.") { uno("pagos", 2) == null && uno("pagos", 3) != null },
        "borrar" to Caso("que" to "gasto", "cual" to "boquillas", dice = "Borré el gasto «Boquillas» (\$120, Refacciones, ayer).") { uno("gastos", 2) == null && leer("gastos").size == 1 },
    )

    // ---------------------------------------------------------------- todo el catálogo, parejo

    @Test fun ningunaHerramientaSeQuedaSinPrueba() {
        val escriben = CatalogoAurora.herramientas.filter { it.escribe }.map { it.nombre } - CatalogoAurora.DESHACER
        assertEquals(escriben.toSet(), casos.keys)
        assertEquals(CatalogoAurora.herramientas.filter { !it.escribe }.map { it.nombre }.toSet(), leen.keys)
    }

    @Test fun cadaUnaHaceLoQueDiceSeDeshaceExactoYNoSeRepite() = casos.forEach { (nombre, c) ->
        val t = TallerDePrueba(); val antes = t.foto()
        val r = t.corre("x", nombre, *c.datos)
        assertEquals("""{"ok":true,"message":"${c.dice}"}""", r, nombre)
        assertTrue(c.queda(t), "$nombre: no quedó lo que debía")
        val hecho = t.foto(); assertNotEquals(antes, hecho, nombre)
        assertEquals("orden:x", t.hoyAnoto.single().deshacer, nombre)
        // La misma orden otra vez: la misma respuesta, sin tocar nada.
        assertEquals(r, t.corre("x", nombre, *c.datos), nombre); assertEquals(hecho, t.foto(), nombre); assertEquals(1, t.veces, nombre)
        // Deshacer la deja idéntica, y solo se puede una vez.
        assertTrue(t.corre("d1", CatalogoAurora.DESHACER).startsWith("""{"ok":true,"message":"Deshice esto: """), nombre)
        assertEquals(antes, t.foto(), "$nombre no se deshizo exacto"); assertTrue(t.hoyAnoto.isEmpty(), nombre)
        assertTrue(t.corre("d2", CatalogoAurora.DESHACER).startsWith("""{"ok":false,"error":"Eso ya estaba deshecho: """), nombre)
        assertEquals(antes, t.foto(), nombre)
        // Deshacer lo deshecho lo vuelve a poner tal cual.
        assertTrue(t.corre("d3", CatalogoAurora.DESHACER, "orden" to "d1").startsWith("""{"ok":true,"message":"Volví a ponerlo: """), nombre)
        assertEquals(hecho, t.foto(), nombre); assertEquals("orden:x", t.hoyAnoto.single().deshacer, nombre)
    }

    /** Sin datos, o con un nombre que no existe, ninguna adivina: pregunta y no cambia nada. */
    @Test fun sinDatosNingunaAdivina() = CatalogoAurora.herramientas.filter { it.escribe && it.nombre != "registrar_gastos_fijos" }.forEach { h ->
        val t = TallerDePrueba(); val p = t.niega(h.nombre)
        assertTrue(p.isNotBlank() && p.length < 300, "${h.nombre}: $p")
        h.datos.keys.firstOrNull { !h.datos.getValue(it).startsWith("(opcional)") }?.let { k ->
            if (h.clase != Clase.CREA && k != "que") assertTrue(TallerDePrueba().niega(h.nombre, *(casos.getValue(h.nombre).datos.toMap() + (k to "Xochiquétzal")).toList().toTypedArray()).isNotBlank(), h.nombre)
        }
    }

    /** Toda create o change debe poder deshacerse: si no, Aurora no puede hacerla de una vez. */
    @Test fun elCatalogoCumpleElContratoV2() {
        val json = CatalogoAurora.json()
        val vistas = Regex("""\{"name":"(\w+)","description":"[^"]+","effect":"(read|write)","params":\{[^}]*\}(?:,"kind":"(create|change|delete)")?(,"undo":true)?(?:,"confirm":"([^"]+)")?\}""").findAll(json).map { it.groupValues }.toList()
        assertEquals(CatalogoAurora.herramientas.map { it.nombre }, vistas.map { it[1] })
        vistas.forEach { v ->
            val (nombre, efecto, clase, undo, confirma) = v.drop(1)
            if (efecto == "read") assertEquals("", clase + undo + confirma, nombre)
            else {
                assertTrue(clase.isNotEmpty(), "$nombre no dice su kind")
                if (clase != "delete") assertEquals(",\"undo\":true", undo, "$nombre es $clase y no tiene undo")
                assertTrue(confirma.endsWith("?"), nombre)
            }
        }
        assertEquals(setOf("cancelar_pedido", "borrar_pago", "borrar"), vistas.filter { it[3] == "delete" }.map { it[1] }.toSet())
        assertTrue("\"${CatalogoAurora.DESHACER}\"" in json)
        CatalogoAurora.herramientas.forEach { h ->
            assertTrue(Regex("[a-z]+(_[a-z]+)*").matches(h.nombre), h.nombre)
            h.datos.forEach { (k, v) -> assertTrue(Regex("[a-z]+(_[a-z]+)*").matches(k) && v.isNotBlank() && !v.contains("(opcional)", ignoreCase = true).and(!v.startsWith("(opcional) ")), "${h.nombre}.$k = $v") }
        }
    }

    /** Las doce de la 0.8 siguen con su nombre y sus datos: el hub viejo las usa igual. */
    @Test fun loDeLaV1NoSeRompe() {
        val v1 = mapOf("resumen_de_hoy" to "", "pedidos_pendientes" to "cliente", "cobros_pendientes" to "", "materiales_por_acabarse" to "", "seguimientos_de_hoy" to "", "ventas_del_mes" to "", "registrar_pago" to "pedido monto", "avanzar_pedido" to "pedido", "entregar_pedido" to "pedido",
            "nuevo_recordatorio" to "titulo cuando", "registrar_gasto" to "concepto monto categoria", "apuntar_idea" to "titulo nota")
        v1.forEach { (n, datos) -> val h = CatalogoAurora.buscar(n)!!; assertTrue(h.datos.keys.containsAll(datos.split(" ").filter { it.isNotEmpty() }), n) }
        val t = TallerDePrueba()
        t.haz("registrar_gasto", "concepto" to "Taxi", "monto" to "80", "categoria" to "transporte") // una categoría rara va a Otros
        assertEquals("Otros", t.uno("gastos", 3)!!.txt("categoria"))
    }

    // ---------------------------------------------------------------- las que solo leen

    private val leen: Map<String, Pair<Array<Pair<String, Any?>>, String>> = mapOf(
        "resumen_de_hoy" to (arrayOf<Pair<String, Any?>>() to "Hoy en el taller: 2 entrega(s) para hoy, 1 atrasada(s): José Pérez (Figura), Ana López (Llaveros láser); por cobrar \$1,400; recordatorios: Comprar cinta, Limpiar camas; escribir a 1 cliente(s): Carla Ruiz; publicar: Tazas nuevas; mantenimiento: Revisar FEP; material bajo: Resina gris."),
        "pedidos_pendientes" to (arrayOf<Pair<String, Any?>>("cliente" to "ana") to "2 pedido(s) sin entregar: #12 Ana López, Llaveros láser, en producción, entrega hoy, debe \$300; #15 Ana López, Taza, nuevo, entrega el viernes 25 de diciembre, debe \$200."),
        "ver_pedido" to (arrayOf<Pair<String, Any?>>("pedido" to "#12") to "Pedido #12 de Ana López: 10 de Llaveros láser, en láser, en producción; entrega hoy; cuesta \$400, ha pagado \$100 y debe \$300; va en 1 de 4 pasos, sigue corte y grabado; usa 100 cm² de MDF 3 mm; llegó por Feria."),
        "cobros_pendientes" to (arrayOf<Pair<String, Any?>>() to "Por cobrar \$1,580 en 4 pedido(s): #20 José Pérez, \$900; #12 Ana López, \$300; #15 Ana López, \$200; #21 Rita Mar, \$180 (ya entregado)."),
        "ventas_del_mes" to (arrayOf<Pair<String, Any?>>("mes" to "diciembre") to "Este mes: cobrado \$220, gastado \$570, ganancia -\$350. Llevas 2% de la meta de \$10,000."),
        "cotizar" to (arrayOf<Pair<String, Any?>>("gramos" to 50, "horas" to "3", "cantidad" to 2) to "2 piezas de 50 g y 3 h de filamento: \$102 cada una, \$204 en total. Te cuesta \$102 y ganas \$102 (50%). No cuenta tu trabajo a mano. Es solo la cuenta; no guardé nada."),
        "ver_clientes" to (arrayOf<Pair<String, Any?>>("cliente" to "Ana") to "Ana López: WhatsApp 55 0000 0001; 2 pedido(s) por \$600; debe \$500. Sin entregar: #12 Llaveros láser; #15 Taza."),
        "ver_prospectos" to (arrayOf<Pair<String, Any?>>() to "3 prospecto(s) abiertos: Carla Ruiz, letrero, interesado, toca escribirle hoy; Carla Soto, letrero, cotización enviada, toca escribirle el jueves 24 de diciembre; Óscar Vela, letrero, seguimiento."),
        "seguimientos_de_hoy" to (arrayOf<Pair<String, Any?>>() to "Hoy toca escribir a 1: Carla Ruiz, letrero, interesado. Los mensajes los mandas tú desde Seguimiento."),
        "ver_materiales" to (arrayOf<Pair<String, Any?>>("material" to "PLA") to "2 materiales: PLA rojo, filamento, hay 700 g, Hilos MX; PLA azul, filamento, hay 300 g, Hilos MX."),
        "materiales_por_acabarse" to (arrayOf<Pair<String, Any?>>() to "Material por acabarse: Resina gris, quedan 90 ml."),
        "ver_proveedores" to (arrayOf<Pair<String, Any?>>() to "2 proveedores: Hilos MX, 5500000009, PLA a \$260; Maderas Sol."),
        "ver_mantenimientos" to (arrayOf<Pair<String, Any?>>() to "2 mantenimientos: Revisar FEP, resina, lleva 6 de 5 horas; Limpiar boquilla, filamento, lleva 6 de 100 horas."),
        "ver_fallas" to (arrayOf<Pair<String, Any?>>() to "1 falla este mes por \$80: Figura despegada, \$80, merma, resina, ayer."),
        "ver_gastos" to (arrayOf<Pair<String, Any?>>() to "2 gastos este mes por \$570: Luz, \$450, Luz, ayer; Boquillas, \$120, Refacciones, ayer."),
        "ver_gastos_fijos" to (arrayOf<Pair<String, Any?>>() to "2 gastos fijos: Renta del local, \$1,500 al mes, Renta; Luz, \$450 al mes, Luz."),
        "ver_recordatorios" to (arrayOf<Pair<String, Any?>>() to "2 recordatorios: Limpiar camas, el lunes 14 de diciembre, cada semana; Comprar cinta, hoy."),
        "ver_ferias" to (arrayOf<Pair<String, Any?>>() to "1 feria: Bazar del Parque, ayer, vendió \$1,200, gastó \$300."),
        "ver_ideas" to (arrayOf<Pair<String, Any?>>() to "1 idea: Lámpara de luna."),
        "ver_disenos" to (arrayOf<Pair<String, Any?>>() to "1 diseño: Dragón articulado, licencia sin revisar, Printables."),
        "ver_publicaciones" to (arrayOf<Pair<String, Any?>>() to "1 publicación: Tazas nuevas, Instagram, hoy, grabar."),
        "ver_promociones" to (arrayOf<Pair<String, Any?>>() to "1 promoción: San Valentín, el domingo 14 de febrero, faltan 54 días, avisa 30 días antes."),
        "ver_textos" to (arrayOf<Pair<String, Any?>>() to "1 texto: Hashtags láser, #laser."),
        "ver_perfiles" to (arrayOf<Pair<String, Any?>>("perfil" to "mdf") to "1 perfil: MDF 3 mm, láser, capa 00 Line a 600 mm/min y 80%."),
        "ver_tarifas" to (arrayOf<Pair<String, Any?>>("tarifa" to "ganancia") to "Margen por defecto (%): 50."),
    )

    @Test fun lasQueLeenDicenLoQueHayYNoTocanNada() = leen.forEach { (nombre, caso) ->
        val t = TallerDePrueba(); val antes = t.foto()
        assertEquals("""{"ok":true,"message":"${caso.second}"}""", t.corre("x", nombre, *caso.first), nombre)
        assertEquals(antes, t.foto(), nombre); assertEquals(0, t.veces, nombre); assertTrue(t.hoyAnoto.isEmpty(), nombre)
    }

    @Test fun conElTallerVacioNingunaTruena() = CatalogoAurora.herramientas.forEach { h ->
        val t = TallerDePrueba().apply { base.values.forEach { it.clear() } }
        val datos = (casos[h.nombre]?.datos ?: leen[h.nombre]?.first ?: arrayOf()); val r = t.corre("x", h.nombre, *datos)
        assertTrue(r.startsWith("{\"ok\":"), "${h.nombre}: $r")
    }

    // ---------------------------------------------------------------- lo ambiguo se pregunta

    @Test fun loAmbiguoSePreguntaYNoCambiaNada() {
        val t = TallerDePrueba()
        assertEquals("Hay 2 pedidos que coinciden: #12 Ana López, Llaveros láser; #15 Ana López, Taza. ¿Cuál número?", t.niega("registrar_pago", "pedido" to "Ana", "monto" to 50))
        assertEquals("Hay 2 que coinciden con «Carla»: ¿Carla Ruiz o Carla Soto?", t.niega("avanzar_prospecto", "prospecto" to "Carla"))
        assertEquals("Hay 2 que coinciden con «pla»: ¿PLA rojo o PLA azul?", t.niega("descontar_material", "material" to "pla", "cantidad" to 10))
        assertEquals("Hay 2 ajustes que coinciden: ¿Temp. boquilla (°C) o Temp. cama (°C)?", t.niega("poner_ajuste", "perfil" to "PLA", "ajuste" to "temp", "valor" to 1))
        // Un apellido que no es: se parece a Ana López, pero no se le cobra a ella.
        assertTrue(t.niega("registrar_pago", "pedido" to "Ana Torres", "monto" to 50).startsWith("No encontré el pedido «Ana Torres». Lo más parecido: #"))
        assertEquals("No encontré el material «PLA verde». ¿Será PLA rojo o PLA azul?", t.niega("reponer_material", "material" to "PLA verde", "cantidad" to 10))
        assertTrue("¿Cuántos pesos son?" in t.niega("registrar_gasto", "concepto" to "Taxi", "monto" to "como cien"))
        assertTrue("¿Cuántos pesos son?" in t.niega("registrar_gasto", "concepto" to "Taxi", "monto" to "1,5"))
        assertEquals("El pedido #12 de Ana López debe \$300; no anoté \$400. ¿De cuánto fue?", t.niega("registrar_pago", "pedido" to "12", "monto" to 400))
        assertEquals("De PLA azul solo hay 300 g, y me dices 500. ¿Cuánto se gastó?", t.niega("descontar_material", "material" to "PLA azul", "cantidad" to 500))
        assertEquals("Ese material se lleva en g. ¿Cuánto es, en g?", t.niega("reponer_material", "material" to "PLA azul", "cantidad" to "2 rollos"))
        assertEquals("Ese día ya pasó. ¿Para cuándo lo anoto?", t.niega("nuevo_recordatorio", "titulo" to "Algo", "cuando" to "2026-12-01"))
        assertEquals("Mañana todavía no llega. ¿Qué día fue?", t.niega("registrar_gasto", "concepto" to "Taxi", "monto" to 5, "dia" to "mañana"))
        assertEquals("Ya está el material «PLA rojo» (filamento, hay 700 g, Hilos MX). ¿Quieres cambiarle algo a ese?", t.niega("crear_material", "nombre" to "pla rojo", "maquina" to "filamento"))
        assertEquals("Ana López tiene pedidos guardados, así que no lo borro. ¿Quieres cambiarle algo?", t.niega("borrar", "que" to "cliente", "cual" to "Ana López"))
        assertTrue("tiene 2 pagos" in t.niega("borrar_pago", "pedido" to "21"))
        assertTrue("ya estaba así" in t.niega("cambiar_material", "material" to "PLA rojo", "hay" to 700))
        assertTrue(t.niega("cambiar_feria", "feria" to "bazar").startsWith("¿Qué le cambio a la feria «Bazar del Parque»: nombre, día, ventas"))
        assertEquals("No tengo «imprenta». ¿En qué máquina: Láser, Resina, Filamento o Plotter?", t.niega("crear_perfil", "nombre" to "X", "maquina" to "imprenta"))
        assertEquals(0, t.veces)
        assertEquals("El Taller no tiene «borrar_todo».", Regex(""""error":"(.*)"""").find(t.corre("z", "borrar_todo"))!!.groupValues[1])
    }

    // ---------------------------------------------------------------- pedidos y clientes

    @Test fun crearPedidoReconoceAlClienteYDaDeAltaAlNuevo() {
        val t = TallerDePrueba(); fun pide(c: String, vararg mas: Pair<String, Any?>) = arrayOf("cliente" to c, "pieza" to "Llavero", "maquina" to "láser", "precio" to 100, *mas)
        assertTrue(" de Ana López: " in t.haz("crear_pedido", *pide("ana"))); assertEquals(2, t.leer("clientes").size)
        assertTrue(" de José Pérez: " in t.haz("crear_pedido", *pide("Jose Perez"))) // solo salía en un pedido
        assertTrue("di de alta a Ana Torres" in t.haz("crear_pedido", *pide("Ana Torres"))); assertEquals("Ana Torres", t.uno("clientes", 3)!!.txt("nombre"))
        assertEquals("Hay 2 que coinciden con «Ana»: ¿Ana López o Ana Torres? ¿O es cliente nuevo?", t.niega("crear_pedido", *pide("Ana")))
        assertTrue("di de alta a Ana." in t.haz("crear_pedido", *pide("Ana", "cliente_nuevo" to true)))
        assertTrue("ya tiene el WhatsApp" in t.niega("crear_pedido", *pide("Ana López", "whatsapp" to "5599999999")))
        assertTrue("¿Me lo repites" in t.niega("crear_pedido", *pide("Nadie", "whatsapp" to "123")))
        assertTrue("es más que el total" in t.niega("crear_pedido", *pide("Ana López", "anticipo" to 150)))
        assertTrue(t.niega("crear_pedido", *pide("Ana López", "precio_pieza" to 30, "cantidad" to 2)).startsWith("2 por \$30 son \$60, no \$100."))
        assertEquals("¿En cuánto queda todo el pedido, en pesos?", t.niega("crear_pedido", "cliente" to "Ana López", "pieza" to "Taza", "maquina" to "resina"))
        assertEquals("¿En qué máquina: láser, resina, filamento o plotter?", t.niega("crear_pedido", "cliente" to "Ana López", "pieza" to "Taza", "precio" to 80))
    }

    /** Con medidas, el pedido nace igual que desde Cotizar: mismo precio, costo, consumo con merma y horas. */
    @Test fun crearPedidoConMedidasGuardaLaCotizacion() {
        val t = TallerDePrueba()
        val m = t.haz("crear_pedido", "cliente" to "Beto", "pieza" to "Dragón", "material" to "PLA rojo", "gramos" to 100, "horas" to 5, "minutos_trabajo" to 10, "cantidad" to 2, "ganancia" to 40)
        val p = t.uno("pedidos", 22)!!; val costo = Pricing.filamento(FilamentoInput(100.0, 50.0, 8.0, 5.0, 800.0, 10.0, 150.0))
        assertEquals(2 * costo, p.ent("costo")); assertEquals(2 * Pricing.precioConMargen(costo, 40.0), p.ent("precio")); assertEquals(216.0, p.num("consumo")); assertEquals(10.0, p.num("horasMaquina")); assertEquals(2L, p["materialId"])
        assertTrue("2 de Dragón en filamento por ${Decir.pesos(p.ent("precio"))}" in m, m)
        // La merma ya cuenta en el inventario al entregar, y regresa al deshacer.
        t.haz("entregar_pedido", "pedido" to 22); assertEquals(484.0, t.uno("materiales", 2)!!.num("stock")); t.haz(CatalogoAurora.DESHACER); assertEquals(700.0, t.uno("materiales", 2)!!.num("stock"))
        assertEquals("PLA rojo es de filamento, no de láser. ¿En qué máquina va?", t.niega("crear_pedido", "cliente" to "Beto", "pieza" to "X", "material" to "PLA rojo", "maquina" to "láser", "precio" to 1))
    }

    @Test fun cotizarUsaLasCuentasDeLaPantallaYPideLoQueFalta() {
        val t = TallerDePrueba()
        assertEquals("¿Cuántas horas de impresora lleva cada pieza?", t.niega("cotizar", "gramos" to 50))
        assertEquals("¿En qué máquina: láser, resina, filamento o plotter?", t.niega("cotizar"))
        fun total(vararg d: Pair<String, Any?>) = Regex("""\$([\d,.]+) en total""").find(t.haz("cotizar", *d))!!.groupValues[1].replace(",", "").toDouble()
        fun con(costo: Long) = Pricing.precioConMargen(costo, 50.0) / 100.0
        assertEquals(con(Pricing.laser(LaserInput(20.0, 10.0, 5.0, 15.0, 12.0, 200.0, 5.0, 150.0))), total("maquina" to "láser", "largo_cm" to 20, "ancho_cm" to 10, "minutos_laser" to 12, "minutos_trabajo" to 5))
        assertEquals(con(Pricing.resina(ResinaInput(30.0, 120.0, 10.0, 2.0, 1500.0, 500.0, 0.0, 150.0))), total("mililitros" to 30, "horas" to 2))
        assertEquals(con(Pricing.plotter(PlotterInput(30.0, 20.0, 10.0, 3.0, 1.0, 10.0, 150.0))), total("maquina" to "vinil", "largo_cm" to 30, "ancho_cm" to 20, "minutos_trabajo" to 10))
        t.haz("cambiar_tarifa", "tarifa" to "filamento por gramo", "valor" to "1"); assertEquals(con(Pricing.filamento(FilamentoInput(50.0, 100.0, 8.0, 3.0, 800.0, 0.0, 150.0))), total("gramos" to 50, "horas" to 3))
        t.haz(CatalogoAurora.DESHACER); assertNull(t.uno("tarifas", "filamento_gr")) // no estaba guardada: vuelve a la de fábrica
    }

    @Test fun cambiarPedidoEntregadoMueveSuMaterial() {
        val t = TallerDePrueba(); val antes = t.foto()
        t.haz("cambiar_pedido", "pedido" to 21, "consumo" to 60); assertEquals(70.0, t.uno("materiales", 3)!!.num("stock"))
        t.haz(CatalogoAurora.DESHACER); assertEquals(antes, t.foto())
        t.haz("cambiar_pedido", "pedido" to "20", "etapa" to "entregado", "cliente" to "Beto"); assertEquals(650.0, t.uno("materiales", 2)!!.num("stock")); assertEquals("Beto Cruz", t.uno("pedidos", 20)!!.txt("cliente"))
        t.haz(CatalogoAurora.DESHACER); assertEquals(antes, t.foto())
        assertEquals("No encontré al cliente «Nora». ¿Lo doy de alta?", t.niega("cambiar_pedido", "pedido" to "20", "cliente" to "Nora"))
        t.haz("cambiar_pedido", "pedido" to "12", "fecha_entrega" to "sin fecha"); assertNull(t.uno("pedidos", 12)!!["entrega"])
        assertTrue("Ojo: ya pagó \$100." in t.haz("cambiar_pedido", "pedido" to "12", "precio" to 50))
        assertTrue("no va antes" in t.niega("regresar_pedido", "pedido" to 12, "etapa" to "listo"))
    }

    @Test fun losPasosVanEnOrden() {
        val t = TallerDePrueba(); fun hechos() = t.leer("tareas").filter { it.ent("pedidoId") == 12L }.map { it.si("hecha") }
        t.haz("completar_paso", "pedido" to 12, "paso" to "acabado"); assertEquals(listOf(true, true, true, false), hechos())
        t.haz("completar_paso", "pedido" to 12, "paso" to "corte", "hecho" to false); assertEquals(listOf(true, false, false, false), hechos())
        repeat(2) { t.haz(CatalogoAurora.DESHACER, "orden" to if (it == 0) "o2" else "o1") }; assertEquals(listOf(true, false, false, false), hechos())
    }

    @Test fun pagarTodoOLaMitadYLoEntregadoTambien() {
        val t = TallerDePrueba()
        assertEquals("Anoté \$180 al pedido #21 de Rita Mar. Ya quedó pagado.", t.haz("registrar_pago", "pedido" to "Rita", "monto" to "todo"))
        t.haz("registrar_pago", "pedido" to "jose", "monto" to "la mitad", "dia" to "ayer"); assertEquals(45_000L, t.uno("pagos", 5)!!.ent("monto")); assertEquals(t.dia(t.hoy.minusDays(1), 12), t.uno("pagos", 5)!!.ent("fecha"))
    }

    @Test fun lasCantidadesSePasanALaUnidadDelMaterial() {
        fun en(u: String, v: Any) = Datos(mapOf("c" to v), java.time.LocalDate.of(2026, 12, 22)).cantidad("c", u)
        assertEquals(200.0, en("g", 200)); assertEquals(200.0, en("g", "200 gramos")); assertEquals(1500.0, en("g", "1.5 kg")); assertEquals(500.0, en("ml", "0.5 litros")); assertEquals(1.5, en("kg", "1500 g"))
        assertEquals(300.0, en("cm²", "300 cm2")); assertEquals(300.0, en("cm²", "300 centímetros cuadrados")); assertEquals(4.0, en("hojas", "4 hojas"))
        listOf("g" to "2 litros", "ml" to "3 kilos", "g" to "media", "cm²" to "2 hojas").forEach { (u, v) -> assertTrue(runCatching { en(u, v) }.exceptionOrNull() is Pregunta, "$v en $u") }
    }

    @Test fun verPedidoPrefiereElQueNoSeHaEntregado() {
        val t = TallerDePrueba(); t.haz("entregar_pedido", "pedido" to 15)
        assertTrue(t.haz("ver_pedido", "pedido" to "Ana").startsWith("Pedido #12 de Ana López")); assertTrue("ya" !in t.haz("ver_pedido", "pedido" to "Rita")) // si solo hay entregados, ese
    }

    @Test fun unNombreConPuntoNoDejaDosPuntos() {
        val t = TallerDePrueba(); t.haz("cambiar_cliente", "cliente" to "Ana López", "nombre" to "Ana L.")
        assertEquals("Anoté \$50 al pedido #12 de Ana L. Le quedan \$250.", t.haz("registrar_pago", "pedido" to 12, "monto" to 50))
    }

    @Test fun convertirProspectoSinPedidoSoloLoHaceCliente() {
        val t = TallerDePrueba()
        assertEquals("Carla Ruiz quedó como ganado y ya es cliente.", t.haz("convertir_prospecto", "prospecto" to "Carla Ruiz")); assertEquals(4, t.leer("pedidos").size); assertEquals(3, t.leer("clientes").size)
        assertEquals("¿En cuánto queda el pedido, y en qué máquina va?", t.niega("convertir_prospecto", "prospecto" to "Carla Soto", "anticipo" to 100))
    }

    @Test fun borrarCadaCosaYDeshacerlo() = mapOf("cliente" to "Beto", "prospecto" to "Óscar", "gasto" to "luz", "gasto fijo" to "renta", "recordatorio" to "cinta", "material" to "PLA rojo", "proveedor" to "hilos", "mantenimiento" to "FEP", "falla" to "figura", "feria" to "bazar", "idea" to "luna",
        "diseño" to "dragón", "publicación" to "tazas", "texto" to "hashtags", "promoción" to "valentín", "perfil" to "PLA", "capa" to "mdf capa 00", "ajuste" to "cama", "paso" to "acabado").also { assertEquals(Cosas.borrables.map { c -> c.que }.toSet(), it.keys) }.forEach { (que, cual) ->
        val t = TallerDePrueba(); val antes = t.foto(); val m = t.haz("borrar", "que" to que, "cual" to cual)
        assertTrue(m.startsWith("Borré "), m); assertNotEquals(antes, t.foto(), que); assertEquals(antes.size, t.foto().size)
        if (que == "perfil") assertTrue(t.leer("ajustes").isEmpty()) // se van con su perfil
        t.haz(CatalogoAurora.DESHACER); assertEquals(antes, t.foto(), que)
    }

    // ---------------------------------------------------------------- deshacer

    @Test fun deshacerNoPisaLoQueJeanCambioDespues() {
        val t = TallerDePrueba()
        t.haz("cambiar_pedido", "pedido" to 12, "precio" to 500); t.pon("pedidos", *(t.uno("pedidos", 12)!! + ("precio" to 60_000L)).toList().toTypedArray())
        assertTrue(t.niega(CatalogoAurora.DESHACER).startsWith("No lo deshice porque cambió después")); assertEquals(60_000L, t.uno("pedidos", 12)!!.ent("precio"))
        // Si cambió otra cosa del mismo pedido, se regresa solo lo de Aurora.
        t.haz("cambiar_pedido", "pedido" to 20, "precio" to 500); t.pon("pedidos", *(t.uno("pedidos", 20)!! + ("piezas" to 7L)).toList().toTypedArray())
        t.haz(CatalogoAurora.DESHACER); t.uno("pedidos", 20)!!.let { assertEquals(90_000L, it.ent("precio")); assertEquals(7L, it.ent("piezas")) }
        // Lo que Jean ya borró no se resucita ni se da por deshecho.
        t.haz("apuntar_idea", "titulo" to "Zorro"); t.base.getValue("ideas").remove("2")
        assertTrue(t.niega(CatalogoAurora.DESHACER).startsWith("Eso ya no está en el Taller"))
    }

    @Test fun unPedidoCreadoYaConAbonoNoSeQuita() {
        val t = TallerDePrueba(); t.haz("crear_pedido", "cliente" to "Ana López", "pieza" to "Caja", "maquina" to "láser", "precio" to 100); val creado = t.ultima
        t.haz("registrar_pago", "pedido" to 22, "monto" to 50); val pago = t.ultima
        assertTrue("cambió después" in t.niega(CatalogoAurora.DESHACER, "orden" to creado))
        t.haz(CatalogoAurora.DESHACER, "orden" to pago); t.haz(CatalogoAurora.DESHACER, "orden" to creado); assertNull(t.uno("pedidos", 22))
    }

    /** Dos entregas del mismo material: deshacer la primera regresa lo suyo sin tocar lo de la segunda. */
    @Test fun deshacerUnaEntregaRespetaElMaterialDeLaOtra() {
        val t = TallerDePrueba(); t.haz("entregar_pedido", "pedido" to 20); val primera = t.ultima; t.haz("entregar_pedido", "pedido" to 15)
        assertEquals(569.5, t.uno("materiales", 2)!!.num("stock")); t.haz(CatalogoAurora.DESHACER, "orden" to primera)
        assertEquals(619.5, t.uno("materiales", 2)!!.num("stock")); assertEquals(Estados.LISTO, t.uno("pedidos", 20)!!.txt("estado")); assertEquals(Estados.ENTREGADO, t.uno("pedidos", 15)!!.txt("estado"))
    }

    @Test fun deshacerSoloTocaLoDeAuroraYGuardaVarias() {
        val t = TallerDePrueba(); assertEquals("Aurora no ha anotado nada en el Taller que se pueda deshacer.", t.niega(CatalogoAurora.DESHACER))
        val antes = t.foto(); val ids = (1..40).map { t.haz("apuntar_idea", "titulo" to "Idea número $it"); t.ultima }; assertEquals(40, t.hoyAnoto.size)
        assertTrue(t.niega(CatalogoAurora.DESHACER, "orden" to "no-existe").startsWith("Ya no tengo esa orden"))
        ids.shuffled(kotlin.random.Random(7)).forEach { t.haz(CatalogoAurora.DESHACER, "orden" to it) }; assertEquals(antes, t.foto()); assertTrue(t.hoyAnoto.isEmpty())
        // Desde el botón de Hoy es lo mismo.
        t.haz("apuntar_idea", "titulo" to "Una más"); val id = t.hoyAnoto.single().deshacer.removePrefix("orden:"); assertTrue(t.desde(id).ok); assertEquals(antes, t.foto()); assertFalse(t.desde(id).ok)
    }

    @Test fun laLibretaSeGuardaCompletaYAguantaBasura() {
        val raro = mapOf<String, Any?>("id" to 1L, "a" to "coma, tab\t; | : ~ = ñ «»\nsalto", "b" to null, "c" to 0.1 + 0.2, "d" to true, "e" to "")
        val l = Libreta(maximo = 2); listOf("0", "1", "2", "tres; con | cosas\t").forEachIndexed { i, id -> l.anotar(Orden(id, i.toLong(), "texto\n$i", listOf(Cambio("t", "1", null, raro), Cambio("t", "1", raro, null, setOf("c", "a"))), if (i == 3) "2" else "", i == 1)) }
        val copia = Libreta.cargar(l.codificar() + "\nbasura\tque no se entiende", maximo = 2); assertEquals(l.ordenes, copia.ordenes); assertEquals(listOf("1", "2", "tres; con | cosas\t"), copia.ordenes.map { it.id }); assertEquals("2", copia.ultima()!!.id)
        assertTrue(Libreta.cargar(null).ordenes.isEmpty())
    }

    // ---------------------------------------------------------------- reglas de la casa

    /** Aurora nunca manda mensajes: ni una herramienta lo ofrece ni el código que la atiende sabe abrir WhatsApp o salir a internet. */
    @Test fun ningunaHerramientaMandaMensajes() {
        assertTrue(CatalogoAurora.herramientas.none { Regex("^(enviar|mandar|escribir|publicar|llamar)").containsMatchIn(it.nombre) })
        val fuentes = File("src/main/kotlin/taller").listFiles()!!.filter { it.name.startsWith("Aurora") || it.name == "TallerAurora.kt" } + listOf("AuroraTaller", "AuroraProvider", "AuroraConexion").map { File("../app/src/main/kotlin/mx/taller/app/$it.kt") }
        assertEquals(11, fuentes.size)
        fuentes.forEach { f -> val s = f.readText(); listOf("abrirWhatsApp", "startActivity", "urlChat", "wa.me", "sendTextMessage", "URLConnection").forEach { assertFalse(it in s, "${f.name} usa $it") } }
    }

    /** Lo que Aurora crea debe verse igual que lo que crea la pantalla: mismas máquinas, pasos, listas y tarifas (datos.js). */
    @Test fun lasListasSonLasDeLaPantalla() {
        val js = File("../app/src/main/assets/interfaz/datos.js").readText()
        fun lista(n: String) = Regex("""\b$n = \[([^\]]*)]""").find(js)!!.groupValues[1].split(",").map { it.trim().trim('\'') }
        Maquinas.todas.forEach { m -> assertTrue("n: '${m.proceso.etiqueta}'" in js); assertTrue("u: '${m.unidad}', steps: [${m.pasos.joinToString(", ") { "'$it'" }}]" in js, m.proceso.etiqueta) }
        assertEquals(Estados.orden, lista("STB")); assertEquals(Etapas.orden, lista("LSTB")); assertEquals(Contenido.orden, lista("PSTB")); assertEquals(CATEGORIAS, lista("SPENDK")); assertEquals(ORIGENES, lista("ORGS"))
        val tarifas = Regex("""RATE0 = \{([^}]*)}""").find(js)!!.groupValues[1].split(",").associate { it.substringBefore(':').trim().let { k -> if (k == "meta") "meta_mes" else k } to it.substringAfter(':').trim().toDouble() }
        assertEquals(tarifas, Tarifas.porDefecto)
    }
}
