package kbd.app.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.view.ViewCompat
import kbd.app.R
import kbd.app.error.EngineGuard
import kbd.app.feedback.FeedbackPort
import kbd.stroke.geom.StrokePoint
import kbd.stroke.layout.FunctionKey
import kbd.stroke.geom.Diag
import kbd.stroke.geom.Dir
import kbd.stroke.geom.Way
import kbd.stroke.layout.TapKeyDef
import kbd.stroke.layout.TapKeyKind
import kbd.stroke.layout.TapLayout
import kbd.stroke.layout.TapLayouts
import kbd.stroke.tap.ChordModifier
import kbd.stroke.threshold.Thresholds

/**
 * Text size of the edit row's word labels, Esc · Ctrl · Alt · Del (FR-TAP-03c, LLD-05A §4): [base], the size of the
 * other key labels, when the widest word fits [innerWidth] at that size; otherwise scaled down by the ratio of the
 * two widths. [widestAtBase] is the widest word's measured width at [base]. Pure.
 */
internal object WordLabelFit {
    fun size(base: Float, widestAtBase: Float, innerWidth: Float): Float =
        if (widestAtBase <= innerWidth || widestAtBase <= 0f) base else base * (innerWidth.coerceAtLeast(0f) / widestAtBase)
}

/**
 * Scale of one key's hints so the three of an edge do not overlap (FSS#157, SRS FR-TAP-01c ⑤, LLD-05A §4): the corner
 * hints [left] and [right] sit at the ends of [innerWidth], [center] in its middle, at least [gap] apart. Widths are
 * measured at the base size and scale with it; the gap does not. 1 when they fit, else the largest scale that fits
 * (0 at least). Absent hints are 0 wide. Pure.
 */
internal object HintFit {
    fun scale(innerWidth: Float, left: Float, center: Float, right: Float, gap: Float): Float {
        val (need, gaps) = when {
            center > 0f && (left > 0f || right > 0f) -> 2 * maxOf(left, right) + center to 2 * gap
            left > 0f && right > 0f -> left + right to gap
            else -> return 1f
        }
        if (need + gaps <= innerWidth) return 1f
        return ((innerWidth - gaps) / need).coerceIn(0f, 1f)
    }
}

/**
 * The QWERTY and Dubeolsik keyboards, 6 rows (LLD-05A §4, SRS 3.3). Touch handling is
 * [TapTouchLogic]; this view converts events per pointer, draws the keys, corner hints (§3.4) and
 * pressed state, owns the ⌫·arrow repeat (§6) and the accessibility helper (§7, NFR-07). Ctrl and Alt are drawn
 * lit while they are on; which are on is the sink's to know ([TapSink.chord], FSS#98). While either is on, Dubeolsik
 * is drawn and named as QWERTY ([TapLayouts.shown], FSS#117); touch still resolves the layout that was set.
 */
