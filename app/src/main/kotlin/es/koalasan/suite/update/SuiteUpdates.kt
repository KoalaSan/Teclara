/* SPDX-License-Identifier: Apache-2.0 — original shared application updater. */
package es.koalasan.suite.update

import android.app.Activity
import android.app.AlertDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import net.matasar.keyboard.R
import net.matasar.keyboard.BuildConfig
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
    private var checkPanel by mutableStateOf<CheckPanel?>(null)
    private val busy = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val validRepo = Regex("KoalaSan/[A-Za-z0-9._-]+")
    private val safeTag = Regex("v[0-9]+(?:\\.[0-9]+){1,3}")
    private val safeAsset = Regex("[A-Za-z0-9._-]+\\.apk")
    private val hex = Regex("[0-9a-f]{64}")
    private val hosts = setOf("api.github.com", "github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    internal data class Update(val version: Long, val name: String, val url: URL, val sha: String, val size: Long, val current: String, val notes: String)
    internal enum class Stage { OFFER, DOWNLOADING, VERIFYING, READY, FAILED }
    private data class Panel(val activity: Activity, val update: Update, val stage: Stage = Stage.OFFER, val bytes: Long = 0, val bytesPerSecond: Long = 0, val connectionError: Boolean = false)
    internal enum class CheckStage { CHECKING, CURRENT, FAILED }
    private data class CheckPanel(val activity: Activity, val repo: String, val current: String, val stage: CheckStage)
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
        if (busy.contains(a.packageName) || panel != null || checkPanel != null || !checking.add(a.packageName)) return
        if (manual) checkPanel = CheckPanel(a, repo, BuildConfig.VERSION_NAME, CheckStage.CHECKING)
        Thread({
            try {
                val current = installed(a)
                val update = resolve(repo, a.packageName, version(current), current.versionName ?: version(current).toString())
                ui(a) {
                    if (!canInstall() || panel != null || (manual && checkPanel?.activity !== a)) return@ui
                    prefs.edit().putLong("last_checked", now).apply()
                    if (update == null) {
                        if (manual) checkPanel = CheckPanel(a, repo, current.versionName ?: version(current).toString(), CheckStage.CURRENT)
                    } else if (UpdatePolicy.shouldPrompt(manual, now, update.version,
                        prefs.getLong("dismissed_version", -1L), prefs.getLong("dismissed_at", 0L))) {
                        checkPanel = null
                        panel = Panel(a, update)
                    }
                }
            } catch (_: Exception) {
                if (manual) ui(a) {
                    if (canInstall() && checkPanel?.activity === a) checkPanel = CheckPanel(a, repo, BuildConfig.VERSION_NAME, CheckStage.FAILED)
                }
            } finally { checking.remove(a.packageName) }
        }, "suite-update-check").start()
    }

    /** Rotation/background never counts as explicitly postponing an update. */
    @JvmStatic fun detach(activity: Activity) {
        if (panel?.activity === activity) panel = null
        if (checkPanel?.activity === activity) checkPanel = null
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable fun Host(activity: Activity, canInstall: () -> Boolean) {
        val status = checkPanel?.takeIf { it.activity === activity }
        if (status != null) {
            fun close() { if (checkPanel?.activity === activity) checkPanel = null }
            ModalBottomSheet(onDismissRequest = ::close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                CheckContents(status.current, status.stage, ::close) {
                    close()
                    checkNow(activity, status.repo, canInstall)
                }
            }
            return
        }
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
            }, value.bytesPerSecond, value.connectionError)
        }
    }

    @Composable
    private fun StatusHero(icon: Int, label: String, title: String, error: Boolean = false) {
        val scheme = MaterialTheme.colorScheme
        val compact = LocalConfiguration.current.screenHeightDp < 500
        val color = if (error) scheme.errorContainer else scheme.primaryContainer
        val onColor = if (error) scheme.onErrorContainer else scheme.onPrimaryContainer
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(modifier = Modifier.size(if (compact) 56.dp else 96.dp), color = color, shape = RoundedCornerShape(if (compact) 20.dp else 32.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), null, Modifier.size(if (compact) 28.dp else 48.dp), tint = onColor)
                }
            }
            Text(label, color = if (error) scheme.error else scheme.primary, style = MaterialTheme.typography.labelLarge)
            Text(title, style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface)
        }
    }

    @Composable
    private fun VersionPill(label: String) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Box(Modifier.padding(14.dp), contentAlignment = Alignment.Center) { Text(label, style = MaterialTheme.typography.titleMedium) }
        }
    }

    @Composable internal fun CheckContents(current: String, stage: CheckStage, close: () -> Unit, retry: () -> Unit) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (stage) {
                CheckStage.CHECKING -> StatusHero(R.drawable.ic_suite_update, txt("Comprobando GitHub", "Checking GitHub"), txt("Buscando actualizaciones", "Checking for updates"))
                CheckStage.CURRENT -> StatusHero(R.drawable.ic_check, txt("Todo al día", "All caught up"), txt("Sin actualizaciones", "No updates"))
                CheckStage.FAILED -> StatusHero(R.drawable.ic_suite_warning, txt("Error de conexión", "Connection error"), txt("No se pudo comprobar", "Update check failed"), error = true)
            }
            VersionPill(txt("Versión actual: $current", "Current version: $current"))
            when (stage) {
                CheckStage.CHECKING -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(10.dp))
                CheckStage.CURRENT -> Text(txt("No hay una versión más reciente disponible para esta instalación.", "No newer version is available for this installation."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                CheckStage.FAILED -> {
                    Text(txt("Comprueba tu conexión e inténtalo de nuevo.", "Check your connection and try again."))
                    Button(retry, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(txt("Reintentar", "Retry")) }
                }
            }
            OutlinedButton(close, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(txt("Cerrar", "Close")) }
        }
    }

    @Composable internal fun UpdateContents(update: Update, stage: Stage, bytes: Long, later: () -> Unit, download: () -> Unit, install: () -> Unit, bytesPerSecond: Long = 0, connectionError: Boolean = false) {
        val error = stage == Stage.FAILED
        val (icon, label) = when(stage) {
            Stage.OFFER -> R.drawable.ic_suite_update to txt("Nueva actualización", "New update available")
            Stage.DOWNLOADING -> R.drawable.ic_suite_update to txt("Descarga en curso", "Update downloading")
            Stage.VERIFYING -> R.drawable.ic_suite_shield to txt("Verificando paquete y firma…", "Verifying package and signer…")
            Stage.READY -> R.drawable.ic_check to txt("Actualización verificada", "Update verified")
            Stage.FAILED -> R.drawable.ic_suite_warning to txt("Actualización rechazada", "Update rejected")
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            StatusHero(icon, label, txt("Teclara ${update.name}", "Teclara ${update.name}"), error)
            VersionPill("${update.current} → ${update.name}")
            Text(txt("Versión oficial desde GitHub · ${sizeLabel(update.size)}", "Official version from GitHub · ${sizeLabel(update.size)}"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            if (stage == Stage.DOWNLOADING || stage == Stage.VERIFYING) {
                val percent = UpdatePolicy.percent(bytes, update.size)
                val animated by animateFloatAsState(targetValue = percent / 100f, animationSpec = tween(220), label = "actual-byte-progress")
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (stage == Stage.VERIFYING) txt("Comprobando integridad", "Checking integrity") else txt("Descargando…", "Downloading…"), style = MaterialTheme.typography.titleMedium)
                        if (stage == Stage.VERIFYING) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(10.dp))
                        else LinearProgressIndicator(progress = { animated }, modifier = Modifier.fillMaxWidth().height(10.dp))
                        Text("${percent}% · ${bytes.coerceIn(0L, update.size)} / ${update.size} bytes")
                        if (stage == Stage.DOWNLOADING && bytesPerSecond > 0) Text("${sizeLabel(bytesPerSecond)}/s", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (stage == Stage.READY) {
                Text(txt("Paquete, versión y firma comprobados. Android te pedirá confirmar la instalación.", "Package, version and signer verified. Android will ask you to confirm installation."))
            } else if (stage == Stage.FAILED) {
                Text(if (connectionError) txt("La descarga se interrumpió por una conexión o un error de lectura. Revisa la conexión y vuelve a intentarlo.", "The download was interrupted by a connection or read error. Check the connection and try again.") else txt("La integridad, el tamaño, el paquete o la firma no pudieron verificarse. Tus datos y la aplicación instalada no han cambiado.", "Integrity, size, package or signer could not be verified. Your data and installed app are unchanged."))
            }
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(txt("Novedades", "What's new"), style = MaterialTheme.typography.titleMedium)
                    Text(update.notes.ifBlank { txt("Sin notas de versión.", "No release notes.") }, style = MaterialTheme.typography.bodyMedium)
                }
            }
            when(stage) {
                Stage.OFFER -> Button(download, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(txt("Actualizar ahora", "Update now")) }
                Stage.READY -> Button(install, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(txt("Instalar", "Install")) }
                Stage.FAILED -> Button(download, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(txt("Reintentar", "Retry")) }
                else -> Unit
            }
            OutlinedButton(later, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(if (stage == Stage.DOWNLOADING || stage == Stage.VERIFYING) txt("Cerrar (descarga en segundo plano)", "Close (download in background)") else txt("Más tarde", "Later")) }
        }
    }

    private fun sizeLabel(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f KiB", bytes / 1024.0)
        else -> String.format(Locale.getDefault(), "%.1f MiB", bytes / (1024.0 * 1024.0))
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
        return Update(newVersion, versionName, URL(base + apk), digest, size, currentName, release.optString("body"))
    }

    private fun download(a: Activity, update: Update) {
        if (!busy.add(a.packageName)) return
        panel = Panel(a, update, Stage.DOWNLOADING)
        fun status(stage: Stage, bytes: Long, bytesPerSecond: Long = 0, connectionError: Boolean = false) = ui(a) {
            if (panel?.activity === a && panel?.update == update) panel = Panel(a, update, stage, bytes, bytesPerSecond, connectionError)
        }
        Thread({
            val directory = File(a.cacheDir, "suite-updates").apply { mkdirs() }
            val apk = File(directory, "update-${update.version}.apk")
            val pending = File(directory, "update-${update.version}.part")
            var success = false
            var connectionError = false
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
                            val started = android.os.SystemClock.elapsedRealtime()
                            var n: Int
                            while (input.read(buffer).also { n = it } != -1) {
                                total += n; require(total <= update.size && total <= APK_LIMIT)
                                out.write(buffer, 0, n)
                                val now = android.os.SystemClock.elapsedRealtime()
                                if (now - lastProgress >= 150 || total == update.size) { status(Stage.DOWNLOADING, total, total * 1000 / (now - started).coerceAtLeast(1L)); lastProgress = now }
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
            } catch (failure: Exception) {
                connectionError = failure is java.io.IOException
                pending.delete(); apk.delete()
            } finally { busy.remove(a.packageName); status(if (success) Stage.READY else Stage.FAILED, if (success) update.size else 0L, connectionError = connectionError) }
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
