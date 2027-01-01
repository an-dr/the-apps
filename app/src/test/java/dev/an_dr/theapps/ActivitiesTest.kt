package dev.an_dr.theapps

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.findViewTreeCompositionContext
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.an_dr.theapps.data.BackgroundMode
import dev.an_dr.theapps.data.CategoryStore
import dev.an_dr.theapps.data.DrawerConfig
import dev.an_dr.theapps.data.HomeItem
import dev.an_dr.theapps.data.HomeLayout
import dev.an_dr.theapps.data.HomeStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/** The real drawer and home screen windows, with apps installed on the simulated phone. */
@RunWith(AndroidJUnit4::class)
class ActivitiesTest {
    private val ui = createEmptyComposeRule()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() { Phone.reset(); Phone.installSome(); Phone.pass(2000) }
    }).around(ui)
    private val running = mutableListOf<ActivityController<*>>()
    @After fun stop() = running.reversed().forEach { runCatching { it.pause().stop().destroy() } }

    private fun go(ms: Long = 1000) { ui.runOnUiThread { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }; if (ui.mainClock.autoAdvance) ui.waitForIdle(); var t = 0L; while (t < ms) { ui.mainClock.advanceTimeBy(50); Phone.pass(50); if (!ui.mainClock.autoAdvance) ui.runOnUiThread { Phone.layOutWindows() }; t += 50 } }
    private fun has(desc: String) = ui.onAllNodesWithContentDescription(desc).fetchSemanticsNodes().isNotEmpty()
    private fun icon(desc: String) = ui.onAllNodesWithContentDescription(desc).onFirst()
    private fun until(what: String, ok: () -> Boolean) { repeat(300) { if (ok()) return; go(50); Thread.sleep(10) }; throw AssertionError("Never happened: $what") }

    private fun drawer(c: DrawerConfig = DrawerConfig(keepAlive = false, marginV = 0)): ActivityController<MainActivity> {
        CategoryStore(Phone.ctx).save(c)
        return Robolectric.buildActivity(MainActivity::class.java).setup().also { running += it; until("apps shown") { has("Notes") }; go() }
    }
    private fun home(layout: HomeLayout? = null, c: DrawerConfig = DrawerConfig(keepAlive = false, marginV = 0)): ActivityController<HomeActivity> {
        CategoryStore(Phone.ctx).save(c); HomeRole.setEnabled(Phone.ctx, true)
        layout?.let { HomeStore.set(Phone.ctx, it) }
        ui.mainClock.autoAdvance = false
        return Robolectric.buildActivity(HomeActivity::class.java).setup().also { running += it; go(1500) }
    }

    @Test fun drawerLaunchesAnAppAndCloses() {
        val a = drawer().get()
        icon("Notes").performClick(); go(300)
        assertEquals("com.notes.Main", shadowOf(a).nextStartedActivity.component?.className)
        assertNotNull(a.opener.sheet); assertFalse(a.isFinishing) // under the app until that covers it
        running.last().pause().stop(); assertTrue(a.isFinishing); assertNull(a.opener.sheet)
    }

    @Test fun drawerClosesAtOnceWithoutTheAnimationOrWithoutTheApp() {
        val a = drawer(DrawerConfig(keepAlive = false, marginV = 0, appOpening = dev.an_dr.theapps.data.AppOpening.SYSTEM)).get()
        icon("Notes").performClick(); go(300); assertTrue(a.isFinishing); running.removeAt(running.size - 1).pause().stop().destroy(); go()
        val b = drawer().get(); icon("Notes").performClick(); go(300); assertFalse(b.isFinishing); go(1500); assertTrue(b.isFinishing)
    }

    @Test fun widgetsOpenTheirAppsAnimated() {
        val a = home(HomeLayout(seeded = true)).get(); val info = Phone.widget("com.notes", "W"); Phone.placeWidget(5, info); until("apps shown") { !a.isFinishing && dev.an_dr.theapps.data.AppRepository.apps.value != null }
        val v = Widgets.createView(a, 5, info).apply { layout(0, 0, 200, 100) }; val c = v.context as WidgetContext
        val theirs = android.os.Bundle().apply { putInt("flags", 7); putBoolean("b", true); putLong("l", 1); putString("s", "x"); putInt("theirAnim", 1); putParcelable("p", Offset(0f, 0f).let { android.graphics.Point(1, 2) }) }
        val all = c.animated(theirs, "com.notes")!!; assertEquals(7, all.getInt("flags")); assertFalse(all.containsKey("theirAnim")); assertTrue(all.size() > 6)
        assertNull(a.opener.sheet) // a button may do something else
        a.opener.onPause(); assertEquals(200f, a.opener.sheet!!.from.width); assertEquals(5, a.opener.fromWidget); go(200)
        go(1500); assertNull(a.opener.sheet) // nothing came
        c.animated(null, "com.google.android.googlequicksearchbox"); a.opener.onPause(); assertNull(a.opener.sheet)
        val pi = android.app.PendingIntent.getActivity(a, 0, Intent("open"), android.app.PendingIntent.FLAG_IMMUTABLE)
        c.startIntentSender(pi.intentSender, null, 0, 0, 0, null)
        assertEquals(theirs, WidgetContext(Phone.ctx, 1).animated(theirs, "x"))    }

    @Test fun buttonsInWidgetsThatOpenNothingShowNoAnimation() {
        val o = AppOpener(); val at = androidx.compose.ui.geometry.Rect(0f, 0f, 200f, 100f)
        fun sender(n: Int) = android.app.PendingIntent.getActivity(Phone.ctx, n, Intent("do$n"), android.app.PendingIntent.FLAG_IMMUTABLE).intentSender
        fun entry(kind: String, n: Int) = Intent().putExtra("what", kind).putExtra("entry", n).putExtra("then", Intent("x").putExtra("deep", kind)).putExtra("list", intArrayOf(1))
        fun press(s: android.content.IntentSender, i: Intent?) { o.mayOpen(3, "com.todo", at, dev.an_dr.theapps.data.AppOpening.GROW, Presses.of(s, i)); o.onPause() }
        val list = sender(1)
        // ticking off an entry: away for a moment, and back
        press(list, entry("tick", 1)); assertNull(o.sheet); Phone.pass(100); o.onResume(); Phone.pass(1000); assertNull(o.sheet); assertNull(o.fromWidget)
        // from then on it is known, however long it takes, and for the other entries as well
        press(list, entry("tick", 1)); Phone.pass(600); assertNull(o.sheet); o.onResume()
        press(list, entry("tick", 2)); Phone.pass(600); assertNull(o.sheet); o.onResume()
        // an entry that opens the app: known after the first time
        press(list, entry("open", 1)); o.onStop(); assertEquals(3, o.fromWidget); o.onResume(); assertEquals(3, o.fromWidget)
        press(list, entry("open", 1)); assertNotNull(o.sheet); o.onStop(); assertNull(o.sheet); o.onResume()
        // a new button that does open something gets the animation a little later
        press(sender(2), null); assertNull(o.sheet); Phone.pass(300); assertNotNull(o.sheet); o.onStop(); o.onResume()
        // an app opened from its icon meanwhile has nothing to do with it
        press(sender(3), null); o.openedFromIcon(); Phone.pass(300); assertNull(o.sheet)
        // the screen going off long after a press says nothing about it
        val quiet = Presses.of(sender(4), null); o.mayOpen(3, "com.todo", at, dev.an_dr.theapps.data.AppOpening.GROW, quiet); Phone.pass(2000); o.onPause(); o.onStop(); assertNull(o.sheet); assertNull(Presses.opens(quiet)); o.onResume()
        // some say it themselves
        assertFalse(Presses.mayOpen(list, Intent().putExtra("ACTION_TYPE", "CALLBACK"))); assertTrue(Presses.mayOpen(list, Intent().putExtra("ACTION_TYPE", "ACTIVITY"))); assertTrue(Presses.mayOpen(list, null))
    }

    @Test fun drawerActsAsAToggle() {
        val c = drawer(); val a = c.get()
        assertTrue(MainActivity.visible)
        val t = Robolectric.buildActivity(ToggleActivity::class.java, Intent(ToggleActivity.ACTION_CLOSE)).create().get()
        assertTrue(t.isFinishing); go(1200); assertTrue(a.isFinishing)
    }

    @Test fun openingItAgainClosesItButNotRightAfterComingBack() {
        val c = drawer(); c.pause().stop(); assertFalse(MainActivity.visible)
        c.start().resume(); c.newIntent(Intent()); go(1200); assertFalse(c.get().isFinishing)
        c.newIntent(Intent()); go(1200); assertTrue(c.get().isFinishing)
    }

    @Test fun drawerPulledDownCloses() {
        val a = drawer(DrawerConfig(keepAlive = false, marginV = 0, background = BackgroundMode.BLUR)).get()
        icon("Notes").performTouchInput { down(center); for (i in 1..20) moveTo(center + Offset(0f, 45f * i), 16); up() }; go(1200)
        assertTrue(a.isFinishing)
    }

    @Test @Config(sdk = [28]) fun drawerWithoutBackground() { drawer(DrawerConfig(keepAlive = false, background = BackgroundMode.NONE)) }

    @Test fun splitScreenFromTheDrawer() {
        drawer(); icon("Notes").performTouchInput { down(center); advanceEventTime(700); move(); up() }; go()
        ui.onAllNodesWithText("Open in split screen").onLast().performClick(); go()
        assertNotNull(org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
    }

    @Test fun widgetsAddedInTheDrawerAreSaved() {
        shadowOf(Widgets.manager(Phone.ctx)).setAllowedToBindAppWidgets(true)
        Phone.offerWidget(Phone.widget("com.notes", "Traffic", 250, 40)); val c = drawer()
        ui.mainClock.autoAdvance = false
        icon("Social").performTouchInput { down(center); advanceEventTime(700); move(); up() }; go()
        ui.onAllNodesWithText("Add widget").onLast().performClick()
        go()
        ui.onAllNodes(androidx.compose.ui.test.hasSetTextAction()).onFirst().performTextReplacement("Traffic")
        until("listed") { ui.onAllNodesWithText("Traffic").fetchSemanticsNodes().size > 1 }
        ui.onAllNodesWithText("Traffic").onLast().performClick(); go()
        val ask = shadowOf(c.get()).nextStartedActivityForResult
        shadowOf(c.get()).receiveResult(ask.intent, android.app.Activity.RESULT_OK, null); go()
        assertEquals("social", CategoryStore(Phone.ctx).load().dash.single().groupId)
    }

    // ---- home screen

    @Test fun homeFillsTheDockOnceWithThePhonesOwnApps() {
        val phone = ActivityInfo().apply { packageName = "com.chat"; name = "com.chat.Dial"; applicationInfo = ApplicationInfo().apply { packageName = "com.chat" }; exported = true }
        Phone.handles(Intent(Intent.ACTION_DIAL), phone)
        home(); until("dock filled") { HomeStore.layout.seeded }
        assertEquals(listOf("com.chat/com.chat.Main"), HomeStore.layout.items.map { it.appKey }); until("icon shown") { has("Chat") }
    }

    @Test fun drawerSlidesUpOverTheHomeScreenAndLaunches() {
        val c = home(HomeLayout(seeded = true)); val a = c.get()
        assertTrue(HomeActivity.current === a && HomeActivity.visible)
        a.showDrawer(); go(1500); assertTrue(a.drawerOpen); until("apps shown") { has("Notes") }
        icon("Notes").performClick(); go(200); assertEquals("com.notes.Main", shadowOf(a).nextStartedActivity.component?.className)
        c.pause().stop(); assertFalse(a.drawerOpen); assertFalse(HomeActivity.visible)
        c.start().resume(); go(1500)
        a.showDrawer(); go(1500); icon("Clock").performClick(); go(2500); assertFalse(a.drawerOpen) // the app never opened
    }

    @Test fun turningThePhoneDoesNotRestartTheDrawer() {
        val c = drawer(); val a = c.get()
        c.configurationChange(android.content.res.Configuration(a.resources.configuration).apply { orientation = android.content.res.Configuration.ORIENTATION_LANDSCAPE; screenWidthDp = 891; screenHeightDp = 411 }); go()
        assertTrue(a === c.get()); assertFalse(a.isFinishing || a.isDestroyed)
    }

    @Test fun drawerBlursTheWallpaperOnTheHomeScreen() {
        Phone.wallpaper()
        val a = home(HomeLayout(seeded = true), DrawerConfig(keepAlive = false, marginV = 0, background = BackgroundMode.BLUR, blurRadius = 40)).get()
        fun strength(): Int {
            repeat(3) { ui.runOnUiThread { val v = a.window.decorView; val n = android.graphics.RenderNode("t").apply { setPosition(0, 0, v.width, v.height) }; v.draw(n.beginRecording()); n.endRecording() }; go(400) }
            return dev.an_dr.theapps.ui.PictureWindows.of(a.window.decorView).nodes.single().shown?.alpha ?: 0
        }
        assertEquals(0, strength()); a.showDrawer(); go(1500); assertEquals(255, strength()); a.hideDrawer(); go(1500); assertEquals(0, strength())
    }

    @Test fun turnsWithThePhoneIfAllowed() {
        val a = home(HomeLayout(seeded = true)).get(); assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, a.requestedOrientation)
        for ((o, want) in listOf("LANDSCAPE" to android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, "AUTO" to android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER, "ALWAYS" to android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR)) {
            HomeStore.set(a, HomeStore.layout.copy(orientation = dev.an_dr.theapps.data.HomeOrientation.valueOf(o))); go(); assertEquals(o, want, a.requestedOrientation)
        }
    }

    @Test fun theWaitingDrawerLeavesTheDockAlone() {
        val a = home(HomeLayout(seeded = true, items = listOf(HomeItem("n", HomeLayout.DOCK, appKey = "com.notes/com.notes.Main"))), DrawerConfig(keepAlive = false, marginV = 200)).get()
        a.showDrawer(); until("apps shown") { has("Clock") }; a.hideDrawer(); go(1500)
        val at = icon("Notes").fetchSemanticsNode().boundsInRoot.center
        ui.onAllNodes(isRoot()).onFirst().performTouchInput { click(at) }; go(300)
        assertEquals("com.notes.Main", shadowOf(a).nextStartedActivity?.component?.className)
    }

    @Test fun drawerShowsFromTheFirstPixelsAndStartsOverNextTime() {
        val a = home(HomeLayout(seeded = true), DrawerConfig(keepAlive = false, marginV = 200)).get()
        a.showDrawer(); until("apps shown") { has("Notes") }; a.hideDrawer(); go(1500)
        val screen = Phone.ctx.resources.displayMetrics.heightPixels
        val root = ui.onAllNodes(isRoot()).onFirst(); val x = 400f; val y = screen * 0.8f
        root.performTouchInput { down(Offset(x, y)); for (i in 1..10) moveTo(Offset(x, y - 12f * i), 16) }; until("drawer coming up") { has("Notes") }
        assertTrue("the panel is still hidden", icon("Notes").fetchSemanticsNode().positionInRoot.y < screen + 200)
        root.performTouchInput { for (i in 1..10) moveTo(Offset(x, y - 120f - 80f * i), 16); up() }; go(1500); assertTrue(a.drawerOpen)
        icon("Social").performClick(); go(); assertTrue(has("Chat"))
        a.hideDrawer(); go(1500); a.showDrawer(); go(1500); assertTrue(has("Notes"))
    }

    @Test fun toggleAndAppIconUseTheHomeScreensDrawer() {
        val a = home(HomeLayout(seeded = true)).get()
        fun toggle(action: String) { Robolectric.buildActivity(ToggleActivity::class.java, Intent(action)).create(); go(1200) }
        toggle(ToggleActivity.ACTION_TOGGLE); assertTrue(a.drawerOpen); toggle(ToggleActivity.ACTION_TOGGLE); assertFalse(a.drawerOpen)
        toggle(ToggleActivity.ACTION_OPEN); assertTrue(a.drawerOpen); toggle(ToggleActivity.ACTION_CLOSE); assertFalse(a.drawerOpen)
        assertTrue(Robolectric.buildActivity(MainActivity::class.java).create().get().isFinishing); go(1200); assertTrue(a.drawerOpen)
    }

    @Test fun homeScreenOpensAllSettings() {
        home(HomeLayout(seeded = true)); val free = Offset(400f, 700f)
        ui.onAllNodes(isRoot()).onFirst().performTouchInput { down(free); advanceEventTime(700); move(); up() }; go()
        ui.onAllNodesWithText("Settings").onLast().performClick(); go()
        assertTrue(ui.onAllNodesWithText("Panel & background").fetchSemanticsNodes().isNotEmpty()); ui.onAllNodesWithText("Grid & dock").onLast().performClick(); go()
        ui.onAllNodesWithText("Lock layout").onLast().performClick(); go(300); assertTrue(HomeStore.layout.locked)
        icon("Back").performClick(); go(); icon("Back").performClick(); go(); assertTrue(ui.onAllNodesWithText("Grid & dock").fetchSemanticsNodes().isEmpty())
    }

    @Test fun homeButton() {
        val c = home(HomeLayout(seeded = true)); val a = c.get(); val press = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        c.newIntent(Intent()); c.newIntent(press); go()
        a.showDrawer(); go(1500); c.newIntent(press); go(1500); assertFalse(a.drawerOpen)
        a.showDrawer(); go(1500); c.pause().stop().start().resume(); c.newIntent(press); assertFalse(a.drawerOpen)
    }

    @Test fun swipingHomeTellsAndroidWhereTheIconIs() {
        val answers = mutableListOf<android.graphics.RectF?>(); var done: android.os.Message? = null
        val hears = android.os.Messenger(android.os.Handler(android.os.Looper.getMainLooper()) { m -> @Suppress("DEPRECATION") run { answers += m.data.getParcelable("gesture_nav_contract_icon_position"); done = m.data.getParcelable("gesture_nav_contract_finish_callback") }; true })
        fun press(pkg: String, call: android.os.Message = android.os.Message.obtain().apply { replyTo = hears }) = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).putExtra("gesture_nav_contract_v1", android.os.Bundle().apply {
            putParcelable(Intent.EXTRA_COMPONENT_NAME, android.content.ComponentName(pkg, "$pkg.Main")); putParcelable(Intent.EXTRA_USER, android.os.Process.myUserHandle()); putParcelable("android.intent.extra.REMOTE_CALLBACK", call)
        })
        val c = home(HomeLayout(seeded = true, items = listOf(HomeItem("n", x = 1, y = 1, appKey = "com.notes/com.notes.Main")))); until("apps shown") { has("Notes") }; go()
        fun back(i: Intent) { c.pause().stop().newIntent(i).start().resume(); go() }
        back(press("com.notes")); shadowOf(android.os.Looper.getMainLooper()).idle(); val first = answers.first()!!; assertTrue(answers.all { it == first }); assertTrue(icon("Notes").fetchSemanticsNode().boundsInRoot.contains(Offset(first.centerX(), first.centerY()))); val n = answers.size
        c.get().onUserInteraction(); done?.let { it.replyTo.send(it) }; go(100)
        back(press("com.other")); back(press("com.notes", android.os.Message.obtain())); back(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); assertEquals(n, answers.size)
    }

    @Test fun realIconStaysHiddenUntilTheFlyingOneHasLanded() {
        val a = home(HomeLayout(seeded = true)).get(); var landed = 0; val icon = ClosingIcon(a) { landed++ }; val done = mutableListOf<android.os.Message>()
        val hears = android.os.Messenger(android.os.Handler(android.os.Looper.getMainLooper()) { m -> @Suppress("DEPRECATION") m.data.getParcelable<android.os.Message>("gesture_nav_contract_finish_callback")?.let { done += it }; true })
        fun start() = icon.start(GestureHome.from(Intent().putExtra("gesture_nav_contract_v1", android.os.Bundle().apply {
            putParcelable(Intent.EXTRA_COMPONENT_NAME, android.content.ComponentName("a", "b")); putParcelable(Intent.EXTRA_USER, android.os.Process.myUserHandle())
            putParcelable("android.intent.extra.REMOTE_CALLBACK", android.os.Message.obtain().apply { replyTo = hears })
        }))!!, Landing(androidx.compose.ui.geometry.Rect(10f, 10f, 60f, 60f), android.graphics.Bitmap.createBitmap(5, 5, android.graphics.Bitmap.Config.ARGB_8888)))
        fun report(m: android.os.Message) { m.replyTo.send(android.os.Message.obtain().apply { copyFrom(m) }); go(100) }
        start(); go(300); assertEquals(0, landed); val first = done.first()
        done.clear(); start(); go(100); assertEquals(0, landed)
        report(first); assertEquals(0, landed) // about the one before
        report(done.first()); assertEquals(1, landed)
        start(); go(3000); assertEquals(2, landed) // Android never answered
    }

    @Test fun otherAppsCanAskToAddAShortcut() {
        val site = android.content.pm.ShortcutInfo.Builder(Phone.ctx, "site").setShortLabel("My site").setIntent(Intent(Intent.ACTION_VIEW)).build()
        fun request(accepted: Boolean): android.os.Parcelable {
            val asker = Class.forName("android.content.pm.IPinItemRequest")
            val answers = java.lang.reflect.Proxy.newProxyInstance(asker.classLoader, arrayOf(asker)) { _, m, _ -> when (m.name) { "isValid" -> true; "accept" -> accepted; "getShortcutInfo" -> site; else -> null } }
            return android.content.pm.LauncherApps.PinItemRequest::class.java.getDeclaredConstructor(asker, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }.newInstance(answers, android.content.pm.LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT)
        }
        fun ask(accepted: Boolean, button: String) {
            val a = Robolectric.buildActivity(PinActivity::class.java, Intent("android.content.pm.action.CONFIRM_PIN_SHORTCUT").putExtra(android.content.pm.LauncherApps.EXTRA_PIN_ITEM_REQUEST, request(accepted))).setup().also { running += it; go() }.get()
            assertTrue(ui.onAllNodesWithText("My site").fetchSemanticsNodes().isNotEmpty())
            ui.onAllNodesWithText(button).onLast().performClick(); go(300); assertTrue(a.isFinishing)
        }
        ask(true, "Cancel"); ask(false, "Add to home screen"); assertTrue(HomeStore.layout.items.isEmpty())
        ask(true, "Add to home screen"); ask(true, "Add to home screen") // only once
        assertEquals("${Phone.ctx.packageName}/#site", HomeStore.layout.items.single().appKey); assertEquals("My site", Shortcuts.entries.single().label)
        assertNotNull(Shortcuts.entries.single().badge)
    }

    @Test fun appsAreDraggedOutOfTheDrawer() {
        val a = home(HomeLayout(seeded = true)).get(); a.showDrawer(); go(1500); until("apps shown") { has("Notes") }
        icon("Notes").performTouchInput { down(center); advanceEventTime(700); move() }; go(100)
        icon("Notes").performTouchInput { for (i in 1..12) moveTo(center + Offset(8f * i, 40f * i), 16) }; go(600)
        icon("Notes").performTouchInput { up() }; go(1500)
        assertEquals(listOf("com.notes/com.notes.Main"), HomeStore.layout.items.map { it.appKey }); assertFalse(a.drawerOpen)
    }

    @Test fun widgetsOfAnAppGoToTheHomeScreen() {
        shadowOf(Widgets.manager(Phone.ctx)).setAllowedToBindAppWidgets(true)
        Phone.offerWidget(Phone.widget("com.notes", "List", 250, 40))
        fun add(on: android.app.Activity) { icon("Notes").performTouchInput { down(center); advanceEventTime(700); move(); up() }; go(); ui.onAllNodesWithText("Add widget to home screen").onLast().performClick(); go(); ui.onAllNodesWithText("List").onLast().performClick(); go()
            shadowOf(on).run { receiveResult(nextStartedActivityForResult.intent, android.app.Activity.RESULT_OK, null) }; go(1500) }
        val h = home(HomeLayout(seeded = true)); val a = h.get(); a.showDrawer(); go(1500); until("apps shown") { has("Notes") }
        add(a); assertFalse(a.drawerOpen); assertEquals(4 to 1, HomeStore.layout.items.single().let { it.w to it.h })
        h.pause().stop(); add(drawer().get()); assertEquals(2, HomeStore.layout.items.size)
    }

    @Test fun otherAppsCanAskToAddTheirWidget() {
        val ask = Intent("android.content.pm.action.CONFIRM_PIN_APPWIDGET").setPackage(Phone.ctx.packageName)
        assertEquals("dev.an_dr.theapps.PinActivity", Phone.ctx.packageManager.resolveActivity(ask, 0)?.activityInfo?.name)
        assertTrue(Robolectric.buildActivity(PinActivity::class.java, ask).create().get().isFinishing) // nothing asked for
        val info = Phone.widget("com.notes", "List", setup = true, cells = 2 to 2)
        // what Android hands over can't be made by apps, so this goes through its hidden constructor
        fun request(accepted: Boolean): android.os.Parcelable {
            val asker = Class.forName("android.content.pm.IPinItemRequest")
            val answers = java.lang.reflect.Proxy.newProxyInstance(asker.classLoader, arrayOf(asker)) { _, m, _ ->
                when (m.name) { "isValid" -> true; "accept" -> accepted; "getAppWidgetProviderInfo" -> info; else -> null }
            }
            return android.content.pm.LauncherApps.PinItemRequest::class.java.getDeclaredConstructor(asker, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }.newInstance(answers, android.content.pm.LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET)
        }
        fun open(accepted: Boolean) = Robolectric.buildActivity(PinActivity::class.java, Intent(ask).putExtra(android.content.pm.LauncherApps.EXTRA_PIN_ITEM_REQUEST, request(accepted))).setup().also { running += it; go() }.get()
        fun add(a: PinActivity) {
            ui.onAllNodesWithText("Add to home screen").onLast().performClick(); go()
            shadowOf(a).run { receiveResult(nextStartedActivityForResult.intent, android.app.Activity.RESULT_OK, null) }; go(300); assertTrue(a.isFinishing)
        }
        open(true).let { ui.onAllNodesWithText("Cancel").onLast().performClick(); go(300); assertTrue(it.isFinishing) }; assertTrue(HomeStore.layout.items.isEmpty())
        add(open(false)); assertTrue(HomeStore.layout.items.isEmpty())
        add(open(true)); assertEquals(2 to 2, HomeStore.layout.items.single().let { it.w to it.h })
    }

    @Test fun foldersAndTheirAppsAreDraggedOutOfTheDrawer() {
        val apps = listOf("com.notes/com.notes.Main", "com.clock/com.clock.Main")
        val trip = dev.an_dr.theapps.data.FolderDef("f", "Trip", "all", apps)
        val a = home(HomeLayout(seeded = true), DrawerConfig(keepAlive = false, marginV = 0, folders = listOf(trip))).get()
        fun drawer() { a.showDrawer(); go(1500); until("folder shown") { ui.onAllNodesWithText("Trip").fetchSemanticsNodes().isNotEmpty() } }
        fun out(n: () -> androidx.compose.ui.test.SemanticsNodeInteraction, by: Float) {
            n().performTouchInput { down(center); advanceEventTime(700); move() }; go(100)
            n().performTouchInput { for (i in 1..12) moveTo(center + Offset(8f * i, by * i), 16) }; go(600)
            n().performTouchInput { up() }; go(1500)
        }
        drawer(); out({ ui.onAllNodesWithText("Trip").onLast() }, 40f)
        assertEquals("Trip" to apps, HomeStore.layout.items.single().let { it.folderName to it.folderApps }); assertFalse(a.drawerOpen)
        drawer(); ui.onAllNodesWithText("Trip").onLast().performClick(); go(); out({ ui.onAllNodesWithContentDescription("Notes").onLast() }, 70f)
        assertEquals(2, HomeStore.layout.items.size); assertEquals(apps[0], HomeStore.layout.items.last().appKey); assertFalse(a.drawerOpen)
        assertEquals(listOf(trip), CategoryStore(Phone.ctx).load().folders) // the drawer keeps its own
    }

    @Test fun favouritesAreDraggedOutOfTheDrawerToo() {
        val dash = listOf(dev.an_dr.theapps.data.DashItem("a", "all", appKey = "com.notes/com.notes.Main"))
        val a = home(HomeLayout(seeded = true), DrawerConfig(keepAlive = false, marginV = 0, dash = dash)).get(); a.showDrawer(); go(1500); until("apps shown") { has("Notes") }
        icon("Notes").performTouchInput { down(center); advanceEventTime(700); move() }; go(100)
        icon("Notes").performTouchInput { for (i in 1..12) moveTo(center + Offset(8f * i, 60f * i), 16) }; go(600)
        icon("Notes").performTouchInput { up() }; go(1500)
        assertEquals(listOf("com.notes/com.notes.Main"), HomeStore.layout.items.map { it.appKey }); assertFalse(a.drawerOpen)
        assertEquals(dash, CategoryStore(Phone.ctx).load().dash) // the drawer keeps its own
    }

    @Test fun launchesFromTheHomeScreenWithBlur() {
        val a = home(HomeLayout(seeded = true, items = listOf(HomeItem("m", appKey = "com.notes/com.notes.Main"))), DrawerConfig(keepAlive = false, background = BackgroundMode.BLUR, customLabels = mapOf("com.notes/com.notes.Main" to "Atlas"))).get()
        until("icon shown") { has("Atlas") }
        val at = icon("Atlas").fetchSemanticsNode().boundsInRoot.center
        ui.onAllNodes(isRoot()).onFirst().performTouchInput { click(at) }; go(300)
        assertEquals("com.notes.Main", shadowOf(a).nextStartedActivity.component?.className)
        a.showDrawer(); go(1500); a.hideDrawer(); go(1500)
    }

    @Test fun homeScreenTurnsItselfOffAfterRepeatedCrashes() {
        repeat(3) { HomeRole.guardStart(Phone.ctx) }
        val a = Robolectric.buildActivity(HomeActivity::class.java).create().get()
        assertTrue(a.isFinishing); assertFalse(HomeRole.isEnabled(Phone.ctx))
    }

    /**
     * What each frame costs while a finger moves something: positions noted down, and how often anything had to be
     * composed again. Both should be next to nothing: the phone has 8 ms per frame.
     */
    @Test fun movingCostsNothing() {
        val keys = listOf("Maps", "Notes", "Music", "Clock").map { "com.${it.lowercase()}/com.${it.lowercase()}.Main" }
        val items = (0..2).flatMap { p -> (0..15).map { HomeItem("$p-$it", page = p, x = it % 4, y = it / 4, appKey = keys[it % 4]) } }
        val a = home(HomeLayout(seeded = true, items = items)).get(); go(3000)
        val recomposer = (a.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as android.view.ViewGroup).getChildAt(0).findViewTreeCompositionContext() as? androidx.compose.runtime.Recomposer
        val root = ui.onAllNodes(isRoot())[0]; ui.mainClock.autoAdvance = false
        fun cost(from: Offset, step: Offset): Pair<Int, Long> {
            var notes = 0; val kinds = HashMap<String, Int>(); val stop = androidx.compose.runtime.snapshots.Snapshot.registerApplyObserver { s, _ -> notes += s.size; s.forEach { kinds.merge(it.toString().substringBefore("@").take(90), 1, Int::plus) } }
            root.performTouchInput { down(from); moveBy(step); moveBy(step) }; go(50); notes = 0; kinds.clear(); val before = recomposer?.changeCount ?: 0
            repeat(20) { root.performTouchInput { moveBy(step) }; go(16) }
            val all = notes / 20 to (recomposer?.changeCount ?: 0) - before; stop.dispose(); System.err.println("PERF kinds $kinds"); root.performTouchInput { up() }; go(1500); return all
        }
        val size = root.fetchSemanticsNode().boundsInRoot; val low = Offset(size.width * 0.9f, size.height * 0.8f)
        val pages = cost(low, Offset(-size.width / 32, 0f)); val drawer = cost(low, Offset(0f, -size.height / 40)); val known = recomposer != null
        System.err.println("PERF recomposer=$known pages: ${pages.first} states a frame, ${pages.second} compositions in 20; drawer: ${drawer.first} states, ${drawer.second} compositions")
        assertTrue("$known pages $pages, drawer $drawer", known && pages.first <= 4 && pages.second <= 1 && drawer.first <= 4 && drawer.second <= 1)
    }

    @Test fun smoothnessIsMeasuredOnRequest() {
        val w = Smoothness.What.DRAWER; Smoothness.turn(false); Smoothness.note(w, 1f, 1f, 1f, 8f); assertTrue(Smoothness.results.isEmpty())
        val c = home(HomeLayout(seeded = true)); ui.runOnUiThread { Smoothness.turn(true) }; go()
        Smoothness.note(w, 2f, 4f, 7f, 8f); Smoothness.note(w, 4f, 8f, 20f, 8f); Smoothness.note(null, 9f, 9f, 9f, 8f)
        assertEquals("2 frames, 50% late\nApp 3.0 ms, graphics 6.0 ms, slowest 20 ms", Smoothness.results[w].toString()); assertEquals("Nothing measured yet", Smoothness.Result().toString())
        c.pause(); c.resume(); go(); ui.runOnUiThread { Smoothness.turn(false) }; go()
    }

    @Test @Config(sdk = [28]) fun homeScreenOnOlderAndroid() { home(HomeLayout(seeded = true)); assertTrue(HomeActivity.visible) }
}
