package br.unicamp.bandeco.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import br.unicamp.bandeco.domain.model.ReleaseUpdate
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

class GitHubReleaseUpdater(
    private val owner: String = DEFAULT_OWNER,
    private val repo: String = DEFAULT_REPO,
    private val client: OkHttpClient = OkHttpClient(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Consulta `releases/latest` no máximo a cada 24h (salvo `force = true`) e retorna
     * [ReleaseUpdate] caso exista uma tag semântica mais recente e URLs confiáveis do GitHub.
     */
    suspend fun checkForUpdate(
        context: Context,
        currentVersion: String,
        force: Boolean = false,
    ): ReleaseUpdate? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val agora = clockMs()
        val ultimaChecagem = prefs.getLong(KEY_LAST_CHECK_MS, 0L)

        if (!force && (agora - ultimaChecagem) < CHECK_INTERVAL_MS) {
            return@withContext null
        }

        val request = Request.Builder()
            .url("https://api.github.com/repos/$owner/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()

        val body = runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body.string()
            }
        }.getOrNull() ?: return@withContext null

        prefs.edit().putLong(KEY_LAST_CHECK_MS, agora).apply()

        val release = runCatching { json.decodeFromString<GitHubReleaseDto>(body) }
            .getOrNull() ?: return@withContext null

        if (!VersionCompare.isNewer(release.tagName, currentVersion)) {
            return@withContext null
        }

        val apkAsset = release.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && isTrustedGitHubUrl(it.browserDownloadUrl)
        } ?: return@withContext null

        val safeHtmlUrl = release.htmlUrl.takeIf(::isTrustedGitHubUrl)
            ?: "https://github.com/$owner/$repo/releases"

        ReleaseUpdate(
            tagName = release.tagName,
            versionName = release.tagName.removePrefix("v"),
            body = release.body,
            apkDownloadUrl = apkAsset.browserDownloadUrl,
            sizeBytes = apkAsset.size,
            htmlUrl = safeHtmlUrl,
        )
    }

    /**
     * Garante permissão de fontes desconhecidas, baixa o APK para armazenamento interno
     * privado (`filesDir/updates`), valida `packageName` e assinatura contra o app atual
     * e abre o instalador do sistema via [FileProvider].
     */
    suspend fun downloadAndInstall(context: Context, release: ReleaseUpdate): Boolean =
        withContext(Dispatchers.IO) {
            if (!isTrustedGitHubUrl(release.apkDownloadUrl)) {
                return@withContext false
            }

            if (!context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                withContext(Dispatchers.Main) {
                    runCatching { context.startActivity(permIntent) }
                        .onFailure { abrirNoNavegador(context, release.htmlUrl) }
                }
                return@withContext false
            }

            val updatesDir = File(context.filesDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { it.delete() }
            val safeVersion = release.versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")
            val apkFile = File(updatesDir, "bandeco-$safeVersion.apk")

            val downloaded = try {
                // GitHub asset URLs redirecionam para CDN HTTPS (objects/release-assets).
                val dlClient = client.newBuilder().followSslRedirects(true).build()
                val req = Request.Builder().url(release.apkDownloadUrl).build()
                dlClient.newCall(req).execute().use { resp ->
                    val finalHost = resp.request.url.host.lowercase()
                    if (!resp.isSuccessful || !resp.request.url.isHttps || !isTrustedHost(finalHost)) {
                        return@use false
                    }
                    val input = resp.body.byteStream()
                    apkFile.outputStream().use { out -> input.copyTo(out) }
                    true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }

            if (!downloaded || !apkFile.exists() || !assinaturaCompativel(context, apkFile)) {
                apkFile.delete()
                withContext(Dispatchers.Main) { abrirNoNavegador(context, release.htmlUrl) }
                return@withContext false
            }

            val apkUri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            }.getOrNull()

            withContext(Dispatchers.Main) {
                if (apkUri == null) {
                    abrirNoNavegador(context, release.htmlUrl)
                } else {
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, MIME_APK)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching { context.startActivity(installIntent) }
                        .onFailure { abrirNoNavegador(context, release.htmlUrl) }
                }
            }
            true
        }

    private fun assinaturaCompativel(context: Context, apkFile: File): Boolean = runCatching {
        val pm = context.packageManager
        val installedHashes = signingCertSha256(pm, context.packageName)
        if (installedHashes.isEmpty()) return@runCatching false

        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        } ?: return@runCatching false

        if (archiveInfo.packageName != context.packageName) return@runCatching false
        val archiveHashes = archiveInfo.signingInfo?.apkContentsSigners
            ?.map { sha256Hex(it.toByteArray()) }
            ?.toSet()
            .orEmpty()
        archiveHashes.isNotEmpty() && archiveHashes.any { it in installedHashes }
    }.getOrDefault(false)

    private fun signingCertSha256(pm: PackageManager, packageName: String): Set<String> {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        }
        return info.signingInfo?.apkContentsSigners
            ?.map { sha256Hex(it.toByteArray()) }
            ?.toSet()
            .orEmpty()
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun isTrustedGitHubUrl(raw: String): Boolean {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return scheme == "https" && isTrustedHost(host)
    }

    private fun isTrustedHost(host: String): Boolean =
        host == "github.com" ||
            host.endsWith(".github.com") ||
            host == "objects.githubusercontent.com" ||
            host == "release-assets.githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")

    private fun abrirNoNavegador(context: Context, url: String) {
        if (!isTrustedGitHubUrl(url)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String,
        val body: String = "",
        @SerialName("html_url") val htmlUrl: String = "",
        val assets: List<GitHubAssetDto> = emptyList(),
    )

    @Serializable
    private data class GitHubAssetDto(
        val name: String,
        @SerialName("browser_download_url") val browserDownloadUrl: String,
        val size: Long = 0L,
    )

    companion object {
        const val DEFAULT_OWNER = "gu-css"
        const val DEFAULT_REPO = "bandeco"
        private const val PREFS_NAME = "bandeco_updater"
        private const val KEY_LAST_CHECK_MS = "last_check_ms"
        private const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
        private const val MIME_APK = "application/vnd.android.package-archive"
    }
}
