package cc.gaoxun.kidstv

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.os.Handler
import android.os.Looper

// Plays asset voice clips one after another; a new play() or stop() cancels the rest.
class Player(ctx: Context) {
    private val app = ctx.applicationContext
    private val assets = app.assets
    private val main = Handler(Looper.getMainLooper())
    private val playing = mutableListOf<MediaPlayer>()
    private var gen = 0

    // gapMs: the silence to hear between clips, not counting the clips' own; null plays each to its end.
    fun play(clips: List<String>, gapMs: Int? = null, onDone: (() -> Unit)? = null) {
        stop()
        next(clips, 0, gen, gapMs, onDone)
    }

    fun stop() {
        gen++
        main.removeCallbacksAndMessages(null)
        for (mp in playing) {
            try {
                mp.stop()
            } catch (_: IllegalStateException) {
            }
            mp.release()
        }
        playing.clear()
    }

    private fun next(clips: List<String>, i: Int, g: Int, gapMs: Int?, onDone: (() -> Unit)?) {
        if (g != gen) return
        if (i >= clips.size) {
            onDone?.invoke()
            return
        }
        val mp = MediaPlayer()
        var done = false
        var timed = false
        val advance = { waitMs: Long ->
            if (!done) {
                done = true
                if (g == gen) main.postDelayed({ next(clips, i + 1, g, gapMs, onDone) }, waitMs)
            }
        }
        val release = {
            mp.release()
            playing.remove(mp)
        }
        try {
            assets.openFd(clips[i]).use { fd -> mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setOnCompletionListener {
                release()
                if (!timed) advance(GAP_MS)
            }
            mp.setOnErrorListener { _, _, _ -> release(); advance(GAP_MS); true }
            mp.prepare()
            playing += mp
            val percent = setSpeed(mp)
            mp.start()
            if (gapMs != null && i < clips.size - 1 && mp.duration > 0) {
                // The next clip may start during this one's silent end.
                timed = true
                main.postDelayed({ advance(0) }, nextStartMs(mp.duration, percent, gapMs))
            }
        } catch (_: Exception) {
            release()
            advance(GAP_MS)
        }
    }

    // Same pitch at any speed; a device that refuses plays the clip at its own speed. Returns the percent in use.
    private fun setSpeed(mp: MediaPlayer): Int {
        val percent = Settings.voiceSpeed(app)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || percent == 100) return 100
        try {
            mp.playbackParams = PlaybackParams().setSpeed(percent / 100f).setPitch(1f)
            return percent
        } catch (_: IllegalArgumentException) {
        } catch (_: IllegalStateException) {
        }
        return 100
    }

    companion object {
        private const val GAP_MS = 250L
        private const val CLIP_SILENCE_MS = 1450 // a word clip's silent end plus the next one's silent start, on average

        // When the next clip starts, from this one's start, for gapMs of silence between the words.
        fun nextStartMs(durationMs: Int, percent: Int, gapMs: Int): Long =
            maxOf(0L, (durationMs - CLIP_SILENCE_MS) * 100L / percent + gapMs)
    }
}
