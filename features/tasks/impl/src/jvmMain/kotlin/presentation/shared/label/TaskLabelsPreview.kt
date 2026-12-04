package presentation.shared.label

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Composable
private fun PreviewLabels() {
    Row {
        ServiceLabel(value = "Ремонт")
        CategoryLabel(value = "Категория", colorHex = "#FFA500")
        StatusLabel(value = "Новая")
    }
}

@Preview
@Composable
private fun TaskLabelsPreviewLight() {
    MaterialTheme(colorScheme = lightColorScheme()) {
        Surface { PreviewLabels() }
    }
}

@Preview
@Composable
private fun TaskLabelsPreviewDark() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface { PreviewLabels() }
    }
}
