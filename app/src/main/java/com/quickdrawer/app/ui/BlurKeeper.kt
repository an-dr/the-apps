package com.quickdrawer.app.ui

import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import com.quickdrawer.app.BlurLog
import java.util.WeakHashMap

/**
 * Sees to it that the blur of one window stays. Android keeps it with the surface of the window, not with the window, and
 * doesn't send it again when the window gets another surface.
 */
@androidx.annotation.RequiresApi(31)
internal class BlurKeeper private constructor(private val root: View) {
    private val frosts = LinkedHashSet<Frost>()
    private var surface: Int? = null

    fun add(f: Frost) { frosts += f; BlurLog.add("blur made, ${frosts.size} now", "made") }
    fun remove(f: Frost) { if (frosts.remove(f)) BlurLog.add("blur removed, ${frosts.size} left", "removed") }

    private var lastFrame = 0L
    private var waiting = false
    private var repairs = 0

    private fun look() {
        lastFrame = SystemClock.uptimeMillis()
        if (!waiting && frosts.isNotEmpty()) { waiting = true; root.postDelayed(::check, 400) }
        val now = surfaceNow() ?: return
        val before = surface; surface = now
        // normally that was done when the screen was left
        if (before != null && before != now) { if (frosts.any(Frost::inUse)) startOver("new surface $before -> $now") else BlurLog.add("new surface $before -> $now") }
    }

    /** Once everything has come to rest: is it all still where it should be? */
    private fun check() {
        if (SystemClock.uptimeMillis() - lastFrame < 300) { root.postDelayed(::check, 400); return }
        waiting = false
        val n = frosts.count(Frost::counted)
        if (n > BlurShare.ANDROID) BlurLog.add("TOO MANY: $n blurred at once, Android allows ${BlurShare.ANDROID}")
        val lost = frosts.count(Frost::lost)
        // only what is in the picture shows that a repair has worked
        if (lost == 0) { if (frosts.any(Frost::inUse)) repairs = 0; return }
        BlurLog.add("LOST: $lost of ${frosts.count(Frost::inUse)} have no place")
        // if it doesn't help, it isn't tried forever
        if (repairs++ < 3) startOver("repair $repairs")
    }

    private fun surfaceNow() = runCatching { root.parent?.let { Frost.call(it, "getSurfaceSequenceId", emptyArray()) } as? Int }.getOrNull()

    init {
        val o = root.viewTreeObserver
        o.addOnPreDrawListener(ViewTreeObserver.OnPreDrawListener { look(); true })
        o.addOnWindowFocusChangeListener { BlurLog.add(if (it) "window in front" else "window no longer in front") }
    }

    fun startOver(why: String) {
        BlurLog.add("started over: $why")
        frosts.forEach(Frost::startOver)
        // now, not after the next frame: the old ones leave in the same picture in which the new ones come
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        root.invalidate()
    }

    fun describe(): String {
        val parent = root.parent
        val sender = parent?.let { peek(it, "mBlurRegionAggregator") }
        val all = sender?.let { s -> listOf("mHasUiUpdates", "mLastFrameNumber", "mOnPreDrawListener").joinToString { "$it ${peek(s, it)}" } + ", known ${(peek(s, "mDrawables") as? Collection<*>)?.size}, waiting ${runCatching { peek(s, "mFrameRtUpdates").toString() }.getOrDefault("busy")}, sent ${(peek(s, "mLastFrameBlurRegions") as? Array<*>)?.size}" }
        return "${frosts.count(Frost::counted)} blurred, Android allows ${BlurShare.ANDROID} on the whole screen; without: ${BlurShare.lacking}\n  surface ${surfaceNow()} ${peek(parent ?: this, "mSurfaceControl")}, focus ${root.hasWindowFocus()}, shown ${root.isShown}, ${root.width}x${root.height}, hardware ${root.isHardwareAccelerated}\n  sender: $all" +
            frosts.joinToString("") { "\n  $it" }
    }

    companion object {
        private val all = WeakHashMap<View, BlurKeeper>()
        fun of(view: View): BlurKeeper? = all[view.rootView]
        fun make(view: View): BlurKeeper = all.getOrPut(view.rootView) { BlurKeeper(view.rootView) }

        private val fields = HashMap<Pair<Class<*>, String>, java.lang.reflect.Field?>()
        private var opened = false

        /** A private field; null if it can't be read. */
        fun peek(on: Any, name: String): Any? = runCatching {
            fields.getOrPut(on.javaClass to name) {
                if (!opened) { opened = true; runCatching { org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions("Lcom/android/internal/graphics/drawable/BackgroundBlurDrawable", "Landroid/view/ViewRootImpl;") }.onFailure { BlurLog.add("can't look inside: $it") } }
                generateSequence<Class<*>>(on.javaClass) { it.superclass }.firstNotNullOfOrNull { c -> runCatching { c.getDeclaredField(name) }.getOrNull() }?.apply { isAccessible = true }
            }?.get(on)
        }.getOrNull()
    }
}
