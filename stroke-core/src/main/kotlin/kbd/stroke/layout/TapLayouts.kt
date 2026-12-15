package kbd.stroke.layout

import kbd.stroke.geom.Diag
import kbd.stroke.geom.Dir
import kbd.stroke.geom.Way
import kbd.stroke.tap.TapGesture
import kbd.stroke.tap.TapKeyResolver

/**
 * QWERTY and Dubeolsik tap layouts: six rows filling the window, 360 dp of keys per row, no
 * blanks, ↵ two rows high (LLD-05A §3.2, SRS 3.3, FSS#105). The layouts share key positions, key ids and symbol
 * assignments (the ㅣ key is the l key, §3.3). QWERTY comes twice (FSS#157, LLD-05A §3.6): [QWERTY_HANGUL] with the
 * Dubeolsik jamo on ↖ and ↗ for the QWERTY mode of ordinary fields and the practice, and [QWERTY] without them for
 * numeric-like fields (§3.5), the chord keys and the drawing while Ctrl or Alt is on. Since FSS#165 password fields
 * get a third, [QWERTY_HANGUL_HINTS]: the jamo drawn, the diagonals typing the tap. Dubeolsik comes twice the same
 * way (FSS#160, LLD-05A §3.7): [DUBEOLSIK_LATIN] with the English letters on ↖ and ↗ for ordinary fields, and
 * [DUBEOLSIK] without them for numeric-like fields.
 */
object TapLayouts {

    /** One of ten units of a row: letter, number and symbol keys, and since FSS#98 the edit row keys too (LLD-05A §3.2). */
    private const val KEY_W = 36f

    private val LETTER_ROWS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
    private val DUBEOLSIK_ROWS = listOf("ㅂㅈㄷㄱㅅㅛㅕㅑㅐㅔ", "ㅁㄴㅇㄹㅎㅗㅓㅏㅣ", "ㅋㅌㅊㅍㅠㅜㅡ")
    private val SHIFT_JAMO = mapOf('ㅂ' to 'ㅃ', 'ㅈ' to 'ㅉ', 'ㄷ' to 'ㄸ', 'ㄱ' to 'ㄲ', 'ㅅ' to 'ㅆ', 'ㅐ' to 'ㅒ', 'ㅔ' to 'ㅖ')

    /**
     * Compound vowels on the Dubeolsik ㅗ ㅜ ㅡ keys (owner, FSS#110, SRS FR-TAP-02g). The direction is one rule, not the
     * key positions of the compound finals: a vowel goes the way its added strokes go — ㅏ → (1, 0), ㅓ ← (−1, 0), ㅣ ↓
     * (0, 1), summed and taken by sign as the 3 × 3 direction, the vertical flipped where that is the way of the key
     * vowel's own short stroke (ㅗ ↑, ㅜ ↓: ㅜ + ㅣ = ↓ is ㅜ's own, so ㅟ is ↑). This table is its result, and TL-12
     * computes the rule again. ㅙ and ㅞ are diagonals, so ㅗ and ㅜ are judged in eight directions by this data alone
     * (FR-TAP-02e) — the only 8-way keys of [DUBEOLSIK]. A direction without a jamo types the plain vowel, like the
     * tap (ㅗ ↑, ㅜ ↓ and every way of ㅓ ㅏ since FSS#141, which took out the paired vowels of FSS#104). Since FSS#160
     * this is the Dubeolsik keys' only direction jamo: the compound finals of issue #242 went (SRS FR-TAP-02c).
     */
    internal val COMPOUND_VOWEL: Map<Char, Map<Way, Char>> = mapOf(
        'ㅗ' to mapOf(Dir.RIGHT to 'ㅘ', Dir.DOWN to 'ㅚ', Diag.DOWN_RIGHT to 'ㅙ'),   // + ㅏ, + ㅣ, + ㅏ ㅣ
        'ㅜ' to mapOf(Dir.LEFT to 'ㅝ', Dir.UP to 'ㅟ', Diag.DOWN_LEFT to 'ㅞ'),      // + ㅓ, + ㅣ (↓ is ㅜ's own stroke), + ㅓ ㅣ
        'ㅡ' to mapOf(Dir.DOWN to 'ㅢ'),                                               // + ㅣ
    )

