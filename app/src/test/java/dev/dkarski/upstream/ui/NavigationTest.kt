package dev.dkarski.upstream.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigationTest {
    @Test fun `home leaves the app and settings returns home`() {
        assertNull(Screen.Home.parent())
        assertEquals(Screen.Home, Screen.Settings.parent())
    }

    @Test fun `settings screens return to settings`() {
        listOf(Screen.Language, Screen.About, Screen.TipJar).forEach { assertEquals(Screen.Settings, it.parent()) }
    }

    @Test fun `about pages return to about`() {
        listOf(Screen.AboutPrivacy, Screen.AboutTerms, Screen.AboutLicenses).forEach { assertEquals(Screen.About, it.parent()) }
    }

    @Test fun `every screen reaches home`() {
        Screen.entries.forEach { start ->
            var screen = start
            repeat(Screen.entries.size) { screen.parent()?.let { screen = it } }
            assertEquals(Screen.Home, screen)
        }
    }
}
