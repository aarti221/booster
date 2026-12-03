package peakride.android.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import peakride.android.ui.nav.NavDestination
import peakride.android.ui.nav.PeakBottomNavigation

class NavigationTest {
    @get:Rule val composeRule = createAndroidComposeRule<peakride.android.MainActivity>()

    @Test
    fun bottomNavigationShowsAllDestinationsAndRoutesClicks() {
        var selected = -1
        composeRule.setContent {
            PeakBottomNavigation(
                items = NavDestination.values().toList(),
                selected = selected,
                onDestinationSelected = { selected = it }
            )
        }
        listOf("HOME", "GAMES", "BOOST", "INSIGHTS", "SETTINGS").forEach {
            composeRule.onNodeWithText(it).assertExists().assertIsDisplayed()
        }
        composeRule.onNodeWithText("GAMES").performClick()
        composeRule.runOnIdle { assertEquals(NavDestination.GAMES.ordinal, selected) }
        composeRule.onNodeWithText("SETTINGS").performClick()
        composeRule.runOnIdle { assertEquals(NavDestination.SETTINGS.ordinal, selected) }
    }
}
