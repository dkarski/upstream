package dev.dkarski.upstream.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File

class CatalogTest {
    private val shipped = Catalog.parse(File("src/main/assets/places.txt").readText(), 120)

    @Test fun `shipped places are five of 24 and cover every puzzle once`() {
        assertEquals(5, shipped.places.size)
        assertEquals(List(5) { 24 }, shipped.places.map { it.levelIds.size })
        assertEquals(120, shipped.size)
    }

    @Test fun `numbers count within the place`() {
        assertEquals(1, shipped.numberOf(0))
        assertEquals(24, shipped.numberOf(23))
        assertEquals(1, shipped.numberOf(24))
        assertEquals(1, shipped.placeIndexOf(30))
    }

    @Test fun `next crosses places and stops after the last puzzle`() {
        assertEquals(24, shipped.next(23))
        assertEquals(119, shipped.next(118))
        assertNull(shipped.next(119))
    }

    @Test fun `paging places is circular in both directions`() {
        assertEquals(4, shipped.placeBefore(0))
        assertEquals(0, shipped.placeAfter(4))
        assertEquals(1, shipped.placeAfter(0))
    }

    @Test fun `the assignment is independent of ids and can be reshuffled`() {
        val c = Catalog.parse("b 3-5\na 0-2,6-8 # comment\n", 9)
        assertEquals(listOf("b", "a"), c.places.map { it.key })
        assertEquals(0, c.next(5))   // the order follows the file: b first, then a
        assertNull(c.next(8))
        assertEquals(6, c.numberOf(8))
    }

    @Test fun `a missing or doubled puzzle is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { Catalog.parse("a 0-2", 4) }
        assertThrows(IllegalArgumentException::class.java) { Catalog.parse("a 0-2\nb 2-3", 4) }
    }
}

class SpeciesTest {
    private val catalog = Catalog.parse(File("src/main/assets/places.txt").readText(), 120)
    private val species = Species.parse(File("src/main/assets/species.txt").readText())

    @Test fun `every place has illustrations and every file exists`() {
        catalog.places.forEach { place ->
            val s = species.getValue(place.key)
            listOf(s.fish2, s.fish3, s.plant2, s.plant3, Species.HERO).forEach { name ->
                listOf("normal", "selected").forEach { state ->
                    assertEquals("$name/$state", true, File("src/main/assets/chapter-family/$name/bold-$state.png").isFile)
                }
            }
        }
    }

    @Test fun `piece kinds map to the four slots`() {
        val s = species.getValue("gdansk_bay")
        assertEquals("ciernik", s.forPiece(2, true)); assertEquals("ciosa", s.forPiece(3, true))
        assertEquals("widlik", s.forPiece(2, false)); assertEquals("grzebieniasta", s.forPiece(3, false))
    }
}
