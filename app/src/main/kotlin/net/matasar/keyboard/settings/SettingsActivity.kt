package net.matasar.keyboard.settings

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import net.matasar.keyboard.onboarding.EnableActivity
import androidx.compose.ui.res.painterResource
import net.matasar.keyboard.BuildConfig
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import es.koalasan.suite.update.SuiteUpdates
import es.koalasan.suite.report.SuiteReports
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontFamily
import net.matasar.keyboard.ime.pushEnabledSubtypes
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import net.matasar.keyboard.R
import net.matasar.keyboard.ime.KeyboardDiagnostics
import net.matasar.keyboard.layout.Languages
import net.matasar.keyboard.macro.MacrosActivity
import net.matasar.keyboard.ui.theme.KeyboardTheme
import kotlin.math.roundToInt

/** The keyboard's settings: feel, theme, developer-mode behaviour, and a field to try it in. */
class SettingsActivity : ComponentActivity() {

    private val updateRepo = "KoalaSan/Teclara"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SuiteReports.install(applicationContext)
        val prefs = Prefs(applicationContext)
        // Android's keyboard list names hcboard's enabled languages; keep it current from here too,
        // since the keyboard itself may not be running while its languages change.
        lifecycleScope.launch {
            prefs.settings.map { it.enabledLanguages }.distinctUntilChanged().collect { pushEnabledSubtypes(applicationContext, it) }
        }
        setContent {
            val settings by prefs.settings.collectAsState(initial = Settings())
            KeyboardThemeFor(settings.theme, settings.accent) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SettingsScreen(
                        settings = settings,
                        prefs = prefs,
                        checkUpdates = { SuiteUpdates.checkNow(this@SettingsActivity, updateRepo, ::isForegroundForUpdates) },
                        reportProblem = { SuiteReports.show(this@SettingsActivity, updateRepo) },
                        onBack = { finish() },
                    )
                    SuiteUpdates.Host(this@SettingsActivity, ::isForegroundForUpdates)
                }
            }
        }
    }

    override fun onPause() {
        SuiteUpdates.detach(this)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        SuiteUpdates.attach(this, updateRepo, ::isForegroundForUpdates)
    }

    private fun isForegroundForUpdates(): Boolean =
        lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && !isFinishing && !isDestroyed
}

/** The keyboard's theme for the user's [ThemeChoice] and [AccentColour]: the one place the choices become colours. */
@Composable
fun KeyboardThemeFor(theme: ThemeChoice, accent: AccentColour, content: @Composable () -> Unit) =
    KeyboardTheme(darkTheme = theme.asDarkTheme(), black = theme == ThemeChoice.BLACK, accent = accent, content = content)

