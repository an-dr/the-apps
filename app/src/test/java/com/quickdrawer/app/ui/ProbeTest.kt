package com.quickdrawer.app.ui

import android.view.inspector.WindowInspector
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.quickdrawer.app.Phone
import org.junit.Test

class ProbeTest : DrawerTest() {
    private fun watch(tag: String) {
        ui.mainClock.autoAdvance = false
        topText("Save").performClick()
        repeat(60) { ui.mainClock.advanceTimeBy(50); Phone.pass(50) }
        val changes = mutableListOf<String>()
        val h = Snapshot.registerApplyObserver { c, _ -> changes += c.map { it.toString().take(120) } }
        repeat(20) { ui.mainClock.advanceTimeByFrame(); Phone.pass(16) }
        h.dispose()
        println("DBG $tag changes in 20 frames: ${changes.size} ${changes.distinct().take(6)}")
        fun walk(v: android.view.View) {
            if (v is androidx.compose.ui.platform.ViewRootForTest) println("DBG $tag root ${v.hashCode()} pending=${v.hasPendingMeasureOrLayout} attached=${v.isAttachedToWindow} layoutRequested=${v.isLayoutRequested}")
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        WindowInspector.getGlobalWindowViews().forEach { println("DBG $tag window ${it.javaClass.simpleName}"); walk(it) }
    }
    private fun type(t: String) = ui.onAllNodes(hasSetTextAction())[0].performTextReplacement(t)

    @Test fun ours() { open(); editMode(); press(icon("Maps")); tap("Edit name"); type("Atlas"); watch("ours") }

    @Test fun plainDialog() {
        var show by mutableStateOf(true); var t by mutableStateOf("")
        ui.setContent {
            Text("behind")
            if (show) AlertDialog({}, { TextButton({ show = false }) { Text("Save") } }, text = { OutlinedTextField(t, { t = it }) })
        }
        type("x"); watch("plain")
    }
    @Test fun plainDialogIdle() {
        var show by mutableStateOf(true); var t by mutableStateOf("")
        ui.setContent {
            Text("behind")
            if (show) AlertDialog({}, { TextButton({ show = false }) { Text("Save") } }, text = { OutlinedTextField(t, { t = it }) })
        }
        type("x"); topText("Save").performClick(); ui.waitForIdle(); println("DBG plain idle fine")
    }
}
