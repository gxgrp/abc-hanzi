package cc.gaoxun.kidstv

import android.content.Context

// Best quiz score per topic, kept on the device.
class Scores(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("scores", Context.MODE_PRIVATE)

    fun best(topicId: String): Pair<Int, Int>? {
        val total = prefs.getInt("total_$topicId", 0)
        return if (total == 0) null else prefs.getInt("best_$topicId", 0) to total
    }

    fun record(topicId: String, score: Int, total: Int) {
        val old = best(topicId)
        if (old == null || score * old.second > old.first * total) {
            prefs.edit().putInt("best_$topicId", score).putInt("total_$topicId", total).apply()
        }
    }
}
