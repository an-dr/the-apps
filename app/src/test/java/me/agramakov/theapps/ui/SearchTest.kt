package me.agramakov.theapps.ui

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import me.agramakov.theapps.Phone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest : DrawerTest() {
    private fun type(t: String) = t.forEach { tapIcon(if (it == ' ') "Space" else it.toString()) }
    private fun search() { open(); tapIcon("Search"); assertShows("Search ${apps.size} apps") }

    @Test fun typeAndOpen() {
        search(); type("map"); waitFor("result") { shows("Maps") && !shows("Bank") }
        tapIcon("Open")
        assertEquals(listOf("Maps"), launched); assertEquals(listOf(key("Maps")), config.recentSearches)
    }

    @Test fun recentAppsAreOfferedFirstButNotHiddenOnes() {
        config = config.copy(recentSearches = listOf(key("Radio"), key("Clock")), hiddenPackages = setOf("com.clock"))
        search(); assertShows("Recent searches"); assertGone("Clock")
        tap("Radio"); assertEquals(listOf("Radio"), launched)
    }

    @Test fun noMatchGoesToTheStore() {
        search(); assertShows("Type an app's name or initials"); type("zz q"); waitFor("no match") { shows("No app matches", true) }
        tapIcon("Store")
        assertTrue(Phone.nextActivity()!!.data.toString().contains("zz%20q")); assertEquals(1, closed)
    }

    @Test fun storeRowUnderResults() {
        search(); type("ma"); waitFor("result") { shows("Search Play Store for", true) }
        text("Search Play Store for", true).performTouchInput { click() }; settle()
        assertEquals("market", Phone.nextActivity()?.data?.scheme)
    }

    @Test fun keyboardKeys() {
        search(); tapIcon("Digits"); type("12"); tapIcon("Letters"); type(" a "); assertShows("12 a ")
        icon("Backspace").performTouchInput { down(center); advanceEventTime(460); up() }; settle()
        assertFalse(shows("12 a "))
        tapIcon("Clear"); assertShows("Search ${apps.size} apps"); tapIcon("Close search"); assertFalse(showsIcon("Close search"))
    }

    @Test fun systemKeyboard() {
        search(); tapIcon("Use system keyboard")
        val field = ui.onAllNodes(hasSetTextAction())[0]
        field.performTextReplacement("notes"); waitFor("result") { shows("Notes") }
        field.performImeAction(); settle(); assertEquals(listOf("Notes"), launched)
        tapIcon("Clear"); tapIcon("Use the drawer's keyboard"); assertTrue(showsIcon("Space"))
    }

    @Test fun resultMenu() { search(); type("ma"); waitFor("result") { shows("Maps") }; press(text("Maps")); assertShows("App info") }

    @Test fun startsWithTheSystemKeyboardIfChosen() { config = config.copy(inAppKeyboard = false, columnsPortrait = 5, inAppAnimations = false); search(); assertFalse(showsIcon("Space")) }
}
