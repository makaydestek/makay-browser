package com.makay.browser.browser

import com.makay.browser.ui.isBackSwipe
import org.junit.Assert.*
import org.junit.Test

class MenuNavigationTest {
    @Test fun backRestoresEachMenu() {
        val root = BrowserUiState(tabs = emptyList())
        val menu = root.pushMenu(BrowserSheet.Menu)
        val settings = menu.pushMenu(BrowserSheet.Settings)
        val privacy = settings.pushMenu(BrowserSheet.Privacy)
        assertEquals(settings, privacy.pushMenu(BrowserSheet.Privacy).popMenu())
        assertEquals(menu, privacy.popMenu().popMenu())
        assertEquals(root, menu.popMenu())
        assertEquals(root, root.popMenu())
    }

    @Test fun swipesWorkBothWaysButIgnoreScrollAndShortDrags() {
        for (direction in listOf(-1f, 1f)) {
            assertTrue(isBackSwipe(direction * 100, 12f, 72f))
            assertFalse(isBackSwipe(100f, direction * 200, 72f))
            assertFalse(isBackSwipe(direction * 80, 60f, 72f))
            assertFalse(isBackSwipe(direction * 50, 0f, 72f))
        }
    }
}
