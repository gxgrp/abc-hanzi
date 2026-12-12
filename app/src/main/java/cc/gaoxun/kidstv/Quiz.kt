package cc.gaoxun.kidstv

import kotlin.random.Random

class Round(val target: Int, val options: List<Int>)

object Quiz {
    // Picks distinct targets; the other options never sound like the target (他/她, to/two).
    fun plan(sounds: List<String>, rounds: Int, optionCount: Int, rnd: Random): List<Round> {
        val itemCount = sounds.size
        require(itemCount >= 2) { "a quiz needs at least 2 items" }
        val n = minOf(rounds, itemCount)
        return (0 until itemCount).shuffled(rnd).take(n).map { t ->
            val unlike = (0 until itemCount).filter { sounds[it] != sounds[t] }
            val others = unlike.shuffled(rnd).distinctBy { sounds[it] }.take(optionCount - 1)
            Round(t, (others + t).shuffled(rnd))
        }
    }
}
