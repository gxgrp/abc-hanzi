package cc.gaoxun.kidstv

import android.content.Context

// Best quiz score per topic, kept on the device.
class Scores(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("scores", Context.MODE_PRIVATE)

    init {
        val from = prefs.getInt(KEY_VERSION, 0)
        if (from < VERSION) {
            val edit = prefs.edit()
            for (key in staleKeys(from, prefs.all.keys)) edit.remove(key)
            edit.putInt(KEY_VERSION, VERSION).apply()
        }
    }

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

    // Drops every best score, keeping the version so nothing is moved again.
    fun clear() {
        prefs.edit().clear().putInt(KEY_VERSION, VERSION).apply()
    }

    companion object {
        const val VERSION = 1
        private const val KEY_VERSION = "version"
        // Games that showed pictures before version 1 and written words since; their old bests don't compare.
        val READING_SINCE_1 = listOf("cvc", "cvc2", "cvc3", "cvcc", "cvcc2", "cvcc3", "cvvcc", "cvvcc2", "cvvcc3")

        // The saved keys to drop when moving from version `from` to VERSION.
        fun staleKeys(from: Int, keys: Set<String>): List<String> {
            if (from >= 1) return emptyList()
            val stale = READING_SINCE_1.flatMap { listOf("best_$it", "total_$it") }.toSet()
            return keys.filter { it in stale }.sorted()
        }
    }
}
