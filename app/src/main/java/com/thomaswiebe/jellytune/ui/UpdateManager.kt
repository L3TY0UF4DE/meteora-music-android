package com.thomaswiebe.jellytune.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.thomaswiebe.jellytune.BuildConfig
import com.thomaswiebe.jellytune.core.AppSettings
import com.thomaswiebe.jellytune.update.GitHubReleases
import com.thomaswiebe.jellytune.update.ReleaseInfo
import com.thomaswiebe.jellytune.update.SemanticVersion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

data class UpdateMessage(
    val title: String,
    val body: String,
    val linkLabel: String? = null,
    val linkURL: String? = null
)

/**
 * GitHub-backed update checking and What's New state. Shared by the launch
 * flow (auto checks after the splash) and Settings (manual checks). The
 * download/install side is handled by UpdateHost.
 */
object UpdateManager {
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    var whatsNew by mutableStateOf<WhatsNewInfo?>(null)
        private set
    var availableUpdate by mutableStateOf<ReleaseInfo?>(null)
        private set
    var message by mutableStateOf<UpdateMessage?>(null)
        private set
    var isChecking by mutableStateOf(false)
        private set

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    private val currentVersion: SemanticVersion? =
        SemanticVersion.parse(BuildConfig.VERSION_NAME)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val checkMutex = Mutex()

    /**
     * Called once after the splash (or the one-time holiday note) has settled.
     * Performs a single GitHub fetch when either the daily automatic update
     * check is due or this app version hasn't shown What's New yet.
     */
    fun runLaunchChecks(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            val now = System.currentTimeMillis()
            val updateDue = now - AppSettings.lastAutomaticUpdateCheck(appContext) >= DAY_MILLIS
            val whatsNewDue =
                AppSettings.shouldShowAutomaticWhatsNew(appContext) &&
                    AppSettings.lastSeenVersion(appContext) != BuildConfig.VERSION_NAME
            if (!updateDue && !whatsNewDue) return@launch
            if (!checkMutex.tryLock()) return@launch
            isChecking = true
            try {
                if (updateDue) AppSettings.setLastAutomaticUpdateCheck(appContext, now)
                val release = GitHubReleases.fetchLatest()
                val current = currentVersion ?: return@launch

                if (updateDue && release.version > current) {
                    if (AppSettings.skippedUpdateTag(appContext) != release.tag) {
                        availableUpdate = release
                    }
                }

                if (whatsNewDue && release.version == current) {
                    AppSettings.setLastSeenVersion(appContext, BuildConfig.VERSION_NAME)
                    if (release.notes.isNotBlank()) whatsNew = whatsNewInfo(release)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline or rate-limited: leave the What's New marker unset so
                // the next launch tries again. The daily check stamp stays set.
            } finally {
                isChecking = false
                checkMutex.unlock()
            }
        }
    }

    /** Settings → Check for Updates. Manual checks ignore the daily limit and skipped tag. */
    fun checkForUpdates(manual: Boolean = true) {
        scope.launch { runCheck(manual) }
    }

    private suspend fun runCheck(manual: Boolean) {
        if (!checkMutex.tryLock()) return
        isChecking = true
        try {
            val release = GitHubReleases.fetchLatest()
            val current = currentVersion
            if (current == null) {
                if (manual) {
                    message = UpdateMessage(
                        "Couldn't Check for Updates",
                        "This app version isn't in a format I can compare."
                    )
                }
                return
            }
            if (release.version > current) {
                availableUpdate = release
            } else if (manual) {
                message = UpdateMessage(
                    "You're Up to Date",
                    "Meteora Music ${BuildConfig.VERSION_NAME} is the latest version."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (manual) {
                message = UpdateMessage(
                    "Couldn't Check for Updates",
                    e.message ?: "GitHub didn't respond. Check your connection and try again."
                )
            }
        } finally {
            isChecking = false
            checkMutex.unlock()
        }
    }

    /** Settings → What's New: open the latest published release notes. */
    fun showLatestWhatsNew() {
        scope.launch {
            if (!checkMutex.tryLock()) return@launch
            isChecking = true
            try {
                val release = GitHubReleases.fetchLatest()
                if (release.notes.isBlank()) {
                    message = UpdateMessage(
                        "What's New",
                        "The latest release doesn't have release notes."
                    )
                } else {
                    whatsNew = whatsNewInfo(release)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = UpdateMessage(
                    "Couldn't Load What's New",
                    e.message ?: "GitHub didn't respond. Check your connection and try again."
                )
            } finally {
                isChecking = false
                checkMutex.unlock()
            }
        }
    }

    fun dismissWhatsNew() {
        whatsNew = null
    }

    /** "Don't show again": stop automatic cards for this and future versions. */
    fun disableAutomaticWhatsNew(context: Context) {
        val appContext = context.applicationContext
        AppSettings.setShowAutomaticWhatsNew(appContext, false)
        AppSettings.setLastSeenVersion(appContext, BuildConfig.VERSION_NAME)
        whatsNew = null
    }

    fun dismissMessage() {
        message = null
    }

    fun dismissUpdatePrompt() {
        availableUpdate = null
    }

    /** "Later": remember this tag so the automatic check doesn't ask again. */
    fun deferUpdate(context: Context) {
        availableUpdate?.let {
            AppSettings.setSkippedUpdateTag(context.applicationContext, it.tag)
        }
        availableUpdate = null
    }

    fun showMessage(
        title: String,
        body: String,
        linkLabel: String? = null,
        linkURL: String? = null
    ) {
        message = UpdateMessage(title, body, linkLabel, linkURL)
    }
}
