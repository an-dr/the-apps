package dev.an_dr.theapps

import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ViewRootForTest
import androidx.test.core.app.ApplicationProvider
import dev.an_dr.theapps.data.AppEntry
import dev.an_dr.theapps.data.AppRepository
import dev.an_dr.theapps.data.CategoryStore
import dev.an_dr.theapps.data.HomeLayout
import dev.an_dr.theapps.data.HomeStore
import kotlinx.coroutines.flow.MutableStateFlow
import org.mockito.Mockito
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers
import java.io.File

/** The simulated phone: what is installed on it, and a clean start for every test. */
object Phone {
    val ctx: Context get() = ApplicationProvider.getApplicationContext()
    val workUser: UserHandle = UserHandle.getUserHandleForUid(10 * 100_000)

    /** Rotates the display, in quarter turns. */
    @Suppress("DEPRECATION")
    fun turn(rotation: Int) = org.robolectric.Shadows.shadowOf((ctx.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay).setRotation(rotation)

    /** The app may read the wallpaper: 200 x 400, the left half red and the right one green. */
    fun wallpaper() {
        val w = Bitmap.createBitmap(200, 400, Bitmap.Config.ARGB_8888); for (x in 0 until 200) for (y in 0 until 400) w.setPixel(x, y, if (x < 100) Color.RED else Color.GREEN)
        PictureBlur.readers = listOf(object : WallpaperReader {
            override val title = "Fake"; override fun allowed(ctx: android.content.Context) = true
            override fun read(ctx: android.content.Context, to: java.io.File, sizes: List<android.graphics.Point>): List<android.graphics.Rect?> { to.outputStream().use { w.compress(Bitmap.CompressFormat.PNG, 100, it) }; return listOf(null, null) }
        })
        PictureBlur.refresh(ctx); for (i in 1..50) if (!PictureBlur.on) shadowOf(Looper.getMainLooper()).idle()
        check(PictureBlur.on)
    }

    /** A phone with a private space. Unlocking works at once unless [asks]. */
    class Private(var apps: List<AppEntry> = emptyList(), var locked: Boolean = true, var hidden: Boolean = false, var exists: Boolean = true, var asks: Boolean = false) : PrivatePhone {
        val user: UserHandle = UserHandle.getUserHandleForUid(11 * 100_000)
        var reads = 0; var wanted: Boolean? = null; var broken = false
        private fun sender(name: String) = android.app.PendingIntent.getActivity(ctx, 0, Intent(name), android.app.PendingIntent.FLAG_IMMUTABLE).intentSender
        override fun user(ctx: Context) = user.takeIf { exists }
        override fun locked(ctx: Context, user: UserHandle) = locked
        override fun hidden(ctx: Context, user: UserHandle) = hidden
        override fun lock(ctx: Context, user: UserHandle, locked: Boolean) { check(!broken); wanted = locked; if (!asks || locked) set(locked) }
        fun set(to: Boolean) { locked = to; ctx.sendBroadcast(Intent(if (to) "android.intent.action.PROFILE_UNAVAILABLE" else "android.intent.action.PROFILE_AVAILABLE")) }
        override fun apps(ctx: Context, user: UserHandle): List<AppEntry> { reads++; return apps }
        override fun settings(ctx: Context) = if (broken) null else sender("private.settings")
        override fun store(ctx: Context, user: UserHandle) = if (broken) null else sender("private.store")
    }

    fun privateSpace(vararg labels: String) = Private(labels.map { entry(it).copy(work = UserHandle.getUserHandleForUid(11 * 100_000)) }).also {
        PrivateSpace.phone = it; AppWatcher.start(ctx); PrivateSpace.refresh(ctx); pass(50)
    }

    /** The Apps is the phone's home app. */
    fun beHome() = handles(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), ActivityInfo().apply {
        packageName = ctx.packageName; name = HomeActivity::class.java.name; applicationInfo = ctx.applicationInfo
    })

