package kbd.app.view

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Looper
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import java.io.File
import java.time.Duration
import kbd.app.error.EngineGuard
import kbd.app.error.GuardedState
import kbd.app.feedback.FeedbackPort
import kbd.app.store.ErrorLog
import kbd.stroke.geom.Dir
import kbd.stroke.layout.FunctionKey
import kbd.stroke.layout.TapKeyDef
import kbd.stroke.layout.TapLayout
import kbd.stroke.layout.TapLayouts
import kbd.stroke.tap.ChordModifier
import kbd.stroke.tap.TapGesture
import kbd.stroke.tap.TapOutput
import kbd.stroke.threshold.ThresholdDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/**
 * LLD-11 §7.5 CV-01..CV-14: Ctrl and Alt on `TapKeyboardView` (LLD-05A §4, §7; SRS FR-TAP-03c, 15, 18; FSS#98) —
 * the touch path, the lit keys, the word labels and the accessibility nodes; CV-10..CV-14 Dubeolsik drawn as QWERTY
 * while either is on (FR-TAP-15 ⑥, FSS#117). The sink stands in for `InputDispatcher`: it toggles its chord as the
 * dispatcher does and tells the view; with [ridesOff] a key result also takes the chord off, as the dispatcher's
 * chord path does (FR-TAP-15 ②).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [ViewTestSdk.SDK])
@LooperMode(LooperMode.Mode.PAUSED)
class TapKeyboardChordViewTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val events = ArrayList<String>()
    private lateinit var view: TapKeyboardView
    private var ridesOff = false

    private val sink = object : TapSink {
        override var chord: Set<ChordModifier> = emptySet()

        override fun onTapOutput(key: TapKeyDef, out: TapOutput) {
            events += "out:" + (out.text ?: out.jamo.toString())
        }

        override fun onTapResult(key: TapKeyDef, out: TapOutput, gesture: TapGesture) {
            events += "result:${key.id}:" + (out.text ?: out.jamo.toString()) + ":$gesture"
            if (ridesOff && chord.isNotEmpty()) {
                chord = emptySet()
                view.chordChanged()
            }
        }

        override fun onFunctionDown(key: FunctionKey) {
            events += "down:$key"
            val m = when (key) {
                FunctionKey.CTRL -> ChordModifier.CTRL
                FunctionKey.ALT -> ChordModifier.ALT
                else -> return
            }
            chord = if (m in chord) chord - m else chord + m
            view.chordChanged()
        }

        override fun onFunctionUp(key: FunctionKey) {
            events += "up:$key"
        }
    }

    private val feedback = object : FeedbackPort {
        override fun key() {
            events += "key"
        }

        override fun error() {
            events += "error"
        }
    }

    private object NoState : GuardedState {
        override fun snapshot(): Any = Unit
        override fun restore(s: Any) {}
    }

    private var density = 1f
    private lateinit var touch: Touches

    private fun show(layout: TapLayout = TapLayouts.QWERTY, widthDp: Float = 360f, rowDp: Float = 48f) {
        val guard = EngineGuard(ErrorLog(File(tmp.root, "errors.log")), NoState)
        view = TapKeyboardView(RuntimeEnvironment.getApplication(), sink, guard, feedback)
        view.setLayout(layout, ThresholdDefaults.VALUES, rowDp)
        density = view.resources.displayMetrics.density
        layoutExactly(view, Math.round(widthDp * density), Math.round(6 * rowDp * density))
        touch = Touches(view)
    }

    private fun index(id: String) = TapLayouts.QWERTY.keys.indexOfFirst { it.id == id }
    private fun key(id: String) = TapLayouts.QWERTY.keys[index(id)]
    private fun cx(id: String) = key(id).let { (it.x + it.w / 2f) * density }
    private fun cy(id: String) = key(id).let { (it.row + it.rowSpan / 2f) * 48f * density }

    /** The keys as drawn: background colour and label text size by label. */
    private class Drawn : Canvas() {
        val colors = ArrayList<Int>()
        val textSizes = LinkedHashMap<String, Float>()
        /** Every text drawn, labels and edge hints, with its place, in drawing order. */
        val texts = ArrayList<Triple<String, Float, Float>>()

        override fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) {
            colors += paint.color
        }

        /** The colour of every text drawn, by text (FSS#157: the Hangul hints have their own). */
        val textColors = LinkedHashMap<String, Int>()

        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            textSizes.putIfAbsent(text, paint.textSize)
            textColors.putIfAbsent(text, paint.color)
            texts += Triple(text, x, y)
        }
    }

    private fun draw() = Drawn().also { view.draw(it) }

    private fun node(id: String): AccessibilityNodeInfo =
        view.accessibilityNodeProvider.createAccessibilityNodeInfo(index(id))!!

    @Test
    fun `CV-01 Ctrl and Alt act on press like the other function keys and do not repeat`() {
        show()
        touch.down(0, cx("ctrl"), cy("ctrl"))
        assertEquals(listOf("key", "down:CTRL"), events)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ViewConfiguration.getKeyRepeatTimeout() * 3L))
        assertEquals(listOf("key", "down:CTRL"), events)   // held: no repeat (FR-TAP-15 ①)
        touch.up(0)
        assertEquals(listOf("key", "down:CTRL", "up:CTRL"), events)
        events.clear()
        touch.tap(0, cx("alt"), cy("alt"))
        assertEquals(listOf("key", "down:ALT", "up:ALT"), events)
        assertEquals(setOf(ChordModifier.CTRL, ChordModifier.ALT), sink.chord)
        assertFalse(FunctionKey.CTRL in TapTouchLogic.REPEATING || FunctionKey.ALT in TapTouchLogic.REPEATING)
    }

    @Test
    fun `CV-02 a character key reaches the sink with its judged gesture, in press order`() {
        show()
        touch.tap(0, cx("c"), cy("c"))
        touch.down(0, cx("a"), cy("a"))
        touch.move(0, cx("a"), cy("a") - 40f * density, steps = 5)   // out of the top edge
        touch.down(1, cx("i"), cy("i"))
        touch.move(1, cx("i") - 30f * density, cy("i"), steps = 5)   // out of the left edge
        touch.up(1)                                                   // waits for a
        touch.up(0)
        assertEquals(
            listOf("result:c:c:${TapGesture.Tap}", "result:a:A:${TapGesture.Exit(Dir.UP)}", "result:i:[:${TapGesture.Exit(Dir.LEFT)}"),
            events.filter { it.startsWith("result") },
        )
        assertTrue(events.none { it.startsWith("out:") })   // the view calls the new entry point only
    }

    @Test
    fun `CV-03 a key that is on is drawn lit - unlike a function key, unlike a pressed key - and plain again when off`() {
        show()
        val ctrl = index("ctrl")
        val alt = index("alt")
        val esc = index("esc")
        val off = draw().colors
        assertEquals(off[esc], off[ctrl])
        assertEquals(off[esc], off[alt])

        touch.down(0, cx("ctrl"), cy("ctrl"))          // on from the press, under the finger too
        touch.down(1, cx("esc"), cy("esc"))            // a pressed key, to compare
        val held = draw().colors
        assertNotEquals(off[esc], held[ctrl])          // not a plain function key
        assertNotEquals(held[esc], held[ctrl])         // not a pressed key
        assertNotEquals(off[esc], held[esc])
        assertEquals(off[alt], held[alt])
        touch.up(1)
        touch.up(0)
        val on = draw().colors
        assertEquals(held[ctrl], on[ctrl])             // stays lit after the release
        assertEquals(off[esc], on[esc])
        assertTrue(view.isChordOn(key("ctrl")))
        assertFalse(view.isChordOn(key("alt")))
        assertFalse(view.isChordOn(key("esc")))

        sink.chord = setOf(ChordModifier.ALT)          // Ctrl rode on a key; the dispatcher tells the view
        view.chordChanged()
        val moved = draw().colors
        assertEquals(off[ctrl], moved[ctrl])
        assertEquals(on[ctrl], moved[alt])
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)   // real text widths
    fun `CV-04 the four words share one text size, no larger than the other labels, and fit their key`() {
        for ((widthDp, rowDp) in listOf(360f to 48f, 327.3f to 48f, 320f to 48f, 320f to 40f, 800f to 48f)) {
            show(widthDp = widthDp, rowDp = rowDp)
            val d = draw()
            val words = listOf("Esc", "Ctrl", "Alt", "Del").map { d.textSizes.getValue(it) }
            assertEquals("$widthDp", 1, words.toSet().size)
            assertEquals(view.wordTextSizePx, words[0], 0f)
            assertTrue("$widthDp", view.wordTextSizePx <= view.labelTextSizePx)
            assertEquals(view.labelTextSizePx, d.textSizes.getValue("⇥"), 0f)   // the other edit row labels keep their size
            assertEquals(view.labelTextSizePx, d.textSizes.getValue("q"), 0f)
            val inner = (widthDp / 10f - 2 * (2f + 2f)) * density               // key − 2 × (inset 2 dp + pad 2 dp)
            val paint = Paint().apply { textSize = view.wordTextSizePx }
            for (w in listOf("Esc", "Ctrl", "Alt", "Del")) assertTrue("$w at $widthDp", paint.measureText(w) <= inner)
            // Shrunk only as far as needed: on a wide key the words keep the label size.
            if (widthDp >= 800f) assertEquals(view.labelTextSizePx, view.wordTextSizePx, 0f)
            if (widthDp <= 360f) assertTrue("$widthDp", view.wordTextSizePx < view.labelTextSizePx)
        }
    }

    @Test
    fun `CV-05 WordLabelFit keeps the size when the word fits and scales it down to fit when it does not`() {
        assertEquals(20f, WordLabelFit.size(20f, widestAtBase = 24f, innerWidth = 24f), 0f)
        assertEquals(20f, WordLabelFit.size(20f, widestAtBase = 10f, innerWidth = 24f), 0f)
        assertEquals(16f, WordLabelFit.size(20f, widestAtBase = 30f, innerWidth = 24f), 1e-4f)
        assertEquals(10f, WordLabelFit.size(20f, widestAtBase = 48f, innerWidth = 24f), 1e-4f)
        assertEquals(0f, WordLabelFit.size(20f, widestAtBase = 30f, innerWidth = -3f), 0f)
        assertEquals(20f, WordLabelFit.size(20f, widestAtBase = 0f, innerWidth = 24f), 0f)   // nothing measured
    }

    @Test
    fun `CV-06 the Ctrl and Alt nodes are toggles that tell their state, the other keys are not`() {
        show()
        for (id in listOf("ctrl", "alt")) {
            val n = node(id)
            assertTrue(id, n.isCheckable)
            assertFalse(id, n.isChecked)
            assertEquals("android.widget.ToggleButton", n.className.toString())
        }
        assertEquals("Ctrl", node("ctrl").contentDescription.toString())
        assertEquals("Alt", node("alt").contentDescription.toString())
        for (id in listOf("esc", "tab", "a", "mode")) assertFalse(id, node(id).isCheckable)

        touch.tap(0, cx("ctrl"), cy("ctrl"))
        assertTrue(node("ctrl").isChecked)
        assertFalse(node("alt").isChecked)
        sink.chord = emptySet()                 // rode on a key
        view.chordChanged()
        assertFalse(node("ctrl").isChecked)
    }

    @Test
    fun `CV-07 the click action on a node toggles like a touch, and a clicked letter is a tap`() {
        show()
        val provider = view.accessibilityNodeProvider
        assertTrue(provider.performAction(index("ctrl"), AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals(listOf("down:CTRL", "up:CTRL"), events)
        assertTrue(node("ctrl").isChecked)
        events.clear()
        assertTrue(provider.performAction(index("c"), AccessibilityNodeInfo.ACTION_CLICK, null))
        assertEquals(listOf("result:c:c:${TapGesture.Tap}"), events)
        events.clear()
        assertTrue(provider.performAction(index("ctrl"), AccessibilityNodeInfo.ACTION_CLICK, null))
        assertFalse(node("ctrl").isChecked)
    }

    @Test
    fun `CV-08 the Dubeolsik view has the same two keys and the same display`() {
        show(TapLayouts.DUBEOLSIK)
        assertEquals(TapLayouts.QWERTY.keys.map { it.id }, TapLayouts.DUBEOLSIK.keys.map { it.id })
        touch.tap(0, cx("alt"), cy("alt"))
        assertEquals(listOf("key", "down:ALT", "up:ALT"), events)
        assertTrue(view.isChordOn(TapLayouts.DUBEOLSIK.keys[index("alt")]))
        val c = draw().colors
        assertNotEquals(c[index("esc")], c[index("alt")])
        assertTrue(node("alt").isChecked)
    }

    @Test
    fun `CV-09 a sink without chords shows nothing on (the practice keyboard)`() {
        val plain = object : TapSink {
            override fun onTapOutput(key: TapKeyDef, out: TapOutput) = Unit
            override fun onFunctionDown(key: FunctionKey) = Unit
            override fun onFunctionUp(key: FunctionKey) = Unit
        }
        val guard = EngineGuard(ErrorLog(File(tmp.root, "errors.log")), NoState)
        view = TapKeyboardView(RuntimeEnvironment.getApplication(), plain, guard, feedback)
        view.setLayout(TapLayouts.QWERTY, ThresholdDefaults.VALUES, 48f)
        density = view.resources.displayMetrics.density
        layoutExactly(view, Math.round(360f * density), Math.round(288f * density))
        Touches(view).tap(0, cx("ctrl"), cy("ctrl"))
        assertEquals(emptySet<ChordModifier>(), plain.chord)
        assertFalse(view.isChordOn(key("ctrl")))
        val c = draw().colors
        assertEquals(c[index("esc")], c[index("ctrl")])
        assertFalse(node("ctrl").isChecked)
    }

    // CV-10..CV-14: Dubeolsik drawn as QWERTY while Ctrl or Alt is on (SRS FR-TAP-15 ⑥, FSS#117).

    /** What a QWERTY view draws and names with [chord] on: the reference the Dubeolsik view must match. */
    private fun qwertyDrawing(chord: Set<ChordModifier>): Pair<List<Triple<String, Float, Float>>, List<String>> {
        val saved = sink.chord
        sink.chord = chord
        show(TapLayouts.QWERTY)
        val drawn = draw().texts.toList()
        val names = TapLayouts.QWERTY.keys.map { node(it.id).contentDescription.toString() }
        sink.chord = saved
        events.clear()
        return drawn to names
    }

    private fun names() = TapLayouts.DUBEOLSIK.keys.map { node(it.id).contentDescription.toString() }

    private fun hangulDrawn(d: Drawn) = d.texts.any { (t, _, _) -> t.any { it in '\u3131'..'\u318E' } }

    private fun bounds(): List<android.graphics.Rect> =
        (0 until view.keyCount).map { android.graphics.Rect().also { r -> view.keyBoundsPx(it, r) } }

    @Test
    fun `CV-10 Ctrl on draws and names Dubeolsik as QWERTY in the same places, a key still resolves Dubeolsik`() {
        val (qwerty, qwertyNames) = qwertyDrawing(setOf(ChordModifier.CTRL))
        show(TapLayouts.DUBEOLSIK)
        val off = draw()
        val offNames = names()
        val offBounds = bounds()
        assertTrue(hangulDrawn(off))
        assertEquals("ㅊ", node("c").contentDescription.toString())

        touch.tap(0, cx("ctrl"), cy("ctrl"))
        val on = draw()
        assertEquals(qwerty, on.texts)                    // labels and edge hints, place for place (FR-TAP-15 ⑥)
        assertFalse(hangulDrawn(on))
        assertEquals(qwertyNames, names())                // screen reader names too
        assertEquals("c", node("c").contentDescription.toString())
        assertEquals("Ctrl", node("ctrl").contentDescription.toString())
        assertEquals(offBounds, bounds())                 // nothing moves (FSS#105)
        assertEquals(off.colors.size, on.colors.size)

        events.clear()
        touch.tap(0, cx("c"), cy("c"))                    // touch is the set layout's: the sink gets the ㅊ key
        assertEquals(listOf("result:c:ㅊ:${TapGesture.Tap}"), events.filter { it.startsWith("result") })
        assertEquals(TapLayouts.DUBEOLSIK.keys[index("c")], view.keyAt(index("c")))
        assertEquals(TapLayouts.QWERTY.keys[index("c")], view.shownKeyAt(index("c")))

        touch.tap(0, cx("ctrl"), cy("ctrl"))              // pressed again: off, Dubeolsik again
        assertEquals(off.texts, draw().texts)
        assertEquals(offNames, names())
    }

    @Test
    fun `CV-11 Alt on alone draws QWERTY too`() {
        val (qwerty, qwertyNames) = qwertyDrawing(setOf(ChordModifier.ALT))
        show(TapLayouts.DUBEOLSIK)
        val off = draw().texts
        touch.tap(0, cx("alt"), cy("alt"))
        assertEquals(setOf(ChordModifier.ALT), sink.chord)
        assertEquals(qwerty, draw().texts)
        assertEquals(qwertyNames, names())
        touch.tap(0, cx("alt"), cy("alt"))
        assertEquals(off, draw().texts)
    }

    @Test
    fun `CV-12 both on, then one off - QWERTY at every step until both are off`() {
        val (qwerty, qwertyNames) = qwertyDrawing(setOf(ChordModifier.CTRL))
        show(TapLayouts.DUBEOLSIK)
        val off = draw().texts
        val offNames = names()
        val steps = listOf(
            "ctrl" to setOf(ChordModifier.CTRL),
            "alt" to setOf(ChordModifier.CTRL, ChordModifier.ALT),
            "ctrl" to setOf(ChordModifier.ALT),           // Ctrl off, Alt left: no flicker back to Dubeolsik
        )
        for ((id, chord) in steps) {
            touch.tap(0, cx(id), cy(id))
            assertEquals(chord, sink.chord)
            assertEquals("$chord", qwerty, draw().texts)  // the edit row words are the same on both layouts
            assertEquals("$chord", qwertyNames, names())
        }
        // Alt on then Ctrl on, then Alt off first: the same.
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        touch.tap(0, cx("alt"), cy("alt"))
        assertEquals(setOf(ChordModifier.CTRL), sink.chord)
        assertEquals(qwerty, draw().texts)
        touch.tap(0, cx("ctrl"), cy("ctrl"))              // both off
        assertEquals(emptySet<ChordModifier>(), sink.chord)
        assertEquals(off, draw().texts)
        assertEquals(offNames, names())
    }

    @Test
    fun `CV-13 a key that both ride on turns them off and Dubeolsik comes back`() {
        show(TapLayouts.DUBEOLSIK)
        val off = draw().texts
        val offNames = names()
        ridesOff = true
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        touch.tap(0, cx("alt"), cy("alt"))
        assertFalse(hangulDrawn(draw()))
        touch.tap(0, cx("c"), cy("c"))                    // Ctrl + Alt + C: both rode on it
        assertEquals("result:c:ㅊ:${TapGesture.Tap}", events.last { it.startsWith("result") })
        assertEquals(emptySet<ChordModifier>(), sink.chord)
        assertEquals(off, draw().texts)
        assertEquals(offNames, names())
        // A mode key or a new field turns them off the same way: the sink empties its chord and tells the view.
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        sink.chord = emptySet()
        view.chordChanged()
        assertEquals(off, draw().texts)
    }

    @Test
    fun `CV-14 the QWERTY view draws the same with or without Ctrl, and a sink without chords keeps Dubeolsik`() {
        show(TapLayouts.QWERTY)
        val off = draw().texts
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        touch.tap(0, cx("alt"), cy("alt"))
        assertEquals(off, draw().texts)
        assertEquals(TapLayouts.QWERTY, TapLayouts.shown(TapLayouts.QWERTY, chordOn = true))
        assertEquals(TapLayouts.DUBEOLSIK, TapLayouts.shown(TapLayouts.DUBEOLSIK, chordOn = false))
        assertEquals(TapLayouts.QWERTY, TapLayouts.shown(TapLayouts.DUBEOLSIK, chordOn = true))

        val plain = object : TapSink {                    // the practice keyboard: Ctrl never turns on
            override fun onTapOutput(key: TapKeyDef, out: TapOutput) = Unit
            override fun onFunctionDown(key: FunctionKey) = Unit
            override fun onFunctionUp(key: FunctionKey) = Unit
        }
        val guard = EngineGuard(ErrorLog(File(tmp.root, "errors2.log")), NoState)
        view = TapKeyboardView(RuntimeEnvironment.getApplication(), plain, guard, feedback)
        view.setLayout(TapLayouts.DUBEOLSIK, ThresholdDefaults.VALUES, 48f)
        layoutExactly(view, Math.round(360f * density), Math.round(288f * density))
        Touches(view).tap(0, cx("ctrl"), cy("ctrl"))
        assertTrue(hangulDrawn(draw()))
        assertEquals("ㅊ", node("c").contentDescription.toString())
    }

    // CV-15..CV-17: the Dubeolsik jamo on the QWERTY keys (FSS#157, SRS FR-TAP-01c ⑤⑥⑧).

    @Test
    fun `CV-15 the Hangul QWERTY draws its jamo light blue in the upper corners, every other hint grey, one size`() {
        show(TapLayouts.QWERTY_HANGUL)
        val d = draw()
        val blue = 0xFF8EC5FF.toInt()
        val grey = 0xFFB0B0B0.toInt()
        val r = view.keyAt(index("r"))!!
        val rect = android.graphics.Rect().also { view.keyBoundsPx(index("r"), it) }
        fun at(s: String) = d.texts.filter { it.first == s }
        // r: ㄱ at the left of its top edge, ㄲ at the right, R in the middle (one row of text, same y).
        val g = at("ㄱ").single { it.second < rect.centerX() && it.second >= rect.left }
        val gg = at("ㄲ").single()
        val cap = at("R").single()
        assertTrue(g.second < cap.second && cap.second < gg.second)
        assertEquals(g.third, cap.third, 0.01f)
        assertEquals(g.third, gg.third, 0.01f)
        assertTrue(g.third < rect.centerY())
        assertEquals(blue, d.textColors["ㄱ"])
        assertEquals(blue, d.textColors["ㄲ"])
        assertEquals(grey, d.textColors["R"])
        assertEquals(grey, d.textColors["["])   // i ← stays grey
        // One size with the other hints (40 % of the label) at the default row height.
        assertEquals(d.textSizes.getValue("R"), d.textSizes.getValue("ㄱ"), 0.01f)
        assertEquals(view.labelTextSizePx * 0.4f, d.textSizes.getValue("ㄱ"), 0.01f)
        // 26 ↖ and 7 ↗ hints in blue, nothing else blue; the names stay the English letters (OD-9).
        val blueTexts = d.texts.filter { d.textColors[it.first] == blue }.map { it.first }
        assertEquals(33, blueTexts.size)
        assertEquals("r", node("r").contentDescription.toString())
        assertEquals(TapLayouts.QWERTY_HANGUL.keys[index("r")], r)
    }

    @Test
    fun `CV-16 Ctrl or Alt on hides the Hangul hints - the drawing of the QWERTY without Hangul - and off brings them back`() {
        val (qwerty, qwertyNames) = qwertyDrawing(setOf(ChordModifier.CTRL))
        show(TapLayouts.QWERTY_HANGUL)
        val off = draw().texts
        assertTrue(hangulDrawn(draw()))
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        assertFalse(hangulDrawn(draw()))
        assertEquals(qwerty, draw().texts)
        assertEquals(qwertyNames, TapLayouts.QWERTY.keys.map { node(it.id).contentDescription.toString() })
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        assertEquals(off, draw().texts)
        // The Dubeolsik view with Ctrl on draws the same QWERTY, without Hangul hints (FR-TAP-15 ⑥).
        show(TapLayouts.DUBEOLSIK)
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        assertEquals(qwerty, draw().texts)
    }

    @Test
    fun `CV-17 HintFit keeps the hint size when an edge's three hints fit and scales them down when they would overlap`() {
        assertEquals(1f, HintFit.scale(30f, left = 8f, center = 6f, right = 8f, gap = 2f), 0f)    // 2·8 + 6 + 4 = 26
        assertEquals(1f, HintFit.scale(26f, left = 8f, center = 6f, right = 8f, gap = 2f), 0f)    // just fits
        assertEquals(0.5f, HintFit.scale(15f, left = 8f, center = 6f, right = 4f, gap = 2f), 1e-4f)   // (15 − 4) / 22
        assertEquals(1f, HintFit.scale(10f, left = 0f, center = 6f, right = 0f, gap = 2f), 0f)    // one hint: nothing to overlap
        assertEquals(0.5f, HintFit.scale(10f, left = 8f, center = 0f, right = 8f, gap = 2f), 1e-4f)   // corners only: (10 − 2) / 16
        assertEquals(0f, HintFit.scale(2f, left = 8f, center = 6f, right = 8f, gap = 2f), 0f)
        // Larger rows make larger hints on keys of the same width: from some height on, smaller than 40 % of the label.
        show(TapLayouts.QWERTY_HANGUL, widthDp = 300f, rowDp = 120f)
        val d = draw()
        assertTrue(d.textSizes.getValue("ㅃ") <= view.labelTextSizePx * 0.4f + 0.01f)
    }
    @Test
    fun `CV-18 the English Dubeolsik draws its letters light blue in the upper corners, the shift jamo grey between, one size (FSS 160)`() {
        show(TapLayouts.DUBEOLSIK_LATIN)
        val d = draw()
        val blue = 0xFF8EC5FF.toInt()
        val grey = 0xFFB0B0B0.toInt()
        val rect = android.graphics.Rect().also { view.keyBoundsPx(index("r"), it) }
        fun at(s: String) = d.texts.filter { it.first == s }
        // ㄱ (r): r at the left of its top edge, R at the right, ㄲ in the middle (one row of text, same y).
        val small = at("r").single()
        val shift = at("ㄲ").single()
        val cap = at("R").single()
        assertTrue(small.second < shift.second && shift.second < cap.second)
        assertTrue(small.second >= rect.left && cap.second <= rect.right)
        assertEquals(small.third, shift.third, 0.01f)
        assertEquals(small.third, cap.third, 0.01f)
        assertTrue(small.third < rect.centerY())
        assertEquals(blue, d.textColors["r"])
        assertEquals(blue, d.textColors["R"])
        assertEquals(grey, d.textColors["ㄲ"])
        assertEquals(grey, d.textColors["ㅙ"])   // a compound vowel is Dubeolsik's own: grey
        assertEquals(grey, d.textColors["["])
        assertEquals(d.textSizes.getValue("ㄲ"), d.textSizes.getValue("r"), 0.01f)
        assertEquals(view.labelTextSizePx * 0.4f, d.textSizes.getValue("r"), 0.01f)
        // 26 small and 26 capital letters in blue, nothing else; the names stay the jamo (FR-TAP-02h ⑧).
        val blueTexts = d.texts.filter { d.textColors[it.first] == blue }.map { it.first }
        assertEquals(52, blueTexts.size)
        assertEquals("qwertyuiopasdfghjklzxcvbnm".toSet(), blueTexts.filter { it.single().isLowerCase() }.map { it.single() }.toSet())
        assertEquals("ㄱ", node("r").contentDescription.toString())
        // Without English (numeric-like fields): nothing blue.
        show(TapLayouts.DUBEOLSIK)
        val p = draw()
        assertTrue(p.texts.none { p.textColors[it.first] == blue })
    }

    @Test
    fun `CV-19 Ctrl or Alt on draws the English Dubeolsik as the QWERTY without Hangul, off brings the letters back (FSS 160)`() {
        val (qwerty, qwertyNames) = qwertyDrawing(setOf(ChordModifier.ALT))
        show(TapLayouts.DUBEOLSIK_LATIN)
        val off = draw().texts
        assertTrue(hangulDrawn(draw()))
        touch.tap(0, cx("alt"), cy("alt"))
        assertFalse(hangulDrawn(draw()))
        assertEquals(qwerty, draw().texts)
        assertEquals(qwertyNames, TapLayouts.QWERTY.keys.map { node(it.id).contentDescription.toString() })
        touch.tap(0, cx("alt"), cy("alt"))
        assertEquals(off, draw().texts)
    }

    @Test
    fun `CV-20 the password fields' QWERTY draws the Hangul as the Hangul QWERTY does, Ctrl on hides it, names the letters (FSS 165)`() {
        val (qwerty, qwertyNames) = qwertyDrawing(setOf(ChordModifier.CTRL))
        show(TapLayouts.QWERTY_HANGUL)
        val hangul = draw()
        show(TapLayouts.QWERTY_HANGUL_HINTS)
        val hints = draw()
        // The same texts in the same places, colours and sizes: 26 ↖ and 7 ↗ in light blue (FR-TAP-01c ③⑤).
        assertEquals(hangul.texts, hints.texts)
        assertEquals(hangul.textColors, hints.textColors)
        assertEquals(hangul.textSizes, hints.textSizes)
        assertEquals(33, hints.texts.count { hints.textColors[it.first] == 0xFF8EC5FF.toInt() })
        assertEquals("r", node("r").contentDescription.toString())
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        assertFalse(hangulDrawn(draw()))
        assertEquals(qwerty, draw().texts)
        assertEquals(qwertyNames, TapLayouts.QWERTY.keys.map { node(it.id).contentDescription.toString() })
        touch.tap(0, cx("ctrl"), cy("ctrl"))
        assertEquals(hints.texts, draw().texts)
    }
}
