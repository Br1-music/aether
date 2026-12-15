package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

data class AppUpdateInfo(
    val currentVersionName: String,
    val currentVersionCode: Int,
    val latestVersionName: String,
    val latestVersionCode: Int?,
    val releaseNotes: String,
    val updateUrl: String,
    val isUpdateAvailable: Boolean
) {
    /**
     * Stable canonical identifier for this remote release so once the user installs
     * or acknowledges it, startup checks will not re-notify until a newer release exists.
     */
    fun versionKey(): String {
        val code = latestVersionCode
        if (code != null && code > 0) {
            return "code:$code"
        }
        val normalized = AppUpdateChecker.normalizeVersionForKey(latestVersionName)
        return "ver:$normalized"
    }
}

sealed interface AppUpdateCheckState {
    data object Idle : AppUpdateCheckState
    data object Checking : AppUpdateCheckState
    data class UpToDate(val currentVersion: String) : AppUpdateCheckState
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateCheckState
    data class Error(val message: String) : AppUpdateCheckState
}

/**
 * Policy-compliant in-app update checker.
 * Supports:
 * 1) Custom JSON feed manifest (`update-feed.json`) with versionCode/versionName/apkUrl/updateUrl
 * 2) GitHub Releases API (`/releases/latest`) with automatic `.apk` asset extraction
 * 3) Convenient shorthand (`owner/repo`, `https://github.com/owner/repo`, or GitHub blob JSON URLs)
 *    which are normalized automatically for easy setup on Fire TV / Android TV remotes.
 */
class AppUpdateChecker {

