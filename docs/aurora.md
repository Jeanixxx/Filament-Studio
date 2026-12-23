# Conexión con Aurora (desde 0.8)

Aurora, el asistente de voz de Jean (repo Jeanixxx/Aurora, paquete `com.aurora`), usa el Taller como una de sus
«apps conectadas». Del lado de Aurora el contrato está en `docs/apps-conectadas.md` de su repo; aquí está lo que hace el Taller.

```
Aurora (teléfono) --ContentResolver.call("mx.taller.app.aurora", método, id, {"json": …})--> AuroraProvider
                  <------------------- Bundle "result" (texto JSON) ---------------------
```

## Piezas
| Archivo | Qué hace |
|---|---|
| `core/.../taller/Aurora.kt` | Lógica pura con pruebas (`AuroraTest`): catálogo, montos y días dichos en voz alta, elegir pedido por número o cliente, recibos, anotaciones, firma. |
| `app/.../AuroraProvider.kt` | La puerta: revisa que quien llama sea `com.aurora` con su firma y que la conexión esté encendida; responde `tools` y `run`. |
| `app/.../AuroraTaller.kt` | Lo que hace cada herramienta sobre la base, igual que la pantalla (comparte `cambiarEstadoDe`). |
| `app/.../AuroraConexion.kt` | Interruptor, recibos y lo que Aurora anotó (SharedPreferences: no toca la base ni los respaldos). |
| `assets/interfaz/` (`ventanas.js`, `taller.js`) | Tarjeta «Anotado por Aurora hoy» con «Deshacer» y el interruptor en Ajustes > Aurora. |

## Métodos
| method | arg | json | result |
|---|---|---|---|
| `tools` | `""` | `{}` | `{"ok": true, "tools": [{"name", "description", "effect": "read"/"write", "params", "confirm"?}]}` |
| `run` | id de la orden de Aurora | `{"tool": "…", "args": {…}}` | `{"ok": true, "message": "…"}` o `{"ok": false, "error": "…"}` |

- `confirm`: la pregunta que Aurora hace antes de una herramienta que escribe, con `{dato}` donde va lo dicho.
- Mismo id, misma respuesta: una orden que escribe y llega dos veces no se repite (se guardan los últimos 50 recibos).
- `message` y `error` son frases cortas en español para decirse en voz alta.

## Herramientas
Solo leen: `resumen_de_hoy`, `pedidos_pendientes` (cliente), `cobros_pendientes`, `materiales_por_acabarse`,
`seguimientos_de_hoy`, `ventas_del_mes`.
Escriben (Aurora pregunta antes): `registrar_pago` (pedido, monto), `avanzar_pedido` (pedido), `entregar_pedido` (pedido),
`nuevo_recordatorio` (titulo, cuando), `registrar_gasto` (concepto, monto, categoria), `apuntar_idea` (titulo, nota).
Nada borra datos: deshacer solo quita lo que Aurora misma anotó, desde la tarjeta de Hoy.
Los mensajes de WhatsApp a clientes siempre los manda Jean; Aurora solo dice a quién toca escribir.

## Seguridad
- Solo `com.aurora` firmada con el certificado de las APK publicadas de Aurora (huella en `app/build.gradle.kts`,
  `auroraPublicada`; se cambia con `-PauroraSha256=…`). Varios firmantes = no.
- Interruptor en Ajustes > Aurora, encendido por omisión.
- Aurora, por su lado, comprueba que el proveedor sea de `mx.taller.app` con la firma del Taller.
