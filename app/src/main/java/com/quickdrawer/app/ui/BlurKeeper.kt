package com.quickdrawer.app.ui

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

    private fun look() {
        val now = surfaceNow() ?: return
        val before = surface; surface = now
        if (before != null && before != now) again("new surface $before -> $now")
    }
    private fun surfaceNow() = runCatching { root.parent?.let { Frost.call(it, "getSurfaceSequenceId", emptyArray()) } as? Int }.getOrNull()

    init {
        val o = root.viewTreeObserver
        o.addOnPreDrawListener(ViewTreeObserver.OnPreDrawListener { look(); true })
        // a menu or panel over it is gone
        o.addOnWindowFocusChangeListener { if (it) again("window in front") else BlurLog.add("window no longer in front") }
    }

    /** Sends all of it again, a few times: a new surface is there from the first frames on, or a little later. */
    fun again(why: String) {
        BlurLog.add("sent again: $why")
        for (wait in listOf(0L, 100L, 400L)) root.postDelayed({ frosts.forEach(Frost::renew); root.invalidate() }, wait)
    }

    fun describe(): String {
        val parent = root.parent
        val sender = parent?.let { peek(it, "mBlurRegionAggregator") }
        val all = sender?.let { s -> listOf("mHasUiUpdates", "mLastFrameNumber", "mOnPreDrawListener").joinToString { "$it ${peek(s, it)}" } + ", known ${(peek(s, "mDrawables") as? Collection<*>)?.size}, waiting ${peek(s, "mFrameRtUpdates")}, sent ${(peek(s, "mLastFrameBlurRegions") as? Array<*>)?.size}" }
        return "surface ${surfaceNow()} ${peek(parent ?: this, "mSurfaceControl")}, focus ${root.hasWindowFocus()}, shown ${root.isShown}, ${root.width}x${root.height}, hardware ${root.isHardwareAccelerated}\n  sender: $all" +
            frosts.joinToString("") { "\n  $it" }
    }

    companion object {
        private val all = WeakHashMap<View, BlurKeeper>()
        fun of(view: View): BlurKeeper? = all[view.rootView]
        fun make(view: View): BlurKeeper = all.getOrPut(view.rootView) { BlurKeeper(view.rootView) }

        /** A private field, for the log only. */
        fun peek(on: Any, name: String): Any? = runCatching {
            generateSequence<Class<*>>(on.javaClass) { it.superclass }.takeWhile { it != Any::class.java }
                .firstNotNullOfOrNull { c -> org.lsposed.hiddenapibypass.HiddenApiBypass.getInstanceFields(c).firstOrNull { (it as java.lang.reflect.Field).name == name } as java.lang.reflect.Field? }
                ?.apply { isAccessible = true }?.get(on)
        }.getOrElse { "?" }
    }
}
