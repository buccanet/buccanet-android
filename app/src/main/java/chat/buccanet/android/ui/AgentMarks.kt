package chat.buccanet.android.ui

import chat.buccanet.android.R

/**
 * Lists the eight agent marks, Material Symbols in the order the iPhone app uses. An agent's mark and its hue
 * (agentHue0 to agentHue7 of the palette) share one index.
 */
val AgentMarks = listOf(
    R.drawable.ic_mark_auto_awesome,
    R.drawable.ic_mark_bolt,
    R.drawable.ic_mark_eco,
    R.drawable.ic_mark_local_fire_department,
    R.drawable.ic_mark_deployed_code,
    R.drawable.ic_mark_magic_button,
    R.drawable.ic_mark_send,
    R.drawable.ic_mark_science,
)

/** Returns the index of an agent's mark and hue, which is the sum of the UTF-8 bytes of its device id modulo 8. */
fun agentMarkIndex(deviceId: String): Int =
    deviceId.toByteArray(Charsets.UTF_8).sumOf { it.toInt() and 0xFF } % AgentMarks.size
