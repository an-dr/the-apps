package me.agramakov.theapps

import android.app.Activity
import android.app.AppOpsManager
import android.app.Application
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.ShortcutManager
import android.os.Process
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.agramakov.theapps.data.AppRepository
import me.agramakov.theapps.data.CategoryStore
import me.agramakov.theapps.data.DrawerConfig
import me.agramakov.theapps.data.HomeItem
import me.agramakov.theapps.data.HomeLayout
import me.agramakov.theapps.data.HomeStore
import me.agramakov.theapps.data.SplitMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The parts that talk to Android rather than draw. */
@RunWith(AndroidJUnit4::class)
class SystemTest {
    @Before fun start() { Phone.reset(); Phone.install("com.maps", "Maps") }
    private val ctx get() = Phone.ctx
    private val activity by lazy { Robolectric.buildActivity(Activity::class.java).setup().get() }
    private val maps = Phone.entry("Maps")

    // ---- home role

    @Test fun homeScreenCanBeSwitchedOnAndOff() {
        assertFalse(HomeRole.isEnabled(ctx))
        HomeRole.setEnabled(ctx, true); assertTrue(HomeRole.isEnabled(ctx))
        HomeRole.setEnabled(ctx, false); assertFalse(HomeRole.isEnabled(ctx))
        assertFalse(HomeRole.isDefault(ctx))
        HomeRole.openSystemChoice(ctx)
        assertEquals(android.provider.Settings.ACTION_HOME_SETTINGS, Phone.nextActivity()?.action)
        HomeRole.requestIntent(ctx)
    }

    @Test @Config(sdk = [28]) fun noHomeRoleBeforeAndroid10() = assertNull(HomeRole.requestIntent(ctx))

    @Test fun crashingHomeScreenSwitchesItselfOff() {
        HomeRole.setEnabled(ctx, true)
        repeat(3) { assertTrue(HomeRole.guardStart(ctx)) }
        assertFalse(HomeRole.guardStart(ctx))
        assertFalse(HomeRole.isEnabled(ctx))
        assertTrue(HomeRole.guardStart(ctx))
        HomeRole.startedFine(ctx)
    }

    // ---- launching

    @Test fun launchesTheChosenActivity() {
        activity.launchEntry(maps, Rect(0f, 0f, 50f, 50f))
        assertEquals("com.maps.Main", Phone.nextActivity()?.component?.className)
        activity.launchEntry(maps, null)
        assertEquals("com.maps.Main", Phone.nextActivity()?.component?.className)
    }

    @Test fun missingAppDoesNotCrash() {
        shadowOf(ctx as Application).checkActivities(true)
        activity.launchEntry(Phone.entry("Gone"), null)
    }

    @Test fun workAppsOpenInTheirProfile() {
        Phone.addWorkProfile(); Phone.installWork("com.maps", "Maps")
        activity.launchEntry(maps.copy(work = Phone.workUser), null)
        assertNull("opened the personal copy", Phone.nextActivity())
    }

    // ---- split screen

    @Test fun adjacentSplit() {
        var closed = false
        assertNull(SplitScreen.open(activity, maps, SplitMethod.ADJACENT) { closed = true })
        assertTrue(closed)
        assertTrue(Phone.nextActivity()!!.flags and Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT != 0)
    }

