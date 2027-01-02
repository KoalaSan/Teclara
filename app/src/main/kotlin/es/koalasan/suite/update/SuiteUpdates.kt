/* SPDX-License-Identifier: Apache-2.0 — original shared application updater. */
package es.koalasan.suite.update

import android.app.Activity
import android.app.AlertDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Public GitHub Releases only. No account, telemetry or access to personal content. */
object SuiteUpdates {
    private const val APK_LIMIT = 256L * 1024L * 1024L
    private val checking = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private var panel by mutableStateOf<Panel?>(null)
    private val busy = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val validRepo = Regex("KoalaSan/[A-Za-z0-9._-]+")
    private val safeTag = Regex("v[0-9]+(?:\\.[0-9]+){1,3}")
    private val safeAsset = Regex("[A-Za-z0-9._-]+\\.apk")
    private val hex = Regex("[0-9a-f]{64}")
    private val hosts = setOf("api.github.com", "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    internal data class Update(val version: Long, val name: String, val url: URL, val sha: String, val size: Long, val current: String, val notes: String)
    internal enum class Stage { OFFER, DOWNLOADING, VERIFYING, READY, FAILED }
    private data class Panel(val activity: Activity, val update: Update, val stage: Stage = Stage.OFFER, val bytes: Long = 0)
    private fun spanish(): Boolean = Locale.getDefault().language == "es"
    private fun txt(es: String, en: String): String = if (spanish()) es else en

    @JvmStatic fun attach(activity: Activity, repo: String, canInstall: () -> Boolean = { true }) = check(activity, repo, false, canInstall)
    @JvmStatic fun checkNow(activity: Activity, repo: String, canInstall: () -> Boolean = { true }) = check(activity, repo, true, canInstall)

    private fun check(a: Activity, repo: String, manual: Boolean, canInstall: () -> Boolean) {
        require(validRepo.matches(repo))
        val prefs = a.getSharedPreferences("suite_updates", Activity.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("last_checked", 0L)
        if (!UpdatePolicy.shouldCheck(manual, now, last)) return
        if (busy.contains(a.packageName) || panel != null || !checking.add(a.packageName)) return
        Thread({
            try {
                val current = installed(a)
                val update = resolve(repo, a.packageName, version(current), current.versionName ?: version(current).toString())
                ui(a) {
                    if (!canInstall() || panel != null) return@ui
                    prefs.edit().putLong("last_checked", now).apply()
                    if (update == null) {
                        if (manual) message(a, txt("Sin actualizaciones", "No updates"), txt("No hay una versión más reciente disponible para esta instalación.", "No newer version is available for this installation."))
                    } else if (UpdatePolicy.shouldPrompt(manual, now, update.version,
                        prefs.getLong("dismissed_version", -1L), prefs.getLong("dismissed_at", 0L))) {
                        panel = Panel(a, update)
                    }
                }
            } catch (_: Exception) {
                if (manual) ui(a) { if (canInstall()) AlertDialog.Builder(a).setTitle(txt("No se pudo comprobar", "Update check failed"))
                    .setMessage(txt("Comprueba tu conexión e inténtalo de nuevo.", "Check your connection and try again."))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(txt("Reintentar", "Retry")) { _, _ -> checkNow(a, repo, canInstall) }.show() }
            } finally { checking.remove(a.packageName) }
        }, "suite-update-check").start()
    }

    /** Rotation/background never counts as explicitly postponing an update. */
    @JvmStatic fun detach(activity: Activity) {
        if (panel?.activity === activity) panel = null
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable fun Host(activity: Activity, canInstall: () -> Boolean) {
        val value = panel?.takeIf { it.activity === activity } ?: return
        fun later() {
            if (panel?.activity !== activity) return
            activity.getSharedPreferences("suite_updates", Activity.MODE_PRIVATE).edit()
                .putLong("dismissed_version", value.update.version)
                .putLong("dismissed_at", System.currentTimeMillis()).apply()
            panel = null
        }
        ModalBottomSheet(onDismissRequest = ::later, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            UpdateContents(value.update, value.stage, value.bytes, ::later, {
                if (canInstall()) download(activity, value.update)
            }, {
                if (canInstall()) {
                    panel = null
                    install(activity, File(activity.cacheDir, "suite-updates/update-${value.update.version}.apk"))
                }
            })
        }
    }

    @Composable internal fun UpdateContents(update: Update, stage: Stage, bytes: Long, later: () -> Unit, download: () -> Unit, install: () -> Unit) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(txt("Actualización de Teclara", "Teclara update"), style = MaterialTheme.typography.headlineSmall)
            Text("${update.current} → ${update.name}", style = MaterialTheme.typography.titleLarge)
            Text(txt("Versión oficial desde GitHub", "Official version from GitHub"), color = MaterialTheme.colorScheme.primary)
            when(stage) {
                Stage.OFFER -> {
                    Text(txt("Tamaño: ${update.size} bytes", "Size: ${update.size} bytes"))
                    Text(txt("Novedades", "What's new"), style = MaterialTheme.typography.titleMedium)
                    Text(update.notes.ifBlank { txt("Sin notas de versión.", "No release notes.") })
                    Button(download, modifier = Modifier.fillMaxWidth()) { Text(txt("Actualizar ahora", "Update now")) }
                }
                Stage.DOWNLOADING, Stage.VERIFYING -> {
                    val percent = UpdatePolicy.percent(bytes, update.size)
                    Text(if (stage == Stage.VERIFYING) txt("Verificando paquete y firma…", "Verifying package and signer…") else txt("Descargando…", "Downloading…"))
                    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("${percent}% · ${bytes.coerceIn(0L, update.size)} / ${update.size} bytes")
                }
                Stage.READY -> {
                    Text(txt("Actualización verificada", "Update verified"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text(txt("Paquete, versión y firma comprobados. Android te pedirá confirmar la instalación.", "Package, version and signer verified. Android will ask you to confirm installation."))
                    Button(install, modifier = Modifier.fillMaxWidth()) { Text(txt("Instalar", "Install")) }
                }
                Stage.FAILED -> {
                    Text(txt("Actualización rechazada", "Update rejected"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleLarge)
                    Text(txt("La descarga no pudo verificarse. Tus datos y la aplicación instalada no han cambiado.", "The download could not be verified. Your data and installed app are unchanged."))
                    Button(download, modifier = Modifier.fillMaxWidth()) { Text(txt("Reintentar", "Retry")) }
                }
            }
            OutlinedButton(later, modifier = Modifier.fillMaxWidth()) { Text(if (stage == Stage.DOWNLOADING || stage == Stage.VERIFYING) txt("Cerrar (descarga en segundo plano)", "Close (download in background)") else txt("Más tarde", "Later")) }
        }
    }

    internal fun validUrl(url: URL): Boolean = url.protocol == "https" && url.userInfo == null && (url.port == -1 || url.port == 443) && url.host.lowercase(Locale.ROOT) in hosts
    private fun open(url: URL): HttpURLConnection {
        var next = url
        repeat(6) {
            require(validUrl(next))
            val c = next.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 12_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "KoalaSan-Android-Updater")
            val status = c.responseCode
            if (status in setOf(301, 302, 303, 307, 308)) {
                val location = c.getHeaderField("Location") ?: error("Missing redirect")
                c.disconnect()
                next = URL(next, location)
            } else return c
        }
        error("Too many redirects")
    }

    private fun readJson(url: URL, max: Int, missingAllowed: Boolean = false): JSONObject? {
        val c = open(url)
        try {
            if (missingAllowed && c.responseCode == 404) return null
            require(c.responseCode == 200)
            val bytes = c.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var n: Int
                while (input.read(buffer).also { n = it } != -1) {
                    require(out.size() + n <= max)
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
            return JSONObject(String(bytes, Charsets.UTF_8))
        } finally { c.disconnect() }
    }

    private fun resolve(repo: String, pkg: String, installedVersion: Long, currentName: String): Update? {
        val release = readJson(URL("https://api.github.com/repos/$repo/releases/latest"), 1024 * 1024, true) ?: return null
        if (release.optBoolean("draft") || release.optBoolean("prerelease")) return null
        val tag = release.getString("tag_name")
        require(safeTag.matches(tag))
        val assets = release.getJSONArray("assets")
        val all = (0 until assets.length()).map { assets.getJSONObject(it) }
        val manifest = all.singleOrNull { it.optString("name") == "update.json" && it.optString("state") == "uploaded" } ?: return null
        val base = "https://github.com/$repo/releases/download/$tag/"
        require(manifest.getString("browser_download_url") == base + "update.json")
        val metadata = readJson(URL(base + "update.json"), 64 * 1024) ?: return null
        if (metadata.getString("packageName") != pkg) return null
        val newVersion = metadata.getLong("versionCode")
        if (newVersion <= installedVersion) return null
        val versionName = metadata.getString("versionName")
        require(versionName.length in 1..64 && versionName.none(Char::isISOControl))
        val apk = metadata.getString("apkName")
        require(safeAsset.matches(apk))
        val digest = metadata.getString("sha256").lowercase(Locale.ROOT)
        require(hex.matches(digest))
        val asset = all.single { it.getString("name") == apk && it.optString("state") == "uploaded" }
        require(asset.getString("browser_download_url") == base + apk)
        val apiDigest = asset.optString("digest")
        if (apiDigest.isNotBlank() && apiDigest != "null") require(apiDigest == "sha256:$digest")
        val size = asset.getLong("size")
        require(size in 1..APK_LIMIT)
        return Update(newVersion, versionName, URL(base + apk), digest, size, currentName, release.optString("body").take(3000))
    }

    private fun download(a: Activity, update: Update) {
        if (!busy.add(a.packageName)) return
        panel = Panel(a, update, Stage.DOWNLOADING)
        fun status(stage: Stage, bytes: Long) = ui(a) {
            if (panel?.activity === a && panel?.update == update) panel = Panel(a, update, stage, bytes)
        }
        Thread({
            val directory = File(a.cacheDir, "suite-updates").apply { mkdirs() }
            val apk = File(directory, "update-${update.version}.apk")
            val pending = File(directory, "update-${update.version}.part")
            var success = false
            try {
                if (!apk.isFile || apk.length() != update.size || sha(apk) != update.sha) {
                    apk.delete(); pending.delete()
                    val c = open(update.url)
                    try {
                        require(c.responseCode == 200)
                        c.inputStream.use { input -> pending.outputStream().use { out ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            var lastProgress = 0L
                            var n: Int
                            while (input.read(buffer).also { n = it } != -1) {
                                total += n; require(total <= update.size && total <= APK_LIMIT)
                                out.write(buffer, 0, n)
                                val now = android.os.SystemClock.elapsedRealtime()
                                if (now - lastProgress >= 150 || total == update.size) { status(Stage.DOWNLOADING, total); lastProgress = now }
                            }
                            require(total == update.size)
                        } }
                    } finally { c.disconnect() }
                    require(sha(pending) == update.sha)
                    require(pending.renameTo(apk))
                }
                status(Stage.VERIFYING, update.size)
                verify(a, apk, update.version)
                success = true
            } catch (_: Exception) {
                pending.delete(); apk.delete()
            } finally { busy.remove(a.packageName); status(if (success) Stage.READY else Stage.FAILED, if (success) update.size else 0L) }
        }, "suite-update-download").start()
    }

    @Suppress("DEPRECATION") private fun installed(a: Activity): PackageInfo = a.packageManager.getPackageInfo(a.packageName, signingFlag())
    @Suppress("DEPRECATION") private fun signingFlag(): Int = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    @Suppress("DEPRECATION") private fun version(p: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()
    @Suppress("DEPRECATION") private fun signerSet(info: PackageInfo): Set<String> =
        (if (Build.VERSION.SDK_INT >= 28) info.signingInfo?.apkContentsSigners else info.signatures)
            ?.map { hexString(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }?.toSet().orEmpty()
    @Suppress("DEPRECATION") private fun verify(a: Activity, apk: File, expectedVersion: Long) {
        val current = installed(a)
        val archive = a.packageManager.getPackageArchiveInfo(apk.absolutePath, signingFlag()) ?: error("Invalid APK")
        require(archive.packageName == a.packageName && version(archive) == expectedVersion && expectedVersion > version(current))
        val signers = signerSet(current)
        require(signers.isNotEmpty() && signerSet(archive) == signers)
    }
    private fun sha(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { stream ->
            val buffer = ByteArray(64 * 1024)
            var n: Int
            while (stream.read(buffer).also { n = it } != -1) md.update(buffer, 0, n)
        }
        return hexString(md.digest())
    }
    private fun hexString(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun install(a: Activity, apk: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !a.packageManager.canRequestPackageInstalls()) {
                AlertDialog.Builder(a).setTitle(txt("Permitir la instalación", "Allow installation"))
                    .setMessage(txt("Autoriza a esta aplicación a instalar actualizaciones. Después vuelve a Buscar actualizaciones y toca Instalar.", "Allow this app to install updates, then return to Check for updates and tap Install."))
                    .setNegativeButton(txt("Cancelar", "Cancel"), null)
                    .setPositiveButton(txt("Abrir ajustes", "Open settings")) { _, _ ->
                        a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}")))
                    }.show()
                return
            }
            val uri = FileProvider.getUriForFile(a, "${a.packageName}.suiteupdates", apk)
            a.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) { message(a, txt("No se pudo abrir el instalador", "Installer could not open"), txt("Vuelve a intentarlo desde los ajustes.", "Try again from settings.")) }
    }
    private fun ui(a: Activity, action: () -> Unit) = a.runOnUiThread { if (!a.isFinishing && !a.isDestroyed) action() }
    private fun message(a: Activity, title: String, content: String) = AlertDialog.Builder(a).setTitle(title).setMessage(content).setPositiveButton(android.R.string.ok, null).show()
}
