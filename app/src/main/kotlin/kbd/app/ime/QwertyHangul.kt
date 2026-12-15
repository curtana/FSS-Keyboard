package kbd.app.ime

import kbd.hangul.compose.ComposePolicy
import kbd.hangul.compose.HangulComposer
import kbd.stroke.layout.TapLayout
import kbd.stroke.layout.TapLayouts

/**
 * Hangul on the English QWERTY keys (owner, FSS#157, SRS FR-TAP-01c, LLD-08 §3.3) and English on the Dubeolsik keys
 * (owner, FSS#160, SRS FR-TAP-02h). One decision gives both the QWERTY layout shown and the composer: the Hangul QWERTY
 * and a Dubeolsik-policy composer always go together (HLD 5A "조합기 수명"). The same field decision ([otherScript])
 * gives the Dubeolsik layout with or without English (FR-TAP-02h ③). The owner's choices of SRS TBD-44 (confirmed
 * 2026-12-02) that are switches are here, in one place; TBD-45 follows them. FSS#165 (owner 2026-12-15) shows the
 * Hangul on the password field's QWERTY without typing it ([hintsOnly]).
 */
object QwertyHangul {

    /** OD-5: numeric-like fields (FR-CMN-04) get the QWERTY without Hangul to type. */
    const val IN_NUMERIC_FIELDS = false

    /**
     * FSS#165 (owner 2026-12-15, a change of OD-5): password fields show the Hangul of [TapLayouts.QWERTY_HANGUL_HINTS]
     * — drawn only, ↖ and ↗ typing the tap, no composer (FR-TAP-01c ③). Number, phone and date fields show none.
     */
    const val HINTS_IN_PASSWORD_FIELDS = true

    /** OD-6: the practice QWERTY is the real one, Hangul included (FR-TAP-01c ⑦). */
    const val IN_PRACTICE = true

    /**
     * Whether the letter keys of field [f] carry the other script — Hangul on QWERTY, English on Dubeolsik: not a
     * numeric-like field (OD-5, FR-TAP-02h ③ the same). The one field decision for both tap layouts.
     */
    fun otherScript(f: FieldInfo): Boolean = IN_NUMERIC_FIELDS || !f.numericLike

    /** Whether the QWERTY keyboard of [mode] in field [f] has Hangul to type: QWERTY mode, and [otherScript]. */
    fun on(mode: InputMode, f: FieldInfo): Boolean = mode == InputMode.QWERTY && otherScript(f)

    /**
     * Whether the QWERTY keyboard of [mode] in [f] shows the Hangul without typing it (FSS#165): QWERTY mode in a
     * password field, which has no Hangul to type ([on] false).
     */
    fun hintsOnly(mode: InputMode, f: FieldInfo): Boolean =
        mode == InputMode.QWERTY && !on(mode, f) && HINTS_IN_PASSWORD_FIELDS && f.isPassword

    /** The tap layout of [mode] in [f]; null in graffiti. */
    fun layout(mode: InputMode, f: FieldInfo): TapLayout? = when (mode) {
        InputMode.QWERTY -> if (hintsOnly(mode, f)) TapLayouts.QWERTY_HANGUL_HINTS else TapLayouts.qwerty(on(mode, f))
        InputMode.DUBEOLSIK -> TapLayouts.dubeolsik(latin = otherScript(f))
        InputMode.GRAFFITI -> null
    }

    /**
     * The composer of [mode] in [f] (D-10: a new one for each view): Dubeolsik policy for Dubeolsik and for the Hangul
     * QWERTY (the same merge tables and ⌫ units, HLD 4.4), graffiti policy for graffiti, none for the QWERTY without
     * Hangul to type — the hint-only QWERTY of a password field too (FSS#165) — which commits at once.
     */
    fun composer(mode: InputMode, f: FieldInfo, onInvalid: (String) -> Unit = {}): HangulComposer? = when {
        mode == InputMode.DUBEOLSIK || on(mode, f) -> HangulComposer(ComposePolicy.DUBEOLSIK, onInvalid)
        mode == InputMode.GRAFFITI -> HangulComposer(ComposePolicy.GRAFFITI, onInvalid)
        else -> null
    }
}