class TapKeyboardView(
    context: Context,
    private val sink: TapSink,
    private val guard: EngineGuard,
    private val feedback: FeedbackPort,
) : View(context), SideMarginView {

    private val density = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val repeatTimer = RepeatTimer(handler, repeatSchedule()) { key ->
        guard.stroke(TapTouchLogic.SITE_REPEAT) { sink.onFunctionDown(key) } // no feedback on repeats (FR-CMN-11a ②)
    }
    private val logic = TapTouchLogic(sink, guard, feedback, object : TapKeyRepeat {
        override fun start(pointerId: Int, key: FunctionKey) = repeatTimer.start(pointerId, key)
        override fun stop(pointerId: Int) = repeatTimer.stop(pointerId)
        override fun stopAll() = repeatTimer.stopAll()
    })
    private val access = TapKeyAccessHelper(this)

    private var layout: TapLayout? = null
    private var rowHeightDp = 0f
    /** The layout last drawn and named, to tell the screen reader when Ctrl or Alt flips it (FSS#117). */
    private var lastShown: TapLayout? = null

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = KEY_COLOR }
    private val functionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = FUNCTION_COLOR }
    private val pressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PRESSED_COLOR }
    private val chordOnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CHORD_ON_COLOR }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    /** Esc, Ctrl, Alt, Del: one size for the four, small enough for the longest to fit its key (FR-TAP-03c). */
    private val wordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = HINT_COLOR }
    private val keyRect = RectF()

    init {
        setBackgroundColor(KeyboardRootView.BACKGROUND_COLOR)   // one colour with the root's margin (OD-2 A)
        ViewCompat.setAccessibilityDelegate(this, access)
    }

    /** The keyboard's side margin, set by the parent before it measures this view (FR-CMN-14 ⑧, LLD-08 §7.2). */
    override var sideMarginPx: Int = 0
        set(v) {
            if (field == v) return
            field = v
            rebuildGeometry()
        }

    /** Layout, thresholds and row height; key geometry is rebuilt at the next size (FR-TAP-03). */
    fun setLayout(layout: TapLayout, th: Thresholds, rowHeightDp: Float) {
        this.layout = layout
        this.rowHeightDp = rowHeightDp
        logic.minCrossDp = th.minCrossDp   // FR-TAP-02b
        logic.geometry = null
        requestLayout()
        rebuildGeometry()
    }

    /** The key at [p] (view dp): the key whose rectangle holds it, else the nearest key (LLD-05A §4 `hit`). */
    fun hit(p: StrokePoint): TapKeyDef? {
        val g = logic.geometry ?: return null
        return g.keys.getOrNull(g.indexAt(p.x, p.y))
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val rows = layout?.rows ?: 0
        setMeasuredDimension(w, resolveSize(px(rows * rowHeightDp), heightMeasureSpec)) // 5A
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        rebuildGeometry()
    }

    /**
     * Key geometry in dp at the current size. The row height is taken from the size the root gave
     * (it follows the row height setting, LLD-08 §7); the layout stays the same at any width (FR-CMN-12).
     */
    private fun rebuildGeometry() {
        val l = layout ?: return
        if (width <= 0 || height <= 0) return
        val wDp = width / density
        val rowDp = height / density / l.rows
        val sideDp = sideMarginPx / density
        val g = logic.geometry
        if (g != null && g.layout === l && g.widthDp == wDp && g.rowHeightDp == rowDp && g.sideDp == sideDp) return
        logic.geometry = TapGeometry.build(l, wDp, rowDp, sideDp)
        labelPaint.textSize = rowDp * density * LABEL_SCALE   // from the row height, so the two-row ↵ label is no bigger (FSS#105)
        hintPaint.textSize = labelPaint.textSize * HINT_SCALE   // D-15
        fitWordLabels()
        access.invalidateRoot()
        invalidate()
    }

    /**
     * The size of the word labels (FR-TAP-03c): the key label size, or smaller until the widest of the four words
     * fits the inside of the narrowest of their keys ([WordLabelFit]). Measured again after each step down: text
     * widths are rounded and so not exactly proportional to the size.
     */
    private fun fitWordLabels() {
        val g = logic.geometry ?: return
        val words = g.keys.indices.filter { g.keys[it].function in WORD_KEYS }
        wordPaint.textSize = labelPaint.textSize
        if (words.isEmpty()) return
        val keyPx = words.minOf { g.geoms[it].rect.right - g.geoms[it].rect.left } * density
        val inner = keyPx - 2 * (KEY_INSET_DP + WORD_PAD_DP) * density
        repeat(WORD_FIT_STEPS) {
            val widest = words.maxOf { wordPaint.measureText(g.keys[it].label) }
            if (widest <= inner) return
            wordPaint.textSize = WordLabelFit.size(wordPaint.textSize, widest, inner)
        }
    }

    /**
     * Ctrl or Alt went on or off (`InputDispatcher.onChordChanged`): the keys are drawn again and the two nodes tell
     * their new state (FR-TAP-15 ④, FR-TAP-18).
     */
    fun chordChanged() {
        invalidate()
        val keys = logic.geometry?.keys ?: return
        val shown = shownLayout()
        if (shown !== lastShown) {   // Dubeolsik <-> QWERTY drawing: every key's name changed (FSS#117)
            lastShown = shown
            access.invalidateRoot()
        }
        for (i in keys.indices) if (modifierOf(keys[i]) != null) access.invalidateVirtualView(i)
    }

    /** The layout drawn now: QWERTY for Dubeolsik while Ctrl or Alt is on (FR-TAP-15 ⑥, FSS#117). */
    private fun shownLayout(): TapLayout? =
        logic.geometry?.layout?.let { TapLayouts.shown(it, sink.chord.isNotEmpty()) }

    override fun onDetachedFromWindow() {
        logic.detach()   // the mode key replaced this view mid-touch
        repeatTimer.stopAll()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val g = logic.geometry ?: return
        val pressed = logic.pressed
        val inset = KEY_INSET_DP * density
        val shown = TapLayouts.shown(g.layout, sink.chord.isNotEmpty())   // same key order and places (FSS#117)
        lastShown = shown
        for (i in g.keys.indices) {
            val k = shown.keys[i]
            val r = g.geoms[i].rect
            keyRect.set(r.left * density + inset, r.top * density + inset, r.right * density - inset, r.bottom * density - inset)
            val paint = when {
                isChordOn(k) -> chordOnPaint   // lit from the press that turns it on, also under the finger (FR-TAP-15 ④)
                i in pressed -> pressedPaint
                k.kind == TapKeyKind.FUNCTION -> functionPaint
                else -> keyPaint
            }
            canvas.drawRoundRect(keyRect, inset * 2, inset * 2, paint)
            val text = if (k.function in WORD_KEYS) wordPaint else labelPaint
            canvas.drawText(k.label, keyRect.centerX(), keyRect.centerY() - (text.ascent() + text.descent()) / 2, text)
            if (k.kind != TapKeyKind.FUNCTION) drawHints(canvas, k)
        }
    }

    /**
     * Edge hints (LLD-05A §3.4, FR-TAP-03b, owner #198): what a stroke out of each edge types where it differs from
     * the tap ([TapKeyResolver.edgeHints] — a letter's ↑ capital or shift jamo too), in the middle of that edge. A
     * key with diagonal assignments (ㄹ, FSS#109) also has them in their corners (FR-TAP-02e ⑥); ↘ = ㄹ is not drawn
     * because edgeHints leaves out what types the tap.
     */
    private fun drawHints(canvas: Canvas, k: TapKeyDef) {
        val h = kbd.stroke.tap.TapKeyResolver.edgeHints(k)
        val pad = HINT_PAD_DP * density
        // The top and bottom edges hold up to three hints each (↖ jamo · ↑ capital · ↗ jamo on the Hangul QWERTY, FSS#157;
        // ↖ small · ↑ shift jamo · ↗ capital on the English Dubeolsik, FSS#160): smaller for this key when they would
        // overlap at a large row height (FR-TAP-01c ⑤, FR-TAP-02h ⑤).
        val base = hintPaint.textSize
        fun w(way: Way) = h[way]?.let { hintPaint.measureText(it) } ?: 0f
        val inner = keyRect.width() - 2 * pad
        val fit = minOf(
            HintFit.scale(inner, w(Diag.UP_LEFT), w(Dir.UP), w(Diag.UP_RIGHT), pad),
            HintFit.scale(inner, w(Diag.DOWN_LEFT), w(Dir.DOWN), w(Diag.DOWN_RIGHT), pad),
        )
        hintPaint.textSize = base * fit
        // Each direction's symbol in the middle of its edge (owner #208): ↑ top, ↓ bottom, ← left, → right; the
        // diagonals in the corners, only on keys that have them (FSS#109).
        val top = keyRect.top + pad - hintPaint.ascent()
        val bottom = keyRect.bottom - pad - hintPaint.descent()
        val mid = keyRect.centerY() - (hintPaint.ascent() + hintPaint.descent()) / 2
        fun draw(way: Way, x: Float, y: Float, align: Paint.Align) = h[way]?.let { drawHint(canvas, k, way, it, x, y, align) }
        draw(Dir.UP, keyRect.centerX(), top, Paint.Align.CENTER)
        draw(Dir.LEFT, keyRect.left + pad, mid, Paint.Align.LEFT)
        draw(Dir.DOWN, keyRect.centerX(), bottom, Paint.Align.CENTER)
        draw(Dir.RIGHT, keyRect.right - pad, mid, Paint.Align.RIGHT)
        draw(Diag.UP_LEFT, keyRect.left + pad, top, Paint.Align.LEFT)
        draw(Diag.UP_RIGHT, keyRect.right - pad, top, Paint.Align.RIGHT)
        draw(Diag.DOWN_LEFT, keyRect.left + pad, bottom, Paint.Align.LEFT)
        draw(Diag.DOWN_RIGHT, keyRect.right - pad, bottom, Paint.Align.RIGHT)
        hintPaint.textSize = base
    }

    /**
     * A hint from the other script's assignment — a QWERTY key's Hangul jamo (FSS#157, OD-8), a Dubeolsik key's English
     * letter (FSS#160) — in its own colour, chosen by the data; every other hint grey.
     */
    private fun drawHint(canvas: Canvas, k: TapKeyDef, way: Way, s: String, x: Float, y: Float, align: Paint.Align) {
        hintPaint.textAlign = align
        hintPaint.color = if (kbd.stroke.tap.TapKeyResolver.isOtherScriptHint(k, way)) SCRIPT_HINT_COLOR else HINT_COLOR
        canvas.drawText(s, x, y, hintPaint)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = e.actionIndex
                logic.down(e.getPointerId(idx), pointAt(e, idx), first = e.actionMasked == MotionEvent.ACTION_DOWN)
            }
            MotionEvent.ACTION_MOVE -> {
                for (idx in 0 until e.pointerCount) logic.move(e.getPointerId(idx), pointsOf(e, idx))
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val idx = e.actionIndex
                logic.up(e.getPointerId(idx), pointAt(e, idx))
            }
            MotionEvent.ACTION_CANCEL -> logic.cancel()
        }
        invalidate()   // pressed state
        return true
    }

    override fun dispatchHoverEvent(event: MotionEvent): Boolean =
        access.dispatchHoverEvent(event) || super.dispatchHoverEvent(event)

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        access.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
    }

    // For TapKeyAccessHelper: px coordinates, key indices into the geometry.

    internal val keyCount: Int get() = logic.geometry?.keys?.size ?: 0

    /** The layout set (tests: which QWERTY the service chose, FSS#157). */
    internal val tapLayout: TapLayout? get() = layout

    /** The side margin the key geometry was built with, dp; null before the first size (tests). */
    internal val geometrySideDp: Float? get() = logic.geometry?.sideDp

    internal fun keyIndexAtPx(x: Float, y: Float): Int = logic.geometry?.indexAt(x / density, y / density) ?: -1

    internal fun keyAt(index: Int): TapKeyDef? = logic.geometry?.keys?.getOrNull(index)

    /** The key drawn at [index]: [keyAt], or its QWERTY key while Ctrl or Alt is on over Dubeolsik (FSS#117). */
    internal fun shownKeyAt(index: Int): TapKeyDef? = shownLayout()?.keys?.getOrNull(index)

    /** The modifier a key turns on and off, null for every key but Ctrl and Alt. */
    internal fun modifierOf(key: TapKeyDef): ChordModifier? = when (key.function) {
        FunctionKey.CTRL -> ChordModifier.CTRL
        FunctionKey.ALT -> ChordModifier.ALT
        else -> null
    }

    /** Ctrl or Alt, and on now (FR-TAP-15 ④). */
    internal fun isChordOn(key: TapKeyDef): Boolean = modifierOf(key)?.let { it in sink.chord } == true

    /** Text sizes of the key labels and of the four word labels, px (tests). */
    internal val labelTextSizePx: Float get() = labelPaint.textSize
    internal val wordTextSizePx: Float get() = wordPaint.textSize

    internal fun keyBoundsPx(index: Int, out: Rect) {
        val r = logic.geometry?.geoms?.getOrNull(index)?.rect
        if (r == null) out.setEmpty() else out.set(px(r.left), px(r.top), px(r.right), px(r.bottom))
    }

    /** What a screen reader says: the key label, a name for function keys (LLD-05A §7). */
    internal fun describe(key: TapKeyDef): String = when (key.function) {
        null -> key.label
        FunctionKey.ESC -> context.getString(R.string.a11y_key_esc)
        FunctionKey.CTRL -> context.getString(R.string.a11y_key_ctrl)
        FunctionKey.ALT -> context.getString(R.string.a11y_key_alt)
        FunctionKey.DELETE -> context.getString(R.string.a11y_key_delete)
        FunctionKey.TAB -> context.getString(R.string.a11y_key_tab)
        FunctionKey.ARROW_LEFT -> context.getString(R.string.a11y_key_left)
        FunctionKey.ARROW_UP -> context.getString(R.string.a11y_key_up)
        FunctionKey.ARROW_DOWN -> context.getString(R.string.a11y_key_down)
        FunctionKey.ARROW_RIGHT -> context.getString(R.string.a11y_key_right)
        FunctionKey.BACKSPACE -> context.getString(R.string.a11y_key_backspace)
        FunctionKey.SPACE -> context.getString(R.string.a11y_key_space)
        FunctionKey.ENTER -> context.getString(R.string.a11y_key_enter)
        FunctionKey.MODE -> context.getString(R.string.a11y_key_mode)
    }

    internal fun clickKey(index: Int) = logic.click(index)

    /** History points of the pointer at [idx], then its current point, in dp (HLD 5A). */
    private fun pointsOf(e: MotionEvent, idx: Int): List<StrokePoint> {
        val out = ArrayList<StrokePoint>(e.historySize + 1)
        for (h in 0 until e.historySize) {
            out += StrokePoint(e.getHistoricalX(idx, h) / density, e.getHistoricalY(idx, h) / density, e.getHistoricalEventTime(h))
        }
        out += pointAt(e, idx)
        return out
    }

    private fun pointAt(e: MotionEvent, idx: Int): StrokePoint =
        StrokePoint(e.getX(idx) / density, e.getY(idx) / density, e.eventTime)

    private fun px(dp: Float): Int = Math.round(dp * density)

    private companion object {
        const val LABEL_SCALE = 0.4f
        const val HINT_SCALE = 0.4f   // edge hints, 40 % of the key label (D-15)
        const val KEY_INSET_DP = 2f
        const val HINT_PAD_DP = 2f
        const val KEY_COLOR = 0xFF3C3C3C.toInt()
        const val FUNCTION_COLOR = 0xFF2A2A2A.toInt()
        const val PRESSED_COLOR = 0xFF5A5A5A.toInt()
        /** Ctrl / Alt turned on: unlike a function key and unlike a pressed key (FR-TAP-15 ④). */
        const val CHORD_ON_COLOR = 0xFF2E6FBF.toInt()
        /** Space kept on each side between a word label and its key's edge. */
        const val WORD_PAD_DP = 2f
        /** Steps down at most; one is enough where text width is proportional to its size. */
        const val WORD_FIT_STEPS = 8

        /** The edit row keys labelled with a word (FR-TAP-03c). */
        val WORD_KEYS = setOf(FunctionKey.ESC, FunctionKey.CTRL, FunctionKey.ALT, FunctionKey.DELETE)
        const val HINT_COLOR = 0xFFB0B0B0.toInt()

        /**
         * The other script's letters on a letter key (owner "옅은 파란색"): the Hangul jamo on the QWERTY keys (FSS#157, SRS
         * FR-TAP-01c ⑤, OD-8) and the English letters on the Dubeolsik keys (FSS#160, FR-TAP-02h ⑤). About 6.1 : 1 on
         * [KEY_COLOR] and 3.8 : 1 on [PRESSED_COLOR]. Owner-confirmed 2026-12-02 (TBD-44, TBD-45); changed here only.
         */
        const val SCRIPT_HINT_COLOR = 0xFF8EC5FF.toInt()

        /** Platform repeat timing (D-16); before API 28 the same values were not public. */
        fun repeatSchedule(): RepeatSchedule =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                RepeatSchedule(ViewConfiguration.getKeyRepeatTimeout().toLong(), ViewConfiguration.getKeyRepeatDelay().toLong())
            } else {
                RepeatSchedule(ViewConfiguration.getLongPressTimeout().toLong(), LEGACY_REPEAT_DELAY_MS)
            }

        /** `ViewConfiguration.KEY_REPEAT_DELAY` of the platform before it became public (API 28). */
        const val LEGACY_REPEAT_DELAY_MS = 50L
    }
}
