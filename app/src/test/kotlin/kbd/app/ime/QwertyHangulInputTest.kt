package kbd.app.ime

import kbd.app.feedback.FeedbackPort
import kbd.hangul.compose.ComposePolicy
import kbd.stroke.geom.Diag
import kbd.stroke.geom.Dir
import kbd.stroke.layout.FunctionKey
import kbd.stroke.layout.TapKeyDef
import kbd.stroke.layout.TapLayouts
import kbd.stroke.tap.ChordKey
import kbd.stroke.tap.ChordModifier
import kbd.stroke.tap.TapGesture
import kbd.stroke.tap.TapKeyResolver
import kbd.suggest.Candidate
import kbd.suggest.EditPlan
import kbd.suggest.KeyAnswer
import kbd.suggest.ResetReason
import kbd.suggest.SuggestKey
import kbd.suggest.SuggestionSource
import kbd.suggest.TextPeek
import kbd.suggest.en.EnglishWordSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LLD-11 §7.13 QI-01..QI-13: the Hangul QWERTY in the input path (FSS#157, SRS FR-TAP-01c ③④⑥⑨, LLD-08 §3.3, LLD-12
 * §13), and the password fields' QWERTY with the Hangul drawn only (QI-13, FSS#165) — one decision for the layout and the composer, composing with the Dubeolsik policy, what finishes it, ⌫ by
 * jamo, the chord keys and the word suggestions. Android-free: a real dispatcher, composing controller and suggestion
 * controller over an editor that keeps committed and composing text like `InputConnection`.
 */
class QwertyHangulInputTest {

    /** Committed text, then the composing text, cursor at the end. Reads see both (as an editor does). */
    private class ComposeEditor : EditorPort {
        val committed = StringBuilder()
        var composing = ""
        val calls = mutableListOf<String>()
        val text: String get() = committed.toString() + composing
        override val canReadText: Boolean get() = true
        override fun textBeforeCursor(n: Int): String? { calls += "before($n)"; return text.takeLast(n) }
        override fun textAfterCursor(n: Int): String? { calls += "after($n)"; return "" }
        override fun hasSelection(): Boolean? { calls += "selection"; return false }
        override fun commitText(text: String) { calls += "commit($text)"; composing = ""; committed.append(text) }
        override fun setComposingText(text: String) { calls += "compose($text)"; composing = text }
        override fun finishComposingText() { calls += "finish"; committed.append(composing); composing = "" }
        override fun deleteBefore() { calls += "del"; if (committed.isNotEmpty()) committed.setLength(committed.length - 1) }
        override fun deleteBeforeCursor(n: Int) { calls += "deleteBefore($n)"; committed.setLength(maxOf(0, committed.length - n)) }
        override fun sendKey(key: EditorKey) { calls += "key($key)" }
        override fun sendChord(key: ChordKey, mods: Set<ChordModifier>) { calls += "chord($key,${mods.sorted()})" }
        override fun performEditorAction(actionId: Int) { calls += "action($actionId)" }
        override fun setSelection(start: Int, end: Int) { calls += "sel($start,$end)" }
        override fun beginBatch() = Unit
        override fun endBatch() = Unit
    }

    private val noFeedback = object : FeedbackPort {
        override fun key() {}
        override fun error() {}
    }

    private val text = FieldInfo(FieldClass.TEXT, isPassword = false, noLearning = false, multiLine = false, enterAction = null)
    private val number = text.copy(fieldClass = FieldClass.NUMBER)
    private val password = text.copy(isPassword = true)

    private val editor = ComposeEditor()
    private val modes = ModeController(InputMode.entries.toList(), InputMode.QWERTY)
    private val cc = ComposingController(editor)
    private val d = InputDispatcher(modes, cc, noFeedback) {}.also {
        it.composer = QwertyHangul.composer(InputMode.QWERTY, text)
    }

