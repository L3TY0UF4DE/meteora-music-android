package com.thomaswiebe.jellytune.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import android.support.v4.media.MediaMetadataCompat
import androidx.media.session.MediaButtonReceiver
import android.support.v4.media.session.PlaybackStateCompat
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.thomaswiebe.jellytune.MainActivity
import com.thomaswiebe.jellytune.core.AppSettings
import com.thomaswiebe.jellytune.core.PlaybackReporter
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.JellyfinClient
import com.thomaswiebe.jellytune.data.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import android.support.v4.media.session.MediaSessionCompat

/**
 * Foreground playback service: ExoPlayer (original-quality stream), Android
 * MediaSession for background playback / lock screen / Bluetooth, a media
 * notification, and Jellyfin Sessions reporting identical to the iOS app.
 */
class PlayerService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): PlayerService = this@PlayerService
    }

    private val binder = LocalBinder()
    private var player: ExoPlayer? = null
    private var mediaSession: MediaSessionCompat? = null
    private val reporter = PlaybackReporter()
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var artworkBitmap: Bitmap? = null
    private var snapshotPositionTicks = 0
    private var pendingRestoreTrackID: String? = null
    private var pendingRestorePositionMs: Long? = null

    private val ticker = object : Runnable {
        override fun run() {
            val exo = player ?: return
            val position = exo.currentPosition / 1000.0
            if (pendingRestorePositionMs == null && position.isFinite() && position >= 0) {
                PlayerController.setPosition(position)
                val current = PlayerController.currentItem
                if (current != null) {
                    snapshotPositionTicks += 1
                    if (snapshotPositionTicks % 2 == 0) {
                        // Only the tiny position record is rewritten here; the
                        // queue JSON is saved on queue/index changes instead.
                        PlaybackSnapshotStore.savePosition(current.id, position)
                    }
                }
            }
            val itemDuration = exo.duration
            if (itemDuration > 0 && itemDuration != androidx.media3.common.C.TIME_UNSET) {
                val seconds = itemDuration / 1000.0
                if (kotlin.math.abs(seconds - PlayerController.duration.value) > 0.5) {
                    PlayerController.setDuration(seconds)
                }
            }
            if (exo.isPlaying) {
                reporter.progress(position, isPaused = false)
            }
            handler.postDelayed(this, 250)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            PlayerController.setPlayback(isPlaying, PlayerController.isBuffering.value)
            updatePlaybackState()
            if (isPlaying) {
                // The queue-end path clears the snapshot. If the user presses
                // play again on that ended queue, re-arm it for this new run.
                if (!PlaybackSnapshotStore.hasQueueSnapshot()) {
                    val queue = PlayerController.queue.value
                    val index = PlayerController.index.value
                    if (queue.getOrNull(index) != null) {
                        PlaybackSnapshotStore.saveQueue(queue, index, PlayerController.position.value)
                    }
                }
                PlayerController.currentItem?.let { item ->
                    reporter.resumeOrStart(item, player?.currentPosition?.div(1000.0) ?: 0.0)
                }
            } else {
                val pos = player?.currentPosition?.div(1000.0) ?: 0.0
                reporter.progress(pos, isPaused = true, force = true)
            }
            persistSnapshotPosition()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> PlayerController.setPlayback(PlayerController.isPlaying.value, true)
                Player.STATE_READY -> {
                    PlayerController.setPlayback(player?.isPlaying == true, false)
                    applyPendingRestoreSeek()
                }
                Player.STATE_ENDED -> advanceAfterCompletion()
            }
            updatePlaybackState()
        }

        override fun onPlayerError(error: PlaybackException) {
            val item = PlayerController.currentItem ?: return
            if (PlayerController.errorMessage.value == null) {
                PlayerController.setError(
                    "Couldn't play \u201C${item.name}\u201D. Check your connection; " +
                        "if it keeps failing, this audio format may not be supported."
                )
            }
            reporter.stop(
                position = player?.currentPosition?.div(1000.0) ?: 0.0,
                failed = true
            )
            updatePlaybackState()
        }
    }

    private val sessionCallback = object : MediaSessionCompat.Callback() {
        override fun onPlay() {
            if (player?.isPlaying == true) return
            togglePlayPause()
        }

        override fun onPause() {
            if (player?.isPlaying != true) return
            togglePlayPause()
        }

        override fun onSkipToNext() {
            next()
        }

        override fun onSkipToPrevious() {
            previous()
        }

        override fun onSeekTo(pos: Long) {
            seek(pos / 1000.0)
        }

        override fun onStop() {
            stop()
        }
    }

    // MARK: - Lifecycle

    override fun onCreate() {
        super.onCreate()
        SessionStore.init(applicationContext)
        PlaybackSnapshotStore.init(applicationContext)
        val exo = ExoPlayer.Builder(this).build()
        exo.addListener(playerListener)
        player = exo
        val savedVolume = AppSettings.playerVolume(applicationContext)
        exo.volume = savedVolume
        PlayerController.setVolumeState(savedVolume)

        createChannel()
        val session = MediaSessionCompat(this, "MeteoraMusic")
        session.setCallback(sessionCallback)
        @Suppress("DEPRECATION")
        session.setFlags(
            MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS
        )
        session.setSessionActivity(contentIntent())
        session.isActive = true
        mediaSession = session

        PlayerController.attach(this)
        handler.post(ticker)
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // NotificationCompat media action buttons deliver these custom action
        // strings to the service. MediaButtonReceiver only understands
        // ACTION_MEDIA_BUTTON, so dispatch our own actions before falling back.
        when (intent?.action) {
            ACTION_PREVIOUS -> previous()
            ACTION_PLAY -> if (!PlayerController.isPlaying.value) togglePlayPause()
            ACTION_PAUSE -> if (PlayerController.isPlaying.value) togglePlayPause()
            ACTION_NEXT -> next()
        }
        MediaButtonReceiver.handleIntent(mediaSession, intent)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        persistSnapshotPosition()
        handler.removeCallbacks(ticker)
        PlayerController.detach(this)
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }

    // MARK: - Commands

    fun play(items: List<MediaItem>, startingAt: Int) {
        if (items.isEmpty()) return
        PlayerController.setQueue(items, startingAt.coerceIn(0, items.size - 1))
        loadCurrentTrack(autoplay = true)
    }

    /**
     * Restores a saved queue without starting playback: the full queue/index is
     * rebuilt, the current track is prepared, and once ExoPlayer reports READY
     * the saved timestamp is applied. Playback stays paused at that timestamp.
     */
    fun restore(queue: List<MediaItem>, index: Int, positionSeconds: Double): Boolean {
        if (player == null || queue.isEmpty() || index !in queue.indices) return false
        val target = PlaybackSnapshotValidation.clampPosition(positionSeconds, queue[index])
        PlayerController.setQueue(queue, index, snapshotPositionSeconds = target)
        PlayerController.setPlayback(false, false)
        loadCurrentTrack(
            autoplay = false,
            startAtSeconds = target,
            seekAfterPrepare = true
        )
        return true
    }

    fun togglePlayPause() {
        val exo = player ?: return
        if (PlayerController.currentItem == null) return
        if (exo.playerError != null) {
            loadCurrentTrack(autoplay = true)
            return
        }
        if (exo.isPlaying) {
            exo.pause()
            reporter.progress(
                position = exo.currentPosition / 1000.0,
                isPaused = true,
                force = true
            )
        } else {
            reporter.resumeOrStart(
                item = PlayerController.currentItem!!,
                position = exo.currentPosition / 1000.0
            )
            exo.play()
        }
        updatePlaybackState()
    }

    fun setVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        player?.volume = clamped
        PlayerController.setVolumeState(clamped)
        AppSettings.setPlayerVolume(applicationContext, clamped)
    }

    fun next() = jump(by = 1)

    fun previous() = jump(by = -1)

    fun seek(to: Double) {
        val exo = player ?: return
        val duration = PlayerController.duration.value
        val clamped = to.coerceIn(0.0, if (duration > 0) duration else to)
        pendingRestoreTrackID = null
        pendingRestorePositionMs = null
        exo.seekTo((clamped * 1000).toLong())
        PlayerController.setPosition(clamped)
        PlayerController.currentItem?.let {
            PlaybackSnapshotStore.savePosition(it.id, clamped)
        }
        reporter.progress(
            position = clamped,
            isPaused = !exo.isPlaying,
            force = true
        )
        updatePlaybackState()
    }

    fun jumpToQueueIndex(target: Int) {
        val queue = PlayerController.queue.value
        if (target !in queue.indices || target == PlayerController.index.value) return
        PlayerController.setQueue(queue, target)
        loadCurrentTrack(autoplay = true)
    }

    fun retryCurrentTrack() {
        if (PlayerController.currentItem != null) loadCurrentTrack(autoplay = true)
    }

    fun stop() {
        val exo = player ?: return
        reporter.stop(position = exo.currentPosition / 1000.0)
        exo.pause()
        exo.stop()
        exo.clearMediaItems()
        PlayerController.reset()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // MARK: - Track loading

    private fun jump(by: Int) {
        val target = PlayerController.index.value + by
        val queue = PlayerController.queue.value
        if (target !in queue.indices) return
        PlayerController.setQueue(queue, target)
        loadCurrentTrack(autoplay = true)
    }

    private fun loadCurrentTrack(
        autoplay: Boolean,
        startAtSeconds: Double = 0.0,
        seekAfterPrepare: Boolean = false
    ) {
        val exo = player ?: return
        val item = PlayerController.currentItem ?: return
        val previousPosition = PlayerController.position.value
        val client = client() ?: run {
            PlayerController.setError("This track can't be streamed.")
            return
        }

        pendingRestoreTrackID = if (seekAfterPrepare) item.id else null
        pendingRestorePositionMs = if (seekAfterPrepare) (startAtSeconds * 1000).toLong() else null

        PlayerController.setError(null)
        PlayerController.setPosition(startAtSeconds)
        PlayerController.setDuration(item.duration)

        exo.setMediaItem(Media3Item.fromUri(client.streamURL(item)))
        exo.prepare()
        // Seek immediately as well as on READY: ExoPlayer holds a pre-prepare
        // seek until the timeline is ready, and the listener covers any later
        // readiness transition so the timestamp always lands on the new track.
        if (startAtSeconds > 0.0) {
            exo.seekTo((startAtSeconds * 1000).toLong())
        }

        if (autoplay) {
            reporter.start(item, position = 0.0, previousPosition = previousPosition)
            exo.play()
        } else {
            // Restore must leave playback paused, even if the player was
            // previously in a playWhenReady state.
            exo.pause()
        }

        publishMetadata(item)
        startForegroundNotification(playing = autoplay)
    }

    private fun persistSnapshotPosition() {
        if (pendingRestorePositionMs != null) return
        val item = PlayerController.currentItem ?: return
        val exo = player ?: return
        val position = exo.currentPosition / 1000.0
        if (position.isFinite() && position >= 0) {
            PlaybackSnapshotStore.savePosition(item.id, position)
        }
    }

    /** Applies the restored timestamp after the new media item is actually ready. */
    private fun applyPendingRestoreSeek() {
        val exo = player ?: return
        val positionMs = pendingRestorePositionMs ?: return
        val trackID = pendingRestoreTrackID
        pendingRestorePositionMs = null
        pendingRestoreTrackID = null
        if (trackID == null || trackID != PlayerController.currentItem?.id) return
        exo.seekTo(positionMs)
        val seconds = positionMs / 1000.0
        PlayerController.setPosition(seconds)
        PlaybackSnapshotStore.savePosition(trackID, seconds)
    }

    private fun advanceAfterCompletion() {
        if (PlayerController.hasNext) {
            jump(by = 1)
        } else {
            val exo = player ?: return
            reporter.stop(position = PlayerController.duration.value)
            exo.pause()
            seek(0.0)
            PlaybackSnapshotStore.clear()
        }
    }

    private fun client(): JellyfinClient? =
        SessionStore.init(applicationContext).client()?.also { reporter.configure(it) }

    // MARK: - Media session metadata and notification

    private fun publishMetadata(item: MediaItem) {
        val session = mediaSession ?: return
        session.setMetadata(buildMetadata(item))
        updatePlaybackState()
        loadArtwork(item)
    }

    private fun buildMetadata(item: MediaItem): MediaMetadataCompat =
        MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, item.name)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, item.artistLine ?: "Unknown artist")
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, item.album ?: "")
            .putLong(
                MediaMetadataCompat.METADATA_KEY_DURATION,
                (item.duration * 1000).toLong()
            )
            .apply {
                artworkBitmap?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it) }
            }
            .build()

    private val artworkLoads = mutableSetOf<String>()

    private fun loadArtwork(item: MediaItem) {
        if (!artworkLoads.add(item.id)) return
        val client = SessionStore.init(applicationContext).client()
        scope.launch {
            val bitmap = runCatching {
                val url = client?.imageURL(item.artworkItemID, 512)
                    ?: throw IllegalStateException("no client")
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.doInput = true
                connection.inputStream.use { input ->
                    BitmapFactory.decodeStream(input)
                }
            }.getOrNull()
            artworkLoads.remove(item.id)
            if (bitmap != null) {
                withContext(Dispatchers.Main) {
                    if (PlayerController.currentItem?.id != item.id) return@withContext
                    artworkBitmap = bitmap
                    mediaSession?.setMetadata(buildMetadata(item))
                    buildNotification().let { notification ->
                        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                            .notify(NOTIFICATION_ID, notification)
                    }
                }
            }
        }
    }

    private fun updatePlaybackState() {
        val session = mediaSession ?: return
        val exo = player
        val stateBuilder = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_PLAY_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_SEEK_TO
            )
            .setState(
                if (PlayerController.isPlaying.value) PlaybackStateCompat.STATE_PLAYING
                else PlaybackStateCompat.STATE_PAUSED,
                (PlayerController.position.value * 1000).toLong(),
                1.0f
            )
        if (exo != null) {
            stateBuilder.setBufferedPosition(
                (PlayerController.position.value + exo.bufferedPosition / 1000.0).toLong() * 1000
            )
        }
        session.setPlaybackState(stateBuilder.build())
        PlayerController.currentItem?.let {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun startForegroundNotification(playing: Boolean) {
        startForeground(
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= 29)
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            else 0
        )
    }

    private fun buildNotification(): Notification {
        val item = PlayerController.currentItem
        val playing = PlayerController.isPlaying.value
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(item?.name ?: "Meteora Music")
            .setContentText(item?.artistAlbumLine ?: "Your Jellyfin library")
            .setContentIntent(contentIntent())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(playing)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .addAction(
                NotificationCompat.Action(
                    android.R.drawable.ic_media_previous,
                    "Previous",
                    actionIntent(ACTION_PREVIOUS)
                )
            )
        if (playing) {
            builder.addAction(
                NotificationCompat.Action(
                    android.R.drawable.ic_media_pause,
                    "Pause",
                    actionIntent(ACTION_PAUSE)
                )
            )
        } else {
            builder.addAction(
                NotificationCompat.Action(
                    android.R.drawable.ic_media_play,
                    "Play",
                    actionIntent(ACTION_PLAY)
                )
            )
        }
        builder.addAction(
            NotificationCompat.Action(
                android.R.drawable.ic_media_next,
                "Next",
                actionIntent(ACTION_NEXT)
            )
        )
        artworkBitmap?.let { builder.setLargeIcon(it) }
        return builder.build()
    }

    private fun actionIntent(action: String): PendingIntent {
        val intent = Intent(this, PlayerService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Now playing controls"
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "meteora.playback"
        private const val NOTIFICATION_ID = 200

        private const val ACTION_PREVIOUS = "com.thomaswiebe.jellytune.PREVIOUS"
        private const val ACTION_PLAY = "com.thomaswiebe.jellytune.PLAY"
        private const val ACTION_PAUSE = "com.thomaswiebe.jellytune.PAUSE"
        private const val ACTION_NEXT = "com.thomaswiebe.jellytune.NEXT"
    }
}