    /** The app keeps its state in singletons for the life of the process; each test must start with a new one. */
    fun reset() {
        turn(0)
        PrivateSpace.phone = PrivateSpace.phoneOf(); PrivateSpace.state = null
        ReflectionHelpers.setStaticField(dev.an_dr.theapps.data.StyleStore::class.java, "loaded", false)
        ReflectionHelpers.callInstanceMethod<Any>(dev.an_dr.theapps.data.StyleStore, "setBook", ReflectionHelpers.ClassParameter.from(dev.an_dr.theapps.data.StyleBook::class.java, dev.an_dr.theapps.data.StyleBook()))
        Weather.forecast = null; Weather.get = { throw java.io.IOException("no connection in tests") }
        Now.clock = { java.time.ZonedDateTime.of(2026, 5, 14, 10, 9, 0, 0, java.time.ZoneId.of("Europe/Prague")) }
        dev.an_dr.theapps.ui.Background.dispatcher = kotlinx.coroutines.Dispatchers.Unconfined // at once, on the same thread
        ReflectionHelpers.setStaticField(CategoryStore::class.java, "current", null)
        HomeStore.set(ctx, HomeLayout())
        PictureBlur.forget(); PictureBlur.aligning = false; PictureBlur.readers = listOf(ShizukuReader, FilesReader)
        ctx.noBackupFilesDir.listFiles()?.forEach { it.delete() }
        ReflectionHelpers.setStaticField(HomeStore::class.java, "loaded", false)
        ctx.filesDir.listFiles()?.forEach { it.delete() }
        ReflectionHelpers.setStaticField(AppRepository::class.java, "cachedApps", null)
        ReflectionHelpers.getStaticField<MutableStateFlow<List<AppEntry>?>>(AppRepository::class.java, "_apps").value = null
        ReflectionHelpers.setStaticField(AppWatcher::class.java, "started", false)
        ReflectionHelpers.setStaticField(Widgets::class.java, "hostRef", null)
        ReflectionHelpers.getStaticField<MutableSet<Any>>(Widgets::class.java, "listeners").clear()
        ReflectionHelpers.setStaticField(HomeActivity::class.java, "shown", null)
        ReflectionHelpers.callInstanceMethod<Any>(Shortcuts, "setEntries", ReflectionHelpers.ClassParameter.from(List::class.java, emptyList<AppEntry>()))
        HomeDrag.state = null
        Widgets.host(ctx).allocateAppWidgetId() // the simulated phone starts at 0, a real one never uses it
        SplitService.instance = null
        MainActivity.instance = null
        MainActivity.visible = false
    }

    private fun info(pkg: String, label: String, category: Int = ApplicationInfo.CATEGORY_UNDEFINED) = ApplicationInfo().apply {
        packageName = pkg; name = label; nonLocalizedLabel = label; this.category = category
        flags = ApplicationInfo.FLAG_INSTALLED; enabled = true
    }

