package za.co.stratatrace.mobile.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import za.co.stratatrace.mobile.ui.navigation.Routes

class BottomNavigationTest {
    @Test
    fun settingsRemainsAccessibleFromEveryMainTab() {
        assertTrue(isBottomDestinationSelected(Routes.SETTINGS, Routes.SETTINGS))
        assertFalse(isBottomDestinationSelected(Routes.PORTFOLIO, Routes.SETTINGS))
        assertFalse(isBottomDestinationSelected(Routes.STRUCTURES, Routes.SETTINGS))
        assertFalse(isBottomDestinationSelected(Routes.INSPECT_HOME, Routes.SETTINGS))
        assertFalse(isBottomDestinationSelected(Routes.OFFLINE_QUEUE, Routes.SETTINGS))
    }

    @Test
    fun navigatingBackToPortfolioFromActivitySelectsPortfolio() {
        assertTrue(isBottomDestinationSelected(Routes.PORTFOLIO, Routes.PORTFOLIO))
        assertFalse(isBottomDestinationSelected(Routes.NOTIFICATIONS, Routes.PORTFOLIO))
    }

    @Test
    fun selectedDestinationMatchesItsRootRoute() {
        assertTrue(
            isBottomDestinationSelected(
                Routes.PORTFOLIO,
                Routes.PORTFOLIO
            )
        )
        assertFalse(
            isBottomDestinationSelected(
                Routes.STRUCTURES,
                Routes.PORTFOLIO
            )
        )
    }
}
