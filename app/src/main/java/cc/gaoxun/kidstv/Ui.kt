package cc.gaoxun.kidstv

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import kotlin.math.roundToInt

// TV screens are about 960 x 540 dp; keep content inside the overscan-safe area.
const val SAFE_H = 48
const val SAFE_V = 27

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

@Suppress("DEPRECATION")
fun Context.color(id: Int): Int = resources.getColor(id)

fun Context.label(text: String, sp: Float, colorId: Int, bold: Boolean = false): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
    setTextColor(color(colorId))
    gravity = Gravity.CENTER
    if (bold) typeface = Typeface.DEFAULT_BOLD
}

// Also the view a remote's first key press lands on when the screen started in touch mode.
fun View.focusFirst() {
    if (Build.VERSION.SDK_INT >= 26) isFocusedByDefault = true
    requestFocus()
}

// Shrinks a one-line label until it fits the width.
fun TextView.fitTo(widthPx: Int, maxSp: Float) {
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
    var sp = maxSp
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
    while (sp > 12f && paint.measureText(text.toString()) > widthPx) {
        sp *= 0.9f
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
    }
}

fun View.zoomOnFocus() {
    setOnFocusChangeListener { v, has ->
        val s = if (has) 1.08f else 1f
        v.animate().scaleX(s).scaleY(s).setDuration(120).start()
    }
}

fun Context.button(text: String, sp: Float): TextView = label(text, sp, R.color.ink, bold = true).apply {
    setBackgroundResource(R.drawable.tile_bg)
    isFocusable = true
    isClickable = true
    setPadding(dp(28), dp(14), dp(28), dp(14))
    zoomOnFocus()
}

// A focusable rounded tile with a picture or big text, and an optional caption.
fun Context.tile(img: String?, bigText: String?, bigSp: Float, caption: String?, sample: Int, picDp: Int): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setBackgroundResource(R.drawable.tile_bg)
        isFocusable = true
        isClickable = true
        val pad = dp(8)
        setPadding(pad, pad, pad, pad)
        if (img != null) {
            addView(ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                Images.into(this, img, sample)
            }, LinearLayout.LayoutParams(dp(picDp), dp(picDp)))
        } else if (bigText != null) {
            val big = label(bigText, bigSp, R.color.ink, bold = true).apply { maxLines = 1 }
            addView(big)
            post { big.fitTo(width - paddingLeft - paddingRight, bigSp) }
        }
        if (caption != null) {
            val cap = label(caption, 15f, R.color.ink_soft).apply { maxLines = 2 }
            addView(cap)
            // One word (pinyin) shrinks instead of breaking mid-word.
            if (caption.none { it == ' ' || it == '\n' }) post { cap.fitTo(width - paddingLeft - paddingRight, 15f) }
        }
        zoomOnFocus()
    }

// A vertical scroller whose fading edges keep the focused row clear of the TV's overscan.
fun Context.scroller(content: View): ScrollView = object : ScrollView(this) {
    // A solid fade color avoids an offscreen layer per frame on slow boxes.
    override fun getSolidColor() = color(R.color.bg)
}.apply {
    isFillViewport = true
    clipChildren = false
    clipToPadding = false
    isVerticalFadingEdgeEnabled = true
    setFadingEdgeLength(dp(SAFE_V + 20))
    addView(content, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}

// Lays tiles out in rows of `columns`, padding the last row so tiles keep the same width.
fun Context.grid(tiles: List<View>, columns: Int, tileHeightDp: Int): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    clipChildren = false
    clipToPadding = false
    val gap = dp(10)
    tiles.chunked(columns).forEach { row ->
        val line = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
            clipToPadding = false
        }
        row.forEach { t ->
            line.addView(t, LinearLayout.LayoutParams(0, dp(tileHeightDp), 1f).apply { setMargins(gap, gap, gap, gap) })
        }
        repeat(columns - row.size) {
            line.addView(Space(context), LinearLayout.LayoutParams(0, dp(tileHeightDp), 1f).apply { setMargins(gap, gap, gap, gap) })
        }
        addView(line, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
}
