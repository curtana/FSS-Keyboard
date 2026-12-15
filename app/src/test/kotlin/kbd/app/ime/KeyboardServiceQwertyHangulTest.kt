package kbd.app.ime

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Looper
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.test.core.app.ApplicationProvider
import java.lang.reflect.Proxy
import kbd.app.store.Settings
import kbd.app.store.SettingsStore
import kbd.app.view.ViewTestSdk
import kbd.hangul.compose.ComposePolicy
import kbd.stroke.geom.Diag
import kbd.stroke.layout.FunctionKey
import kbd.stroke.layout.TapLayouts
import kbd.stroke.tap.TapGesture
import kbd.stroke.tap.TapKeyResolver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * LLD-11 §7.13 QS-01..QS-04: `KeyboardService` with the Hangul QWERTY (FSS#157, LLD-08 §3.3, LLD-12 §13-14) — the
 * layout and the composer chosen together per field (QS-04: the password fields' Hangul drawn only, FSS#165), and the word suggestions over composing with the editor's real
 * cursor notices (composing span included). The connection keeps committed and composing text like an editor.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [ViewTestSdk.SDK])
class KeyboardServiceQwertyHangulTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val calls = ArrayList<String>()
    private val committed = StringBuilder()
    private var composing = ""
    private val text: String get() = committed.toString() + composing

    private val connection = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(InputConnection::class.java)) { _, method, args ->
        val a = args.orEmpty()
        calls += "${method.name}(${a.joinToString(",")})"
        when (method.name) {
            "commitText" -> {
                composing = ""
                committed.append(a[0] as CharSequence)
            }
            "setComposingText" -> composing = (a[0] as CharSequence).toString()
            "finishComposingText" -> {
                committed.append(composing)
                composing = ""
            }
        }
        when {
            method.name == "getTextBeforeCursor" -> text.takeLast(a[0] as Int)
            method.name == "getTextAfterCursor" -> ""
            method.name == "getSelectedText" -> null
            method.returnType == Boolean::class.javaPrimitiveType -> true
            method.returnType == Int::class.javaPrimitiveType -> 0
            else -> null
        }
    } as InputConnection

    private lateinit var service: KeyboardService
    private var ctl: org.robolectric.android.controller.ServiceController<KeyboardService>? = null

    @After
    fun tearDown() {
        ctl?.destroy()
        store { Settings.DEFAULT }
    }

    private fun store(f: (Settings) -> Settings) = runBlocking { SettingsStore(context.settingsDataStore).update(f) }

    private fun start(wordSuggest: Boolean) {
        store { Settings.DEFAULT.copy(wordSuggest = wordSuggest) }
        val c = Robolectric.buildService(KeyboardService::class.java)
        ctl = c
        c.get().dictionaryLoader = { MiniWords.load() }
        service = c.create().get()
        val f = InputMethodService::class.java.getDeclaredField("mStartedInputConnection")
        f.isAccessible = true
        f.set(service, connection)
        service.onCreateInputView()
    }

    private fun field(type: Int = InputType.TYPE_CLASS_TEXT) = EditorInfo().apply {
        inputType = type
        initialSelStart = text.length
        initialSelEnd = text.length
    }

    private fun show(type: Int = InputType.TYPE_CLASS_TEXT) {
        service.onStartInputView(field(type), false)
        while (service.modes.current != InputMode.QWERTY) service.dispatcher.onModeKey()
        cursor = text.length
    }

    private fun waitFor(done: () -> Boolean) {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        val end = System.currentTimeMillis() + 5000
        while (true) {
            looper.idle()
            if (done()) return
            check(System.currentTimeMillis() < end) { "timed out" }
            Thread.sleep(5)
        }
    }

    private var cursor = 0

    /** The editor's notice after a write: where the cursor is, and the composing span while there is one. */
    private fun notifyCursor() {
        val old = cursor
        cursor = text.length
        val (cs, ce) = if (composing.isEmpty()) -1 to -1 else committed.length to text.length
        service.onUpdateSelection(old, old, cursor, cursor, cs, ce)
    }

    private fun hit(id: String, g: TapGesture = TapGesture.Tap) {
        val k = TapLayouts.QWERTY_HANGUL.keys.single { it.id == id }
        service.dispatcher.onTapResult(k, TapKeyResolver.resolve(k, g), g)
        notifyCursor()
    }

    private fun jamo(ids: String) = ids.forEach { hit(it.toString(), TapGesture.Exit(Diag.UP_LEFT)) }
    private fun type(s: String) = s.forEach { hit(it.toString()) }

    private fun press(f: FunctionKey) {
        service.dispatcher.onFunctionDown(f)
        service.dispatcher.onFunctionUp(f)
        notifyCursor()
    }

    private fun cells(): List<String> = service.root.suggestionBar?.let { b -> (0 until b.filledCount).map { b.cellText(it)!!.text } } ?: emptyList()

    @Test
    fun `QS-01 ordinary field - Hangul QWERTY and a Dubeolsik composer, numeric-like field - neither, switched together`() {
        start(wordSuggest = false)
        show()
        assertSame(TapLayouts.QWERTY_HANGUL, service.tapView!!.tapLayout)
        assertEquals(ComposePolicy.DUBEOLSIK, service.dispatcher.composer!!.policy)
        jamo("rk")
        assertEquals("가", composing)
        // To a number field: the syllable is committed first, then QWERTY without Hangul and no composer.
        service.onStartInputView(field(InputType.TYPE_CLASS_NUMBER), false)
        assertEquals("가", committed.toString())
        assertEquals("", composing)
        assertEquals(InputMode.QWERTY, service.modes.current)
        assertSame(TapLayouts.QWERTY, service.tapView!!.tapLayout)
        assertNull(service.dispatcher.composer)
        // The mode key to Dubeolsik and back to QWERTY inside the numeric field: still no Hangul (FR-TAP-01c ③).
        service.dispatcher.onModeKey()
        while (service.modes.current != InputMode.QWERTY) service.dispatcher.onModeKey()
        assertSame(TapLayouts.QWERTY, service.tapView!!.tapLayout)
        assertNull(service.dispatcher.composer)
        // A password text field is numeric-like too: no composer, but the Hangul drawn only (FSS#165, 0.74 new
        // expectation — QS-04).
        service.onStartInputView(field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD), false)
        while (service.modes.current != InputMode.QWERTY) service.dispatcher.onModeKey()
        assertSame(TapLayouts.QWERTY_HANGUL_HINTS, service.tapView!!.tapLayout)
        assertNull(service.dispatcher.composer)
        // Back to an ordinary field: both come back.
        show()
        assertSame(TapLayouts.QWERTY_HANGUL, service.tapView!!.tapLayout)
        assertEquals(ComposePolicy.DUBEOLSIK, service.dispatcher.composer!!.policy)
    }

    @Test
    fun `QS-04 password fields - the four variations show the Hangul QWERTY drawn only, up-left small, up-right capital, no suggestions`() {
        start(wordSuggest = true)
        val variations = listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
        )
        val hl = TapLayouts.QWERTY_HANGUL_HINTS
        for (type in variations) {
            show(type)
            assertSame("$type", hl, service.tapView!!.tapLayout)
            assertNull("$type", service.dispatcher.composer)
            assertEquals("$type", false, service.suggestion.active)   // FSS#161 as before
            val before = committed.length
            for ((id, way) in listOf("r" to Diag.UP_LEFT, "r" to Diag.UP_RIGHT, "k" to Diag.UP_LEFT)) {
                val k = hl.keys.single { it.id == id }
                val g = TapGesture.Exit(way)
                service.dispatcher.onTapResult(k, TapKeyResolver.resolve(k, g), g)
                notifyCursor()
            }
            assertEquals("$type", "rRk", committed.substring(before))   // ↗ ㄲ = Shift + r
            assertEquals("$type", "", composing)
        }
        // Number, phone and date fields: the QWERTY without Hangul, as before.
        for (type in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME)) {
            show(type)
            assertSame("$type", TapLayouts.QWERTY, service.tapView!!.tapLayout)
        }
        // An ordinary field: the Hangul QWERTY, ↖ composes.
        show()
        assertSame(TapLayouts.QWERTY_HANGUL, service.tapView!!.tapLayout)
        jamo("r")
        assertEquals("ㄱ", composing)
    }

    @Test
    fun `QS-02 suggestions over composing - the word ends at a jamo, the composing notices keep the state, English after it starts a word`() {
        start(wordSuggest = true)
        show()
        waitFor { service.suggestion.active }
        press(FunctionKey.SPACE)
        type("the")
        assertEquals(listOf("they", "there", "then"), cells())
        jamo("gks")
        assertEquals(" the한", text)
        assertEquals(emptyList<String>(), cells())
        calls.clear()
        type("the")   // 한 committed, then "the": a new word, nothing read (the letter before is the keyboard's)
        assertEquals(" the한the", text)
        assertEquals(listOf("they", "there", "then"), cells())
        assertTrue(calls.none { it.startsWith("getTextBeforeCursor") || it.startsWith("getTextAfterCursor") })
    }

    @Test
    fun `QS-03 a touch elsewhere while composing finishes the syllable and drops the suggestion state`() {
        start(wordSuggest = true)
        show()
        waitFor { service.suggestion.active }
        press(FunctionKey.SPACE)
        jamo("rk")
        assertEquals(" 가", text)
        // The user touches the start of the field: off the span, the syllable is finished there.
        service.onUpdateSelection(cursor, cursor, 0, 0, 1, 2)
        cursor = 0
        assertEquals("", composing)
        calls.clear()
        type("the")   // the state was dropped: the first letter reads its neighbours again
        // The first letter, before it is committed (later letters may read for the fake editor's own reasons).
        val read = calls.indexOfFirst { it.startsWith("getTextBeforeCursor") }
        assertTrue(calls.toString(), read in 0 until calls.indexOfFirst { it.startsWith("commitText") })
    }
}