    private val h = TapLayouts.QWERTY_HANGUL
    private fun key(id: String): TapKeyDef = h.keys.single { it.id == id }
    private fun hit(id: String, g: TapGesture = TapGesture.Tap) = key(id).let { d.onTapResult(it, TapKeyResolver.resolve(it, g), g) }
    private fun ul(id: String) = hit(id, TapGesture.Exit(Diag.UP_LEFT))
    private fun ur(id: String) = hit(id, TapGesture.Exit(Diag.UP_RIGHT))
    private fun press(f: FunctionKey) {
        d.onFunctionDown(f)
        d.onFunctionUp(f)
    }
    private fun jamo(ids: String) = ids.forEach { ul(it.toString()) }

    @Test
    fun `QI-01 one decision - QWERTY in an ordinary field has Hangul and a Dubeolsik composer, a numeric-like field neither`() {
        assertTrue(QwertyHangul.on(InputMode.QWERTY, text))
        for (f in listOf(number, password, text.copy(fieldClass = FieldClass.PHONE), text.copy(fieldClass = FieldClass.DATETIME))) {
            assertTrue("$f", f.numericLike)
            assertFalse("$f", QwertyHangul.on(InputMode.QWERTY, f))
            // 0.74 new expectation (FSS#165): a password field's QWERTY shows the Hangul without typing it (QI-13).
            val shown = if (f.isPassword) TapLayouts.QWERTY_HANGUL_HINTS else TapLayouts.QWERTY
            assertSame("$f", shown, QwertyHangul.layout(InputMode.QWERTY, f))
            assertNull("$f", QwertyHangul.composer(InputMode.QWERTY, f))
        }
        assertSame(TapLayouts.QWERTY_HANGUL, QwertyHangul.layout(InputMode.QWERTY, text))
        assertEquals(ComposePolicy.DUBEOLSIK, QwertyHangul.composer(InputMode.QWERTY, text)!!.policy)
        // Dubeolsik: English on its keys in an ordinary field, none in a numeric-like one — the same field decision
        // (FSS#160, SRS FR-TAP-02h ③). Its composer is the same either way.
        assertSame(TapLayouts.DUBEOLSIK_LATIN, QwertyHangul.layout(InputMode.DUBEOLSIK, text))
        for (f in listOf(number, password, text.copy(fieldClass = FieldClass.PHONE), text.copy(fieldClass = FieldClass.DATETIME))) {
            assertSame("$f", TapLayouts.DUBEOLSIK, QwertyHangul.layout(InputMode.DUBEOLSIK, f))
        }
        for (f in listOf(text, number, password)) {
            assertEquals("$f", QwertyHangul.otherScript(f), QwertyHangul.layout(InputMode.QWERTY, f) === TapLayouts.QWERTY_HANGUL)
            assertEquals("$f", QwertyHangul.otherScript(f), QwertyHangul.layout(InputMode.DUBEOLSIK, f) === TapLayouts.DUBEOLSIK_LATIN)
        }
        // The other modes as before, numeric-like or not.
        for (f in listOf(text, number)) {
            assertFalse(QwertyHangul.on(InputMode.DUBEOLSIK, f))
            assertEquals(ComposePolicy.DUBEOLSIK, QwertyHangul.composer(InputMode.DUBEOLSIK, f)!!.policy)
            assertNull(QwertyHangul.layout(InputMode.GRAFFITI, f))
            assertEquals(ComposePolicy.GRAFFITI, QwertyHangul.composer(InputMode.GRAFFITI, f)!!.policy)
        }
        // Layout and composer always together (HLD 5A "조합기 수명").
        for (m in InputMode.entries) for (f in listOf(text, number, password)) {
            val hangul = QwertyHangul.layout(m, f) === TapLayouts.QWERTY_HANGUL
            val qwertyComposer = m == InputMode.QWERTY && QwertyHangul.composer(m, f) != null
            assertEquals("$m $f", hangul, qwertyComposer)
        }
    }

    @Test
    fun `QI-02 up-left jamo compose as on Dubeolsik - 간, 갉 in two strokes, 과, 까, final ㄲ`() {
        jamo("rks")
        assertEquals("간", editor.composing)
        press(FunctionKey.SPACE)
        jamo("rkfr")   // ㄱ ㅏ ㄹ ㄱ: 갉, the second consonant a stroke of its own
        assertEquals("갉", editor.composing)
        press(FunctionKey.SPACE)
        jamo("hk")   // ㅗ ㅏ = ㅘ
        assertEquals("ㅘ", editor.composing)
        press(FunctionKey.SPACE)
        jamo("rhk")
        assertEquals("과", editor.composing)
        press(FunctionKey.SPACE)
        ur("r")
        ul("k")
        assertEquals("까", editor.composing)
        ur("r")   // ㄲ as a final
        assertEquals("깎", editor.composing)
        ur("t")   // ㅆ: 깎 is closed, ㅆ starts the next
        assertEquals("간 갉 ㅘ 과 깎", editor.committed.toString())
        assertEquals("ㅆ", editor.composing)
    }

