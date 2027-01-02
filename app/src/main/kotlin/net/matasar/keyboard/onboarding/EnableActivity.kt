package net.matasar.keyboard.onboarding

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import es.koalasan.suite.update.SuiteUpdates
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import net.matasar.keyboard.R
import net.matasar.keyboard.settings.SettingsActivity
import net.matasar.keyboard.ui.theme.KeyboardTheme

private const val PRIVACY_POLICY_URL = "https://github.com/KoalaSan/Teclara/blob/main/docs/PRIVACY.md"

/**
 * Launcher screen: walks the user through enabling the keyboard in system settings and
 * choosing it as the current input method, then offers a field to try it in.
 */
class EnableActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_FORCE_GUIDE = "net.matasar.keyboard.FORCE_SETUP_GUIDE"
        fun guideIntent(context: Context): Intent = Intent(context, EnableActivity::class.java).putExtra(EXTRA_FORCE_GUIDE, true)
    }
    private val setupState by lazy { getSharedPreferences("teclara_setup", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val alreadyInstalled = packageInfo.lastUpdateTime > packageInfo.firstInstallTime ||
            java.io.File(filesDir, "datastore/settings.preferences_pb").isFile || isImeSelected(this)
        if (!TeclaraSetupPolicy.shouldShow(setupState.getBoolean("done", false), alreadyInstalled, intent.getBooleanExtra(EXTRA_FORCE_GUIDE, false))) {
            openSettings()
            return
        }
        enableEdgeToEdge()
        setContent {
            KeyboardTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    EnableScreen(onContinue = ::openSettings)
                    SuiteUpdates.Host(this@EnableActivity, ::foreground)
                }
            }
        }
    }
    private fun openSettings() {
        setupState.edit().putBoolean("done", true).apply()
        startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
    override fun onResume() {
        super.onResume()
        if (!isFinishing) SuiteUpdates.attach(this, "KoalaSan/Teclara", ::foreground)
    }

    override fun onPause() {
        SuiteUpdates.detach(this)
        super.onPause()
    }

    private fun foreground() = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && !isFinishing && !isDestroyed
}

/** Whether this app's input method is in the user's enabled list. */
internal fun isImeEnabled(context: Context): Boolean {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    return imm.enabledInputMethodList.any { it.packageName == context.packageName }
}

/** Whether this app's input method is the one currently selected. */
internal fun isImeSelected(context: Context): Boolean {
    val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    return current?.startsWith(context.packageName + "/") == true
}

@Composable
private fun EnableScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(isImeEnabled(context)) }
    var selected by remember { mutableStateOf(isImeSelected(context)) }
    var tryText by remember { mutableStateOf("") }

    // Both states change in system UI outside this activity; refresh when we come back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        enabled = isImeEnabled(context)
        selected = isImeSelected(context)
    }

    // The IME picker is a system dialog, not a separate activity, so ON_RESUME
    // never fires when it closes. Re-check when the window regains focus instead.
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            enabled = isImeEnabled(context)
            selected = isImeSelected(context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(Modifier.size(132.dp), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Box(contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.teclara_nocturne_art), null, Modifier.size(112.dp))
                }
            }
            Text(stringResource(R.string.enable_title), style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            Text(stringResource(R.string.suite_onboarding_intro), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        StepCard(
            title = stringResource(R.string.enable_step1_title),
            body = stringResource(R.string.enable_step1_body),
            done = enabled,
            buttonLabel = stringResource(R.string.enable_step1_button),
            onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
        )
        StepCard(
            title = stringResource(R.string.enable_step2_title),
            body = stringResource(R.string.enable_step2_body),
            done = selected,
            buttonLabel = stringResource(R.string.enable_step2_button),
            onClick = {
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            },
        )

        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(stringResource(if (enabled && selected) R.string.enable_open_settings else R.string.suite_onboarding_skip))
        }

        OutlinedTextField(
            value = tryText,
            onValueChange = { tryText = it },
            label = { Text(stringResource(R.string.enable_try_label)) },
            modifier = Modifier.fillMaxWidth(),
        )

        TextButton(
            onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, PRIVACY_POLICY_URL.toUri()))
                }
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(stringResource(R.string.enable_privacy_policy))
        }
    }
}

@Composable
private fun StepCard(title: String, body: String, done: Boolean, buttonLabel: String, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(if (done) R.string.enable_done else R.string.enable_not_yet),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onClick, enabled = !done) { Text(buttonLabel) }
        }
    }
}
