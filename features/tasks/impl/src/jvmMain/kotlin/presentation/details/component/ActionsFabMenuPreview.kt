package presentation.details.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import presentation.details.screen.PreviewWrapper

@Preview
@Composable
private fun ActionsFabMenuCollapsedPreview() {
    PreviewWrapper {
        ActionsFabMenuBox(expanded = false)
    }
}

@Preview
@Composable
private fun ActionsFabMenuExpandedPreview() {
    PreviewWrapper {
        ActionsFabMenuBox(expanded = true)
    }
}

@Composable
private fun ActionsFabMenuBox(expanded: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.BottomEnd,
    ) {
        ActionsFabMenu(
            expanded = expanded,
            onExpandedChange = {},
            onAction = {},
        )
    }
}
