package net.matasar.keyboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import net.matasar.keyboard.R
import net.matasar.keyboard.ui.theme.LocalKeyboardColors
import java.util.Locale

/** Translation only starts after an explicit click. No text is collected from the active editor continuously. */
@Composable
fun TranslationPanel(actions: ToolbarActions, initialText: String?) {
    val colors = LocalKeyboardColors.current
    var input by remember(initialText) { mutableStateOf(initialText) }
    var source by remember { mutableStateOf("es") }
    var target by remember { mutableStateOf("en") }
    var output by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(true) }
    var client by remember { mutableStateOf<Translator?>(null) }
    DisposableEffect(Unit) {
        onDispose { active = false; client?.close(); client = null }
    }
    Text(stringResource(R.string.translate_notice), color = colors.subtle, modifier = Modifier.padding(vertical = 4.dp))
    OutlinedButton(onClick = { input = actions.translationInput(); output = null; status = null }, enabled = !loading) {
        Text(stringResource(R.string.translate_use_copy))
    }
    Text(input ?: stringResource(R.string.translate_no_text), color = colors.onPopup, maxLines = 4, overflow = TextOverflow.Ellipsis)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        LanguageSelect(stringResource(R.string.translate_from), source, !loading, Modifier.weight(1f)) { source = it; output = null }
        LanguageSelect(stringResource(R.string.translate_to), target, !loading, Modifier.weight(1f)) { target = it; output = null }
    }
    Button(enabled = !loading && !input.isNullOrBlank() && source != target, onClick = {
        val text = input?.takeIf { it.isNotBlank() && it.length <= 4000 } ?: return@Button
        loading = true; output = null; status = R.string.translate_download
        val translator = try {
            Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build())
        } catch (_: Exception) {
            loading = false; status = R.string.translate_failed; return@Button
        }
        client?.close(); client = translator
        fun finish(result: String?, failed: Boolean) {
            if (active && client === translator) {
                loading = false; output = result; status = if (failed) R.string.translate_failed else null
                client = null
            }
            translator.close()
        }
        translator.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build())
            .addOnSuccessListener {
                if (active && client === translator) {
                    translator.translate(text).addOnSuccessListener { finish(it, false) }
                        .addOnFailureListener { finish(null, true) }
                } else translator.close()
            }.addOnFailureListener { finish(null, true) }
    }) { Text(stringResource(R.string.translate_action)) }
    status?.let { Text(stringResource(it), color = colors.subtle) }
    output?.let { result ->
        Text(result, color = colors.onPopup, modifier = Modifier.padding(vertical = 8.dp))
        Text("Powered by Google Translate", color = colors.subtle)
        Button(onClick = { actions.pasteHistory(result) }) { Text(stringResource(R.string.translate_paste)) }
    }
}

@Composable
private fun LanguageSelect(label: String, tag: String, enabled: Boolean, modifier: Modifier = Modifier, select: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    fun name(value: String) = Locale.forLanguageTag(value).getDisplayLanguage(locale).ifBlank { value }
    androidx.compose.foundation.layout.Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("$label: ${name(tag)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TranslateLanguage.getAllLanguages().sortedBy(::name).forEach { value ->
                DropdownMenuItem(text = { Text(name(value)) }, onClick = { expanded = false; select(value) })
            }
        }
    }
}
