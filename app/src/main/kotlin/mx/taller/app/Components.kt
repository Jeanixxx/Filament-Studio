package mx.taller.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Pantalla con título y lista desplazable. */
@Composable
fun Pantalla(titulo: String, contenido: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(titulo, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        contenido()
    }
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = contenido) }
}

@Composable
fun Dato(titulo: String, valor: String, modifier: Modifier = Modifier) {
    Tarjeta(modifier) {
        Text(titulo, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Text(valor, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Campo(label: String, valor: String, alCambiar: (String) -> Unit, modifier: Modifier = Modifier, decimal: Boolean = true) {
    OutlinedTextField(
        value = valor, onValueChange = alCambiar, label = { Text(label) }, singleLine = true,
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
