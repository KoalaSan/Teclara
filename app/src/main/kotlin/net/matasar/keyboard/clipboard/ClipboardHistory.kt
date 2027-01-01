package net.matasar.keyboard.clipboard

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class ClipEntry(val text: String, val timestamp: Long)
internal object ClipboardPolicy {
    const val MAX_ITEMS = 30
    const val MAX_TEXT = 4000
    const val TTL = 24 * 60 * 60 * 1000L
    fun current(items: List<ClipEntry>, now: Long) = items.filter { it.timestamp <= now && now - it.timestamp < TTL }.take(MAX_ITEMS)
    fun capture(items: List<ClipEntry>, text: String, now: Long): List<ClipEntry> {
        if (text.isBlank() || text.length > MAX_TEXT) return current(items, now)
        return (listOf(ClipEntry(text, now)) + current(items, now).filterNot { it.text == text }).take(MAX_ITEMS)
    }
}

/** Opt-in, bounded history. No clipboard contents enter backups, logs, network or ordinary preferences. */
internal class ClipboardHistory(context: Context) {
    private val app = context.applicationContext
    private val flags = app.getSharedPreferences("clipboard_history_options", Context.MODE_PRIVATE)
    private val file = AtomicFile(File(app.noBackupFilesDir, "clipboard-history.enc"))
    var enabled by mutableStateOf(flags.getBoolean("enabled", false)); private set
    var entries by mutableStateOf(if (enabled) read() else emptyList()); private set
    fun configure(value: Boolean) {
        enabled = value
        flags.edit().putBoolean("enabled", value).apply()
        if (!value) clear()
    }
    fun refresh() {
        val next = ClipboardPolicy.current(entries, System.currentTimeMillis())
        if (next != entries) { entries = next; persist() }
    }
    fun record(text: String) {
        if (!enabled) return
        val next = ClipboardPolicy.capture(entries, text, System.currentTimeMillis())
        if (next != entries) { entries = next; persist() }
    }
    fun remove(text: String) { entries = entries.filterNot { it.text == text }; persist() }
    fun clear() { entries = emptyList(); file.delete() }
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("teclara-clipboard-history-v1", null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("teclara-clipboard-history-v1", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun read(): List<ClipEntry> = runCatching {
        if (!file.baseFile.isFile || file.baseFile.length() > 1024 * 1024) return@runCatching emptyList()
        val encoded = file.readFully(); require(encoded.size > 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, encoded.copyOfRange(0, 12)))
        val array = JSONArray(String(cipher.doFinal(encoded.copyOfRange(12, encoded.size)), Charsets.UTF_8))
        val items = (0 until minOf(array.length(), ClipboardPolicy.MAX_ITEMS)).mapNotNull { i ->
            val row = array.getJSONObject(i); val text = row.getString("text")
            text.takeIf { it.isNotBlank() && it.length <= ClipboardPolicy.MAX_TEXT }?.let { ClipEntry(it, row.getLong("at")) }
        }
        ClipboardPolicy.current(items, System.currentTimeMillis())
    }.getOrElse { file.delete(); emptyList() }
    private fun persist() {
        if (!enabled || entries.isEmpty()) { file.delete(); return }
        runCatching {
            val array = JSONArray()
            entries.forEach { array.put(JSONObject().put("text", it.text).put("at", it.timestamp)) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
            require(cipher.iv.size == 12)
            val bytes = cipher.iv + cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
            val out = file.startWrite()
            try { out.write(bytes); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out); throw e }
        }.onFailure { file.delete() }
    }
}
