package cc.gaoxun.kidstv

import android.content.Intent
import android.os.Bundle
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
class CardActivity : LangActivity() {
    private lateinit var topic: Topic
    private lateinit var player: Player
    private lateinit var image: ImageView
    private lateinit var text: TextView
    private lateinit var sub: TextView
    private lateinit var note: TextView
    private lateinit var position: TextView
    private var grid: StrokeView? = null
    private var index = 0
    private var textWidth = 0
    private var sizes = Triple(0f, 0f, 0f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        topic = Content.get(this).topic(intent.getStringExtra(MainActivity.EXTRA_TOPIC)) ?: return finish()
        player = Player(this)
        index = (savedInstanceState?.getInt(MainActivity.EXTRA_INDEX) ?: intent.getIntExtra(MainActivity.EXTRA_INDEX, 0))
            .coerceIn(0, topic.items.size - 1)

        sizes = when (topic.kind) {
            Content.KIND_HANZI -> Triple(150f, 56f, 30f)
            Content.KIND_PICTURE -> Triple(72f, 32f, 44f)
            Content.KIND_LETTER -> Triple(120f, 44f, 26f)
            else -> Triple(110f, 32f, 26f)
        }
        val dm = resources.displayMetrics
        val width = dm.widthPixels - 2 * dp(SAFE_H)
        val picture = minOf(dp(320), width * 2 / 5, dm.heightPixels - 2 * dp(SAFE_V) - dp(60))
        textWidth = width - picture - dp(40)
        image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        text = label("", sizes.first, R.color.on_bg, bold = true)
        sub = label("", sizes.second, R.color.focus)
        note = label("", sizes.third, R.color.on_bg)
        position = label("", 18f, R.color.on_bg_soft)
        // Characters: the 田 grid takes the picture's place and the picture moves above the pinyin.
        grid = if (topic.kind == Content.KIND_HANZI) StrokeView(this) else null
        val words = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            if (grid != null) addView(image, LinearLayout.LayoutParams(dp(130), dp(130)).apply { bottomMargin = dp(12) })
            addView(text)
            addView(sub)
            addView(note)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(grid ?: image, LinearLayout.LayoutParams(picture, picture).apply { rightMargin = dp(40) })
            addView(words, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        setContentView(FrameLayout(this).apply {
            setPadding(dp(SAFE_H), dp(SAFE_V), dp(SAFE_H), dp(SAFE_V))
            addView(row, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(position, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.END))
            addView(label(getString(R.string.card_hint), 18f, R.color.on_bg_soft),
                FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.END))
        })
        show()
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
        note.text = item.note
        note.fitTo(w, sizes.third)
        note.visibility = if (item.note.isEmpty()) View.GONE else View.VISIBLE
        position.text = getString(R.string.progress, index + 1, topic.items.size)
        player.play(item.say)
    }

    private fun sayAgain() {
        player.play(topic.items[index].say)
        grid?.replay()
    }

    private fun move(delta: Int) {
        val next = index + delta
        if (next in topic.items.indices) {
            index = next
            show()
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_REWIND -> move(-1)
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> move(1)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY -> sayAgain()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    // Touch screens: tap the left or right third to move, the middle to hear it again.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP) return true
        val third = window.decorView.width / 3f
        when {
            event.x < third -> move(-1)
            event.x > 2 * third -> move(1)
            else -> sayAgain()
        }
        return true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(MainActivity.EXTRA_INDEX, index)
    }

    override fun onPause() {
        super.onPause()
        if (::player.isInitialized) player.stop()
    }

    override fun finish() {
        setResult(RESULT_OK, Intent().putExtra(MainActivity.EXTRA_INDEX, index))
        super.finish()
    }
}