fun ThemeChoice.asDarkTheme(): Boolean? = when (this) {
    ThemeChoice.SYSTEM -> null
    ThemeChoice.LIGHT -> false
    ThemeChoice.DARK, ThemeChoice.BLACK -> true
}

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
private fun SettingsScreen(settings: Settings, prefs: Prefs, checkUpdates: () -> Unit, reportProblem: () -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var tryText by remember { mutableStateOf("") }
    // Never rememberSaveable: a test password must not outlive the screen.
    var tryPassword by remember { mutableStateOf("") }
    var diagnosticsShown by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val diagnosticsClipLabel = stringResource(R.string.settings_section_diagnostics)
    val diagnosticsCopied = stringResource(R.string.settings_diagnostics_copied)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column {
                    Text(stringResource(R.string.suite_settings_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.suite_settings_description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_left), stringResource(R.string.suite_settings_back)) } },
            )
        },
    ) { insets ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(insets)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.teclara_nocturne_art), null, modifier = Modifier.size(56.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Teclara", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(stringResource(R.string.suite_settings_build, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(stringResource(R.string.suite_maintainer_name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        SuiteGroup(stringResource(R.string.settings_section_look)) {
        Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeChoice.entries.forEach { choice ->
                FilterChip(
                    selected = settings.theme == choice,
                    onClick = { scope.launch { prefs.setTheme(choice) } },
                    label = { Text(choice.label()) },
                )
            }
        }
        AccentSwatches(selected = settings.accent, theme = settings.theme) { scope.launch { prefs.setAccent(it) } }
        Text(
            stringResource(R.string.settings_height, (settings.heightScale * 100).roundToInt()),
            style = MaterialTheme.typography.bodyLarge,
        )
        Slider(
            value = settings.heightScale,
            onValueChange = { scope.launch { prefs.setHeightScale((it * 20).roundToInt() / 20f) } },
            valueRange = 0.8f..1.2f,
            steps = 7,
        )
        Text(
            // With a width of its own for the wide keyboard, this one is the phone's alone.
            stringResource(if (settings.wideWidthOwn) R.string.settings_width_phone else R.string.settings_width, (settings.widthScale * 100).roundToInt()),
            style = MaterialTheme.typography.bodyLarge,
        )
        Slider(
            value = settings.widthScale,
            onValueChange = { scope.launch { prefs.setWidthScale((it * 20).roundToInt() / 20f) } },
            valueRange = 0.7f..1f,
            steps = 5,
        )
        Text(stringResource(R.string.settings_board_side), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoardSide.entries.forEach { side ->
                FilterChip(
                    selected = settings.phoneBoardSide == side,
                    onClick = { scope.launch { prefs.setPhoneBoardSide(side) } },
                    label = { Text(side.label()) },
                    // At full width there is no room to move into.
                    enabled = settings.widthScale < 1f,
                )
            }
        }
        Text(stringResource(R.string.settings_board_side_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SwitchRow(stringResource(R.string.settings_bottom_padding_auto), settings.bottomPaddingAuto) { scope.launch { prefs.setBottomPaddingAuto(it) } }
        Text(stringResource(R.string.settings_bottom_padding_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!settings.bottomPaddingAuto) {
            Text(
                stringResource(R.string.settings_bottom_padding, settings.bottomPaddingDp),
                style = MaterialTheme.typography.bodyLarge,
            )
            Slider(
                value = settings.bottomPaddingDp.toFloat(),
                onValueChange = { scope.launch { prefs.setBottomPaddingDp((it / 4).roundToInt() * 4) } },
                valueRange = 0f..Settings.MAX_BOTTOM_PADDING_DP.toFloat(),
                steps = Settings.MAX_BOTTOM_PADDING_DP / 4 - 1,
            )
        }
        SwitchRow(stringResource(R.string.settings_number_row), settings.numberRow) { scope.launch { prefs.setNumberRow(it) } }
        Text(stringResource(R.string.settings_number_row_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        }
        SuiteGroup(stringResource(R.string.settings_section_feel)) {
        SwitchRow(stringResource(R.string.settings_haptics), settings.haptics) { scope.launch { prefs.setHaptics(it) } }
        SwitchRow(stringResource(R.string.settings_previews), settings.previews) { scope.launch { prefs.setPreviews(it) } }
        SwitchRow(stringResource(R.string.settings_double_space_period), settings.doubleSpacePeriod) { scope.launch { prefs.setDoubleSpacePeriod(it) } }
        SwitchRow(stringResource(R.string.settings_return_to_letters), settings.returnToLetters) { scope.launch { prefs.setReturnToLetters(it) } }
        // The stored setting is whether the phone strip folds; the switch asks the opposite, which is what people look for.
        SwitchRow(stringResource(R.string.settings_always_show_toolbar), !settings.foldToolbar) { scope.launch { prefs.setFoldToolbar(!it) } }
        OutlinedButton(onClick = { context.startActivity(ToolbarActivity.intent(context)) }) {
            Text(stringResource(R.string.settings_toolbar_open))
        }

        }
        SuiteGroup(stringResource(R.string.settings_section_wide)) {
        Text(stringResource(R.string.settings_split), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SplitMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.splitKeyboard == mode,
                    onClick = { scope.launch { prefs.setSplitKeyboard(mode) } },
                    label = { Text(mode.label()) },
                )
            }
        }
        Text(stringResource(R.string.settings_split_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SwitchRow(stringResource(R.string.settings_wide_width_own), settings.wideWidthOwn) { scope.launch { prefs.setWideWidthOwn(it) } }
        Text(stringResource(R.string.settings_wide_width_own_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (settings.wideWidthOwn) {
            Text(
                stringResource(R.string.settings_wide_width, (settings.wideWidthScale * 100).roundToInt()),
                style = MaterialTheme.typography.bodyLarge,
            )
            Slider(
                value = settings.wideWidthScale,
                onValueChange = { scope.launch { prefs.setWideWidthScale((it * 20).roundToInt() / 20f) } },
                valueRange = 0.7f..1f,
                steps = 5,
            )
        }

        }
        SuiteGroup(stringResource(R.string.settings_section_languages)) {
        // The list is on its own screen: 21 languages and their options would bury everything below.
        Text(
            Languages.all.filter { it == Languages.english || it.tag in settings.enabledLanguages }.joinToString(", ") { it.nativeName },
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedButton(onClick = { context.startActivity(LanguagesActivity.intent(context)) }) {
            Text(stringResource(R.string.settings_languages_open))
        }

        }
        SuiteGroup(stringResource(R.string.settings_section_suggestions)) {
        SwitchRow(stringResource(R.string.settings_suggestions), settings.suggestions) { scope.launch { prefs.setSuggestions(it) } }
        SwitchRow(stringResource(R.string.settings_auto_capitalize), settings.autoCapitalize) { scope.launch { prefs.setAutoCapitalize(it) } }
        SwitchRow(stringResource(R.string.settings_auto_correct), settings.autoCorrect) { scope.launch { prefs.setAutoCorrect(it) } }
        OutlinedButton(onClick = { context.startActivity(CustomWordsActivity.intent(context)) }) {
            Text(stringResource(R.string.settings_words_open))
        }

        }
        SuiteGroup(stringResource(R.string.settings_section_glide)) {
        SwitchRow(stringResource(R.string.settings_glide), settings.glide) { scope.launch { prefs.setGlide(it) } }
        SwitchRow(stringResource(R.string.settings_glide_trail), settings.glideTrail) { scope.launch { prefs.setGlideTrail(it) } }

        }
        SuiteGroup(stringResource(R.string.settings_section_developer)) {
        SwitchRow(stringResource(R.string.settings_editing_shortcuts), settings.editingShortcuts) { scope.launch { prefs.setEditingShortcuts(it) } }
        SwitchRow(stringResource(R.string.settings_double_tap_lock), settings.doubleTapLock) { scope.launch { prefs.setDoubleTapLock(it) } }

        }
        SuiteGroup(stringResource(R.string.settings_section_macros)) {
        OutlinedButton(onClick = { context.startActivity(MacrosActivity.intent(context)) }) {
            Text(stringResource(R.string.settings_macros_open))
        }

        }
        SuiteGroup(stringResource(R.string.settings_section_backup)) {
        BackupSection(prefs)

        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        OutlinedTextField(
            value = tryText,
            onValueChange = { tryText = it },
            label = { Text(stringResource(R.string.enable_try_label)) },
            // Sentences, as a chat box asks, so the automatic capital can be tried here.
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        // A password field to try the keyboard's password behaviour on (no suggestions, no glide,
        // no key previews) and to see what the password manager offers. Masked, and tagged as a
        // password so autofill treats it as one.
        OutlinedTextField(
            value = tryPassword,
            onValueChange = { tryPassword = it },
            label = { Text(stringResource(R.string.settings_try_password_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
        )

        SuiteGroup(stringResource(R.string.settings_updates_title)) {
            SuiteNavRow(R.drawable.ic_suite_update, stringResource(R.string.settings_updates_check), stringResource(R.string.settings_updates_hint), checkUpdates)

        }
        SuiteGroup(stringResource(R.string.settings_section_diagnostics)) {
        Text(stringResource(R.string.settings_diagnostics_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Hidden until asked for; once shown, the same button copies what is on screen.
        if (!diagnosticsShown) {
            OutlinedButton(onClick = { diagnosticsShown = true }) {
                Text(stringResource(R.string.settings_diagnostics_show))
            }
        } else {
            OutlinedButton(
                onClick = {
                    val report = KeyboardDiagnostics.report()
                    scope.launch {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(diagnosticsClipLabel, report)))
                    }
                    // Android 13 and later confirm a copy themselves.
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Toast.makeText(context, diagnosticsCopied, Toast.LENGTH_SHORT).show()
                    }
                },
            ) {
                Text(stringResource(R.string.settings_diagnostics_copy))
            }
            SelectionContainer {
                Text(
                    KeyboardDiagnostics.report(),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        }
        SuiteGroup(stringResource(R.string.suite_diagnostics_privacy)) {
            SuiteNavRow(R.drawable.ic_suite_shield, stringResource(R.string.settings_report_problem), stringResource(R.string.settings_report_hint), reportProblem)
        }
        SuiteGroup(stringResource(R.string.settings_section_about)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.teclara_nocturne_art), null, modifier = Modifier.size(64.dp))
                Column {
                    Text("Teclara", style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.suite_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium)
                }
            }
            HorizontalDivider()
            Text(stringResource(R.string.suite_maintainer), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.suite_maintainer_name), style = MaterialTheme.typography.bodyLarge)
            SuiteNavRow(R.drawable.ic_settings, stringResource(R.string.suite_settings_guide), stringResource(R.string.suite_settings_guide_description)) { context.startActivity(Intent(context, EnableActivity::class.java)) }
            OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/KoalaSan/Teclara"))) } }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.suite_source))
            }
        }
        SuiteGroup(stringResource(R.string.suite_original_credits)) {
            Text(stringResource(R.string.suite_hcboard_credit), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { context.startActivity(LicencesActivity.intent(context)) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.licences_title))
            }
        }
    }
    }
}

@Composable
private fun SuiteNavRow(icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(Modifier.size(48.dp), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Box(contentAlignment = Alignment.Center) { Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(painterResource(R.drawable.ic_arrow_right), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SuiteGroup(title: String, content: @Composable () -> Unit) {
    Section(title)
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
private fun ThemeChoice.label(): String = stringResource(
    when (this) {
        ThemeChoice.SYSTEM -> R.string.settings_theme_system
        ThemeChoice.LIGHT -> R.string.settings_theme_light
        ThemeChoice.DARK -> R.string.settings_theme_dark
        ThemeChoice.BLACK -> R.string.settings_theme_black
    },
)

@Composable
private fun BoardSide.label(): String = stringResource(
    when (this) {
        BoardSide.LEFT -> R.string.settings_board_side_left
        BoardSide.CENTRE -> R.string.settings_board_side_centre
        BoardSide.RIGHT -> R.string.settings_board_side_right
    },
)

@Composable
private fun SplitMode.label(): String = stringResource(
    when (this) {
        SplitMode.OFF -> R.string.settings_split_off
        SplitMode.AUTO -> R.string.settings_split_auto
        SplitMode.ALWAYS -> R.string.settings_split_always
    },
)
