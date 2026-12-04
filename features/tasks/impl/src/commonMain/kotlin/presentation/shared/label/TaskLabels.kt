package presentation.shared.label

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun CategoryLabel(value: String, colorHex: String, modifier: Modifier = Modifier) {
    val color = colorHex.toComposeColor()
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors().copy(
            containerColor = color.lightened(),
            contentColor = color,
        ),
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            text = value,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
fun StatusLabel(value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors().copy(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            text = value,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
fun ServiceLabel(value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors().copy(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            text = value,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

fun categoryContainerColor(colorHex: String): Color = colorHex.toComposeColor().lightened()

private fun String.toComposeColor(): Color {
    val hex = trim().removePrefix("#")
    val value = hex.toLong(16)
    return Color(0xFF000000L or value)
}

private fun Color.lightened(factor: Float = 0.6f): Color =
    Color(
        red = red + (1f - red) * factor,
        green = green + (1f - green) * factor,
        blue = blue + (1f - blue) * factor,
        alpha = alpha,
    )