    @Test
    fun `QI-03 backspace takes back one stroke, one jamo, at a time`() {
        jamo("rks")
        val seen = mutableListOf(editor.text)
        repeat(4) {
            press(FunctionKey.BACKSPACE)
            seen += editor.text
        }
        assertEquals(listOf("간", "가", "ㄱ", "", ""), seen)
        jamo("rkfr")   // 갉 ⌫ = 갈 (two strokes, SRS FR-CMN-07 case)
        press(FunctionKey.BACKSPACE)
        assertEquals("갈", editor.composing)
        assertEquals("", editor.committed.toString())
    }

    private fun finishes(name: String, act: () -> Unit, after: String) {
        val e = ComposeEditor()
        val m = ModeController(InputMode.entries.toList(), InputMode.QWERTY)
        val dd = InputDispatcher(m, ComposingController(e), noFeedback) {}.also { it.composer = QwertyHangul.composer(InputMode.QWERTY, text) }
        fun k(id: String, g: TapGesture) = key(id).let { dd.onTapResult(it, TapKeyResolver.resolve(it, g), g) }
        k("r", TapGesture.Exit(Diag.UP_LEFT))
        k("k", TapGesture.Exit(Diag.UP_LEFT))
        assertEquals("가", e.composing)
        current = dd
        currentKey = ::k
        act()
        assertEquals(name, "", e.composing)
        assertTrue(name, e.committed.startsWith("가"))
        assertEquals(name, after, e.committed.toString())
    }

    private lateinit var current: InputDispatcher
    private lateinit var currentKey: (String, TapGesture) -> Unit
    private fun f(fk: FunctionKey) {
        current.onFunctionDown(fk)
        current.onFunctionUp(fk)
    }

    @Test
    fun `QI-04 what finishes the syllable - English letters and symbols, digits, space, enter, tab, arrows, Esc, Del, the mode key`() {
        finishes("tap a", { currentKey("a", TapGesture.Tap) }, "가a")
        finishes("up A", { currentKey("a", TapGesture.Exit(Dir.UP)) }, "가A")
        finishes("i left [", { currentKey("i", TapGesture.Exit(Dir.LEFT)) }, "가[")
        finishes("up rub superscript", { currentKey("a", TapGesture.Rub(Dir.UP)) }, "가ᵃ")
        finishes("empty diagonal = tap", { currentKey("r", TapGesture.Exit(Diag.DOWN_RIGHT)) }, "가r")
        finishes("y up-right = tap", { currentKey("y", TapGesture.Exit(Diag.UP_RIGHT)) }, "가y")
        finishes("digit", { currentKey("1", TapGesture.Tap) }, "가1")
        finishes("symbol key", { currentKey("slash", TapGesture.Tap) }, "가/")
        finishes("space", { f(FunctionKey.SPACE) }, "가 ")
        finishes("enter", { f(FunctionKey.ENTER) }, "가")
        finishes("tab", { f(FunctionKey.TAB) }, "가\t")
        for (k in listOf(FunctionKey.ARROW_LEFT, FunctionKey.ARROW_UP, FunctionKey.ARROW_DOWN, FunctionKey.ARROW_RIGHT, FunctionKey.ESC, FunctionKey.DELETE)) {
            finishes("$k", { f(k) }, "가")
        }
        finishes("mode key", { current.onModeKey() }, "가")
        finishes("mode key up stroke", { current.onSettingsStroke() }, "가")
        finishes("Ctrl + c", {
            f(FunctionKey.CTRL)
            currentKey("c", TapGesture.Tap)
        }, "가")
    }

