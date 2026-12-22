package taller

import java.security.MessageDigest
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Base64
import java.util.Locale

/*
 * Conexión con Aurora, el asistente de voz de Jean (docs/aurora.md). Aquí va solo la lógica pura, sin Android:
 * el catálogo de herramientas, cómo se leen montos y fechas dichos en voz alta, cómo se elige un pedido por número o
 * por cliente, los recibos que evitan hacer dos veces lo mismo y quién puede llamar. El proveedor de la app
 * (mx.taller.app.AuroraProvider) solo pega estas piezas con la base de datos.
 */

/** Herramienta que el Taller le ofrece a Aurora. [confirmar] es la pregunta que Aurora hace antes de una que escribe. */
data class Herramienta(
    val nombre: String,
    val descripcion: String,
    val escribe: Boolean,
    val datos: Map<String, String> = emptyMap(),
    val confirmar: String = "",
)

object CatalogoAurora {
    private const val PEDIDO = "número del pedido o nombre del cliente"

    val herramientas: List<Herramienta> = listOf(
        // Solo leen: Aurora responde al momento.
        Herramienta("resumen_de_hoy", "Lo del taller hoy: entregas, cobros, recordatorios, clientes a quienes escribir y material por acabarse", false),
        Herramienta("pedidos_pendientes", "Pedidos sin entregar con su etapa, fecha de entrega y lo que deben", false,
            mapOf("cliente" to "solo los de este cliente (opcional)")),
        Herramienta("cobros_pendientes", "Pedidos con saldo por cobrar y el total", false),
        Herramienta("materiales_por_acabarse", "Material en o bajo su mínimo", false),
        Herramienta("seguimientos_de_hoy", "Clientes interesados a quienes toca escribir hoy por WhatsApp", false),
        Herramienta("ventas_del_mes", "Cobrado, gastado y ganancia del mes contra la meta", false),
        // Escriben: Aurora pregunta antes con [confirmar].
        Herramienta("registrar_pago", "Anota un pago (abono o liquidación) de un pedido", true,
            mapOf("pedido" to PEDIDO, "monto" to "pesos"), "¿Anoto en el Taller un pago de {monto} pesos al pedido de {pedido}?"),
        Herramienta("avanzar_pedido", "Pasa un pedido a su siguiente etapa (Nuevo, En producción, Listo, Entregado)", true,
            mapOf("pedido" to PEDIDO), "¿Paso el pedido de {pedido} a su siguiente etapa en el Taller?"),
        Herramienta("entregar_pedido", "Marca un pedido como entregado (descuenta su material)", true,
            mapOf("pedido" to PEDIDO), "¿Marco como entregado el pedido de {pedido} en el Taller?"),
        Herramienta("nuevo_recordatorio", "Anota un recordatorio del taller", true,
            mapOf("titulo" to "qué hay que hacer", "cuando" to "hoy, mañana, en 3 días, el viernes o 25/12 (vacío = hoy)"),
            "¿Anoto en el Taller el recordatorio «{titulo}»?"),
        Herramienta("registrar_gasto", "Anota un gasto del taller", true,
            mapOf("concepto" to "en qué se gastó", "monto" to "pesos", "categoria" to "Material, Luz, Renta, Refacciones u Otros (opcional)"),
            "¿Anoto en el Taller un gasto de {monto} pesos por {concepto}?"),
        Herramienta("apuntar_idea", "Apunta una idea de producto", true,
            mapOf("titulo" to "la idea", "nota" to "detalle (opcional)"), "¿Apunto en el Taller la idea «{titulo}»?"),
    )

    fun buscar(nombre: String): Herramienta? = herramientas.firstOrNull { it.nombre == nombre }
}

/** Montos dichos o escritos: «350», «350.50», «$1,200», 350, 350.5. Devuelve centavos, o null si no es un monto positivo. */
object Monto {
    private val numero = Regex("""-?\d[\d,]*(?:\.\d{1,2})?""")

    fun centavos(valor: Any?): Long? {
        val pesos = when (valor) {
            is Number -> valor.toDouble()
            is String -> numero.find(valor)?.value?.replace(",", "")?.toDoubleOrNull()
            else -> null
        } ?: return null
        return if (pesos > 0) Math.round(pesos * 100) else null
    }
}

