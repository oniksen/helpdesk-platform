package presentation.screen.shared.errors

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
internal fun ListLoadErrorText(value: String) {
    Text(
        text = value,
        color = MaterialTheme.colorScheme.error,
    )
}
