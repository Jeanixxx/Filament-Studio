# Filament Studio

Parte de **Jean Environment**. App Android, sin internet, para llevar un taller de resina, filamento, láser y plotter de corte:
cotización → pedido → cobro → balance.

**Versión actual: 0.9.** Hoy (la pieza del día, capa por capa), Pedidos (lista, tablero, agenda y clientes), Cotizar (cuatro técnicas,
con regla para medir), Dinero y Taller (seguimiento, inventario, mantenimiento, parámetros y ajustes).

## Instalar y actualizar

1. En GitHub ve a **Releases** y descarga el `.apk` más reciente (o en **Actions → Build APK → Artifacts**).
2. Ábrelo en el teléfono (permite "instalar apps desconocidas" la primera vez).
3. **Cada push** a `main` compila y publica un APK nuevo automáticamente (las ramas `claude/**` y `actualizacion-**` solo compilan).
4. Para actualizar: en la app, **Taller → Ajustes → Buscar actualización → Descargar e instalar**.
   Android lo instala *encima* y tus datos se conservan.

### Por qué se puede actualizar
- `versionCode` = número de ejecución de Actions (siempre sube).
- Todos los APK se firman con la misma llave (`keystore/taller.jks`). Si la cambias, Android rechazará la actualización
  y tendrías que desinstalar (perdiendo datos). Guárdala.
- La búsqueda en la app usa la API pública de GitHub: funciona si el repositorio es público; si es privado, descarga desde Releases.

> La llave está en el repo por simplicidad (un solo teléfono). Para algo más serio, muévela a *Secrets*
> (`KEYSTORE_PASSWORD`, `KEY_PASSWORD`) — el build ya los lee si existen.

## Desarrollo
- `core/`: fórmulas de precio en Kotlin puro, con pruebas (`./gradlew :core:test`).
- `app/src/main/assets/interfaz/`: la interfaz (HTML, CSS y JavaScript, sin librerías). Viene dentro de la app y no abre nada de internet.
- `app/src/main/kotlin/`: la base de datos (Room), los avisos, los respaldos, el PDF y Aurora. `MainActivity` pone la interfaz en un WebView
  y `Puente.kt` la conecta con la base: `N.estado()` entrega los datos y `N.aplicar()` guarda solo los renglones que cambiaron.
- `docs/aurora.md`: conexión con Aurora, el asistente de voz (desde 0.8). Aurora consulta pedidos, cobros y pendientes y,
  cuando dices que sí, anota pagos, entregas, recordatorios, gastos e ideas. Lo anotado sale en Hoy con «Deshacer».
- Las migraciones de la base solo agregan; no se borran datos.

### Pruebas
- `pruebas/interfaz/acciones.py` y `gestos.py`: la interfaz en Chrome con datos inventados. Cada acción se revisa contra la base y «Deshacer» debe dejarla igual.
- `pruebas/telefono/`: en cada rama `actualizacion-**`, GitHub instala la versión publicada, le pone encima la nueva en un teléfono virtual,
  revisa que no se pierda ningún dato y la recorre tocando botones. Las capturas quedan en la rama `capturas/<rama>`.
- Los anchos de las ventanas van escritos en `app.css`: con un WebView viejo (113), sin ellos se enciman.
