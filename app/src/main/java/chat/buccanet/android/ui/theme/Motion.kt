package chat.buccanet.android.ui.theme

/**
 * The durations of the app's animations, in milliseconds. Each animation explains a change: a control answering a
 * touch, something appearing where it belongs, or a new screen. Every animation the app runs takes one of these, and
 * runs from where it stands when the person changes course.
 */
object Motion {
    /** A control answering a touch: a reaction pill, a count changing, an emoji picked. Targets 100 to 180 ms. */
    const val MICRO_MS = 150

    /** Something appearing in its context: a message's actions, the jump button, a poll's bar. Targets 180 to 250. */
    const val CONTEXT_MS = 200

    /** A change of screen, as the viewer opening a photo or a zoom. Targets 220 to 320 ms. */
    const val SCREEN_MS = 260

    /** One breath of the dot that shows a recording running, the one animation that repeats. */
    const val PULSE_MS = 700
}
