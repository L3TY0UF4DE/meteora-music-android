package com.thomaswiebe.jellytune.data

/** Parses Jellyfin's `/Audio/{id}/Lyrics` payload exactly like the iOS app. */
object LyricsParser {
    fun makeDocument(response: JellyfinLyricsResponse): LyricsDocument? {
        val rawLines = response.lyrics ?: emptyList()
        val lines = rawLines.mapNotNull { line ->
            val text = (line.text ?: "").trim()
            if (text.isEmpty()) null else text to line.start
        }
        if (lines.isEmpty()) return null

        val isSynced = lines.all { it.second != null }
        return if (isSynced) {
            val sorted = lines.withIndex()
                .sortedWith(compareBy({ it.value.second ?: 0L }, { it.index }))
            val lyricLines = sorted.mapIndexed { index, entry ->
                LyricLine(
                    id = index,
                    time = maxOf(0.0, (entry.value.second ?: 0L) / 10_000_000.0),
                    text = entry.value.first
                )
            }
            LyricsDocument(lyricLines, isSynced = true, attribution = "Lyrics from Jellyfin")
        } else {
            val lyricLines = lines.mapIndexed { index, line ->
                LyricLine(id = index, time = 0.0, text = line.first)
            }
            LyricsDocument(lyricLines, isSynced = false, attribution = "Lyrics from Jellyfin")
        }
    }
}
