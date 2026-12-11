package mx.taller.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class PedidoUi(val pedido: Pedido, val pagadoCents: Long) {
    val saldo: Long get() = (pedido.precioCents - pagadoCents).coerceAtLeast(0)
}

fun inicioDeMes(): Long =
    LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

class TallerViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = TallerDb.get(app).dao()
    private fun <T> Flow<T>.estado(inicial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), inicial)

    val pagos = dao.pagos().estado(emptyList())
    val gastos = dao.gastos().estado(emptyList())
    val pedidos = combine(dao.pedidos(), dao.pagos()) { ps, pgs ->
        val pagado = pgs.groupBy { it.pedidoId }.mapValues { e -> e.value.sumOf { it.montoCents } }
        ps.map { PedidoUi(it, pagado[it.id] ?: 0L) }
    }.estado(emptyList())
    val settings = dao.settings()
        .map { l -> Tarifas.porDefecto + l.associate { it.key to it.value } }
        .estado(Tarifas.porDefecto)

    fun guardarTarifa(key: String, valor: Double) = viewModelScope.launch { dao.guardarSetting(Setting(key, valor)) }

    fun crearPedido(p: Pedido, anticipoCents: Long, alTerminar: (Long) -> Unit) = viewModelScope.launch {
        val id = dao.insertarPedido(p)
        if (anticipoCents > 0) dao.insertarPago(Pago(pedidoId = id, montoCents = anticipoCents))
        alTerminar(id)
    }

    fun deshacerPedido(id: Long) = viewModelScope.launch { dao.borrarPagosDe(id); dao.borrarPedido(id) }
    fun cambiarEstado(p: Pedido, nuevo: String) = viewModelScope.launch { dao.actualizarPedido(p.copy(estado = nuevo)) }

    fun cobrar(pedidoId: Long, monto: Long, alTerminar: (Long) -> Unit) = viewModelScope.launch {
        alTerminar(dao.insertarPago(Pago(pedidoId = pedidoId, montoCents = monto)))
    }
    fun deshacerPago(id: Long) = viewModelScope.launch { dao.borrarPago(id) }

    fun agregarGasto(g: Gasto) = viewModelScope.launch { dao.insertarGasto(g) }
    fun borrarGasto(id: Long) = viewModelScope.launch { dao.borrarGasto(id) }
}
