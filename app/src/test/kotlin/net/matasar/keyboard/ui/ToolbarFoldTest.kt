package net.matasar.keyboard.ui

import net.matasar.keyboard.settings.ToolbarButtonId
import net.matasar.keyboard.settings.ToolbarLayout
import net.matasar.keyboard.settings.ToolbarSide
import net.matasar.keyboard.settings.foldSide
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ToolbarFoldTest {

    @Test
    fun `settings gear remains exactly once on either folded side without altering expanded order`() {
        val settings = ToolbarButtonId.SETTINGS
        val leftGear = ToolbarLayout(
            left = listOf(ToolbarButtonId.PASSWORDS, settings, ToolbarButtonId.MACROS),
            right = listOf(ToolbarButtonId.PASTE, ToolbarButtonId.HIDE),
        )
        val rightGear = leftGear.moveToOtherSide(settings)
        for ((layout, side) in listOf(leftGear to ToolbarSide.LEFT, rightGear to ToolbarSide.RIGHT)) {
            assertEquals(side, layout.settingsGearSide())
            assertEquals(side, foldSide(layout.left, layout.right))
            val foldedLeft = layout.left.visibleWhenFolded(side == ToolbarSide.LEFT)
            val foldedRight = layout.right.visibleWhenFolded(side == ToolbarSide.RIGHT)
            assertEquals(1, (foldedLeft + foldedRight).count { it == settings })
            assertEquals(listOf(settings), layout.side(side).visibleWhenFolded(true))
            assertEquals(emptyList(), layout.side(if (side == ToolbarSide.LEFT) ToolbarSide.RIGHT else ToolbarSide.LEFT).visibleWhenFolded(true))
            assertEquals(layout.left, layout.left.visibleWhenFolded(false))
            assertEquals(layout.right, layout.right.visibleWhenFolded(false))
        }
    }

    @Test
    fun `folding the side without settings retains the other side unchanged`() {
        val layout = ToolbarLayout(
            left = listOf(ToolbarButtonId.SETTINGS),
            right = listOf(ToolbarButtonId.PASTE, ToolbarButtonId.MACROS),
        )
        assertEquals(ToolbarSide.RIGHT, foldSide(layout.left, layout.right))
        assertEquals(layout.left, layout.left.visibleWhenFolded(false))
        assertEquals(emptyList(), layout.right.visibleWhenFolded(true))
        assertEquals(ToolbarSide.LEFT, layout.settingsGearSide())
    }

    @Test
    fun `an open sheet unfolds whichever side holds its button, including a folded right side`() {
        val left = listOf(ToolbarButtonId.PASTE, ToolbarButtonId.HIDE)
        val right = listOf(ToolbarButtonId.SETTINGS, ToolbarButtonId.PASSWORDS, ToolbarButtonId.MACROS)
        assertEquals(ToolbarSide.RIGHT, foldSide(left, right))

        assertTrue(right.hasOpenSheet(sheetOpen = false, macroSheetOpen = false, settingsSheetOpen = true))
        assertTrue(right.hasOpenSheet(sheetOpen = true, macroSheetOpen = false, settingsSheetOpen = false))
        assertTrue(right.hasOpenSheet(sheetOpen = false, macroSheetOpen = true, settingsSheetOpen = false))
        assertFalse(right.hasOpenSheet(sheetOpen = false, macroSheetOpen = false, settingsSheetOpen = false))
        assertFalse(left.hasOpenSheet(sheetOpen = true, macroSheetOpen = true, settingsSheetOpen = true))

        val rightWithEmoji = listOf(ToolbarButtonId.PASTE, ToolbarButtonId.HIDE, ToolbarButtonId.EMOJI)
        assertTrue(rightWithEmoji.hasOpenSheet(sheetOpen = false, macroSheetOpen = false, settingsSheetOpen = false, emojiBalloonOpen = true))
        assertFalse(left.hasOpenSheet(sheetOpen = false, macroSheetOpen = false, settingsSheetOpen = false, emojiBalloonOpen = true))

        val rightWithEmoticons = listOf(ToolbarButtonId.PASTE, ToolbarButtonId.HIDE, ToolbarButtonId.EMOTICONS)
        assertTrue(rightWithEmoticons.hasOpenSheet(sheetOpen = false, macroSheetOpen = false, settingsSheetOpen = false, emoticonBalloonOpen = true))
        assertFalse(left.hasOpenSheet(sheetOpen = false, macroSheetOpen = false, settingsSheetOpen = false, emoticonBalloonOpen = true))
    }
}
