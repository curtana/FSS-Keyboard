package kbd.stroke.tap

import kbd.stroke.geom.Diag
import kbd.stroke.geom.Dir
import kbd.stroke.geom.KeyGeom
import kbd.stroke.geom.RectDp
import kbd.stroke.geom.StrokePoint
import kbd.stroke.geom.WAYS
import kbd.stroke.geom.Way
import kbd.stroke.layout.TapKeyDef
import kbd.stroke.layout.TapKeyKind
import kbd.stroke.layout.TapLayout
import kbd.stroke.layout.TapLayouts
import kbd.stroke.threshold.ThresholdDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LLD-11 §5.11 QH-01..QH-10: the Dubeolsik jamo on the QWERTY keys (FSS#157, SRS FR-TAP-01c, LLD-05A §3.6) — the
 * QWERTY layouts, the 8-way judgement from the data, the outputs, the hints and the chord keys; QH-09 and QH-10 the
 * password fields' QWERTY with the Hangul drawn only (FSS#165).
 */
class QwertyHangulTest {

    private val hangul = TapLayouts.QWERTY_HANGUL
    private val plain = TapLayouts.QWERTY
    private fun TapLayout.key(id: String) = keys.single { it.id == id }
    private fun letters(l: TapLayout) = l.keys.filter { it.kind == TapKeyKind.QWERTY_LETTER }

    private fun t(s: String) = TapOutput(s, null, errorVibe = false)
    private fun j(c: Char) = TapOutput(null, c, errorVibe = false)
    private fun r(id: String, g: TapGesture) = TapKeyResolver.resolve(hangul.key(id), g)

    @Test
    fun `QH-01 the Hangul QWERTY's up-left and up-right are the Dubeolsik tap and shift jamo of the same key, computed again`() {
        val dubeolsik = TapLayouts.DUBEOLSIK.keys.associateBy { it.id }
        assertEquals(26, letters(hangul).size)
        for (k in letters(hangul)) {
            val d = dubeolsik.getValue(k.id)
            val expect = buildMap<Way, Char> {
                put(Diag.UP_LEFT, d.jamo!!)
                d.shiftJamo?.let { put(Diag.UP_RIGHT, it) }
            }
            assertEquals(k.id, expect, k.dirJamo)
        }
        // ↗ only on the seven keys with a shift jamo (SRS table): q w e r t o p.
        assertEquals("qwertop", letters(hangul).filter { Diag.UP_RIGHT in it.dirJamo }.joinToString("") { it.id })
        // The SRS table, row by row, as a check of the rule's result.
        val table = "qㅂㅃ wㅈㅉ eㄷㄸ rㄱㄲ tㅅㅆ yㅛ uㅕ iㅑ oㅐㅒ pㅔㅖ aㅁ sㄴ dㅇ fㄹ gㅎ hㅗ jㅓ kㅏ lㅣ zㅋ xㅌ cㅊ vㅍ bㅠ nㅜ mㅡ"
        for (e in table.split(" ")) {
            val k = hangul.key(e[0].toString())
            assertEquals(e, e[1], k.dirJamo[Diag.UP_LEFT])
            assertEquals(e, e.getOrNull(2), k.dirJamo[Diag.UP_RIGHT])
        }
        // No compound finals or compound vowels on QWERTY (FR-TAP-01c ①): f ↑ is not ㄺ, h → is not ㅘ.
        assertTrue(letters(hangul).all { k -> k.dirJamo.keys.all { it == Diag.UP_LEFT || it == Diag.UP_RIGHT } })
    }

    @Test
    fun `QH-02 the QWERTY without Hangul is the layout of 0_97, and the two line up key for key`() {
        assertTrue(plain.keys.all { it.dirJamo.isEmpty() && !it.eightWay })
        assertEquals("QWERTY", plain.name)
        assertEquals(plain.rows, hangul.rows)
        assertEquals(plain.keys.size, hangul.keys.size)
        // Only the letter keys' direction jamo differ.
        for (i in plain.keys.indices) assertEquals("$i", plain.keys[i], hangul.keys[i].copy(dirJamo = emptyMap()))
        assertSame(plain, TapLayouts.qwerty(hangul = false))
        assertSame(hangul, TapLayouts.qwerty(hangul = true))
    }

    @Test
    fun `QH-03 the 26 letter keys are 8-way by the data, every other key and the QWERTY without Hangul 4-way`() {
        assertEquals(26, hangul.keys.count { it.eightWay })
        assertTrue(hangul.keys.filter { it.eightWay }.all { it.kind == TapKeyKind.QWERTY_LETTER })
        assertTrue(plain.keys.none { it.eightWay })
    }

    @Test
    fun `QH-04 the judgement of a Hangul QWERTY key is by angle - up is 60 degrees now, the up diagonals between`() {
        val key = hangul.key("r")
        fun stroke(deg: Double, len: Float = 40f): TapGesture {
            val rad = Math.toRadians(deg)
            val dx = (len * kotlin.math.cos(rad)).toFloat()
            val dy = (-len * kotlin.math.sin(rad)).toFloat()
            val n = kotlin.math.ceil(kotlin.math.hypot(dx, dy)).toInt()
            val pts = (0..n).map { StrokePoint(18f + dx * it / n, 24f + dy * it / n, it.toLong()) }
            return TapGestureClassifier(KeyGeom("r", RectDp(0f, 0f, 36f, 48f), emptySet()), ThresholdDefaults.VALUES.minCrossDp, key.eightWay).run {
                begin(pts.first())
                pts.drop(1).dropLast(1).forEach { add(it) }
                finish(pts.last())
            }
        }
        val expect = listOf(
            90.0 to Dir.UP, 61.0 to Dir.UP, 119.0 to Dir.UP, 60.0 to Dir.UP, 120.0 to Dir.UP,   // boundaries are ↑'s
            59.0 to Diag.UP_RIGHT, 45.0 to Diag.UP_RIGHT, 135.0 to Diag.UP_LEFT, 121.0 to Diag.UP_LEFT,
            30.0 to Dir.RIGHT, 150.0 to Dir.LEFT, 225.0 to Diag.DOWN_LEFT, 270.0 to Dir.DOWN, 315.0 to Diag.DOWN_RIGHT,
        )
        for ((deg, way) in expect) assertEquals("$deg", TapGesture.Exit(way), stroke(deg))
        // The same key without Hangul: the edge crossed first (0.97), a 135° stroke from the centre leaves by the top.
        assertFalse(plain.key("r").eightWay)
    }

    @Test
    fun `QH-05 outputs - up-left and up-right type the jamo, empty diagonals the small letter, the rest as before`() {
        for (g in listOf(TapGesture.Exit(Diag.UP_LEFT), TapGesture.ExitReturn(Diag.UP_LEFT), TapGesture.Rub(Diag.UP_LEFT))) {
            assertEquals("$g", j('ㄱ'), r("r", g))
            assertEquals("$g", j('ㅊ'), r("c", g))
        }
        assertEquals(j('ㄲ'), r("r", TapGesture.Exit(Diag.UP_RIGHT)))
        assertEquals(j('ㅖ'), r("p", TapGesture.ExitReturn(Diag.UP_RIGHT)))
        // Empty diagonals are the tap, no error vibration (FR-TAP-02c ④).
        assertEquals(t("y"), r("y", TapGesture.Exit(Diag.UP_RIGHT)))
        for (d in listOf(Diag.DOWN_LEFT, Diag.DOWN_RIGHT)) assertEquals(t("r"), r("r", TapGesture.Exit(d)))
        assertEquals(t("y"), r("y", TapGesture.Rub(Diag.UP_RIGHT)))
        // Tap, the four directions and the rubs are those of the QWERTY without Hangul, key for key.
        val same = listOf(TapGesture.Tap) + Dir.entries.flatMap { listOf(TapGesture.Exit(it), TapGesture.ExitReturn(it), TapGesture.Rub(it)) }
        for (k in letters(hangul)) for (g in same) {
            assertEquals("${k.id} $g", TapKeyResolver.resolve(plain.key(k.id), g), TapKeyResolver.resolve(k, g))
        }
        assertEquals(t("R"), r("r", TapGesture.Exit(Dir.UP)))
        assertEquals(t("["), r("i", TapGesture.Exit(Dir.LEFT)))
    }

    @Test
    fun `QH-06 hints - the jamo in the upper corners, the Hangul colour chosen by the data`() {
        assertEquals(mapOf(Dir.UP to "R", Diag.UP_LEFT to "ㄱ", Diag.UP_RIGHT to "ㄲ"), TapKeyResolver.edgeHints(hangul.key("r")))
        assertEquals(mapOf(Dir.UP to "I", Dir.LEFT to "[", Dir.RIGHT to "]", Diag.UP_LEFT to "ㅑ"), TapKeyResolver.edgeHints(hangul.key("i")))
        for (k in hangul.keys.filter { it.kind != TapKeyKind.FUNCTION }) for (w in WAYS) {
            val expect = k.kind == TapKeyKind.QWERTY_LETTER && (w == Diag.UP_LEFT || (w == Diag.UP_RIGHT && k.id in "qwertop"))
            assertEquals("${k.id} $w", expect, TapKeyResolver.isOtherScriptHint(k, w))
        }
        // Not by key name: the same key data without the jamo, the Dubeolsik diagonals and the plain QWERTY are grey.
        assertFalse(TapKeyResolver.isOtherScriptHint(plain.key("r"), Diag.UP_LEFT))
        assertFalse(TapKeyResolver.isOtherScriptHint(TapLayouts.DUBEOLSIK.key("f"), Diag.UP_LEFT))   // ㄹ ↖: nothing without English (ㄼ until FSS#160)
        val made = TapKeyDef("x9", 2, 0f, 36f, TapKeyKind.QWERTY_LETTER, "x", dirJamo = mapOf(Diag.DOWN_LEFT to 'ㅋ'))
        assertTrue(TapKeyResolver.isOtherScriptHint(made, Diag.DOWN_LEFT))
    }

    @Test
    fun `QH-07 while Ctrl or Alt is on the Hangul QWERTY is drawn as the QWERTY without Hangul`() {
        assertSame(plain, TapLayouts.shown(hangul, chordOn = true))
        assertSame(hangul, TapLayouts.shown(hangul, chordOn = false))
        assertSame(plain, TapLayouts.shown(TapLayouts.DUBEOLSIK, chordOn = true))
        assertTrue(TapLayouts.shown(hangul, chordOn = true).keys.none { k -> WAYS.any { TapKeyResolver.isOtherScriptHint(k, it) } })
    }

    @Test
    fun `QH-08 chord keys - every diagonal of every letter key sends the tap's key without Shift, never an exception`() {
        assertEquals(ChordStroke(ChordKey.C, shift = false), ChordKeys.ofTap("c", TapGesture.Exit(Diag.UP_LEFT)))
        assertEquals(ChordStroke(ChordKey.R, shift = false), ChordKeys.ofTap("r", TapGesture.Exit(Diag.UP_RIGHT)))
        for (k in letters(hangul)) for (d in Diag.entries) {
            for (g in listOf(TapGesture.Exit(d), TapGesture.ExitReturn(d), TapGesture.Rub(d))) {
                assertEquals("${k.id} $g", ChordKeys.ofTap(k.id, TapGesture.Tap), ChordKeys.ofTap(k.id, g))
            }
        }
        assertEquals(ChordStroke(ChordKey.R, shift = true), ChordKeys.ofTap("r", TapGesture.Exit(Dir.UP)))
        assertEquals(ChordStroke(ChordKey.F, shift = false), ChordKeys.ofTap("f", TapGesture.Exit(Diag.UP_LEFT)))   // ㄹ ↖, as before
    }

    private val hints = TapLayouts.QWERTY_HANGUL_HINTS

    @Test
    fun `QH-09 the hint-only QWERTY is the Hangul QWERTY with its letter keys hint-only - the same jamo, hints, colour and 8 ways`() {
        assertEquals("QWERTY_HANGUL_HINTS", hints.name)
        assertEquals(hangul.rows, hints.rows)
        assertEquals(hangul.keys.size, hints.keys.size)
        for (i in hangul.keys.indices) {
            val h = hangul.keys[i]
            val k = hints.keys[i]
            assertEquals("$i", h.kind == TapKeyKind.QWERTY_LETTER, k.hintOnly)
            assertEquals("$i", h, k.copy(hintOnly = false, dirText = emptyMap()))
            assertEquals(h.id, h.eightWay, k.eightWay)
            // Drawn the same: the jamo in the upper corners, in the Hangul colour (FR-TAP-01c ⑤).
            assertEquals(h.id, TapKeyResolver.edgeHints(h), TapKeyResolver.edgeHints(k))
            if (h.kind != TapKeyKind.FUNCTION) for (w in WAYS) {
                assertEquals("${h.id} $w", TapKeyResolver.isOtherScriptHint(h, w), TapKeyResolver.isOtherScriptHint(k, w))
            }
        }
        assertEquals(26, hints.keys.count { it.eightWay })
        assertEquals(mapOf(Dir.UP to "R", Diag.UP_LEFT to "ㄱ", Diag.UP_RIGHT to "ㄲ"), TapKeyResolver.edgeHints(hints.key("r")))
        // The English of each shown jamo, computed again (owner FSS#165): ↖ = the small letter, ↗ = the capital, only
        // where the Hangul QWERTY has a jamo (q w e r t o p for ↗).
        for (k in letters(hints)) {
            val expect = buildMap<Way, String> {
                put(Diag.UP_LEFT, k.label)
                if (Diag.UP_RIGHT in k.dirJamo) put(Diag.UP_RIGHT, k.label.uppercase())
            }
            assertEquals(k.id, expect, k.dirText)
        }
        assertEquals("qwertop", letters(hints).filter { Diag.UP_RIGHT in it.dirText }.joinToString("") { it.id })
        // While Ctrl or Alt is on it is drawn as the QWERTY without Hangul, like the Hangul QWERTY (FR-TAP-01c ⑥).
        assertSame(plain, TapLayouts.shown(hints, chordOn = true))
        assertSame(hints, TapLayouts.shown(hints, chordOn = false))
        // Only a QWERTY letter key can be hint-only.
        assertThrows(IllegalArgumentException::class.java) { TapLayouts.DUBEOLSIK.key("f").copy(hintOnly = true) }
        assertThrows(IllegalArgumentException::class.java) { plain.key("1").copy(hintOnly = true) }
    }

    @Test
    fun `QH-10 hint-only QWERTY - up-left types the small letter, a shown up-right the capital, never a jamo - the rest as on the QWERTY`() {
        fun h(id: String, g: TapGesture) = TapKeyResolver.resolve(hints.key(id), g)
        assertEquals(t("r"), h("r", TapGesture.Exit(Diag.UP_LEFT)))
        assertEquals(t("R"), h("r", TapGesture.Exit(Diag.UP_RIGHT)))   // ㄲ is Shift + r
        assertEquals(t("P"), h("p", TapGesture.ExitReturn(Diag.UP_RIGHT)))   // ㅖ
        assertEquals(t("Q"), h("q", TapGesture.Rub(Diag.UP_RIGHT)))   // ㅃ
        assertEquals(t("c"), h("c", TapGesture.Rub(Diag.UP_LEFT)))
        assertEquals(t("y"), h("y", TapGesture.Exit(Diag.UP_RIGHT)))   // no shift jamo shown: the tap
        assertEquals(t("r"), h("r", TapGesture.Exit(Diag.DOWN_LEFT)))
        assertEquals(t("r"), h("r", TapGesture.Exit(Diag.DOWN_RIGHT)))
        val all = listOf(TapGesture.Tap) +
            WAYS.flatMap { listOf(TapGesture.Exit(it), TapGesture.ExitReturn(it), TapGesture.Rub(it)) }
        for (k in letters(hints)) for (g in all) {
            val out = TapKeyResolver.resolve(k, g)
            assertEquals("${k.id} $g", null, out.jamo)
            val way = when (g) {
                is TapGesture.Exit -> g.dir
                is TapGesture.ExitReturn -> g.dir
                is TapGesture.Rub -> g.dir
                else -> null
            }
            val p = plain.key(k.id)
            // A diagonal: ↗ with a shift jamo = the capital (the QWERTY's ↑), every other diagonal = the tap.
            // Everything else is the QWERTY without Hangul's (↑ capital, i ← [, rubs).
            val expect = when {
                way == Diag.UP_RIGHT && k.id in "qwertop" -> TapKeyResolver.resolve(p, TapGesture.Exit(Dir.UP))
                way is Diag -> TapKeyResolver.resolve(p, TapGesture.Tap)
                else -> TapKeyResolver.resolve(p, g)
            }
            assertEquals("${k.id} $g", expect, out)
            if (way is Diag) assertFalse("${k.id} $g", out.errorVibe)
        }
        assertEquals(t("R"), h("r", TapGesture.Exit(Dir.UP)))
        assertEquals(t("["), h("i", TapGesture.Exit(Dir.LEFT)))
    }
}
