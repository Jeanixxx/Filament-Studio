package taller

import java.time.LocalDate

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
    val herramientas: List<Herramienta> = TODO()
    fun buscar(nombre: String): Herramienta? = TODO()
}

/** Montos dichos o escritos: «350», «350.50», «$1,200», 350, 350.5. Devuelve centavos, o null si no es un monto positivo. */
object Monto {
    fun centavos(valor: Any?): Long? = TODO()
}

/** Días dichos en voz alta: hoy, mañana, pasado mañana, en 3 días, el viernes, 25/12, 2026-12-25. */
object Cuando {
    fun dia(texto: String?, hoy: LocalDate): LocalDate? = TODO()
}

/** Cómo dice Aurora pesos y días: corto y para oírse. */
object Decir {
    fun pesos(centavos: Long): String = TODO()
    fun dia(fecha: LocalDate, hoy: LocalDate): String = TODO()
    /** Une hasta [max] partes con «; » y cuenta las que sobran («y 3 más»). */
    fun lista(partes: List<String>, max: Int = 6): String = TODO()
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
    fun de(texto: String?, candidatos: List<PedidoRef>): Eleccion = TODO()
}

/**
 * Recibos de lo que ya se hizo, por id de la orden de Aurora: si la misma orden llega dos veces, se responde lo mismo
 * sin repetir el cambio. Se guardan los últimos [maximo]; [codificar] y [cargar] los pasan a texto para guardarlos.
 */
class Recibos(private val maximo: Int = 50) {
    fun previo(id: String): String? = TODO()
    fun anotar(id: String, respuesta: String): Unit = TODO()
    fun codificar(): String = TODO()

    companion object {
        fun cargar(texto: String?, maximo: Int = 50): Recibos = TODO()
    }
}

/**
 * Lo que Aurora anotó en el Taller, para enseñarlo claro en Hoy y poder deshacerlo.
 * [deshacer]: «pago:<id>», «gasto:<id>», «recordatorio:<id>», «idea:<id>» o «estado:<pedido>:<estado anterior>».
 */
data class Anotacion(val cuando: Long, val texto: String, val deshacer: String) {
    fun codificar(): String = TODO()

    companion object {
        fun decodificar(linea: String): Anotacion? = TODO()
    }
}

/** Solo Aurora, con su firma, puede usar el Taller. */
object FirmaAurora {
    const val PAQUETE = "com.aurora"
    fun sha256(certificado: ByteArray): String = TODO()
    /** [huellas] = huellas del firmante actual de quien llama; debe ser exactamente uno y coincidir. */
    fun permitido(paquete: String?, huellas: List<String>, esperada: String): Boolean = TODO()
}
