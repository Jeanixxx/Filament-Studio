package mx.taller.app

import android.content.Context
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import taller.Anotacion
import taller.Calor
import taller.Cuando
import taller.Decir
import taller.Eleccion
import taller.ElegirPedido
import taller.Etapas
import taller.Monto
import taller.PedidoRef
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lo que hace cada herramienta que el Taller le ofrece a Aurora (catálogo en taller.CatalogoAurora). Cada una responde
 * una frase corta para decirse en voz alta. Las que escriben ya las confirmó Jean en Aurora; aquí se hacen igual que
 * desde la pantalla y quedan en «Anotado por Aurora» para verlas y deshacerlas.
 */
class AuroraTaller(private val ctx: Context) {
    class Resultado(val ok: Boolean, val texto: String)

    private val dao = TallerDb.get(ctx).dao()
    private val zona get() = ZoneId.systemDefault()
    private val hoy get() = LocalDate.now(zona)

    suspend fun correr(nombre: String, datos: JSONObject): Resultado = when (nombre) {
        "resumen_de_hoy" -> si(resumenDeHoy())
        "pedidos_pendientes" -> si(pedidosPendientes(datos.texto("cliente")))
        "cobros_pendientes" -> si(cobrosPendientes())
        "materiales_por_acabarse" -> si(materialesPorAcabarse())
        "seguimientos_de_hoy" -> si(seguimientosDeHoy())
        "ventas_del_mes" -> si(ventasDelMes())
        "registrar_pago" -> registrarPago(datos.texto("pedido"), datos.opt("monto"))
        "avanzar_pedido" -> avanzarPedido(datos.texto("pedido"), soloEntregar = false)
        "entregar_pedido" -> avanzarPedido(datos.texto("pedido"), soloEntregar = true)
        "nuevo_recordatorio" -> nuevoRecordatorio(datos.texto("titulo"), datos.texto("cuando"))
        "registrar_gasto" -> registrarGasto(datos.texto("concepto"), datos.opt("monto"), datos.texto("categoria"))
        "apuntar_idea" -> apuntarIdea(datos.texto("titulo"), datos.texto("nota"))
        else -> no("El Taller no tiene «$nombre».")
    }

    // ----- Solo leen -----

    private suspend fun abiertos(): List<PedidoUi> {
        val pagado = dao.pagos().first().groupBy { it.pedidoId }.mapValues { e -> e.value.sumOf { it.montoCents } }
        return dao.pedidos().first().filter { it.estado != Estados.ENTREGADO }.map { PedidoUi(it, pagado[it.id] ?: 0L) }
    }

    private fun dia(t: Long): LocalDate = Instant.ofEpochMilli(t).atZone(zona).toLocalDate()

    private fun linea(p: PedidoUi): String {
        val partes = mutableListOf("#${p.pedido.id} ${p.pedido.cliente}", p.pedido.descripcion, p.pedido.estado.lowercase())
        p.pedido.entrega?.let { partes += "entrega ${Decir.dia(dia(it), hoy)}" }
        if (p.saldo > 0) partes += "debe ${Decir.pesos(p.saldo)}"
        return partes.filter { it.isNotBlank() }.joinToString(", ")
    }

    private suspend fun resumenDeHoy(): String {
        val activos = abiertos()
        val finDeHoy = inicioDeDia() + DIA
        val entregas = activos.filter { (it.pedido.entrega ?: Long.MAX_VALUE) < finDeHoy }
        val atrasadas = entregas.count { dia(it.pedido.entrega!!) < hoy }
        val porCobrar = activos.sumOf { it.saldo }
        val recordatorios = dao.recordatorios().first().filter { !it.hecho && it.fecha < finDeHoy }
        val escribir = porEscribir()
        val bajos = dao.materiales().first().filter { it.stock <= it.minimo }
        val partes = buildList {
            if (entregas.isNotEmpty()) add("${entregas.size} entrega(s) para hoy" + (if (atrasadas > 0) ", $atrasadas atrasada(s)" else "") +
                ": " + entregas.take(4).joinToString(", ") { "${it.pedido.cliente} (${it.pedido.descripcion})" })
            if (porCobrar > 0) add("por cobrar ${Decir.pesos(porCobrar)}")
            if (recordatorios.isNotEmpty()) add("recordatorios: " + recordatorios.take(4).joinToString(", ") { it.titulo })
            if (escribir.isNotEmpty()) add("escribir a ${escribir.size} cliente(s): " + escribir.take(4).joinToString(", ") { it.nombre })
            if (bajos.isNotEmpty()) add("material bajo: " + bajos.take(4).joinToString(", ") { it.nombre })
        }
        return if (partes.isEmpty()) "Hoy en el taller no hay entregas ni pendientes." else "Hoy en el taller: " + partes.joinToString("; ") + "."
    }

