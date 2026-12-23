package mx.taller.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import taller.Cadencia
import taller.Calor
import taller.Etapas

const val DIA = 86_400_000L

data class PedidoUi(val pedido: Pedido, val pagadoCents: Long) {
    val saldo: Long get() = (pedido.precioCents - pagadoCents).coerceAtLeast(0)
}

fun inicioDeMes(): Long =
    LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun inicioDeDia(t: Long = System.currentTimeMillis()): Long =
    java.time.Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

/** Inicio (incluido) y fin (excluido) del mes que está [offset] meses de distancia del actual. */
fun rangoMes(offset: Int): Pair<Long, Long> {
    val z = ZoneId.systemDefault()
    val ini = LocalDate.now().withDayOfMonth(1).plusMonths(offset.toLong())
    return ini.atStartOfDay(z).toInstant().toEpochMilli() to ini.plusMonths(1).atStartOfDay(z).toInstant().toEpochMilli()
}

fun etiquetaMes(offset: Int): String {
    val d = LocalDate.now().withDayOfMonth(1).plusMonths(offset.toLong())
    return SimpleDateFormat("MMMM yyyy", Locale("es", "MX")).format(Date(d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()))
        .replaceFirstChar { it.uppercase() }
}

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
    val gastosFijos = dao.gastosFijos().estado(emptyList())
    val materiales = dao.materiales().estado(emptyList())
    val proveedores = dao.proveedores().estado(emptyList())
    val mantenimientos = dao.mantenimientos().estado(emptyList())
    val fallas = dao.fallas().estado(emptyList())
    val ferias = dao.ferias().estado(emptyList())
    val ideas = dao.ideas().estado(emptyList())
    val disenos = dao.disenos().estado(emptyList())
    val publicaciones = dao.publicaciones().estado(emptyList())
    val textos = dao.textos().estado(emptyList())
    val promociones = dao.promociones().estado(emptyList())
    val prospectos = dao.prospectos().estado(emptyList())
    val perfiles = dao.perfiles().estado(emptyList())
    val capas = dao.capas().estado(emptyList())
    val ajustes = dao.ajustes().estado(emptyList())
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
    /** Al pasar a Entregado se descuenta el material; si se deshace, se devuelve. */
    fun cambiarEstado(p: Pedido, nuevo: String) = viewModelScope.launch {
        val actual = dao.pedido(p.id) ?: return@launch
        dao.actualizarPedido(actual.copy(estado = nuevo))
        val mat = actual.materialId?.let { dao.material(it) }
        val uso = actual.consumo
        if (mat != null && uso != null) {
            if (nuevo == Estados.ENTREGADO && actual.estado != Estados.ENTREGADO) dao.guardarMaterial(mat.copy(stock = mat.stock - uso))
            else if (actual.estado == Estados.ENTREGADO && nuevo != Estados.ENTREGADO) dao.guardarMaterial(mat.copy(stock = mat.stock + uso))
        }
    }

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

    // Gastos fijos
    fun agregarGastoFijo(concepto: String, categoria: String, montoCents: Long) = viewModelScope.launch {
        dao.guardarGastoFijo(GastoFijo(concepto = concepto, categoria = categoria, montoCents = montoCents))
    }
    fun borrarGastoFijo(id: Long) = viewModelScope.launch { dao.borrarGastoFijo(id) }

    /** Crea los gastos fijos de este mes que aún no estén registrados. */
    fun aplicarGastosFijos(alTerminar: (Int) -> Unit) = viewModelScope.launch {
        val (ini, fin) = rangoMes(0)
        val yaEsteMes = gastos.value.filter { it.fecha in ini until fin }.map { it.concepto.lowercase() }.toSet()
        val nuevos = gastosFijos.value.filter { it.concepto.lowercase() !in yaEsteMes }
        nuevos.forEach { dao.insertarGasto(Gasto(concepto = it.concepto, categoria = it.categoria, montoCents = it.montoCents)) }
        alTerminar(nuevos.size)
    }

    // Respaldo
    fun exportar(uri: Uri, alTerminar: (String) -> Unit) = viewModelScope.launch {
        alTerminar(try {
            withContext(Dispatchers.IO) { Respaldo.exportar(getApplication(), uri) }; "Respaldo guardado."
        } catch (e: Exception) { "No se pudo guardar el respaldo: ${e.message}" })
    }
    fun importar(uri: Uri, alTerminar: (String) -> Unit) = viewModelScope.launch {
        alTerminar(try {
            withContext(Dispatchers.IO) { Respaldo.importar(getApplication(), uri) }; "Respaldo restaurado."
        } catch (e: Exception) { "No se pudo restaurar (¿es un respaldo del Taller?): ${e.message}" })
    }

    // Inventario, proveedores, mantenimiento, fallas, ferias, ideas y diseños
    fun guardar(m: Material) = viewModelScope.launch { dao.guardarMaterial(m) }
    fun borrar(m: Material) = viewModelScope.launch { dao.borrarMaterial(m.id) }
    fun guardar(p: Proveedor) = viewModelScope.launch { dao.guardarProveedor(p) }
    fun borrar(p: Proveedor) = viewModelScope.launch { dao.borrarProveedor(p.id) }
    fun guardar(m: Mantenimiento) = viewModelScope.launch { dao.guardarMantenimiento(m) }
    fun borrar(m: Mantenimiento) = viewModelScope.launch { dao.borrarMantenimiento(m.id) }
    fun guardar(f: Falla) = viewModelScope.launch { dao.guardarFalla(f) }
    fun borrar(f: Falla) = viewModelScope.launch { dao.borrarFalla(f.id) }
    fun guardar(f: Feria) = viewModelScope.launch { dao.guardarFeria(f) }
    fun borrar(f: Feria) = viewModelScope.launch { dao.borrarFeria(f.id) }
    fun guardar(i: Idea) = viewModelScope.launch { dao.guardarIdea(i) }
    fun borrar(i: Idea) = viewModelScope.launch { dao.borrarIdea(i.id) }
    fun guardar(d: Diseno) = viewModelScope.launch { dao.guardarDiseno(d) }
    fun borrar(d: Diseno) = viewModelScope.launch { dao.borrarDiseno(d.id) }
    fun guardar(p: Publicacion) = viewModelScope.launch { dao.guardarPublicacion(p) }
    fun borrar(p: Publicacion) = viewModelScope.launch { dao.borrarPublicacion(p.id) }
    fun guardar(t: Texto) = viewModelScope.launch { dao.guardarTexto(t) }
    fun borrar(t: Texto) = viewModelScope.launch { dao.borrarTexto(t.id) }
    fun guardar(p: Promocion) = viewModelScope.launch { dao.guardarPromocion(p) }
    fun borrar(p: Promocion) = viewModelScope.launch { dao.borrarPromocion(p.id) }

    // ----- Seguimiento de prospectos -----
    private val zona get() = ZoneId.systemDefault()

    fun guardar(p: Prospecto) = viewModelScope.launch { dao.guardarProspecto(p) }
    fun borrar(p: Prospecto) = viewModelScope.launch { dao.borrarProspecto(p.id) }

    /** Alta: calcula solo cuándo toca el primer toque. */
    fun agregarProspecto(p: Prospecto) = viewModelScope.launch {
        val ahora = System.currentTimeMillis()
        dao.guardarProspecto(p.copy(cicloInicio = ahora, proximo = Cadencia.proximo(p.etapa, ahora, 0, 0, ahora, zona)))
    }

    /** «Hecho»: ya enviaste el mensaje. Se registra el toque y se programa el siguiente. */
    fun hecho(p: Prospecto) = viewModelScope.launch {
        val ahora = System.currentTimeMillis()
        val toques = p.toques + 1
        val sin = if (p.etapa == Etapas.GANADO) p.sinRespuesta else p.sinRespuesta + 1
        val prox = Cadencia.proximo(p.etapa, p.cicloInicio, toques, sin, ahora, zona)
        val seEnfria = prox == null && p.etapa in Etapas.abiertas
        dao.guardarProspecto(p.copy(
            toques = toques, sinRespuesta = sin, ultimoContacto = ahora, proximo = prox,
            calor = if (seEnfria) Calor.FRIO else p.calor,
        ))
    }

    /** Contestó: el contador de «sin respuesta» vuelve a 0. */
    fun respondio(p: Prospecto) = viewModelScope.launch {
        dao.guardarProspecto(p.copy(sinRespuesta = 0, ultimoContacto = System.currentTimeMillis(), calor = Calor.CALIENTE))
    }

    fun posponer(p: Prospecto, opcion: String) = viewModelScope.launch {
        dao.guardarProspecto(p.copy(proximo = Cadencia.posponer(opcion, System.currentTimeMillis(), zona)))
    }

    /** Cambiar de etapa reinicia la cadencia (Ganado activa el post-venta; Perdido guarda el motivo). */
    fun cambiarEtapa(p: Prospecto, etapa: String, motivo: String = "") = viewModelScope.launch {
        val ahora = System.currentTimeMillis()
        dao.guardarProspecto(p.copy(
            etapa = etapa, cicloInicio = ahora, toques = 0, sinRespuesta = 0,
            proximo = Cadencia.proximo(etapa, ahora, 0, 0, ahora, zona),
            calor = when (etapa) { Etapas.GANADO -> Calor.CALIENTE; Etapas.PERDIDO -> Calor.FRIO; else -> p.calor },
            motivoPerdida = if (etapa == Etapas.PERDIDO) motivo else "",
        ))
    }

    // ----- Parámetros por material -----
    fun guardar(c: Capa) = viewModelScope.launch { dao.guardarCapa(c) }
    fun borrar(c: Capa) = viewModelScope.launch { dao.borrarCapa(c.id) }
    fun guardar(a: Ajuste) = viewModelScope.launch { dao.guardarAjuste(a) }
    fun borrar(a: Ajuste) = viewModelScope.launch { dao.borrarAjuste(a.id) }
    fun guardar(p: Perfil) = viewModelScope.launch { dao.guardarPerfil(p) }

    fun nuevoPerfil(p: Perfil, alTerminar: (Long) -> Unit = {}) = viewModelScope.launch { alTerminar(dao.guardarPerfil(p)) }

    fun borrarPerfil(p: Perfil) = viewModelScope.launch {
        dao.borrarCapasDe(p.id); dao.borrarAjustesDe(p.id); dao.borrarPerfil(p.id)
    }

    fun restaurarPerfil(p: Perfil, capas: List<Capa>, ajustes: List<Ajuste>) = viewModelScope.launch {
        dao.guardarPerfil(p); capas.forEach { dao.guardarCapa(it) }; ajustes.forEach { dao.guardarAjuste(it) }
    }

    /** Las capas de la captura de LightBurn (Cuts / Layers) que compartió el usuario. */
    fun cargarPerfilDeLightBurn() = viewModelScope.launch {
        val id = dao.guardarPerfil(Perfil(
            proceso = "Láser", nombre = "Mis capas de LightBurn (pon el material)",
            notas = "Copiadas de Cuts / Layers. Cambia el nombre al material al que corresponden.",
        ))
        listOf(
            Capa(perfilId = id, etiqueta = "C01", capa = "01", color = "#0000FF", modo = "Line", velocidad = 630.0, potencia = 90.0, salida = true, aire = true),
            Capa(perfilId = id, etiqueta = "C02", capa = "00", color = "#00264D", modo = "Line", velocidad = 340.0, potencia = 90.0, salida = true, aire = true),
            Capa(perfilId = id, etiqueta = "C02", capa = "02", color = "#FF0000", modo = "Fill", velocidad = 6000.0, potencia = 20.0, salida = false, aire = true),
            Capa(perfilId = id, etiqueta = "C03", capa = "03", color = "#00C800", modo = "Line", velocidad = 6000.0, potencia = 93.0, salida = false, aire = true),
        ).forEach { dao.guardarCapa(it) }
    }
}
