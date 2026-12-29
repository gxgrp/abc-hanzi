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
    private var current: MediaPlayer? = null
    private var gen = 0

    fun play(clips: List<String>, onDone: (() -> Unit)? = null) {
        stop()
        next(clips, 0, gen, onDone)
    }

    fun stop() {
        gen++
        main.removeCallbacksAndMessages(null)
        current?.let {
            try {
                it.stop()
            } catch (_: IllegalStateException) {
            }
            it.release()
        }
        current = null
    }

    private fun next(clips: List<String>, i: Int, g: Int, onDone: (() -> Unit)?) {
        if (g != gen) return
        if (i >= clips.size) {
            onDone?.invoke()
            return
        }
        val mp = MediaPlayer()
        var done = false
        val advance = {
            if (!done) {
                done = true
                mp.release()
                if (current === mp) current = null
                if (g == gen) main.postDelayed({ next(clips, i + 1, g, onDone) }, GAP_MS)
            }
        }
        try {
            assets.openFd(clips[i]).use { fd -> mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setOnCompletionListener { advance() }
            mp.setOnErrorListener { _, _, _ -> advance(); true }
            mp.prepare()
            current = mp
            setSpeed(mp)
            mp.start()
        } catch (_: Exception) {
            advance()
        }
    }

    // Same pitch at any speed; a device that refuses plays the clip at its own speed.
    private fun setSpeed(mp: MediaPlayer) {
        val percent = Settings.voiceSpeed(app)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || percent == 100) return
        try {
            mp.playbackParams = PlaybackParams().setSpeed(percent / 100f).setPitch(1f)
        } catch (_: IllegalArgumentException) {
        } catch (_: IllegalStateException) {
        }
    }

    private companion object {
        const val GAP_MS = 250L
    }
}
