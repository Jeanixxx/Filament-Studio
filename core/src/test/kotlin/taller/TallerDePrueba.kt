package taller

import java.time.LocalDate
import java.time.ZoneId

/**
 * Un taller inventado, en memoria, tan estricto como la base del teléfono: cada renglón debe traer justo los campos de su
 * tabla (los de Respaldo.kt) y del tipo correcto, o la prueba falla.
 */
class TallerDePrueba : Almacen {
    val zona: ZoneId = ZoneId.of("America/Mexico_City")
    val hoy: LocalDate = LocalDate.of(2026, 12, 22) // martes
    var ahora = hoy.atTime(10, 0).atZone(zona).toInstant().toEpochMilli()
    fun dia(d: LocalDate, hora: Int = 0) = d.atTime(hora, 0).atZone(zona).toInstant().toEpochMilli()

    private val campos = mapOf(
        "pedidos" to "id:L cliente:S descripcion:S proceso:S piezas:L costo:L precio:L estado:S creado:L entrega:L? origen:S? materialId:L? consumo:D? horasMaquina:D?",
        "pagos" to "id:L pedidoId:L monto:L fecha:L", "gastos" to "id:L concepto:S categoria:S monto:L fecha:L", "gastosFijos" to "id:L concepto:S categoria:S monto:L",
        "clientes" to "id:L nombre:S telefono:S", "recordatorios" to "id:L titulo:S fecha:L repite:S hecho:B", "tareas" to "id:L pedidoId:L texto:S hecha:B",
        "materiales" to "id:L nombre:S proceso:S unidad:S stock:D minimo:D proveedor:S", "proveedores" to "id:L nombre:S telefono:S notas:S",
        "mantenimientos" to "id:L proceso:S tarea:S cadaHoras:D desde:L", "fallas" to "id:L fecha:L tipo:S proceso:S descripcion:S costo:L",
        "ferias" to "id:L nombre:S fecha:L llevado:S gasto:L ventas:L", "ideas" to "id:L titulo:S nota:S estado:S fecha:L", "disenos" to "id:L nombre:S fuente:S licencia:S",
        "publicaciones" to "id:L titulo:S texto:S plataforma:S estado:S fecha:L material:S", "textos" to "id:L titulo:S contenido:S tipo:S",
        "promociones" to "id:L nombre:S mes:L dia:L notas:S anticipoDias:L",
        "prospectos" to "id:L nombre:S whatsapp:S producto:S detalle:S presupuesto:L etapa:S calor:S ultimoContacto:L? proximo:L? toques:L sinRespuesta:L notas:S permiso:B permisoFecha:L? noContactar:B motivoPerdida:S cicloInicio:L creado:L",
        "perfiles" to "id:L proceso:S nombre:S notas:S unidad:S", "capas" to "id:L perfilId:L etiqueta:S capa:S color:S modo:S velocidad:D potencia:D salida:B aire:B",
        "ajustes" to "id:L perfilId:L nombre:S valor:S", "tarifas" to "key:S value:D", "salio" to "id:L dia:S",
    ).mapValues { (_, v) -> v.split(" ").associate { it.substringBefore(':') to it.substringAfter(':') } }

    val base = campos.keys.associateWith { LinkedHashMap<String, Renglon>() }
    private val numeros = HashMap<String, Long>()
    var veces = 0

    override fun leer(tabla: String) = base.getValue(tabla).values.toList()
    override fun siguiente(tabla: String): Long { val n = maxOf(numeros[tabla] ?: 0L, leer(tabla).maxOfOrNull { it.ent("id") } ?: 0L) + 1; numeros[tabla] = n; return n }
    override fun aplicar(cambios: List<Cambio>) {
        veces++
        cambios.forEach { c ->
            c.despues?.let { revisa(c.tabla, it) }
            if (c.despues == null) base.getValue(c.tabla).remove(c.id) else base.getValue(c.tabla)[c.id] = c.despues!!
        }
    }

    private fun revisa(tabla: String, r: Renglon) {
        val c = campos.getValue(tabla)
        check(r.keys == c.keys) { "$tabla: sobran ${r.keys - c.keys}, faltan ${c.keys - r.keys}" }
        c.forEach { (k, t) ->
            val v = r[k]
            check(if (v == null) t.endsWith("?") else when (t[0]) { 'L' -> v is Long; 'D' -> v is Double; 'B' -> v is Boolean; else -> v is String }) { "$tabla.$k = $v no es $t" }
        }
    }

    fun pon(tabla: String, vararg v: Pair<String, Any?>) = v.toMap().let { revisa(tabla, it); base.getValue(tabla)[it.id] = it }
    fun foto(): Map<String, Map<String, Renglon>> = base.mapValues { (_, t) -> t.toSortedMap() }
    fun uno(tabla: String, id: Any) = base.getValue(tabla)[id.toString()]

