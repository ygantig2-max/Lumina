package com.lumina.reader.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingProgressTest {
    @Test fun singleBlockOnlyFinishesOnLastPage() {
        assertEquals(0f, chapterFraction(0, 1, 0, 1000, false), 0f)
        assertEquals(0.4f, chapterFraction(0, 1, 400, 1000, false), 0.001f)
        assertEquals(1f, chapterFraction(0, 1, 800, 1000, true), 0f)
    }

    @Test fun imageAndEmptyBlocksHaveFiniteProgress() {
        assertEquals(0.5f, chapterFraction(1, 2, 0, 0, false), 0f)
        assertEquals(0f, chapterFraction(0, 0, 0, 0, false), 0f)
    }
}
