package mx.taller.app

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    val entrega: Long? = null,
    val origen: String? = null, // por dónde llegó la venta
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
data class Cliente(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val telefono: String,
)

@Entity
data class Recordatorio(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titulo: String,
    val fecha: Long,
    val repite: String = "", // "", "Semanal" o "Mensual"
    val hecho: Boolean = false,
)

/** Paso de la checklist de un pedido. */
@Entity
data class Tarea(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pedidoId: Long,
    val texto: String,
    val hecha: Boolean = false,
)

/** Gasto que se repite cada mes (renta, luz, internet…). */
@Entity
data class GastoFijo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val concepto: String,
    val categoria: String,
    val montoCents: Long,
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
    @Query("DELETE FROM Tarea WHERE pedidoId = :id") suspend fun borrarTareasDe(id: Long)

    @Query("SELECT * FROM Cliente ORDER BY nombre") fun clientes(): Flow<List<Cliente>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarCliente(c: Cliente)

    @Query("SELECT * FROM Recordatorio ORDER BY fecha") fun recordatorios(): Flow<List<Recordatorio>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarRecordatorio(r: Recordatorio)
    @Query("DELETE FROM Recordatorio WHERE id = :id") suspend fun borrarRecordatorio(id: Long)

    @Query("SELECT * FROM Tarea ORDER BY id") fun tareas(): Flow<List<Tarea>>
    @Insert suspend fun insertarTareas(t: List<Tarea>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarTarea(t: Tarea)
    @Query("DELETE FROM Tarea WHERE id = :id") suspend fun borrarTarea(id: Long)

    @Query("SELECT * FROM Pago") fun pagos(): Flow<List<Pago>>
    @Insert suspend fun insertarPago(p: Pago): Long
    @Query("DELETE FROM Pago WHERE id = :id") suspend fun borrarPago(id: Long)

    @Query("SELECT * FROM Gasto ORDER BY fecha DESC") fun gastos(): Flow<List<Gasto>>
    @Insert suspend fun insertarGasto(g: Gasto)
    @Query("DELETE FROM Gasto WHERE id = :id") suspend fun borrarGasto(id: Long)

    @Query("SELECT * FROM GastoFijo ORDER BY concepto") fun gastosFijos(): Flow<List<GastoFijo>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarGastoFijo(g: GastoFijo)
    @Query("DELETE FROM GastoFijo WHERE id = :id") suspend fun borrarGastoFijo(id: Long)

    // Para restaurar un respaldo: se vacía todo y se vuelve a llenar dentro de una transacción.
    @Query("DELETE FROM Pedido") suspend fun vaciarPedidos()
    @Query("DELETE FROM Pago") suspend fun vaciarPagos()
    @Query("DELETE FROM Gasto") suspend fun vaciarGastos()
    @Query("DELETE FROM GastoFijo") suspend fun vaciarGastosFijos()
    @Query("DELETE FROM Cliente") suspend fun vaciarClientes()
    @Query("DELETE FROM Recordatorio") suspend fun vaciarRecordatorios()
    @Query("DELETE FROM Tarea") suspend fun vaciarTareas()
    @Query("DELETE FROM Setting") suspend fun vaciarSettings()

    @Query("SELECT * FROM Setting") fun settings(): Flow<List<Setting>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarSetting(s: Setting)
}

@Database(entities = [Pedido::class, Pago::class, Gasto::class, Setting::class, Cliente::class, Recordatorio::class, Tarea::class, GastoFijo::class], version = 3, exportSchema = false)
abstract class TallerDb : RoomDatabase() {
    abstract fun dao(): TallerDao

    companion object {
        @Volatile private var instancia: TallerDb? = null
        fun get(ctx: Context): TallerDb = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(ctx.applicationContext, TallerDb::class.java, "taller.db")
                .addMigrations(MIGRACION_1_2, MIGRACION_2_3)
                .build().also { instancia = it }
        }
    }
}

/** Fase 1 -> 2: conserva pedidos, pagos y gastos; agrega entrega, clientes, recordatorios y checklists. */
val MIGRACION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Pedido ADD COLUMN entrega INTEGER")
        db.execSQL("CREATE TABLE IF NOT EXISTS Cliente (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, nombre TEXT NOT NULL, telefono TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Recordatorio (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, titulo TEXT NOT NULL, fecha INTEGER NOT NULL, repite TEXT NOT NULL, hecho INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Tarea (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, pedidoId INTEGER NOT NULL, texto TEXT NOT NULL, hecha INTEGER NOT NULL)")
    }
}

/** Fase 2 -> 3: origen de la venta y gastos fijos. */
val MIGRACION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Pedido ADD COLUMN origen TEXT")
        db.execSQL("CREATE TABLE IF NOT EXISTS GastoFijo (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, concepto TEXT NOT NULL, categoria TEXT NOT NULL, montoCents INTEGER NOT NULL)")
    }
}

/** Pasos que se crean solos al abrir un pedido, según la máquina. */
fun pasosDe(proceso: String): List<String> = when (proceso) {
    "Láser" -> listOf("Diseño aprobado", "Corte / grabado", "Acabado", "Empaque")
    "Resina" -> listOf("Archivo y soportes", "Impresión", "Lavado", "Curado", "Quitar soportes", "Empaque")
    "Filamento" -> listOf("Archivo", "Impresión", "Quitar soportes", "Acabado", "Empaque")
    else -> listOf("Diseño aprobado", "Corte", "Depilado", "Transfer y colocación", "Empaque")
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
