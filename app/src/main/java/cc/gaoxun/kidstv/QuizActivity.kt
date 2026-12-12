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
class QuizActivity : LangActivity() {
    private lateinit var topic: Topic
    private lateinit var content: Content
    private lateinit var player: Player
    private lateinit var rounds: List<Round>
    private lateinit var progress: TextView
    private lateinit var stars: TextView
    private lateinit var replay: TextView
    private lateinit var play: LinearLayout
    private lateinit var result: LinearLayout
    private lateinit var resultText: TextView
    private lateinit var again: TextView
    private val options = mutableListOf<LinearLayout>()
    private var optionWidth = 0
    private var round = 0
    private var score = 0
    private var firstTry = true
    private var locked = false
    private var pendingNext = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        content = Content.get(this)
        topic = content.topic(intent.getStringExtra(MainActivity.EXTRA_TOPIC)) ?: return finish()
        player = Player(this)

        replay = button(getString(R.string.replay), 34f).apply { setOnClickListener { askAgain() } }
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
        optionWidth = (dm.widthPixels - 2 * dp(SAFE_H)) / OPTIONS - dp(28) - dp(16)
        val optionHeight = minOf(dp(250), dm.heightPixels - 2 * dp(SAFE_V) - dp(80) - dp(30))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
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
            row.addView(option, LinearLayout.LayoutParams(0, optionHeight, 1f).apply { setMargins(dp(14), 0, dp(14), 0) })
        }
        play = LinearLayout(this).apply {
            clipChildren = false
            orientation = LinearLayout.VERTICAL
            addView(top, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        }

        resultText = label("", 72f, R.color.focus, bold = true)
        again = button(getString(R.string.play_again), 26f).apply { setOnClickListener { start() } }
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
        start()
    }

    private fun button(text: String, sp: Float): TextView = label(text, sp, R.color.ink, bold = true).apply {
        setBackgroundResource(R.drawable.tile_bg)
        isFocusable = true
        isClickable = true
        setPadding(dp(28), dp(14), dp(28), dp(14))
        zoomOnFocus()
    }

    // Characters are studied in Chinese only and English topics in English only; words follow the menu language.
    private val zhPrompts: Boolean get() = when (topic.section) {
        Content.SECTION_HANZI -> true
        Content.SECTION_ENGLISH -> false
        else -> zh
    }

    private fun current(): Round = rounds[round.coerceAtMost(rounds.size - 1)]

    private fun start() {
        rounds = Quiz.plan(topic.items.map { it.sound }, content.quizRounds, OPTIONS, Random.Default)
        round = 0
        score = 0
        result.visibility = View.GONE
        play.visibility = View.VISIBLE
        showRound(intro = true)
    }

    private fun showRound(intro: Boolean) {
        val r = current()
        firstTry = true
        locked = false
        progress.text = getString(R.string.progress, round + 1, rounds.size)
        stars.text = "⭐".repeat(score)
        options.forEachIndexed { i, view ->
            view.removeAllViews()
            val idx = r.options.getOrNull(i)
            view.visibility = if (idx == null) View.GONE else View.VISIBLE
            if (idx == null) return@forEachIndexed
            val item = topic.items[idx]
            view.setBackgroundResource(R.drawable.tile_bg)
            view.alpha = 1f
            view.animate().cancel()
            view.translationX = 0f
            if (item.faceIsImage && item.img != null) {
                view.addView(ImageView(this).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    Images.into(this, item.img)
                }, LinearLayout.LayoutParams(minOf(dp(170), optionWidth), minOf(dp(170), optionWidth)))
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
        options.first().focusFirst()
        val ask = topic.items[r.target].ask
        player.play(if (intro) content.sfx("find", zhPrompts) + ask else ask)
    }

    private fun choose(i: Int) {
        if (locked) return
        val r = current()
        val idx = r.options.getOrNull(i) ?: return
        val view = options[i]
        if (idx == r.target) {
            locked = true
            if (firstTry) score++
            stars.text = "⭐".repeat(score)
            view.setBackgroundResource(R.drawable.tile_right)
            pendingNext = true
            player.play(content.sfx("great", zhPrompts) + topic.items[idx].say) {
                pendingNext = false
                if (!isFinishing) next()
            }
        } else {
            firstTry = false
            view.setBackgroundResource(R.drawable.tile_wrong)
            view.animate().cancel()
            view.translationX = 0f
            view.alpha = 0.5f
            view.animate().translationX(dp(12).toFloat()).setDuration(60).withEndAction {
                view.animate().translationX(-dp(12).toFloat()).setDuration(60).withEndAction {
                    view.animate().translationX(0f).setDuration(60).start()
                }.start()
            }.start()
            player.play(content.sfx("again", zhPrompts) + topic.items[r.target].ask)
        }
    }

    // Not while the praise plays: restarting the player would drop the move to the next round.
    private fun askAgain() {
        if (play.visibility == View.VISIBLE && !locked) player.play(topic.items[current().target].ask)
    }

    private fun next() {
        round++
        if (round < rounds.size) {
            showRound(intro = false)
            return
        }
        Scores(this).record(topic.id, score, rounds.size)
        play.visibility = View.GONE
        result.visibility = View.VISIBLE
        resultText.text = getString(R.string.result, score, rounds.size)
        again.focusFirst()
        player.play(content.sfx("done", zhPrompts))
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
        // The praise was cut off by a pause: move on instead of leaving the round locked.
        if (pendingNext) {
            pendingNext = false
            next()
        }
    }

    override fun onPause() {
        super.onPause()
        if (::player.isInitialized) player.stop()
    }

    private companion object {
        const val OPTIONS = 4
    }
}
