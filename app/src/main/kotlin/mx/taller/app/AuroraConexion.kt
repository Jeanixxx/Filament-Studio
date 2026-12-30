package mx.taller.app

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import taller.Anotacion
import taller.Libreta
import taller.Recibos

/**
 * Lo que la conexión con Aurora guarda en el teléfono (docs/aurora.md): si está encendida, los recibos de las órdenes
 * ya hechas, la libreta con que se deshacen y lo que Aurora anotó. Vive en SharedPreferences, no en la base: no hace
 * falta migrar nada y un respaldo del Taller sigue siendo el mismo.
 */
object AuroraConexion {
    private const val PREFS = "aurora"
    private const val ACTIVA = "activa"
    private const val RECIBOS = "recibos"
    private const val LIBRETA = "libreta"
    private const val ANOTACIONES = "anotaciones"
    private const val ULTIMA = "ultima"
    private const val MAX_ANOTACIONES = 30

    private val _anotaciones = MutableStateFlow<List<Anotacion>>(emptyList())
    /** Lo que Aurora anotó, lo más nuevo primero. La pantalla Hoy enseña lo de hoy con «Deshacer». */
    val anotaciones: StateFlow<List<Anotacion>> = _anotaciones
    private var cargado = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized fun cargar(ctx: Context) {
        if (cargado) return
        _anotaciones.value = prefs(ctx).getString(ANOTACIONES, "").orEmpty().lines().mapNotNull { Anotacion.decodificar(it) }
        cargado = true
    }

    /** Encendida por omisión: solo responde a Aurora con su firma. Se apaga en Ajustes. */
    fun activa(ctx: Context): Boolean = prefs(ctx).getBoolean(ACTIVA, true)
    fun activar(ctx: Context, si: Boolean) = prefs(ctx).edit().putBoolean(ACTIVA, si).apply()

    /** Cuándo habló Aurora por última vez con el Taller (0 = nunca). */
    fun ultima(ctx: Context): Long = prefs(ctx).getLong(ULTIMA, 0)
    fun marcarUltima(ctx: Context) = prefs(ctx).edit().putLong(ULTIMA, System.currentTimeMillis()).apply()

    @Synchronized fun recibos(ctx: Context): Recibos = Recibos.cargar(prefs(ctx).getString(RECIBOS, null))
    @Synchronized fun libreta(ctx: Context): Libreta = Libreta.cargar(prefs(ctx).getString(LIBRETA, null))
    @Synchronized fun guardar(ctx: Context, l: Libreta, r: Recibos) = prefs(ctx).edit().putString(LIBRETA, l.codificar()).putString(RECIBOS, r.codificar()).commit()

    @Synchronized fun anotar(ctx: Context, a: Anotacion) {
        cargar(ctx)
        guardar(ctx, (listOf(a) + _anotaciones.value).take(MAX_ANOTACIONES))
    }

    /** Quita de Hoy lo que ya se deshizo; [deshacer] dice cuál (Anotacion.deshacer). */
    @Synchronized fun quitar(ctx: Context, deshacer: String) {
        cargar(ctx)
        guardar(ctx, _anotaciones.value.filterNot { it.deshacer == deshacer })
    }

    private fun guardar(ctx: Context, lista: List<Anotacion>) {
        _anotaciones.value = lista
        prefs(ctx).edit().putString(ANOTACIONES, lista.joinToString("\n") { it.codificar() }).commit()
    }
}
