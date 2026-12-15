package kbd.stroke.layout

import kbd.stroke.geom.RectDp

/*
 * Tap keyboard layout types (LLD-05A §3.1). x and w are dp on a 360 dp wide window;
 * the app scales x and w to the real width and keeps the row height (FR-CMN-12).
 */

enum class TapKeyKind { QWERTY_LETTER, DUBEOLSIK_LETTER, NUMBER_ROW, SYMBOL, FUNCTION }

/**
 * Symbol assignment of a key (LLD-05A §3.3). An "impossible" direction is simply null: it
 * leaves through an outer edge, which never records a crossing (LLD-03 §3.3). Letter keys
 * keep only [left] and [down]; their tap and up output comes from the key kind (TapKeyResolver).
 */
data class KeyAssign(
    val tap: String,
    val up: String? = null,
    val left: String? = null,
    val right: String? = null,
    val down: String? = null,
)

data class TapKeyDef(
    val id: String,
    val row: Int,
    val x: Float,
    val w: Float,
    val kind: TapKeyKind,
    val label: String,
    val assign: KeyAssign? = null,
    /** Dubeolsik letter keys only: Hangul compatibility jamo (D-25). */
    val jamo: Char? = null,
    val shiftJamo: Char? = null,
    val function: FunctionKey? = null,
    /**
     * Letter keys with a Hangul assignment only: the jamo each direction types (HLD 5A, LLD-05A §3.3). On Dubeolsik keys
     * the compound vowels of the ㅗ ㅜ ㅡ keys (FSS#110, e.g. ㅗ → ㅘ); the compound finals of the consonant keys (issue
     * #242) went in FSS#160. On the QWERTY keys of [TapLayouts.QWERTY_HANGUL] (FSS#157) ↖ and ↗ only, the Dubeolsik
     * jamo of the same place. A direction may be a diagonal ([kbd.stroke.geom.Diag], e.g. ㅗ ↘ ㅙ, r ↖ ㄱ).
     */
    val dirJamo: Map<kbd.stroke.geom.Way, Char> = emptyMap(),
    /**
     * Letter keys with a letter of the other script only (FSS#160, LLD-05A §3.7): the text each direction types — on the
     * Dubeolsik keys of [TapLayouts.DUBEOLSIK_LATIN] ↖ and ↗, the English small and capital letter of the same place;
     * on the QWERTY keys of [TapLayouts.QWERTY_HANGUL_HINTS] (FSS#165) what the Dubeolsik key of the same place types
     * in English: ↖ the small letter (its tap), ↗ the capital where a shift jamo is shown (its Shift).
     * Kept apart from [dirJamo]: a letter is committed text, never a jamo for the composer.
     */
    val dirText: Map<kbd.stroke.geom.Way, String> = emptyMap(),
    /** Rows the key takes from [row] down (FSS#105): 2 for ↵, 1 for every other key. */
    val rowSpan: Int = 1,
    /**
     * The [dirJamo] are drawn but never typed (FSS#165, LLD-05A §3.6): the QWERTY keys of
     * [TapLayouts.QWERTY_HANGUL_HINTS] in password fields. A diagonal then types its [dirText] letter, else the tap; the
     * key stays 8-way ([eightWay]), so the ↖ and ↗ that show the jamo are not judged as ↑ or ← → (a symbol).
     */
    val hintOnly: Boolean = false,
) {
    init {
        require(rowSpan >= 1) { "$id rowSpan $rowSpan" }
        require(!hintOnly || kind == TapKeyKind.QWERTY_LETTER) { "$id hintOnly on $kind" }
    }

    /**
     * Whether strokes on this key are judged in eight directions (FSS#109, SRS FR-TAP-02c ②, 02e): it has a diagonal
     * assignment, a jamo or (FSS#160) a letter. Decided by the data only — no key is named in code — so a diagonal
     * added to the tables needs no code change.
     */
    val eightWay: Boolean
        get() = dirJamo.keys.any { it is kbd.stroke.geom.Diag } || dirText.keys.any { it is kbd.stroke.geom.Diag }

    /** Whether the key takes row [r]: `row ≤ r < row + rowSpan`. */
    fun inRow(r: Int): Boolean = r >= row && r < row + rowSpan

    /**
     * The key rectangle, one formula for every key (LLD-05A §3.1, HLD 5A): (x, row × h, x + w, (row + rowSpan) × h),
     * x and w times [unit] (dp per layout unit).
     */
    fun rect(unit: Float, rowHeight: Float): RectDp =
        RectDp(x * unit, row * rowHeight, (x + w) * unit, (row + rowSpan) * rowHeight)
}

/** Since FSS#105 every row is filled with keys: there are no indent blanks (LLD-05A §3.1, D-73). */
data class TapLayout(val name: String, val rows: Int, val keys: List<TapKeyDef>)
