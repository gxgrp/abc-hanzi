package cc.gaoxun.kidstv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentTest {
    private fun topic(id: String, section: String) = Topic(id, section, Content.KIND_HANZI, id, id, null, id, emptyList())

    private val a1 = topic("a1", "a")
    private val a2 = topic("a2", "a")
    private val b1 = topic("b1", "b")
    private val a3 = topic("a3", "a")
    private val content = Content(listOf(a1, a2, b1, a3), 10, emptyMap())

    @Test
    fun autoplayGoesOnWithinTheSection() {
        val (next, auto) = content.nextInSection(a2)
        assertEquals(a3, next)
        assertTrue(auto)
    }

    @Test
    fun autoplayStopsAtTheSectionsEndButNextStillOffersTheFirstGroup() {
        val (next, auto) = content.nextInSection(a3)
        assertEquals(a1, next)
        assertFalse(auto)
    }

    @Test
    fun aSectionOfOneGroupHasNoNext() {
        val (next, auto) = content.nextInSection(b1)
        assertNull(next)
        assertFalse(auto)
    }
}
