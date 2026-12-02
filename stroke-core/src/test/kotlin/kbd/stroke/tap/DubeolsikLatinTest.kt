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
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LLD-11 §5.12 DL-01..DL-06, DL-08..DL-10: the English letters on the Dubeolsik keys (FSS#160, SRS FR-TAP-02h, LLD-05A
 * §3.7) — the two Dubeolsik layouts, the 8-way judgement from the data, the outputs, the hints and the chord keys.
 * DL-07 (no release-key rule) is GJ-03 in the app.
 */
class DubeolsikLatinTest {

    private val latin = TapLayouts.DUBEOLSIK_LATIN
    private val plain = TapLayouts.DUBEOLSIK
    private fun TapLayout.key(id: String) = keys.single { it.id == id }
    private fun letters(l: TapLayout) = l.keys.filter { it.kind == TapKeyKind.DUBEOLSIK_LETTER }

    private fun t(s: String) = TapOutput(s, null, errorVibe = false)
    private fun j(c: Char) = TapOutput(null, c, errorVibe = false)
    private fun r(id: String, g: TapGesture) = TapKeyResolver.resolve(latin.key(id), g)

    @Test
    fun `DL-01 up-left and up-right are the small and capital letter of the QWERTY key of the same id, computed again`() {
        val qwerty = TapLayouts.QWERTY.keys.associateBy { it.id }
        assertEquals(26, letters(latin).size)
        for (k in letters(latin)) {
            val q = qwerty.getValue(k.id)
            val expect = mapOf<Way, String>(
                Diag.UP_LEFT to TapKeyResolver.resolve(q, TapGesture.Tap).text!!,
                Diag.UP_RIGHT to TapKeyResolver.resolve(q, TapGesture.Exit(Dir.UP)).text!!,
            )
            assertEquals(k.id, expect, k.dirText)
        }
        // The SRS table, row by row, as a check of the rule's result: key jamo, ↖, ↗.
        val table = "ㅂqQ ㅈwW ㄷeE ㄱrR ㅅtT ㅛyY ㅕuU ㅑiI ㅐoO ㅔpP ㅁaA ㄴsS ㅇdD ㄹfF ㅎgG ㅗhH ㅓjJ ㅏkK ㅣlL " +
            "ㅋzZ ㅌxX ㅊcC ㅍvV ㅠbB ㅜnN ㅡmM"
        for (e in table.split(" ")) {
            val k = letters(latin).single { it.jamo == e[0] }
            assertEquals(e, e[1].toString(), k.dirText[Diag.UP_LEFT])
            assertEquals(e, e[2].toString(), k.dirText[Diag.UP_RIGHT])
        }
    }

    @Test
    fun `DL-02 one assignment per direction, no jamo on the English corners, no compound finals, no English without it`() {
        for (k in letters(latin)) {
            assertEquals(k.id, setOf(Diag.UP_LEFT, Diag.UP_RIGHT), k.dirText.keys)
            assertNull(k.id, k.dirJamo[Diag.UP_LEFT])
            assertNull(k.id, k.dirJamo[Diag.UP_RIGHT])
        }
        assertEquals("ㅘㅙㅚㅝㅞㅟㅢ".toList().sorted(), letters(latin).flatMap { it.dirJamo.values }.sorted())
        for (l in listOf(plain, TapLayouts.QWERTY, TapLayouts.QWERTY_HANGUL)) assertTrue(l.name, l.keys.all { it.dirText.isEmpty() })
        assertTrue(latin.keys.filter { it.kind != TapKeyKind.DUBEOLSIK_LETTER }.all { it.dirText.isEmpty() })
    }

    @Test
    fun `DL-03 the two Dubeolsik layouts line up key for key, the English letters are the only difference`() {
        assertEquals("DUBEOLSIK_LATIN", latin.name)
        assertEquals("DUBEOLSIK", plain.name)
        assertEquals(plain.rows, latin.rows)
        assertEquals(plain.keys.size, latin.keys.size)
        for (i in plain.keys.indices) assertEquals("$i", plain.keys[i], latin.keys[i].copy(dirText = emptyMap()))
        assertSame(plain, TapLayouts.dubeolsik(latin = false))
        assertSame(latin, TapLayouts.dubeolsik(latin = true))
    }

