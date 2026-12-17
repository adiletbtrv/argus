package com.project.argus.ui.eyesfree

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EyesFreeLayoutTest {

    @Test
    fun narrowWidthOrLargeFontScale_selectsCompactPortraitWithStackedControlsAndMeta() {
        val narrow = resolveEyesFreeLayout(maxWidthDp = 320, maxHeightDp = 568, fontScale = 1.0f)
        assertEquals(EyesFreeLayoutMode.COMPACT_PORTRAIT, narrow.mode)
        assertEquals(560, narrow.maxContentWidthDp)
        assertEquals(12, narrow.horizontalPaddingDp)
        assertTrue(narrow.stackSecondaryControls)
        assertTrue(narrow.stackTelemetryMeta)
        assertTrue(narrow.actionMinHeightDp >= 112)

        val largeFont = resolveEyesFreeLayout(maxWidthDp = 412, maxHeightDp = 892, fontScale = 1.35f)
        assertEquals(EyesFreeLayoutMode.COMPACT_PORTRAIT, largeFont.mode)
        assertEquals(12, largeFont.horizontalPaddingDp)
        assertTrue(largeFont.stackSecondaryControls)
        assertTrue(largeFont.stackTelemetryMeta)
        assertTrue(largeFont.actionMinHeightDp >= 112)
    }

    @Test
    fun standardPhonePortrait_selectsStandardPortraitWithDynamicActionHeightIn128To220() {
        val phone = resolveEyesFreeLayout(maxWidthDp = 412, maxHeightDp = 892, fontScale = 1.0f)
        assertEquals(EyesFreeLayoutMode.STANDARD_PORTRAIT, phone.mode)
        assertEquals(560, phone.maxContentWidthDp)
        assertEquals(16, phone.horizontalPaddingDp)
        assertFalse(phone.stackSecondaryControls)
        assertFalse(phone.stackTelemetryMeta)
        assertTrue(phone.actionMinHeightDp in 128..220)

        val shortStandard = resolveEyesFreeLayout(maxWidthDp = 360, maxHeightDp = 640, fontScale = 1.0f)
        assertEquals(EyesFreeLayoutMode.STANDARD_PORTRAIT, shortStandard.mode)
        assertTrue(shortStandard.actionMinHeightDp in 128..220)
    }

    @Test
    fun wideShortViewport_selectsLandscapeTwoPaneAndAdaptsMetaToFontScale() {
        val landscape = resolveEyesFreeLayout(maxWidthDp = 800, maxHeightDp = 360, fontScale = 1.0f)
        assertEquals(EyesFreeLayoutMode.LANDSCAPE_TWO_PANE, landscape.mode)
        assertEquals(920, landscape.maxContentWidthDp)
        assertTrue(landscape.stackSecondaryControls)
        assertFalse(landscape.stackTelemetryMeta)
        assertTrue(landscape.actionMinHeightDp >= 112)

        val landscapeLargeFont = resolveEyesFreeLayout(maxWidthDp = 800, maxHeightDp = 360, fontScale = 1.4f)
        assertEquals(EyesFreeLayoutMode.LANDSCAPE_TWO_PANE, landscapeLargeFont.mode)
        assertTrue(landscapeLargeFont.stackTelemetryMeta)
    }

    @Test
    fun wideTallViewport_selectsTabletWideWithUnstackedControlsAndMeta() {
        val tablet = resolveEyesFreeLayout(maxWidthDp = 840, maxHeightDp = 900, fontScale = 1.0f)
        assertEquals(EyesFreeLayoutMode.TABLET_WIDE, tablet.mode)
        assertEquals(920, tablet.maxContentWidthDp)
        assertFalse(tablet.stackSecondaryControls)
        assertFalse(tablet.stackTelemetryMeta)
        assertTrue(tablet.actionMinHeightDp >= 128)

        val boundary = resolveEyesFreeLayout(maxWidthDp = 600, maxHeightDp = 520, fontScale = 1.0f)
        assertEquals(EyesFreeLayoutMode.TABLET_WIDE, boundary.mode)
    }

    @Test
    fun actionMinHeight_neverDropsBelow112dpOnTinyScreens() {
        val tinyPortrait = resolveEyesFreeLayout(maxWidthDp = 320, maxHeightDp = 420, fontScale = 2.0f)
        val tinyLandscape = resolveEyesFreeLayout(maxWidthDp = 600, maxHeightDp = 280, fontScale = 1.0f)

        assertTrue(tinyPortrait.actionMinHeightDp >= 112)
        assertTrue(tinyLandscape.actionMinHeightDp >= 112)
    }
}