    private suspend fun pedidosPendientes(cliente: String): String {
        var lista = abiertos().sortedBy { it.pedido.entrega ?: Long.MAX_VALUE }
        if (cliente.isNotBlank()) {
            val refs = lista.map { PedidoRef(it.pedido.id, it.pedido.cliente, "") }
            lista = when (val e = ElegirPedido.de(cliente, refs)) {
                is Eleccion.Uno -> lista.filter { it.pedido.id == e.id }
                is Eleccion.Varios -> lista.filter { p -> e.opciones.any { it.id == p.pedido.id } }
                Eleccion.Ninguno -> emptyList()
            }
            if (lista.isEmpty()) return "No hay pedidos sin entregar de $cliente."
        }
        if (lista.isEmpty()) return "No hay pedidos sin entregar."
        return "${lista.size} pedido(s) sin entregar: " + Decir.lista(lista.map { linea(it) }) + "."
    }

    private suspend fun cobrosPendientes(): String {
        val conSaldo = abiertos().filter { it.saldo > 0 }.sortedByDescending { it.saldo }
        val entregadosConSaldo = dao.pedidos().first().filter { it.estado == Estados.ENTREGADO }.let { ps ->
            val pagado = dao.pagos().first().groupBy { it.pedidoId }.mapValues { e -> e.value.sumOf { it.montoCents } }
            ps.map { PedidoUi(it, pagado[it.id] ?: 0L) }.filter { it.saldo > 0 }
        }
        val todos = conSaldo + entregadosConSaldo
        if (todos.isEmpty()) return "No hay nada por cobrar."
        return "Por cobrar ${Decir.pesos(todos.sumOf { it.saldo })} en ${todos.size} pedido(s): " +
            Decir.lista(todos.map { "#${it.pedido.id} ${it.pedido.cliente}, ${Decir.pesos(it.saldo)}" + if (it.pedido.estado == Estados.ENTREGADO) " (ya entregado)" else "" }) + "."
    }

    private suspend fun materialesPorAcabarse(): String {
        val bajos = dao.materiales().first().filter { it.stock <= it.minimo }
        if (bajos.isEmpty()) return "Ningún material está en su mínimo."
        return "Material por acabarse: " + Decir.lista(bajos.map {
            "${it.nombre}, quedan ${it.stock.bonito()} ${it.unidad}" + if (it.proveedor.isNotBlank()) " (${it.proveedor})" else ""
        }) + "."
    }

    private suspend fun porEscribir(): List<Prospecto> {
        val ahora = System.currentTimeMillis()
        val finDeHoy = inicioDeDia() + DIA
        return dao.prospectos().first().filter {
            (it.proximo ?: Long.MAX_VALUE) < finDeHoy && !it.noContactar && it.etapa != Etapas.PERDIDO
        }.sortedBy { it.proximo ?: ahora }
    }

    private suspend fun seguimientosDeHoy(): String {
        val lista = porEscribir()
        if (lista.isEmpty()) return "Hoy no toca escribirle a nadie."
        return "Hoy toca escribir a ${lista.size}: " + Decir.lista(lista.map {
            listOf(it.nombre, it.producto, it.etapa.lowercase(), if (it.calor == Calor.CALIENTE) "caliente" else "").filter { s -> s.isNotBlank() }.joinToString(", ")
        }) + ". Los mensajes los mandas tú desde Seguimiento."
    }

    private suspend fun ventasDelMes(): String {
        val ini = inicioDeMes()
        val cobrado = dao.pagos().first().filter { it.fecha >= ini }.sumOf { it.montoCents }
        val gastado = dao.gastos().first().filter { it.fecha >= ini }.sumOf { it.montoCents }
        val meta = ((dao.settings().first().firstOrNull { it.key == "meta_mes" }?.value ?: Tarifas.porDefecto.getValue("meta_mes")) * 100).toLong()
        val avance = if (meta > 0) " Llevas ${cobrado * 100 / meta}% de la meta de ${Decir.pesos(meta)}." else ""
        return "Este mes: cobrado ${Decir.pesos(cobrado)}, gastado ${Decir.pesos(gastado)}, ganancia ${Decir.pesos(cobrado - gastado)}.$avance"
    }

    // ----- Escriben -----

    /** El pedido del que se habla, o el porqué no se sabe cuál (con las opciones para que Jean diga el número). */
    private fun elegir(texto: String, entre: List<PedidoUi>): Pair<PedidoUi?, String> {
        if (texto.isBlank()) return null to "Falta decir qué pedido (número o cliente)."
        return when (val e = ElegirPedido.de(texto, entre.map { PedidoRef(it.pedido.id, it.pedido.cliente, it.pedido.descripcion) })) {
            is Eleccion.Uno -> entre.first { it.pedido.id == e.id } to ""
            is Eleccion.Varios -> null to "Hay ${e.opciones.size} pedidos que coinciden: " +
                e.opciones.take(4).joinToString("; ") { "#${it.id} ${it.cliente}, ${it.descripcion}" } + ". Dime el número."
            Eleccion.Ninguno -> null to "No encontré un pedido abierto que sea «$texto»."
        }
    }

