package mx.taller.app

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** Respaldo en un solo archivo JSON. Se guarda donde quieras (Drive, Descargas) y se restaura en cualquier teléfono. */
object Respaldo {
    private fun <T> List<T>.arr(f: (T) -> JSONObject) = JSONArray().also { a -> forEach { a.put(f(it)) } }
    private fun JSONObject.lista(k: String): List<JSONObject> =
        optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()
    private fun JSONObject.largoOpc(k: String): Long? = if (has(k) && !isNull(k)) getLong(k) else null
    private fun JSONObject.realOpc(k: String): Double? = if (has(k) && !isNull(k)) getDouble(k) else null
    private fun JSONObject.textoOpc(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null

    /** Las tablas con el nombre que llevan en el respaldo y en la interfaz (puente.js) -> el que tienen en la base. */
    val tablas = mapOf(
        "pedidos" to "Pedido", "pagos" to "Pago", "gastos" to "Gasto", "gastosFijos" to "GastoFijo", "clientes" to "Cliente",
        "recordatorios" to "Recordatorio", "tareas" to "Tarea", "materiales" to "Material", "proveedores" to "Proveedor",
        "mantenimientos" to "Mantenimiento", "fallas" to "Falla", "ferias" to "Feria", "ideas" to "Idea", "disenos" to "Diseno",
        "publicaciones" to "Publicacion", "textos" to "Texto", "promociones" to "Promocion", "prospectos" to "Prospecto",
        "perfiles" to "Perfil", "capas" to "Capa", "ajustes" to "Ajuste",
    )

    /** Todo lo guardado, tabla por tabla. Lo usan el respaldo y la interfaz, para que las dos lean exactamente lo mismo. */
    suspend fun datos(d: TallerDao): JSONObject {
        val o = JSONObject()
        o.put("pedidos", d.pedidos().first().arr {
            JSONObject().put("id", it.id).put("cliente", it.cliente).put("descripcion", it.descripcion)
                .put("proceso", it.proceso).put("piezas", it.piezas).put("costo", it.costoCents).put("precio", it.precioCents)
                .put("estado", it.estado).put("creado", it.creado)
                .put("entrega", it.entrega ?: JSONObject.NULL).put("origen", it.origen ?: JSONObject.NULL)
                .put("materialId", it.materialId ?: JSONObject.NULL).put("consumo", it.consumo ?: JSONObject.NULL)
                .put("horasMaquina", it.horasMaquina ?: JSONObject.NULL)
        })
        o.put("pagos", d.pagos().first().arr {
            JSONObject().put("id", it.id).put("pedidoId", it.pedidoId).put("monto", it.montoCents).put("fecha", it.fecha)
        })
        o.put("gastos", d.gastos().first().arr {
            JSONObject().put("id", it.id).put("concepto", it.concepto).put("categoria", it.categoria)
                .put("monto", it.montoCents).put("fecha", it.fecha)
        })
        o.put("gastosFijos", d.gastosFijos().first().arr {
            JSONObject().put("id", it.id).put("concepto", it.concepto).put("categoria", it.categoria).put("monto", it.montoCents)
        })
        o.put("clientes", d.clientes().first().arr {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("telefono", it.telefono)
        })
        o.put("recordatorios", d.recordatorios().first().arr {
            JSONObject().put("id", it.id).put("titulo", it.titulo).put("fecha", it.fecha)
                .put("repite", it.repite).put("hecho", it.hecho)
        })
        o.put("tareas", d.tareas().first().arr {
            JSONObject().put("id", it.id).put("pedidoId", it.pedidoId).put("texto", it.texto).put("hecha", it.hecha)
        })
        o.put("materiales", d.materiales().first().arr {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("proceso", it.proceso).put("unidad", it.unidad)
                .put("stock", it.stock).put("minimo", it.minimo).put("proveedor", it.proveedor)
        })
        o.put("proveedores", d.proveedores().first().arr {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("telefono", it.telefono).put("notas", it.notas)
        })
        o.put("mantenimientos", d.mantenimientos().first().arr {
            JSONObject().put("id", it.id).put("proceso", it.proceso).put("tarea", it.tarea)
                .put("cadaHoras", it.cadaHoras).put("desde", it.desde)
        })
        o.put("fallas", d.fallas().first().arr {
            JSONObject().put("id", it.id).put("fecha", it.fecha).put("tipo", it.tipo).put("proceso", it.proceso)
                .put("descripcion", it.descripcion).put("costo", it.costoCents)
        })
        o.put("ferias", d.ferias().first().arr {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("fecha", it.fecha).put("llevado", it.llevado)
                .put("gasto", it.gastoCents).put("ventas", it.ventasCents)
        })
        o.put("ideas", d.ideas().first().arr {
            JSONObject().put("id", it.id).put("titulo", it.titulo).put("nota", it.nota).put("estado", it.estado).put("fecha", it.fecha)
        })
        o.put("disenos", d.disenos().first().arr {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("fuente", it.fuente).put("licencia", it.licencia)
        })
        o.put("publicaciones", d.publicaciones().first().arr {
            JSONObject().put("id", it.id).put("titulo", it.titulo).put("texto", it.texto).put("plataforma", it.plataforma)
                .put("estado", it.estado).put("fecha", it.fecha).put("material", it.material)
        })
        o.put("textos", d.textos().first().arr {
            JSONObject().put("id", it.id).put("titulo", it.titulo).put("contenido", it.contenido).put("tipo", it.tipo)
        })
        o.put("promociones", d.promociones().first().arr {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("mes", it.mes).put("dia", it.dia)
                .put("notas", it.notas).put("anticipoDias", it.anticipoDias)
        })
        o.put("prospectos", d.prospectos().first().arr {
            JSONObject().put("id", it.id).put("nombre", it.nombre).put("whatsapp", it.whatsapp).put("producto", it.producto)
                .put("detalle", it.detalle).put("presupuesto", it.presupuestoCents).put("etapa", it.etapa).put("calor", it.calor)
                .put("ultimoContacto", it.ultimoContacto ?: JSONObject.NULL).put("proximo", it.proximo ?: JSONObject.NULL)
                .put("toques", it.toques).put("sinRespuesta", it.sinRespuesta).put("notas", it.notas)
                .put("permiso", it.permiso).put("permisoFecha", it.permisoFecha ?: JSONObject.NULL)
                .put("noContactar", it.noContactar).put("motivoPerdida", it.motivoPerdida)
                .put("cicloInicio", it.cicloInicio).put("creado", it.creado)
        })
        o.put("perfiles", d.perfiles().first().arr {
            JSONObject().put("id", it.id).put("proceso", it.proceso).put("nombre", it.nombre).put("notas", it.notas).put("unidad", it.unidad)
        })
        o.put("capas", d.capas().first().arr {
            JSONObject().put("id", it.id).put("perfilId", it.perfilId).put("etiqueta", it.etiqueta).put("capa", it.capa)
                .put("color", it.color).put("modo", it.modo).put("velocidad", it.velocidad).put("potencia", it.potencia)
                .put("salida", it.salida).put("aire", it.aire)
        })
        o.put("ajustes", d.ajustes().first().arr {
            JSONObject().put("id", it.id).put("perfilId", it.perfilId).put("nombre", it.nombre).put("valor", it.valor)
        })
        o.put("tarifas", d.settings().first().arr { JSONObject().put("key", it.key).put("value", it.value) })

        return o
    }

    suspend fun exportar(ctx: Context, uri: Uri) {
        val o = datos(TallerDb.get(ctx).dao())
        o.put("app", "taller"); o.put("version", 7); o.put("fecha", System.currentTimeMillis())
        o.put("interfaz", Puente.extra(ctx))
        val salida = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("No se pudo abrir el archivo")
        salida.use { it.write(o.toString().toByteArray(Charsets.UTF_8)) }
    }

    suspend fun importar(ctx: Context, uri: Uri) {
        val texto = (ctx.contentResolver.openInputStream(uri) ?: error("No se pudo abrir el archivo"))
            .use { it.readBytes().toString(Charsets.UTF_8) }
        val o = JSONObject(texto)
        require(o.optString("app") == "taller") { "el archivo no es un respaldo del Taller" }

        val db = TallerDb.get(ctx)
        val d = db.dao()
        // Todo o nada: si algo falla, se queda lo que ya había.
        db.withTransaction {
            d.vaciarPedidos(); d.vaciarPagos(); d.vaciarGastos(); d.vaciarGastosFijos()
            d.vaciarClientes(); d.vaciarRecordatorios(); d.vaciarTareas(); d.vaciarSettings()
            d.vaciarMateriales(); d.vaciarProveedores(); d.vaciarMantenimientos(); d.vaciarFallas(); d.vaciarFerias(); d.vaciarIdeas(); d.vaciarDisenos()
            d.vaciarPublicaciones(); d.vaciarTextos(); d.vaciarPromociones(); d.vaciarProspectos(); d.vaciarPerfiles(); d.vaciarCapas(); d.vaciarAjustes()
            (tablas.keys + "tarifas").forEach { t -> o.lista(t).forEach { guardar(d, t, it) } }
        }
        Puente.guardarExtra(ctx, o.optJSONObject("interfaz") ?: JSONObject())
    }

    /** Guarda un renglón en su tabla: si ese id ya existe, lo reemplaza. Lo usan restaurar un respaldo y la interfaz. */
    suspend fun guardar(d: TallerDao, tabla: String, it: JSONObject) {
        when (tabla) {
            "pedidos" -> d.guardarPedido(Pedido(it.getLong("id"), it.getString("cliente"), it.getString("descripcion"),
                it.getString("proceso"), it.getInt("piezas"), it.getLong("costo"), it.getLong("precio"),
                it.getString("estado"), it.getLong("creado"), it.largoOpc("entrega"), it.textoOpc("origen"),
                it.largoOpc("materialId"), it.realOpc("consumo"), it.realOpc("horasMaquina")))
            "pagos" -> d.guardarPago(Pago(it.getLong("id"), it.getLong("pedidoId"), it.getLong("monto"), it.getLong("fecha")))
            "gastos" -> d.guardarGasto(Gasto(it.getLong("id"), it.getString("concepto"), it.getString("categoria"), it.getLong("monto"), it.getLong("fecha")))
            "gastosFijos" -> d.guardarGastoFijo(GastoFijo(it.getLong("id"), it.getString("concepto"), it.getString("categoria"), it.getLong("monto")))
            "clientes" -> d.guardarCliente(Cliente(it.getLong("id"), it.getString("nombre"), it.getString("telefono")))
            "recordatorios" -> d.guardarRecordatorio(Recordatorio(it.getLong("id"), it.getString("titulo"), it.getLong("fecha"), it.getString("repite"), it.getBoolean("hecho")))
            "tareas" -> d.guardarTarea(Tarea(it.getLong("id"), it.getLong("pedidoId"), it.getString("texto"), it.getBoolean("hecha")))
            "materiales" -> d.guardarMaterial(Material(it.getLong("id"), it.getString("nombre"), it.getString("proceso"), it.getString("unidad"),
                it.getDouble("stock"), it.getDouble("minimo"), it.getString("proveedor")))
            "proveedores" -> d.guardarProveedor(Proveedor(it.getLong("id"), it.getString("nombre"), it.getString("telefono"), it.getString("notas")))
            "mantenimientos" -> d.guardarMantenimiento(Mantenimiento(it.getLong("id"), it.getString("proceso"), it.getString("tarea"), it.getDouble("cadaHoras"), it.getLong("desde")))
            "fallas" -> d.guardarFalla(Falla(it.getLong("id"), it.getLong("fecha"), it.getString("tipo"), it.getString("proceso"), it.getString("descripcion"), it.getLong("costo")))
            "ferias" -> d.guardarFeria(Feria(it.getLong("id"), it.getString("nombre"), it.getLong("fecha"), it.getString("llevado"), it.getLong("gasto"), it.getLong("ventas")))
            "ideas" -> d.guardarIdea(Idea(it.getLong("id"), it.getString("titulo"), it.getString("nota"), it.getString("estado"), it.getLong("fecha")))
            "disenos" -> d.guardarDiseno(Diseno(it.getLong("id"), it.getString("nombre"), it.getString("fuente"), it.getString("licencia")))
            "publicaciones" -> d.guardarPublicacion(Publicacion(it.getLong("id"), it.getString("titulo"), it.getString("texto"), it.getString("plataforma"),
                it.getString("estado"), it.getLong("fecha"), it.getString("material")))
            "textos" -> d.guardarTexto(Texto(it.getLong("id"), it.getString("titulo"), it.getString("contenido"), it.getString("tipo")))
            "promociones" -> d.guardarPromocion(Promocion(it.getLong("id"), it.getString("nombre"), it.getInt("mes"), it.getInt("dia"), it.getString("notas"), it.getInt("anticipoDias")))
            "prospectos" -> d.guardarProspecto(Prospecto(
                id = it.getLong("id"), nombre = it.getString("nombre"), whatsapp = it.getString("whatsapp"),
                producto = it.getString("producto"), detalle = it.getString("detalle"),
                presupuestoCents = it.getLong("presupuesto"), etapa = it.getString("etapa"), calor = it.getString("calor"),
                ultimoContacto = it.largoOpc("ultimoContacto"), proximo = it.largoOpc("proximo"),
                toques = it.getInt("toques"), sinRespuesta = it.getInt("sinRespuesta"), notas = it.getString("notas"),
                permiso = it.getBoolean("permiso"), permisoFecha = it.largoOpc("permisoFecha"),
                noContactar = it.getBoolean("noContactar"), motivoPerdida = it.getString("motivoPerdida"),
                cicloInicio = it.getLong("cicloInicio"), creado = it.getLong("creado"),
                ))
            "perfiles" -> d.guardarPerfil(Perfil(it.getLong("id"), it.getString("proceso"), it.getString("nombre"), it.getString("notas"), it.getString("unidad")))
            "capas" -> d.guardarCapa(Capa(it.getLong("id"), it.getLong("perfilId"), it.getString("etiqueta"), it.getString("capa"), it.getString("color"),
                it.getString("modo"), it.getDouble("velocidad"), it.getDouble("potencia"), it.getBoolean("salida"), it.getBoolean("aire")))
            "ajustes" -> d.guardarAjuste(Ajuste(it.getLong("id"), it.getLong("perfilId"), it.getString("nombre"), it.getString("valor")))
            "tarifas" -> d.guardarSetting(Setting(it.getString("key"), it.getDouble("value")))
            else -> error("no existe la tabla «$tabla»")
        }
    }
}
