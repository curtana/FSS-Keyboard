package kbd.app.practice

import android.content.ComponentName
import android.graphics.Rect
import android.media.AudioManager
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import java.io.File
import kbd.app.feedback.Feedback
import kbd.app.graffiti.GraffitiGuideLayout
import kbd.app.graffiti.GraffitiGuidePanel
import kbd.app.graffiti.GraffitiPadGeometry
import kbd.app.graffiti.GraffitiPadView
import kbd.app.store.ErrorLog
import kbd.app.store.FloatSetting
import kbd.app.store.KeyboardAlign
import kbd.app.store.PxRect
import kbd.app.store.Settings
import kbd.app.store.WidthSetting
import kbd.app.view.KeyboardRootView
import kbd.app.view.PlateView
import kbd.app.view.RectCanvas
import kbd.app.view.SuggestionBarView
import kbd.app.view.TapGeometry
import kbd.app.view.TapKeyboardView
import kbd.app.view.Touches
import kbd.app.view.ViewTestSdk
import kbd.graffiti.guide.GuideCatalog
import kbd.graffiti.guide.GuideSection
import kbd.graffiti.recognize.TemplateLoader
import kbd.graffiti.recognize.TemplateSet
import kbd.stroke.layout.FunctionKey
import kbd.stroke.layout.TapLayouts
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * LLD-11 PR-23 (FSS#54): the practice screen itself — the real topic list, explanation, item lines and tap keyboard
 * board — at the owner's tablet size (key 42 dp, right aligned, 711 dp wide). A (a key, up) is ✓: the solved item
 * stays on screen with its ✓ for [PracticeFlow.RIGHT_HOLD_MS], taking no input, then the next item's target is shown.
 * PR-28, PR-29 (FSS#72): the graffiti items on the real pad and stroke guide, written with touches.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [ViewTestSdk.SDK], qualifiers = "w711dp-h1138dp-port")
class PracticeScreenTest {

    private val tmp = TemporaryFolder()
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** The rule's host `ComponentActivity` is in no manifest of the app (as KeyboardSizeBoxesTest). */
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(tmp).around { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val app = RuntimeEnvironment.getApplication()
                Shadows.shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
                base.evaluate()
            }
        }
    }.around(compose)

    private val settings = Settings.DEFAULT.copy(rowHeightDp = 42f, portraitWidth = WidthSetting(42f, KeyboardAlign.RIGHT))

    private fun <T : View> find(v: View, c: Class<T>): T? {
        if (c.isInstance(v)) return c.cast(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), c)?.let { return it }
        return null
    }

    @Test
    fun `PR-23 a right item is shown right, then the next target (FSS#54)`() {
        val flow = PracticeFlow()
        compose.setContent {
            val fb = Feedback({ null }, compose.activity.getSystemService(AudioManager::class.java), { settings })
            val boards = BoardFactory(settings, fb, ErrorLog(File(tmp.root, "e.log")), TemplateSet(emptyMap()))
            PracticeScreen(flow, flowOf(settings), settings, boards) {}
        }
        compose.onNodeWithText(PracticeTopics.UPPER.title).performClick()
        compose.onNodeWithText("시작").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("쓸 것: A").assertExists()

        val sv = checkNotNull(find(compose.activity.window.decorView, TapKeyboardView::class.java))
        val frame = sv.parent as View
        val d = sv.resources.displayMetrics.density
        val geo = TapGeometry.build(TapLayouts.QWERTY, sv.width / d, settings.rowHeightDp, sv.sideMarginPx / d)
        val t = Touches(frame)
        fun idle() {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (!compose.mainClock.autoAdvance) compose.mainClock.advanceTimeByFrame()   // one frame: the screen redraws
            compose.waitForIdle()
        }
        fun rectOf(label: String) = geo.geoms[geo.keys.indexOfFirst { it.label == label }].rect
        fun tap(label: String) = rectOf(label).let {
            t.tap(0, sv.left + (it.left + it.right) / 2 * d, (it.top + it.bottom) / 2 * d); idle()
        }
        /** From the middle of the key straight up, 20 dp past its top edge. */
        fun up(label: String) = rectOf(label).let {
            val x = sv.left + (it.left + it.right) / 2 * d
            t.down(0, x, (it.top + it.bottom) / 2 * d); t.move(0, x, (it.top - 20f) * d, steps = 8); t.up(0); idle()
        }
        compose.mainClock.autoAdvance = false
        assertEquals(null, flow.verdict)
        up("a")
        assertEquals(Verdict.RIGHT, flow.verdict)
        compose.onNodeWithText("쓸 것: A").assertExists()         // the solved item stays, with its ✓
        compose.onNodeWithText("✓").assertExists()
        tap("b")                                                     // no input while it is shown
        assertEquals(0, flow.index)
        assertEquals("A", flow.echo)
        compose.mainClock.advanceTimeBy(PracticeFlow.RIGHT_HOLD_MS + 100)
        idle()
        assertEquals(1, flow.index)
        compose.onNodeWithText("쓸 것: Hi").assertExists()        // the next target is drawn (the bug: the solved one stayed)
        compose.onNodeWithText("✓").assertDoesNotExist()
    }

    /** FSS#105: the practice board is the real layout - ↵ two rows high, `/` in row 4 - and `?` (`/` ↑) is still right. */
    @Test
    fun `PR-37 the practice tap board has the two-row enter and the moved slash key, slash up is the question mark item`() {
        val flow = PracticeFlow()
        compose.setContent {
            val fb = Feedback({ null }, compose.activity.getSystemService(AudioManager::class.java), { settings })
            val boards = BoardFactory(settings, fb, ErrorLog(File(tmp.root, "e.log")), TemplateSet(emptyMap()))
            PracticeScreen(flow, flowOf(settings), settings, boards) {}
        }
        compose.onNodeWithText(PracticeTopics.SYMBOL.title).performClick()
        compose.onNodeWithText("시작").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("쓸 것: !").assertExists()

        val sv = checkNotNull(find(compose.activity.window.decorView, TapKeyboardView::class.java))
        val d = sv.resources.displayMetrics.density
        val geo = TapGeometry.build(TapLayouts.QWERTY, sv.width / d, settings.rowHeightDp, sv.sideMarginPx / d)
        // The board as shown: ↵ over rows 3 and 4, `/` in row 4 just left of it.
        val enter = Rect().also { sv.keyBoundsPx(TapLayouts.QWERTY.keys.indexOfFirst { k -> k.function == FunctionKey.ENTER }, it) }
        val slash = Rect().also { sv.keyBoundsPx(TapLayouts.QWERTY.keys.indexOfFirst { k -> k.id == "slash" }, it) }
        assertEquals(Math.round(3 * settings.rowHeightDp * d), enter.top)
        assertEquals(Math.round(5 * settings.rowHeightDp * d), enter.bottom)
        assertEquals(Math.round(4 * settings.rowHeightDp * d), slash.top)
        assertEquals(enter.left, slash.right)
        // FSS#157 (OD-6): the real QWERTY, its ↖ ↗ Hangul included (PR-39).
        val r = TapLayouts.QWERTY_HANGUL.keys.indexOfFirst { k -> k.id == "r" }
        assertEquals(TapLayouts.QWERTY_HANGUL.keys[r], sv.keyAt(r))
        fun idle() {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (!compose.mainClock.autoAdvance) compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        /** From the middle of the key straight up, 20 dp past its top edge, on the board shown now (each item has its own). */
        fun up(label: String) = geo.geoms[geo.keys.indexOfFirst { it.label == label }].rect.let {
            val now = checkNotNull(find(compose.activity.window.decorView, TapKeyboardView::class.java))
            val t = Touches(now.parent as View)
            val x = now.left + (it.left + it.right) / 2 * d
            t.down(0, x, (it.top + it.bottom) / 2 * d); t.move(0, x, (it.top - 20f) * d, steps = 8); t.up(0); idle()
        }
        compose.mainClock.autoAdvance = false
        up("1")
        assertEquals(Verdict.RIGHT, flow.verdict)
        compose.mainClock.advanceTimeBy(PracticeFlow.RIGHT_HOLD_MS + 100)
        idle()
        assertEquals(1, flow.index)
        compose.onNodeWithText("쓸 것: ?").assertExists()
        up("/")
        assertEquals(Verdict.RIGHT, flow.verdict)
        assertEquals("?", flow.echo)
    }

    /** FSS#84: the practice board has the keyboard's side margins; a touch that begins on one is no action. */
    @Test
    fun `PR-31 the practice board sits on the keys of the keyboard rectangle, the side margins take touches with no action`() {
        val flow = PracticeFlow()
        compose.setContent {
            val fb = Feedback({ null }, compose.activity.getSystemService(AudioManager::class.java), { settings })
            PracticeScreen(flow, flowOf(settings), settings, BoardFactory(settings, fb, ErrorLog(File(tmp.root, "e.log")), TemplateSet(emptyMap()))) {}
        }
        compose.onNodeWithText(PracticeTopics.UPPER.title).performClick()
        compose.onNodeWithText("시작").performClick()
        compose.waitForIdle()
        val sv = checkNotNull(find(compose.activity.window.decorView, TapKeyboardView::class.java))
        val frame = sv.parent as View
        val d = sv.resources.displayMetrics.density
        // 42 dp keys, right aligned: rectangle 462 dp at the right end, margins 21 dp, keys 420 dp.
        val m = Math.round(21 * d)
        assertEquals(Math.round(420 * d), sv.width)
        assertEquals(frame.width - m, sv.right)
        assertEquals(frame.width - Math.round(462 * d) + m, sv.left)
        assertEquals(m, sv.sideMarginPx)
        assertEquals(m / d, sv.geometrySideDp)
        val t = Touches(frame)
        val tries = flow.tryNo
        for (x in listOf(sv.left - 1f, sv.left - m + 0f, sv.right + 0f, frame.width - 1f)) {
            t.down(0, x, sv.height / 2f); t.move(0, sv.left + sv.width / 2f, sv.height / 2f); t.up(0)
            assertTrue(t.lastHandled)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        compose.waitForIdle()
        assertEquals("", flow.echo)
        assertEquals(null, flow.verdict)
        assertEquals(tries, flow.tryNo)
    }

    /** FSS#85: the practice frame paints the keyboard rectangle only; a touch on the rest beside it is no action. */
    @Test
    fun `PR-33 the practice frame paints the keyboard rectangle only, the rest takes touches with no action`() {
        val flow = PracticeFlow()
        compose.setContent {
            val fb = Feedback({ null }, compose.activity.getSystemService(AudioManager::class.java), { settings })
            PracticeScreen(flow, flowOf(settings), settings, BoardFactory(settings, fb, ErrorLog(File(tmp.root, "e.log")), TemplateSet(emptyMap()))) {}
        }
        compose.onNodeWithText(PracticeTopics.UPPER.title).performClick()
        compose.onNodeWithText("시작").performClick()
        compose.waitForIdle()
        val sv = checkNotNull(find(compose.activity.window.decorView, TapKeyboardView::class.java))
        val frame = sv.parent as View
        val d = sv.resources.displayMetrics.density
        // 42 dp keys, right aligned: the rectangle is the 462 dp at the right end, the rest is on its left.
        val plate = (frame as PlateView).plate
        assertEquals(PxRect(frame.width - Math.round(462 * d), 0, frame.width, frame.height), plate)
        assertTrue(plate.left > 0)
        assertEquals(null, frame.background)
        assertTrue(!frame.willNotDraw())
        val canvas = RectCanvas()
        frame.draw(canvas)
        // The first thing drawn is the frame's own: the plate (the board draws over it).
        assertEquals(listOf(plate.left.toFloat(), 0f, plate.right.toFloat(), plate.bottom.toFloat()) to KeyboardRootView.BACKGROUND_COLOR, canvas.rects.first())
        val t = Touches(frame)
        val tries = flow.tryNo
        for (x in listOf(0f, plate.left / 2f, plate.left - 1f)) {
            t.down(0, x, sv.height / 2f); t.move(0, sv.left + sv.width / 2f, sv.height / 2f); t.up(0)
            assertTrue(t.lastHandled)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        compose.waitForIdle()
        assertEquals("", flow.echo)
        assertEquals(null, flow.verdict)
        assertEquals(tries, flow.tryNo)
    }

    /** FSS#86 (FR-CMN-15 ⑭): floating is not for the practice keyboard; with it on the frame is as with it off. */
    @Test
    fun `PR-34 floating on - the practice frame is as before, with no move handle`() {
        fun frameOf(s: Settings): Triple<PxRect, Int, List<View>> {
            val flow = PracticeFlow()
            compose.setContent {
                val fb = Feedback({ null }, compose.activity.getSystemService(AudioManager::class.java), { s })
                PracticeScreen(flow, flowOf(s), s, BoardFactory(s, fb, ErrorLog(File(tmp.root, "e.log")), TemplateSet(emptyMap()))) {}
            }
            compose.onNodeWithText(PracticeTopics.UPPER.title).performClick()
            compose.onNodeWithText("시작").performClick()
            compose.waitForIdle()
            val sv = checkNotNull(find(compose.activity.window.decorView, TapKeyboardView::class.java))
            val frame = sv.parent as android.view.ViewGroup
            return Triple((frame as PlateView).plate, frame.height, (0 until frame.childCount).map(frame::getChildAt))
        }
        val on = settings.copy(portraitFloat = FloatSetting(true, 0.1f, 0.1f), landscapeFloat = FloatSetting(true, 0.1f, 0.1f))
        val (plate, height, children) = frameOf(on)
        val d = compose.activity.resources.displayMetrics.density
        // PR-33's frame: the 462 dp at the right end by the frame's whole height, and nothing but the board in it.
        assertEquals(plate.bottom, height)
        assertEquals(0, plate.top)
        assertEquals(Math.round(462 * d), plate.right - plate.left)
        assertEquals(Math.round(KeyboardRootView.WINDOW_ROWS * settings.rowHeightDp * d), height)
        assertTrue(children.none { it.contentDescription == KeyboardRootView.HANDLE_NAME })
        assertEquals(1, children.size)
    }

    /** FSS#73 (FR-SUG-01 ⑤, LLD-12 §10): the practice keyboard has no suggestion bar; with the setting on its frame is as before. */
    @Test
    fun `PR-38 word suggestions on - the practice frame has no suggestion bar and the height of before`() {
        val s = settings.copy(wordSuggest = true)
        val flow = PracticeFlow()
        compose.setContent {
            val fb = Feedback({ null }, compose.activity.getSystemService(AudioManager::class.java), { s })
            PracticeScreen(flow, flowOf(s), s, BoardFactory(s, fb, ErrorLog(File(tmp.root, "e.log")), TemplateSet(emptyMap()))) {}
        }
        compose.onNodeWithText(PracticeTopics.UPPER.title).performClick()
        compose.onNodeWithText("시작").performClick()
        compose.waitForIdle()
        val decor = compose.activity.window.decorView
        assertEquals(null, find(decor, SuggestionBarView::class.java))
        val frame = checkNotNull(find(decor, TapKeyboardView::class.java)).parent as ViewGroup
        val d = compose.activity.resources.displayMetrics.density
        assertEquals(Math.round(KeyboardRootView.WINDOW_ROWS * settings.rowHeightDp * d), frame.height)
        assertEquals(1, frame.childCount)
    }

    /** FSS#84: the graffiti pad inside the practice column is told the side margin too. */
    @Test
    fun `PR-32 the graffiti practice pad gets the side margin`() {
        openAt(PracticeTopics.GRAFFITI_EN, "a")
        val pad = padNow()
        val d = pad.resources.displayMetrics.density
        assertEquals(Math.round(21 * d), pad.sideMarginPx)
        assertEquals(Math.round(420 * d), pad.width)
    }

    private val templates: TemplateSet by lazy {
        TemplateLoader::class.java.getResourceAsStream("/graffiti/templates.json")!!.use { TemplateLoader.load(it) }
    }

    /** The practice screen at item [target] of [topic], the earlier items solved, the clock held for the ✓ (as PR-23). */
    private fun openAt(topic: PracticeTopic, target: String): PracticeFlow {
        val flow = PracticeFlow()
        compose.setContent {
            val fb = Feedback({ null }, compose.activity.getSystemService(AudioManager::class.java), { settings })
            PracticeScreen(flow, flowOf(settings), settings, BoardFactory(settings, fb, ErrorLog(File(tmp.root, "e.log")), templates)) {}
        }
        compose.runOnIdle {
            flow.open(topic)
            flow.start()
            for (it in topic.items.takeWhile { i -> i.target != target }) { flow.onAction(it.target + " ", it.target); flow.advance() }
        }
        compose.waitForIdle()
        return flow
    }

    private fun padNow() = checkNotNull(find(compose.activity.window.decorView, GraffitiPadView::class.java))

    private fun panelNow() = checkNotNull(find(compose.activity.window.decorView, GraffitiGuidePanel::class.java))

    private fun idle() {
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        compose.waitForIdle()
    }

    /** Draws the polyline [pts] (dp in the pad) with one finger on the board frame, as the screen gets it. */
    private fun draw(pts: List<Pair<Float, Float>>) {
        val pad = padNow()
        val column = pad.parent as View
        val d = pad.resources.displayMetrics.density
        val t = Touches(column.parent as View)
        fun x(p: Pair<Float, Float>) = column.left + p.first * d
        fun y(p: Pair<Float, Float>) = pad.top + p.second * d
        t.down(0, x(pts[0]), y(pts[0]))
        for (p in pts.drop(1)) t.move(0, x(p), y(p), steps = 2)
        t.up(0)
        idle()
    }

    /** Stroke 0 of template [id] in a 100 dp box of the letter area (as PracticeGraffitiItemsTest). */
    private fun drawTemplate(id: String) =
        draw(templates.sets.values.flatten().single { it.id == id }.strokes[0].map { (x, y) -> 20f + x * 100f to 20f + y * 100f })

    private fun pressSpace() {
        val pad = padNow()
        val column = pad.parent as View
        val d = pad.resources.displayMetrics.density
        val r = GraffitiPadGeometry(pad.width / d, pad.height / d, pad.letterRatio).keys.first { it.key == FunctionKey.SPACE }.rect
        Touches(column.parent as View).tap(0, column.left + (r.left + r.right) / 2 * d, pad.top + (r.top + r.bottom) / 2 * d)
        idle()
    }

    /** The scroll that brings [label]'s first cell to the top of the panel (LLD-05 §10.2). */
    private fun scrollFor(panel: GraffitiGuidePanel, section: GuideSection, label: String): Float {
        val d = panel.resources.displayMetrics.density
        val l = GraffitiGuideLayout(panel.width / d, GuideCatalog.groups.filter { it.section == section })
        return (l.cells.first { it.cell.label == label }.rect.top - GraffitiGuideLayout.PAD_DP).coerceIn(0f, l.maxScrollDp(panel.height / d))
    }

    @Test
    fun `PR-28 a double consonant on the real pad - without shift wrong and both cells marked, the shift stroke is no action, then right (FSS#72)`() {
        val flow = openAt(PracticeTopics.GRAFFITI_KO, "ㄸ")
        compose.onNodeWithText("쓸 것: ㄸ (시프트 + ㄷ)").assertExists()
        assertEquals(scrollFor(panelNow(), GuideSection.HANGUL, "ㄷ"), panelNow().scrollDp, 0.01f)   // the base cell is in view from the start
        compose.mainClock.autoAdvance = false
        drawTemplate("ko_d")                                              // no shift stroke: ㄷ, closed by the space, is ✗
        pressSpace()
        assertEquals(Verdict.WRONG, flow.verdict)
        assertEquals("ㄸ = 시프트(아래에서 위로) → ㄷ → 스페이스", flow.howTo)
        idle()
        compose.mainClock.advanceTimeByFrame()                            // the new try's keyboard is built
        compose.waitForIdle()
        assertEquals(setOf("ㄷ", "ㄲ"), panelNow().highlight)              // the consonant's cell and the guide's shift cell
        assertEquals(scrollFor(panelNow(), GuideSection.HANGUL, "ㄷ"), panelNow().scrollDp, 0.01f)
        draw(listOf(60f to 120f, 60f to 80f, 60f to 40f))                 // ↑: nothing shows, nothing is judged
        assertEquals(null, flow.verdict)
        assertEquals("", flow.echo)
        drawTemplate("ko_d")
        assertEquals("ㄸ", flow.echo)
        assertEquals(null, flow.verdict)                                  // composing: no result yet
        pressSpace()
        assertEquals(Verdict.RIGHT, flow.verdict)
        assertEquals("ㄸ", flow.echo)
    }

    @Test
    fun `PR-29 a letter deep in the guide is in view from the start, after a wrong one marked, and written it is right (FSS#72)`() {
        val flow = openAt(PracticeTopics.GRAFFITI_EN, "q")
        val want = scrollFor(panelNow(), GuideSection.ENGLISH, "Q")
        assertTrue(want > 0f)
        assertEquals(want, panelNow().scrollDp, 0.01f)
        assertEquals(emptySet<String>(), panelNow().highlight)            // unmarked before a ✗ (SRS appendix A.2 ③)
        compose.mainClock.autoAdvance = false
        val tries = flow.tryNo
        drawTemplate("en_a")
        assertEquals(Verdict.WRONG, flow.verdict)
        assertEquals("q = 안내표의 Q 칸처럼", flow.howTo)
        assertEquals(tries + 1, flow.tryNo)
        idle()
        compose.mainClock.advanceTimeByFrame()                            // the new try's keyboard is built
        compose.waitForIdle()
        assertEquals(setOf("Q"), panelNow().highlight)
        assertEquals(want, panelNow().scrollDp, 0.01f)
        drawTemplate("en_q")
        assertEquals(Verdict.RIGHT, flow.verdict)                         // English commits at once: no space
        assertEquals("q", flow.echo)
    }
}
