# Asistente de seguimiento de clientes por WhatsApp

**Idea en una frase:** una app (o, para empezar, una hoja de cálculo) que te recuerda cuándo escribirle a cada cliente interesado, te da el mensaje listo para copiar y un botón que abre el chat con el texto ya escrito. **Tú siempre envías el mensaje.**

*Analogía:* es como una libreta de frases junto a la caja de la tienda. No atiende al cliente, solo te pone la frase correcta a la mano en el momento correcto.

---

## 1. Flujo simple

1. Anotas al cliente: nombre, número de WhatsApp y en qué se interesó.
2. La app calcula cuándo toca escribirle (1, 3 y 7 días después).
3. Te avisa con una notificación.
4. Te muestra 2 o 3 mensajes sugeridos.
5. Tocas **Copiar** o **Abrir chat** (`https://wa.me/52XXXXXXXXXX?text=mensaje`) y WhatsApp abre con el texto escrito.
6. Das enviar y marcas **Hecho**: se programa el siguiente toque.

## 2. El tablón (columnas)

Como el pizarrón de comandas de un restaurante:

| Etapa | Qué significa |
|---|---|
| Nuevo | Escribió o lo conociste |
| Interesado | Sabes qué producto quiere |
| Cotización enviada | Ya tiene precio |
| Seguimiento | Lo está pensando |
| Ganado | Compró (activa post-venta) |
| Perdido | No compró (anota el motivo) |

**Campos por cliente:** nombre, WhatsApp (formato `52` + 10 dígitos), producto de interés, detalle, presupuesto, etapa, calor (🔥 🌤 🧊), último contacto, próximo seguimiento, nº de toques sin respuesta, notas, permiso de seguimiento (sí/no + fecha).

**Vistas:** Hoy toca · Atrasados · Esta semana · Enfriándose · Tablero completo.

## 3. Cadencia de recordatorios

| Etapa | Toque 1 | Toque 2 | Toque 3 | Cierre |
|---|---|---|---|---|
| Interesado | +1 día | +3 días | +7 días | pasa a 🧊 |
| Cotización enviada | +1 día | +3 días | +7 días | +14 días (cierre amable) |
| "Lo pienso" | fecha que dio o +3 días | +7 | +14 | pausa |
| Ganado (post-venta) | +7 días | +30 días | +90 días | |

Reglas: máximo 4 toques sin respuesta; si responde, el contador vuelve a 0; no escribir antes de las 9:00 ni después de las 20:00; cada toque debe aportar algo nuevo.

## 4. Mensajes para copiar

Variables: `{nombre}`, `{producto}`, `{novedad}`.

**Interesado, día 1**
> Hola {nombre} 👋 Ayer me preguntaste por {producto}. Te dejo un par de fotos más para que lo veas con calma. ¿Lo buscas para algo en especial?

**Cotización enviada, día 1**
> Hola {nombre}, ¿qué tal? Te paso de nuevo la cotización de {producto} por si se te perdió entre los chats. Si quieres, te explico rápido lo de las formas de pago 🙂

**Día 3, con algo nuevo**
> {nombre}, te cuento que {novedad} (me llegó en otro color / tengo entrega esta semana / hay meses sin intereses). Por si te ayuda a decidir 😉

**Día 7, pregunta fácil**
> Hola {nombre}, ¿sigues interesad@ en {producto} o lo dejamos para más adelante? Con un "sí" o "luego" me basta 🙌

**Cierre amable, día 14**
> {nombre}, ya no te escribo más sobre {producto} para no saturarte 🙂 Si lo necesitas después, aquí sigo con gusto. ¡Excelente semana!

**Dijo "lo pienso"**
> ¡Claro, {nombre}! Tómate tu tiempo. ¿Te parece si te escribo el {día} para ver cómo vas?

**Post-venta, +7 días**
> Hola {nombre}, ¿cómo te ha ido con tu {producto}? Cualquier detalle, aquí estoy 🙌

**Post-venta, +30 días**
> {nombre}, me dio gusto atenderte. Si conoces a alguien que busque algo parecido, te agradecería mucho la recomendación 🙏

## 5. Buenas prácticas

- Aporta algo nuevo en cada mensaje; "¿ya lo pensaste?" no aporta.
- Una sola pregunta por mensaje, fácil de contestar.
- Precio por escrito, no en audio.
- Horario razonable.
- Si pide que no le escribas, márcalo "No contactar" y listo.
- Responde rápido cuando el cliente escriba.

## 6. Qué automatizar y qué no

| La app sí hace | Tú siempre haces |
|---|---|
| Calcular la próxima fecha | Tocar enviar en WhatsApp |
| Avisarte (notificación) | Decidir si es buen momento |
| Redactar borradores (plantillas o IA) | Ajustar el tono final |
| Abrir el chat con texto prellenado | Responder la conversación |
| Registrar el toque y reprogramar | Pedir permiso para dar seguimiento |

