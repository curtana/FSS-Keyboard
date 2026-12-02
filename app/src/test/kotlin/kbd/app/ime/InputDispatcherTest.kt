package kbd.app.ime

import kbd.app.error.EngineGuard
import kbd.app.feedback.FeedbackPort
import kbd.app.store.ErrorLog
import kbd.hangul.compose.ComposePolicy
import kbd.hangul.compose.HangulComposer
import kbd.hangul.event.ComposeResult
import kbd.hangul.event.JamoEvent
import kbd.hangul.jamo.Jamo
import kbd.stroke.geom.KeyGeom
import kbd.stroke.geom.StrokePoint
import kbd.stroke.layout.FunctionKey
import kbd.stroke.layout.TapKeyDef
import kbd.stroke.layout.TapLayout
import kbd.stroke.layout.TapLayouts
import kbd.stroke.tap.TapGesture
import kbd.stroke.tap.TapGestureClassifier
import kbd.stroke.tap.TapKeyResolver
import kbd.stroke.tap.TapOutput
import kbd.stroke.threshold.ThresholdDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * LLD-11 §7.4 ID-01..ID-08, ID-11, ID-12, ID-14..ID-17, ID-19, ID-20, ID-23, ID-24, §5.4 RT-03, RT-04,
 * §7.5 EG-05 (LLD-08 §6). Graffiti IDs (ID-09, 10, 13, 18, 21, 22) belong to T31.
 */
class InputDispatcherTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private class FakePort : EditorPort {
        val calls = mutableListOf<String>()
        var throwOnFinish = false
        /** The editor fails at the start of the next composing write. */
        var throwOnBegin = false
        override fun commitText(text: String) { calls += "commit($text)" }
        override fun setComposingText(text: String) { calls += "compose($text)" }
        override fun finishComposingText() {
            if (throwOnFinish) throw IllegalStateException("finish")
            calls += "finish"
        }
        override fun deleteBefore() { calls += "del" }
        override fun sendKey(key: EditorKey) { calls += "key($key)" }
        override fun performEditorAction(actionId: Int) { calls += "action($actionId)" }
        override fun setSelection(start: Int, end: Int) { calls += "sel($start,$end)" }
        override fun beginBatch() {
            if (throwOnBegin) throw IllegalStateException("begin")
            calls += "begin"
        }
        override fun endBatch() { calls += "end" }
    }

    private class FakeFeedback : FeedbackPort {
        var keys = 0
        var errors = 0
        override fun key() { keys++ }
        override fun error() { errors++ }
    }


    private val port = FakePort()
    private val feedback = FakeFeedback()
    private val cc = ComposingController(port)
    private val saved = mutableListOf<InputMode>()
    private val shown = mutableListOf<InputMode>()
    private var modes = ModeController(InputMode.entries.toList(), InputMode.DUBEOLSIK)
    private val d = newDispatcher()

    private fun newDispatcher() = InputDispatcher(modes, cc, feedback) { saved += it }.also { it.onShowMode = { m -> shown += m } }

    private fun field(
        fieldClass: FieldClass = FieldClass.TEXT,
        password: Boolean = false,
        multiLine: Boolean = false,
        enterAction: Int? = null,
    ) = FieldInfo(fieldClass, isPassword = password, noLearning = false, multiLine = multiLine, enterAction = enterAction)

    private fun jamo(c: Char) = Jamo.ofCompat(c)!!

    private fun key(layout: TapLayout, id: String): TapKeyDef = layout.keys.single { it.id == id }

    /** The key of [j] in the Dubeolsik of an ordinary field: with English on ↖ ↗ (FSS#160). */
    private fun dubeolsikKey(j: Char): TapKeyDef = TapLayouts.DUBEOLSIK_LATIN.keys.single { it.jamo == j }

    private fun dubeolsik() {
        d.composer = HangulComposer(ComposePolicy.DUBEOLSIK)
    }


    /** Dubeolsik letter taps, through the same resolver path as the view. */
    private fun type(text: String) {
        for (c in text) {
            val k = dubeolsikKey(c)
            d.onTapOutput(k, TapKeyResolver.resolve(k, TapGesture.Tap))
        }
    }

    /** Dubeolsik "고", composing. */
    private fun composeGo() {
        dubeolsik()
        type("ㄱㅗ")
    }

    /** One stroke on [key] of a 360×288 dp window with 48 dp rows, through [legs] (dx, dy) from the key centre. */
    private fun stroke(key: TapKeyDef, vararg legs: Pair<Float, Float>): TapOutput {
        val rect = key.rect(1f, 48f)
        val geom = KeyGeom.build(key.id, rect, 360f, 288f)
        val cls = TapGestureClassifier(geom, ThresholdDefaults.VALUES.minCrossDp)
        var x = (rect.left + rect.right) / 2
        var y = (rect.top + rect.bottom) / 2
        var t = 0L
        cls.begin(StrokePoint(x, y, t))
        for ((dx, dy) in legs) {
            val n = 20
            repeat(n) {
                x += dx / n
                y += dy / n
                t += 8
                cls.add(StrokePoint(x, y, t))
            }
        }
        return TapKeyResolver.resolve(key, cls.finish(StrokePoint(x, y, t + 8)))
    }

    @Test
    fun `ID-40 no compound final in one stroke - ㄹ up on 다 is 달, ㄱ then makes 닭, ⌫ gives 달 (issue 242, FSS 109, FSS 160)`() {
        dubeolsik()
        type("ㄷㅏ")
        val r = dubeolsikKey('ㄹ')
        d.onTapOutput(r, TapKeyResolver.resolve(r, TapGesture.Exit(kbd.stroke.geom.Dir.UP)))   // ㄺ until FSS#160: now ㄹ
        assertEquals("달", cc.composingShown)
        type("ㄱ")
        assertEquals("닭", cc.composingShown)
        d.onFunctionDown(FunctionKey.BACKSPACE)
        assertEquals("달", cc.composingShown)
    }

    /** What the editor shows after [port]'s calls: committed text plus the composing text. */
    private fun shownText(calls: List<String>): String {
        val text = StringBuilder()
        var composing = ""
        for (c in calls) when {
            c.startsWith("compose(") -> composing = c.removePrefix("compose(").removeSuffix(")")
            c.startsWith("commit(") -> { text.append(c.removePrefix("commit(").removeSuffix(")")); composing = "" }
            c == "finish" -> { text.append(composing); composing = "" }
            c == "del" -> if (text.isNotEmpty()) text.setLength(text.length - 1)
        }
        return text.toString() + composing
    }

    /**
     * Dubeolsik input from [keys]: a jamo alone is a tap on its key, a jamo then an arrow (↑ ← → ↓, or a diagonal
     * ↖ ↗ ↙ ↘, FSS#109) a stroke that way, and ⌫ a backspace. Returns what the editor shows, on a fresh composer.
     */
    private fun shownAfter(keys: String): String {
        d.finishAll()                     // the case before is done
        dubeolsik()
        port.calls.clear()
        var i = 0
        while (i < keys.length) {
            val c = keys[i]
            if (c == '⌫') {
                d.onFunctionDown(FunctionKey.BACKSPACE)
                i++
                continue
            }
            val dir = when (keys.getOrNull(i + 1)) {
                '↑' -> kbd.stroke.geom.Dir.UP
                '←' -> kbd.stroke.geom.Dir.LEFT
                '→' -> kbd.stroke.geom.Dir.RIGHT
                '↓' -> kbd.stroke.geom.Dir.DOWN
                '↖' -> kbd.stroke.geom.Diag.UP_LEFT
                '↗' -> kbd.stroke.geom.Diag.UP_RIGHT
                '↙' -> kbd.stroke.geom.Diag.DOWN_LEFT
                '↘' -> kbd.stroke.geom.Diag.DOWN_RIGHT
                else -> null
            }
            val k = dubeolsikKey(c)
            d.onTapOutput(k, TapKeyResolver.resolve(k, if (dir == null) TapGesture.Tap else TapGesture.Exit(dir)))
            i += if (dir == null) 1 else 2
        }
        return shownText(port.calls)
    }

    @Test
    fun `ID-41 the former paired-vowel strokes compose as the plain vowel tapped - merge, dokkaebibul, ⌫ unit (FSS 104, FSS 107, FSS 141)`() {
        val cases = listOf(
            "ㄱㅗ↑" to "고", "ㄱㅓ←" to "거", "ㄱㅏ→" to "가", "ㄱㅜ↓" to "구",   // 교 겨 갸 규 until FSS#141
            "ㄱㅗ↑ㅏ" to "과",       // the plain ㅗ merges with ㅏ, as tapped
            "ㄱㅏㄱㅓ←" to "가거",   // dokkaebibul: the final ㄱ goes to the next syllable
            "ㄱㅜ↓ㄹ" to "굴",
            "ㄱㅜㅓ←" to "궈",       // ㅜ + ㅓ merges
            "ㄱㅜㅓ" to "궈",        // the tap
            "ㄱㅏㅌ↑" to "같",       // ㅌ ↑ is ㅌ again (FSS#109; ㄾ in FSS#107)
            "ㄱㅏㅌ←" to "같",
            "ㄱㅏㅌ" to "같",
            "ㄱㅗ↑⌫" to "ㄱ",        // ⌫ takes the vowel, one unit
            "ㄱㅏㅌ↑⌫" to "가",      // ⌫ takes the final ㅌ (FSS#109; 갈 while ㅌ ↑ was ㄾ)
        )
        val taps = mapOf("ㅗ↑" to "ㅗ", "ㅓ←" to "ㅓ", "ㅏ→" to "ㅏ", "ㅜ↓" to "ㅜ", "ㅌ↑" to "ㅌ", "ㅌ←" to "ㅌ")
        for ((keys, expected) in cases) {
            assertEquals(keys, expected, shownAfter(keys))
            // The same as the keys typed by taps (ㄾ as ㄹ ㅌ).
            val tapped = taps.entries.fold(keys) { s, (stroke, jamo) -> s.replace(stroke, jamo) }
            assertEquals("$keys = $tapped", shownAfter(tapped), shownAfter(keys))
        }
    }

    @Test
    fun `ID-42 no compound final in one stroke - the former ways type the plain consonant, compound finals come from two consonants (FSS 160)`() {
        // SRS 0.99 FR-TAP-02c ①④: 가 + a stroke where a compound final was until FSS#160 is 가 + the consonant's tap.
        val cases = listOf(
            "ㄱㅏㄹ↑" to "갈", "ㄱㅏㄹ←" to "갈", "ㄱㅏㄹ→" to "갈", "ㄱㅏㄹ↙" to "갈", "ㄱㅏㄹ↓" to "갈", "ㄱㅏㄹ↘" to "갈",
            "ㄱㅏㄱ→" to "각", "ㄱㅏㄴ↑" to "간", "ㄱㅏㄴ→" to "간", "ㄱㅏㅂ→" to "갑",
            "ㄱㅏㄱ↓" to "각", "ㄱㅏㅂ↓" to "갑", "ㄱㅏㅅ↓" to "갓", "ㄱㅏㅍ↑" to "갚",   // directions with nothing (FR-TAP-02c ④)
            // FR-HGL-02: two consonants make the compound final, dokkaebibul and ⌫ as ever.
            "ㄷㅏㄹㄱ" to "닭", "ㄷㅏㄹㄱㅏ" to "달가", "ㄷㅏㄹㄱ⌫" to "달", "ㄱㅏㅂㅅ" to "값",
            "ㄷㅏㄹ←ㄱ" to "닭",   // a stroke on an empty way is the tap: ㄹ, then ㄱ joins it
        )
        for ((keys, expected) in cases) assertEquals(keys, expected, shownAfter(keys))
    }

    @Test
    fun `ID-44 a Dubeolsik key's English letter commits the syllable first, backspace takes the letter only, the next jamo starts anew (FSS 160, FR-TAP-02h ④)`() {
        // ↖ small, ↗ capital of the same place (SRS FR-TAP-02h ①); text, not a jamo: finishAll then the letter (FR-TAP-11a).
        assertEquals("가q", shownAfter("ㄱㅏㅂ↖"))
        assertEquals("가Q", shownAfter("ㄱㅏㅂ↗"))
        assertEquals("ㄱf", shownAfter("ㄱㄹ↖"))
        assertEquals("갈F", shownAfter("ㄱㅏㄹㄹ↗"))
        assertEquals("과m", shownAfter("ㄱㅗㅏㅡ↖"))
        // The calls: the syllable is finished before the letter is committed; the composer is empty after it.
        shownAfter("ㄱㅏㅂ↖")
        assertEquals(listOf("finish", "commit(q)"), port.calls.filter { it == "finish" || it.startsWith("commit(") })
        assertFalse(d.composer!!.isComposing())
        // ⌫ after it deletes the letter only, never reopens 가 (FR-CMN-07 commit boundary).
        assertEquals("가", shownAfter("ㄱㅏㅂ↖⌫"))
        assertTrue(port.calls.contains("del"))
        assertFalse(d.composer!!.isComposing())
        // A jamo after the letter starts a new syllable.
        assertEquals("가q나", shownAfter("ㄱㅏㅂ↖ㄴㅏ"))
        // The other diagonals: ㅗ ↘ ㅙ and ㅜ ↙ ㅞ stay compound vowels; an empty ↙ ↘ is the tap.
        assertEquals("괘", shownAfter("ㄱㅗ↘"))
        assertEquals("궤", shownAfter("ㄱㅜ↙"))
        assertEquals("갑", shownAfter("ㄱㅏㅂ↙"))
    }

    // ---- RT ----

    @Test
    fun `RT-03 backspace press and two repeats on 닭 give 달 then 다 then ㄷ`() {
        dubeolsik()
        type("ㄷㅏㄹㄱ")
        assertEquals("닭", cc.composingShown)
        val after = mutableListOf<String>()
        repeat(3) {   // press, then two repeats: each repeat is one onFunctionDown (LLD-05A §6)
            d.onFunctionDown(FunctionKey.BACKSPACE)
            after += cc.composingShown
        }
        assertEquals(listOf("달", "다", "ㄷ"), after)
        assertFalse(port.calls.contains("del"))
    }

    @Test
    fun `RT-04 arrow press and two repeats send DPAD_RIGHT three times, finished before the first`() {
        dubeolsik()
        type("ㄱㅏㄱ")
        port.calls.clear()
        repeat(3) { d.onFunctionDown(FunctionKey.ARROW_RIGHT) }
        assertEquals(listOf("finish", "key(DPAD_RIGHT)", "key(DPAD_RIGHT)", "key(DPAD_RIGHT)"), port.calls)
    }

    // ---- ID ----

    @Test
    fun `ID-01 number row 2 up while composing 각 finishes then commits @`() {
        dubeolsik()
        type("ㄱㅏㄱ")
        port.calls.clear()
        val two = key(TapLayouts.DUBEOLSIK, "2")
        d.onTapOutput(two, stroke(two, 0f to -40f))
        assertEquals(listOf("finish", "commit(@)"), port.calls)
        assertFalse(d.composer!!.isComposing())
    }

    @Test
    fun `ID-02 tab key while composing 각 finishes then commits tab`() {
        dubeolsik()
        type("ㄱㅏㄱ")
        port.calls.clear()
        d.onFunctionDown(FunctionKey.TAB)
        assertEquals(listOf("finish", "commit(\t)"), port.calls)
    }

    @Test
    fun `ID-03 arrow left while composing 각 finishes, sends DPAD_LEFT and keeps typed`() {
        dubeolsik()
        type("ㄱㅏㄱ")
        port.calls.clear()
        modes.typed = false
        d.onFunctionDown(FunctionKey.ARROW_LEFT)
        assertEquals(listOf("finish", "key(DPAD_LEFT)"), port.calls)
        assertFalse(modes.typed)
        modes.typed = true
        d.onFunctionDown(FunctionKey.ARROW_LEFT)
        assertTrue(modes.typed)
    }

    @Test
    fun `ID-35 Esc while composing 각 finishes, then sends ESCAPE like an arrow (#198)`() {
        dubeolsik()
        type("ㄱㅏㄱ")
        port.calls.clear()
        modes.typed = false
        d.onFunctionDown(FunctionKey.ESC)
        assertEquals(listOf("finish", "key(ESCAPE)"), port.calls)
        assertFalse(modes.typed)
        port.calls.clear()  // nothing composing now: no finish
        d.onFunctionDown(FunctionKey.ESC)
        assertEquals(listOf("key(ESCAPE)"), port.calls)
    }

    @Test
    fun `ID-36 Del while composing 각 finishes, then sends FORWARD_DEL, not a backspace (#198)`() {
        dubeolsik()
        type("ㄱㅏㄱ")
        port.calls.clear()
        d.onFunctionDown(FunctionKey.DELETE)
        assertEquals(listOf("finish", "key(FORWARD_DEL)"), port.calls)
        assertFalse(port.calls.contains("del"))
        port.calls.clear()
        d.onFunctionDown(FunctionKey.DELETE)
        assertEquals(listOf("key(FORWARD_DEL)"), port.calls)
    }

    @Test
    fun `ID-04 space while composing 각 finishes, commits space and sets typed`() {
        dubeolsik()
        type("ㄱㅏㄱ")
        port.calls.clear()
        modes.typed = false
        d.onFunctionDown(FunctionKey.SPACE)
        assertEquals(listOf("finish", "commit( )"), port.calls)
        assertTrue(modes.typed)
    }

    /**
     * Issue #205 (owner decision 2026-11-02): the mode key's up stroke commits what is composing and then
     * opens the settings, also while composing.
     */
    @Test
    fun `ID-27 the mode key up stroke commits the composing syllable, then opens the settings`() {
        var opened = 0
        val atOpen = mutableListOf<String>()
        d.onOpenSettings = { opened++; atOpen += port.calls }
        composeGo()
        port.calls.clear()
        modes.typed = false
        val before = modes.current
        d.onSettingsStroke()
        assertEquals(listOf("finish"), port.calls)               // 고 committed as it is, no space
        assertEquals(listOf("finish"), atOpen)                    // committed before the settings open
        assertFalse(d.composer!!.isComposing())
        assertEquals(0, feedback.errors)
        assertEquals(1, opened)
        assertFalse(modes.typed)                                  // not input, like the mode key
        assertEquals(before, modes.current)                       // no mode change
        assertTrue(shown.isEmpty())
        d.onSettingsStroke()                                      // nothing composing: opens again, nothing committed
        assertEquals(2, opened)
        assertEquals(listOf("finish"), port.calls)
        assertTrue(FunctionKey.entries.none { it.name == "SETTINGS" })   // no settings key: the mode key's up stroke opens them
    }

    @Test
    fun `ID-07 qwerty a commits a and sets typed`() {
        modes = ModeController(InputMode.entries.toList(), InputMode.QWERTY)
        val q = newDispatcher()
        val a = key(TapLayouts.QWERTY, "a")
        q.onTapOutput(a, stroke(a))
        assertEquals(listOf("commit(a)"), port.calls)
        assertTrue(modes.typed)
    }

    @Test
    fun `ID-08 mode key finishes, switches mode and saves it`() {
        dubeolsik()
        type("ㄱㅏㄱ")
        port.calls.clear()
        d.onFunctionDown(FunctionKey.MODE)
        assertEquals(listOf("finish"), port.calls)
        assertEquals(InputMode.QWERTY, modes.current)     // typed, no previous → next in order (Dubeolsik → QWERTY, FSS#95)
        assertEquals(InputMode.DUBEOLSIK, modes.previous)
        assertFalse(modes.typed)                           // the mode key is not input
        assertEquals(listOf(InputMode.QWERTY), saved)
        assertEquals(listOf(InputMode.QWERTY), shown)
    }

    @Test
    fun `ID-11 number row 3 in a numeric-like field commits 3 and sets typed`() {
        modes.enterNumericField()
        d.field = field(FieldClass.NUMBER)
        modes.onFieldChanged()
        val three = key(TapLayouts.QWERTY, "3")
        d.onTapOutput(three, stroke(three))
        assertEquals(listOf("commit(3)"), port.calls)
        assertTrue(modes.typed)
    }

    @Test
    fun `ID-12 onStartInputView order finishes and clears typed`() {
        composeGo()
        assertTrue(modes.typed)
        port.calls.clear()
        // LLD-08 §3.1 call order.
        d.field = field()
        d.finishAll()
        d.resetParsers()
        modes.onFieldChanged()
        assertEquals(listOf("finish"), port.calls)
        assertFalse(modes.typed)
        assertFalse(d.composer!!.isComposing())
    }

    @Test
    fun `ID-14 qwerty a up and back gives A, i rubbed left gives bracket`() {
        modes = ModeController(InputMode.entries.toList(), InputMode.QWERTY)
        val q = newDispatcher()
        val a = key(TapLayouts.QWERTY, "a")
        val outA = stroke(a, 0f to -40f, 0f to 40f)
        assertEquals(TapOutput("A", null, errorVibe = false), outA)
        q.onTapOutput(a, outA)
        val i = key(TapLayouts.QWERTY, "i")
        val outI = stroke(i, -35f to 0f, 35f to 0f, -35f to 0f)
        assertEquals(TapOutput("[", null, errorVibe = false), outI)
        q.onTapOutput(i, outI)
        assertEquals(listOf("commit(A)", "commit([)"), port.calls)
        assertEquals(0, feedback.errors)
        assertTrue(modes.typed)
    }

    @Test
    fun `ID-15 qwerty b rubbed down commits b with the error vibration`() {
        modes = ModeController(InputMode.entries.toList(), InputMode.QWERTY)
        val q = newDispatcher()
        val b = key(TapLayouts.QWERTY, "b")
        val out = stroke(b, 0f to 40f, 0f to -40f, 0f to 40f)
        assertEquals(TapOutput("b", null, errorVibe = true), out)
        q.onTapOutput(b, out)
        assertEquals(listOf("commit(b)"), port.calls)
        assertEquals(1, feedback.errors)
        assertTrue(modes.typed)
    }

    @Test
    fun `ID-16 enter with action, multi-line and plain single-line fields`() {
        val cases = listOf(
            field(enterAction = 6) to "action(6)",
            field(multiLine = true) to "commit(\n)",
            field() to "key(ENTER)",
        )
        for ((f, expected) in cases) {
            dubeolsik()
            type("ㄱㅏㄱ")
            port.calls.clear()
            modes.typed = false
            d.field = f
            d.onFunctionDown(FunctionKey.ENTER)
            assertEquals(listOf("finish", expected), port.calls)
            assertTrue(modes.typed)
        }
    }


    @Test
    fun `ID-17 backspace with nothing composing deletes one character`() {
        d.onFunctionDown(FunctionKey.BACKSPACE)          // QWERTY: no composer
        dubeolsik()
        d.onFunctionDown(FunctionKey.BACKSPACE)          // composer with nothing composing
        assertEquals(listOf("del", "del"), port.calls)
        assertTrue(modes.typed)
    }

    @Test
    fun `ID-19 engine exception leaves the editor and the composer untouched and is logged once`() {
        val log = ErrorLog(tmp.newFile("err.log"))
        val guard = EngineGuard(log, d)
        composeGo()
        port.calls.clear()
        port.throwOnBegin = true   // ⌫ has already taken ㅗ off the composer when the editor write fails
        assertNull(guard.stroke("Tap.fn") { d.onFunctionDown(FunctionKey.BACKSPACE) })
        assertEquals(emptyList<String>(), port.calls)
        assertEquals("고", d.composer!!.composingText())
        assertEquals(1, log.readAll().lines().count { it.isNotEmpty() })
    }

    @Test
    fun `ID-20 engine exception in a password field writes no log line`() {
        val log = ErrorLog(tmp.newFile("err.log"))
        val guard = EngineGuard(log, d)
        d.field = field(password = true)
        log.enabled = !d.field.noRecord                       // KeyboardService.onStartInputView (LLD-08 §3.1)
        composeGo()
        port.throwOnBegin = true
        assertNull(guard.stroke("Tap.fn") { d.onFunctionDown(FunctionKey.BACKSPACE) })
        assertEquals("", log.readAll())
    }

    @Test
    fun `ID-23 mode key in a numeric-like field switches once and does not save`() {
        modes.enterNumericField()
        assertEquals(InputMode.QWERTY, modes.current)
        d.onFunctionDown(FunctionKey.MODE)
        assertEquals(InputMode.GRAFFITI, modes.current)    // one onModeKey: QWERTY → next in order (graffiti, FSS#95)
        assertEquals(InputMode.DUBEOLSIK, modes.returnMode)
        assertEquals(emptyList<InputMode>(), saved)
        assertEquals(listOf(InputMode.GRAFFITI), shown)
    }

    @Test
    fun `ID-24 function key up writes nothing and keeps typed`() {
        dubeolsik()
        type("ㄱ")
        port.calls.clear()
        modes.typed = false
        for (k in FunctionKey.entries) d.onFunctionUp(k)
        assertEquals(emptyList<String>(), port.calls)
        assertFalse(modes.typed)
        assertEquals("ㄱ", cc.composingShown)
    }

    // ---- EG ----

    @Test
    fun `EG-05 exception during finish while composing 고 keeps 고`() {
        val log = ErrorLog(tmp.newFile("err.log"))
        val guard = EngineGuard(log, d)
        composeGo()
        port.throwOnFinish = true
        assertNull(guard.stroke("Tap.fn") { d.onFunctionDown(FunctionKey.SPACE) })
        assertEquals("고", d.composer!!.composingText())
        assertEquals("고", cc.composingShown)
        assertEquals(1, log.readAll().lines().count { it.isNotEmpty() })
    }

    @Test
    fun `EG-05 restore also undoes a composer finish done before the failure`() {
        composeGo()
        val before = d.snapshot()
        d.composer!!.finish()
        d.restore(before)
        assertEquals("고", d.composer!!.composingText())
    }

    // ---- cursor moves (LLD-08 §6.1, §4.1; G13) ----

    /** CC-16 numbers: "가" + temporary glyph "ㆍ" at 5..7; the glyph path tells finishAfterUserMove from finishComposing. */
    private fun composingWithGlyph() {
        d.composer = HangulComposer(ComposePolicy.GRAFFITI)
        cc.onStart(5, 5)
        d.composer!!.apply(JamoEvent.Consonant(jamo('ㄱ')))
        d.composer!!.apply(JamoEvent.Vowel(jamo('ㅏ')))
        cc.show(ComposeResult("", "가"), "ㆍ")
        port.calls.clear()
    }

    @Test
    fun `onCursorMoved right after USER_MOVED drops the glyph, finishes and keeps the user position`() {
        composingWithGlyph()
        assertEquals(SelectionVerdict.USER_MOVED, cc.onUpdateSelection(9, 9, 5, 7))
        d.onCursorMoved(9, 9, 5, 7)
        assertEquals(listOf("begin", "compose(가)", "finish", "sel(8,8)", "end"), port.calls)
        assertFalse(d.composer!!.isComposing())
    }

    @Test
    fun `onCursorMoved with no reported span uses the known span end (G13)`() {
        composingWithGlyph()
        assertEquals(SelectionVerdict.USER_MOVED, cc.onUpdateSelection(9, 9, -1, -1))
        d.onCursorMoved(9, 9, -1, -1)
        assertEquals(listOf("begin", "compose(가)", "finish", "sel(8,8)", "end"), port.calls)
    }

    @Test
    fun `onCursorMoved is not input and onCursorMovedNoComposing writes nothing`() {
        composingWithGlyph()
        modes.typed = false
        cc.onUpdateSelection(2, 2, 5, 7)
        d.onCursorMoved(2, 2, 5, 7)
        assertFalse(modes.typed)
        port.calls.clear()
        d.onCursorMovedNoComposing()
        assertEquals(emptyList<String>(), port.calls)
        assertFalse(modes.typed)
    }

    @Test
    fun `InputSink hidesDisplay and error follow the field and the feedback port - FR-CMN-08 split`() {
        assertFalse(d.hidesDisplay)
        d.field = field(password = true)
        assertTrue(d.hidesDisplay)
        d.field = FieldInfo(FieldClass.TEXT, isPassword = false, noLearning = true, multiLine = false, enterAction = null)
        assertFalse(d.hidesDisplay)   // ② a no-learning field shows the glyph flash (owner 2026-11-01)
        d.error()
        assertEquals(1, feedback.errors)
    }

    @Test
    fun `ID-43 a compound vowel in one stroke composes as its keys typed and backspace takes one stroke step (FSS 110)`() {
        // SRS FR-TAP-02g table and FR-HGL-04f: the visible text is the keys typed one after the other.
        val same = listOf(
            "ㄱㅗ→" to "과", "ㄱㅗ↓" to "괴", "ㄱㅗ↘" to "괘", "ㄱㅜ←" to "궈", "ㄱㅜ↑" to "귀", "ㄱㅜ↙" to "궤", "ㅇㅡ↓" to "의",
            "ㄱㅗ←" to "고", "ㄱㅗ↙" to "고", "ㄱㅜ→" to "구", "ㄱㅜ↘" to "구", "ㅇㅡ↑" to "으",   // empty ways: the tap
            "ㄱㅏㄱㅗ→" to "가과", "ㄱㅗ→ㅣ" to "과ㅣ", "ㅗ→" to "ㅘ", "ㄱㅗ→⌫" to "고", "ㄱㅜ↑⌫" to "구", "ㅇㅡ↓⌫" to "으",
            // ㅙ ㅞ backspace as their keys (owner 2026-11-15 "괘는 지우면 고가 되어야해"): 괘 → 고 → ㄱ, 궤 → 구 → ㄱ.
            "ㄱㅗ↘⌫" to "고", "ㄱㅗ↘⌫⌫" to "ㄱ", "ㄱㅜ↙⌫" to "구", "ㄱㅜ↙⌫⌫" to "ㄱ",
            "ㄱㅗ↘ㄱ⌫" to "괘", "ㄱㅗ↘ㄱ⌫⌫" to "고",                                         // 괙 → 괘 → 고
            "ㄱㅏㄱㅗ↘" to "가괘", "ㄱㅏㄱㅗ↘⌫" to "가고", "ㄱㅏㄱㅜ↙⌫" to "가구",            // dokkaebibul
            "ㄱㅗ↘⌫ㅐ" to "괘", "ㅗ↘⌫" to "ㅗ",
        )
        val taps = mapOf("ㅗ→" to "ㅗㅏ", "ㅗ↓" to "ㅗㅣ", "ㅗ↘" to "ㅗㅐ", "ㅜ←" to "ㅜㅓ", "ㅜ↑" to "ㅜㅣ", "ㅜ↙" to "ㅜㅔ",
            "ㅡ↓" to "ㅡㅣ", "ㅗ←" to "ㅗ", "ㅗ↖" to "ㅗ", "ㅜ→" to "ㅜ", "ㅜ↘" to "ㅜ", "ㅡ↑" to "ㅡ")
        for ((keys, expected) in same) {
            assertEquals(keys, expected, shownAfter(keys))
            val tapped = taps.entries.fold(keys) { s, (stroke, jamo) -> s.replace(stroke, jamo) }
            assertEquals("$keys = $tapped", shownAfter(tapped), shownAfter(keys))
        }
        // ⌫ one step at a time (owner "한 단계씩").
        val steps = listOf(
            "ㄱㅏㄱㅗ→⌫" to "가고", "ㅗ→⌫" to "ㅗ", "ㄱㅗ↘⌫ㅣ" to "괴", "ㄱㅗ→⌫ㅏ" to "과", "ㄱㅗㅐ⌫" to "고",
        )
        for ((keys, expected) in steps) assertEquals(keys, expected, shownAfter(keys))
    }
}
