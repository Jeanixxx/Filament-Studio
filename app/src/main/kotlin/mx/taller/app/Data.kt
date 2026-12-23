package mx.taller.app

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import taller.Calor
import taller.Etapas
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
    val materialId: Long? = null, // material que se descuenta al entregar
    val consumo: Double? = null, // cuánto material usa el pedido, en la unidad del material
    val horasMaquina: Double? = null, // horas de máquina del pedido (para el mantenimiento)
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

@Entity
data class Material(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val proceso: String,
    val unidad: String, // ml, g, cm²…
    val stock: Double,
    val minimo: Double,
    val proveedor: String = "",
)

@Entity
data class Proveedor(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val telefono: String = "",
    val notas: String = "", // dónde comprar y a cuánto
)

/** Tarea de mantenimiento que toca cada tantas horas de uso de la máquina. */
@Entity
data class Mantenimiento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val proceso: String,
    val tarea: String,
    val cadaHoras: Double,
    val desde: Long = System.currentTimeMillis(), // último servicio
)

/** Merma, falla o reposición por garantía: lo que te cuesta rehacer un trabajo. */
@Entity
data class Falla(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fecha: Long = System.currentTimeMillis(),
    val tipo: String, // "Merma" o "Reposición"
    val proceso: String,
    val descripcion: String,
    val costoCents: Long,
)

@Entity
data class Feria(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val fecha: Long = System.currentTimeMillis(),
    val llevado: String = "",
    val gastoCents: Long = 0,
    val ventasCents: Long = 0,
)

@Entity
data class Idea(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titulo: String,
    val nota: String = "",
    val estado: String = "Idea", // Idea, Prueba, A la venta
    val fecha: Long = System.currentTimeMillis(),
)

/** Archivo de diseño y si su licencia permite vender lo que haces con él. */
@Entity
data class Diseno(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val fuente: String = "",
    val licencia: String = "Sin revisar", // Comercial, Personal, Sin revisar
)

/** Una publicación en redes: pasa por Idea → Grabar → Editar → Programado → Publicado. */
@Entity
data class Publicacion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titulo: String,
    val texto: String = "",
    val plataforma: String = "Instagram",
    val estado: String = Contenido.IDEA,
    val fecha: Long, // día en que toca publicar
    val material: String = "", // dónde están las fotos o videos listos
)

object Contenido {
    const val IDEA = "Idea"
    val orden = listOf(IDEA, "Grabar", "Editar", "Programado", "Publicado")
    const val PUBLICADO = "Publicado"
    fun siguiente(e: String): String? = orden.getOrNull(orden.indexOf(e) + 1)
}

/** Texto o hashtags guardados para copiar y pegar al publicar. */
@Entity
data class Texto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titulo: String,
    val contenido: String,
    val tipo: String = "Texto", // Texto o Hashtags
)

/** Temporada que se repite cada año (Reyes, San Valentín, 10 de mayo…). */
@Entity
data class Promocion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val mes: Int,
    val dia: Int,
    val notas: String = "",
    val anticipoDias: Int = 30, // cuántos días antes empezar a preparar
)

/** Persona interesada a la que hay que dar seguimiento por WhatsApp. Tú siempre envías el mensaje. */
@Entity
data class Prospecto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val whatsapp: String, // 10 dígitos (México) o con lada
    val producto: String = "",
    val detalle: String = "",
    val presupuestoCents: Long = 0,
    val etapa: String = Etapas.NUEVO,
    val calor: String = Calor.TIBIO,
    val ultimoContacto: Long? = null,
    val proximo: Long? = null, // cuándo toca escribirle
    val toques: Int = 0, // toques hechos en la etapa actual
    val sinRespuesta: Int = 0, // toques seguidos sin que conteste (máx. 4)
    val notas: String = "",
    val permiso: Boolean = false, // dijo que sí a que le des seguimiento
    val permisoFecha: Long? = null,
    val noContactar: Boolean = false,
    val motivoPerdida: String = "",
    val cicloInicio: Long = System.currentTimeMillis(), // cuándo empezó la etapa actual
    val creado: Long = System.currentTimeMillis(),
)

/** Perfil de parámetros de una máquina para un material (ej. Láser · MDF 3 mm). */
@Entity
data class Perfil(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val proceso: String,
    val nombre: String,
    val notas: String = "",
    val unidad: String = "mm/min", // unidad de la velocidad de las capas
)

