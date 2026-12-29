package cc.gaoxun.kidstv

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

// One big card: left and right move through the topic, OK says it again.
// Chinese cards go on to the next card by themselves if the settings say so; up, down or play/pause stops and restarts that.
// After the last card: Again, or the next group of the section, which follows by itself during autoplay
// except after the section's last group, where autoplay stops.
class CardActivity : LangActivity() {
    private lateinit var topic: Topic
    private lateinit var player: Player
    private lateinit var image: ImageView
    private lateinit var text: TextView
    private lateinit var sub: TextView
    private lateinit var note: TextView
    private lateinit var word: TextView
    private lateinit var wordSub: TextView
    private lateinit var position: TextView
    private var grid: StrokeView? = null
    private var index = 0
    private var textWidth = 0
    private var sizes = Triple(0f, 0f, 0f)
    private val main = Handler(Looper.getMainLooper())
    private val advance = Runnable { next() }
    private var canAutoplay = false
    private var autoplay = false
    private var speaking = false
    private var autoSay = true
    private var moveOn = true
    private var pauseMs = 0L
    private var sayBoth = false
    private var wordGapMs = 0
    private var countdownS = 0
    private var stopped = false
    private var wordSp = WORD_SP
    private var wordSubSp = WORD_SUB_SP
    private lateinit var row: View
    private lateinit var hint: View
    private lateinit var end: View
    private lateinit var nextButton: TextView
    private var nextTopic: Topic? = null
    private var autoNext = false
    private var chosenTopic: String? = null
    private var countdown = 0
    private val tick = Runnable { countDown() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = Content.get(this)
        topic = content.topic(intent.getStringExtra(MainActivity.EXTRA_TOPIC)) ?: return finish()
        content.nextInSection(topic).let { (next, auto) ->
            nextTopic = next
            autoNext = auto
        }
        player = Player(this)
        canAutoplay = topic.section == Content.SECTION_HANZI || (topic.section == Content.SECTION_WORDS && zh)
        readSettings()
        autoplay = canAutoplay && if (savedInstanceState?.containsKey(KEY_AUTOPLAY) == true) savedInstanceState.getBoolean(KEY_AUTOPLAY) else moveOn
        index = (savedInstanceState?.getInt(MainActivity.EXTRA_INDEX) ?: intent.getIntExtra(MainActivity.EXTRA_INDEX, 0))
            .coerceIn(0, topic.items.size - 1)

        sizes = when (topic.kind) {
            Content.KIND_HANZI -> Triple(150f, 48f, 28f)
            Content.KIND_PICTURE -> Triple(72f, 32f, 44f)
            Content.KIND_LETTER -> Triple(120f, 44f, 26f)
            else -> Triple(110f, 32f, 26f)
        }
        val dm = resources.displayMetrics
        val portrait = dm.heightPixels > dm.widthPixels
        val width = dm.widthPixels - 2 * dp(SAFE_H)
        val height = dm.heightPixels - 2 * dp(SAFE_V)
        // Characters: shrink the column beside/below the grid on short screens (a phone held sideways).
        val k = if (topic.kind == Content.KIND_HANZI) minOf(1f, (if (portrait) height / 2 else height) / dm.density / HANZI_COLUMN_DP) else 1f
        sizes = Triple(sizes.first, sizes.second * k, sizes.third * k)
        wordSp = WORD_SP * k
        wordSubSp = WORD_SUB_SP * k
        val picture = if (portrait) minOf(dp(320), width * 4 / 5, height * 2 / 5) else minOf(dp(320), width * 2 / 5, height - dp(60))
        textWidth = if (portrait) width else width - picture - dp(40)
        image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        text = label("", sizes.first, R.color.on_bg, bold = true)
        sub = label("", sizes.second, R.color.focus)
        note = label("", sizes.third, R.color.on_bg)
        word = label("", wordSp, R.color.on_bg, bold = true)
        wordSub = label("", wordSubSp, R.color.on_bg)
        position = label("", 18f, R.color.on_bg_soft)
        // Characters: the 田 grid takes the picture's place and the picture moves above the pinyin.
        grid = if (topic.kind == Content.KIND_HANZI) StrokeView(this) else null
        val words = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            if (grid != null) addView(image, LinearLayout.LayoutParams(dp((130 * k).toInt()), dp((130 * k).toInt())).apply { bottomMargin = dp(12) })
            addView(text)
            addView(sub)
            if (grid != null) {
                addView(word)
                addView(wordSub)
            }
            addView(note)
        }
        row = LinearLayout(this).apply {
            orientation = if (portrait) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(grid ?: image, LinearLayout.LayoutParams(picture, picture).apply {
                if (portrait) bottomMargin = dp(24) else rightMargin = dp(40)
            })
            addView(words, if (portrait) LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT) else LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        setContentView(FrameLayout(this).apply {
            setPadding(dp(SAFE_H), dp(SAFE_V), dp(SAFE_H), dp(SAFE_V))
            addView(row, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(endScreen(), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(position, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.END))
            hint = label(getString(if (canAutoplay) R.string.card_hint_auto else R.string.card_hint), 18f, R.color.on_bg_soft)
            addView(hint, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.END))
        })
        // Back on the end screen after a restart, without its countdown (a pause stops that too).
        if (savedInstanceState?.getBoolean(KEY_ENDING) == true && nextTopic != null) showEnd(auto = false) else show()
    }

