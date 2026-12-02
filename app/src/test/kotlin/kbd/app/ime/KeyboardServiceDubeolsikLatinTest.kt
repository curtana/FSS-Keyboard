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
 * LLD-11 §7.14 DS-01..DS-03: `KeyboardService` with the English letters on the Dubeolsik keys (FSS#160, SRS FR-TAP-02h,
 * LLD-08 §3.3) — the Dubeolsik layout chosen per field by the same decision as the QWERTY one, a letter committing the
 * syllable, and no word suggestions in Dubeolsik. The connection keeps committed and composing text like an editor.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [ViewTestSdk.SDK])
class KeyboardServiceDubeolsikLatinTest {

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
        while (service.modes.current != InputMode.DUBEOLSIK) service.dispatcher.onModeKey()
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
        val k = service.tapView!!.tapLayout!!.keys.single { it.id == id }
        service.dispatcher.onTapResult(k, TapKeyResolver.resolve(k, g), g)
        notifyCursor()
    }

    /** Taps on the Dubeolsik keys of these ids (r = ㄱ, k = ㅏ …). */
    private fun type(ids: String) = ids.forEach { hit(it.toString()) }

    private fun press(f: FunctionKey) {
        service.dispatcher.onFunctionDown(f)
        service.dispatcher.onFunctionUp(f)
        notifyCursor()
    }

    private fun cells(): List<String> = service.root.suggestionBar?.let { b -> (0 until b.filledCount).map { b.cellText(it)!!.text } } ?: emptyList()

    @Test
    fun `DS-01 ordinary field - Dubeolsik with English, numeric-like field - without, switched with the field`() {
        start(wordSuggest = false)
        show()
        assertSame(TapLayouts.DUBEOLSIK_LATIN, service.tapView!!.tapLayout)
        assertEquals(ComposePolicy.DUBEOLSIK, service.dispatcher.composer!!.policy)
        // A number, phone, date or password field starts in QWERTY (FR-CMN-04); the mode key to Dubeolsik: no English.
        for (t in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)) {
            service.onStartInputView(field(t), false)
            assertEquals(InputMode.QWERTY, service.modes.current)
            while (service.modes.current != InputMode.DUBEOLSIK) service.dispatcher.onModeKey()
            assertSame("$t", TapLayouts.DUBEOLSIK, service.tapView!!.tapLayout)
            assertEquals(ComposePolicy.DUBEOLSIK, service.dispatcher.composer!!.policy)
        }
        // Back to an ordinary field: English again.
        show()
        assertSame(TapLayouts.DUBEOLSIK_LATIN, service.tapView!!.tapLayout)
    }

    @Test
    fun `DS-02 a letter commits the syllable first, backspace takes the letter only, then a new syllable`() {
        start(wordSuggest = false)
        show()
        type("rk")
        assertEquals("가", composing)
        hit("q", TapGesture.Exit(Diag.UP_LEFT))
        assertEquals("가q", text)
        assertEquals("", composing)
        assertEquals(listOf("finishComposingText()", "commitText(q,1)"),
            calls.filter { it.startsWith("finishComposingText") || it.startsWith("commitText") }.takeLast(2))
        hit("f", TapGesture.Exit(Diag.UP_RIGHT))
        assertEquals("가qF", text)
        type("sk")
        assertEquals("가qF나", text)
        assertEquals("나", composing)
    }

    @Test
    fun `DS-03 no word suggestions in Dubeolsik, English letters included, with the setting on`() {
        start(wordSuggest = true)
        show()
        press(FunctionKey.SPACE)
        for (id in "the") hit(id.toString(), TapGesture.Exit(Diag.UP_LEFT))
        assertEquals(" the", text)
        assertEquals(emptyList<String>(), cells())
    }
}
