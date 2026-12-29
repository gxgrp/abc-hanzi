package cc.gaoxun.kidstv

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {
    @Test
    fun choicesGoRoundInOrder() {
        assertEquals(4, Settings.next(Settings.PAUSES_S, 2))
        assertEquals(2, Settings.next(Settings.PAUSES_S, 8))
        assertEquals(125, Settings.next(Settings.VOICE_SPEEDS, 100))
        assertEquals(100, Settings.next(Settings.VOICE_SPEEDS, 75))
        assertEquals(0, Settings.next(Settings.COUNTDOWNS_S, 20))
        assertEquals(5, Settings.next(Settings.COUNTDOWNS_S, 0))
    }

    @Test
    fun theGapBetweenLanguagesIsTheSameAtAnyVoiceSpeed() {
        assertEquals(550L + 500, Player.nextStartMs(2000, 100, 500))
        assertEquals(440L + 500, Player.nextStartMs(2000, 125, 500))
        assertEquals(733L + 2000, Player.nextStartMs(2000, 75, 2000))
        assertEquals(0L, Player.nextStartMs(500, 100, 500))
    }

    @Test
    fun anUnknownValueStartsAtTheFirstChoice() {
        assertEquals(2, Settings.next(Settings.PAUSES_S, 3))
    }
}
