package presentation.screen.shared.version

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import domain.AppUpdatePhase
import domain.AppUpdateStatus
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class UpdateCardTest {

    @Test
    fun `shows expandable error details in the update card`() = runComposeUiTest {
        setContent {
            UpdateCard(
                status = AppUpdateStatus.Failed(
                    phase = AppUpdatePhase.DOWNLOADING,
                    details = DETAILS,
                ),
            )
        }

        onNodeWithTag(UPDATE_ERROR_TOGGLE_TEST_TAG).performClick()
        onNodeWithTag(UPDATE_ERROR_DETAILS_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `copies error details to the clipboard`() = runComposeUiTest {
        setContent {
            UpdateCard(
                status = AppUpdateStatus.Failed(
                    phase = AppUpdatePhase.CHECKING,
                    details = DETAILS,
                ),
            )
        }

        onNodeWithTag(UPDATE_ERROR_TOGGLE_TEST_TAG).performClick()
        onNodeWithTag(UPDATE_ERROR_COPY_TEST_TAG).performClick()
        onNodeWithTag(UPDATE_ERROR_COPY_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `shows indeterminate progress for an update in progress`() = runComposeUiTest {
        setContent {
            UpdateCard(
                status = AppUpdateStatus.InProgress(
                    phase = AppUpdatePhase.DOWNLOADING,
                    version = "1.5.0-Alpha.1",
                ),
            )
        }

        onNodeWithTag(UPDATE_PROGRESS_TEST_TAG).assertIsDisplayed()
    }

    private companion object {
        const val DETAILS = "Не удалось загрузить файл обновления"
    }
}
