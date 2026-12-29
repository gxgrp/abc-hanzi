package cc.gaoxun.kidstv

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import org.json.JSONObject

// A character written stroke by stroke in a 田 grid, from Make Me a Hanzi stroke data.
class StrokeView(ctx: Context) : View(ctx) {
    private class Stroke(val outline: Path, val median: PathMeasure, val startMs: Long, val endMs: Long)

    private var strokes = emptyList<Stroke>()
    private var startedAt = 0L
    private var paused = false
    private var pausedElapsed = 0L
    private val box = RectF()
    private val borderBox = RectF()
    private val dash = context.dp(8).toFloat()
    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.tile) }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.color(R.color.grid_line)
        style = Paint.Style.STROKE
        strokeWidth = context.dp(3).toFloat()
    }
    private val midPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.color(R.color.grid_line)
        style = Paint.Style.STROKE
        strokeWidth = context.dp(2).toFloat()
        pathEffect = DashPathEffect(floatArrayOf(dash, dash * 0.75f), 0f)
    }
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.stroke_guide) }
    private val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.color(R.color.ink) }
    private val penPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.color(R.color.stroke_active)
        style = Paint.Style.STROKE
        strokeWidth = PEN_WIDTH
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val partial = Path()

    // Loads the strokes of `ch` and starts writing it; false when there is no data for it.
    fun show(ch: String): Boolean {
        contentDescription = ch
        strokes = load(ch)
        replay()
        return strokes.isNotEmpty()
    }

    private fun elapsed(): Long = if (paused) pausedElapsed else SystemClock.uptimeMillis() - startedAt

    // Time left until the last stroke is written.
    fun remainingMs(): Long = maxOf(0L, (strokes.lastOrNull()?.endMs ?: 0L) - elapsed())

    fun pause() {
        if (paused) return
        pausedElapsed = SystemClock.uptimeMillis() - startedAt
        paused = true
    }

    fun resume() {
        if (!paused) return
        startedAt = SystemClock.uptimeMillis() - pausedElapsed
        paused = false
        invalidate()
    }

    fun replay() {
        paused = false
        pausedElapsed = 0L
        startedAt = SystemClock.uptimeMillis()
        invalidate()
    }

    private fun load(ch: String): List<Stroke> {
        val o = try {
            context.assets.open("strokes/%x.json".format(ch.codePointAt(0))).use { JSONObject(it.readBytes().toString(Charsets.UTF_8)) }
        } catch (_: Exception) {
            return emptyList()
        }
        val outlines = o.getJSONArray("strokes")
        val medians = o.getJSONArray("medians")
        var t = LEAD_MS
        return List(outlines.length()) { i ->
            val median = Path()
            val points = medians.getJSONArray(i)
            for (p in 0 until points.length()) {
                val xy = points.getJSONArray(p)
                val x = xy.getDouble(0).toFloat()
                val y = TOP - xy.getDouble(1).toFloat()
                if (p == 0) median.moveTo(x, y) else median.lineTo(x, y)
            }
            val measure = PathMeasure(median, false)
            val ms = BASE_MS + (measure.length * MS_PER_UNIT).toLong()
            Stroke(svgPath(outlines.getString(i)), measure, t, t + ms).also { t += ms + GAP_MS }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val side = minOf(width, height).toFloat()
        box.set((width - side) / 2, (height - side) / 2, (width + side) / 2, (height + side) / 2)
        val r = context.dp(12).toFloat()
        canvas.drawRoundRect(box, r, r, tilePaint)
        val inset = borderPaint.strokeWidth / 2
        canvas.drawLine(box.left + inset, box.centerY(), box.right - inset, box.centerY(), midPaint)
        canvas.drawLine(box.centerX(), box.top + inset, box.centerX(), box.bottom - inset, midPaint)
        borderBox.set(box)
        borderBox.inset(inset, inset)
        canvas.drawRoundRect(borderBox, r, r, borderPaint)
        if (strokes.isEmpty()) return

        val pad = side * 0.06f
        val scale = (side - 2 * pad) / SIZE
        canvas.save()
        canvas.translate(box.left + pad, box.top + pad)
        canvas.scale(scale, scale)
        val now = elapsed()
        for (s in strokes) {
            when {
                now >= s.endMs -> canvas.drawPath(s.outline, inkPaint)
                now > s.startMs -> {
                    canvas.drawPath(s.outline, guidePaint)
                    partial.reset()
                    val f = (now - s.startMs).toFloat() / (s.endMs - s.startMs)
                    s.median.getSegment(0f, f * s.median.length, partial, true)
                    canvas.save()
                    canvas.clipPath(s.outline)
                    canvas.drawPath(partial, penPaint)
                    canvas.restore()
                }
                else -> canvas.drawPath(s.outline, guidePaint)
            }
        }
        canvas.restore()
        if (!paused && now < strokes.last().endMs) postInvalidateOnAnimation()
    }

    private companion object {
        // Make Me a Hanzi draws in a 1024 box with y up from 900 at the top.
        const val SIZE = 1024f
        const val TOP = 900f
        const val PEN_WIDTH = 180f
        const val LEAD_MS = 500L
        const val BASE_MS = 400L
        const val MS_PER_UNIT = 1.1f
        const val GAP_MS = 300L

        private val TOKEN = Regex("[MLQCZ]|-?[0-9.]+")

        fun svgPath(d: String): Path {
            val tokens = TOKEN.findAll(d).map { it.value }.toList()
            val path = Path()
            var i = 0
            fun num() = tokens[i++].toFloat()
            fun x() = num()
            fun y() = TOP - num()
            while (i < tokens.size) {
                when (tokens[i++]) {
                    "M" -> path.moveTo(x(), y())
                    "L" -> path.lineTo(x(), y())
                    "Q" -> path.quadTo(x(), y(), x(), y())
                    "C" -> path.cubicTo(x(), y(), x(), y(), x(), y())
                    "Z" -> path.close()
                }
            }
            return path
        }
    }
}
