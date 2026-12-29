package eu.kanade.tachiyomi.ui.more

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.data.updater.AppUpdateChecker
import eu.kanade.tachiyomi.data.updater.GITHUB_REPO
import eu.kanade.tachiyomi.extension.util.ExtensionInstaller
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.interceptor.rateLimitExempt
import eu.kanade.tachiyomi.network.newCachelessCallWithProgress
import eu.kanade.tachiyomi.util.storage.getUriCompat
import eu.kanade.tachiyomi.util.storage.saveTo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.File

@AssistedInject
class NewUpdateScreenModel(
    @Assisted private val versionName: String,
    @Assisted changelogInfo: String,
    @Assisted private val downloadLink: String,
    private val context: Context,
    private val network: NetworkHelper,
    private val preferences: BasePreferences,
    private val appUpdateChecker: AppUpdateChecker,
) : ViewModel() {

    val state: StateFlow<NewUpdateScreenModel.State>
        field = MutableStateFlow<NewUpdateScreenModel.State>(State(changelogInfo = changelogInfo))

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            versionName: String,
            changelogInfo: String,
            downloadLink: String,
        ): NewUpdateScreenModel
    }

    private val apkFile: File
        get() = File(context.externalCacheDir, "update.apk")

    private val patchFile: File
        get() = File(context.externalCacheDir, "update.patch")

    private var downloadJob: Job? = null

    fun startDownload() {
        if (downloadJob?.isActive == true) return

        downloadJob = viewModelScope.launch {
            state.update { it.copy(downloadProgress = 0, stage = Stage.Downloading) }
            try {
                withContext(Dispatchers.IO) {
                    val patched = tryDeltaPatchUpdate()
                    if (!patched) {
                        logcat(LogPriority.INFO) { "Delta patch unavailable or failed; falling back to full APK" }
                        state.update { it.copy(downloadProgress = 0, stage = Stage.Downloading) }
                        downloadFile(downloadLink, apkFile)
                    }
                }
                state.update { it.copy(downloadProgress = 100, stage = Stage.Downloaded) }
                installUpdate()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                patchFile.delete()
                apkFile.delete()
                state.update { it.copy(stage = Stage.Failed) }
            }
        }
    }

    private suspend fun tryDeltaPatchUpdate(): Boolean {
        val newTag = if (versionName.startsWith("v")) versionName else "v$versionName"
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val baseUrl = downloadLink.substringBeforeLast("/", "").ifBlank {
            "https://github.com/$GITHUB_REPO/releases/download/$newTag"
        }

        val patchAssetName = appUpdateChecker.expectedPatchAssetName(newTag)
        val patchUrl = "$baseUrl/$patchAssetName"
        val shaUrl = "$baseUrl/$abi-$newTag.sha256"

        logcat(LogPriority.INFO) { "Checking for delta patch: $patchUrl" }
        val downloadedPatch = try {
            downloadFile(patchUrl, patchFile)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN) { "Delta patch not found ($patchAssetName): ${e.message}" }
            patchFile.delete()
            false
        }

        if (!downloadedPatch || !patchFile.exists()) return false

        val expectedSha256 = try {
            network.client.rateLimitExempt()
                .newCall(GET(shaUrl))
                .awaitSuccess()
                .body
                .string()
                .trim()
                .takeIf { it.length == 64 }
        } catch (_: Exception) {
            null
        }

        state.update { it.copy(stage = Stage.Patching) }
        val success = try {
            appUpdateChecker.applyDeltaPatch(
                context = context,
                patchFile = patchFile,
                outputApkFile = apkFile,
                expectedSha256 = expectedSha256,
            )
        } finally {
            patchFile.delete()
        }
        return success
    }

    private suspend fun downloadFile(url: String, destination: File) {
        val progressListener = object : ProgressListener {
            var savedProgress = 0
            var lastTick = 0L

            override fun update(bytesRead: Long, contentLength: Long, done: Boolean) {
                if (contentLength <= 0L) return
                val progress = (100 * (bytesRead.toFloat() / contentLength)).toInt().coerceIn(0, 100)
                val currentTime = System.currentTimeMillis()
                if (progress > savedProgress && currentTime - 200 > lastTick) {
                    savedProgress = progress
                    lastTick = currentTime
                    state.update { it.copy(downloadProgress = progress) }
                }
            }
        }

        val response = network.client.rateLimitExempt()
            .newCachelessCallWithProgress(GET(url), progressListener)
            .awaitSuccess()
        response.body.source().saveTo(destination)
    }

    fun skipUpdate(versionName: String) {
        downloadJob?.cancel()
        preferences.skippedAppUpdate.set(versionName)
    }

    fun installUpdate() {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkFile.getUriCompat(context), ExtensionInstaller.APK_MIME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        context.startActivity(intent)
    }

    @Immutable
    data class State(
        val changelogInfo: String,
        val downloadProgress: Int = 0,
        val stage: Stage = Stage.Available,
    )

    enum class Stage {
        Available,
        Downloading,
        Patching,
        Downloaded,
        Failed,
    }
}
