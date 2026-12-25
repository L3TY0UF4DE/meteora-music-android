package com.thomaswiebe.jellytune.update

import com.thomaswiebe.jellytune.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Semantic version comparison for release tags such as "v1.4",
 * "v1.4-christmas" or "v1.5.2". Missing components count as zero, matching
 * the macOS MacSemanticVersion implementation.
 */
data class SemanticVersion(val components: List<Int>) : Comparable<SemanticVersion> {
    val displayString: String
        get() = components.joinToString(".")

    override fun compareTo(other: SemanticVersion): Int {
        val count = maxOf(components.size, other.components.size)
        for (index in 0 until count) {
            val left = components.getOrElse(index) { 0 }
            val right = other.components.getOrElse(index) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }

    companion object {
        fun parse(raw: String): SemanticVersion? {
            val numeric = raw
                .dropWhile { !it.isDigit() }
                .takeWhile { it.isDigit() || it == '.' }
            val parts = numeric.split('.').mapNotNull { it.toIntOrNull() }
            if (parts.isEmpty()) return null
            return SemanticVersion(parts)
        }
    }
}

data class ReleaseInfo(
    val tag: String,
    val version: SemanticVersion,
    val name: String,
    val notes: String,
    val releaseURL: String?,
    val apkName: String?,
    val apkURL: String?,
    val apkDigest: String?
) {
    val versionName: String
        get() = version.displayString
}

class ReleaseFeedException(message: String) : Exception(message)

/** The public GitHub "latest release" feed for the Android app. */
object GitHubReleases {
    const val REPO = "L3TY0UF4DE/meteora-music-android"
    const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/$REPO/releases/latest"
    const val RELEASES_URL = "https://github.com/$REPO/releases"

    private val json = Json { ignoreUnknownKeys = true }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetchLatest(): ReleaseInfo = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "MeteoraMusicAndroid/${BuildConfig.VERSION_NAME}")
            .build()

        val (body, status) = try {
            http.newCall(request).execute().use { response ->
                (response.body?.string().orEmpty()) to response.code
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            throw ReleaseFeedException(
                "Couldn't reach GitHub. Check your connection and try again."
            )
        }

        when {
            status == 403 || status == 429 -> throw ReleaseFeedException(
                "GitHub's request limit was reached. Try again a little later."
            )
            status !in 200..299 -> throw ReleaseFeedException(
                "GitHub returned status $status."
            )
        }

        val release = try {
            json.decodeFromString<GitHubReleaseResponse>(body)
        } catch (e: Exception) {
            throw ReleaseFeedException("Couldn't read the GitHub release.")
        }

        val version = SemanticVersion.parse(release.tagName)
            ?: throw ReleaseFeedException("The latest release tag isn't a version number.")

        val apk = release.assets.firstOrNull {
            it.name.lowercase().endsWith(".apk") && it.browserDownloadURL.isNotBlank()
        }
        val digest = apk?.digest
            ?.lowercase()
            ?.removePrefix("sha256:")
            ?.takeIf { it.length == 64 && it.all { c -> c in "0123456789abcdef" } }

        ReleaseInfo(
            tag = release.tagName,
            version = version,
            name = release.name ?: "Meteora Music ${version.displayString}",
            notes = release.body.orEmpty(),
            releaseURL = release.htmlURL,
            apkName = apk?.name,
            apkURL = apk?.browserDownloadURL,
            apkDigest = digest
        )
    }
}

@Serializable
private data class GitHubReleaseResponse(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url") val htmlURL: String? = null,
    val assets: List<GitHubAssetResponse> = emptyList()
)

@Serializable
private data class GitHubAssetResponse(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadURL: String = "",
    val digest: String? = null
)
