package chat.buccanet.android

import chat.buccanet.android.media.evenScaled
import chat.buccanet.android.media.level
import chat.buccanet.android.media.sampleSize
import chat.buccanet.android.media.scaledSize
import chat.buccanet.android.media.videoBitrate
import chat.buccanet.android.media.waveform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaPrepTest {
    /** The limit the core gave when this test was written: 16 MB. */
    private val limit = 16L * 1024 * 1024

    @Test
    fun theVideoBitrateKeepsTheFileWithinTheLimit() {
        val minutes = 3L * 60_000
        val bits = videoBitrate(minutes, hd = false, limit)
        val total = (bits + 96_000L) * (minutes / 1000) / 8
        assertTrue("$total bytes", total <= limit)
        assertEquals(2_500_000, videoBitrate(10_000, hd = false, limit))
        assertEquals(5_000_000, videoBitrate(10_000, hd = true, limit))
        assertEquals(150_000, videoBitrate(60L * 60_000, hd = false, limit))
    }

    @Test
    fun theWaveformKeepsTheLoudestLevelOfEachStretch() {
        val levels = List(128) { if (it == 70) 1f else 0.1f }
        val bars = waveform(levels)
        assertEquals(64, bars.size)
        assertEquals(255, bars[35].toInt() and 0xFF)
        assertEquals(25, bars[0].toInt() and 0xFF)
    }

    @Test
    fun aShortRecordingStretchesAndSilenceIsFlat() {
        val bars = waveform(listOf(0f, 1f))
        assertEquals(64, bars.size)
        assertEquals(0, bars[0].toInt())
        assertEquals(255, bars[63].toInt() and 0xFF)
        assertTrue(waveform(emptyList()).all { it.toInt() == 0 })
    }

    @Test
    fun levelsLiftQuietSoundsWithinZeroAndOne() {
        assertEquals(0f, level(0))
        assertEquals(1f, level(32_767))
        assertTrue(level(3_276) > 0.3f)
    }

    @Test
    fun sizesKeepTheirRatio() {
        assertEquals(1600 to 1200, scaledSize(4000, 3000, 1600))
        assertEquals(800 to 600, scaledSize(800, 600, 1600))
        assertEquals(1280 to 720, evenScaled(1920, 1080, 1280))
        assertEquals(4, sampleSize(8000, 6000, 1600))
    }
}
