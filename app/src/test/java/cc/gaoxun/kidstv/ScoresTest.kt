package cc.gaoxun.kidstv

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoresTest {
    private val saved = setOf(
        "best_cvc", "total_cvc", "best_cvvcc3", "total_cvvcc3",
        "best_animals", "total_animals", "best_letters", "total_letters", "best_hz-numbers", "total_hz-numbers",
    )

    @Test
    fun movingToVersion1DropsOnlyThePictureBestsOfTheReadingGames() {
        assertEquals(listOf("best_cvc", "best_cvvcc3", "total_cvc", "total_cvvcc3"), Scores.staleKeys(0, saved))
    }

    @Test
    fun theMoveHappensOnce() {
        assertTrue(Scores.staleKeys(1, saved).isEmpty())
        assertTrue(Scores.staleKeys(Scores.VERSION, saved).isEmpty())
    }

    @Test
    fun aFreshInstallHasNothingToDrop() {
        assertTrue(Scores.staleKeys(0, emptySet()).isEmpty())
    }

    @Test
    fun theDroppedGamesAreTheWrittenWordPhonicsTopics() {
        // Unit tests run in the app module; the topic ids stay as they were, but cvvcc3 was dropped in 1.9.0.
        val json = File("src/main/assets/content.json").readText()
        for (id in Scores.READING_SINCE_1 - "cvvcc3") assertTrue(id, json.contains("\"id\": \"$id\""))
    }
}
