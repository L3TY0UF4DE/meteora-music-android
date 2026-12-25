package com.thomaswiebe.jellytune.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.thomaswiebe.jellytune.BuildConfig
import java.io.File
import java.security.MessageDigest

data class ActiveUpdateDownload(val id: Long, val release: ReleaseInfo, val file: File)

sealed interface DownloadStatus {
    data class Running(val downloaded: Long, val total: Long) : DownloadStatus
    data object Complete : DownloadStatus
    data object Failed : DownloadStatus
}

/**
 * Downloads the release APK with DownloadManager into the app's own external
 * files directory, verifies GitHub's sha256 digest when present, and opens it
 * with Android's package installer through a FileProvider content URI.
 */
object UpdateInstaller {
    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun unknownAppSourcesSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        )

    fun startDownload(context: Context, release: ReleaseInfo): ActiveUpdateDownload? {
        val assetURL = release.apkURL ?: return null
        val manager = context.getSystemService(DownloadManager::class.java) ?: return null
        val downloadDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return null
        val name = release.apkName
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
            ?: "meteora-music-${release.version.displayString}.apk"
        val file = File(downloadDir, name)
        runCatching { if (file.exists()) file.delete() }

        val request = DownloadManager.Request(Uri.parse(assetURL))
            .setTitle("Meteora Music ${release.version.displayString}")
            .setDescription("Downloading the update")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, name)
            .setMimeType("application/vnd.android.package-archive")
            .addRequestHeader("User-Agent", "MeteoraMusicAndroid/${BuildConfig.VERSION_NAME}")

        return try {
            val id = manager.enqueue(request)
            if (id == -1L) null else ActiveUpdateDownload(id, release, file)
        } catch (e: Exception) {
            null
        }
    }

    fun query(context: Context, id: Long): DownloadStatus {
        val manager = context.getSystemService(DownloadManager::class.java)
            ?: return DownloadStatus.Failed
        return try {
            manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                if (!cursor.moveToFirst()) return@use DownloadStatus.Failed
                val status = cursor.getInt(
                    cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
                )
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.Complete
                    DownloadManager.STATUS_FAILED -> DownloadStatus.Failed
                    else -> {
                        val downloaded = cursor.getLong(
                            cursor.getColumnIndexOrThrow(
                                DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR
                            )
                        )
                        val total = cursor.getLong(
                            cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        )
                        DownloadStatus.Running(downloaded, total)
                    }
                }
            }
        } catch (e: Exception) {
            DownloadStatus.Failed
        }
    }

    /** Returns true when the file exists and matches GitHub's sha256 digest. */
    fun verifyDigest(file: File, expected: String?): Boolean {
        if (!file.exists()) return false
        if (expected.isNullOrBlank()) return true
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            actual.equals(expected, ignoreCase = true)
        } catch (e: Exception) {
            false
        }
    }

    /** Hand the verified APK to Android's package installer. */
    fun openInstaller(context: Context, file: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openReleasePage(context: Context, url: String): Boolean = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.isSuccess
}