/** Una capa del láser, como en LightBurn → Cuts / Layers: modo, velocidad, potencia, salida y aire. */
@Entity
data class Capa(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val perfilId: Long,
    val etiqueta: String, // C01, C02…
    val capa: String, // número de capa/color: 00, 01, 02…
    val color: String, // #RRGGBB
    val modo: String, // Line, Fill, Fill+Line, Offset Fill, Image
    val velocidad: Double,
    val potencia: Double, // %
    val salida: Boolean = true,
    val aire: Boolean = true,
)

/** Ajuste suelto de un perfil: «Exposición base (s)» = 30, «Temp. boquilla (°C)» = 210… */
@Entity
data class Ajuste(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val perfilId: Long,
    val nombre: String,
    val valor: String,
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
    @Insert suspend fun insertarRecordatorio(r: Recordatorio): Long

    @Query("SELECT * FROM Tarea ORDER BY id") fun tareas(): Flow<List<Tarea>>
    @Insert suspend fun insertarTareas(t: List<Tarea>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarTarea(t: Tarea)
    @Query("DELETE FROM Tarea WHERE id = :id") suspend fun borrarTarea(id: Long)

    @Query("SELECT * FROM Pago") fun pagos(): Flow<List<Pago>>
    @Insert suspend fun insertarPago(p: Pago): Long
    @Query("DELETE FROM Pago WHERE id = :id") suspend fun borrarPago(id: Long)

    @Query("SELECT * FROM Gasto ORDER BY fecha DESC") fun gastos(): Flow<List<Gasto>>
    @Insert suspend fun insertarGasto(g: Gasto): Long
    @Query("DELETE FROM Gasto WHERE id = :id") suspend fun borrarGasto(id: Long)

    @Query("SELECT * FROM Pedido WHERE id = :id") suspend fun pedido(id: Long): Pedido?

    @Query("SELECT * FROM Material ORDER BY nombre") fun materiales(): Flow<List<Material>>
    @Query("SELECT * FROM Material WHERE id = :id") suspend fun material(id: Long): Material?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarMaterial(m: Material)
    @Query("DELETE FROM Material WHERE id = :id") suspend fun borrarMaterial(id: Long)
    @Query("DELETE FROM Material") suspend fun vaciarMateriales()

    @Query("SELECT * FROM Proveedor ORDER BY nombre") fun proveedores(): Flow<List<Proveedor>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarProveedor(p: Proveedor)
    @Query("DELETE FROM Proveedor WHERE id = :id") suspend fun borrarProveedor(id: Long)
    @Query("DELETE FROM Proveedor") suspend fun vaciarProveedores()

    @Query("SELECT * FROM Mantenimiento ORDER BY proceso, tarea") fun mantenimientos(): Flow<List<Mantenimiento>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarMantenimiento(m: Mantenimiento)
    @Query("DELETE FROM Mantenimiento WHERE id = :id") suspend fun borrarMantenimiento(id: Long)
    @Query("DELETE FROM Mantenimiento") suspend fun vaciarMantenimientos()

    @Query("SELECT * FROM Falla ORDER BY fecha DESC") fun fallas(): Flow<List<Falla>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarFalla(f: Falla)
    @Query("DELETE FROM Falla WHERE id = :id") suspend fun borrarFalla(id: Long)
    @Query("DELETE FROM Falla") suspend fun vaciarFallas()

    @Query("SELECT * FROM Feria ORDER BY fecha DESC") fun ferias(): Flow<List<Feria>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarFeria(f: Feria)
    @Query("DELETE FROM Feria WHERE id = :id") suspend fun borrarFeria(id: Long)
    @Query("DELETE FROM Feria") suspend fun vaciarFerias()

    @Query("SELECT * FROM Idea ORDER BY fecha DESC") fun ideas(): Flow<List<Idea>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarIdea(i: Idea)
    @Query("DELETE FROM Idea WHERE id = :id") suspend fun borrarIdea(id: Long)
    @Insert suspend fun insertarIdea(i: Idea): Long
    @Query("DELETE FROM Idea") suspend fun vaciarIdeas()

    @Query("SELECT * FROM Diseno ORDER BY nombre") fun disenos(): Flow<List<Diseno>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarDiseno(d: Diseno)
    @Query("DELETE FROM Diseno WHERE id = :id") suspend fun borrarDiseno(id: Long)
    @Query("DELETE FROM Diseno") suspend fun vaciarDisenos()

    @Query("SELECT * FROM Publicacion ORDER BY fecha") fun publicaciones(): Flow<List<Publicacion>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarPublicacion(p: Publicacion)
    @Query("DELETE FROM Publicacion WHERE id = :id") suspend fun borrarPublicacion(id: Long)
    @Query("DELETE FROM Publicacion") suspend fun vaciarPublicaciones()

    @Query("SELECT * FROM Texto ORDER BY titulo") fun textos(): Flow<List<Texto>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarTexto(t: Texto)
    @Query("DELETE FROM Texto WHERE id = :id") suspend fun borrarTexto(id: Long)
    @Query("DELETE FROM Texto") suspend fun vaciarTextos()

    @Query("SELECT * FROM Promocion ORDER BY mes, dia") fun promociones(): Flow<List<Promocion>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarPromocion(p: Promocion)
    @Query("DELETE FROM Promocion WHERE id = :id") suspend fun borrarPromocion(id: Long)
    @Query("DELETE FROM Promocion") suspend fun vaciarPromociones()

    @Query("SELECT * FROM Prospecto ORDER BY proximo IS NULL, proximo") fun prospectos(): Flow<List<Prospecto>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarProspecto(p: Prospecto)
    @Query("DELETE FROM Prospecto WHERE id = :id") suspend fun borrarProspecto(id: Long)
    @Query("DELETE FROM Prospecto") suspend fun vaciarProspectos()

    @Query("SELECT * FROM Perfil ORDER BY proceso, nombre") fun perfiles(): Flow<List<Perfil>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarPerfil(p: Perfil): Long
    @Query("DELETE FROM Perfil WHERE id = :id") suspend fun borrarPerfil(id: Long)
    @Query("DELETE FROM Perfil") suspend fun vaciarPerfiles()
    @Query("SELECT * FROM Capa ORDER BY id") fun capas(): Flow<List<Capa>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarCapa(c: Capa)
    @Query("DELETE FROM Capa WHERE id = :id") suspend fun borrarCapa(id: Long)
    @Query("DELETE FROM Capa WHERE perfilId = :id") suspend fun borrarCapasDe(id: Long)
    @Query("DELETE FROM Capa") suspend fun vaciarCapas()
    @Query("SELECT * FROM Ajuste ORDER BY id") fun ajustes(): Flow<List<Ajuste>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarAjuste(a: Ajuste)
    @Query("DELETE FROM Ajuste WHERE id = :id") suspend fun borrarAjuste(id: Long)
    @Query("DELETE FROM Ajuste WHERE perfilId = :id") suspend fun borrarAjustesDe(id: Long)
    @Query("DELETE FROM Ajuste") suspend fun vaciarAjustes()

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

@Database(entities = [Pedido::class, Pago::class, Gasto::class, Setting::class, Cliente::class, Recordatorio::class, Tarea::class, GastoFijo::class,
        Material::class, Proveedor::class, Mantenimiento::class, Falla::class, Feria::class, Idea::class, Diseno::class,
        Publicacion::class, Texto::class, Promocion::class, Prospecto::class,
        Perfil::class, Capa::class, Ajuste::class], version = 7, exportSchema = false)
abstract class TallerDb : RoomDatabase() {
    abstract fun dao(): TallerDao

    companion object {
        @Volatile private var instancia: TallerDb? = null
        fun get(ctx: Context): TallerDb = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(ctx.applicationContext, TallerDb::class.java, "taller.db")
                .addMigrations(MIGRACION_1_2, MIGRACION_2_3, MIGRACION_3_4, MIGRACION_4_5, MIGRACION_5_6, MIGRACION_6_7)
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

/** Fase 3 -> 4: inventario, proveedores, mantenimiento, fallas, ferias, ideas y archivos de diseño. */
val MIGRACION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Pedido ADD COLUMN materialId INTEGER")
        db.execSQL("ALTER TABLE Pedido ADD COLUMN consumo REAL")
        db.execSQL("ALTER TABLE Pedido ADD COLUMN horasMaquina REAL")
        val pk = "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"
        db.execSQL("CREATE TABLE IF NOT EXISTS Material ($pk, nombre TEXT NOT NULL, proceso TEXT NOT NULL, unidad TEXT NOT NULL, stock REAL NOT NULL, minimo REAL NOT NULL, proveedor TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Proveedor ($pk, nombre TEXT NOT NULL, telefono TEXT NOT NULL, notas TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Mantenimiento ($pk, proceso TEXT NOT NULL, tarea TEXT NOT NULL, cadaHoras REAL NOT NULL, desde INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Falla ($pk, fecha INTEGER NOT NULL, tipo TEXT NOT NULL, proceso TEXT NOT NULL, descripcion TEXT NOT NULL, costoCents INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Feria ($pk, nombre TEXT NOT NULL, fecha INTEGER NOT NULL, llevado TEXT NOT NULL, gastoCents INTEGER NOT NULL, ventasCents INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Idea ($pk, titulo TEXT NOT NULL, nota TEXT NOT NULL, estado TEXT NOT NULL, fecha INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Diseno ($pk, nombre TEXT NOT NULL, fuente TEXT NOT NULL, licencia TEXT NOT NULL)")
    }
}

/** Fase 4 -> 5: publicaciones, textos y temporadas. */
val MIGRACION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val pk = "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"
        db.execSQL("CREATE TABLE IF NOT EXISTS Publicacion ($pk, titulo TEXT NOT NULL, texto TEXT NOT NULL, plataforma TEXT NOT NULL, estado TEXT NOT NULL, fecha INTEGER NOT NULL, material TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Texto ($pk, titulo TEXT NOT NULL, contenido TEXT NOT NULL, tipo TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Promocion ($pk, nombre TEXT NOT NULL, mes INTEGER NOT NULL, dia INTEGER NOT NULL, notas TEXT NOT NULL, anticipoDias INTEGER NOT NULL)")
    }
}

