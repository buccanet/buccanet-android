package chat.buccanet.android.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The agent mark rule, index = (sum of the UTF-8 bytes of the device id) mod 8, on vectors the
 * iPhone app shares. Each expected index was summed by hand from the bytes.
 */
class AgentMarksTest {
    @Test
    fun sharedVectors() {
        // a g e n t - a: 97 + 103 + 101 + 110 + 116 + 45 + 97 = 669, and 669 mod 8 = 5.
        assertEquals(5, agentMarkIndex("agent-a"))
        // 32 hex characters sum to 2089 and 4 hyphens to 180: 2269, and 2269 mod 8 = 5.
        assertEquals(5, agentMarkIndex("0fd3bf45-00f6-4613-9d07-990105e760ba"))
        // No bytes: the sum is 0.
        assertEquals(0, agentMarkIndex(""))
    }

    @Test
    fun bytesAreUtf8() {
        // c l a u d e: 99 + 108 + 97 + 117 + 100 + 101 = 622, and 622 mod 8 = 6.
        assertEquals(6, agentMarkIndex("claude"))
        // é is the two bytes 0xC3 0xA9: 195 + 169 = 364, and 364 mod 8 = 4. Its UTF-16 unit 233 would give 1.
        assertEquals(4, agentMarkIndex("é"))
    }
}
