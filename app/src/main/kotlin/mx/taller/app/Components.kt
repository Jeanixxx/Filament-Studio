package mx.taller.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

// ---------- Identidad visual ----------

/** Cuando una pantalla es una sección dentro de otra (p. ej. Inventario dentro de Taller), el encabezado muestra «‹ Taller». */
val LocalAtras = compositionLocalOf<(() -> Unit)?> { null }

val GradEncabezado = Brush.verticalGradient(listOf(Color(0xFF14355A), Color(0xFF1E4A7A), Color(0xFF1B5E96)))
val GradAccion = Brush.linearGradient(listOf(Color(0xFF6FA8E8), Color(0xFF1E4A7A)))
val GradDestacado = Brush.linearGradient(listOf(Color(0xFF1B5E96), Color(0xFF14355A)))

/** Se encoge un poco al tocarlo: confirma que el toque se registró. */
@Composable
fun Modifier.pulsable(fuente: MutableInteractionSource, escala: Float = 0.95f): Modifier {
    val presionado by fuente.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (presionado) escala else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "pulso",
    )
    return graphicsLayer { scaleX = s; scaleY = s }
}

// ---------- Estructura de pantalla ----------

/** Encabezado con degradado y, encima, una hoja clara de esquinas redondeadas con la lista. */
@Composable
fun Pantalla(titulo: String, subtitulo: String? = null, contenido: LazyListScope.() -> Unit) {
    val atras = LocalAtras.current
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxWidth()
                .background(GradEncabezado)
                .clipToBounds()
                .drawBehind {
                    drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 1.1f, center = Offset(size.width * 0.95f, 0f))
                    drawCircle(Color.White.copy(alpha = 0.05f), radius = size.height * 0.65f, center = Offset(size.width * 0.95f, 0f))
                }
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 46.dp),
        ) {
            Column {
                if (atras != null) {
                    Row(
                        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).clickable(onClick = atras).padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("‹", color = Color.White, fontSize = 28.sp, modifier = Modifier.padding(end = 6.dp))
                        Text("Taller", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
                    }
                }
                Text(titulo, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                if (subtitulo != null) Text(subtitulo, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).offset(y = (-30).dp)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = contenido,
        )
    }
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 5.dp,
        border = if (isSystemInDarkTheme()) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)) else null,
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = contenido) }
}

/** Cifra grande. Si el valor es dinero ("$1,234.00") cuenta animado hasta llegar a él. */
@Composable
fun Dato(titulo: String, valor: String, modifier: Modifier = Modifier, destacado: Boolean = false) {
    val numero = valor.removePrefix("$").replace(",", "").toDoubleOrNull()
    val animado by animateFloatAsState(numero?.toFloat() ?: 0f, tween(650), label = "cifra")
    val texto = if (numero == null || kotlin.math.abs(animado - numero.toFloat()) < 0.005f) valor
    else "$" + String.format(Locale.US, "%,.2f", animado)
    val sobre = if (destacado) Color.White else MaterialTheme.colorScheme.onSurface
    val suave = if (destacado) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = if (destacado) Color.Transparent else MaterialTheme.colorScheme.surface,
        shadowElevation = 5.dp,
        border = if (!destacado && isSystemInDarkTheme()) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)) else null,
    ) {
        Column(
            Modifier.then(if (destacado) Modifier.background(GradDestacado) else Modifier).padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(titulo, color = suave, fontSize = 13.sp)
            Text(
                texto, color = sobre, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFeatureSettings = "tnum"), maxLines = 1,
            )
        }
    }
}

@Composable
fun Campo(label: String, valor: String, alCambiar: (String) -> Unit, modifier: Modifier = Modifier, decimal: Boolean = true) {
    OutlinedTextField(
        value = valor, onValueChange = alCambiar, label = { Text(label) }, singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text),
        modifier = modifier,
    )
}

/** Etiqueta de texto (nunca solo color) para proceso o estado. */
@Composable
fun Etiqueta(texto: String, color: Color = MaterialTheme.colorScheme.primary) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.14f)) {
        Text(texto, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
    }
}

fun colorDe(proceso: String): Color = when (proceso) {
    "Láser" -> Color(0xFF9C2764)
    "Resina" -> Color(0xFF1B5E96)
    "Filamento" -> Color(0xFF9A6200)
    else -> Color(0xFF2E7D4F)
}

// ---------- Botones y chips con movimiento ----------
// Mismos nombres que Material: al estar en este paquete, toda la app los usa sin cambiar cada pantalla.

private val Pildora = RoundedCornerShape(50)

@Composable
fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    androidx.compose.material3.Button(
        onClick = onClick, enabled = enabled, shape = Pildora, interactionSource = fuente,
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 48.dp).pulsable(fuente), content = content,
    )
}

@Composable
fun FilledTonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    androidx.compose.material3.Button(
        onClick = onClick, enabled = enabled, shape = Pildora, interactionSource = fuente,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        elevation = null,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 44.dp).pulsable(fuente), content = content,
    )
}

@Composable
fun OutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    androidx.compose.material3.OutlinedButton(
        onClick = onClick, enabled = enabled, shape = Pildora, interactionSource = fuente,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.7f else 0.25f)),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 44.dp).pulsable(fuente), content = content,
    )
}

@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val fuente = remember { MutableInteractionSource() }
    androidx.compose.material3.TextButton(
        onClick = onClick, enabled = enabled, shape = Pildora, interactionSource = fuente,
        modifier = modifier.heightIn(min = 40.dp).pulsable(fuente), content = content,
    )
}

/** Píldora seleccionable: el color de fondo, el texto y el borde cambian con animación. */
@Composable
private fun PildoraElegible(
    seleccionada: Boolean, onClick: () -> Unit, modifier: Modifier, etiqueta: @Composable () -> Unit,
) {
    val fuente = remember { MutableInteractionSource() }
    val cs = MaterialTheme.colorScheme
    val fondo by animateColorAsState(if (seleccionada) cs.primary else cs.surface, tween(220), label = "fondo")
    val texto by animateColorAsState(if (seleccionada) cs.onPrimary else cs.onSurface, tween(220), label = "texto")
    val borde by animateColorAsState(if (seleccionada) cs.primary else cs.outline, tween(220), label = "borde")
    Box(
        modifier = modifier.heightIn(min = 40.dp).pulsable(fuente)
            .clip(Pildora).background(fondo)
            .border(1.dp, borde, Pildora)
            .clickable(interactionSource = fuente, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides texto) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { etiqueta() }
        }
    }
}

@Composable
fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier) =
    PildoraElegible(selected, onClick, modifier, label)

@Composable
fun AssistChip(onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier) =
    PildoraElegible(false, onClick, modifier, label)

/** Barra que se llena con animación en vez de aparecer de golpe. */
@Composable
fun LinearProgressIndicator(progress: () -> Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress().coerceIn(0f, 1f), tween(650), label = "progreso")
    androidx.compose.material3.LinearProgressIndicator(
        progress = { p },
        modifier = modifier.height(8.dp).clip(Pildora),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    )
}

/** Círculo con ícono dentro, para mosaicos y encabezados. */
@Composable
fun BurbujaIcono(color: Color, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Box(modifier.size(42.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { contenido() }
}