    @Test
    fun `QI-05 Ctrl or Alt on and off alone keeps the syllable, a jamo is input`() {
        jamo("rk")
        press(FunctionKey.CTRL)
        press(FunctionKey.CTRL)
        press(FunctionKey.ALT)
        press(FunctionKey.ALT)
        assertEquals("가", editor.composing)
        assertEquals("", editor.committed.toString())
        val m = ModeController(InputMode.entries.toList(), InputMode.QWERTY)
        val dd = InputDispatcher(m, ComposingController(ComposeEditor()), noFeedback) {}.also { it.composer = QwertyHangul.composer(InputMode.QWERTY, text) }
        assertFalse(m.typed)
        key("r").let { dd.onTapResult(it, TapKeyResolver.resolve(it, TapGesture.Exit(Diag.UP_LEFT)), TapGesture.Exit(Diag.UP_LEFT)) }
        assertTrue(m.typed)
    }

    @Test
    fun `QI-06 Ctrl or Alt with a Hangul diagonal sends the tap's key - c up-left = Ctrl C, r up-right = Alt R - after finishing`() {
        jamo("rk")
        press(FunctionKey.CTRL)
        ul("c")
        press(FunctionKey.ALT)
        ur("r")
        press(FunctionKey.CTRL)
        press(FunctionKey.ALT)
        hit("q", TapGesture.Rub(Diag.UP_LEFT))
        assertEquals(
            listOf("finish", "chord(C,[CTRL])", "chord(R,[ALT])", "chord(Q,[CTRL, ALT])"),
            editor.calls.filter { it == "finish" || it.startsWith("chord") },
        )
        assertEquals("가", editor.committed.toString())
        assertEquals(emptySet<ChordModifier>(), d.chord)
        // Every diagonal gesture of every letter key, Ctrl on: no exception, the tap's key.
        for (k in h.keys.filter { it.dirJamo.isNotEmpty() }) for (w in Diag.entries) {
            press(FunctionKey.CTRL)
            d.onTapResult(k, TapKeyResolver.resolve(k, TapGesture.Exit(w)), TapGesture.Exit(w))
        }
        assertEquals(h.keys.filter { it.dirJamo.isNotEmpty() }.flatMap { k -> List(4) { "chord(${k.id.uppercase()},[CTRL])" } },
            editor.calls.filter { it.startsWith("chord") }.drop(3))
    }

    @Test
    fun `QI-07 the QWERTY without Hangul has no composer - a jamo cannot come, letters commit at once as in 0_97`() {
        val e = ComposeEditor()
        val dd = InputDispatcher(ModeController(InputMode.entries.toList(), InputMode.QWERTY), ComposingController(e), noFeedback) {}
        dd.composer = QwertyHangul.composer(InputMode.QWERTY, number)
        assertNull(dd.composer)
        for (k in TapLayouts.QWERTY.keys.filter { it.kind == kbd.stroke.layout.TapKeyKind.QWERTY_LETTER }) for (w in Diag.entries) {
            assertEquals(k.id, k.label, TapKeyResolver.resolve(k, TapGesture.Exit(w)).text)
        }
        val r = TapLayouts.QWERTY.keys.single { it.id == "r" }
        dd.onTapResult(r, TapKeyResolver.resolve(r, TapGesture.Exit(Diag.UP_LEFT)), TapGesture.Exit(Diag.UP_LEFT))
        assertEquals(listOf("commit(r)"), e.calls)
    }

