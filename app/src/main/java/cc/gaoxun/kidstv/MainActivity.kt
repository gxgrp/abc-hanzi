package cc.gaoxun.kidstv

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// Home: every topic as a tile, grouped into words, English and characters.
class MainActivity : LangActivity() {
    private val scoreLabels = mutableMapOf<String, TextView>()
    private val topicTiles = mutableMapOf<String, View>()
    private lateinit var settingsButton: View
    private lateinit var scores: Scores

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scores = Scores(this)
        val content = Content.get(this)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(SAFE_H), dp(SAFE_V), dp(SAFE_H), dp(SAFE_V))
        }
        // For touch screens and remotes without a Menu key.
        settingsButton = label(getString(R.string.settings_button), 18f, R.color.ink, bold = true).apply {
            setBackgroundResource(R.drawable.tile_bg)
            isFocusable = true
            isClickable = true
            setPadding(dp(20), dp(8), dp(20), dp(8))
            zoomOnFocus()
            setOnClickListener { openSettings() }
        }
        column.addView(LinearLayout(this).apply {
            clipChildren = false
            gravity = android.view.Gravity.END
            addView(settingsButton, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(10) })
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        var first: View? = null
        val sections = listOf(
            Content.SECTION_WORDS to R.string.section_words,
            Content.SECTION_ENGLISH to R.string.section_english,
            Content.SECTION_HANZI to R.string.section_hanzi,
        )
        for ((section, titleId) in sections) {
            val topics = content.topics.filter { it.section == section }
            if (topics.isEmpty()) continue
            column.addView(label(getString(titleId), 24f, R.color.on_bg, bold = true).apply {
                gravity = android.view.Gravity.START
                setPadding(dp(10), dp(12), 0, dp(4))
            })
            val tiles = topics.map { t ->
                tile(t.icon, t.iconText, 30f, t.title(zh), sample = 2, picDp = 64).apply {
                    val score = label("", 14f, R.color.ink_soft)
                    scoreLabels[t.id] = score
                    topicTiles[t.id] = this
                    addView(score)
                    setOnClickListener { startActivity(Intent(this@MainActivity, TopicActivity::class.java).putExtra(EXTRA_TOPIC, t.id)) }
                }
            }
            if (first == null) first = tiles.firstOrNull()
            val columns = if (resources.displayMetrics.heightPixels > resources.displayMetrics.widthPixels) 3 else 6
            column.addView(grid(tiles, columns = columns, tileHeightDp = 150))
        }
        column.addView(label(getString(R.string.credits), 12f, R.color.on_bg_soft).apply { setPadding(0, dp(16), 0, 0) })
        setContentView(scroller(column))
        val restore = savedInstanceState?.getString(KEY_FOCUS_TOPIC)?.let {
            if (it == FOCUS_SETTINGS) settingsButton else topicTiles[it]
        }
        (restore ?: first)?.focusFirst()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val focused = if (::settingsButton.isInitialized && settingsButton.isFocused) {
            FOCUS_SETTINGS
        } else {
            topicTiles.entries.firstOrNull { it.value.isFocused }?.key
        }
        if (focused != null) outState.putString(KEY_FOCUS_TOPIC, focused)
    }

    override fun onResume() {
        super.onResume()
        for ((id, view) in scoreLabels) {
            val best = scores.best(id)
            view.text = if (best == null) "" else getString(R.string.best, best.first, best.second)
        }
    }

    companion object {
        const val EXTRA_TOPIC = "topic"
        const val EXTRA_INDEX = "index"
        private const val KEY_FOCUS_TOPIC = "focusTopic"
        private const val FOCUS_SETTINGS = "__settings__"
    }
}
