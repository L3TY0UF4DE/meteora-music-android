package com.thomaswiebe.jellytune.player

import android.content.Context
import android.content.SharedPreferences
import com.thomaswiebe.jellytune.core.SessionStore
import com.thomaswiebe.jellytune.data.MediaItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists the last playback queue so a process kill does not lose it.
 *
 * The queue/index JSON is only rewritten when the queue or index changes. While
 * playback runs, [savePosition] rewrites a tiny position JSON instead. Both
 * writes use SharedPreferences.apply so memory is updated immediately; a
 * sudden kill can lose at most the last position interval.
 */
object PlaybackSnapshotStore {
    private const val PREFS = "meteora.playback"
    private const val KEY_QUEUE = "queueSnapshot"
    private const val KEY_POSITION = "positionSnapshot"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    private var appContext: Context? = null

    private val _restorable = MutableStateFlow<PlaybackSnapshot?>(null)

    /** The validated snapshot the Home restore card observes. */
    val restorable: StateFlow<PlaybackSnapshot?> = _restorable.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        revalidate()
    }

    private fun prefs(): SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Cheap existence check used when playback resumes after a queue ended. */
    fun hasQueueSnapshot(): Boolean = prefs()?.contains(KEY_QUEUE) == true

    /**
     * Called when the queue or current index changes. Writes the new queue JSON
     * and a matching position record in one edit. [positionSeconds] defaults to
     * 0 for new tracks; queue-only edits pass the current position.
     */
    fun saveQueue(queue: List<MediaItem>, index: Int, positionSeconds: Double = 0.0) {
        val context = appContext ?: return
        if (queue.isEmpty() || index !in queue.indices) {
            clear(context)
            return
        }

        val item = queue[index]
        val now = System.currentTimeMillis()
        val session = SessionStore.instance?.session?.value
        val queueSnapshot = SavedQueueSnapshot(
            queue = queue,
            index = index,
            savedAtMillis = now,
            userID = session?.userID,
            serverURL = session?.serverURL
        )
        val positionSnapshot = SavedPositionSnapshot(
            trackID = item.id,
            positionSeconds = PlaybackSnapshotValidation.clampPosition(positionSeconds, item),
            savedAtMillis = now
        )

        val queueJson = runCatching { json.encodeToString(queueSnapshot) }.getOrNull() ?: return
        val positionJson =
            runCatching { json.encodeToString(positionSnapshot) }.getOrNull() ?: return

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUEUE, queueJson)
            .putString(KEY_POSITION, positionJson)
            .apply()

        _restorable.value = PlaybackSnapshot(
            queue = queue,
            index = index,
            positionSeconds = positionSnapshot.positionSeconds,
            savedAtMillis = now,
            userID = session?.userID,
            serverURL = session?.serverURL
        )
    }

    /**
     * Rewrites only the small position record. This is the hot path used by the
     * playback ticker. It does nothing after the snapshot has been invalidated
     * (queue ended, explicit stop, sign out), so a late tick can't resurrect it.
     */
    fun savePosition(trackID: String, positionSeconds: Double) {
        if (!positionSeconds.isFinite() || positionSeconds < 0.0) return
        val prefs = prefs() ?: return
        if (!prefs.contains(KEY_QUEUE)) return

        val encoded = runCatching {
            json.encodeToString(
                SavedPositionSnapshot(
                    trackID = trackID,
                    positionSeconds = positionSeconds,
                    savedAtMillis = System.currentTimeMillis()
                )
            )
        }.getOrNull() ?: return

        prefs.edit().putString(KEY_POSITION, encoded).apply()
    }

    /**
     * Re-reads and validates the stored snapshot. An unusable/outdated record is
     * cleared quietly. Returns the snapshot when it is still restorable.
     */
    fun revalidate(): PlaybackSnapshot? {
        if (appContext == null) return null
        val prefs = prefs() ?: return null

        val queueJson = prefs.getString(KEY_QUEUE, null)
        if (queueJson == null) {
            if (prefs.contains(KEY_POSITION)) {
                prefs.edit().remove(KEY_POSITION).apply()
            }
            _restorable.value = null
            return null
        }

        val queueSnapshot = runCatching {
            json.decodeFromString<SavedQueueSnapshot>(queueJson)
        }.getOrNull()
        val positionSnapshot = prefs.getString(KEY_POSITION, null)?.let { raw ->
            runCatching { json.decodeFromString<SavedPositionSnapshot>(raw) }.getOrNull()
        }
        val session = SessionStore.instance?.session?.value
        val snapshot = queueSnapshot?.let {
            PlaybackSnapshotValidation.resolve(
                queue = it,
                position = positionSnapshot,
                nowMillis = System.currentTimeMillis(),
                currentUserID = session?.userID,
                currentServerURL = session?.serverURL
            )
        }

        if (snapshot == null) {
            prefs.edit().remove(KEY_QUEUE).remove(KEY_POSITION).apply()
            _restorable.value = null
            return null
        }

        _restorable.value = snapshot
        return snapshot
    }

    fun clear(context: Context? = null) {
        _restorable.value = null
        val target = context?.applicationContext ?: appContext ?: return
        target.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_QUEUE)
            .remove(KEY_POSITION)
            .apply()
    }
}
