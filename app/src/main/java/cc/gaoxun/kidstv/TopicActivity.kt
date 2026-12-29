package cc.gaoxun.kidstv

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView

// One topic: a Play button and every card as a tile.
class TopicActivity : LangActivity() {
    private lateinit var topic: Topic
    private val tiles = mutableListOf<View>()
    private var pendingFocus = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        topic = Content.get(this).topic(intent.getStringExtra(MainActivity.EXTRA_TOPIC)) ?: return finish()

        val header = LinearLayout(this).apply {
            clipChildren = false
            setPadding(0, dp(8), 0, dp(8))
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label(topic.title(zh), 28f, R.color.on_bg, bold = true).apply { gravity = Gravity.START },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { leftMargin = dp(10) })
            addView(label(getString(R.string.play), 22f, R.color.ink, bold = true).apply {
                setBackgroundResource(R.drawable.tile_bg)
                isFocusable = true
                isClickable = true
                setPadding(dp(24), dp(12), dp(24), dp(12))
                zoomOnFocus()
                setOnClickListener {
                    startActivity(Intent(this@TopicActivity, QuizActivity::class.java).putExtra(MainActivity.EXTRA_TOPIC, topic.id))
                }
            }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(10) })
        }

        topic.items.forEachIndexed { index, item ->
            tiles += cardTile(item).apply { setOnClickListener { openCard(index) } }
        }
        val portrait = resources.displayMetrics.heightPixels > resources.displayMetrics.widthPixels
        val columns = when {
            topic.kind == Content.KIND_HANZI -> if (portrait) 4 else 8
            else -> if (portrait) 3 else 6
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(SAFE_H), dp(SAFE_V), dp(SAFE_H), dp(SAFE_V))
            addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(grid(tiles, columns, tileHeightDp = if (topic.kind == Content.KIND_HANZI) 110 else 140))
        }
        setContentView(scroller(body))
        val focusAt = savedInstanceState?.getInt(KEY_FOCUS_INDEX, -1) ?: -1
        (tiles.getOrNull(focusAt) ?: tiles.firstOrNull())?.focusFirst()
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_PLAY, false)) openCard(0)
    }

    private fun openCard(index: Int) {
        @Suppress("DEPRECATION")
        startActivityForResult(
            Intent(this, CardActivity::class.java)
                .putExtra(MainActivity.EXTRA_TOPIC, topic.id)
                .putExtra(MainActivity.EXTRA_INDEX, index),
            REQUEST_CARD,
        )
    }

    private fun cardTile(item: Item): View = when {
        topic.kind == Content.KIND_HANZI -> tile(null, item.text, 44f, item.sub, sample = 2, picDp = 0)
        item.img != null -> tile(item.img, null, 0f, item.text, sample = 2, picDp = 72)
        else -> tile(null, item.text, 34f, null, sample = 2, picDp = 0)
    }

    @Deprecated("Activity result API needs AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CARD || data == null) return
        // The card chose the next group: this screen gives way to that group's, which opens its first card.
        val next = data.getStringExtra(CardActivity.EXTRA_NEXT_TOPIC)
        if (next != null) {
            startActivity(Intent(this, TopicActivity::class.java).putExtra(MainActivity.EXTRA_TOPIC, next).putExtra(EXTRA_PLAY, true))
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
            finish()
        } else {
            val idx = data.getIntExtra(MainActivity.EXTRA_INDEX, -1)
            pendingFocus = idx
            tiles.getOrNull(idx)?.requestFocus()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!relaunching) pendingFocus = -1
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val focused = tiles.indexOfFirst { it.isFocused }.takeIf { it >= 0 } ?: pendingFocus
        if (focused >= 0) outState.putInt(KEY_FOCUS_INDEX, focused)
    }

    private companion object {
        const val REQUEST_CARD = 1
        const val EXTRA_PLAY = "play"
        const val KEY_FOCUS_INDEX = "focusIndex"
    }
}