/** Días dichos en voz alta: hoy, mañana, pasado mañana, en 3 días, el viernes, 25/12, 2026-12-25. */
object Cuando {
    private val dias = mapOf(
        "lunes" to DayOfWeek.MONDAY, "martes" to DayOfWeek.TUESDAY, "miercoles" to DayOfWeek.WEDNESDAY,
        "jueves" to DayOfWeek.THURSDAY, "viernes" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY, "domingo" to DayOfWeek.SUNDAY,
    )
    private val enDias = Regex("""en (\d+) dias?""")
    private val iso = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""")
    private val corta = Regex("""(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?""")

    fun dia(texto: String?, hoy: LocalDate): LocalDate? {
        val t = Texto.simple(texto.orEmpty())
        if (t.isEmpty() || t == "hoy") return hoy
        if ("pasado manana" in t) return hoy.plusDays(2)
        if ("manana" in t) return hoy.plusDays(1)
        enDias.find(t)?.let { return hoy.plusDays(it.groupValues[1].toLong()) }
        iso.find(t)?.let { m -> return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull() }
        corta.find(t)?.let { m ->
            val d = m.groupValues[1].toInt(); val mes = m.groupValues[2].toInt()
            val anio = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
            val f = runCatching { LocalDate.of(anio ?: hoy.year, mes, d) }.getOrNull() ?: return null
            return if (anio == null && f < hoy) f.plusYears(1) else f
        }
        dias.entries.firstOrNull { it.key in t.split(" ") }?.let { (_, dow) ->
            var f = hoy.plusDays(1)
            while (f.dayOfWeek != dow) f = f.plusDays(1)
            return f
        }
        return null
    }
}

/** Cómo dice Aurora pesos y días: corto y para oírse. */
object Decir {
    private val es = Locale("es", "MX")

    fun pesos(centavos: Long): String =
        if (centavos % 100 == 0L) "$" + String.format(Locale.US, "%,d", centavos / 100)
        else "$" + String.format(Locale.US, "%,.2f", centavos / 100.0)

    fun dia(fecha: LocalDate, hoy: LocalDate): String = when (fecha) {
        hoy -> "hoy"
        hoy.plusDays(1) -> "mañana"
        hoy.minusDays(1) -> "ayer"
        else -> "el ${fecha.dayOfWeek.getDisplayName(TextStyle.FULL, es)} ${fecha.dayOfMonth} de ${fecha.month.getDisplayName(TextStyle.FULL, es)}"
    }

    /** Une hasta [max] partes con «; » y cuenta las que sobran («y 3 más»). */
    fun lista(partes: List<String>, max: Int = 6): String {
        val resto = partes.size - max
        return (partes.take(max) + if (resto > 0) listOf("y $resto más") else emptyList()).joinToString("; ")
    }
}

/** Lo mínimo de un pedido para reconocerlo de oídas. */
data class PedidoRef(val id: Long, val cliente: String, val descripcion: String)

sealed interface Eleccion {
    data class Uno(val id: Long) : Eleccion
    data class Varios(val opciones: List<PedidoRef>) : Eleccion
    data object Ninguno : Eleccion
}

/** «12», «#12», «el 12» → ese número; si no, el cliente o la descripción que contengan lo dicho (sin acentos). */
object ElegirPedido {
    private val numero = Regex("""^(?:el |pedido )?#?(\d+)$""")

    fun de(texto: String?, candidatos: List<PedidoRef>): Eleccion {
        val t = Texto.simple(texto.orEmpty())
        if (t.isEmpty()) return Eleccion.Ninguno
        numero.find(t)?.let { m ->
            val id = m.groupValues[1].toLong()
            return if (candidatos.any { it.id == id }) Eleccion.Uno(id) else Eleccion.Ninguno
        }
        val palabras = t.split(" ").filter { it.length >= 3 }
        val puntos = candidatos.associateWith { c ->
            val suyas = Texto.simple("${c.cliente} ${c.descripcion}").split(" ")
            palabras.count { p -> suyas.any { it.startsWith(p) } }
        }
        val mejor = puntos.values.maxOrNull() ?: 0
        if (mejor == 0) return Eleccion.Ninguno
        val ganan = candidatos.filter { puntos[it] == mejor }
        return if (ganan.size == 1) Eleccion.Uno(ganan[0].id) else Eleccion.Varios(ganan)
    }
}

/**
 * Recibos de lo que ya se hizo, por id de la orden de Aurora: si la misma orden llega dos veces, se responde lo mismo
 * sin repetir el cambio. Se guardan los últimos [maximo]; [codificar] y [cargar] los pasan a texto para guardarlos.
 */
class Recibos(private val maximo: Int = 50) {
    private val mapa = LinkedHashMap<String, String>()

    fun previo(id: String): String? = mapa[id]

    fun anotar(id: String, respuesta: String) {
        mapa.remove(id)
        mapa[id] = respuesta
        while (mapa.size > maximo) mapa.remove(mapa.keys.first())
    }

    fun codificar(): String = mapa.entries.joinToString("\n") { "${b64(it.key)}\t${b64(it.value)}" }

    companion object {
        fun cargar(texto: String?, maximo: Int = 50): Recibos = Recibos(maximo).also { r ->
            texto.orEmpty().lines().forEach { linea ->
                val partes = linea.split("\t")
                if (partes.size == 2) {
                    val id = de64(partes[0]); val resp = de64(partes[1])
                    if (id != null && resp != null) r.anotar(id, resp)
                }
            }
        }
    }
}

/**
 * Lo que Aurora anotó en el Taller, para enseñarlo claro en Hoy y poder deshacerlo.
 * [deshacer]: «pago:<id>», «gasto:<id>», «recordatorio:<id>», «idea:<id>» o «estado:<pedido>:<estado anterior>».
 */
data class Anotacion(val cuando: Long, val texto: String, val deshacer: String) {
    fun codificar(): String = "$cuando\t${b64(texto)}\t${b64(deshacer)}"

    companion object {
        fun decodificar(linea: String): Anotacion? {
            val p = linea.split("\t")
            if (p.size != 3) return null
            val cuando = p[0].toLongOrNull() ?: return null
            return Anotacion(cuando, de64(p[1]) ?: return null, de64(p[2]) ?: return null)
        }
    }
}

/** Solo Aurora, con su firma, puede usar el Taller. */
object FirmaAurora {
    const val PAQUETE = "com.aurora"

    fun sha256(certificado: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(certificado).joinToString("") { "%02X".format(it) }

    /** [huellas] = huellas del firmante actual de quien llama; debe ser exactamente uno y coincidir. */
    fun permitido(paquete: String?, huellas: List<String>, esperada: String): Boolean =
        paquete == PAQUETE && esperada.isNotBlank() && huellas.size == 1 && huellas[0].equals(esperada.trim(), ignoreCase = true)
}

/** Texto sin acentos, en minúsculas y sin signos, para comparar lo que se dijo con lo guardado. */
internal object Texto {
    fun simple(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
            .replace(Regex("[^a-z0-9#/\\- ]"), " ").replace(Regex("\\s+"), " ").trim()
}

private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())
private fun de64(s: String) = runCatching { String(Base64.getDecoder().decode(s)) }.getOrNull()
