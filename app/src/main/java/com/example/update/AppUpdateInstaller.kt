package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

sealed interface AppUpdateInstallState {
    data object Idle : AppUpdateInstallState
    data object PermissionRequired : AppUpdateInstallState
    data class Downloading(
        val progressPercent: Int, // -1 if indeterminate
        val downloadedMb: Float,
        val totalMb: Float
    ) : AppUpdateInstallState
    data object LaunchingInstaller : AppUpdateInstallState
    data class Error(
        val message: String,
        val canFallbackExternal: Boolean = false
    ) : AppUpdateInstallState
}

/**
 * Direct in-app system APK updater built for Amazon Fire TV Stick, Android TV, and Android Mobile:
 * - Declares and checks `REQUEST_INSTALL_PACKAGES` so Fire TV lists Aether inside
 *   Developer Options -> Install Unknown Apps.
 * - Downloads APK updates strictly into app-private `cacheDir/updates/` (never polluting Downloads/storage).
 * - Automatically purges old/completed APKs before every download and on app startup.
 * - Hands the APK directly to the native Android / Fire OS package installer via FileProvider.
 */
object AppUpdateInstaller {

    private const val UPDATES_DIR_NAME = "updates"
    private const val UPDATE_APK_FILENAME = "Aether.apk"
    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    /**
     * Opens the system "Install Unknown Apps" screen for Aether on Android 8+ / Fire OS,
     * falling back gracefully to Security / App Details / Device Settings on Fire TV builds
     * that do not export the per-app unknown-sources deep link directly.
     */
    fun openUnknownSourcesSettings(context: Context): Boolean {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
            add(Intent(Settings.ACTION_SECURITY_SETTINGS))
            add(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                )
            )
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }
        return false
    }

    /**
     * Checks whether the remote URL points to a direct downloadable APK binary
     * rather than a generic web page.
     */
    fun isDirectApkUrl(url: String): Boolean {
        val trimmed = url.trim()
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = parsed.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return false
        val path = parsed.path?.lowercase().orEmpty()
        val lower = trimmed.lowercase()
        return path.endsWith(".apk") ||
            (path.contains("/releases/download/") && lower.contains(".apk")) ||
            (path.contains("/releases/latest/download/") && lower.contains(".apk"))
    }

    /**
     * Deletes any cached update APK files so Fire TV / Android internal memory never fills up.
     */
    fun cleanupCachedApks(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, UPDATES_DIR_NAME)
            if (dir.exists()) {
                dir.listFiles()?.forEach { file ->
                    runCatching { file.delete() }
                }
            }
        }
    }

    /**
     * Streams the update APK directly into private cache and triggers the native Android / Fire OS
     * system package installer. Emits live download progress through [onState].
     */
    suspend fun downloadAndInstall(
        context: Context,
        apkUrl: String,
        onState: (AppUpdateInstallState) -> Unit
    ) {
        val trimmedUrl = apkUrl.trim()
        if (!canRequestPackageInstalls(context)) {
            onState(AppUpdateInstallState.PermissionRequired)
            return
        }

        if (!isDirectApkUrl(trimmedUrl)) {
            // NEVER silently open Amazon Silk / external browser here — tell the user clearly
            // that the GitHub release is missing a direct .apk asset attachment.
            onState(
                AppUpdateInstallState.Error(
                    message = "La Release su GitHub non contiene ancora un file .apk allegato per l'installazione diretta. Carica l'APK nella Release oppure apri la pagina GitHub manualmente.",
                    canFallbackExternal = true
                )
            )
            return
        }

        val downloadedFile: File? = withContext(Dispatchers.IO) {
            cleanupCachedApks(context)
            onState(AppUpdateInstallState.Downloading(progressPercent = 0, downloadedMb = 0f, totalMb = 0f))

            val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
            val targetFile = File(updatesDir, UPDATE_APK_FILENAME)

            runCatching {
                val request = Request.Builder()
                    .url(trimmedUrl)
                    .header("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                    .header("User-Agent", "AetherIPTV/${BuildConfig.VERSION_NAME} (Android)")
                    .build()

                NetworkModule.okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("Download fallito (HTTP ${response.code})")
                    }
                    val body = response.body ?: error("Risposta vuota dal server")
                    val totalBytes = body.contentLength()
                    val totalMb = if (totalBytes > 0L) totalBytes / (1024f * 1024f) else 0f

                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloadedBytes = 0L
                            var lastEmittedPercent = -2
                            var lastEmittedMs = 0L

                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloadedBytes += read

                                val now = System.currentTimeMillis()
                                val percent = if (totalBytes > 0L) {
                                    ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                } else {
                                    -1
                                }
                                if (percent != lastEmittedPercent || now - lastEmittedMs >= 250L) {
                                    lastEmittedPercent = percent
                                    lastEmittedMs = now
                                    onState(
                                        AppUpdateInstallState.Downloading(
                                            progressPercent = percent,
                                            downloadedMb = downloadedBytes / (1024f * 1024f),
                                            totalMb = totalMb
                                        )
                                    )
                                }
                            }
                            output.flush()
                        }
                    }
                }

                // Validate ZIP/APK magic header (PK\x03\x04) so corrupt/HTML responses never crash the installer
                val header = ByteArray(4)
                val validApk = targetFile.length() > 1024L && targetFile.inputStream().use { it.read(header) == 4 } &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()

                if (!validApk) {
                    runCatching { targetFile.delete() }
                    error("Il file scaricato non è un pacchetto APK valido.")
                }

                targetFile
            }.getOrElse { err ->
                cleanupCachedApks(context)
                onState(
                    AppUpdateInstallState.Error(
                        message = err.localizedMessage ?: "Errore durante il download dell'aggiornamento.",
                        canFallbackExternal = true
                    )
                )
                null
            }
        }

        if (downloadedFile == null) return

        onState(AppUpdateInstallState.LaunchingInstaller)
        val launched = withContext(Dispatchers.Main) {
            launchSystemPackageInstaller(context, downloadedFile)
        }
        if (launched) {
            onState(AppUpdateInstallState.Idle)
        } else {
            cleanupCachedApks(context)
            onState(
                AppUpdateInstallState.Error(
                    message = "Impossibile avviare il programma di installazione di sistema. Verifica il permesso 'Installa app sconosciute'.",
                    canFallbackExternal = true
                )
            )
        }
    }

    private fun resolveNativeSystemInstallerPackage(context: Context, probeIntent: Intent): String? {
        val pm = context.packageManager
        val resolved = runCatching {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(probeIntent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())

        val excludedKeywords = listOf("silk", "cloud9", "browser", "chrome", "firefox", "opera", "edge", "webview")
        val filtered = resolved.filter { info ->
            val pkg = info.activityInfo?.packageName?.lowercase().orEmpty()
            pkg.isNotBlank() && excludedKeywords.none { pkg.contains(it) }
        }

        // Priority 1: Explicit Android / Google / Amazon system PackageInstaller
        filtered.firstOrNull { info ->
            val pkg = info.activityInfo.packageName.lowercase()
            pkg == "com.google.android.packageinstaller" ||
                pkg == "com.android.packageinstaller" ||
                pkg.contains("packageinstaller")
        }?.let { return it.activityInfo.packageName }

        // Priority 2: Any system-flagged app handling ACTION_INSTALL_PACKAGE
        filtered.firstOrNull { info ->
            val flags = info.activityInfo.applicationInfo?.flags ?: 0
            (flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
        }?.let { return it.activityInfo.packageName }

        return null
    }

    private fun launchSystemPackageInstaller(context: Context, apkFile: File): Boolean {
        val authority = "${context.packageName}.fileprovider"
        val apkUri = runCatching {
            FileProvider.getUriForFile(context, authority, apkFile)
        }.getOrNull() ?: return false

        @Suppress("DEPRECATION")
        val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(apkUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_RETURN_RESULT, false)
            putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, context.packageName)
        }

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        // 1. Explicitly target the native system PackageInstaller (eliminates Amazon Silk / third-party choosers on Fire OS)
        val systemInstallerPkg = resolveNativeSystemInstallerPackage(context, installIntent)
            ?: resolveNativeSystemInstallerPackage(context, viewIntent)

        if (!systemInstallerPkg.isNullOrBlank()) {
            runCatching {
                context.grantUriPermission(
                    systemInstallerPkg,
                    apkUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val targetedInstall = Intent(installIntent).apply { setPackage(systemInstallerPkg) }
            if (runCatching { context.startActivity(targetedInstall); true }.getOrDefault(false)) {
                return true
            }
            val targetedView = Intent(viewIntent).apply { setPackage(systemInstallerPkg) }
            if (runCatching { context.startActivity(targetedView); true }.getOrDefault(false)) {
                return true
            }
        }

        // 2. Fallback to ACTION_INSTALL_PACKAGE (strictly package-installer action — NEVER untargeted ACTION_VIEW which opens Silk)
        if (runCatching { context.startActivity(installIntent); true }.getOrDefault(false)) {
            return true
        }

        // 3. Last-resort direct check on well-known system installer packages
        for (knownPkg in listOf("com.google.android.packageinstaller", "com.android.packageinstaller")) {
            val fallback = Intent(viewIntent).apply { setPackage(knownPkg) }
            runCatching {
                context.grantUriPermission(knownPkg, apkUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (runCatching { context.startActivity(fallback); true }.getOrDefault(false)) {
                return true
            }
        }

        return false
    }
}
