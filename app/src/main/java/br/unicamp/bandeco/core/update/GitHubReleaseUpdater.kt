package br.unicamp.bandeco.core.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import androidx.core.content.ContextCompat
import br.unicamp.bandeco.domain.model.ReleaseUpdate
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
     * [ReleaseUpdate] caso exista uma tag semântica mais recente que [currentVersion].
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
            it.name.endsWith(".apk", ignoreCase = true)
        } ?: return@withContext null

        ReleaseUpdate(
            tagName = release.tagName,
            versionName = release.tagName.removePrefix("v"),
            body = release.body,
            apkDownloadUrl = apkAsset.browserDownloadUrl,
            sizeBytes = apkAsset.size,
            htmlUrl = release.htmlUrl,
        )
    }

    /**
     * Baixa o APK via [DownloadManager] e registra receptor temporário para abrir
     * o instalador de pacotes do sistema ao concluir.
     */
    fun downloadAndInstall(context: Context, release: ReleaseUpdate): Long {
        val dm = context.getSystemService(DownloadManager::class.java)
            ?: throw IllegalStateException("DownloadManager indisponível")

        val fileName = "bandeco-${release.versionName}.apk"
        val request = DownloadManager.Request(Uri.parse(release.apkDownloadUrl))
            .setTitle("bandeco. ${release.tagName}")
            .setDescription("Baixando atualização")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setMimeType(MIME_APK)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)

        val downloadId = dm.enqueue(request)

        val appContext = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != downloadId) return
                runCatching { appContext.unregisterReceiver(this) }
                openDownloadedApk(appContext, dm, downloadId)
            }
        }
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED,
        )
        return downloadId
    }

    private fun openDownloadedApk(context: Context, dm: DownloadManager, downloadId: Long) {
        val apkUri = dm.getUriForDownloadedFile(downloadId) ?: return
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, MIME_APK)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(installIntent) }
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
