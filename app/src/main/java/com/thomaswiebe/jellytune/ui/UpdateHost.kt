package com.thomaswiebe.jellytune.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.thomaswiebe.jellytune.update.ActiveUpdateDownload
import com.thomaswiebe.jellytune.update.DownloadStatus
import com.thomaswiebe.jellytune.update.ReleaseInfo
import com.thomaswiebe.jellytune.update.UpdateInstaller
import kotlinx.coroutines.delay
import java.io.File

private data class PendingApkInstall(val file: File, val release: ReleaseInfo)

/**
 * Global dialog/update host. Renders What's New, update prompts and the APK
 * download → unknown-sources permission → package installer flow. It lives at
 * the app root so both the launch checks and Settings can trigger it.
 */
@Composable
fun UpdateHost() {
    val context = LocalContext.current
    var activeDownload by remember { mutableStateOf<ActiveUpdateDownload?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var pendingInstall by remember { mutableStateOf<PendingApkInstall?>(null) }
    var showInstallPermission by remember { mutableStateOf(false) }

    fun openInstallerOrExplain(file: File, release: ReleaseInfo) {
        val result = UpdateInstaller.openInstaller(context, file)
        if (result.isFailure) {
            UpdateManager.showMessage(
                "Couldn't Open the Installer",
                "Android couldn't open the package installer for the downloaded update. " +
                    "You can try again, or download the APK from the GitHub release page.",
                linkLabel = "Open GitHub Release",
                linkURL = release.releaseURL
            )
        }
    }

    fun continueInstall(file: File, release: ReleaseInfo) {
        if (UpdateInstaller.canInstallPackages(context)) {
            openInstallerOrExplain(file, release)
        } else {
            pendingInstall = PendingApkInstall(file, release)
            showInstallPermission = true
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val pending = pendingInstall
        pendingInstall = null
        if (pending != null) {
            if (UpdateInstaller.canInstallPackages(context)) {
                openInstallerOrExplain(pending.file, pending.release)
            } else {
                UpdateManager.showMessage(
                    "Install Permission Needed",
                    "To finish updating, allow Meteora Music to install unknown apps in " +
                        "Settings, then use Check for Updates again.",
                    linkLabel = "Open GitHub Release",
                    linkURL = pending.release.releaseURL
                )
            }
        }
    }

    fun openUnknownSourcesSettings() {
        val pending = pendingInstall ?: return
        val launched = runCatching {
            permissionLauncher.launch(
                UpdateInstaller.unknownAppSourcesSettingsIntent(context)
            )
        }.isSuccess
        if (!launched) {
            pendingInstall = null
            UpdateManager.showMessage(
                "Couldn't Open Settings",
                "Open Settings → Apps → Meteora Music → Install unknown apps and allow it, " +
                    "then use Check for Updates again.",
                linkLabel = "Open GitHub Release",
                linkURL = pending.release.releaseURL
            )
        }
    }

    val active = activeDownload
    LaunchedEffect(active?.id) {
        if (active == null) return@LaunchedEffect
        while (true) {
            when (val status = UpdateInstaller.query(context, active.id)) {
                is DownloadStatus.Complete -> {
                    progress = 1f
                    activeDownload = null
                    if (UpdateInstaller.verifyDigest(active.file, active.release.apkDigest)) {
                        continueInstall(active.file, active.release)
                    } else {
                        UpdateManager.showMessage(
                            "Update Download Failed",
                            "The downloaded APK didn't match GitHub's checksum. Please try " +
                                "again, or download it from the release page.",
                            linkLabel = "Open GitHub Release",
                            linkURL = active.release.releaseURL
                        )
                    }
                    break
                }

                is DownloadStatus.Failed -> {
                    activeDownload = null
                    UpdateManager.showMessage(
                        "Update Download Failed",
                        "Android couldn't download the update. Check your connection and " +
                            "try again, or grab the APK from GitHub.",
                        linkLabel = "Open GitHub Release",
                        linkURL = active.release.releaseURL
                    )
                    break
                }

                is DownloadStatus.Running -> {
                    progress =
                        if (status.total > 0) {
                            status.downloaded.toFloat() / status.total
                        } else {
                            0f
                        }
                    delay(500)
                }
            }
        }
    }

    val message = UpdateManager.message
    val whatsNew = UpdateManager.whatsNew
    val available = UpdateManager.availableUpdate

    when {
        activeDownload != null -> UpdateDownloadDialog(
            release = activeDownload!!.release,
            progress = progress
        )

        showInstallPermission -> InstallPermissionDialog(
            onOpenSettings = {
                showInstallPermission = false
                openUnknownSourcesSettings()
            },
            onLater = {
                showInstallPermission = false
                pendingInstall = null
            }
        )

        message != null -> UpdateMessageDialog(message = message) {
            UpdateManager.dismissMessage()
        }

        whatsNew != null -> WhatsNewDialog(
            info = whatsNew,
            onDismiss = { UpdateManager.dismissWhatsNew() },
            onDisable = { UpdateManager.disableAutomaticWhatsNew(context) }
        )

        available != null -> UpdateAvailableDialog(
            release = available,
            currentVersion = UpdateManager.currentVersionName,
            onUpdateNow = {
                UpdateManager.dismissUpdatePrompt()
                val download = UpdateInstaller.startDownload(context, available)
                if (download != null) {
                    progress = 0f
                    activeDownload = download
                } else {
                    val url = available.releaseURL
                    UpdateManager.showMessage(
                        "Couldn't Start the Download",
                        "This release doesn't include an installable APK, or Android's " +
                            "download service isn't available. You can download it from the " +
                            "GitHub release page instead.",
                        linkLabel = if (url != null) "Open GitHub Release" else null,
                        linkURL = url
                    )
                    if (url != null) UpdateInstaller.openReleasePage(context, url)
                }
            },
            onLater = { UpdateManager.deferUpdate(context) }
        )
    }
}
