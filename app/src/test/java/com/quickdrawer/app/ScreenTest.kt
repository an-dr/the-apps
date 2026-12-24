package com.quickdrawer.app

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Base for tests that show a screen and touch it like a finger would. */
@RunWith(AndroidJUnit4::class)
abstract class ScreenTest {
    val ui = createAndroidComposeRule<ComponentActivity>()

    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() {
            Phone.reset()
            // an empty activity to host the screen under test
            shadowOf(Phone.ctx.packageManager).addActivityIfNotPresent(ComponentName(Phone.ctx.packageName, ComponentActivity::class.java.name))
            Phone.pass(2000)
        }
    }).around(ui)

    fun text(t: String, substring: Boolean = false) = ui.onAllNodesWithText(t, substring = substring).onFirst()
    /** The one drawn last: in a menu or dialog rather than behind it. */
    fun topText(t: String) = ui.onAllNodesWithText(t).onLast()
    fun icon(desc: String) = ui.onAllNodesWithContentDescription(desc).onFirst()
    fun shows(t: String, substring: Boolean = false) = ui.onAllNodesWithText(t, substring = substring).fetchSemanticsNodes().isNotEmpty()
    fun showsIcon(desc: String) = ui.onAllNodesWithContentDescription(desc).fetchSemanticsNodes().isNotEmpty()
    /** Everything readable on screen, for failure messages. */
    fun screenText(): String = ui.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("any") { true }).fetchSemanticsNodes().mapNotNull { n ->
        (n.config.getOrNull(SemanticsProperties.Text)?.joinToString("+")
            ?: n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString("+")?.let { "[$it]" })
    }.joinToString(" ").take(900)
    fun assertShows(t: String, substring: Boolean = false) = assertTrue("Not on screen: $t, but: ${screenText()}", shows(t, substring))
    fun assertGone(t: String) = assertTrue("Still on screen: $t", !shows(t))
    fun tap(t: String) { topText(t).performClick(); settle() }
    fun tapIcon(desc: String) { icon(desc).performClick(); settle() }

    /**
     * Steps the clock by hand from here on. "Wait until nothing moves" never ends for the home screen's drag loop,
     * nor, in the simulator only, for any dialog with a text field.
     */
    fun byHand() { ui.mainClock.autoAdvance = false }

    /**
     * Presses something in an alert dialog. The simulator never considers one with a text field "idle", which the
     * normal way of finding things waits for, so this looks through the windows itself.
     */
    fun pressInDialog(what: String) { act(what) { it.config[SemanticsActions.OnClick].action!!() } }
    fun typeInDialog(t: String) { act(null) { it.config[SemanticsActions.SetText].action!!(AnnotatedString(t)) } }

    /**
     * Looks for a widget in the picker. In the simulator the list arrives from another thread and can go unnoticed
     * until something else changes; typing is that something.
     */
    fun searchWidgets(name: String) {
        Thread.sleep(500); settle(200)
        typeInDialog(name); waitFor("$name listed") { ui.onAllNodesWithText(name).fetchSemanticsNodes().size > 1 }
    }

    private fun act(what: String?, action: (SemanticsNode) -> Unit) {
        ui.runOnUiThread {
            val found = Phone.composeRoots().flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }.filter { n ->
                val texts = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                if (what == null) SemanticsActions.SetText in n.config else what in texts && SemanticsActions.OnClick in n.config
            }.let { if (what == null) it.firstOrNull() else it.lastOrNull() }
            action(found ?: throw AssertionError("Not in the dialog: $what"))
        }
        settle()
    }

    private fun layOut() = ui.runOnUiThread { Phone.layOutWindows() }

    fun settle(ms: Long = 600) {
        if (!ui.mainClock.autoAdvance) {
            ui.runOnUiThread { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }
            var t = 0L
            while (t < ms) { ui.mainClock.advanceTimeBy(50); Phone.pass(50); layOut(); t += 50 }
            return
        }
        layOut()
        ui.waitForIdle() // start whatever the last change caused, then give it time
        ui.mainClock.advanceTimeBy(ms)
        Phone.pass(ms)
        ui.waitForIdle()
    }

    fun waitFor(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 8000
        while (!ok()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Never happened: $what, on screen: ${screenText()}")
            Thread.sleep(10); settle(20)
        }
    }

    fun centre(n: SemanticsNodeInteraction): Offset = n.fetchSemanticsNode().boundsInRoot.center

    fun press(n: SemanticsNodeInteraction) { n.performTouchInput { down(center); advanceEventTime(700); move(); advanceEventTime(30); up() }; settle() }

    /** Moves in small steps to a point given in screen coordinates. */
    fun TouchInjectionScope.glide(from: Offset, to: Offset, steps: Int = 12) {
        for (i in 1..steps) moveTo(from + (to - from) * (i / steps.toFloat()), 16)
    }

    /** Long-press, then drag to [to] (screen coordinates), rest there, let go. */
    fun carry(n: SemanticsNodeInteraction, to: Offset, rest: Int = 6) {
        val origin = n.fetchSemanticsNode().boundsInRoot.topLeft
        n.performTouchInput {
            down(center); advanceEventTime(700); move()
            glide(center, to - origin)
            repeat(rest) { moveTo(to - origin + Offset(it % 2f, 0f), 16) }
            up()
        }
        settle()
    }

    fun swipe(n: SemanticsNodeInteraction, by: Offset, steps: Int = 10) {
        n.performTouchInput { down(center); glide(center, center + by, steps); up() }
        settle()
    }
}
