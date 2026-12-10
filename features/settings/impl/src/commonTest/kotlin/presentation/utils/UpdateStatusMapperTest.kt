package presentation.utils

import domain.AppUpdatePhase
import helpdesk_platform.features.settings.impl.generated.resources.Res
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_checking
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_cleaning
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_downloading
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_installing
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_restarting
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_unpacking
import helpdesk_platform.features.settings.impl.generated.resources.settings_update_verifying
import kotlin.test.Test
import kotlin.test.assertEquals

class UpdateStatusMapperTest {

    @Test
    fun `maps every phase to its own text resource`() {
        EXPECTED_RESOURCES.forEach { (phase, resource) ->
            assertEquals(resource, phase.titleResource(), "Неверный текст для этапа $phase")
        }
    }

    private companion object {
        val EXPECTED_RESOURCES = listOf(
            AppUpdatePhase.CHECKING to Res.string.settings_update_checking,
            AppUpdatePhase.DOWNLOADING to Res.string.settings_update_downloading,
            AppUpdatePhase.VERIFYING to Res.string.settings_update_verifying,
            AppUpdatePhase.UNPACKING to Res.string.settings_update_unpacking,
            AppUpdatePhase.INSTALLING to Res.string.settings_update_installing,
            AppUpdatePhase.CLEANING to Res.string.settings_update_cleaning,
            AppUpdatePhase.RESTARTING to Res.string.settings_update_restarting,
        )
    }
}
