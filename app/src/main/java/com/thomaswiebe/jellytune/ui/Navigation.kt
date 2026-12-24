package com.thomaswiebe.jellytune.ui

import com.thomaswiebe.jellytune.data.MediaItem

/** Route constants for the single-activity navigation graph. */
object Routes {
    const val LOGIN = "login"
    const val MAIN = "main"
    const val NOW_PLAYING = "nowplaying"
    const val SETTINGS = "settings"
    const val ALBUM_DETAIL = "album"
    const val ARTIST_DETAIL = "artist"
}

enum class NowPlayingPanel { LYRICS, QUEUE }

/**
 * Items passed between screens. Android navigation routes carry strings, so
 * the current album/artist live here the way the iOS navigation stack carries
 * values.
 */
object AppNav {
    var selectedAlbum: MediaItem? = null
    var selectedArtist: MediaItem? = null
    var nowPlayingPanel: NowPlayingPanel = NowPlayingPanel.LYRICS

    /** Navigation actions injected by MainScreen so detail screens can push. */
    var openAlbum: ((MediaItem) -> Unit)? = null
    var openNowPlaying: (() -> Unit)? = null
}