    private fun endScreen(): View {
        val again = button(getString(R.string.again), 30f).apply { setOnClickListener { playAgain() } }
        nextButton = button("", 30f).apply { setOnClickListener { goNext() } }
        end = LinearLayout(this).apply {
            clipChildren = false
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            isClickable = true // taps between the buttons don't reach the card
            addView(again, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(dp(20), 0, dp(20), 0) })
            addView(nextButton, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(dp(20), 0, dp(20), 0) })
        }
        return end
    }

    private val ending: Boolean get() = end.visibility == View.VISIBLE

    private fun showEnd(auto: Boolean) {
        main.removeCallbacks(advance)
        speaking = false
        player.stop()
        for (v in listOf(row, position, hint)) v.visibility = View.INVISIBLE
        end.visibility = View.VISIBLE
        countdown = if (auto) countdownS else 0
        showCountdown()
        nextButton.focusFirst()
        if (countdown > 0) main.postDelayed(tick, 1000)
    }

    private fun showCountdown() {
        val label = getString(R.string.next_group, nextTopic?.title(zh) ?: "")
        nextButton.text = if (countdown > 0) getString(R.string.countdown, label, countdown) else label
    }

    private fun countDown() {
        countdown--
        if (countdown <= 0) return goNext()
        showCountdown()
        main.postDelayed(tick, 1000)
    }

    private fun stopCountdown() {
        main.removeCallbacks(tick)
        countdown = 0
        showCountdown()
    }

    private fun playAgain() {
        main.removeCallbacks(tick)
        end.visibility = View.GONE
        for (v in listOf(row, position, hint)) v.visibility = View.VISIBLE
        index = 0
        show()
    }

    // The topic screen behind this one opens the next group's first card.
    private fun goNext() {
        main.removeCallbacks(tick)
        chosenTopic = nextTopic?.id
        finish()
    }

    private fun show() {
        val item = topic.items[index]
        if (item.img != null) {
            image.visibility = View.VISIBLE
            Images.into(image, item.img)
        } else {
            image.visibility = View.GONE
        }
        val w = if (item.img != null || grid != null) textWidth else resources.displayMetrics.widthPixels - 2 * dp(SAFE_H)
        text.text = item.text
        text.visibility = if (grid?.show(item.text) == true) View.GONE else View.VISIBLE
        text.fitTo(w, sizes.first)
        sub.text = item.sub
        sub.fitTo(w, sizes.second)
        sub.visibility = if (item.sub.isEmpty()) View.GONE else View.VISIBLE
        // The example word, with every occurrence of the card's character in the pinyin's colour.
        word.text = SpannableString(item.word).apply {
            var from = 0
            while (true) {
                val at = item.word.indexOf(item.text, from)
                if (at < 0) break
                setSpan(ForegroundColorSpan(color(R.color.focus)), at, at + item.text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                from = at + item.text.length
            }
        }
        word.fitTo(w, wordSp)
        word.visibility = if (item.word.isEmpty()) View.GONE else View.VISIBLE
        wordSub.text = item.wordSub
        wordSub.fitTo(w, wordSubSp)
        wordSub.visibility = word.visibility
        note.text = item.note
        note.fitTo(w, sizes.third)
        note.visibility = if (item.note.isEmpty()) View.GONE else View.VISIBLE
        showPosition()
        present()
    }

    private fun showPosition() {
        val p = getString(R.string.progress, index + 1, topic.items.size)
        position.text = if (canAutoplay && !autoplay) "⏸  $p" else p
    }

    // Says the card; with autoplay on, the next card follows once the voice and the strokes are done.
    private fun say() {
        main.removeCallbacks(advance)
        speaking = true
        val item = topic.items[index]
        val both = sayBoth && item.sayOther.isNotEmpty()
        player.play(if (both) item.say + item.sayOther else item.say, if (both) wordGapMs else null) {
            speaking = false
            if (autoplay) main.postDelayed(advance, (grid?.remainingMs() ?: 0L) + pauseMs)
        }
    }

    // A new card: said if Auto sound is on; during autoplay a silent card stays a little longer instead.
    private fun present() {
        if (autoSay) return say()
        main.removeCallbacks(advance)
        speaking = false
        player.stop()
        if (autoplay) main.postDelayed(advance, (grid?.remainingMs() ?: 0L) + SILENT_MS + pauseMs)
    }

    // A change of "moving on" in the settings applies to this screen too; ▲ ▼ change only this screen.
    private fun readSettings() {
        autoSay = Settings.autoSay(this)
        pauseMs = Settings.pauseS(this) * 1000L
        countdownS = Settings.countdownS(this)
        sayBoth = Settings.sayBoth(this)
        wordGapMs = Settings.wordGapMs(this)
        val m = Settings.moveOn(this)
        if (m != moveOn) autoplay = canAutoplay && m
        moveOn = m
    }

    // After the last card, the end screen; it counts down to the next group, but not past the section's end.
    private fun next() {
        if (index < topic.items.size - 1) {
            index++
            show()
        } else if (nextTopic != null) {
            showEnd(auto = autoNext)
        } else {
            autoplay = false // a section of one group: stop instead of starting it again
            showPosition()
        }
    }

    private fun sayAgain() {
        grid?.replay()
        say()
    }

    private fun toggleAutoplay() {
        if (!canAutoplay) return
        autoplay = !autoplay
        showPosition()
        if (!autoplay) {
            main.removeCallbacks(advance)
        } else if (!speaking) {
            main.postDelayed(advance, (grid?.remainingMs() ?: 0L) + (if (autoSay) 0L else SILENT_MS) + pauseMs)
        }
    }

    private fun move(delta: Int) {
        val next = index + delta
        if (next in topic.items.indices) {
            index = next
            show()
        } else if (next == topic.items.size && nextTopic != null) {
            showEnd(auto = false)
        }
    }

    // Any key on the end screen stops its countdown, so a child can choose; volume keys leave it running.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (ending && countdown > 0 && event.action == KeyEvent.ACTION_DOWN && event.keyCode !in IGNORED_COUNTDOWN_KEYS) stopCountdown()
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (ending) return super.onKeyDown(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_REWIND -> move(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> move(1)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> sayAgain()
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> toggleAutoplay()
            KeyEvent.KEYCODE_MEDIA_PLAY -> if (autoplay) sayAgain() else toggleAutoplay()
            KeyEvent.KEYCODE_MEDIA_PAUSE -> if (autoplay) toggleAutoplay()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    // Touch screens: tap the left or right third to move, the middle to hear it again; a long press there stops or restarts autoplay.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP || ending) return true
        val third = window.decorView.width / 3f
        when {
            event.x < third -> move(-1)
            event.x > 2 * third -> move(1)
            event.eventTime - event.downTime > LONG_PRESS_MS -> toggleAutoplay()
            else -> sayAgain()
        }
        return true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(MainActivity.EXTRA_INDEX, index)
        if (canAutoplay) outState.putBoolean(KEY_AUTOPLAY, autoplay)
        outState.putBoolean(KEY_ENDING, ::end.isInitialized && ending)
    }

    override fun onResume() {
        super.onResume()
        readSettings() // the settings panel may have changed them
        if (::position.isInitialized) showPosition()
        if (stopped && !ending && !relaunching) {
            grid?.resume()
            present()
        }
        stopped = false
    }

    override fun onPause() {
        super.onPause()
        main.removeCallbacks(advance)
        speaking = false
        grid?.pause()
        if (::end.isInitialized && ending && countdown > 0) stopCountdown()
        if (::player.isInitialized) player.stop()
        stopped = true
    }

    override fun finish() {
        setResult(RESULT_OK, Intent().putExtra(MainActivity.EXTRA_INDEX, index).putExtra(EXTRA_NEXT_TOPIC, chosenTopic))
        super.finish()
    }

    companion object {
        const val EXTRA_NEXT_TOPIC = "nextTopic"
        private const val KEY_AUTOPLAY = "autoplay"
        private const val KEY_ENDING = "ending"
        private const val SILENT_MS = 1500L // a silent card's time in place of its voice
        private const val LONG_PRESS_MS = 600L
        private const val WORD_SP = 96f
        private const val WORD_SUB_SP = 32f
        private const val HANZI_COLUMN_DP = 430f // picture, pinyin, word, its pinyin and the English meaning
        private val IGNORED_COUNTDOWN_KEYS = setOf(
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
        )
    }
}
