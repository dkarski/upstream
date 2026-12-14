package dev.dkarski.upstream.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PaginationTest {
    @Test fun `the pieces of a text give the text back`() {
        val text = "One. Two!\n\nThree… About 1,5 km? Four"
        assertEquals(text, sentences(text).joinToString(""))
        assertEquals(listOf("One. ", "Two!\n", "\nThree… ", "About 1,5 km? ", "Four"), sentences(text))
    }

    @Test fun `everything that fits stays on one screen`() {
        assertEquals(listOf(listOf(1, 2, 3)), paginate(listOf(1, 2, 3)) { _, u -> u.sum() <= 6 })
    }

    @Test fun `the rest moves on, in order, and a tall unit keeps a screen of its own`() {
        assertEquals(listOf(listOf(3, 3), listOf(9), listOf(2)), paginate(listOf(3, 3, 9, 2)) { _, u -> u.sum() <= 6 })
    }

    @Test fun `the first screen stays empty when its own content leaves no room`() {
        assertEquals(listOf(emptyList(), listOf(4, 2)), paginate(listOf(4, 2)) { screen, u -> u.sum() <= if (screen == 0) 3 else 6 })
    }
}
