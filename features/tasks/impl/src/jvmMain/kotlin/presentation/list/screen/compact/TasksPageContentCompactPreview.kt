package presentation.list.screen.compact

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import utils.PreviewBuilder
import utils.previewPageData

@Composable
private fun PreviewState() {
    previewPageData {
        updateState { copy(
            listCriticalError = PreviewBuilder.DEFAULT_LIST_PREVIEW_ERROR
        ) }
    }.let { (state, effect) ->
        TasksPageContentCompact(state = state, effect = effect)
    }
}

@Preview
@Composable
private fun TasksPageCompatPreviewLight() {
    PreviewWrapper {
        PreviewState()
    }
}

@Preview
@Composable
private fun TasksPageCompatPreviewDark() {
    PreviewWrapper(true) {
        PreviewState()
    }
}
