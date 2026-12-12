package cc.gaoxun.kidstv

import kotlin.random.Random

class Round(val target: Int, val options: List<Int>)

object Quiz {
    // Picks distinct targets; each round shows the target among other items of the same topic.
    fun plan(itemCount: Int, rounds: Int, optionCount: Int, rnd: Random): List<Round> {
        require(itemCount >= 2) { "a quiz needs at least 2 items" }
        val n = minOf(rounds, itemCount)
        val k = minOf(optionCount, itemCount)
        return (0 until itemCount).shuffled(rnd).take(n).map { t ->
            val others = (0 until itemCount).filter { it != t }.shuffled(rnd).take(k - 1)
            Round(t, (others + t).shuffled(rnd))
        }
    }
}
