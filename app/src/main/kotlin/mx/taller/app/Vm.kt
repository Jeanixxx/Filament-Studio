package mx.taller.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

const val DIA = 86_400_000L

data class PedidoUi(val pedido: Pedido, val pagadoCents: Long) {
    val saldo: Long get() = (pedido.precioCents - pagadoCents).coerceAtLeast(0)
}

fun inicioDeMes(): Long =
    LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun inicioDeDia(t: Long = System.currentTimeMillis()): Long =
    java.time.Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

private val fmtFecha = SimpleDateFormat("EEE d MMM", Locale("es", "MX"))
fun Long.fechaCorta(): String = fmtFecha.format(Date(this))

class TallerViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = TallerDb.get(app).dao()
    private fun <T> Flow<T>.estado(inicial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), inicial)

    val pagos = dao.pagos().estado(emptyList())
    val gastos = dao.gastos().estado(emptyList())
    val clientes = dao.clientes().estado(emptyList())
    val recordatorios = dao.recordatorios().estado(emptyList())
    val tareas = dao.tareas().estado(emptyList())
    val pedidos = combine(dao.pedidos(), dao.pagos()) { ps, pgs ->
        val pagado = pgs.groupBy { it.pedidoId }.mapValues { e -> e.value.sumOf { it.montoCents } }
        ps.map { PedidoUi(it, pagado[it.id] ?: 0L) }
    }.estado(emptyList())
    val settings = dao.settings()
        .map { l -> Tarifas.porDefecto + l.associate { it.key to it.value } }
        .estado(Tarifas.porDefecto)

    fun guardarTarifa(key: String, valor: Double) = viewModelScope.launch { dao.guardarSetting(Setting(key, valor)) }

    fun crearPedido(p: Pedido, anticipoCents: Long, telefono: String, alTerminar: (Long) -> Unit) = viewModelScope.launch {
        val id = dao.insertarPedido(p)
        if (anticipoCents > 0) dao.insertarPago(Pago(pedidoId = id, montoCents = anticipoCents))
        dao.insertarTareas(pasosDe(p.proceso).map { Tarea(pedidoId = id, texto = it) })
        if (telefono.isNotBlank()) guardarCliente(p.cliente, telefono)
        alTerminar(id)
    }

    fun guardarCliente(nombre: String, telefono: String) = viewModelScope.launch {
        val previo = clientes.value.firstOrNull { it.nombre.equals(nombre, ignoreCase = true) }
        dao.guardarCliente(previo?.copy(telefono = telefono) ?: Cliente(nombre = nombre, telefono = telefono))
    }

    fun deshacerPedido(id: Long) = viewModelScope.launch {
        dao.borrarPagosDe(id); dao.borrarTareasDe(id); dao.borrarPedido(id)
    }
    fun cambiarEstado(p: Pedido, nuevo: String) = viewModelScope.launch { dao.actualizarPedido(p.copy(estado = nuevo)) }

    fun cobrar(pedidoId: Long, monto: Long, alTerminar: (Long) -> Unit) = viewModelScope.launch {
        alTerminar(dao.insertarPago(Pago(pedidoId = pedidoId, montoCents = monto)))
    }
    fun deshacerPago(id: Long) = viewModelScope.launch { dao.borrarPago(id) }

    fun agregarGasto(g: Gasto) = viewModelScope.launch { dao.insertarGasto(g) }
    fun borrarGasto(id: Long) = viewModelScope.launch { dao.borrarGasto(id) }

    // Checklist
    fun marcarTarea(t: Tarea) = viewModelScope.launch { dao.guardarTarea(t.copy(hecha = !t.hecha)) }
    fun agregarTarea(pedidoId: Long, texto: String) = viewModelScope.launch { dao.guardarTarea(Tarea(pedidoId = pedidoId, texto = texto)) }
    fun borrarTarea(id: Long) = viewModelScope.launch { dao.borrarTarea(id) }

    // Recordatorios: los repetitivos se reprograman solos al marcarlos.
    fun agregarRecordatorio(titulo: String, enDias: Int, repite: String) = viewModelScope.launch {
        dao.guardarRecordatorio(Recordatorio(titulo = titulo, fecha = inicioDeDia() + enDias * DIA, repite = repite))
    }
    fun completarRecordatorio(r: Recordatorio) = viewModelScope.launch {
        val paso = when (r.repite) { "Semanal" -> 7 * DIA; "Mensual" -> 30 * DIA; else -> 0L }
        dao.guardarRecordatorio(if (paso > 0) r.copy(fecha = r.fecha + paso) else r.copy(hecho = true))
    }
    fun restaurarRecordatorio(r: Recordatorio) = viewModelScope.launch { dao.guardarRecordatorio(r) }
    fun borrarRecordatorio(id: Long) = viewModelScope.launch { dao.borrarRecordatorio(id) }
}
