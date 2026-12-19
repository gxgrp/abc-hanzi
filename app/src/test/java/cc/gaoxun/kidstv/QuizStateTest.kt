package cc.gaoxun.kidstv

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizStateTest {
    // Two rounds: find item 2 among 0..3, then item 5 among 4..7.
    private fun game() = QuizState(listOf(Round(2, listOf(0, 1, 2, 3)), Round(5, listOf(5, 4, 6, 7))))

    private fun QuizState.restart() = QuizState.restore(save(), itemCount = 8, optionCount = 4)!!

    @Test
    fun answersCountOnlyOnceTheQuestionIsHeard() {
        val q = game()
        assertEquals(QuizState.Answer.IGNORED, q.answer(2))
        assertEquals(QuizState.Phase.ASKING, q.phase)
        q.markHeard()
        assertEquals(QuizState.Answer.RIGHT, q.answer(2))
        assertEquals(1, q.score)
    }

    @Test
    fun noAnswerCountsWhileTheQuestionIsSaidAgain() {
        val q = game()
        q.markHeard()
        q.startAsking() // replay, or onResume in the same activity
        assertFalse(q.heard)
        assertEquals(QuizState.Answer.IGNORED, q.answer(2))
        assertEquals(QuizState.Answer.IGNORED, q.answer(0))
        assertTrue(q.firstTry)
        assertTrue(q.wrong.isEmpty())
        q.markHeard()
        assertEquals(QuizState.Answer.RIGHT, q.answer(2))
        assertEquals(1, q.score)
    }

    @Test
    fun heldOkCannotAnswerTheNextRoundsForTheChild() {
        val q = game()
        q.markHeard()
        q.answer(2)
        assertFalse(q.advance())
        // Tile 0 has the focus in the new round; it is the right answer but the question hasn't been said yet.
        repeat(5) { assertEquals(QuizState.Answer.IGNORED, q.answer(0)) }
        assertEquals(1, q.round)
        assertEquals(1, q.score)
    }

    @Test
    fun aWrongTileCostsTheStarAndTheQuestionIsAskedAgain() {
        val q = game()
        q.markHeard()
        assertEquals(QuizState.Answer.WRONG, q.answer(0))
        assertEquals(setOf(0), q.wrong)
        assertEquals(QuizState.Answer.IGNORED, q.answer(2))
        q.markHeard()
        assertEquals(QuizState.Answer.RIGHT, q.answer(2))
        assertEquals(0, q.score)
        assertEquals(QuizState.Answer.IGNORED, q.answer(2)) // the praise is playing
        q.advance()
        assertTrue(q.firstTry)
        assertTrue(q.wrong.isEmpty())
    }

    @Test
    fun theMoveOnHappensOnceAndScoresOnce() {
        val q = game()
        q.markHeard()
        q.answer(2)
        assertFalse(q.advance())
        assertFalse(q.advance()) // a second call (praise callback and onResume) does nothing
        assertEquals(1, q.round)
        q.markHeard()
        q.answer(0)
        assertTrue(q.advance())
        assertEquals(QuizState.Phase.DONE, q.phase)
        assertFalse(q.advance())
        assertEquals(2, q.score)
        assertEquals(QuizState.Answer.IGNORED, q.answer(0))
    }

    @Test
    fun aRestartKeepsTheGameButAsksTheQuestionAgain() {
        val q = game()
        q.markHeard()
        q.answer(1)
        q.markHeard()
        q.answer(3)
        val r = q.restart()
        assertEquals(q.rounds.map { it.target to it.options }, r.rounds.map { it.target to it.options })
        assertEquals(0, r.round)
        assertEquals(0, r.score)
        assertFalse(r.firstTry)
        assertEquals(setOf(1, 3), r.wrong)
        assertEquals(QuizState.Phase.ASKING, r.phase)
        assertFalse(r.heard)
        assertEquals(QuizState.Answer.IGNORED, r.answer(2))
        r.markHeard()
        assertEquals(QuizState.Answer.RIGHT, r.answer(2))
        assertEquals(0, r.score)
    }

    @Test
    fun aRestartDuringThePraiseStillMovesOnOnce() {
        val q = game()
        q.markHeard()
        q.answer(2)
        val r = q.restart()
        assertEquals(QuizState.Phase.PRAISE, r.phase)
        assertEquals(1, r.score)
        assertFalse(r.advance())
        assertEquals(1, r.round)
        assertEquals(1, r.score)
        assertEquals(QuizState.Phase.ASKING, r.phase)
    }

    @Test
    fun aRestartOnTheScoreStaysThere() {
        val q = game()
        q.markHeard(); q.answer(2); q.advance()
        q.markHeard(); q.answer(0); q.advance()
        val r = q.restart()
        assertEquals(QuizState.Phase.DONE, r.phase)
        assertEquals(2, r.score)
        assertFalse(r.advance())
        assertArrayEquals(q.save(), r.save())
    }

    @Test
    fun missingOrBrokenSavesStartANewGame() {
        val good = game().save()
        assertNull(QuizState.restore(null, 8, 4))
        assertNull(QuizState.restore(IntArray(0), 8, 4))
        assertNull(QuizState.restore(good.copyOf().also { it[0] = 99 }, 8, 4)) // another version
        assertNull(QuizState.restore(good, itemCount = 6, optionCount = 4)) // the topic has fewer items now
        assertNull(QuizState.restore(good.copyOf(good.size - 1), 8, 4))
        assertNull(QuizState.restore(good + 0, 8, 4))
        assertNull(QuizState.restore(good.copyOf().also { it[1] = 2 }, 8, 4)) // round past the end while asking
        assertNull(QuizState.restore(good.copyOf().also { it[2] = 1 }, 8, 4)) // a star before any answer
        assertNull(QuizState.restore(good.copyOf().also { it[5] = 1 shl 4 }, 8, 4)) // a wrong tile that isn't there
        assertNull(QuizState.restore(good.copyOf().also { it[7] = 4 }, 8, 4)) // the target is not an option
    }

    @Test
    fun aPlannedGameSurvivesARestart() {
        val q = QuizState(Quiz.plan(List(20) { "s$it" }, rounds = 10, optionCount = 4, rnd = kotlin.random.Random(3)))
        val r = QuizState.restore(q.save(), itemCount = 20, optionCount = 4)!!
        assertEquals(q.rounds.map { it.target to it.options }, r.rounds.map { it.target to it.options })
    }
}
