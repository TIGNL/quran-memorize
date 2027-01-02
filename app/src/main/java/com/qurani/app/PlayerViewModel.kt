package com.qurani.app

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

sealed interface Screen {
    data object Home : Screen
    data object Saved : Screen
    data object Sections : Screen
    data object AyahList : Screen
    data class BucketList(val bucket: Bucket) : Screen
    data object Player : Screen
    data object Settings : Screen
    data object GapChoice : Screen
    data object DisplayMode : Screen
    data object Downloads : Screen
    data object Done : Screen
}

data class DownloadState(
    val downloaded: Boolean = false,
    val progress: Int = -1,
    val sizeBytes: Long = 0L,
    val failed: Boolean = false,
) {
    val downloading: Boolean get() = progress in 0..99 && !downloaded
}

class PlayerViewModel(app: Application) : AndroidViewModel(app) {
    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2
        const val THEME_MIXED = 3
        private const val NETWORK_ERROR = "تحقق من الإنترنت"
        const val FADE_MS = 2000L
        const val PREVIEW_PIECES = 2
        const val PREF_SAVED = "saved"
        const val PREF_DONE = "done"
        const val PREF_GAP_MODE = "gap_mode"
        private const val PREF_THEME = "theme_mode"
        const val GAP_AYAH = 0
        const val GAP_AYAH_MINUS_QUARTER = 1
        const val GAP_AYAH_PLUS_QUARTER = 2
        const val AYAH_LEAD_MS = 80L
        const val AYAH_TAIL_MS = 250L
        const val AYAH_END_TAIL_MS = 400L
        const val WORD_POLL_MS = 50L
    }

    private val prefs = app.getSharedPreferences("qurani", Context.MODE_PRIVATE)
    val repo = QuranRepository(app)

    var screen by mutableStateOf<Screen>(Screen.Home)
        private set

    // Player state (public, observed by UI)
    var sourceTitle by mutableStateOf("")
        private set
    var title by mutableStateOf("")
        private set
    var ayahs by mutableStateOf<List<Ayah>>(emptyList())
        private set
    // Index in ayahs; -1 shows the basmala before the first ayah of a surah.
    var index by mutableStateOf(0)
        private set
    // Highlighted word in the current ayah (-1 = none).
    var wordIndex by mutableStateOf(-1)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var inGap by mutableStateOf(false)
        private set
    var speed by mutableStateOf(1f)
        private set
    var readAlong by mutableStateOf(true)
        private set
    // Loop the current ayah after it ends.
    var repeatAyah by mutableStateOf(false)
        private set
    // After the last piece of a source, continue with the next source in the list.
    var sequential by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var previewingKey by mutableStateOf<String?>(null)
        private set

    // Settings: pause between ayahs.
    var gapMode by mutableStateOf(prefs.getInt(PREF_GAP_MODE, GAP_AYAH))
        private set

    // Settings: display mode (follow system, white, dark, mixed).
    var themeMode by mutableStateOf(prefs.getInt(PREF_THEME, THEME_SYSTEM))
        private set

    val themeSummary: String
        get() = when (themeMode) {
            THEME_LIGHT -> "أبيض"
            THEME_DARK -> "داكن"
            THEME_MIXED -> "مختلط"
            else -> "حسب النظام"
        }

    val gapSummary: String
        get() = when (gapMode) {
            GAP_AYAH_MINUS_QUARTER -> "مدة الآية إلا ربعها كفترة توقف بين الآيات للتكرار خلف القارئ"
            GAP_AYAH_PLUS_QUARTER -> "مدة الآية و ربعها كفترة توقف بين الآيات للتكرار خلف القارئ"
            else -> "مدة الآية كفترة توقف بين الآيات للتكرار خلف القارئ"
        }

    // Downloads (surah number -> state).
    var downloads by mutableStateOf<Map<Int, DownloadState>>(emptyMap())
        private set

    val totalDownloadedBytes: Long
        get() = downloads.values.filter { it.downloaded }.sumOf { it.sizeBytes }

    // Saved items, in the order they were added.
    var savedKeys by mutableStateOf(loadSaved())
        private set

    // Done (memorized) items, in the order they were added.
    var doneKeys by mutableStateOf(loadDone())
        private set

    // Current source: either a surah (currentSurah != null) or an Ayah item.
    // State, so the card pagers see a change of source even when the current
    // piece stays the basmala (-1 in both sources).
    private var currentSurah by mutableStateOf<Int?>(null)
    private var currentSurahAudio: String? = null
    private var currentItemId by mutableStateOf<String?>(null)
    private var playerBack: Screen = Screen.Sections

    private val player: ExoPlayer = ExoPlayer.Builder(app).build()
    private val previewPlayer: ExoPlayer = ExoPlayer.Builder(app).build()

    private var gapJob: Job? = null
    private var gapRemainingMs = 0L
    private var gapEndAt = 0L
    private var previewLimitJob: Job? = null
    private var wordJob: Job? = null
    private var currentClipStartMs = 0L

    // Main playback state saved while a preview plays.
    private var previewPausedMain = false
    private var previewMainInGap = false

    private var ayahPlayedMs = 0L
    private var playStartAt = 0L

    // Download helpers.
    private val audioDir: File = File(app.filesDir, "audio").apply { mkdirs() }
    private val downloadJobs = mutableMapOf<Int, Job>()
    private var downloadAllJob: Job? = null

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
                gapRemainingMs = 0L
                gapEndAt = 0L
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

        refreshDownloads()

        // Keep the notification in step with the player.
        PlaybackService.vm = this
        player.setWakeMode(C.WAKE_MODE_NETWORK)
        viewModelScope.launch {
            snapshotFlow { listOf(sourceTitle, isPlaying, ayahs.isNotEmpty(), themeMode) }
                .collect { PlaybackService.sync(app) }
        }
    }

    override fun onCleared() {
        PlaybackService.vm = null
        PlaybackService.sync(getApplication())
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

    fun openDisplayMode() {
        screen = Screen.DisplayMode
    }

    fun openDownloads() {
        screen = Screen.Downloads
    }

    fun openDone() {
        screen = Screen.Done
    }

    fun goHome() {
        screen = Screen.Home
    }

    // Home button inside the player: leave the player the same way as back, then go home.
    fun homeFromPlayer() {
        leavePlayer()
        screen = Screen.Home
    }

    fun navigateBack() {
        when (screen) {
            Screen.Player -> leavePlayer()
            Screen.GapChoice, Screen.DisplayMode, Screen.Downloads -> screen = Screen.Settings
            Screen.Settings, Screen.Saved, Screen.Done, Screen.Sections -> screen = Screen.Home
            Screen.AyahList, is Screen.BucketList -> screen = Screen.Sections
            Screen.Home -> Unit
        }
    }

    fun leavePlayer() {
        finishPreview(resume = false)
        // A swipe cut off by leaving the player must not leave playback paused.
        releaseSwipe()
        screen = playerBack
    }

    // ---------- Settings ----------

    fun updateGapMode(mode: Int) {
        gapMode = mode
        prefs.edit().putInt(PREF_GAP_MODE, mode).apply()
    }

    fun updateThemeMode(mode: Int) {
        themeMode = mode
        prefs.edit().putInt(PREF_THEME, mode).apply()
    }

    // ---------- Downloads ----------

    private fun audioFile(surah: Int): File =
        File(audioDir, "surah_${surah}_${repo.active.id}.mp3")

    private fun partFile(surah: Int): File =
        File(audioDir, audioFile(surah).name.removeSuffix(".mp3") + ".part")

    private fun refreshDownloads() {
        val map = mutableMapOf<Int, DownloadState>()
        for (s in repo.surahs) {
            val f = audioFile(s.surah)
            if (f.exists() && f.length() > 0) {
                map[s.surah] = DownloadState(downloaded = true, sizeBytes = f.length())
            }
        }
        downloads = map
    }

    private fun setDownload(surah: Int, state: DownloadState) {
        downloads = downloads + (surah to state)
    }

    fun downloadSurah(surah: Int) {
        if (downloadJobs[surah]?.isActive == true) return
        if (audioFile(surah).exists()) return
        downloadJobs[surah] = viewModelScope.launch { downloadOne(surah) }
    }

    fun downloadAll() {
        if (downloadAllJob?.isActive == true) return
        downloadAllJob = viewModelScope.launch {
            for (s in repo.surahs) {
                if (audioFile(s.surah).exists()) continue
                downloadOne(s.surah)
            }
        }
    }

    private suspend fun downloadOne(surah: Int) {
        val s = repo.surah(surah) ?: return
        setDownload(surah, DownloadState(progress = 0))
        val tmp = partFile(surah)
        try {
            val size = withContext(Dispatchers.IO) {
                val conn = URL(s.audio).openConnection() as HttpURLConnection
                try {
                    conn.connectTimeout = 15000
                    conn.readTimeout = 30000
                    conn.connect()
                    if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
                    val total = conn.contentLengthLong
                    conn.inputStream.use { input ->
                        tmp.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var done = 0L
                            var lastPct = -1
                            while (true) {
                                val r = input.read(buf)
                                if (r < 0) break
                                out.write(buf, 0, r)
                                done += r
                                if (total > 0) {
                                    val pct = ((done * 100) / total).toInt().coerceIn(0, 100)
                                    if (pct / 2 != lastPct / 2) {
                                        lastPct = pct
                                        setDownload(surah, DownloadState(progress = pct))
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                if (tmp.length() < 1000) throw IllegalStateException("empty file")
                val dest = audioFile(surah)
                if (dest.exists()) dest.delete()
                if (!tmp.renameTo(dest)) throw IllegalStateException("rename failed")
                dest.length()
            }
            setDownload(surah, DownloadState(downloaded = true, sizeBytes = size))
        } catch (e: CancellationException) {
            tmp.delete()
            setDownload(surah, DownloadState())
        } catch (e: Exception) {
            tmp.delete()
            setDownload(surah, DownloadState(failed = true))
            errorMessage = "تعذر تنزيل السورة، تحقق من الإنترنت"
        } finally {
            downloadJobs.remove(surah)
        }
    }

    fun deleteSurah(surah: Int) {
        downloadJobs.remove(surah)?.cancel()
        audioFile(surah).delete()
        partFile(surah).delete()
        setDownload(surah, DownloadState())
    }

    fun deleteAll() {
        downloadAllJob?.cancel()
        downloadAllJob = null
        downloadJobs.values.forEach { it.cancel() }
        downloadJobs.clear()
        for (s in repo.surahs) {
            audioFile(s.surah).delete()
            partFile(s.surah).delete()
        }
        downloads = emptyMap()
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

    fun currentDone(): Boolean = currentKey()?.let { isDone(it) } ?: false

    fun toggleCurrentDone() {
        val key = currentKey() ?: return
        if (isDone(key)) removeDone(key) else addDone(key)
    }

    // ---------- Done items ----------

    private fun loadDone(): List<String> =
        prefs.getString(PREF_DONE, "")
            ?.split("|")
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

    fun isDone(key: String): Boolean = key in doneKeys

    fun addDone(key: String) {
        if (key in doneKeys) return
        doneKeys = doneKeys + key
        prefs.edit().putString(PREF_DONE, doneKeys.joinToString("|")).apply()
    }

    fun removeDone(key: String) {
        doneKeys = doneKeys - key
        prefs.edit().putString(PREF_DONE, doneKeys.joinToString("|")).apply()
    }

    // ---------- Opening items ----------

    fun openSurah(s: Surah) {
        val same = currentSurah == s.surah && currentItemId == null
        if (same) {
            // The same surah is still loaded: return to it where it stopped,
            // and let a preview hand the audio back to it.
            finishPreview(resume = true)
            playerBack = screen
            screen = Screen.Player
            return
        }
        finishPreview(resume = false)
        playerBack = screen
        currentSurah = s.surah
        currentSurahAudio = s.audio
        currentItemId = null
        sourceTitle = s.name
        ayahs = s.ayahs
        val start = if (basmalaForCurrent() != null) -1 else 0
        loadAyah(start, play = true)
        screen = Screen.Player
    }

    fun openAyahItem(item: AyahItem) {
        val same = currentSurah == null && currentItemId == item.id
        if (same) {
            // The same item is still loaded: return to it where it stopped.
            finishPreview(resume = true)
            playerBack = screen
            screen = Screen.Player
            return
        }
        finishPreview(resume = false)
        playerBack = screen
        currentSurah = null
        currentSurahAudio = null
        currentItemId = item.id
        sourceTitle = item.title
        ayahs = item.ayahs
        loadAyah(0, play = true)
        screen = Screen.Player
    }

    private fun clearSource() {
        stopWordTracking(clear = true)
        currentSurah = null
        currentSurahAudio = null
        currentItemId = null
        sourceTitle = ""
        title = ""
        ayahs = emptyList()
        index = 0
    }

    private fun stopInternal() {
        gapJob?.cancel()
        gapJob = null
        gapRemainingMs = 0L
        gapEndAt = 0L
        inGap = false
        isPlaying = false
        heldPlaying = false
        swiping = false
        stopWordTracking(clear = true)
        player.stop()
    }

    // ---------- Notification ----------

    // Tapping the title opens the in-app player.
    fun showPlayer() {
        if (ayahs.isEmpty() || screen == Screen.Player) return
        playerBack = screen
        screen = Screen.Player
    }

    // The close button stops recitation and removes the notification.
    fun closeFromNotification() {
        finishPreview(resume = false)
        stopInternal()
        clearSource()
        if (screen == Screen.Player) screen = playerBack
    }

    // ---------- Core playback ----------

    // Basmala played before the first ayah of every surah except al-Fatiha,
    // where the basmala is ayah 1 itself.
    private fun basmalaForCurrent(): Ayah? =
        if (currentSurah != null && currentSurah != 1) repo.active.basmala else null

    // The piece to play at position i (-1 is the basmala).
    private fun unitAt(i: Int): Ayah? = when {
        i == -1 -> basmalaForCurrent()
        i in ayahs.indices -> ayahs[i]
        else -> null
    }

    fun currentAyah(): Ayah? = unitAt(index)

    // File range of one ayah: its stored clip (Kursi phrases, basmala) or the
    // ayah timing with a small lead and tail.
    private fun clipBounds(a: Ayah, prev: Ayah?, next: Ayah?): Pair<Long, Long> {
        if (a.hasClip) return a.clipStartMs to a.clipEndMs
        val start = if (prev != null && a.startMs - prev.endMs < 250) {
            a.startMs
        } else {
            (a.startMs - AYAH_LEAD_MS).coerceAtLeast(0L)
        }
        val end = if (next != null) {
            minOf(a.endMs + AYAH_TAIL_MS, next.startMs - 10)
        } else {
            a.endMs + AYAH_END_TAIL_MS
        }
        return start to end
    }

    // Every recording is one file per surah. An ayah is played by clipping the
    // file to the ayah range (or to its stored clip for the Kursi phrases).
    private fun mediaItem(
        surahNumber: Int?,
        surahAudio: String?,
        a: Ayah,
        prev: Ayah?,
        next: Ayah?,
    ): MediaItem {
        val local = surahNumber?.let { audioFile(it).takeIf { f -> f.exists() } }
        val uri = when {
            local != null -> Uri.fromFile(local).toString()
            a.audio.isNotEmpty() -> a.audio
            else -> surahAudio ?: ""
        }
        val (start, end) = clipBounds(a, prev, next)
        val builder = MediaItem.Builder().setUri(uri)
        if (end > start) {
            builder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(start)
                    .setEndPositionMs(end)
                    .build()
            )
        }
        return builder.build()
    }

    private fun loadAyah(i: Int, play: Boolean) {
        // A new piece stops any list preview so the two never sound at once.
        finishPreview(resume = false)
        val a = unitAt(i) ?: return
        swiping = false
        gapJob?.cancel()
        gapJob = null
        gapRemainingMs = 0L
        gapEndAt = 0L
        inGap = false
        errorMessage = null
        index = i
        val basmala = i == -1
        val surah = if (basmala) null else currentSurah
        val base = sourceTitle
        title = if (basmala) "$base ${a.text}" else if (surah != null) "$base آ ${a.n}" else base
        ayahPlayedMs = 0L
        playStartAt = SystemClock.elapsedRealtime()
        val prev = if (i > 0) ayahs.getOrNull(i - 1) else null
        val next = if (basmala) ayahs.getOrNull(0) else ayahs.getOrNull(i + 1)
        val (start, end) = clipBounds(a, prev, next)
        currentClipStartMs = if (end > start) start else 0L
        stopWordTracking(clear = true)
        player.setMediaItem(mediaItem(surah, currentSurahAudio, a, prev, next))
        player.prepare()
        if (play) {
            player.play()
            isPlaying = true
            startWordTracking()
        } else {
            player.pause()
            isPlaying = false
        }
    }

    // ---------- Word tracking ----------

    private fun stopWordTracking(clear: Boolean) {
        wordJob?.cancel()
        wordJob = null
        if (clear) wordIndex = -1
    }

    // Follow the player position inside the clipped ayah and find the word
    // whose time span contains it.
    private fun startWordTracking() {
        wordJob?.cancel()
        wordJob = null
        val unit = unitAt(index)
        val times = unit?.words ?: emptyList()
        if (times.isEmpty() || !isPlaying || inGap) {
            wordIndex = -1
            return
        }
        wordJob = viewModelScope.launch {
            while (isPlaying && !inGap) {
                val rawPos = player.currentPosition.coerceAtLeast(0L)
                // Bundled clips (Kursi phrases, basmala) store word times relative to the clip.
                val pos = if (unit?.hasClip == true) rawPos else currentClipStartMs + rawPos
                var wi = -1
                for (k in times.indices) {
                    if (times[k].startMs >= 0 && pos >= times[k].startMs) wi = k
                }
                if (wi != wordIndex) wordIndex = wi
                delay(WORD_POLL_MS)
            }
        }
    }

    private fun clockPause() {
        ayahPlayedMs += SystemClock.elapsedRealtime() - playStartAt
    }

    private fun clockResume() {
        playStartAt = SystemClock.elapsedRealtime()
    }

    private fun onAyahEnded() {
        // Keep the last word: the card stays on the part it reached during the pause.
        stopWordTracking(clear = false)
        val played = ayahPlayedMs + (SystemClock.elapsedRealtime() - playStartAt)
        ayahPlayedMs = played
        // No pause for repetition after the basmala.
        val noGap = index == -1 || unitAt(index)?.noGap == true
        if (readAlong && !noGap) {
            inGap = true
            isPlaying = true
            val gapMs = when (gapMode) {
                GAP_AYAH_MINUS_QUARTER -> played * 3 / 4
                GAP_AYAH_PLUS_QUARTER -> played * 5 / 4
                else -> played
            }.coerceAtLeast(300L)
            startGapTimer(gapMs)
        } else {
            gapRemainingMs = 0L
            gapEndAt = 0L
            advanceAfterEnd()
        }
    }

    private fun startGapTimer(ms: Long) {
        gapJob?.cancel()
        gapEndAt = SystemClock.elapsedRealtime() + ms
        gapJob = viewModelScope.launch {
            delay(ms)
            gapJob = null
            gapEndAt = 0L
            gapRemainingMs = 0L
            inGap = false
            advanceAfterEnd()
        }
    }

    private fun advanceAfterEnd() {
        if (index < ayahs.lastIndex) {
            if (repeatAyah) loadAyah(index, play = true) else loadAyah(index + 1, play = true)
        } else if (repeatAyah && ayahs.isNotEmpty()) {
            loadAyah(index, play = true)
        } else if (sequential && ayahs.isNotEmpty()) {
            // At the end of the list, wrap around to its first source.
            if (!stepSource(1, play = true) && !openFirstSourceInList()) restartSource()
        } else if (ayahs.isNotEmpty()) {
            // Default: loop the audio from its first piece (the basmala when there is one).
            restartSource()
        } else {
            gapJob?.cancel()
            gapJob = null
            gapRemainingMs = 0L
            gapEndAt = 0L
            inGap = false
            isPlaying = false
        }
    }

    private fun openFirstSourceInList(): Boolean {
        if (currentSurah != null) {
            val first = repo.surahs.firstOrNull() ?: return false
            openSurahInPlayer(first, play = true)
            return true
        }
        if (currentItemId != null) {
            val first = repo.ayahItems.firstOrNull() ?: return false
            openAyahItemInPlayer(first, play = true)
            return true
        }
        return false
    }

    // Play the source again from its first piece (the basmala when there is one).
    fun restartSource() {
        val start = if (basmalaForCurrent() != null) -1 else 0
        loadAyah(start, play = true)
    }

    fun togglePlay() {
        if (ayahs.isEmpty()) return
        // A list preview plays over the main source: stop it before touching playback.
        if (previewingKey != null) {
            finishPreview(resume = true)
            if (isPlaying || inGap) return
        }
        if (inGap) {
            // Pause during the pause after an ayah: keep the remaining time.
            val remaining = (gapEndAt - SystemClock.elapsedRealtime()).coerceAtLeast(1L)
            gapJob?.cancel()
            gapJob = null
            gapEndAt = 0L
            inGap = false
            isPlaying = false
            gapRemainingMs = remaining
            return
        }
        if (isPlaying) {
            player.pause()
            clockPause()
            isPlaying = false
            stopWordTracking(clear = false)
        } else if (gapRemainingMs > 0L) {
            // Resume the paused gap for its remaining time, then continue normally.
            val remaining = gapRemainingMs
            gapRemainingMs = 0L
            errorMessage = null
            inGap = true
            isPlaying = true
            startGapTimer(remaining)
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                restartSource()
            } else if (player.playbackState == Player.STATE_IDLE) {
                // After a playback error the player is idle: reload the current piece.
                loadAyah(index, play = true)
            } else {
                errorMessage = null
                clockResume()
                player.play()
                isPlaying = true
                startWordTracking()
            }
        }
    }

    // Positions used by the two card pagers: ayahs sideways, sources up and down.
    fun isSurahSource(): Boolean = currentSurah != null

    fun sourceCount(): Int = if (currentSurah != null) repo.surahs.size else repo.ayahItems.size

    fun sourcePosition(): Int = if (currentSurah != null) {
        repo.surahs.indexOfFirst { it.surah == currentSurah }
    } else {
        repo.ayahItems.indexOfFirst { it.id == currentItemId }
    }.coerceAtLeast(0)

    fun sourceFirstAyah(position: Int): Ayah? = sourceNeighbor(position - sourcePosition())

    fun openSourceAt(position: Int) {
        val step = position - sourcePosition()
        if (step == 0) return releaseSwipe()
        heldPlaying = false
        stepSource(step, play = true)
    }

    // Audio stays silent from the start of a swipe until the card settles.
    private var heldPlaying = false

    var swiping by mutableStateOf(false)
        private set

    // Audio was playing and the swipe silenced it: no resume icon on that card.
    val silencedBySwipe: Boolean get() = swiping && heldPlaying

    fun holdForSwipe() {
        swiping = true
        heldPlaying = isPlaying
        if (isPlaying) togglePlay()
    }

    // The card came back: continue only if it was playing before the swipe.
    fun releaseSwipe() {
        if (heldPlaying && !isPlaying) togglePlay()
        heldPlaying = false
        swiping = false
    }

    // Whether there is a card one step away, sideways or up and down.
    fun hasAyahCard(step: Int): Boolean = index + step in firstIndex()..ayahs.lastIndex

    fun hasSourceCard(step: Int): Boolean = sourcePosition() + step in 0 until sourceCount()

    fun firstIndex(): Int = if (basmalaForCurrent() != null) -1 else 0

    fun ayahAt(i: Int): Ayah? = unitAt(i)

    fun goToAyah(i: Int) {
        if (i == index || i < firstIndex() || i > ayahs.lastIndex) return releaseSwipe()
        heldPlaying = false
        loadAyah(i, play = true)
    }

    private fun sourceNeighbor(step: Int): Ayah? {
        val surahNumber = currentSurah
        if (surahNumber != null) {
            val list = repo.surahs
            val i = list.indexOfFirst { it.surah == surahNumber }
            if (i < 0) return null
            val s = list.getOrNull(i + step) ?: return null
            val basmala = if (s.surah != 1) repo.active.basmala else null
            return basmala ?: s.ayahs.firstOrNull()
        }
        val id = currentItemId ?: return null
        val list = repo.ayahItems
        val i = list.indexOfFirst { it.id == id }
        if (i < 0) return null
        val item = list.getOrNull(i + step) ?: return null
        return item.ayahs.firstOrNull()
    }

    // Returns true when another source was opened.
    private fun stepSource(step: Int, play: Boolean = isPlaying || inGap): Boolean {
        val surahNumber = currentSurah
        if (surahNumber != null) {
            val list = repo.surahs
            val i = list.indexOfFirst { it.surah == surahNumber }
            if (i < 0) return false
            val s = list.getOrNull(i + step) ?: return false
            openSurahInPlayer(s, play)
            return true
        } else {
            val id = currentItemId ?: return false
            val list = repo.ayahItems
            val i = list.indexOfFirst { it.id == id }
            if (i < 0) return false
            val item = list.getOrNull(i + step) ?: return false
            openAyahItemInPlayer(item, play)
            return true
        }
    }

    private fun openSurahInPlayer(s: Surah, play: Boolean) {
        finishPreview(resume = false)
        currentSurah = s.surah
        currentSurahAudio = s.audio
        currentItemId = null
        sourceTitle = s.name
        ayahs = s.ayahs
        val start = if (basmalaForCurrent() != null) -1 else 0
        loadAyah(start, play = play)
    }

    private fun openAyahItemInPlayer(item: AyahItem, play: Boolean) {
        finishPreview(resume = false)
        currentSurah = null
        currentSurahAudio = null
        currentItemId = item.id
        sourceTitle = item.title
        ayahs = item.ayahs
        loadAyah(0, play = play)
    }

    // Play the current piece again from its beginning.
    fun repeatCurrentAyah() {
        if (unitAt(index) == null) return
        loadAyah(index, play = true)
    }

    // Play the whole surah again at once from its first piece.
    fun repeatSurahFromStart() {
        if (ayahs.isEmpty()) return
        restartSource()
    }

    fun toggleRepeatAyah() {
        repeatAyah = !repeatAyah
        if (repeatAyah) sequential = false
    }

    fun toggleSequential() {
        sequential = !sequential
        if (sequential) repeatAyah = false
    }

    private fun applySpeed(value: Float) {
        speed = value
        player.setPlaybackParameters(PlaybackParameters(value))
    }

    // Speed button: switch between 1 and 0.75.
    fun toggleSpeed() {
        applySpeed(if (speed > 0.99f) 0.75f else 1f)
    }

    fun toggleReadAlong() {
        readAlong = !readAlong
        if (!readAlong) {
            if (inGap) {
                // Switching it off during the pause continues playback at once.
                gapJob?.cancel()
                gapJob = null
                gapRemainingMs = 0L
                gapEndAt = 0L
                inGap = false
                advanceAfterEnd()
            } else if (gapRemainingMs > 0L) {
                gapRemainingMs = 0L
                gapEndAt = 0L
                advanceAfterEnd()
            }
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
        // The basmala comes before the first piece, except in al-Fatiha where
        // it is ayah 1 and so already the first piece.
        if (s.surah != 1) {
            repo.active.basmala?.let { clips.add(mediaItem(null, null, it, null, null)) }
        }
        val list = s.ayahs
        for (i in 0 until minOf(PREVIEW_PIECES, list.size)) {
            clips.add(mediaItem(s.surah, s.audio, list[i], list.getOrNull(i - 1), list.getOrNull(i + 1)))
        }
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
        val list = item.ayahs
        for (i in 0 until minOf(PREVIEW_PIECES, list.size)) {
            clips.add(mediaItem(null, null, list[i], list.getOrNull(i - 1), list.getOrNull(i + 1)))
        }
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
            stopWordTracking(clear = false)
            if (inGap) {
                gapJob?.cancel()
                gapJob = null
                gapRemainingMs = 0L
                gapEndAt = 0L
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
                startWordTracking()
            }
        }
        previewPausedMain = false
        previewMainInGap = false
    }
}
