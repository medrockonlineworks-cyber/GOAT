package com.example.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object Checking : AppUpdateStatus
    data object NoRepoConfigured : AppUpdateStatus
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val releasePageUrl: String,
    ) : AppUpdateStatus

    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseName: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val releasePageUrl: String,
        val isDirectApkAsset: Boolean,
    ) : AppUpdateStatus

    data class Error(
        val code: UpdateErrorCode,
        val detail: String = "",
    ) : AppUpdateStatus
}

enum class UpdateErrorCode {
    INVALID_REPO,
    NO_RELEASE_FOUND,
    NETWORK_ERROR,
    RATE_LIMITED,
}

object AppUpdateChecker {
    private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private val ALLOWED_GITHUB_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )
    private const val MAX_RESPONSE_CHARS = 262_144

    /**
     * Accepts either "owner/repo" or "https://github.com/owner/repo" and returns a clean
     * validated "owner/repo" slug, or null if invalid.
     */
    fun normalizeGitHubRepoSlug(rawInput: String): String? {
        val trimmed = rawInput.trim().removeSuffix(".git").trimEnd('/')
        if (trimmed.isEmpty()) return null

        val candidate = if (trimmed.startsWith("https://github.com/", ignoreCase = true) ||
            trimmed.startsWith("http://github.com/", ignoreCase = true)
        ) {
            val uri = Uri.parse(trimmed)
            if (!uri.host.equals("github.com", ignoreCase = true)) return null
            val segments = uri.pathSegments
            if (segments.size < 2) return null
            "${segments[0]}/${segments[1]}"
        } else {
            trimmed
        }

        if (candidate.contains("..") || !REPO_SLUG_REGEX.matches(candidate)) {
            return null
        }
        return candidate
    }

    fun buildReleasesPageUrl(repoSlug: String): String? {
        val normalized = normalizeGitHubRepoSlug(repoSlug) ?: return null
        return "https://github.com/$normalized/releases"
    }

    fun isSafeGitHubHttpsUrl(rawUrl: String): Boolean {
        val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host in ALLOWED_GITHUB_HOSTS
    }

    /**
     * Opens a verified GitHub HTTPS release or APK download URL in the system browser
     * using Intent.ACTION_VIEW (no REQUEST_INSTALL_PACKAGES or dynamic code execution).
     */
    fun openSafeUpdateUrl(context: Context, rawUrl: String): Boolean {
        if (!isSafeGitHubHttpsUrl(rawUrl)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    /**
     * Compares two version strings like "v1.2.0" vs "1.0".
     * Returns > 0 if [remoteVersion] is newer than [localVersion].
     */
    fun compareVersions(remoteVersion: String, localVersion: String): Int {
        val remoteParts = parseNumericSegments(remoteVersion)
        val localParts = parseNumericSegments(localVersion)
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    private fun parseNumericSegments(version: String): List<Int> {
        val cleaned = version.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.')
            .mapNotNull { part -> part.filter { it.isDigit() }.toIntOrNull() }
            .ifEmpty { listOf(0) }
    }

    suspend fun checkLatestRelease(
        rawRepoSlug: String,
        currentVersion: String,
    ): AppUpdateStatus = withContext(Dispatchers.IO) {
        val slug = normalizeGitHubRepoSlug(rawRepoSlug)
            ?: return@withContext AppUpdateStatus.Error(UpdateErrorCode.INVALID_REPO)

        val apiUrl = URL("https://api.github.com/repos/$slug/releases/latest")
        var connection: HttpURLConnection? = null
        try {
            connection = (apiUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "GOAT-Android-App/$currentVersion")
            }

            val statusCode = connection.responseCode
            when (statusCode) {
                HttpURLConnection.HTTP_OK -> {
                    val body = readBoundedResponse(connection)
                    parseReleaseJson(
                        jsonBody = body,
                        slug = slug,
                        currentVersion = currentVersion,
                    )
                }
                HttpURLConnection.HTTP_NOT_FOUND -> {
                    AppUpdateStatus.Error(UpdateErrorCode.NO_RELEASE_FOUND)
                }
                HttpURLConnection.HTTP_FORBIDDEN, 429 -> {
                    AppUpdateStatus.Error(UpdateErrorCode.RATE_LIMITED)
                }
                else -> {
                    AppUpdateStatus.Error(
                        code = UpdateErrorCode.NETWORK_ERROR,
                        detail = "HTTP $statusCode",
                    )
                }
            }
        } catch (e: Exception) {
            AppUpdateStatus.Error(
                code = UpdateErrorCode.NETWORK_ERROR,
                detail = e.message.orEmpty().take(80),
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBoundedResponse(connection: HttpURLConnection): String {
        val builder = StringBuilder()
        BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
            val buffer = CharArray(4096)
            var total = 0
            while (total < MAX_RESPONSE_CHARS) {
                val read = reader.read(buffer, 0, minOf(buffer.size, MAX_RESPONSE_CHARS - total))
                if (read <= 0) break
                builder.append(buffer, 0, read)
                total += read
            }
        }
        return builder.toString()
    }

    private fun parseReleaseJson(
        jsonBody: String,
        slug: String,
        currentVersion: String,
    ): AppUpdateStatus {
        val json = JSONObject(jsonBody)
        val tagName = json.optString("tag_name", "").trim()
        val latestClean = tagName.removePrefix("v").removePrefix("V").ifEmpty { currentVersion }
        val releaseName = json.optString("name", "").trim().ifEmpty { "GOAT $tagName" }.take(80)
        val releaseNotes = json.optString("body", "").trim().take(360)

        val fallbackReleasePage = "https://github.com/$slug/releases"
        val rawHtmlUrl = json.optString("html_url", "").trim()
        val safeReleasePage = if (isSafeGitHubHttpsUrl(rawHtmlUrl)) rawHtmlUrl else fallbackReleasePage

        var apkDownloadUrl: String? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "")
                val assetUrl = asset.optString("browser_download_url", "").trim()
                if (assetName.endsWith(".apk", ignoreCase = true) && isSafeGitHubHttpsUrl(assetUrl)) {
                    apkDownloadUrl = assetUrl
                    break
                }
            }
        }

        val isNewer = compareVersions(latestClean, currentVersion) > 0
        return if (isNewer) {
            AppUpdateStatus.UpdateAvailable(
                currentVersion = currentVersion,
                latestVersion = latestClean,
                releaseName = releaseName,
                releaseNotes = releaseNotes,
                downloadUrl = apkDownloadUrl ?: safeReleasePage,
                releasePageUrl = safeReleasePage,
                isDirectApkAsset = apkDownloadUrl != null,
            )
        } else {
            AppUpdateStatus.UpToDate(
                currentVersion = currentVersion,
                latestVersion = latestClean,
                releasePageUrl = safeReleasePage,
            )
        }
    }
}