**Por qué no enviar automático:** WhatsApp dice que las apps no oficiales violan sus Términos y pueden bloquear tu cuenta temporal o permanentemente. La API oficial de Meta pide plantillas aprobadas, permiso previo del cliente y cobra por mensaje (en México, marketing ≈ USD 0.04 por mensaje desde octubre 2026, según fuentes secundarias; verifica antes de decidir). No vale la pena para un vendedor individual.

## 7. Hoja de ruta

**Fase 0, hoy, sin programar (1 día)**
1. Usa WhatsApp Business: listas/etiquetas (Nuevo, Interesado, Cotizado, Seguimiento, Ganado, Perdido) y respuestas rápidas (`/seg1`, `/cot1`, `/cierre`).
2. Crea una hoja de Google Sheets con las columnas de la sección 2.
3. Agrega una columna con el enlace de clic: `="https://wa.me/52"&B2&"?text="&ENCODEURL(F2)`
4. Pon recordatorios en Google Calendar o Tasks.
5. Úsalo 1 o 2 semanas y anota qué te estorba.

**Fase 1, MVP (app Android, ~40 a 80 h)**
Alta rápida, tablón, vistas Hoy/Atrasados, cadencia automática, notificaciones con snooze (1 h, tarde, mañana, próxima semana), plantillas con variables, botones Copiar y Abrir chat, marcar Hecho.

**Fase 2 (~30 a 50 h)**
IA (Claude Haiku) que propone 3 variantes personalizadas (costo aprox. menos de USD 1 al mes), compartir desde WhatsApp hacia la app, etiqueta de calor y alerta "se enfría", resumen matutino, widget.

**Fase 3**
Métricas de conversión, motivos de pérdida, voz para anotar, importar contactos, respaldo en Drive. Evaluar la API oficial solo si contratas equipo o pasas de ~100 seguimientos diarios.

## 8. Stack sugerido (para decidir luego)

- **Flutter o Kotlin** (Android). La PWA sirve para prototipar el tablón, pero no programa bien los recordatorios locales.
- **Datos locales** en el teléfono (SQLite) con respaldo nocturno a Drive. *Analogía:* la libreta va en tu bolsillo y cada noche haces copia a la caja fuerte.
- **IA:** una función pequeña en la nube que guarda la llave de la API (nunca dentro del APK). Manda solo nombre de pila, producto e interés, nunca el teléfono.
- Android 13+ pide permiso de notificaciones; usa recordatorios aproximados (no alarmas exactas) y reprograma tras reiniciar el teléfono.

## 9. Lo que ya existe (para inspirarte)

| Herramienta | Qué tomar de ella | Por qué no basta |
|---|---|---|
| WhatsApp Business app | Listas, respuestas rápidas | No tiene fechas de seguimiento ni vista de atrasados |
| Kommo, Leadsales, WATI, respond.io | Embudo en el chat | USD 25 a 100+ al mes, pensados para equipos |
| HubSpot (gratis) | Cola de tareas "hoy / vencidas" | Sin WhatsApp nativo en el plan gratis |
| Pipedrive | Alerta de trato que "se pudre" | Sin WhatsApp barato |
| Trello / Notion | Kanban gratis | No generan mensajes ni enlaces wa.me |

El hueco: un pizarrón + timbre + libreta de frases para una sola persona, barato y centrado en el botón de abrir el chat.

## 10. Legal y privacidad en México (breve)

- La LFPDPPP vigente es la de marzo de 2025; la autoridad ahora es la Secretaría Anticorrupción y Buen Gobierno (ya no el INAI).
- Ten un aviso de privacidad (puede ser simplificado) que diga que usas sus datos para dar seguimiento a su interés de compra.
- Pide permiso natural: "¿Te parece si te escribo en unos días para ver cómo vas?" y regístralo con fecha.
- Borra o archiva a quien lo pida; no compartas tu lista con terceros.
- No es asesoría legal; conviene una revisión rápida con un abogado.

## 11. Decisiones pendientes

1. ¿Solo Android y solo tú, o sumarás ayudante o iPhone?
2. ¿Cuántos prospectos nuevos por semana?
3. ¿Ciclo de venta corto (días) o largo (semanas)?
4. ¿Cuáles son tus 5 productos estrella para las plantillas?
5. ¿Plantillas primero o IA desde el inicio? (recomendado: plantillas primero)
6. ¿Número de WhatsApp Business dedicado?
7. ¿Ya tienes aviso de privacidad?

## Fuentes principales

- WhatsApp Help Center (formato wa.me, apps no oficiales, etiquetas/listas, respuestas rápidas): https://faq.whatsapp.com/5913398998672934 · https://faq.whatsapp.com/1217634902127718 · https://faq.whatsapp.com/3398508707096369
- Meta, precios de WhatsApp Business Platform: https://developers.facebook.com/documentation/business-messaging/whatsapp/pricing/
- Comparativos de CRMs (Kommo, Leadsales, WATI, respond.io), guías de seguimiento y LFPDPPP: ver informe de investigación original.

*Nota: los precios y funciones de WhatsApp y de los CRMs cambian seguido; verifica antes de decidir.*
