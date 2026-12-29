package cc.gaoxun.kidstv

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizTest {
    private fun distinct(n: Int) = List(n) { "s$it" }

    @Test
    fun roundsHaveDistinctTargetsAndOptions() {
        repeat(50) { seed ->
            val rounds = Quiz.plan(distinct(26), rounds = 10, optionCount = 4, rnd = Random(seed))
            assertEquals(10, rounds.size)
            assertEquals(10, rounds.map { it.target }.toSet().size)
            for (r in rounds) {
                assertEquals(4, r.options.size)
                assertEquals(4, r.options.toSet().size)
                assertTrue(r.target in r.options)
                assertTrue(r.options.all { it in 0 until 26 })
            }
        }
    }

    @Test
    fun soundAlikesAreNeverOfferedTogether() {
        // 0 and 1 sound the same (他/她), as do 2 and 3 (to/two).
        val sounds = listOf("ta", "ta", "to", "to", "a", "b", "c")
        repeat(200) { seed ->
            for (r in Quiz.plan(sounds, rounds = 7, optionCount = 4, rnd = Random(seed))) {
                assertEquals(r.options.size, r.options.map { sounds[it] }.toSet().size)
                assertEquals(4, r.options.size)
            }
        }
    }

    @Test
    fun smallTopicsUseEveryItem() {
        val rounds = Quiz.plan(distinct(3), rounds = 10, optionCount = 4, rnd = Random(1))
        assertEquals(3, rounds.size)
        assertEquals(setOf(0, 1, 2), rounds.map { it.target }.toSet())
        assertTrue(rounds.all { it.options.size == 3 })
    }

    @Test(expected = IllegalArgumentException::class)
    fun oneItemIsNotAQuiz() {
        Quiz.plan(distinct(1), rounds = 10, optionCount = 4, rnd = Random(1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun onlyOneDistinctSoundIsNotAQuiz() {
        Quiz.plan(listOf("same", "same"), rounds = 10, optionCount = 4, rnd = Random(1))
    }
}
