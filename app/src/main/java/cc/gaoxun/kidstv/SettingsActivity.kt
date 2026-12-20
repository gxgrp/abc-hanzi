package cc.gaoxun.kidstv

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout

// Settings in a panel on the left over the current screen, opened with the remote's Menu key or the home screen's ⚙ button.
// Menu or a tap beside the panel slides it away; Back closes it at once.
class SettingsActivity : LangActivity() {
    private var focusLanguage = false
    private lateinit var panel: View
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sound = button(soundLabel(), 26f).apply {
            setOnClickListener {
                AutoSay.set(this@SettingsActivity, !AutoSay.isOn(this@SettingsActivity))
                text = soundLabel()
            }
        }
        val language = button(getString(R.string.switch_language), 26f).apply {
            setOnClickListener {
                Lang.set(this@SettingsActivity, !zh)
                focusLanguage = true
                recreate()
            }
        }
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            isClickable = true // taps on the panel don't close it
            setBackgroundResource(R.color.panel)
            elevation = dp(16).toFloat()
            setPadding(dp(SAFE_H), dp(SAFE_V), dp(32), dp(SAFE_V))
            addView(label(getString(R.string.settings), 32f, R.color.on_bg, bold = true).apply { gravity = Gravity.START },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(20) })
            for (b in listOf(sound, language)) addView(b, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, dp(10), 0, dp(10)) })
        }
        val width = minOf(dp(480), resources.displayMetrics.widthPixels * 2 / 5)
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

    private fun soundLabel() = getString(if (AutoSay.isOn(this)) R.string.auto_say_on else R.string.auto_say_off)

    // Slides the panel out, then closes.
    private fun close() {
        if (closing) return
        closing = true
        panel.animate().translationX(-panel.width.toFloat()).setDuration(SLIDE_MS).withEndAction { finish() }.start()
    }

    override fun openSettings() = close()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_FOCUS_LANGUAGE, focusLanguage)
    }

    companion object {
        private const val KEY_FOCUS_LANGUAGE = "focusLanguage"
        private const val SLIDE_MS = 180L
    }
}
