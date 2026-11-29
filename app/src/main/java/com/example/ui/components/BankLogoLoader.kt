package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads bank & payment channel logos uploaded to the repository's `bank-logos/` directory.
 *
 * Resolution order:
 * 1. In-memory cache (instant, zero flicker)
 * 2. Local disk cache (`cacheDir/bank_logos/<providerId>.img`)
 * 3. Bundled APK assets (`assets/bank-logos/<providerId>.{png,jpg,jpeg,webp}`)
 * 4. Remote HTTPS sync from `raw.githubusercontent.com/<repo>/main/bank-logos/<providerId>.{png,jpg,jpeg,webp}`
 *    (cached to disk so logos uploaded later appear live without needing an APK reinstall)
 */
object BankLogoLoader {
    private const val REPO_SLUG = "medrockonlineworks-cyber/GOAT"
    private const val MAX_IMAGE_BYTES = 512 * 1024 // 512 KB safety cap per logo
    private const val MAX_DECODED_PX = 192
    private val VALID_ID_REGEX = Regex("^[a-z0-9_]+$")
    private val EXTENSIONS = listOf("png", "jpg", "jpeg", "webp")
    private val BRANCHES = listOf("main", "master")

    private val memoryCache = ConcurrentHashMap<String, ImageBitmap>()
    private val syncedThisSession: MutableSet<String> =
        Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    fun isValidProviderId(providerId: String?): Boolean =
        !providerId.isNullOrBlank() && VALID_ID_REGEX.matches(providerId)

    fun buildRemoteLogoUrl(
        providerId: String,
        branch: String = "main",
        extension: String = "png",
    ): String = "https://raw.githubusercontent.com/$REPO_SLUG/$branch/bank-logos/$providerId.$extension"

    fun getCached(providerId: String?): ImageBitmap? {
        if (!isValidProviderId(providerId)) return null
        return memoryCache[providerId]
    }

    /**
     * Loads the best locally available logo immediately (memory -> disk cache -> bundled APK asset).
     */
    suspend fun loadLocalOrCached(context: Context, providerId: String): ImageBitmap? {
        if (!isValidProviderId(providerId)) return null
        memoryCache[providerId]?.let { return it }

        return withContext(Dispatchers.IO) {
            val diskFile = cacheFileFor(context, providerId)
            if (diskFile.exists() && diskFile.length() in 1L..MAX_IMAGE_BYTES.toLong()) {
                val decoded = decodeBounded(diskFile.readBytes())
                if (decoded != null) {
                    val img = decoded.asImageBitmap()
                    memoryCache[providerId] = img
                    return@withContext img
                }
            }

            // Try bundled APK assets (populated from bank-logos/ during build)
            val assetBytes = readBundledAssetBytes(context, providerId)
            if (assetBytes != null) {
                val decoded = decodeBounded(assetBytes)
                if (decoded != null) {
                    val img = decoded.asImageBitmap()
                    memoryCache[providerId] = img
                    return@withContext img
                }
            }

            null
        }
    }

    /**
     * Checks the repository's `bank-logos/` folder once per session so newly uploaded
     * bank logos appear live inside the app without requiring an immediate APK rebuild.
     */
    suspend fun syncFromRemoteIfNeeded(context: Context, providerId: String): ImageBitmap? {
        if (!isValidProviderId(providerId)) return null
        if (!syncedThisSession.add(providerId)) {
            return memoryCache[providerId]
        }

        return withContext(Dispatchers.IO) {
            val bytes = fetchRemoteLogoBytes(providerId) ?: return@withContext memoryCache[providerId]
            val decoded = decodeBounded(bytes) ?: return@withContext memoryCache[providerId]
            runCatching {
                val diskFile = cacheFileFor(context, providerId)
                diskFile.parentFile?.mkdirs()
                diskFile.writeBytes(bytes)
            }
            val img = decoded.asImageBitmap()
            memoryCache[providerId] = img
            img
        }
    }

    private fun cacheFileFor(context: Context, providerId: String): File =
        File(File(context.cacheDir, "bank_logos"), "$providerId.img")

    private fun readBundledAssetBytes(context: Context, providerId: String): ByteArray? {
        for (ext in EXTENSIONS) {
            val path = "bank-logos/$providerId.$ext"
            val bytes = runCatching {
                context.assets.open(path).use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(4096)
                    var total = 0
                    while (total < MAX_IMAGE_BYTES) {
                        val n = input.read(buf, 0, minOf(buf.size, MAX_IMAGE_BYTES - total))
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        total += n
                    }
                    out.toByteArray()
                }
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) return bytes
        }
        return null
    }

    private fun fetchRemoteLogoBytes(providerId: String): ByteArray? {
        for (branch in BRANCHES) {
            for (ext in EXTENSIONS) {
                val candidateUrl = buildRemoteLogoUrl(providerId, branch, ext)
                val downloaded = downloadBounded(candidateUrl)
                if (downloaded != null) return downloaded
            }
        }
        return null
    }

    private fun downloadBounded(rawUrl: String): ByteArray? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 4_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "GOAT-Android")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return null
            }
            val declaredLength = connection.contentLengthLong
            if (declaredLength > MAX_IMAGE_BYTES) {
                return null
            }
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (total <= MAX_IMAGE_BYTES) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_IMAGE_BYTES) return null
                    out.write(buf, 0, read)
                }
                out.toByteArray().takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun decodeBounded(bytes: ByteArray): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > MAX_DECODED_PX || bounds.outHeight / sampleSize > MAX_DECODED_PX) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (_: Throwable) {
            null
        }
    }
}
