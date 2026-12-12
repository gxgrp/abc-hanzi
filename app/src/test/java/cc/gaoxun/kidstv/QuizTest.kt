package cc.gaoxun.kidstv

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizTest {
    @Test
    fun roundsHaveDistinctTargetsAndOptions() {
        repeat(50) { seed ->
            val rounds = Quiz.plan(itemCount = 26, rounds = 10, optionCount = 4, rnd = Random(seed))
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
    fun smallTopicsUseEveryItem() {
        val rounds = Quiz.plan(itemCount = 3, rounds = 10, optionCount = 4, rnd = Random(1))
        assertEquals(3, rounds.size)
        assertEquals(setOf(0, 1, 2), rounds.map { it.target }.toSet())
        assertTrue(rounds.all { it.options.size == 3 })
    }

    @Test(expected = IllegalArgumentException::class)
    fun oneItemIsNotAQuiz() {
        Quiz.plan(itemCount = 1, rounds = 10, optionCount = 4, rnd = Random(1))
    }
}
