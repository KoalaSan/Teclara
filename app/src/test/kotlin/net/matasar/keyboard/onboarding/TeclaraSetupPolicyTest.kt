package net.matasar.keyboard.onboarding
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class TeclaraSetupPolicyTest {
    @Test fun trueFreshInstallGetsGuide() = assertTrue(TeclaraSetupPolicy.shouldShow(false, false, false))
    @Test fun completedAndLegacyInstallNeverRepeat() {
        assertFalse(TeclaraSetupPolicy.shouldShow(true, false, false))
        assertFalse(TeclaraSetupPolicy.shouldShow(false, true, false))
        assertFalse(TeclaraSetupPolicy.shouldShow(true, true, false))
    }
    @Test fun settingsCanReopenGuideExplicitly() = assertTrue(TeclaraSetupPolicy.shouldShow(true, true, true))
}