/** Fase 5 -> 6: seguimiento de prospectos por WhatsApp. */
val MIGRACION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS Prospecto (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, nombre TEXT NOT NULL, whatsapp TEXT NOT NULL, producto TEXT NOT NULL, detalle TEXT NOT NULL, presupuestoCents INTEGER NOT NULL, etapa TEXT NOT NULL, calor TEXT NOT NULL, ultimoContacto INTEGER, proximo INTEGER, toques INTEGER NOT NULL, sinRespuesta INTEGER NOT NULL, notas TEXT NOT NULL, permiso INTEGER NOT NULL, permisoFecha INTEGER, noContactar INTEGER NOT NULL, motivoPerdida TEXT NOT NULL, cicloInicio INTEGER NOT NULL, creado INTEGER NOT NULL)")
    }
}

/**
 * Cambia la etapa de un pedido. Al pasar a Entregado se descuenta el material; si se deshace, se devuelve.
 * La usan la pantalla y Aurora (AuroraTaller), para que las dos hagan exactamente lo mismo.
 */
suspend fun TallerDao.cambiarEstadoDe(id: Long, nuevo: String): Pedido? {
    val actual = pedido(id) ?: return null
    actualizarPedido(actual.copy(estado = nuevo))
    val mat = actual.materialId?.let { material(it) }
    val uso = actual.consumo
    if (mat != null && uso != null) {
        if (nuevo == Estados.ENTREGADO && actual.estado != Estados.ENTREGADO) guardarMaterial(mat.copy(stock = mat.stock - uso))
        else if (actual.estado == Estados.ENTREGADO && nuevo != Estados.ENTREGADO) guardarMaterial(mat.copy(stock = mat.stock + uso))
    }
    return actual
}

/** Fase 6 -> 7: perfiles de parámetros (láser, resina, filamento, plotter). */
val MIGRACION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val pk = "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL"
        db.execSQL("CREATE TABLE IF NOT EXISTS Perfil ($pk, proceso TEXT NOT NULL, nombre TEXT NOT NULL, notas TEXT NOT NULL, unidad TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Capa ($pk, perfilId INTEGER NOT NULL, etiqueta TEXT NOT NULL, capa TEXT NOT NULL, color TEXT NOT NULL, modo TEXT NOT NULL, velocidad REAL NOT NULL, potencia REAL NOT NULL, salida INTEGER NOT NULL, aire INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS Ajuste ($pk, perfilId INTEGER NOT NULL, nombre TEXT NOT NULL, valor TEXT NOT NULL)")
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
        Tarifa("meta_mes", "Meta de ventas del mes ($)", 10000.0),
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
