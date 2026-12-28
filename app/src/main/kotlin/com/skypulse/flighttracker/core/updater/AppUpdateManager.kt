package com.skypulse.flighttracker.core.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.skypulse.flighttracker.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

@Serializable
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String = "",
    val notes: String = ""
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class Available(val manifest: UpdateManifest) : AppUpdateState
    data class Downloading(val manifest: UpdateManifest, val progressPercent: Int) : AppUpdateState
    data class ReadyToInstall(val manifest: UpdateManifest, val apkFile: File) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

/**
 * GitHub Releases OTA updater: queries `/repos/<owner>/<repo>/releases/latest`, compares semver
 * tags (and optional `versionCode` metadata in release notes), streams the `.apk` asset with
 * progress, verifies SHA-256 when provided, and hands off to Android's package installer via
 * FileProvider.
 */
class AppUpdateManager(
    private val githubRepo: String = BuildConfig.GITHUB_REPO,
    private val currentVersionName: String = BuildConfig.VERSION_NAME,
    private val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    private val inAppUpdaterEnabled: Boolean = BuildConfig.ENABLE_IN_APP_UPDATER,
    private val apiBaseUrl: String = "https://api.github.com",
    private val manifestClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    val isUpdaterEnabled: Boolean
        get() = isInAppUpdaterEnabled(inAppUpdaterEnabled)

    val isConfigured: Boolean
        get() = isUpdaterEnabled && githubRepo.isNotBlank()

    suspend fun checkForUpdate(): Result<UpdateManifest?> = withContext(Dispatchers.IO) {
        if (!isUpdaterEnabled) {
            return@withContext Result.success(null)
        }
        if (githubRepo.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Update repository is not configured."))
        }
        try {
            val url = "${apiBaseUrl.trimEnd('/')}/repos/${githubRepo.trim('/')}/releases/latest"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SkyPulse-Android/$currentVersionName")
                .build()
            manifestClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return@withContext Result.success(null)
                }
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("GitHub update check HTTP ${resp.code}"))
                }
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val tagName = root.str("tag_name").orEmpty()
                val remoteVersionName = tagName.trim().removePrefix("v").removePrefix("V")
                if (remoteVersionName.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Latest release is missing a version tag."))
                }

                val bodyText = root.str("body").orEmpty()
                val remoteVersionCode = parseVersionCode(bodyText)
                if (!isNewerVersion(remoteVersionName, remoteVersionCode, currentVersionName, currentVersionCode)) {
                    return@withContext Result.success(null)
                }

                val assets = root["assets"] as? JsonArray ?: JsonArray(emptyList())
                val apkAsset = assets.firstNotNullOfOrNull { el ->
                    val obj = el as? JsonObject ?: return@firstNotNullOfOrNull null
                    val name = obj.str("name").orEmpty()
                    val dlUrl = obj.str("browser_download_url").orEmpty()
                    if (name.endsWith(".apk", ignoreCase = true) && dlUrl.isNotBlank()) dlUrl else null
                } ?: return@withContext Result.failure(IllegalStateException("No APK asset found in v$remoteVersionName."))

                val inlineSha = parseSha256(bodyText)
                val sha256 = inlineSha.ifBlank {
                    val shaUrl = assets.firstNotNullOfOrNull { el ->
                        val obj = el as? JsonObject ?: return@firstNotNullOfOrNull null
                        val name = obj.str("name").orEmpty()
                        val dlUrl = obj.str("browser_download_url").orEmpty()
                        if (name.endsWith(".sha256", ignoreCase = true) && dlUrl.isNotBlank()) dlUrl else null
                    }
                    if (shaUrl != null) fetchSha256Asset(shaUrl) else ""
                }

                val manifest = UpdateManifest(
                    versionCode = remoteVersionCode ?: (currentVersionCode + 1),
                    versionName = remoteVersionName,
                    apkUrl = apkAsset,
                    sha256 = sha256,
                    notes = extractSummaryNotes(bodyText)
                )
                Result.success(manifest)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fetchSha256Asset(url: String): String = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "SkyPulse-Android/$currentVersionName")
            .build()
        manifestClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use ""
            val text = resp.body?.string().orEmpty()
            Regex("""([0-9a-fA-F]{64})""").find(text)?.groupValues?.get(1)?.lowercase(Locale.ROOT).orEmpty()
        }
    }.getOrDefault("")

    suspend fun downloadAndVerifyApk(
        cacheDir: File,
        manifest: UpdateManifest,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isUpdaterEnabled) {
            return@withContext Result.failure(IllegalStateException("In-app updates are disabled for this build."))
        }
        val updatesDir = File(cacheDir, "updates").apply { mkdirs() }
        val safeName = manifest.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, "SkyPulse-$safeName.apk")
        val tempFile = File(updatesDir, "SkyPulse-$safeName.apk.part")
        try {
            val req = Request.Builder()
                .url(manifest.apkUrl)
                .header("User-Agent", "SkyPulse-Android/$currentVersionName")
                .build()
            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Download failed (HTTP ${resp.code})"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty APK response"))
                val totalBytes = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }

                val expectedSha = manifest.sha256.trim().lowercase(Locale.ROOT)
                if (expectedSha.isNotEmpty()) {
                    val actualSha = digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) }
                    if (actualSha != expectedSha) {
                        tempFile.delete()
                        return@withContext Result.failure(IllegalStateException("APK checksum verification failed."))
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(100)
                Result.success(targetFile)
            }
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            Result.failure(e)
        }
    }

    fun cleanupOldApks(cacheDir: File) {
        val updatesDir = File(cacheDir, "updates")
        if (!updatesDir.exists()) return
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun canRequestPackageInstalls(context: Context): Boolean =
        isUpdaterEnabled && context.packageManager.canRequestPackageInstalls()

    /**
     * Verifies that [apkFile] shares at least one signing certificate (current signer or v3/v3.1
     * signing certificate rotation history) with the currently installed app so users get a clear
     * explanation instead of Android's opaque "App not installed" failure on a real mismatch.
     */
    fun verifyApkSigningCompatibility(context: Context, apkFile: File): Result<Unit> {
        val installedDigests = readInstalledCertDigests(context)
        val candidateInfo = readArchiveSigningCertInfo(context, apkFile)
        if (
            !hasMatchingSigningCertificate(
                installedDigests = installedDigests,
                apkCurrentDigest = candidateInfo.currentDigest,
                apkHistoryDigests = candidateInfo.historyDigests
            )
        ) {
            runCatching { apkFile.delete() }
            return Result.failure(
                IllegalStateException(
                    "Signing key mismatch: your current install was signed with a different key. " +
                        "Go to Settings -> Data, Backup & Sync -> Export Flights (.CSV) to back up your flights first, " +
                        "uninstall SkyPulse, then install this release APK fresh from GitHub Releases."
                )
            )
        }
        return Result.success(Unit)
    }

    private fun readInstalledCertDigests(context: Context): Set<String> = runCatching {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            context.packageManager.getPackageInfo(context.packageName, flags)
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        }
        val details = extractSigningCertInfo(info.signingInfo)
        buildSet {
            details.currentDigest?.let { add(it) }
            addAll(details.historyDigests)
        }
    }.getOrDefault(emptySet())

    private fun readArchiveSigningCertInfo(context: Context, apkFile: File): SigningCertInfo = runCatching {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        }
        extractSigningCertInfo(info?.signingInfo)
    }.getOrDefault(SigningCertInfo(currentDigest = null, historyDigests = emptySet()))

    private fun extractSigningCertInfo(signingInfo: android.content.pm.SigningInfo?): SigningCertInfo {
        if (signingInfo == null) return SigningCertInfo(currentDigest = null, historyDigests = emptySet())
        val sha = MessageDigest.getInstance("SHA-256")
        fun digestOf(sig: android.content.pm.Signature): String {
            sha.reset()
            return sha.digest(sig.toByteArray()).joinToString("") { "%02x".format(Locale.ROOT, it) }
        }
        val activeDigests = signingInfo.apkContentsSigners?.map(::digestOf).orEmpty()
        val historyDigests = signingInfo.signingCertificateHistory?.map(::digestOf).orEmpty()
        val currentDigest = activeDigests.firstOrNull() ?: historyDigests.lastOrNull()
        val allHistory = (historyDigests + activeDigests).toSet()
        return SigningCertInfo(
            currentDigest = currentDigest,
            historyDigests = allHistory
        )
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (!isUpdaterEnabled) return
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }

    data class SigningCertInfo(
        val currentDigest: String?,
        val historyDigests: Set<String>
    )

    companion object {
        fun isInAppUpdaterEnabled(buildFlag: Boolean = BuildConfig.ENABLE_IN_APP_UPDATER): Boolean =
            buildFlag

        fun hasMatchingSigningCertificate(
            installedCertDigests: Set<String>,
            candidateCertDigests: Set<String>
        ): Boolean {
            if (installedCertDigests.isEmpty() || candidateCertDigests.isEmpty()) return true
            val normalizedInstalled = installedCertDigests.map(::normalizeDigest).filter { it.isNotEmpty() }.toSet()
            val normalizedCandidates = candidateCertDigests.map(::normalizeDigest).filter { it.isNotEmpty() }.toSet()
            if (normalizedInstalled.isEmpty() || normalizedCandidates.isEmpty()) return true
            return normalizedCandidates.any { it in normalizedInstalled }
        }

        /**
         * Pure-Kotlin v3/v3.1 key-rotation compatibility check: matches an installed certificate
         * against either the candidate APK's current signer or any certificate in its lineage history.
         */
        fun hasMatchingSigningCertificate(
            installedDigests: Set<String>,
            apkCurrentDigest: String?,
            apkHistoryDigests: Set<String>
        ): Boolean {
            val candidateDigests = buildSet {
                if (!apkCurrentDigest.isNullOrBlank()) add(apkCurrentDigest)
                addAll(apkHistoryDigests)
            }
            return hasMatchingSigningCertificate(installedDigests, candidateDigests)
        }

        private fun normalizeDigest(raw: String): String =
            raw.trim().lowercase(Locale.ROOT).replace(":", "")

        fun isNewerVersion(
            remoteVersionName: String,
            remoteVersionCode: Int?,
            currentVersionName: String,
            currentVersionCode: Int
        ): Boolean {
            val remoteParts = parseSemverParts(remoteVersionName)
            val currentParts = parseSemverParts(currentVersionName)
            if (remoteParts.isNotEmpty() && currentParts.isNotEmpty()) {
                val maxLen = maxOf(remoteParts.size, currentParts.size)
                for (i in 0 until maxLen) {
                    val r = remoteParts.getOrElse(i) { 0 }
                    val c = currentParts.getOrElse(i) { 0 }
                    if (r != c) return r > c
                }
                return remoteVersionCode != null && remoteVersionCode > currentVersionCode
            }
            return remoteVersionCode != null && remoteVersionCode > currentVersionCode
        }

        private fun parseSemverParts(version: String): List<Int> =
            version.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .split('.')
                .mapNotNull { it.toIntOrNull() }

        fun parseVersionCode(body: String): Int? =
            Regex("""(?i)(?:versionCode|build)\s*[:=#]?\s*(\d+)""")
                .find(body)?.groupValues?.get(1)?.toIntOrNull()

        fun parseSha256(body: String): String =
            Regex("""(?i)sha[- ]?256[^0-9a-f]{0,16}([0-9a-f]{64})""")
                .find(body)?.groupValues?.get(1)?.lowercase(Locale.ROOT).orEmpty()

        private fun extractSummaryNotes(body: String): String {
            val firstMeaningful = body.lineSequence()
                .map { it.trim().trimStart('#', '-', '*', ' ') }
                .firstOrNull { line ->
                    line.isNotBlank() &&
                        !line.contains("sha-256", ignoreCase = true) &&
                        !line.contains("sha256", ignoreCase = true) &&
                        !line.startsWith("SkyPulse v", ignoreCase = true)
                }
            return firstMeaningful?.take(140).orEmpty()
        }
    }
}
