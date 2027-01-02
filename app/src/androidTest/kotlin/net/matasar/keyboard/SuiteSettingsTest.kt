package net.matasar.keyboard

import android.content.Intent
import android.content.res.Configuration
import android.os.SystemClock
import androidx.activity.compose.setContent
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

@RunWith(AndroidJUnit4::class)
class SuiteSettingsTest {
    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Test fun optionalSetupAndMaintainer() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val es = ctx.createConfigurationContext(Configuration(ctx.resources.configuration).apply { setLocale(Locale("es")) })
        assertTrue(es.getString(R.string.suite_onboarding_skip).contains("sin activar"))
        assertTrue(es.getString(R.string.suite_maintainer_name).contains("@KoalaSan"))
        ctx.startActivity(Intent(ctx, EnableActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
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
        assertTrue(scrollTo("Check for updates"))
        assertTrue(scrollTo("Report a problem"))
        assertTrue(scrollTo("Nicolás Rivas (@KoalaSan)"))
        assertTrue(scrollTo("Teclara is based on hcboard"))
        assertTrue(scrollTo("Open-source licences"))
    }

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
                            SuiteUpdates.UpdateContents(update, stage, bytes, { taps.incrementAndGet() }, { taps.incrementAndGet() }, { taps.incrementAndGet() })
                        }
                    }
                }
                device.waitForIdle()
            }
            show(SuiteUpdates.Stage.OFFER)
            assertTrue(hierarchy(), device.wait(Until.hasObject(By.textContains("1.0.4 → 1.0.5")), 8_000))
            assertTrue(scrollTo("Synthetic release notes"))
            assertTrue(scrollTo("Update now"))
            device.findObject(By.text("Update now")).click()
            assertEquals(1, taps.get())
            show(SuiteUpdates.Stage.DOWNLOADING, 50L)
            assertTrue(device.wait(Until.hasObject(By.textContains("50% · 50 / 100 bytes")), 5_000))
            show(SuiteUpdates.Stage.FAILED)
            assertTrue(scrollTo("Retry"))
            device.findObject(By.text("Retry")).click()
            assertEquals(2, taps.get())
            show(SuiteUpdates.Stage.READY, 100L)
            assertTrue(scrollTo("Android will ask you to confirm installation"))
            assertTrue(scrollTo("Install"))
            device.findObject(By.text("Install")).click()
            assertEquals(3, taps.get())
        }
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