    @Test
    fun `DL-04 all 26 letter keys are 8-way by the data, ㅓ ㅏ ㅡ too, the rest of the results as the layout without English`() {
        assertEquals(26, latin.keys.count { it.eightWay })
        assertTrue(latin.keys.filter { it.eightWay }.all { it.kind == TapKeyKind.DUBEOLSIK_LETTER })
        for (id in listOf("j", "k", "m", "a", "r")) assertTrue(id, latin.key(id).eightWay)
        assertEquals(listOf("h", "n"), plain.keys.filter { it.eightWay }.map { it.id })
        // Tap, the four directions and the rubs: the same as the Dubeolsik without English, key for key.
        val same = listOf(TapGesture.Tap) + Dir.entries.flatMap { listOf(TapGesture.Exit(it), TapGesture.ExitReturn(it), TapGesture.Rub(it)) }
        for (k in letters(latin)) for (g in same) {
            assertEquals("${k.id} $g", TapKeyResolver.resolve(plain.key(k.id), g), TapKeyResolver.resolve(k, g))
        }
    }

    @Test
    fun `DL-05 the judgement is by angle - up, down, left and right 60 degrees now, the up diagonals between`() {
        fun stroke(key: TapKeyDef, deg: Double, len: Float = 40f): TapGesture {
            val rad = Math.toRadians(deg)
            val dx = (len * kotlin.math.cos(rad)).toFloat()
            val dy = (-len * kotlin.math.sin(rad)).toFloat()
            val n = kotlin.math.ceil(kotlin.math.hypot(dx, dy)).toInt()
            val pts = (0..n).map { StrokePoint(18f + dx * it / n, 24f + dy * it / n, it.toLong()) }
            return TapGestureClassifier(KeyGeom(key.id, RectDp(0f, 0f, 36f, 48f), emptySet()), ThresholdDefaults.VALUES.minCrossDp, key.eightWay).run {
                begin(pts.first())
                pts.drop(1).dropLast(1).forEach { add(it) }
                finish(pts.last())
            }
        }
        fun out(id: String, deg: Double) = latin.key(id).let { TapKeyResolver.resolve(it, stroke(it, deg)) }
        // ㄱ (r): ↑ ㄲ in 60°..120° (the edges are ↑'s), ↖ r and ↗ R between, → ← the tap.
        for (deg in listOf(90.0, 61.0, 119.0, 60.0, 120.0)) assertEquals("$deg", j('ㄲ'), out("r", deg))
        for (deg in listOf(59.0, 45.0, 31.0)) assertEquals("$deg", t("R"), out("r", deg))
        for (deg in listOf(121.0, 135.0, 149.0)) assertEquals("$deg", t("r"), out("r", deg))
        assertEquals(j('ㄱ'), out("r", 30.0))
        assertEquals(j('ㄱ'), out("r", 150.0))
        // ㅡ (m): ↓ ㅢ in 240°..300°, the down diagonals empty.
        for (deg in listOf(270.0, 240.0, 300.0, 241.0)) assertEquals("$deg", j('ㅢ'), out("m", deg))
        assertEquals(j('ㅡ'), out("m", 239.0))
        assertEquals(j('ㅡ'), out("m", 301.0))
        // ㅑ (i): ← [ in 150°..210°, ↖ i above it.
        for (deg in listOf(180.0, 150.0, 210.0)) assertEquals("$deg", t("["), out("i", deg))
        assertEquals(t("i"), out("i", 149.0))
        assertEquals(t("]"), out("i", 0.0))
        assertEquals(t("I"), out("i", 31.0))
        // ㅗ (h) keeps its sectors (8-way since FSS#110).
        assertEquals(j('ㅙ'), out("h", 315.0))
        assertEquals(t("h"), out("h", 135.0))
        // Without English the same key is judged by the edge crossed first: a 135° stroke leaves by the left edge.
        val p = plain.key("r")
        assertFalse(p.eightWay)
        assertEquals(TapGesture.Exit(Dir.LEFT), stroke(p, 135.0))
    }

