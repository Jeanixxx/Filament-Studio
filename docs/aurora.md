# Conexión con Aurora (desde 0.8; contrato v2 desde 0.10)

Aurora, el asistente de voz de Jean (repo Jeanixxx/Aurora, paquete `com.aurora`), usa el Taller como una de sus
«apps conectadas». Del lado de Aurora el contrato está en `docs/apps-conectadas.md` de su repo; aquí está lo que hace el Taller.

```
Aurora (teléfono) --ContentResolver.call("mx.taller.app.aurora", método, id, {"json": …})--> AuroraProvider
                  <------------------- Bundle "result" (texto JSON) ---------------------
```

## Piezas
| Archivo | Qué hace |
|---|---|
| `core/.../AuroraCatalogo.kt` | Las herramientas: nombre, datos, si crea, cambia o borra, y qué función la hace. |
| `core/.../AuroraPedidos.kt`, `AuroraProspectos.kt`, `AuroraCosas.kt` | Lo que hace cada una, con las reglas de la pantalla. Las cosas sencillas (materiales, ferias, ideas…) solo declaran sus campos. |
| `core/.../AuroraBase.kt` | La base como renglones, la `Obra` (junta cambios; si algo no quedó claro no guarda ninguno) y la `Libreta` para deshacer. |
| `core/.../TallerAurora.kt` | Corre una orden, no la repite y la deshace. |
| `core/.../Aurora.kt`, `AuroraDatos.kt` | Montos, cantidades y días dichos en voz alta, reconocer algo por su nombre, recibos, firma. |
| `app/.../AuroraProvider.kt` | La puerta: revisa que quien llame sea `com.aurora` con su firma y que la conexión esté encendida. |
| `app/.../AuroraTaller.kt` | Une todo eso con Room por el mismo camino que la pantalla (`Respaldo.datos` y `Respaldo.guardar`), en una transacción. |
| `app/.../AuroraConexion.kt` | Interruptor, recibos, libreta y lo que Aurora anotó (SharedPreferences: no toca la base ni los respaldos). |
| `assets/interfaz/` (`ventanas.js`, `taller.js`) | Tarjeta «Aurora anotó» en Hoy con «Deshacer» y el interruptor en Ajustes > Aurora. |

## Métodos
| method | arg | json | result |
|---|---|---|---|
| `tools` | `""` | `{}` | `{"ok": true, "tools": [{"name", "description", "effect", "params", "kind"?, "undo"?, "confirm"?}]}` |
| `run` | id de la orden de Aurora | `{"tool": "…", "args": {…}}` | `{"ok": true, "message": "…"}` o `{"ok": false, "error": "…"}` |

- `effect`: `read` o `write`. Las `write` traen `kind`: `create`, `change` o `delete`, y `undo: true` (todas se deshacen).
- Con el hub nuevo, `create` y `change` se hacen de una vez y Aurora lo dice; `delete` siempre pide el sí. El hub viejo
  sigue preguntando antes de toda `write`, con `confirm` (la pregunta, con `{dato}` donde va lo dicho).
- Los datos llegan como texto, número o sí/no: da igual `"80"` que `80`. Los opcionales empiezan con «(opcional)».
- Mismo id, misma respuesta: una orden que escribe y llega dos veces no se repite (se guardan los últimos 50 recibos).
- `message` y `error` son frases cortas en español para decirse en voz alta. Si falta algo o hay dos que coinciden,
  `error` es la pregunta («Hay 2 que coinciden con «Carla»: ¿Carla Ruiz o Carla Soto?») y no se cambia nada.

## Herramientas
**Leen:** `resumen_de_hoy`, `pedidos_pendientes`, `ver_pedido`, `cobros_pendientes`, `ventas_del_mes`, `cotizar`, `ver_clientes`,
`ver_prospectos`, `seguimientos_de_hoy`, `ver_materiales`, `materiales_por_acabarse`, `ver_proveedores`, `ver_mantenimientos`,
`ver_fallas`, `ver_gastos`, `ver_gastos_fijos`, `ver_recordatorios`, `ver_ferias`, `ver_ideas`, `ver_disenos`, `ver_publicaciones`,
`ver_promociones`, `ver_textos`, `ver_perfiles`, `ver_tarifas`.

