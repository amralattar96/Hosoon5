package com.alhusun.khamsa.audio

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.alhusun.khamsa.MainActivity
import com.alhusun.khamsa.quran.AyahKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Background playback (continues with the screen off, with media notification controls). */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, player).setSessionActivity(open).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

/**
 * Playlist of per-ayah audio files. The basmala (file 001001) is played before the first ayah of every
 * surah except Al-Fatiha (where it is ayah 1) and At-Tawbah (which has none). Media ids are
 * "sura:ayah:index" (ayah 0 = basmala) so the reader can highlight the ayah being recited.
 */
object Playlist {
    data class Entry(val mediaId: String, val sura: Int, val ayah: Int, val fileSura: Int, val fileAyah: Int)

    /** [repeatEach] repeats every ayah; [repeatAll] repeats the whole list (0 = loop, handled by the player). */
    fun build(ayahs: List<AyahKey>, repeatEach: Int = 1, repeatAll: Int = 1): List<Entry> {
        val once = ArrayList<Entry>()
        var n = 0
        for (k in ayahs) {
            if (k.ayah == 1 && k.sura != 1 && k.sura != 9) once += Entry("${k.sura}:0:${n++}", k.sura, 0, 1, 1)
            repeat(repeatEach.coerceAtLeast(1)) { once += Entry("${k.sura}:${k.ayah}:${n++}", k.sura, k.ayah, k.sura, k.ayah) }
        }
        return if (repeatAll <= 1) once else (1..repeatAll).flatMap { r -> once.map { it.copy(mediaId = it.mediaId + ":r$r") } }
    }
}

data class AudioState(
    val current: AyahKey? = null,
    /** true while the basmala before a surah is playing */
    val basmala: Boolean = false,
    val playing: Boolean = false,
    val active: Boolean = false,
    val title: String = "",
    val speed: Float = 1f,
    val index: Int = 0,
    val count: Int = 0,
    val error: String? = null,
)

/**
 * Builds ayah playlists for the selected reciter and drives the PlaybackService through a
 * MediaController. Files downloaded for offline use are preferred over streaming.
 */
class AudioController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mutex = Mutex()
    private var controller: MediaController? = null
    private val _state = MutableStateFlow(AudioState())
    val state: StateFlow<AudioState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(player)
        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(error = "تعذّر تشغيل التلاوة. تأكّد من الاتصال بالإنترنت أو نزّل التلاوة للاستماع دون اتصال.")
        }
    }

    private fun refresh(p: Player) {
        val id = p.currentMediaItem?.mediaId
        // Ayah items are "sura:ayah:index"; full-surah items are "surah:moshaf:sura" (no ayah highlighting).
        val parts = id?.split(':')?.takeIf { it.firstOrNull() != "surah" }
        val key = parts?.let { AyahKey(it[0].toInt(), it[1].toInt().coerceAtLeast(1)) }
        _state.value = _state.value.copy(
            current = key,
            basmala = parts?.get(1) == "0",
            playing = p.isPlaying,
            active = p.mediaItemCount > 0 && p.playbackState != Player.STATE_IDLE && p.playbackState != Player.STATE_ENDED,
            speed = p.playbackParameters.speed,
            index = p.currentMediaItemIndex,
            count = p.mediaItemCount,
            error = if (p.isPlaying) null else _state.value.error,
        )
    }

    private suspend fun controller(): MediaController = mutex.withLock {
        controller?.let { if (it.isConnected) return@withLock it }
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val c = MediaController.Builder(context, token).buildAsync().await()
        c.addListener(listener)
        controller = c
        c
    }

    /**
     * Plays [ayahs] in order. [repeatEach] repeats every ayah; [repeatAll] repeats the whole list
     * (0 = repeat until stopped). Used for: one ayah, a page, a page ×10 (nightly preparation), a hizb.
     */
    fun play(ayahs: List<AyahKey>, reciter: String, title: String, repeatEach: Int = 1, repeatAll: Int = 1, speed: Float = 1f, startIndex: Int = 0) {
        if (ayahs.isEmpty()) return
        scope.launch {
            val c = controller()
            val all = Playlist.build(ayahs, repeatEach, repeatAll).map { e -> item(e.mediaId, reciter, e.fileSura, e.fileAyah, title) }
            c.setMediaItems(all, startIndex.coerceIn(0, all.size - 1), 0L)
            c.repeatMode = if (repeatAll == 0) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            c.setPlaybackSpeed(speed)
            c.prepare()
            c.play()
            _state.value = _state.value.copy(title = title, error = null)
        }
    }

    /** Plays complete surahs of an mp3quran.net recitation (downloaded files are used when present). */
    fun playSurahs(moshaf: SurahMoshaf, reciterName: String, suras: List<Int>, startIndex: Int = 0, speed: Float = 1f) {
        if (suras.isEmpty()) return
        scope.launch {
            val c = controller()
            val items = suras.map { s ->
                val f = ReciterCatalog.surahFile(context, moshaf.id, s)
                MediaItem.Builder().setMediaId("surah:${moshaf.id}:$s")
                    .setUri(if (f.exists() && f.length() > 0) android.net.Uri.fromFile(f) else android.net.Uri.parse(moshaf.url(s)))
                    .setMediaMetadata(MediaMetadata.Builder().setTitle("سورة رقم $s").setArtist(reciterName).build())
                    .build()
            }
            c.setMediaItems(items, startIndex.coerceIn(0, items.size - 1), 0L)
            c.repeatMode = Player.REPEAT_MODE_OFF
            c.setPlaybackSpeed(speed)
            c.prepare(); c.play()
            _state.value = _state.value.copy(title = reciterName, error = null)
        }
    }

    private fun item(id: String, reciter: String, s: Int, a: Int, title: String) = MediaItem.Builder()
        .setMediaId(id)
        .setUri(Reciters.uri(context, reciter, s, a))
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(Reciters.label(reciter)).build())
        .build()

    fun toggle() = scope.launch { controller().let { if (it.isPlaying) it.pause() else { if (it.playbackState == Player.STATE_ENDED) it.seekTo(0, 0); it.play() } } }
    fun pause() = scope.launch { controller?.pause() }
    fun stop() = scope.launch { controller?.let { it.stop(); it.clearMediaItems() }; _state.value = AudioState() }
    fun next() = scope.launch { controller?.seekToNextMediaItem() }
    fun previous() = scope.launch { controller?.seekToPreviousMediaItem() }
    fun setSpeed(speed: Float) = scope.launch { controller?.setPlaybackSpeed(speed); controller?.let { refresh(it) } }

}
