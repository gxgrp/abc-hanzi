package cc.gaoxun.kidstv

import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random

// "Find it": hear a word, pick it from four tiles. A star for each first-try answer.
// The game survives a restart; a tile counts only once the word has been heard, so held-down OK can't answer for the child.
class QuizActivity : LangActivity() {
    private lateinit var topic: Topic
    private lateinit var content: Content
    private lateinit var player: Player
    private lateinit var state: QuizState
    private lateinit var progress: TextView
    private lateinit var stars: TextView
    private lateinit var replay: TextView
    private lateinit var play: LinearLayout
    private lateinit var result: LinearLayout
    private lateinit var resultText: TextView
    private lateinit var again: TextView
    private val options = mutableListOf<LinearLayout>()
    private var optionWidth = 0
    private var optionHeight = 0
    // Play again works once "All done!" has been said, so a held OK doesn't start a new game.
    private var resultReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        content = Content.get(this)
        topic = content.topic(intent.getStringExtra(MainActivity.EXTRA_TOPIC)) ?: return finish()
        player = Player(this)

        replay = button(getString(R.string.replay), 34f).apply {
            contentDescription = getString(R.string.replay_description)
            setOnClickListener { askAgain() }
        }
        progress = label("", 22f, R.color.on_bg_soft)
        stars = label("", 28f, R.color.focus)
        val top = LinearLayout(this).apply {
            clipChildren = false
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(replay, LinearLayout.LayoutParams(dp(110), dp(80)).apply { leftMargin = dp(10) })
            addView(stars, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(progress, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(10) })
        }
        val dm = resources.displayMetrics
        val portrait = dm.heightPixels > dm.widthPixels
        val cols = if (portrait) 2 else OPTIONS
        val vGap = if (portrait) dp(14) else 0
        optionWidth = (dm.widthPixels - 2 * dp(SAFE_H)) / cols - dp(28) - dp(16)
        val availH = dm.heightPixels - 2 * dp(SAFE_V) - dp(80) - dp(30)
        optionHeight = if (portrait) minOf(dp(250), (availH - 4 * vGap) / 2) else minOf(dp(250), availH)
        val rows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        repeat(OPTIONS) { i ->
            val option = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isFocusable = true
                isClickable = true
                setBackgroundResource(R.drawable.tile_bg)
                zoomOnFocus()
                setOnClickListener { choose(i) }
            }
            options += option
        }
        options.chunked(cols).forEach { chunk ->
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
            }
            chunk.forEach { option ->
                line.addView(option, LinearLayout.LayoutParams(0, optionHeight, 1f).apply { setMargins(dp(14), vGap, dp(14), vGap) })
            }
            rows.addView(line, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        play = LinearLayout(this).apply {
            clipChildren = false
            orientation = LinearLayout.VERTICAL
            addView(top, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(rows, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }

        resultText = label("", 72f, R.color.focus, bold = true)
        again = button(getString(R.string.play_again), 26f).apply { setOnClickListener { if (resultReady) start() } }
        val back = button(getString(R.string.back), 26f).apply { setOnClickListener { finish() } }
        result = LinearLayout(this).apply {
            clipChildren = false
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            addView(resultText)
            addView(LinearLayout(context).apply {
                clipChildren = false
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(again, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(dp(16), dp(30), dp(16), 0) })
                addView(back, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(dp(16), dp(30), dp(16), 0) })
            })
        }
        setContentView(FrameLayout(this).apply {
            clipChildren = false
            setPadding(dp(SAFE_H), dp(SAFE_V), dp(SAFE_H), dp(SAFE_V))
            addView(play, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(result, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        })
        // The question is asked in onResume, so it is asked once at the start and again after an interruption.
        state = savedInstanceState?.takeIf { it.getString(KEY_TOPIC) == topic.id }
            ?.let { QuizState.restore(it.getIntArray(KEY_STATE), topic.items.size, OPTIONS) }
            ?: newGame()
        render()
    }

    // Characters are studied in Chinese only and English topics in English only; words follow the menu language.
    private val zhPrompts: Boolean get() = when (topic.section) {
        Content.SECTION_HANZI -> true
        Content.SECTION_ENGLISH -> false
        else -> zh
    }

    private fun newGame() = QuizState(Quiz.plan(topic.items.map { it.sound }, content.quizRounds, OPTIONS, Random.Default))

    private fun start() {
        state = newGame()
        render()
        ask(intro())
    }

    private fun render() {
        val done = state.phase == QuizState.Phase.DONE
        play.visibility = if (done) View.GONE else View.VISIBLE
        result.visibility = if (done) View.VISIBLE else View.GONE
        if (done) {
            resultText.text = getString(R.string.result, state.score, state.rounds.size)
            again.focusFirst()
        } else {
            showRound()
        }
    }

    private fun showRound() {
        val r = state.current
        progress.text = getString(R.string.progress, state.round + 1, state.rounds.size)
        stars.text = "⭐".repeat(state.score)
        options.forEachIndexed { i, view ->
            view.removeAllViews()
            val idx = r.options.getOrNull(i)
            view.visibility = if (idx == null) View.GONE else View.VISIBLE
            if (idx == null) return@forEachIndexed
            val item = topic.items[idx]
            val wrong = i in state.wrong
            val right = state.phase == QuizState.Phase.PRAISE && idx == r.target
            view.setBackgroundResource(if (wrong) R.drawable.tile_wrong else if (right) R.drawable.tile_right else R.drawable.tile_bg)
            view.alpha = if (wrong) 0.5f else 1f
            view.animate().cancel()
            view.translationX = 0f
            view.contentDescription = null
            if (item.faceIsImage && item.img != null) {
                // A picture tile is read out as the word the picture shows, as a written tile would be.
                view.contentDescription = item.text
                val picSize = minOf(dp(170), optionWidth, optionHeight - dp(16)).coerceAtLeast(dp(48))
                view.addView(ImageView(this).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    Images.into(this, item.img)
                }, LinearLayout.LayoutParams(picSize, picSize))
            } else {
                val sp = when {
                    topic.kind == Content.KIND_HANZI -> 110f
                    item.text.length <= 3 -> 64f
                    item.text.length <= 6 -> 44f
                    else -> 34f
                }
                view.addView(label(item.text, sp, R.color.ink, bold = true).apply { fitTo(optionWidth, sp) })
            }
        }
        (options.indices.firstOrNull { it !in state.wrong && options[it].visibility == View.VISIBLE }?.let { options[it] } ?: options.first()).focusFirst()
    }

    // Asks the round's question after `before`; answers count once it has been said.
    private fun ask(before: List<String> = emptyList()) {
        if (state.phase != QuizState.Phase.ASKING) return
        state.startAsking()
        player.play(before + topic.items[state.current.target].ask) { state.markHeard() }
    }

    // "Find it!" before the first question of a game.
    private fun intro(): List<String> = if (state.round == 0 && state.firstTry) content.sfx("find", zhPrompts) else emptyList()

    private fun choose(i: Int) {
        val view = options[i]
        when (state.answer(i)) {
            QuizState.Answer.IGNORED -> return
            QuizState.Answer.RIGHT -> {
                stars.text = "⭐".repeat(state.score)
                view.setBackgroundResource(R.drawable.tile_right)
                player.play(content.sfx("great", zhPrompts) + topic.items[state.current.target].say) {
                    if (!isFinishing) next()
                }
            }
            QuizState.Answer.WRONG -> wrong(view)
        }
    }

    private fun wrong(view: View) {
        view.setBackgroundResource(R.drawable.tile_wrong)
        view.animate().cancel()
        view.translationX = 0f
        view.alpha = 0.5f
        view.animate().translationX(dp(12).toFloat()).setDuration(60).withEndAction {
            view.animate().translationX(-dp(12).toFloat()).setDuration(60).withEndAction {
                view.animate().translationX(0f).setDuration(60).start()
            }.start()
        }.start()
        ask(content.sfx("again", zhPrompts))
    }

    // Not while the praise plays (the state is not ASKING then): restarting the player would drop the move to the next round.
    private fun askAgain() {
        ask()
    }

    // After the praise, once: the next round, or the score.
    private fun next() {
        if (state.phase != QuizState.Phase.PRAISE) return
        if (!state.advance()) {
            showRound()
            ask()
            return
        }
        Scores(this).record(topic.id, state.score, state.rounds.size)
        render()
        resultReady = false
        player.play(content.sfx("done", zhPrompts)) { resultReady = true }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY) {
            askAgain()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        if (!::state.isInitialized || relaunching) return
        when (state.phase) {
            QuizState.Phase.ASKING -> ask(intro()) // the question again, as a pause cut it off
            QuizState.Phase.PRAISE -> next() // the praise was cut off: move on instead of leaving the round locked
            QuizState.Phase.DONE -> resultReady = true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!::state.isInitialized) return
        outState.putString(KEY_TOPIC, topic.id)
        outState.putIntArray(KEY_STATE, state.save())
    }

    override fun onPause() {
        super.onPause()
        if (::player.isInitialized) player.stop()
    }

    private companion object {
        const val OPTIONS = 4
        const val KEY_TOPIC = "quizTopic"
        const val KEY_STATE = "quizState"
    }
}