**Crean:** `crear_pedido`, `crear_cliente`, `registrar_pago`, `agregar_paso`, `crear_prospecto`, `registrar_gasto`, `crear_gasto_fijo`,
`registrar_gastos_fijos`, `nuevo_recordatorio`, `crear_material`, `crear_proveedor`, `crear_mantenimiento`, `registrar_falla`,
`crear_feria`, `apuntar_idea`, `guardar_diseno`, `crear_publicacion`, `crear_promocion`, `guardar_texto`, `crear_perfil`.

**Cambian:** `avanzar_pedido`, `entregar_pedido`, `regresar_pedido`, `cambiar_pedido`, `completar_paso`, `cambiar_cliente`,
`cambiar_prospecto`, `avanzar_prospecto`, `ya_le_escribi`, `prospecto_respondio`, `convertir_prospecto`, `reponer_material`,
`descontar_material`, `cambiar_material`, `cambiar_proveedor`, `mantenimiento_hecho`, `cambiar_mantenimiento`, `cambiar_falla`,
`cambiar_gasto`, `cambiar_gasto_fijo`, `completar_recordatorio`, `cambiar_recordatorio`, `cambiar_feria`, `cambiar_idea`,
`cambiar_diseno`, `cambiar_publicacion`, `avanzar_publicacion`, `cambiar_promocion`, `cambiar_texto`, `cambiar_perfil`,
`poner_ajuste`, `poner_capa`, `cambiar_tarifa`, `deshacer_aurora`.

**Borran:** `cancelar_pedido`, `borrar_pago`, `borrar` (que, cual: todo lo demás).

Lo que conviene saber:
- El Taller no guarda pedidos cancelados ni notas de pedido: `cancelar_pedido` lo borra con sus pagos y pasos, como en la pantalla.
- `crear_pedido` da de alta al cliente si no existe. Si solo hay uno que coincide («Ana» y existe Ana López) es ella, y la
  respuesta dice el nombre completo; si hay dos, pregunta.
- `cotizar` no guarda nada. El Taller no tiene cotizaciones guardadas: una cotización aceptada es un pedido, y `crear_pedido` recibe
  las mismas medidas para dejar precio, costo, material con merma y horas iguales a los de la pantalla. Las cuentas usan las
  tarifas de Ajustes (los perfiles solo guardan parámetros de máquina).
- «Ana Torres» no es Ana López: si no coincide todo lo dicho, pregunta. Tampoco adivina montos como «1,5» o «100 o 200».
- **Ninguna herramienta manda mensajes a clientes ni publica en redes.** Los WhatsApp los manda Jean; Aurora dice a quién toca y
  anota lo que él ya mandó (`ya_le_escribi`) o le contestaron (`prospecto_respondio`).

## Deshacer
- `deshacer_aurora` (orden opcional) echa para atrás la orden con ese id, o lo último que hizo Aurora, y solo eso. Lo mismo hace
  el botón de la tarjeta de Hoy. Se guardan las últimas 40 órdenes, con el antes y el después de cada renglón.
- Si lo que Aurora puso cambió después (o ya hay algo que depende de ello, como un abono en un pedido que creó), no lo toca y lo dice.
  Si cambió otro dato del mismo renglón, regresa solo el suyo.
- El material que movió una entrega se regresa por diferencia, porque otra entrega pudo gastar del mismo.
- Con `orden` vacío, la segunda vez dice que ya estaba deshecho; no sigue con la anterior. Deshacer la orden que deshizo lo vuelve
  a poner.
- Lo anotado por la 0.8 y la 0.9 se deshace desde Hoy, como antes.

## Seguridad
- Solo `com.aurora` firmada con el certificado de las APK publicadas de Aurora (huella en `app/build.gradle.kts`,
  `auroraPublicada`; se cambia con `-PauroraSha256=…`). Varios firmantes = no.
- Interruptor en Ajustes > Aurora, encendido por omisión.
- Aurora, por su lado, comprueba que el proveedor sea de `mx.taller.app` con la firma del Taller.

## Agregar una herramienta
Va en `CatalogoAurora` con su `Clase`; `TallerAuroraTest` falla hasta que tenga su caso (qué dice, qué queda, y que se deshaga
exacto), y `pruebas/telefono/aurora.py` pide el suyo para probarla contra la base de verdad.