    private suspend fun registrarPago(pedido: String, monto: Any?): Resultado {
        val cents = Monto.centavos(monto) ?: return no("No entendí el monto.")
        val (p, por) = elegir(pedido, abiertos().filter { it.saldo > 0 }.ifEmpty { return no("Ningún pedido abierto tiene saldo.") })
        p ?: return no(por)
        if (cents > p.saldo) return no("El pedido #${p.pedido.id} de ${p.pedido.cliente} debe ${Decir.pesos(p.saldo)}; no anoto ${Decir.pesos(cents)}.")
        val id = dao.insertarPago(Pago(pedidoId = p.pedido.id, montoCents = cents))
        val queda = p.saldo - cents
        anotar("Pago de ${Decir.pesos(cents)} al pedido #${p.pedido.id} (${p.pedido.cliente})", "pago:$id")
        return si("Anoté ${Decir.pesos(cents)} al pedido #${p.pedido.id} de ${p.pedido.cliente}. " +
            if (queda == 0L) "Ya quedó pagado." else "Le quedan ${Decir.pesos(queda)}.")
    }

    private suspend fun avanzarPedido(pedido: String, soloEntregar: Boolean): Resultado {
        val (p, por) = elegir(pedido, abiertos().ifEmpty { return no("No hay pedidos sin entregar.") })
        p ?: return no(por)
        val nuevo = if (soloEntregar) Estados.ENTREGADO else Estados.siguiente(p.pedido.estado) ?: return no("Ese pedido ya está entregado.")
        val antes = dao.cambiarEstadoDe(p.pedido.id, nuevo) ?: return no("Ese pedido ya no existe.")
        anotar("Pedido #${p.pedido.id} (${p.pedido.cliente}) pasó a $nuevo", "estado:${p.pedido.id}:${antes.estado}")
        val debe = if (nuevo == Estados.ENTREGADO && p.saldo > 0) " Todavía debe ${Decir.pesos(p.saldo)}." else ""
        return si("El pedido #${p.pedido.id} de ${p.pedido.cliente} pasó a ${nuevo.lowercase()}.$debe")
    }

    private suspend fun nuevoRecordatorio(titulo: String, cuando: String): Resultado {
        if (titulo.isBlank()) return no("Falta qué hay que recordar.")
        val dia = Cuando.dia(cuando, hoy) ?: return no("No entendí el día «$cuando». Dime hoy, mañana, en 3 días, un día de la semana o 25/12.")
        if (dia < hoy) return no("Ese día ya pasó.")
        val fecha = dia.atStartOfDay(zona).toInstant().toEpochMilli()
        val id = dao.insertarRecordatorio(Recordatorio(titulo = titulo.trim(), fecha = fecha))
        val cuandoDicho = Decir.dia(dia, hoy)
        anotar("Recordatorio «${titulo.trim()}» para $cuandoDicho", "recordatorio:$id")
        return si("Anoté «${titulo.trim()}» para $cuandoDicho.")
    }

    private suspend fun registrarGasto(concepto: String, monto: Any?, categoria: String): Resultado {
        if (concepto.isBlank()) return no("Falta en qué se gastó.")
        val cents = Monto.centavos(monto) ?: return no("No entendí el monto.")
        val cat = categorias.firstOrNull { it.equals(categoria.trim(), ignoreCase = true) } ?: "Otros"
        val id = dao.insertarGasto(Gasto(concepto = concepto.trim(), categoria = cat, montoCents = cents))
        anotar("Gasto de ${Decir.pesos(cents)} por ${concepto.trim()} ($cat)", "gasto:$id")
        return si("Anoté un gasto de ${Decir.pesos(cents)} por ${concepto.trim()}, en $cat.")
    }

    private suspend fun apuntarIdea(titulo: String, nota: String): Resultado {
        if (titulo.isBlank()) return no("Falta la idea.")
        val id = dao.insertarIdea(Idea(titulo = titulo.trim(), nota = nota.trim()))
        anotar("Idea «${titulo.trim()}»", "idea:$id")
        return si("Apunté la idea «${titulo.trim()}».")
    }

    private fun anotar(texto: String, deshacer: String) =
        AuroraConexion.anotar(ctx, Anotacion(System.currentTimeMillis(), texto, deshacer))

    companion object {
        private fun si(texto: String) = Resultado(true, texto)
        private fun no(texto: String) = Resultado(false, texto)
        private fun JSONObject.texto(k: String): String = if (isNull(k)) "" else optString(k).trim()
        private fun Double.bonito(): String = if (this % 1.0 == 0.0) toLong().toString() else "%.1f".format(this)

        /** Deshace lo que Aurora anotó; devuelve false si ya no se podía. Lo usa la tarjeta de Hoy. */
        suspend fun deshacer(dao: TallerDao, a: Anotacion): Boolean {
            val p = a.deshacer.split(":")
            val id = p.getOrNull(1)?.toLongOrNull() ?: return false
            when (p[0]) {
                "pago" -> dao.borrarPago(id)
                "gasto" -> dao.borrarGasto(id)
                "recordatorio" -> dao.borrarRecordatorio(id)
                "idea" -> dao.borrarIdea(id)
                "estado" -> dao.cambiarEstadoDe(id, p.getOrNull(2)?.takeIf { it in Estados.orden } ?: return false) ?: return false
                else -> return false
            }
            return true
        }
    }
}