    // ----- Aurora, con sus papeles guardados como texto entre orden y orden: así se prueba también que se guarden bien -----
    private var libreta = ""; private var recibos = ""
    val hoyAnoto = ArrayList<Anotacion>()
    private var n = 0

    private fun <T> aurora(f: (TallerAurora) -> T): T {
        val a = TallerAurora(this, Libreta.cargar(libreta), Recibos.cargar(recibos), { hoyAnoto.add(0, it) }, { id -> hoyAnoto.removeAll { it.deshacer == "orden:$id" } }, { ahora++ }, zona)
        return f(a).also { libreta = a.libreta.codificar(); recibos = a.recibos.codificar() }
    }
    fun corre(id: String, nombre: String, vararg datos: Pair<String, Any?>): String = aurora { it.correr(id, nombre, datos.toMap()) }
    /** Corre y devuelve lo que diría Aurora; truena si no se pudo. */
    fun haz(nombre: String, vararg datos: Pair<String, Any?>): String { val r = corre("o${++n}", nombre, *datos); check(r.startsWith("{\"ok\":true")) { "$nombre: $r" }; return dicho(r) }
    /** Corre algo que NO debe poder hacerse, revisa que la base quede intacta y devuelve la pregunta. */
    fun niega(nombre: String, vararg datos: Pair<String, Any?>): String {
        val antes = foto(); val r = corre("o${++n}", nombre, *datos)
        check(r.startsWith("{\"ok\":false")) { "$nombre sí lo hizo: $r" }; check(antes == foto()) { "$nombre dijo que no, pero cambió algo" }
        return dicho(r)
    }
    fun desde(id: String) = aurora { it.deshacer(id) }
    val ultima get() = "o$n"

    private fun dicho(r: String) = Regex("\"(?:message|error)\":\"(.*)\"}$").find(r)!!.groupValues[1].replace("\\\"", "\"").replace("\\\\", "\\")

