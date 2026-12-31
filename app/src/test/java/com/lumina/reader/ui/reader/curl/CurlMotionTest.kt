package com.lumina.reader.ui.reader.curl

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CurlMotionTest {
    @Test fun shortFlickUsesElapsedTime() {
        assertTrue(CurlMotion.complete(0.08f, CurlMotion.shortVelocity(80f, 50) / 1000))
        assertFalse(CurlMotion.complete(0.08f, CurlMotion.shortVelocity(80f, 250) / 1000))
        assertFalse(CurlMotion.complete(0.08f, CurlMotion.shortVelocity(80f, 0)))
    }
    @Test fun releaseRespectsDistanceAndDirection() {
        assertFalse(CurlMotion.complete(0.12f, 0f))
        assertTrue(CurlMotion.complete(0.30f, 0f))
        assertTrue(CurlMotion.complete(0.08f, 1.4f))
        assertFalse(CurlMotion.complete(0.01f, 2f))
        assertFalse(CurlMotion.complete(0.65f, -1.4f))
    }

    @Test fun fasterReleaseSettlesSooner() {
        assertTrue(CurlMotion.duration(0.8f, 3f) < CurlMotion.duration(0.8f, 0f))
        assertTrue(CurlMotion.duration(-0.1f, 0f) < CurlMotion.duration(0.8f, 0f))
    }

    @Test fun creaseStaysOnScreen() {
        for (aspect in listOf(0.25f, 0.5f, 1f, 2f)) {
            for (step in 0..100) {
                val open = step / 100f
                for (y in listOf(0f, 0.5f, 1f)) {
                    val dx = CurlMotion.slope(open, y, aspect) / (2f * aspect)
                    assertTrue(open + dx in 0f..1f && open - dx in 0f..1f)
                }
            }
        }
    }
}