    private fun allowUsage() = shadowOf(ctx.getSystemService(AppOpsManager::class.java))
        .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName, AppOpsManager.MODE_ALLOWED)

    @Test fun reopenPreviousNeedsAccessAndAPreviousApp() {
        shadowOf(ctx.getSystemService(AppOpsManager::class.java)).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName, AppOpsManager.MODE_IGNORED)
        assertTrue(SplitScreen.open(activity, maps, SplitMethod.REOPEN_PREVIOUS) {}!!.contains("Usage access"))
        allowUsage()
        assertTrue(SplitScreen.open(activity, maps, SplitMethod.REOPEN_PREVIOUS) {}!!.contains("no previous app"))
        val now = System.currentTimeMillis()
        val stats = shadowOf(ctx.getSystemService(UsageStatsManager::class.java))
        stats.addEvent("com.gone", now - 60_000, UsageEvents.Event.ACTIVITY_RESUMED)
        assertTrue(SplitScreen.open(activity, maps, SplitMethod.REOPEN_PREVIOUS) {}!!.contains("can't reopen"))
        Phone.install("com.chat", "Chat")
        stats.addEvent("com.chat", now - 30_000, UsageEvents.Event.ACTIVITY_RESUMED)
        stats.addEvent(ctx.packageName, now - 1000, UsageEvents.Event.ACTIVITY_RESUMED)
        var closed = false
        assertNull(SplitScreen.open(activity, maps, SplitMethod.REOPEN_PREVIOUS) { closed = true })
        assertEquals("com.chat", Phone.nextActivity()?.component?.packageName)
        Phone.pass(500)
        assertEquals("com.maps", Phone.nextActivity()?.component?.packageName)
        assertTrue(closed)
    }

    @Test fun systemSplitNeedsTheAccessibilityService() {
        assertTrue(SplitScreen.open(activity, maps, SplitMethod.ACCESSIBILITY) {}!!.contains("Accessibility"))
        val svc = Robolectric.buildService(SplitService::class.java).create().get()
        SplitService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(svc)
        svc.onAccessibilityEvent(null); svc.onInterrupt()
        assertTrue(SplitScreen.accessibilityOn())
        assertNull(SplitScreen.open(activity, maps, SplitMethod.ACCESSIBILITY) {})
        Phone.pass(1200)
        assertEquals("com.maps", Phone.nextActivity()?.component?.packageName)
        svc.onUnbind(null)
        assertFalse(SplitScreen.accessibilityOn())
    }

    // ---- entry points

    @Test fun toggleOpensTheDrawer() {
        val a = Robolectric.buildActivity(ToggleActivity::class.java, Intent(ToggleActivity.ACTION_TOGGLE)).create().get()
        assertEquals(MainActivity::class.java.name, shadowOf(a).nextStartedActivity.component?.className)
        assertTrue(a.isFinishing)
        val close = Robolectric.buildActivity(ToggleActivity::class.java, Intent(ToggleActivity.ACTION_CLOSE)).create().get()
        assertNull(shadowOf(close).nextStartedActivity)
        val open = Robolectric.buildActivity(ToggleActivity::class.java, Intent(ToggleActivity.ACTION_OPEN)).create().get()
        assertNotNull(shadowOf(open).nextStartedActivity)
    }

    @Test fun offersAShortcutThatToggles() {
        ctx.getSystemService(ShortcutManager::class.java)
        val a = Robolectric.buildActivity(ToggleActivity::class.java, Intent(Intent.ACTION_CREATE_SHORTCUT)).create().get()
        assertEquals(Activity.RESULT_OK, shadowOf(a).resultCode)
        @Suppress("DEPRECATION")
        assertEquals(ToggleActivity.ACTION_TOGGLE, shadowOf(a).resultIntent.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)?.action)
    }

    @Test fun quickSettingsTileOpensTheDrawer() {
        val tile = Robolectric.buildService(DrawerTileService::class.java).create().get()
        val system = org.mockito.Mockito.mock(Class.forName("android.service.quicksettings.IQSService"))
        org.robolectric.util.ReflectionHelpers.setField(android.service.quicksettings.TileService::class.java, tile, "mService", system)
        tile.onClick()
        assertEquals("startActivity", org.mockito.Mockito.mockingDetails(system).invocations.first().method.name)
    }

    @Test @Config(sdk = [33]) fun quickSettingsTileOpensTheDrawerBeforeAndroid14() {
        Robolectric.buildService(DrawerTileService::class.java).create().get().onClick()
    }

    @Test fun keepAliveFollowsTheSetting() {
        CategoryStore(ctx).save(DrawerConfig(keepAlive = false))
        BootReceiver().onReceive(ctx, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertNull(shadowOf(ctx as Application).nextStartedService)
        CategoryStore(ctx).save(DrawerConfig(keepAlive = true))
        BootReceiver().onReceive(ctx, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertNotNull(shadowOf(ctx as Application).nextStartedService)
        val c = Robolectric.buildService(KeepAliveService::class.java).create().startCommand(0, 1)
        assertEquals("The Apps is ready", shadowOf(shadowOf(c.get()).lastForegroundNotification).contentTitle)
        assertNull(c.get().onBind(null))
        Phone.until("apps loaded") { AppRepository.isCached() }
        c.destroy()
    }

    private fun AppRepository.isCached() = apps.value != null

    @Test @Config(sdk = [33]) fun keepAliveWorksBeforeAndroid14() {
        assertNotNull(shadowOf(Robolectric.buildService(KeepAliveService::class.java).create().get()).lastForegroundNotification)
    }

    @Test fun notificationsFallBackToTheAccessibilityService() {
        val svc = Robolectric.buildService(SplitService::class.java).create().get()
        SplitService.instance = svc
        val viaStatusBar = ctx.getSystemService("statusbar") != null
        openNotifications(ctx)
        assertEquals(!viaStatusBar, shadowOf(svc).globalActionsPerformed.contains(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS))
    }

    // ---- app changes

    @Test fun installsAndRemovalsReachTheListAndTheHomeScreen() {
        AppWatcher.start(ctx); AppWatcher.start(ctx)
        HomeStore.set(ctx, HomeLayout(items = listOf(HomeItem("a", appKey = "com.maps/com.maps.Main"), HomeItem("b", x = 1, appKey = "com.maps/com.maps.Main@work"))))
        val la = shadowOf(ctx.getSystemService(android.content.pm.LauncherApps::class.java))
        la.notifyPackageAdded("com.maps")
        Phone.pass(700)
        Phone.until("list reloaded") { AppRepository.apps.value?.any { it.label == "Maps" } == true }
        la.notifyPackageRemoved("com.maps")
        Phone.pass(700)
        assertEquals(listOf("b"), HomeStore.layout.items.map { it.id })
        ctx.sendBroadcast(Intent(Intent.ACTION_MANAGED_PROFILE_REMOVED))
        Phone.pass(700)
        assertTrue(HomeStore.layout.items.isEmpty())
    }

    @Test fun shortcutsAreReadFromAndroidAndGivenBack() {
        val la = shadowOf(ctx.getSystemService(android.content.pm.LauncherApps::class.java))
        for (id in listOf("chat", "other")) la.addDynamicShortcut(android.content.pm.ShortcutInfo.Builder(ctx, id).setShortLabel(id).setIntent(Intent(Intent.ACTION_VIEW)).build())
        la.setHasShortcutHostPermission(true)
        Shortcuts.refresh(ctx); assertTrue(Shortcuts.entries.isEmpty()) // none on the home screen
        HomeStore.set(ctx, HomeLayout(items = listOf(HomeItem("a", appKey = "${ctx.packageName}/#chat"), HomeItem("b", x = 1, appKey = "com.maps/#x@work"))))
        Shortcuts.refreshMissing(ctx); assertEquals(listOf("chat"), Shortcuts.entries.map { it.shortcut })
        HomeStore.set(ctx, HomeLayout()); assertTrue(HomeStore.layout.items.isEmpty())
    }

    @Test fun appsAndShortcutsOpenInEveryStyle() {
        Phone.installSome()
        val a = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get(); val from = androidx.compose.ui.geometry.Rect(10f, 10f, 60f, 60f)
        for (style in me.agramakov.theapps.data.AppOpening.entries) for (r in listOf(from, null)) {
            a.launchEntry(Phone.entry("Maps"), r, style); assertEquals("com.maps", shadowOf(a).nextStartedActivity.component?.packageName)
        }
        a.launchEntry(Phone.entry("Maps").copy(activityName = "#gone"), from); assertNull(shadowOf(a).nextStartedActivity)
        assertEquals(me.agramakov.theapps.data.AppOpening.SYSTEM, DrawerConfig(inAppAnimations = false).opening)
    }

    @Test fun appsStartInTheirOwnColour() {
        Phone.install("com.maps", "Maps")
        assertEquals(1f, StartColours.plain(ctx).alpha)
        assertNull(StartColours.of(ctx, android.content.ComponentName("com.none", "")))
        // our own theme is see-through, so it has none to offer
        assertNull(StartColours.of(ctx, android.content.ComponentName(ctx, MainActivity::class.java)))
    }

    @Test fun workProfileCanBePaused() {
        assertNull(WorkProfile.user(ctx))
        Phone.addWorkProfile()
        assertEquals(Phone.workUser, WorkProfile.user(ctx))
        assertFalse(WorkProfile.isPaused(ctx, Phone.workUser))
        WorkProfile.setPaused(ctx, Phone.workUser, true)
        assertTrue(WorkProfile.isPaused(ctx, Phone.workUser))
        assertFalse(WorkProfile.canPause(ctx)) // not the home app
    }

    // ---- widgets

    private fun adder(): Pair<WidgetAdder, Activity> = activity.let { WidgetAdder(it) to it }

    @Test fun asksBeforeAddingAndThenShowsItsSetup() {
        shadowOf(Widgets.manager(ctx)).setAllowedToBindAppWidgets(false)
        val (adder, a) = adder()
        var added = -1
        val w = Phone.widget("com.maps", "Traffic", setup = true)
        adder.start(w) { added = it }
        val ask = shadowOf(a).nextStartedActivityForResult
        assertEquals(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND, ask.intent.action)
        adder.onResult(ask.requestCode, Activity.RESULT_OK)
        adder.onResult(7102, Activity.RESULT_OK)
        assertTrue(added >= 0)
        added = -1
        adder.start(w) { added = it }
        adder.onResult(7101, Activity.RESULT_CANCELED)
        adder.onResult(7102, Activity.RESULT_CANCELED)
        assertEquals(-1, added)
    }

    @Test fun widgetSizesInCells() {
        assertEquals(3 to 2, Phone.widget("p", "W", cells = 3 to 2).let { WidgetAdder.columns(it, 4) to WidgetAdder.rows(it, 4) })
        assertEquals(2 to 1, Phone.widget("p", "W", 110, 40).let { WidgetAdder.columns(it, 4) to WidgetAdder.rows(it, 4) })
        assertEquals(4, WidgetAdder.columns(Phone.widget("p", "W", 900), 4))
    }

    @Test fun widgetsUpdateWhileAnythingShowsThem() {
        val other = Activity::class.java.let { Robolectric.buildActivity(it).setup().get() }
        Widgets.startListening(activity); Widgets.startListening(other)
        Widgets.stopListening(activity); Widgets.stopListening(other)
    }

    @Test fun dragToHomeNeedsTheHomeScreenBehind() {
        assertFalse(HomeDrag.possible)
        HomeDrag.move(Offset.Zero); HomeDrag.end(HomeDrag.Phase.DROPPED); assertNull(HomeDrag.state)
        HomeDrag.state = HomeDrag.State("a", Offset.Zero)
        HomeDrag.move(Offset(5f, 5f)); HomeDrag.end(HomeDrag.Phase.DROPPED)
        assertEquals(HomeDrag.State("a", Offset(5f, 5f), HomeDrag.Phase.DROPPED), HomeDrag.state)
    }
}