    fun install(pkg: String, label: String, category: Int = ApplicationInfo.CATEGORY_UNDEFINED, activity: String = "$pkg.Main") {
        val app = info(pkg, label, category)
        val main = ActivityInfo().apply {
            packageName = pkg; name = activity; nonLocalizedLabel = label; applicationInfo = app; exported = true; enabled = true
        }
        val pm = shadowOf(ctx.packageManager)
        pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = app })
        pm.addOrUpdateActivity(main)
        pm.addIntentFilterForActivity(ComponentName(pkg, activity), IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        shadowOf(ctx.getSystemService(LauncherApps::class.java)).addApplicationInfo(Process.myUserHandle(), pkg, app)
    }

    fun handles(intent: Intent, activity: ActivityInfo) =
        @Suppress("DEPRECATION") shadowOf(ctx.packageManager).addResolveInfoForIntent(intent, ResolveInfo().apply { activityInfo = activity; nonLocalizedLabel = activity.nonLocalizedLabel })

    /** A handful of apps across several groups. */
    fun installSome() {
        install("com.maps", "Maps", ApplicationInfo.CATEGORY_MAPS)
        install("com.chat", "Chat", ApplicationInfo.CATEGORY_SOCIAL)
        install("com.music", "Music", ApplicationInfo.CATEGORY_AUDIO)
        install("com.chess", "Chess", ApplicationInfo.CATEGORY_GAME)
        install("com.notes", "Notes")
        install("com.clock", "Clock")
    }

    fun addWorkProfile() {
        shadowOf(ctx.getSystemService(UserManager::class.java)).addProfile(0, 10, "Work", 0x20)
    }

    fun installWork(pkg: String, label: String) {
        val a = Mockito.mock(LauncherActivityInfo::class.java)
        Mockito.`when`(a.componentName).thenReturn(ComponentName(pkg, "$pkg.Main"))
        Mockito.`when`(a.applicationInfo).thenReturn(info(pkg, label))
        Mockito.`when`(a.label).thenReturn(label)
        Mockito.`when`(a.user).thenReturn(workUser)
        Mockito.`when`(a.getIcon(Mockito.anyInt())).thenReturn(ColorDrawable(Color.RED))
        shadowOf(ctx.getSystemService(LauncherApps::class.java)).run {
            addActivity(workUser, a)
            addApplicationInfo(workUser, pkg, info(pkg, label))
        }
    }

    fun widget(pkg: String, name: String, w: Int = 110, h: Int = 40, setup: Boolean = false, cells: Pair<Int, Int>? = null) = AppWidgetProviderInfo().apply {
        provider = ComponentName(pkg, "$pkg.$name")
        label = name
        minWidth = w; minHeight = h
        widgetCategory = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
        if (setup) configure = ComponentName(pkg, "$pkg.Setup")
        cells?.let { targetCellWidth = it.first; targetCellHeight = it.second }
        ReflectionHelpers.setField(this, "providerInfo", ActivityInfo().also {
            it.packageName = pkg; it.name = "$pkg.$name"; it.nonLocalizedLabel = name; it.applicationInfo = info(pkg, pkg).also { a -> a.uid = Process.myUid() }
        })
    }

    fun offerWidget(info: AppWidgetProviderInfo) =
        shadowOf(Widgets.manager(ctx)).addInstalledProvidersForProfile(Process.myUserHandle(), info)

    fun placeWidget(id: Int, info: AppWidgetProviderInfo) = shadowOf(Widgets.manager(ctx)).addBoundWidget(id, info)

    fun entry(label: String, group: String = "other", pkg: String = "com.${label.lowercase()}", work: Boolean = false, paused: Boolean = false): AppEntry {
        val icon = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }.asImageBitmap()
        return AppEntry(pkg, "$pkg.Main", label, group, icon, icon, icon, Color.BLUE, if (work) workUser else null, paused)
    }

    /** Lets real time pass: delayed messages run and the system clock moves on. */
    fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, java.util.concurrent.TimeUnit.MILLISECONDS)

    /** The simulator forgets to lay out dialogs whose content changed; a real phone does it before the next frame. */
    fun layOutWindows() {
        if (android.os.Build.VERSION.SDK_INT < 29) return
        val screen = ctx.resources.displayMetrics
        fun spec(wanted: Int, max: Int) =
            if (wanted > 0) View.MeasureSpec.makeMeasureSpec(wanted, View.MeasureSpec.EXACTLY)
            else View.MeasureSpec.makeMeasureSpec(max, if (wanted == ViewGroup.LayoutParams.MATCH_PARENT) View.MeasureSpec.EXACTLY else View.MeasureSpec.AT_MOST)
        WindowInspector.getGlobalWindowViews().forEach { v ->
            if (!v.isLayoutRequested) return@forEach
            v.measure(spec(v.layoutParams.width, screen.widthPixels), spec(v.layoutParams.height, screen.heightPixels))
            v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        }
        composeRoots().forEach { it.measureAndLayoutForTest() }
    }

    /** The Compose content of every window, topmost last. */
    fun composeRoots(): List<ViewRootForTest> {
        fun find(v: View): List<ViewRootForTest> =
            if (v is ViewRootForTest) listOf(v) else if (v is ViewGroup) (0 until v.childCount).flatMap { find(v.getChildAt(it)) } else emptyList()
        return WindowInspector.getGlobalWindowViews().flatMap(::find)
    }


    /** Waits for work on another thread. */
    fun until(what: String, ok: () -> Boolean) {
        repeat(400) { if (ok()) return; shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        throw AssertionError("Never happened: $what")
    }

    /** For a test that can wait forever: after 30 seconds, says what every thread is doing and ends the run. */
    fun <T> watched(work: () -> T): T {
        val dog = kotlin.concurrent.thread(isDaemon = true) {
            try { Thread.sleep(30_000) } catch (_: InterruptedException) { return@thread }
            Thread.getAllStackTraces().filter { it.value.size > 3 }.forEach { (t, s) -> System.err.println("STUCK ${t.name} ${t.state}\n" + s.take(45).joinToString("\n") { "STUCK     $it" }) }
            Runtime.getRuntime().halt(3)
        }
        return try { work() } finally { dog.interrupt() }
    }

    fun nextActivity(): Intent? = shadowOf(ctx as android.app.Application).nextStartedActivity
    fun file(name: String) = File(ctx.filesDir, name)
}
