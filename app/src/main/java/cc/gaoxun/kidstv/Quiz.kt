package cc.gaoxun.kidstv

import kotlin.random.Random

class Round(val target: Int, val options: List<Int>)

object Quiz {
    // Picks distinct targets; the other options never sound like the target (他/她, to/two).
    fun plan(sounds: List<String>, rounds: Int, optionCount: Int, rnd: Random): List<Round> {
        val itemCount = sounds.size
        require(sounds.toSet().size >= 2) { "a quiz needs at least 2 different sounds" }
        val n = minOf(rounds, itemCount)
        return (0 until itemCount).shuffled(rnd).take(n).map { t ->
            val unlike = (0 until itemCount).filter { sounds[it] != sounds[t] }
            val others = unlike.shuffled(rnd).distinctBy { sounds[it] }.take(optionCount - 1)
            Round(t, (others + t).shuffled(rnd))
        }
    }
}

// One game's progress; answers count only once the question has been heard. save() and restore() keep it across a restart.
class QuizState(val rounds: List<Round>) {
    enum class Phase { ASKING, PRAISE, DONE }
    enum class Answer { IGNORED, WRONG, RIGHT }

    var round = 0
        private set
    var score = 0
        private set
    var firstTry = true
        private set
    var phase = Phase.ASKING
        private set
    // Positions of the tiles already picked wrong in this round.
    val wrong = sortedSetOf<Int>()
    // Not saved: after a restart the question is asked again before an answer counts.
    var heard = false
        private set

    val current: Round get() = rounds[round.coerceAtMost(rounds.size - 1)]

    // The question is being said (again): answers wait until it has been heard.
    fun startAsking() {
        heard = false
    }

    fun markHeard() {
        if (phase == Phase.ASKING) heard = true
    }

    fun answer(position: Int): Answer {
        if (phase != Phase.ASKING || !heard) return Answer.IGNORED
        val idx = current.options.getOrNull(position) ?: return Answer.IGNORED
        if (idx == current.target) {
            if (firstTry) score++
            phase = Phase.PRAISE
            return Answer.RIGHT
        }
        firstTry = false
        wrong += position
        heard = false
        return Answer.WRONG
    }

    // After the praise: the next round, or the end. Returns true when this ended the game.
    fun advance(): Boolean {
        if (phase != Phase.PRAISE) return false
        round++
        firstTry = true
        wrong.clear()
        heard = false
        phase = if (round < rounds.size) Phase.ASKING else Phase.DONE
        return phase == Phase.DONE
    }

    fun save(): IntArray {
        val out = mutableListOf(VERSION, round, score, if (firstTry) 1 else 0, phase.ordinal, wrong.fold(0) { m, p -> m or (1 shl p) }, rounds.size)
        for (r in rounds) {
            out += r.target
            out += r.options.size
            out += r.options
        }
        return out.toIntArray()
    }

    companion object {
        private const val VERSION = 1

        // Null when the saved game is missing, from another version or doesn't fit a topic of itemCount items.
        fun restore(data: IntArray?, itemCount: Int, optionCount: Int): QuizState? {
            if (data == null || data.size < 7 || data[0] != VERSION) return null
            val n = data[6]
            if (n !in 1..itemCount) return null
            val rounds = ArrayList<Round>(n)
            var at = 7
            repeat(n) {
                if (at + 2 > data.size) return null
                val target = data[at]
                val size = data[at + 1]
                if (size !in 2..optionCount || at + 2 + size > data.size) return null
                val options = data.copyOfRange(at + 2, at + 2 + size).toList()
                if (options.any { it !in 0 until itemCount } || options.toSet().size != size || target !in options) return null
                rounds += Round(target, options)
                at += 2 + size
            }
            if (at != data.size) return null
            val phase = Phase.entries.getOrNull(data[4]) ?: return null
            val round = data[1]
            val score = data[2]
            val wrongMask = data[5]
            if (phase == Phase.DONE && round != n || phase != Phase.DONE && round !in 0 until n) return null
            if (score !in 0..(if (phase == Phase.PRAISE) round + 1 else round)) return null
            if (wrongMask < 0 || wrongMask shr rounds[minOf(round, n - 1)].options.size != 0) return null
            return QuizState(rounds).apply {
                this.round = round
                this.score = score
                firstTry = data[3] == 1
                this.phase = phase
                for (p in 0 until 31) if (wrongMask and (1 shl p) != 0) wrong += p
            }
        }
    }
}
