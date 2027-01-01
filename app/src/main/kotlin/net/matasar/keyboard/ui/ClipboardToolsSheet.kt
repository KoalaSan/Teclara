package net.matasar.keyboard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.matasar.keyboard.R
import net.matasar.keyboard.ui.theme.LocalKeyboardColors

@Composable
fun ClipboardToolsSheet(enabled: Boolean, entries: List<String>, actions: ToolbarActions, onDismiss: () -> Unit, sidePadding: SideRoom) {
    val colors = LocalKeyboardColors.current
    var translating by remember { mutableStateOf(false) }
    var translateInput by remember { mutableStateOf<String?>(null) }
    KeyboardSheet(onDismiss = onDismiss, sidePadding = sidePadding) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.clipboard_title), color = colors.onPopup)
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.clipboard_close)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { translating = false }) { Text(stringResource(R.string.clipboard_history)) }
            TextButton(onClick = { translating = true; translateInput = actions.translationInput() }) { Text(stringResource(R.string.clipboard_translate)) }
        }
        if (translating) {
            TranslationPanel(actions, translateInput)
        } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(onClick = actions::pasteCurrentClipboard) { Text(stringResource(R.string.clipboard_paste_current)) }
            OutlinedButton(onClick = { actions.enableClipboardHistory(!enabled) }) {
                Text(stringResource(if (enabled) R.string.clipboard_disable else R.string.clipboard_enable))
            }
        }
        Text(stringResource(R.string.clipboard_retention), color = colors.subtle, modifier = Modifier.padding(vertical = 4.dp))
        if (enabled) {
            if (entries.isEmpty()) Text(stringResource(R.string.clipboard_empty), color = colors.subtle)
            else {
                TextButton(onClick = actions::clearClipboardHistory) { Text(stringResource(R.string.clipboard_clear)) }
                for (entry in entries) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { actions.pasteHistory(entry) }, modifier = Modifier.weight(1f)) {
                            Text(entry, color = colors.onPopup, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { translateInput = entry; translating = true }) { Text(stringResource(R.string.clipboard_translate)) }
                        TextButton(onClick = { actions.removeClipboardEntry(entry) }) { Text(stringResource(R.string.clipboard_delete)) }
                    }
                }
            }
        }
        }
    }
}
