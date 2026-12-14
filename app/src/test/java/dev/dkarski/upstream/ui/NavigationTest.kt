package dev.dkarski.upstream.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigationTest {
    @Test fun `the game is the start screen and leaves the app`() {
        assertNull(Screen.Game.parent())
    }

    @Test fun `catalog and settings return to the game`() {
        listOf(Screen.Catalog, Screen.Settings).forEach { assertEquals(Screen.Game, it.parent()) }
    }

    @Test fun `every row of settings returns to settings`() {
        listOf(Screen.HowToPlay, Screen.Control, Screen.Language, Screen.About, Screen.TipJar).forEach { assertEquals(Screen.Settings, it.parent()) }
    }

    @Test fun `about pages return to about`() {
        listOf(Screen.AboutPrivacy, Screen.AboutTerms, Screen.AboutLicenses).forEach { assertEquals(Screen.About, it.parent()) }
    }

    @Test fun `every screen reaches the game`() {
        Screen.entries.forEach { start ->
            var screen = start
            repeat(Screen.entries.size) { screen.parent()?.let { screen = it } }
            assertEquals(Screen.Game, screen)
        }
    }
}
