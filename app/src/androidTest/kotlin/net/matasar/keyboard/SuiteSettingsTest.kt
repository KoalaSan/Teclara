package net.matasar.keyboard

import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import es.koalasan.suite.update.SuiteUpdates
import net.matasar.keyboard.onboarding.EnableActivity
import net.matasar.keyboard.settings.SettingsActivity
import net.matasar.keyboard.ui.theme.KeyboardTheme
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import java.io.File

@RunWith(AndroidJUnit4::class)
class SuiteSettingsTest {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Test fun optionalSetupAndMaintainer() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val es = ctx.createConfigurationContext(Configuration(ctx.resources.configuration).apply { setLocale(Locale("es")) })
        assertTrue(es.getString(R.string.suite_onboarding_skip).contains("sin activar"))
        assertTrue(es.getString(R.string.suite_maintainer_name).contains("@KoalaSan"))
        ctx.startActivity(EnableActivity.guideIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val choices = listOf("Explore settings without activating", "Open settings")
        var button = choices.firstNotNullOfOrNull { device.wait(Until.findObject(By.text(it)), 2_000) }
        repeat(5) {
            if (button == null) {
                device.swipe(device.displayWidth/2, device.displayHeight*3/4, device.displayWidth/2, device.displayHeight/4, 20)
                device.waitForIdle()
                button = choices.firstNotNullOfOrNull { device.findObject(By.text(it)) }
            }
        }
        assertNotNull(hierarchy(), button); button!!.click()
        assertTrue(device.wait(Until.hasObject(By.text("Settings")), 8_000))
        capture("settings")
        assertTrue(ctx.getSharedPreferences("teclara_setup", android.content.Context.MODE_PRIVATE).getBoolean("done", false))
        ctx.startActivity(Intent(ctx, EnableActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        assertTrue(device.wait(Until.hasObject(By.text("Settings")), 8_000))
        assertFalse(device.hasObject(By.text("Explore settings without activating")))
        assertTrue(scrollTo("Check for updates"))
        assertTrue(scrollTo("Report a problem"))
        assertTrue(scrollTo("Nicolás Rivas (@KoalaSan)"))
        capture("about")
        assertTrue(scrollTo("Teclara is based on hcboard"))
        assertTrue(scrollTo("Open-source licences"))
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test fun updatePanelShowsActualPresentationAndActions() {
        val update = SuiteUpdates.Update(6L, "1.0.5", URL("https://github.com/KoalaSan/Teclara/releases/download/v1.0.5/Teclara.apk"),
            "0".repeat(64), 100L, "1.0.4", "Synthetic release notes")
        val taps = AtomicInteger()
        ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
            SystemClock.sleep(900)
            fun show(stage: SuiteUpdates.Stage, bytes: Long = 0L) {
                scenario.onActivity { activity ->
                    activity.setContent {
                        KeyboardTheme {
                            Surface(Modifier.fillMaxSize()) {}
                            ModalBottomSheet(onDismissRequest = {}, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                                SuiteUpdates.UpdateContents(update, stage, bytes, { taps.incrementAndGet() }, { taps.incrementAndGet() }, { taps.incrementAndGet() })
                            }
                        }
                    }
                }
                device.waitForIdle()
            }
            fun pressAction(label: String, expected: Int) {
                assertTrue(scrollTo(label))
                device.waitForIdle()
                SystemClock.sleep(600) // wait for the sheet to present a touchable frame
                val action = device.findObject(By.text(label))
                assertTrue("Action $label was not enabled", action != null && action.isEnabled)
                action.click()
                val deadline = SystemClock.uptimeMillis() + 3000
                while (taps.get() != expected && SystemClock.uptimeMillis() < deadline) {
                    device.waitForIdle()
                    SystemClock.sleep(50)
                }
                assertEquals("Real UI action $label must fire once", expected, taps.get())
            }
            show(SuiteUpdates.Stage.OFFER)
            assertTrue(hierarchy(), device.wait(Until.hasObject(By.textContains("1.0.4 → 1.0.5")), 8_000))
            assertTrue(scrollTo("Synthetic release notes"))
            capture("fixture-offer")
            assertTrue(scrollTo("Update now"))
            pressAction("Update now", 1)
            show(SuiteUpdates.Stage.DOWNLOADING, 50L)
            assertTrue(device.wait(Until.hasObject(By.textContains("50% · 50 / 100 bytes")), 5_000))
            capture("fixture-progress")
            show(SuiteUpdates.Stage.VERIFYING, 100L)
            assertTrue(scrollTo("Checking integrity"))
            capture("fixture-verifying")
            show(SuiteUpdates.Stage.FAILED)
            assertTrue(scrollTo("Retry"))
            capture("fixture-error")
            pressAction("Retry", 2)
            show(SuiteUpdates.Stage.READY, 100L)
            assertTrue(scrollTo("Android will ask you to confirm installation"))
            assertTrue(scrollTo("Install"))
            capture("fixture-ready")
            pressAction("Install", 3)
            scenario.onActivity { activity ->
                activity.setContent { KeyboardTheme {
                    Surface(Modifier.fillMaxSize()) {}
                    ModalBottomSheet(onDismissRequest = {}, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                        SuiteUpdates.CheckContents("1.0.4", SuiteUpdates.CheckStage.CHECKING, {}, {})
                    }
                } }
            }
            assertTrue(scrollTo("Checking for updates"))
            capture("fixture-checking")
            scenario.onActivity { activity ->
                activity.setContent { KeyboardTheme {
                    Surface(Modifier.fillMaxSize()) {}
                    ModalBottomSheet(onDismissRequest = {}, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                        SuiteUpdates.CheckContents("1.0.4", SuiteUpdates.CheckStage.CURRENT, {}, {})
                    }
                } }
            }
            assertTrue(scrollTo("No updates"))
            capture("fixture-current")
            scenario.onActivity { activity ->
                activity.setContent { KeyboardTheme {
                    Surface(Modifier.fillMaxSize()) {}
                    ModalBottomSheet(onDismissRequest = {}, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                        SuiteUpdates.CheckContents("1.0.4", SuiteUpdates.CheckStage.FAILED, {}, { taps.incrementAndGet() })
                    }
                } }
            }
            assertTrue(scrollTo("Retry"))
            capture("fixture-check-failed")
            pressAction("Retry", 4)
        }
    }

    private fun capture(name: String) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val c = ctx.resources.configuration
        val night = c.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val dir = File(ctx.getExternalFilesDir(null), "suite-settings-evidence").apply { mkdirs() }
        val destination = File(dir, "${if (night) "night" else "day"}-${(c.fontScale * 100).toInt()}-$name.png")
        device.waitForIdle()
        SystemClock.sleep(500)
        assertTrue("Screenshot not saved: $destination", device.takeScreenshot(destination))
    }

    private fun hierarchy(): String = runCatching { ByteArrayOutputStream().also(device::dumpWindowHierarchy).toString() }.getOrElse { it.toString() }

    private fun scrollTo(value: String): Boolean {
        repeat(50) {
            if (device.hasObject(By.textContains(value))) return true
            device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 4, 20)
            device.waitForIdle(); SystemClock.sleep(120)
        }
        return device.hasObject(By.textContains(value))
    }
}
