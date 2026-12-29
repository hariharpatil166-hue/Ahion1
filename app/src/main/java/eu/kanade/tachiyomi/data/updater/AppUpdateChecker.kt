package eu.kanade.tachiyomi.data.updater

import android.content.Context
import android.os.Build
import com.github.sisong.HPatch
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.util.system.isFossBuildType
import eu.kanade.tachiyomi.util.system.isNightlyBuildType
import eu.kanade.tachiyomi.util.system.isPreviewBuildType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.release.interactor.GetApplicationRelease
import java.io.File
import java.security.MessageDigest

@Inject
class AppUpdateChecker(
    private val getApplicationRelease: GetApplicationRelease,
) {

    suspend fun checkForUpdate(forceCheck: Boolean = false): GetApplicationRelease.Result {
        return withContext(Dispatchers.IO) {
            getApplicationRelease.await(
                GetApplicationRelease.Arguments(
                    isFoss = isFossBuildType,
                    isPreview = isPreviewBuildType,
                    commitCount = BuildConfig.COMMIT_COUNT.toIntOrNull() ?: 0,
                    versionName = BuildConfig.VERSION_NAME,
                    repository = GITHUB_REPO,
                    forceCheck = forceCheck,
                ),
            )
        }
    }

    /**
     * Returns the expected GitHub Release delta patch filename for upgrading from the
     * currently installed version to [newTag] on this device's primary ABI.
     */
    fun expectedPatchAssetName(newTag: String): String {
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val currentTag = if (BuildConfig.VERSION_NAME.startsWith("v")) {
            BuildConfig.VERSION_NAME
        } else {
            "v${BuildConfig.VERSION_NAME}"
        }
        return "patch_${currentTag}_to_${newTag}_${abi}.patch"
    }

    /**
     * Combines the currently installed APK with [patchFile] using HDiffPatch ([HPatch.patch])
     * to reconstruct the new APK at [outputApkFile].
     *
     * If [expectedSha256] is provided, verifies the reconstructed APK's SHA-256 hash.
     * Returns true if patching (and optional checksum verification) succeeded.
     */
    suspend fun applyDeltaPatch(
        context: Context,
        patchFile: File,
        outputApkFile: File,
        expectedSha256: String? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val oldApkPath = context.applicationInfo.sourceDir
            if (outputApkFile.exists()) {
                outputApkFile.delete()
            }

            val exitCode = HPatch.patch(
                oldApkPath,
                patchFile.absolutePath,
                outputApkFile.absolutePath,
            )
            if (exitCode != 0 || !outputApkFile.exists()) {
                logcat(LogPriority.ERROR) { "HDiffPatch failed with exit code $exitCode" }
                outputApkFile.delete()
                return@withContext false
            }

            if (!expectedSha256.isNullOrBlank()) {
                val actualHash = sha256Of(outputApkFile)
                if (!actualHash.equals(expectedSha256.trim(), ignoreCase = true)) {
                    logcat(LogPriority.ERROR) {
                        "Patched APK SHA-256 mismatch! expected=$expectedSha256 actual=$actualHash"
                    }
                    outputApkFile.delete()
                    return@withContext false
                }
            }

            true
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Error applying delta patch" }
            outputApkFile.delete()
            false
        }
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var bytesRead = input.read(buffer)
            while (bytesRead != -1) {
                digest.update(buffer, 0, bytesRead)
                bytesRead = input.read(buffer)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

// Update this to your exact GitHub "username/repo" if different
val GITHUB_REPO: String by lazy {
    if (isNightlyBuildType) {
        "hariharpatil166-hue/SCORPION-MANGA-"
    } else if (isPreviewBuildType) {
        "hariharpatil166-hue/SCORPION-MANGA-"
    } else {
        "hariharpatil166-hue/SCORPION-MANGA-"
    }
}

val RELEASE_TAG: String by lazy {
    if (isPreviewBuildType) {
        "r${BuildConfig.COMMIT_COUNT}"
    } else {
        "v${BuildConfig.VERSION_NAME}"
    }
}

val RELEASE_URL = "https://github.com/$GITHUB_REPO/releases/tag/$RELEASE_TAG"