    /** Letter key symbols by key position (LLD-05A §3.3); i and o carry brackets left/right (#198). */
    private class LetterSymbols(val left: String? = null, val right: String? = null, val down: String? = null)

    private val LETTER_SYMBOLS = mapOf(
        'i' to LetterSymbols(left = "[", right = "]"),
        'o' to LetterSymbols(left = "{", right = "}"),
        'p' to LetterSymbols(left = "\\", down = "|"),
        'l' to LetterSymbols(left = ";", down = ":"),
    )

    private fun LetterSymbols.assign(tap: String) = KeyAssign(tap, left = left, right = right, down = down)

    /** Number row up symbols for 1..9 then 0 (LLD-05A §3.3). */
    private const val NUMBER_DIGITS = "1234567890"
    private const val NUMBER_UPS = "!@#$%^&*()"

    /** QWERTY without Hangul: the layout of 0.97 as it was (numeric-like fields, [kbd.stroke.tap.ChordKeys], [shown]). */
    val QWERTY: TapLayout = build("QWERTY", dubeolsik = false)

    /**
     * Dubeolsik without English (FSS#160, SRS FR-TAP-02h ③): shift jamo, compound vowels and symbols only, so ㅗ and ㅜ
     * are its only 8-way keys. For numeric-like fields; [QWERTY_HANGUL] takes its jamo from here.
     */
    val DUBEOLSIK: TapLayout = build("DUBEOLSIK", dubeolsik = true)

    /**
     * QWERTY with Hangul (owner, FSS#157, SRS FR-TAP-01c ①): [QWERTY] with, on each of the 26 letter keys, ↖ = the tap
     * jamo and ↗ = the shift jamo of the Dubeolsik key of the same id. Computed from [DUBEOLSIK], never written by hand
     * (TL-14 checks it); compound finals and compound vowels are not taken over. The diagonals make the 26 keys 8-way
     * by the data alone ([TapKeyDef.eightWay]); everything else is [QWERTY]'s.
     */
    val QWERTY_HANGUL: TapLayout = withHangul(QWERTY, DUBEOLSIK)

    /**
     * QWERTY with the Hangul drawn only (owner, FSS#165, SRS FR-TAP-01c ③): [QWERTY_HANGUL] with every letter key
     * [TapKeyDef.hintOnly] — the same jamo in the same corners and colour, the same 8-way judging — and no Hangul typed:
     * ↖ (the tap jamo) types the key's tap, the small letter, and ↗ where it shows a shift jamo types the key's ↑, the
     * capital, as Shift would on a keyboard (q w e r t o p: ㅃ → Q). Computed through the resolver into
     * [TapKeyDef.dirText], never written by hand; an ↗ without a jamo stays empty = the tap. For password fields, which
     * have no composer.
     */
    val QWERTY_HANGUL_HINTS: TapLayout = TapLayout(
        "QWERTY_HANGUL_HINTS", QWERTY_HANGUL.rows,
        QWERTY_HANGUL.keys.map { k ->
            if (k.kind != TapKeyKind.QWERTY_LETTER) return@map k
            fun typed(g: TapGesture) = requireNotNull(TapKeyResolver.resolve(k, g).text) { k.id }
            val english = mapOf<Way, TapGesture>(Diag.UP_LEFT to TapGesture.Tap, Diag.UP_RIGHT to TapGesture.Exit(Dir.UP))
            k.copy(hintOnly = true, dirText = k.dirJamo.keys.associateWith { typed(english.getValue(it)) })
        },
    )

    /** The QWERTY layout of a field: with Hangul or without (FSS#157, one decision with the composer — LLD-08 §3.3). */
    fun qwerty(hangul: Boolean): TapLayout = if (hangul) QWERTY_HANGUL else QWERTY

