package app.stickerdock.create

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class StickerEditHistoryTest {
    @Test fun typingAndDraggingEachTakeOneUndo() {
        val history = StickerEditHistory<String>()
        history.record("", StickerEditGroup.CAPTION)
        history.record("Hi", StickerEditGroup.CAPTION)
        history.record("Hinglish", StickerEditGroup.PHOTO_POSITION)
        history.record("Moved once", StickerEditGroup.PHOTO_POSITION)

        assertEquals("Hinglish", history.undo("Moved twice"))
        assertEquals("", history.undo("Hinglish"))
        assertEquals("Hinglish", history.redo(""))
        assertEquals("Moved twice", history.redo("Hinglish"))
    }

    @Test fun aSecondDragIsAStepOfItsOwn() {
        val history = StickerEditHistory<String>()
        history.record("Start", StickerEditGroup.EMOJI_POSITION)
        history.settle()
        history.record("First drag", StickerEditGroup.EMOJI_POSITION)
        history.record("Halfway", StickerEditGroup.EMOJI_POSITION)
        assertEquals("First drag", history.undo("Second drag"))
        assertEquals("Start", history.undo("First drag"))
    }

    @Test fun aNewEditAfterUndoDiscardsRedoAndHistoryIsBounded() {
        val history = StickerEditHistory<Int>()
        repeat(25) { history.record(it) }
        assertEquals(24, history.undo(25))
        history.record(24)
        assertFalse(history.canRedo)
        var current = 100
        repeat(20) { current = requireNotNull(history.undo(current)) }
        assertEquals(5, current)
        assertNull(history.undo(current))
    }
}
