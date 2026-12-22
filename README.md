# Taller

App Android (sin internet) para seguir cada trabajo de resina, filamento, láser y plotter de corte:
cotización → pedido → cobro → balance. Plan completo en el PDF "Plan de la app del taller".

**Versión actual (Fase 1):** Hoy, Pedidos, Cotizar (4 calculadoras), Dinero (gastos/balance) y Taller (tarifas + actualizaciones).

## Instalar y actualizar

1. En GitHub ve a **Releases** y descarga el `.apk` más reciente (o en **Actions → Build APK → Artifacts**).
2. Ábrelo en el teléfono (permite "instalar apps desconocidas" la primera vez).
3. **Cada push** a `main` (o a una rama `claude/**`) compila y publica un APK nuevo automáticamente.
4. Para actualizar: en la app, **Taller → Buscar actualización → Descargar e instalar**.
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
- `app/`: Kotlin + Jetpack Compose + Room.

App del taller de Jean (Android, `mx.taller.app`): pedidos, cotizaciones, cobros, inventario, seguimiento y redes.

- Se compila en GitHub Actions (`.github/workflows/build-apk.yml`); solo `main` publica una release, que la app ofrece en Ajustes > Actualizaciones.
- Desde 0.8 se conecta con Aurora, el asistente de voz de Jean: ver `docs/aurora.md`.
- Los datos viven en el teléfono (`taller.db`); las migraciones solo agregan. No cambies la llave de `keystore/`.