    private fun withHangul(qwerty: TapLayout, dubeolsik: TapLayout): TapLayout {
        val byId = dubeolsik.keys.associateBy { it.id }
        val keys = qwerty.keys.map { k ->
            if (k.kind != TapKeyKind.QWERTY_LETTER) return@map k
            val d = byId.getValue(k.id)
            val ways = buildMap<Way, Char> {
                put(Diag.UP_LEFT, requireNotNull(d.jamo) { d.id })
                d.shiftJamo?.let { put(Diag.UP_RIGHT, it) }
            }
            k.copy(dirJamo = ways)
        }
        return TapLayout("QWERTY_HANGUL", qwerty.rows, keys)
    }

    /**
     * Dubeolsik with English (owner, FSS#160, SRS FR-TAP-02h ①): [DUBEOLSIK] with, on each of the 26 letter keys,
     * ↖ = what the QWERTY key of the same id types on a tap (the small letter) and ↗ = what its ↑ types (the capital).
     * Computed from [QWERTY] through the resolver, never written by hand (DL-01 checks it). The diagonals make the 26
     * keys 8-way by the data alone ([TapKeyDef.eightWay]); everything else is [DUBEOLSIK]'s.
     */
    val DUBEOLSIK_LATIN: TapLayout = withLatin(DUBEOLSIK, QWERTY)

    /** The Dubeolsik layout of a field: with English or without (FSS#160, the same decision as [qwerty] — LLD-08 §3.3). */
    fun dubeolsik(latin: Boolean): TapLayout = if (latin) DUBEOLSIK_LATIN else DUBEOLSIK

    private fun withLatin(dubeolsik: TapLayout, qwerty: TapLayout): TapLayout {
        val byId = qwerty.keys.associateBy { it.id }
        val keys = dubeolsik.keys.map { k ->
            if (k.kind != TapKeyKind.DUBEOLSIK_LETTER) return@map k
            val q = byId.getValue(k.id)
            fun typed(g: TapGesture) = requireNotNull(TapKeyResolver.resolve(q, g).text) { q.id }
            k.copy(dirText = mapOf(Diag.UP_LEFT to typed(TapGesture.Tap), Diag.UP_RIGHT to typed(TapGesture.Exit(Dir.UP))))
        }
        return TapLayout("DUBEOLSIK_LATIN", dubeolsik.rows, keys)
    }

    /**
     * The layout drawn for [layout] (SRS FR-TAP-15 ⑥, FSS#117): while Ctrl or Alt is on ([chordOn]) Dubeolsik is drawn
     * as QWERTY — labels, edge hints and screen reader names — since its keys then send the QWERTY key of their place
     * (FR-TAP-16 ③). Since FSS#157 (FR-TAP-01c ⑥, OD-4) [QWERTY_HANGUL] is drawn as [QWERTY] too: its diagonals then
     * send the tap's key, so the Hangul hints go; since FSS#160 (FR-TAP-02h ⑥) [DUBEOLSIK_LATIN] as well, its English
     * hints going with it, and since FSS#165 [QWERTY_HANGUL_HINTS]. Only the drawing: touch, keys sent and composing
     * stay [layout]'s. The layouts share key order, ids and places (TL-13), so key i of the result is drawn where key i
     * of [layout] is.
     */
    fun shown(layout: TapLayout, chordOn: Boolean): TapLayout =
        if (chordOn && (layout === DUBEOLSIK || layout === DUBEOLSIK_LATIN || layout === QWERTY_HANGUL ||
            layout === QWERTY_HANGUL_HINTS)
        ) QWERTY else layout