    @Test
    fun `DL-06 outputs and hints - the letters as text, empty diagonals the tap, the colour of the other script by the data`() {
        for (g in listOf(TapGesture.Exit(Diag.UP_LEFT), TapGesture.ExitReturn(Diag.UP_LEFT), TapGesture.Rub(Diag.UP_LEFT))) {
            assertEquals("$g", t("q"), r("q", g))
            assertEquals("$g", t("f"), r("f", g))
        }
        for (g in listOf(TapGesture.Exit(Diag.UP_RIGHT), TapGesture.ExitReturn(Diag.UP_RIGHT), TapGesture.Rub(Diag.UP_RIGHT))) {
            assertEquals("$g", t("Q"), r("q", g))
            assertEquals("$g", t("M"), r("m", g))
        }
        // The lower diagonals: ㅗ ↘ ㅙ, ㅜ ↙ ㅞ, every other one the tap (no error vibration).
        for (k in letters(latin)) for (d in listOf(Diag.DOWN_LEFT, Diag.DOWN_RIGHT)) {
            val o = TapKeyResolver.resolve(k, TapGesture.Exit(d))
            val expect = k.dirJamo[d]?.let(::j) ?: j(k.jamo!!)
            assertEquals("${k.id} $d", expect, o)
            assertFalse(o.errorVibe)
        }
        // Hints: the letters in the upper corners; three on the top edge of ㅂ ㅈ ㄷ ㄱ ㅅ ㅐ ㅔ and ㅜ.
        assertEquals(mapOf(Dir.UP to "ㄲ", Diag.UP_LEFT to "r", Diag.UP_RIGHT to "R"), TapKeyResolver.edgeHints(latin.key("r")))
        assertEquals(mapOf(Dir.RIGHT to "ㅘ", Dir.DOWN to "ㅚ", Diag.DOWN_RIGHT to "ㅙ", Diag.UP_LEFT to "h", Diag.UP_RIGHT to "H"),
            TapKeyResolver.edgeHints(latin.key("h")))
        val threeOnTop = letters(latin).filter { k ->
            TapKeyResolver.edgeHints(k).keys.containsAll(listOf(Diag.UP_LEFT, Dir.UP, Diag.UP_RIGHT))
        }.map { it.jamo!! }
        assertEquals("ㅂㅈㄷㄱㅅㅐㅔㅜ".toList().sorted(), threeOnTop.sorted())
        // The light-blue colour: exactly the ↖ ↗ letters of the 26 keys; ㅙ ㅞ ㅟ and the symbols are grey.
        for (l in listOf(latin, plain)) for (k in l.keys) for (w in WAYS) {
            val expect = l === latin && k.kind == TapKeyKind.DUBEOLSIK_LETTER && (w == Diag.UP_LEFT || w == Diag.UP_RIGHT)
            assertEquals("${l.name} ${k.id} $w", expect, TapKeyResolver.isOtherScriptHint(k, w))
        }
        // Not by key name: a Dubeolsik letter key made with a letter on ↙ is coloured there.
        val made = TapKeyDef("x9", 2, 0f, 36f, TapKeyKind.DUBEOLSIK_LETTER, "ㅋ", jamo = 'ㅋ', dirText = mapOf(Diag.DOWN_LEFT to "z"))
        assertTrue(TapKeyResolver.isOtherScriptHint(made, Diag.DOWN_LEFT))
        assertEquals(t("z"), TapKeyResolver.resolve(made, TapGesture.Exit(Diag.DOWN_LEFT)))
        assertTrue(made.eightWay)
    }

    @Test
    fun `DL-08 chord keys - every diagonal of every key sends the tap's key without Shift, up carries Shift`() {
        assertEquals(ChordStroke(ChordKey.F, shift = false), ChordKeys.ofTap("f", TapGesture.Exit(Diag.UP_LEFT)))    // ㄹ ↖
        assertEquals(ChordStroke(ChordKey.F, shift = false), ChordKeys.ofTap("f", TapGesture.Exit(Diag.UP_RIGHT)))   // ㄹ ↗, not Shift
        assertEquals(ChordStroke(ChordKey.Q, shift = false), ChordKeys.ofTap("q", TapGesture.Exit(Diag.UP_RIGHT)))   // ㅂ ↗
        assertEquals(ChordStroke(ChordKey.Q, shift = true), ChordKeys.ofTap("q", TapGesture.Exit(Dir.UP)))           // ㅂ ↑
        for (k in letters(latin)) for (d in Diag.entries) {
            for (g in listOf(TapGesture.Exit(d), TapGesture.ExitReturn(d), TapGesture.Rub(d))) {
                assertEquals("${k.id} $g", ChordKeys.ofTap(k.id, TapGesture.Tap), ChordKeys.ofTap(k.id, g))
            }
        }
    }

    @Test
    fun `DL-09 while Ctrl or Alt is on the English Dubeolsik is drawn as the QWERTY without Hangul, no light-blue hint`() {
        assertSame(TapLayouts.QWERTY, TapLayouts.shown(latin, chordOn = true))
        assertSame(latin, TapLayouts.shown(latin, chordOn = false))
        assertSame(TapLayouts.QWERTY, TapLayouts.shown(plain, chordOn = true))
        assertTrue(TapLayouts.shown(latin, chordOn = true).keys.none { k -> WAYS.any { TapKeyResolver.isOtherScriptHint(k, it) } })
    }

    @Test
    fun `DL-10 every stroke on every key of the English Dubeolsik gives exactly one of text or jamo`() {
        val gestures = listOf(TapGesture.Tap) + WAYS.flatMap { listOf(TapGesture.Exit(it), TapGesture.ExitReturn(it), TapGesture.Rub(it)) }
        var n = 0
        for (k in latin.keys.filter { it.kind != TapKeyKind.FUNCTION }) for (g in gestures) {
            val o = TapKeyResolver.resolve(k, g)
            assertTrue("${k.id} $g $o", (o.text == null) != (o.jamo == null))
            n++
        }
        assertEquals(40 * gestures.size, n)
    }
}
