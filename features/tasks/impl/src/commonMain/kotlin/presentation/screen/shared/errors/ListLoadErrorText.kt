package presentation.screen.shared.errors

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/** Тег предупреждающего текста для Compose UI-тестов. */
internal const val LIST_LOAD_ERROR_TEST_TAG = "tasks_list_error"

@Composable
internal fun ListLoadErrorText(value: String) {
    Text(
        modifier = Modifier.testTag(LIST_LOAD_ERROR_TEST_TAG),
        text = value,
        color = MaterialTheme.colorScheme.error,
    )
}
