package app.multiblox

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.*

/** Taps one user-chosen point, only while Roblox or Redfinger is in front. Reads no screen content. */
class ClickService : AccessibilityService() {
    private val targets = setOf("com.roblox.client", "com.redfinger.global")
    private val handler = Handler(Looper.getMainLooper())
    private val windows by lazy { getSystemService(WindowManager::class.java) }
    private var panel: LinearLayout? = null
    private var marker: View? = null
    private var toggle: Button? = null
    private var label: TextView? = null
    private var interval = 1000L
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            val view = marker ?: return stop()
            if (!getSystemService(PowerManager::class.java).isInteractive) return stop()
            val at = IntArray(2); view.getLocationOnScreen(at)
            val path = Path().apply { moveTo(at[0] + view.width / 2f, at[1] + view.height / 2f) }
            val tap = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 40)).build()
            if (!dispatchGesture(tap, null, null)) return stop()
            handler.postDelayed(this, interval)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (pkg in targets) show() else hide()
    }
    override fun onInterrupt() = stop()
    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig); stop() }
    override fun onDestroy() { hide(); super.onDestroy() }

    private fun params(x: Int, y: Int) = WindowManager.LayoutParams(-2, -2,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT).also { it.gravity = Gravity.TOP or Gravity.START; it.x = x; it.y = y }

    private fun button(text: String, action: () -> Unit) = Button(this).also { it.text = text; it.setOnClickListener { action() } }

    private fun show() {
        if (panel != null) return
        val dot = View(this)
        dot.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setStroke(6, Color.YELLOW) }
        dot.minimumWidth = 96; dot.minimumHeight = 96
        val place = params(300, 600)
        var dx = 0f; var dy = 0f
        dot.setOnTouchListener { v, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { dx = e.rawX - place.x; dy = e.rawY - place.y }
            else if (e.action == MotionEvent.ACTION_MOVE) {
                place.x = (e.rawX - dx).toInt(); place.y = (e.rawY - dy).toInt(); windows.updateViewLayout(v, place)
            }
            true
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xDD12141C.toInt()) }
        label = TextView(this).apply { setTextColor(Color.WHITE); gravity = Gravity.CENTER }
        toggle = button("Start") { if (running) stop() else start() }
        box.addView(label); box.addView(toggle)
        box.addView(button("Faster") { interval = (interval - 100).coerceAtLeast(200); refresh() })
        box.addView(button("Slower") { interval = (interval + 100).coerceAtMost(10_000); refresh() })
        box.addView(button("Turn off") { disableSelf() })
        windows.addView(dot, place); windows.addView(box, params(0, 100))
        marker = dot; panel = box; refresh()
    }

    private fun start() { running = true; touchable(false); refresh(); handler.postDelayed(tick, interval) }
    private fun stop() { running = false; handler.removeCallbacks(tick); touchable(true); refresh() }

    // While running, taps must pass through the marker to the app underneath.
    private fun touchable(yes: Boolean) {
        val view = marker ?: return
        val p = view.layoutParams as WindowManager.LayoutParams
        p.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            if (yes) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        windows.updateViewLayout(view, p)
    }

    private fun refresh() {
        toggle?.text = if (running) "Stop" else "Start"
        label?.text = (if (running) "● CLICKING\n" else "Stopped\n") + "every $interval ms"
    }

    private fun hide() {
        if (panel == null) return
        stop()
        marker?.let(windows::removeView); panel?.let(windows::removeView)
        marker = null; panel = null; toggle = null; label = null
    }
}
