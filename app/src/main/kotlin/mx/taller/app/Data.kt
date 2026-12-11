package mx.taller.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity
data class Pedido(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cliente: String,
    val descripcion: String,
    val proceso: String,
    val piezas: Int,
    // Totales del pedido. Ticket del día: se guardan tal cual; cambiar tarifas NO mueve pedidos viejos.
    val costoCents: Long,
    val precioCents: Long,
    val estado: String = Estados.NUEVO,
    val creado: Long = System.currentTimeMillis(),
)

@Entity
data class Pago(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pedidoId: Long,
    val montoCents: Long,
    val fecha: Long = System.currentTimeMillis(),
)

@Entity
data class Gasto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val concepto: String,
    val categoria: String,
    val montoCents: Long,
    val fecha: Long = System.currentTimeMillis(),
)

@Entity
data class Setting(@PrimaryKey val key: String, val value: Double)

object Estados {
    const val NUEVO = "Nuevo"
    const val PRODUCCION = "En producción"
    const val LISTO = "Listo"
    const val ENTREGADO = "Entregado"
    val orden = listOf(NUEVO, PRODUCCION, LISTO, ENTREGADO)
    fun siguiente(e: String): String? = orden.getOrNull(orden.indexOf(e) + 1)
}

@Dao
interface TallerDao {
    @Query("SELECT * FROM Pedido ORDER BY id DESC") fun pedidos(): Flow<List<Pedido>>
    @Insert suspend fun insertarPedido(p: Pedido): Long
    @Update suspend fun actualizarPedido(p: Pedido)
    @Query("DELETE FROM Pedido WHERE id = :id") suspend fun borrarPedido(id: Long)
    @Query("DELETE FROM Pago WHERE pedidoId = :id") suspend fun borrarPagosDe(id: Long)

    @Query("SELECT * FROM Pago") fun pagos(): Flow<List<Pago>>
    @Insert suspend fun insertarPago(p: Pago): Long
    @Query("DELETE FROM Pago WHERE id = :id") suspend fun borrarPago(id: Long)

    @Query("SELECT * FROM Gasto ORDER BY fecha DESC") fun gastos(): Flow<List<Gasto>>
    @Insert suspend fun insertarGasto(g: Gasto)
    @Query("DELETE FROM Gasto WHERE id = :id") suspend fun borrarGasto(id: Long)

    @Query("SELECT * FROM Setting") fun settings(): Flow<List<Setting>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarSetting(s: Setting)
}

@Database(entities = [Pedido::class, Pago::class, Gasto::class, Setting::class], version = 1, exportSchema = false)
abstract class TallerDb : RoomDatabase() {
    abstract fun dao(): TallerDao

    companion object {
        @Volatile private var instancia: TallerDb? = null
        fun get(ctx: Context): TallerDb = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(ctx.applicationContext, TallerDb::class.java, "taller.db")
                .build().also { instancia = it }
        }
    }
}

/** Tarifas editables (en pesos). key, etiqueta, valor inicial. */
data class Tarifa(val key: String, val etiqueta: String, val inicial: Double)

object Tarifas {
    val lista = listOf(
        Tarifa("margen", "Margen por defecto (%)", 40.0),
        Tarifa("trabajo_min", "Mano de obra ($/min)", 1.5),
        Tarifa("laser_min", "Láser ($/min)", 2.0),
        Tarifa("laser_material_cm2", "Material láser ($/cm²)", 0.05),
        Tarifa("laser_merma", "Merma láser (%)", 15.0),
        Tarifa("resina_ml", "Resina ($/ml)", 1.2),
        Tarifa("resina_fallas", "Fallas resina (%)", 10.0),
        Tarifa("resina_hora", "Impresora de resina ($/hora)", 15.0),
        Tarifa("resina_consumibles", "Alcohol y guantes ($/pieza)", 5.0),
        Tarifa("filamento_gr", "Filamento ($/gramo)", 0.5),
        Tarifa("filamento_fallas", "Fallas filamento (%)", 8.0),
        Tarifa("filamento_hora", "Impresora de filamento ($/hora)", 8.0),
        Tarifa("vinilo_cm2", "Vinil ($/cm²)", 0.03),
        Tarifa("transfer_cm2", "Transfer ($/cm²)", 0.01),
        Tarifa("plotter_merma", "Merma vinil (%)", 10.0),
    )
    val porDefecto: Map<String, Double> = lista.associate { it.key to it.inicial }
}
