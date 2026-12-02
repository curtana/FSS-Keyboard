package kbd.app.ime

import kbd.hangul.compose.ComposePolicy
import kbd.hangul.compose.HangulComposer
import kbd.stroke.layout.TapLayout
import kbd.stroke.layout.TapLayouts

/**
 * Hangul on the English QWERTY keys (owner, FSS#157, SRS FR-TAP-01c, LLD-08 §3.3). One decision gives both the QWERTY
 * layout shown and the composer: the Hangul QWERTY and a Dubeolsik-policy composer always go together (HLD 5A
 * "조합기 수명"). The owner's choices still open (SRS TBD-44) that are switches are here, in one place. Android-free.
 */
object QwertyHangul {

    /** OD-5: numeric-like fields (FR-CMN-04) get the QWERTY without Hangul. */
    const val IN_NUMERIC_FIELDS = false

    /** OD-6: the practice QWERTY is the real one, Hangul included (FR-TAP-01c ⑦). */
    const val IN_PRACTICE = true

    /** Whether the QWERTY keyboard of [mode] in field [f] has Hangul: QWERTY mode, and not a numeric-like field. */
    fun on(mode: InputMode, f: FieldInfo): Boolean = mode == InputMode.QWERTY && (IN_NUMERIC_FIELDS || !f.numericLike)

    /** The tap layout of [mode] in [f]; null in graffiti. */
    fun layout(mode: InputMode, f: FieldInfo): TapLayout? = when (mode) {
        InputMode.QWERTY -> TapLayouts.qwerty(on(mode, f))
        InputMode.DUBEOLSIK -> TapLayouts.DUBEOLSIK
        InputMode.GRAFFITI -> null
    }

    /**
     * The composer of [mode] in [f] (D-10: a new one for each view): Dubeolsik policy for Dubeolsik and for the Hangul
     * QWERTY (the same merge tables and ⌫ units, HLD 4.4), graffiti policy for graffiti, none for the QWERTY without
     * Hangul, which commits at once.
     */
    fun composer(mode: InputMode, f: FieldInfo, onInvalid: (String) -> Unit = {}): HangulComposer? = when {
        mode == InputMode.DUBEOLSIK || on(mode, f) -> HangulComposer(ComposePolicy.DUBEOLSIK, onInvalid)
        mode == InputMode.GRAFFITI -> HangulComposer(ComposePolicy.GRAFFITI, onInvalid)
        else -> null
    }
}