    suspend fun checkForUpdates(manifestUrl: String): AppUpdateCheckState =
        withContext(Dispatchers.IO) {
            val normalizedUrl = normalizeFeedUrl(manifestUrl)
            if (normalizedUrl.isBlank()) {
                return@withContext AppUpdateCheckState.UpToDate(BuildConfig.VERSION_NAME)
            }
            val parsedUri = runCatching { Uri.parse(normalizedUrl) }.getOrNull()
            val scheme = parsedUri?.scheme?.lowercase()
            if (scheme != "https" && scheme != "http") {
                return@withContext AppUpdateCheckState.Error(
                    "Inserisci un URL valido (https://…) oppure un repository GitHub (utente/repo)."
                )
            }

            runCatching {
                val request = Request.Builder()
                    .url(normalizedUrl)
                    .header("Accept", "application/json, application/vnd.github+json")
                    .header("User-Agent", "AetherIPTV/${BuildConfig.VERSION_NAME} (Android)")
                    .build()

                NetworkModule.okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val hint = if (response.code == 404 && normalizedUrl.contains("api.github.com")) {
                            " — verifica che il repository sia pubblico e abbia almeno una Release pubblicata."
                        } else {
                            ""
                        }
                        return@withContext AppUpdateCheckState.Error(
                            "Impossibile verificare aggiornamenti (HTTP ${response.code})$hint"
                        )
                    }
                    val bodyStr = response.body?.string().orEmpty()
                    if (bodyStr.isBlank()) {
                        return@withContext AppUpdateCheckState.Error("Risposta vuota dal server aggiornamenti.")
                    }
                    parseManifestResponse(bodyStr, normalizedUrl)
                }
            }.getOrElse { err ->
                AppUpdateCheckState.Error(
                    err.localizedMessage ?: "Errore di connessione durante la verifica aggiornamenti."
                )
            }
        }

    internal fun parseManifestResponse(jsonString: String, fallbackUrl: String): AppUpdateCheckState {
        val json = JSONObject(jsonString)

        // Supports both standard custom JSON manifest AND GitHub Releases API (/releases/latest)
        val rawVersionName = json.optString("versionName").ifBlank {
            json.optString("tag_name").ifBlank {
                json.optString("version")
            }
        }.trim()

        val remoteVersionCode = if (json.has("versionCode") && !json.isNull("versionCode")) {
            json.optInt("versionCode", -1).takeIf { it > 0 }
        } else {
            null
        }

        val releaseNotes = json.optString("releaseNotes").ifBlank {
            json.optString("body").ifBlank {
                json.optString("changelog")
            }
        }.trim()

        val githubApkAssetUrl = extractGithubApkAssetUrl(json)
        val updateUrl = listOf(
            json.optString("apkUrl"),
            githubApkAssetUrl,
            json.optString("updateUrl"),
            json.optString("downloadUrl"),
            json.optString("html_url"),
            json.optString("url"),
            fallbackUrl
        ).firstOrNull { candidate ->
            val trimmed = candidate.trim()
            trimmed.isNotBlank() && !trimmed.contains("/OWNER/REPO", ignoreCase = true)
        }.orEmpty().trim().ifBlank { fallbackUrl }

        if (rawVersionName.isBlank() && remoteVersionCode == null) {
            return AppUpdateCheckState.Error("Formato manifest non riconosciuto (manca versionName/tag_name).")
        }

        val effectiveLatestName = rawVersionName.ifBlank { "v$remoteVersionCode" }
        val isNewer = when {
            remoteVersionCode != null -> remoteVersionCode > BuildConfig.VERSION_CODE
            else -> isRemoteSemverNewer(BuildConfig.VERSION_NAME, effectiveLatestName)
        }

        val info = AppUpdateInfo(
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            latestVersionName = effectiveLatestName,
            latestVersionCode = remoteVersionCode,
            releaseNotes = releaseNotes.ifBlank { "Nuova versione di Aether disponibile con miglioramenti e correzioni." },
            updateUrl = updateUrl,
            isUpdateAvailable = isNewer
        )

        return if (isNewer) {
            AppUpdateCheckState.UpdateAvailable(info)
        } else {
            AppUpdateCheckState.UpToDate(BuildConfig.VERSION_NAME)
        }
    }

    private fun extractGithubApkAssetUrl(json: JSONObject): String {
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            var fallbackApkUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name").trim().lowercase()
                val contentType = asset.optString("content_type").trim().lowercase()
                val url = asset.optString("browser_download_url").trim()
                val validScheme = url.startsWith("https://") || url.startsWith("http://")
                val isApk = name.endsWith(".apk") ||
                    contentType == "application/vnd.android.package-archive" ||
                    url.substringBefore("?").lowercase().endsWith(".apk")
                if (isApk && validScheme) {
                    if (name.contains("aether")) {
                        return url
                    }
                    if (fallbackApkUrl.isBlank()) {
                        fallbackApkUrl = url
                    }
                }
            }
            if (fallbackApkUrl.isNotBlank()) return fallbackApkUrl
        }

        // Secondary fallback: scan release notes/body for a direct .apk URL if attached inline
        val body = json.optString("body")
        if (body.isNotBlank()) {
            val inlineApk = Regex("""https?://[^\s)"'<>]+\.apk(?:\?[^\s)"'<>]*)?""", RegexOption.IGNORE_CASE)
                .find(body)
                ?.value
                ?.trim()
                .orEmpty()
            if (inlineApk.isNotBlank()) return inlineApk
        }
        return ""
    }

    companion object {
        private const val PLACEHOLDER_FEED_URL = "UPDATE_FEED_URL_DEFAULT_VALUE"
        private val GITHUB_SHORTHAND_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
        private val GITHUB_REPO_URL_REGEX = Regex(
            "^https?://(?:www\\.)?github\\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+?)(?:\\.git)?(?:/releases(?:/latest)?)?/?$",
            RegexOption.IGNORE_CASE
        )
        private val GITHUB_BLOB_URL_REGEX = Regex(
            "^https?://(?:www\\.)?github\\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)/blob/(.+)$",
            RegexOption.IGNORE_CASE
        )

        fun defaultConfiguredFeedUrl(): String {
            val raw = runCatching { BuildConfig.UPDATE_FEED_URL }.getOrDefault("").trim()
            if (raw.isBlank() || raw == PLACEHOLDER_FEED_URL) return ""
            return normalizeFeedUrl(raw)
        }

        /**
         * Normalizes user-entered update feed URLs:
         * - `owner/repo` -> `https://api.github.com/repos/owner/repo/releases/latest`
         * - `https://github.com/owner/repo` -> `https://api.github.com/repos/owner/repo/releases/latest`
         * - `https://github.com/owner/repo/blob/main/update-feed.json` -> `https://raw.githubusercontent.com/owner/repo/main/update-feed.json`
         * - Any other `http(s)://...` URL is preserved verbatim.
         */
        fun normalizeFeedUrl(rawInput: String): String {
            val trimmed = rawInput.trim()
            if (trimmed.isBlank()) return ""

            if (GITHUB_SHORTHAND_REGEX.matches(trimmed)) {
                return "https://api.github.com/repos/$trimmed/releases/latest"
            }

            GITHUB_BLOB_URL_REGEX.matchEntire(trimmed)?.let { match ->
                val owner = match.groupValues[1]
                val repo = match.groupValues[2]
                val branchAndPath = match.groupValues[3]
                return "https://raw.githubusercontent.com/$owner/$repo/$branchAndPath"
            }

            GITHUB_REPO_URL_REGEX.matchEntire(trimmed)?.let { match ->
                val owner = match.groupValues[1]
                val repo = match.groupValues[2]
                return "https://api.github.com/repos/$owner/$repo/releases/latest"
            }

            return trimmed
        }

        private val SEMVER_EXTRACT_REGEX = Regex("(\\d+(?:\\.\\d+)*)")

        fun shouldPromptStartupUpdate(info: AppUpdateInfo, acknowledgedVersionKey: String): Boolean {
            if (!info.isUpdateAvailable) return false
            val stored = acknowledgedVersionKey.trim()
            if (stored.isEmpty()) return true
            return stored != info.versionKey()
        }

        fun normalizeVersionForKey(version: String): String {
            val parts = parseVersionParts(version).toMutableList()
            while (parts.size > 1 && parts.last() == 0) {
                parts.removeAt(parts.lastIndex)
            }
            return if (parts.isNotEmpty() && !(parts.size == 1 && parts[0] == 0)) {
                parts.joinToString(".")
            } else {
                version.trim().lowercase().removePrefix("v")
            }
        }

        fun isRemoteSemverNewer(current: String, remote: String): Boolean {
            val curParts = parseVersionParts(current)
            val remParts = parseVersionParts(remote)
            val maxLen = maxOf(curParts.size, remParts.size)
            for (i in 0 until maxLen) {
                val c = curParts.getOrElse(i) { 0 }
                val r = remParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }

        private fun parseVersionParts(version: String): List<Int> {
            val match = SEMVER_EXTRACT_REGEX.find(version.trim())
            val numericSegment = match?.groupValues?.getOrNull(1)
            if (!numericSegment.isNullOrBlank()) {
                return numericSegment.split(".")
                    .mapNotNull { it.toIntOrNull() }
                    .ifEmpty { listOf(0) }
            }
            return listOf(0)
        }

        fun openUpdateLink(context: Context, url: String): Boolean {
            val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return false
            val scheme = uri.scheme?.lowercase()
            if (scheme != "https" && scheme != "http") return false
            return runCatching {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}
