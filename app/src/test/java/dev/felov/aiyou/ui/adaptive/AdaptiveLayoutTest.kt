package dev.felov.aiyou.ui.adaptive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {
    @Test
    fun `phone portrait and small phone landscape stay single pane`() {
        assertFalse(adaptiveChatSpec(widthDp = 390, heightDp = 844).useTwoPane)
        assertFalse(adaptiveChatSpec(widthDp = 915, heightDp = 411).useTwoPane)
        assertFalse(adaptiveChatSpec(widthDp = 600, heightDp = 960).useTwoPane)
    }

    @Test
    fun `tablet portrait and landscape use two panes`() {
        assertTrue(adaptiveChatSpec(widthDp = 800, heightDp = 1280).useTwoPane)
        assertTrue(adaptiveChatSpec(widthDp = 1280, heightDp = 800).useTwoPane)
        assertTrue(adaptiveChatSpec(widthDp = 960, heightDp = 600).useTwoPane)
    }

    @Test
    fun `pane grows on very wide windows`() {
        assertEquals(288, adaptiveChatSpec(widthDp = 800, heightDp = 1280).paneWidthDp)
        assertEquals(320, adaptiveChatSpec(widthDp = 1000, heightDp = 800).paneWidthDp)
        assertEquals(340, adaptiveChatSpec(widthDp = 1600, heightDp = 1000).paneWidthDp)
    }
}