    private fun build(name: String, dubeolsik: Boolean): TapLayout {
        val keys = mutableListOf<TapKeyDef>()

        var x = 0f
        fun fn(row: Int, id: String, w: Float, label: String, f: FunctionKey, rowSpan: Int = 1) {
            keys += TapKeyDef(id, row, x, w, TapKeyKind.FUNCTION, label, function = f, rowSpan = rowSpan)
            x += w
        }
        fun sym(row: Int, id: String, w: Float, a: KeyAssign) {
            keys += TapKeyDef(id, row, x, w, TapKeyKind.SYMBOL, a.tap, assign = a)
            x += w
        }
        // Row 0, edit row: ten keys as wide as a letter key, Ctrl and Alt right of Esc (FSS#98), ⌫ at the right end (#198).
        fn(0, "esc", KEY_W, "Esc", FunctionKey.ESC)
        fn(0, "ctrl", KEY_W, "Ctrl", FunctionKey.CTRL)
        fn(0, "alt", KEY_W, "Alt", FunctionKey.ALT)
        fn(0, "tab", KEY_W, "⇥", FunctionKey.TAB)
        fn(0, "left", KEY_W, "←", FunctionKey.ARROW_LEFT)
        fn(0, "up", KEY_W, "↑", FunctionKey.ARROW_UP)
        fn(0, "down", KEY_W, "↓", FunctionKey.ARROW_DOWN)
        fn(0, "right", KEY_W, "→", FunctionKey.ARROW_RIGHT)
        fn(0, "delete", KEY_W, "Del", FunctionKey.DELETE)
        fn(0, "backspace", KEY_W, "⌫", FunctionKey.BACKSPACE)

        // Row 1, number row.
        x = 0f
        NUMBER_DIGITS.forEachIndexed { i, d ->
            val a = when (d) {
                '1' -> KeyAssign("1", up = "!", right = "`", down = "~")
                else -> KeyAssign(d.toString(), up = NUMBER_UPS[i].toString())
            }
            keys += TapKeyDef(d.toString(), 1, x, KEY_W, TapKeyKind.NUMBER_ROW, d.toString(), assign = a)
            x += KEY_W
        }

        // Rows 2..4, letters from x 0 (FSS#105: no indent blanks); ↵ two rows high at the right of rows 3 and 4,
        // listed after l; row 4 ends with the `=`/`-` key and `/` left of ↵.
        LETTER_ROWS.forEachIndexed { r, ids ->
            val row = r + 2
            x = 0f
            ids.forEachIndexed { i, id ->
                val symbols = LETTER_SYMBOLS[id]
                keys += if (dubeolsik) {
                    val jamo = DUBEOLSIK_ROWS[r][i]
                    TapKeyDef(
                        id.toString(), row, x, KEY_W, TapKeyKind.DUBEOLSIK_LETTER, jamo.toString(),
                        assign = symbols?.assign(jamo.toString()),
                        jamo = jamo, shiftJamo = SHIFT_JAMO[jamo], dirJamo = COMPOUND_VOWEL[jamo].orEmpty(),
                    )
                } else {
                    TapKeyDef(
                        id.toString(), row, x, KEY_W, TapKeyKind.QWERTY_LETTER, id.toString(),
                        assign = symbols?.assign(id.toString()),
                    )
                }
                x += KEY_W
            }
            if (row == 3) {
                // ↵ at x 324 over rows 3 and 4 (FSS#105): one key, so one press, one drawing, one accessibility node.
                fn(row, "enter", KEY_W, "↵", FunctionKey.ENTER, rowSpan = 2)
            }
            if (row == 4) {
                // The `=`/`-` key after m (#198; FSS#62 swapped tap and left), then `/` between it and ↵ (FSS#105).
                sym(row, "minus", KEY_W, KeyAssign("=", up = "_", left = "-", down = "+"))
                sym(row, "slash", KEY_W, KeyAssign("/", up = "?"))
            }
        }

        // Row 5, function row; the mode key is bottom-left in every mode (SRS 3.3).
        x = 0f
        fn(5, "mode", 72f, "한/영", FunctionKey.MODE)
        fn(5, "space", 216f, "", FunctionKey.SPACE)   // 216 since `/` moved up (FSS#105, SRS TBD-36 ①)
        sym(5, "comma", KEY_W, KeyAssign(",", up = "<", left = "'", right = "\""))
        sym(5, "period", KEY_W, KeyAssign(".", up = ">"))   // right end (FSS#105)

        return TapLayout(name, rows = 6, keys = keys)
    }
}
