package com.qurani.app

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data object Saved : Screen
    data object Sections : Screen
    data object AyahList : Screen
    data class BucketList(val bucket: Bucket) : Screen
    data object Player : Screen
    data object Settings : Screen
    data object GapChoice : Screen
}

class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    private companion object {
        const val NETWORK_ERROR = "تحقق من الإنترنت"
        const val FADE_MS = 2000L
        const val PREVIEW_AYAHS = 3
        const val PREF_SAVED = "saved"
        const val PREF_GAP_ENABLED = "gap_enabled"
        const val PREF_GAP_QUARTER = "gap_quarter"
    }

    val repo = QuranRepository(app)
    private val prefs = app.getSharedPreferences("qurani", Context.MODE_PRIVATE)

    var screen by mutableStateOf<Screen>(Screen.Home)
        private set

    // Player state (public, observed by UI)
    var sourceTitle by mutableStateOf("")
        private set
    var title by mutableStateOf("")
        private set
    var ayahs by mutableStateOf<List<Ayah>>(emptyList())
        private set
    var index by mutableStateOf(0)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var inGap by mutableStateOf(false)
        private set
    var speed by mutableStateOf(1f)
        private set
    var readAlong by mutableStateOf(true)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var previewingKey by mutableStateOf<String?>(null)
        private set

    // Settings: pause between ayahs.
    var gapEnabled by mutableStateOf(prefs.getBoolean(PREF_GAP_ENABLED, true))
        private set
    var gapQuarter by mutableStateOf(prefs.getBoolean(PREF_GAP_QUARTER, false))
        private set

    val gapSummary: String
        get() = when {
            !gapEnabled -> "موقوفة"
            gapQuarter -> "مدة الآية + ربع مدتها كفترة توقف بين الآيات للتكرار خلف القارئ"
            else -> "مدة الآية + نصف مدتها كفترة توقف بين الآيات للتكرار خلف القارئ"
        }

    // Saved items, in the order they were added.
    var savedKeys by mutableStateOf(loadSaved())
        private set

    // Current source: either a surah (currentSurah != null) or an Ayah item.
    private var currentSurah: Int? = null
    private var currentItemId: String? = null
    private var playerBack: Screen = Screen.Sections
    private var resumeOnForeground = false

    private val player: ExoPlayer = ExoPlayer.Builder(app).build()
    private val previewPlayer: ExoPlayer = ExoPlayer.Builder(app).build()

    private var gapJob: Job? = null
    private var previewLimitJob: Job? = null

    // Main playback state saved while a preview plays.
    private var previewPausedMain = false
    private var previewMainInGap = false

    private var ayahPlayedMs = 0L
    private var playStartAt = 0L

    private val labelAssets: Set<String> by lazy {
        try {
            app.assets.list("labels")?.toSet() ?: emptySet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        player.setAudioAttributes(attrs, true)
        previewPlayer.setAudioAttributes(attrs, true)

        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) onAyahEnded()
            }

            override fun onPlayerError(error: PlaybackException) {
                gapJob?.cancel()
                gapJob = null
                inGap = false
                isPlaying = false
                errorMessage = NETWORK_ERROR
            }
        })

        previewPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) finishPreview(resume = true)
            }

            override fun onPlayerError(error: PlaybackException) {
                finishPreview(resume = true)
                errorMessage = NETWORK_ERROR
            }
        })
    }

    override fun onCleared() {
        gapJob?.cancel()
        previewLimitJob?.cancel()
        player.release()
        previewPlayer.release()
        super.onCleared()
    }

    // ---------- Navigation ----------

    fun openSaved() {
        screen = Screen.Saved
    }

    fun openSections() {
        screen = Screen.Sections
    }

    fun openAyahList() {
        screen = Screen.AyahList
    }

    fun openBucket(bucket: Bucket) {
        screen = Screen.BucketList(bucket)
    }

    fun openSettings() {
        screen = Screen.Settings
    }

    fun openGapChoice() {
        screen = Screen.GapChoice
    }

    fun navigateBack() {
        when (screen) {
            Screen.Player -> leavePlayer()
            Screen.GapChoice -> screen = Screen.Settings
            Screen.Settings, Screen.Saved, Screen.Sections -> screen = Screen.Home
            Screen.AyahList, is Screen.BucketList -> screen = Screen.Sections
            Screen.Home -> Unit
        }
    }

    fun leavePlayer() {
        finishPreview(resume = false)
        if (readAlong) {
            stopInternal()
            clearSource()
        }
        screen = playerBack
    }

    // ---------- Settings ----------

    fun updateGapEnabled(value: Boolean) {
        gapEnabled = value
        prefs.edit().putBoolean(PREF_GAP_ENABLED, value).apply()
    }

    fun updateGapQuarter(value: Boolean) {
        gapQuarter = value
        prefs.edit().putBoolean(PREF_GAP_QUARTER, value).apply()
    }

    // ---------- Saved items ----------

    private fun loadSaved(): List<String> =
        prefs.getString(PREF_SAVED, "")
            ?.split("|")
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

    fun isSaved(key: String): Boolean = key in savedKeys

    fun toggleSaved(key: String) {
        savedKeys = if (key in savedKeys) savedKeys - key else savedKeys + key
        prefs.edit().putString(PREF_SAVED, savedKeys.joinToString("|")).apply()
    }

    fun currentKey(): String? =
        currentSurah?.let { "s:$it" } ?: currentItemId?.let { "a:$it" }

    fun currentSaved(): Boolean = currentKey()?.let { isSaved(it) } ?: false

    fun toggleCurrentSaved() {
        currentKey()?.let { toggleSaved(it) }
    }

    // ---------- Opening items ----------

    fun openSurah(s: Surah) {
        finishPreview(resume = false)
        val same = currentSurah == s.surah && currentItemId == null
        if (same && (isPlaying || inGap)) {
            // Background audio for this surah is still active: just return to it.
            playerBack = screen
            screen = Screen.Player
            return
        }
        playerBack = screen
        currentSurah = s.surah
        currentItemId = null
        sourceTitle = s.name
        ayahs = s.ayahs
        val saved = prefs.getInt(posKey(s.surah), 0).coerceIn(0, s.ayahs.lastIndex)
        loadAyah(saved, play = true)
        screen = Screen.Player
    }

    fun openAyahItem(item: AyahItem) {
        finishPreview(resume = false)
        playerBack = screen
        currentSurah = null
        currentItemId = item.id
        sourceTitle = item.title
        ayahs = item.ayahs
        loadAyah(0, play = true)
        screen = Screen.Player
    }

    private fun clearSource() {
        currentSurah = null
        currentItemId = null
        sourceTitle = ""
        title = ""
        ayahs = emptyList()
        index = 0
    }

    private fun stopInternal() {
        gapJob?.cancel()
        gapJob = null
        inGap = false
        isPlaying = false
        player.stop()
    }

    private fun posKey(surah: Int): String = "pos_$surah"

    // ---------- Leaving the app ----------

    // Called when the app goes to the background or the screen turns off.
    fun onAppBackground() {
        val inPlayer = screen == Screen.Player
        if (inPlayer && readAlong && (isPlaying || inGap)) {
            stopInternal()
            resumeOnForeground = true
        }
    }

    // Called when the app comes back to the foreground.
    fun onAppForeground() {
        if (!resumeOnForeground) return
        resumeOnForeground = false
        if (screen == Screen.Player && ayahs.isNotEmpty()) {
            loadAyah(index, play = true)
        }
    }

    // ---------- Core playback ----------

    private fun mediaItem(a: Ayah): MediaItem {
        val builder = MediaItem.Builder().setUri(a.audio)
        if (a.hasClip) {
            builder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(a.clipStartMs)
                    .setEndPositionMs(a.clipEndMs)
                    .build()
            )
        }
        return builder.build()
    }

    private fun loadAyah(i: Int, play: Boolean) {
        if (i !in ayahs.indices) return
        gapJob?.cancel()
        gapJob = null
        inGap = false
        errorMessage = null
        index = i
        val surah = currentSurah
        if (surah != null) savePosition(surah, i, play)
        val base = sourceTitle
        title = if (surah != null) "$base آ ${toArabic(i + 1)}" else base
        ayahPlayedMs = 0L
        playStartAt = SystemClock.elapsedRealtime()
        player.setMediaItem(mediaItem(ayahs[i]))
        player.prepare()
        if (play) {
            player.play()
            isPlaying = true
        } else {
            player.pause()
            isPlaying = false
        }
    }

    private fun savePosition(surah: Int, i: Int, started: Boolean) {
        // When the last ayah starts playing, the surah counts as complete:
        // the saved position goes back to the first ayah.
        val value = if (started && i == ayahs.lastIndex) 0 else i
        prefs.edit().putInt(posKey(surah), value).apply()
    }

    private fun clockPause() {
        ayahPlayedMs += SystemClock.elapsedRealtime() - playStartAt
    }

    private fun clockResume() {
        playStartAt = SystemClock.elapsedRealtime()
    }

    private fun onAyahEnded() {
        val played = ayahPlayedMs + (SystemClock.elapsedRealtime() - playStartAt)
        ayahPlayedMs = played
        if (readAlong && gapEnabled) {
            inGap = true
            isPlaying = true
            val gapMs = (if (gapQuarter) played * 5 / 4 else played * 3 / 2).coerceAtLeast(300L)
            gapJob?.cancel()
            gapJob = viewModelScope.launch {
                delay(gapMs)
                gapJob = null
                inGap = false
                advanceAfterEnd()
            }
        } else {
            advanceAfterEnd()
        }
    }

    private fun advanceAfterEnd() {
        if (index < ayahs.lastIndex) {
            loadAyah(index + 1, play = true)
        } else {
            gapJob?.cancel()
            gapJob = null
            inGap = false
            isPlaying = false
        }
    }

    fun togglePlay() {
        if (ayahs.isEmpty()) return
        if (inGap) {
            // Stop during the pause after an ayah.
            gapJob?.cancel()
            gapJob = null
            inGap = false
            isPlaying = false
            return
        }
        if (isPlaying) {
            player.pause()
            clockPause()
            isPlaying = false
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                if (index < ayahs.lastIndex) {
                    loadAyah(index + 1, play = true)
                } else {
                    loadAyah(0, play = true)
                }
            } else {
                errorMessage = null
                clockResume()
                player.play()
                isPlaying = true
            }
        }
    }

    fun goNext() {
        if (index >= ayahs.lastIndex) return
        val active = isPlaying || inGap
        loadAyah(index + 1, play = active)
    }

    fun goPrev() {
        if (index <= 0) return
        val active = isPlaying || inGap
        loadAyah(index - 1, play = active)
    }

    fun toggleSpeed() {
        speed = if (speed > 0.99f) 0.75f else 1f
        player.setPlaybackParameters(PlaybackParameters(speed))
    }

    fun toggleReadAlong() {
        readAlong = !readAlong
        if (!readAlong && inGap) {
            // Switching it off during the pause continues playback at once.
            gapJob?.cancel()
            gapJob = null
            inGap = false
            advanceAfterEnd()
        }
    }

    fun dismissError() {
        errorMessage = null
    }

    // ---------- Preview (list recognition clips) ----------

    fun togglePreviewSurah(s: Surah) {
        val key = "s:${s.surah}"
        if (previewingKey == key) {
            finishPreview(resume = true)
            return
        }
        val clips = mutableListOf<MediaItem>()
        addLabel(clips, "labels/surah_${s.surah}.mp3")
        s.ayahs.take(PREVIEW_AYAHS).forEach { clips.add(mediaItem(it)) }
        startPreview(key, clips, limitMs = null)
    }

    fun togglePreviewAyahItem(item: AyahItem) {
        val key = "a:${item.id}"
        if (previewingKey == key) {
            finishPreview(resume = true)
            return
        }
        val clips = mutableListOf<MediaItem>()
        addLabel(clips, "labels/${item.id}.mp3")
        addLabel(clips, "labels/istiadha.mp3")
        item.ayahs.forEach { clips.add(mediaItem(it)) }
        startPreview(key, clips, limitMs = item.previewSeconds * 1000L)
    }

    private fun addLabel(out: MutableList<MediaItem>, assetPath: String) {
        val name = assetPath.removePrefix("labels/")
        if (labelAssets.contains(name)) {
            out.add(MediaItem.fromUri("asset:///$assetPath"))
        }
    }

    private fun startPreview(key: String, clips: List<MediaItem>, limitMs: Long?) {
        if (clips.isEmpty()) return
        if (previewingKey == null) {
            previewMainInGap = inGap
            previewPausedMain = isPlaying || inGap
            if (inGap) {
                gapJob?.cancel()
                gapJob = null
                inGap = false
            } else if (isPlaying) {
                player.pause()
                clockPause()
            }
            isPlaying = false
        } else {
            previewLimitJob?.cancel()
            previewLimitJob = null
        }
        previewPlayer.stop()
        previewPlayer.volume = 1f
        errorMessage = null
        previewingKey = key
        previewPlayer.setMediaItems(clips)
        previewPlayer.prepare()
        previewPlayer.play()
        if (limitMs != null) {
            previewLimitJob = viewModelScope.launch {
                val start = SystemClock.elapsedRealtime()
                while (previewingKey == key) {
                    val remaining = limitMs - (SystemClock.elapsedRealtime() - start)
                    if (remaining <= 0L) {
                        finishPreview(resume = true)
                        break
                    }
                    previewPlayer.volume = if (remaining < FADE_MS) {
                        (remaining.toFloat() / FADE_MS).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    delay(50)
                }
            }
        }
    }

    private fun finishPreview(resume: Boolean) {
        previewLimitJob?.cancel()
        previewLimitJob = null
        val wasPreviewing = previewingKey != null
        previewingKey = null
        previewPlayer.stop()
        previewPlayer.volume = 1f
        if (wasPreviewing && resume && previewPausedMain) {
            if (previewMainInGap) {
                advanceAfterEnd()
            } else {
                clockResume()
                player.play()
                isPlaying = true
            }
        }
        previewPausedMain = false
        previewMainInGap = false
    }
}