    @Test
    fun `QI-13 password fields - the Hangul drawn only, no composer, up-left the small letter, up-right the capital - other fields as before`() {
        // The four password variations, from the editor's input type (FieldInfo.from, class and variation together).
        val passwords = listOf(0x01 or 0x80, 0x01 or 0x90, 0x01 or 0xE0, 0x02 or 0x10).map { FieldInfo.from(it, 0) }
        for (f in passwords) {
            assertTrue("$f", f.isPassword)
            assertTrue("$f", QwertyHangul.hintsOnly(InputMode.QWERTY, f))
            assertFalse("$f", QwertyHangul.on(InputMode.QWERTY, f))
            assertSame("$f", TapLayouts.QWERTY_HANGUL_HINTS, QwertyHangul.layout(InputMode.QWERTY, f))
            assertNull("$f", QwertyHangul.composer(InputMode.QWERTY, f))
            assertFalse("$f", f.autocompleteAllowed)   // FSS#161: still no word suggestions in a password field
            // Dubeolsik and graffiti as before.
            assertFalse("$f", QwertyHangul.hintsOnly(InputMode.DUBEOLSIK, f))
            assertSame("$f", TapLayouts.DUBEOLSIK, QwertyHangul.layout(InputMode.DUBEOLSIK, f))
            assertFalse("$f", QwertyHangul.hintsOnly(InputMode.GRAFFITI, f))
        }
        // Number, phone and date fields: no Hangul shown; an ordinary field: Hangul to type.
        for (f in listOf(0x02, 0x03, 0x04).map { FieldInfo.from(it, 0) }) {
            assertFalse("$f", QwertyHangul.hintsOnly(InputMode.QWERTY, f))
            assertSame("$f", TapLayouts.QWERTY, QwertyHangul.layout(InputMode.QWERTY, f))
        }
        assertFalse(QwertyHangul.hintsOnly(InputMode.QWERTY, text))
        assertSame(TapLayouts.QWERTY_HANGUL, QwertyHangul.layout(InputMode.QWERTY, text))
        // Typing in a password field (owner FSS#165): ↖ = the small letter, ↗ with a shift jamo = the capital, at once,
        // no composing; an ↗ without one is the tap; ↑ is still the capital.
        val e = ComposeEditor()
        val dd = InputDispatcher(ModeController(InputMode.entries.toList(), InputMode.QWERTY), ComposingController(e), noFeedback) {}
        dd.composer = QwertyHangul.composer(InputMode.QWERTY, password)
        val hl = TapLayouts.QWERTY_HANGUL_HINTS
        fun go(id: String, g: TapGesture) = hl.keys.single { it.id == id }.let { dd.onTapResult(it, TapKeyResolver.resolve(it, g), g) }
        go("r", TapGesture.Exit(Diag.UP_LEFT))
        go("r", TapGesture.Exit(Diag.UP_RIGHT))
        go("k", TapGesture.ExitReturn(Diag.UP_LEFT))
        go("c", TapGesture.Rub(Diag.UP_LEFT))
        go("a", TapGesture.Exit(Dir.UP))
        go("y", TapGesture.Exit(Diag.UP_RIGHT))
        go("p", TapGesture.ExitReturn(Diag.UP_RIGHT))
        assertEquals(listOf("commit(r)", "commit(R)", "commit(k)", "commit(c)", "commit(A)", "commit(y)", "commit(P)"), e.calls)
        assertEquals("", e.composing)
    }

    // QI-08..QI-12: word suggestions (SRS FR-SUG-04 ①②⑥, FR-TAP-01c ⑨, LLD-12 §13).

    /** Answers Pass; records the keys in order with the editor's calls. */
    private class Recording(val log: MutableList<String>) : SuggestionSource {
        override val candidates: List<Candidate> get() = emptyList()
        override fun onKey(key: SuggestKey, peek: TextPeek): KeyAnswer {
            log += "onKey($key)"
            return KeyAnswer.Pass
        }
        override fun afterKey(key: SuggestKey) { log += "afterKey" }
        override fun pick(index: Int): EditPlan? = null
        override fun onWriteFailed() {}
        override fun reset(reason: ResetReason) { log += "reset($reason)" }
    }

    /** The bar's cells as last published. */
    private var cells: List<String> = emptyList()

    private fun suggesting(source: SuggestionSource): SuggestionController =
        SuggestionController(cc) { _, e -> throw AssertionError(e) }.also {
            it.onCandidates = { c, _ -> cells = c.map { x -> x.text } }
            it.enabled = true
            it.fieldAllowed = true
            it.mode = InputMode.QWERTY
            it.attach(source)
            d.suggest = it
        }