    init {
        val ayer = dia(hoy.minusDays(1), 12); val mes = dia(hoy.minusDays(20), 12)
        fun pedido(id: Long, c: String, d: String, m: String, precio: Long, e: String, entrega: LocalDate?, mat: Long?, usa: Double?) = pon("pedidos", "id" to id, "cliente" to c, "descripcion" to d, "proceso" to m, "piezas" to 10L, "costo" to precio / 2, "precio" to precio,
            "estado" to e, "creado" to mes, "entrega" to entrega?.let { dia(it) }, "origen" to "Feria", "materialId" to mat, "consumo" to usa, "horasMaquina" to 6.0)
        pedido(12, "Ana López", "Llaveros láser", "Láser", 40_000, Estados.PRODUCCION, hoy, 1, 100.0)
        pedido(15, "Ana López", "Taza", "Filamento", 20_000, Estados.NUEVO, hoy.plusDays(3), 2, 80.5)
        pedido(20, "José Pérez", "Figura", "Filamento", 90_000, Estados.LISTO, hoy.minusDays(1), 2, 50.0)
        pedido(21, "Rita Mar", "Aretes", "Resina", 30_000, Estados.ENTREGADO, hoy.minusDays(9), 3, 40.0)
        pon("salio", "id" to 21L, "dia" to "2026-12-14")
        listOf(Triple(1L, 12L, 10_000L), Triple(2L, 21L, 5_000L), Triple(3L, 21L, 7_000L)).forEach { (i, p, m) -> pon("pagos", "id" to i, "pedidoId" to p, "monto" to m, "fecha" to ayer) }
        listOf("Diseño aprobado", "Corte y grabado", "Acabado", "Empaque").forEachIndexed { i, t -> pon("tareas", "id" to i + 1L, "pedidoId" to 12L, "texto" to t, "hecha" to (i == 0)) }
        listOf("Archivo", "Impresión", "Empaque").forEachIndexed { i, t -> pon("tareas", "id" to i + 5L, "pedidoId" to 15L, "texto" to t, "hecha" to false) }
        pon("clientes", "id" to 1L, "nombre" to "Ana López", "telefono" to "55 0000 0001"); pon("clientes", "id" to 2L, "nombre" to "Beto Cruz", "telefono" to "")
        pon("materiales", "id" to 1L, "nombre" to "MDF 3 mm", "proceso" to "Láser", "unidad" to "cm²", "stock" to 5000.0, "minimo" to 1000.0, "proveedor" to "Maderas Sol")
        pon("materiales", "id" to 2L, "nombre" to "PLA rojo", "proceso" to "Filamento", "unidad" to "g", "stock" to 700.0, "minimo" to 200.0, "proveedor" to "Hilos MX")
        pon("materiales", "id" to 3L, "nombre" to "Resina gris", "proceso" to "Resina", "unidad" to "ml", "stock" to 90.0, "minimo" to 100.0, "proveedor" to "")
        pon("materiales", "id" to 4L, "nombre" to "PLA azul", "proceso" to "Filamento", "unidad" to "g", "stock" to 300.0, "minimo" to 200.0, "proveedor" to "Hilos MX")
        pon("proveedores", "id" to 1L, "nombre" to "Hilos MX", "telefono" to "5500000009", "notas" to "PLA a $260"); pon("proveedores", "id" to 2L, "nombre" to "Maderas Sol", "telefono" to "", "notas" to "")
        pon("gastos", "id" to 1L, "concepto" to "Luz", "categoria" to "Luz", "monto" to 45_000L, "fecha" to ayer); pon("gastos", "id" to 2L, "concepto" to "Boquillas", "categoria" to "Refacciones", "monto" to 12_000L, "fecha" to ayer)
        pon("gastosFijos", "id" to 1L, "concepto" to "Renta del local", "categoria" to "Renta", "monto" to 150_000L); pon("gastosFijos", "id" to 2L, "concepto" to "Luz", "categoria" to "Luz", "monto" to 45_000L)
        pon("recordatorios", "id" to 1L, "titulo" to "Comprar cinta", "fecha" to dia(hoy), "repite" to "", "hecho" to false); pon("recordatorios", "id" to 2L, "titulo" to "Limpiar camas", "fecha" to dia(hoy.minusDays(8)), "repite" to "Semanal", "hecho" to false)
        pon("mantenimientos", "id" to 1L, "proceso" to "Filamento", "tarea" to "Limpiar boquilla", "cadaHoras" to 100.0, "desde" to dia(hoy.minusDays(30)))
        pon("mantenimientos", "id" to 2L, "proceso" to "Resina", "tarea" to "Revisar FEP", "cadaHoras" to 5.0, "desde" to dia(hoy.minusDays(30)))
        pon("fallas", "id" to 1L, "fecha" to ayer, "tipo" to "Merma", "proceso" to "Resina", "descripcion" to "Figura despegada", "costo" to 8_000L)
        pon("ferias", "id" to 1L, "nombre" to "Bazar del Parque", "fecha" to ayer, "llevado" to "", "gasto" to 30_000L, "ventas" to 120_000L)
        pon("ideas", "id" to 1L, "titulo" to "Lámpara de luna", "nota" to "", "estado" to "Idea", "fecha" to mes)
        pon("disenos", "id" to 1L, "nombre" to "Dragón articulado", "fuente" to "Printables", "licencia" to "Sin revisar")
        pon("publicaciones", "id" to 1L, "titulo" to "Tazas nuevas", "texto" to "", "plataforma" to "Instagram", "estado" to "Grabar", "fecha" to dia(hoy), "material" to "")
        pon("textos", "id" to 1L, "titulo" to "Hashtags láser", "contenido" to "#laser", "tipo" to "Hashtags")
        pon("promociones", "id" to 1L, "nombre" to "San Valentín", "mes" to 2L, "dia" to 14L, "notas" to "", "anticipoDias" to 30L)
        fun pros(id: Long, n: String, e: String, prox: LocalDate?) = pon("prospectos", "id" to id, "nombre" to n, "whatsapp" to "5500000011", "producto" to "letrero", "detalle" to "", "presupuesto" to 0L, "etapa" to e, "calor" to "Tibio", "ultimoContacto" to null, "proximo" to prox?.let { dia(it, 10) },
            "toques" to 0L, "sinRespuesta" to 0L, "notas" to "", "permiso" to false, "permisoFecha" to null, "noContactar" to false, "motivoPerdida" to "", "cicloInicio" to ayer, "creado" to mes)
        pros(1, "Carla Ruiz", Etapas.INTERESADO, hoy); pros(2, "Carla Soto", Etapas.COTIZADO, hoy.plusDays(2)); pros(3, "Óscar Vela", Etapas.SEGUIMIENTO, null)
        pon("perfiles", "id" to 1L, "proceso" to "Láser", "nombre" to "MDF 3 mm", "notas" to "", "unidad" to "mm/min"); pon("perfiles", "id" to 2L, "proceso" to "Filamento", "nombre" to "PLA", "notas" to "", "unidad" to "mm/min")
        pon("capas", "id" to 1L, "perfilId" to 1L, "etiqueta" to "C01", "capa" to "00", "color" to "#0000FF", "modo" to "Line", "velocidad" to 600.0, "potencia" to 80.0, "salida" to true, "aire" to true)
        pon("ajustes", "id" to 1L, "perfilId" to 2L, "nombre" to "Temp. boquilla (°C)", "valor" to "210"); pon("ajustes", "id" to 2L, "perfilId" to 2L, "nombre" to "Temp. cama (°C)", "valor" to "60")
        pon("tarifas", "key" to "margen", "value" to 50.0)
    }
}
