package cc.gaoxun.kidstv

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

// Settings in a panel on the left over the current screen, opened with the remote's Menu key or the home screen's ⚙ button.
// Menu or a tap beside the panel slides it away; Back closes it at once.
class SettingsActivity : LangActivity() {
    private var focusLanguage = false
    private lateinit var panel: View
    private var closing = false
    private var buttonWidth = 0
    private var resetLabel = R.string.reset_scores
    private val main = Handler(Looper.getMainLooper())
    private lateinit var reset: TextView
    private val disarm = Runnable { setReset(R.string.reset_scores) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dm = resources.displayMetrics
        val width = minOf(dp(560), if (dm.heightPixels > dm.widthPixels) dm.widthPixels * 4 / 5 else dm.widthPixels / 2)
        buttonWidth = width - dp(SAFE_H) - dp(32) - 2 * dp(BUTTON_PAD)
        val sound = row({ getString(if (Settings.autoSay(this)) R.string.auto_say_on else R.string.auto_say_off) }) {
            Settings.setAutoSay(this, !Settings.autoSay(this))
        }
        val speed = row({
            getString(when (Settings.voiceSpeed(this)) {
                75 -> R.string.voice_slow
                125 -> R.string.voice_fast
                else -> R.string.voice_normal
            })
        }) {
            Settings.setVoiceSpeed(this, Settings.next(Settings.VOICE_SPEEDS, Settings.voiceSpeed(this)))
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) speed.visibility = View.GONE
        val gap = row({ getString(R.string.word_gap, (Settings.wordGapMs(this) / 1000f).toString().removeSuffix(".0")) }) {
            Settings.setWordGapMs(this, Settings.next(Settings.WORD_GAPS_MS, Settings.wordGapMs(this)))
        }
        fun showGap() { gap.visibility = if (Settings.sayBoth(this)) View.VISIBLE else View.GONE }
        showGap()
        val both = row({ getString(if (Settings.sayBoth(this)) R.string.say_both_on else R.string.say_both_off) }) {
            Settings.setSayBoth(this, !Settings.sayBoth(this))
            showGap()
        }
        val moveOn = row({ getString(if (Settings.moveOn(this)) R.string.move_on_on else R.string.move_on_off) }) {
            Settings.setMoveOn(this, !Settings.moveOn(this))
        }
        val pause = row({ getString(R.string.pause_setting, Settings.pauseS(this)) }) {
            Settings.setPauseS(this, Settings.next(Settings.PAUSES_S, Settings.pauseS(this)))
        }
        val countdown = row({
            val s = Settings.countdownS(this)
            if (s > 0) getString(R.string.countdown_setting, s) else getString(R.string.countdown_off)
        }) {
            Settings.setCountdownS(this, Settings.next(Settings.COUNTDOWNS_S, Settings.countdownS(this)))
        }
        val language = row({ getString(R.string.switch_language) }) {
            Lang.set(this, !zh)
            focusLanguage = true
            recreate()
        }
        // Twice within CONFIRM_MS, so one stray press doesn't wipe the stars.
        reset = row({ getString(resetLabel) }) {
            main.removeCallbacks(disarm)
            if (resetLabel == R.string.reset_confirm) {
                Scores(this).clear()
                resetLabel = R.string.reset_done
            } else {
                resetLabel = R.string.reset_confirm
                main.postDelayed(disarm, CONFIRM_MS)
            }
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            isClickable = true // taps on the panel don't close it
            setPadding(dp(SAFE_H), dp(SAFE_V), dp(32), dp(SAFE_V))
            addView(label(getString(R.string.settings), 28f, R.color.on_bg, bold = true).apply { gravity = Gravity.START },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(12) })
            for (b in listOf(sound, speed, both, gap, moveOn, pause, countdown, language, reset)) {
                addView(b, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, dp(6), 0, dp(6)) })
            }
        }
        panel = scroller(column).apply {
            setBackgroundResource(R.color.panel)
            elevation = dp(16).toFloat()
            isClickable = true
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundResource(R.color.scrim)
            setOnClickListener { close() }
            addView(panel, FrameLayout.LayoutParams(width, MATCH_PARENT, Gravity.START))
        })
        if (savedInstanceState == null) {
            panel.translationX = -width.toFloat()
            panel.animate().translationX(0f).setDuration(SLIDE_MS).start()
        }
        if (savedInstanceState?.getBoolean(KEY_FOCUS_LANGUAGE) == true) language.focusFirst() else sound.focusFirst()
    }

    // A button showing a setting's current value; OK changes it and shows the new value.
    private fun row(text: () -> String, change: () -> Unit): TextView = button("", 20f).apply {
        setPadding(dp(BUTTON_PAD), dp(10), dp(BUTTON_PAD), dp(10))
        fun refresh() {
            this.text = text()
            fitTo(buttonWidth, 20f)
        }
        refresh()
        setOnClickListener {
            change()
            refresh()
        }
    }

    private fun setReset(id: Int) {
        resetLabel = id
        reset.text = getString(id)
        reset.fitTo(buttonWidth, 20f)
    }

    // Slides the panel out, then closes.
    private fun close() {
        if (closing) return
        closing = true
        panel.animate().translationX(-panel.width.toFloat()).setDuration(SLIDE_MS).withEndAction { finish() }.start()
    }

    override fun openSettings() = close()

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = if (closing) true else super.dispatchKeyEvent(event)

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean = if (closing) true else super.dispatchTouchEvent(ev)

    override fun onDestroy() {
        main.removeCallbacks(disarm)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_FOCUS_LANGUAGE, focusLanguage)
    }

    companion object {
        private const val KEY_FOCUS_LANGUAGE = "focusLanguage"
        private const val SLIDE_MS = 180L
        private const val CONFIRM_MS = 4000L
        private const val BUTTON_PAD = 20
    }
}