    @Test
    fun `QI-08 a jamo goes to the provider as a word-end Text before the composer takes it`() {
        val log = mutableListOf<String>()
        val logged = object : EditorPort by editor {
            override fun setComposingText(text: String) { log += "compose($text)"; editor.setComposingText(text) }
        }
        val c2 = ComposingController(logged)
        val dd = InputDispatcher(ModeController(InputMode.entries.toList(), InputMode.QWERTY), c2, noFeedback) {}
        dd.composer = QwertyHangul.composer(InputMode.QWERTY, text)
        dd.suggest = SuggestionController(c2) { _, e -> throw AssertionError(e) }.also {
            it.enabled = true
            it.fieldAllowed = true
            it.attach(Recording(log))
        }
        key("r").let { dd.onTapResult(it, TapKeyResolver.resolve(it, TapGesture.Exit(Diag.UP_LEFT)), TapGesture.Exit(Diag.UP_LEFT)) }
        assertEquals(listOf("onKey(${SuggestKey.Text("ㄱ")})", "compose(ㄱ)", "afterKey"), log.filter { !it.startsWith("reset") })
    }

    @Test
    fun `QI-09 the word ends at a jamo and stays, no candidates while composing, an English letter after it starts a word unread`() {
        val s = suggesting(EnglishWordSource(MiniWords.load()))
        press(FunctionKey.SPACE)
        for (c in "the") hit(c.toString())
        assertTrue(s.active)
        assertEquals(listOf("they", "there", "then"), s.cellsNow())
        jamo("gks")   // 한
        assertEquals(" the한", editor.text)
        assertEquals(emptyList<String>(), s.cellsNow())
        jamo("rmf")   // 글
        assertEquals(emptyList<String>(), s.cellsNow())
        editor.calls.clear()
        for (c in "the") hit(c.toString())
        assertEquals(" the한글the", editor.text)
        assertEquals(listOf("they", "there", "then"), s.cellsNow())
        assertFalse(editor.calls.any { it.startsWith("before") || it.startsWith("after") || it == "selection" })
    }

    @Test
    fun `QI-10 backspace while composing - no word, and once the syllable is gone the letter before is read`() {
        val s = suggesting(EnglishWordSource(MiniWords.load()))
        press(FunctionKey.SPACE)
        jamo("rk")
        press(FunctionKey.BACKSPACE)
        press(FunctionKey.BACKSPACE)
        assertEquals(" ", editor.text)
        assertEquals(emptyList<String>(), s.cellsNow())
        editor.calls.clear()
        for (c in "the") hit(c.toString())
        assertTrue(editor.calls.contains("before(1)"))   // unknown before: read once (FR-SUG-04 ③)
        assertEquals(listOf("they", "there", "then"), s.cellsNow())
    }

    @Test
    fun `QI-11 a jamo right after a pick ends that state and leaves the automatic space`() {
        val s = suggesting(EnglishWordSource(MiniWords.load()))
        press(FunctionKey.SPACE)
        for (c in "the") hit(c.toString())
        s.pick(0, s.revision)
        assertEquals(" they ", editor.text)
        ul("r")
        assertEquals(" they ㄱ", editor.text)
        press(FunctionKey.BACKSPACE)   // the jamo goes, not the pick's undo
        assertEquals(" they ", editor.text)
    }

    @Test
    fun `QI-12 the cursor notices of composing and of its finish are the keyboard's own writes`() {
        cc.onStart(0, 0)
        jamo("rks")   // compose ㄱ, 가, 간: cursor 1 each time
        assertTrue(cc.isOwnCursorChange(1, 1))
        hit("a")      // finish (cursor 1), commit a (cursor 2), before the notices come
        for (c in listOf(1, 1, 1, 2)) assertTrue("$c", cc.isOwnCursorChange(c, c))
        // All notices folded into one: the last cursor.
        jamo("rk")
        hit("b")
        assertTrue(cc.isOwnCursorChange(4, 4))
        // A syllable pushed out by the composer (간 + ㅏ = 가 나): committed and composing in one write.
        jamo("rks")
        ul("k")
        assertEquals("가", editor.committed.takeLast(1).toString())
        assertEquals("나", editor.composing)
        for (c in listOf(5, 5, 5, 6, 6)) assertTrue("$c", cc.isOwnCursorChange(c, c))
        // Somewhere else is not.
        assertFalse(cc.isOwnCursorChange(2, 2))
    }

    @Suppress("UnusedReceiverParameter")
    private fun SuggestionController.cellsNow(): List<String> = cells
}
