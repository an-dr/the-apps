package dev.an_dr.theapps.ui

import dev.an_dr.theapps.LAND
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.inspector.WindowInspector
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import dev.an_dr.theapps.DrawerSlide
import dev.an_dr.theapps.HomeRole
import dev.an_dr.theapps.Phone
import dev.an_dr.theapps.data.styled
import dev.an_dr.theapps.data.*
import org.junit.Test
import java.io.File

/** Pictures of the main screens in build/screenshots, to look at after changing how something looks. */
class ScreenshotsTest : DrawerTest() {
    private val labels = listOf("Maps", "Notes", "Clock", "Radio", "Bank", "Mail", "Photos", "Music", "Chess")

    /** A coloured icon with a simple symbol; no real app's. */
    private fun app(i: Int, name: String) = Phone.entry(name).let { e ->
        val hue = i * 40f
        val colour = Color.HSVToColor(floatArrayOf(hue, 0.7f, 0.85f))
        val full = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        Canvas(full).run {
            drawColor(colour)
            when (i % 3) { 0 -> drawCircle(96f, 96f, 40f, white); 1 -> drawRoundRect(56f, 56f, 136f, 136f, 16f, 16f, white); else -> { save(); rotate(45f, 96f, 96f); drawRect(64f, 64f, 128f, 128f, white); restore() } }
        }
        val round = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888).also { b ->
            Canvas(b).drawCircle(96f, 96f, 96f, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.BitmapShader(full, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP) })
        }
        e.copy(icon = round.asImageBitmap(), fullIcon = full.asImageBitmap(), glyph = IconGlyph.glyph(android.graphics.drawable.ColorDrawable(colour), full, 192).asImageBitmap(), mainColour = colour)
    }

    /** Everything on screen, window over window. */
    private fun capture(): Bitmap {
        Phone.layOutWindows()
        val screen = Phone.ctx.resources.displayMetrics
        val picture = Bitmap.createBitmap(screen.widthPixels, screen.heightPixels, Bitmap.Config.ARGB_8888)
        val c = Canvas(picture)
        WindowInspector.getGlobalWindowViews().forEach { v ->
            val at = v.layoutParams as? android.view.WindowManager.LayoutParams
            c.save(); c.translate((at?.x ?: 0).toFloat(), (at?.y ?: 0).toFloat()); v.draw(c); c.restore()
        }
        return picture
    }

    private fun shoot(name: String) = ui.runOnUiThread {
        val picture = capture()
        val small = Bitmap.createScaledBitmap(picture, picture.width / 2, picture.height / 2, true)
        val dir = File("build/screenshots").apply { mkdirs() }
        // the build log cuts off what is larger
        val f = File(dir, "$name.jpg"); for (q in listOf(55, 35, 20, 8)) { f.outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, q, it) }; if (f.length() < 45_000) break }
    }

    private fun page(t: String) { val n = ui.onAllNodes(hasText(t) and SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))[0]; n.performScrollTo(); n.performClick(); settle() }

    /** Every built-in style's widgets, and the settings that go with styles. */
    @Test fun styles() {
        HomeRole.setEnabled(Phone.ctx, true); apps = labels.mapIndexed { i, n -> app(i, n) }
        config = config.copy(folders = listOf(FolderDef("f", "Trip", "all", apps.take(4).map { it.key() })))
        open(); tapIcon("More"); tap("Settings"); page("Home icons"); shoot("strip"); tapIcon("Back"); page("Styles"); page("Home widgets"); shoot("styles"); page("Home widgets")
        for (s in listOf("Glass", "Dots", "Paper")) { page(s); for (what in listOf("Icons", "Folders", "Widgets")) { tap(what); shoot("style-${s.lowercase()}-${what.lowercase()}") }; tapIcon("Back") }
        page("Terminal"); page("Copy and change"); shoot("style-edit")
    }

    @Test fun widgetSetup() {
        val id = dev.an_dr.theapps.data.StyleStore.add(Phone.ctx, dev.an_dr.theapps.data.OwnKind.CONTROLS)
        ui.setContent { OwnWidgetEditor(id, dev.an_dr.theapps.data.StyleUse.HOME_WIDGETS, emptyList()) {} }; settle(900); shoot("setup")
    }

    @Test fun widgetPicker() {
        ui.setContent { WidgetPicker(dev.an_dr.theapps.data.BuiltInStyles.first { it.id == "dots" }, {}, {}, {}) }
        settle(900); shoot("picker"); topText("Search apps or widgets"); ui.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performTouchInput { down(center); for (i in 1..20) moveBy(Offset(0f, -60f), 16); up() }; settle(900); shoot("picker-2")
    }

    @Test fun ownWidgetsOnTheHomeScreen() {
        val ctx = Phone.ctx; val store = dev.an_dr.theapps.data.StyleStore; val all = labels.mapIndexed { i, n -> app(i, n) }
        store.set(ctx, dev.an_dr.theapps.data.StyleBook(uses = dev.an_dr.theapps.data.StyleUse.entries.associateWith { "dark-glass" }))
        fun w(kind: dev.an_dr.theapps.data.OwnKind, x: Int, y: Int, w: Int = kind.w, h: Int = kind.h, style: String? = null) = store.add(ctx, kind).let { id -> store.change(ctx, store.widget(id)!!.copy(style = style, text = "Water the plants", day = 20700, zone = "Asia/Tokyo")); HomeItem("w$id", 0, x, y, w, h, widgetId = id) }
        val k = dev.an_dr.theapps.data.OwnKind.CLOCK::class.java.enumConstants!!.associateBy { it.name }
        val layout = HomeLayout(rows = 7, items = listOf(
            w(k["CLOCK"]!!, 0, 0, 4, 1, "dots"), w(k["MONTH"]!!, 0, 1, 2, 2, "paper"), w(k["ANALOGUE"]!!, 2, 1), w(k["WORLD"]!!, 0, 3), w(k["BATTERY"]!!, 2, 3), w(k["CONTROLS"]!!, 0, 4), w(k["COUNTDOWN"]!!, 0, 5, 1, 1), w(k["MOON"]!!, 1, 5), w(k["NOTE"]!!, 2, 5, 2, 1, "terminal"), w(k["YEAR"]!!, 0, 6, 3, 1), w(k["BUTTON"]!!, 3, 6)
        ))
        ui.setContent { Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF35506B), androidx.compose.ui.graphics.Color(0xFF7A4B63))))) { HomeScreen(all, layout.styled(config), layout, {}, 0, 1, DrawerSlide(), { _, _ -> }, {}, {}, { _, _, _ -> }) } }
        settle(1500); byHand(); shoot("own-widgets")
    }

    @Test fun settings() {
        HomeRole.setEnabled(Phone.ctx, true); WallpaperColours.load(Phone.ctx)
        apps = labels.mapIndexed { i, n -> app(i, n) }
        config = config.copy(marginV = 60, marginH = 12, tabPosition = TabPosition.BOTTOM, folders = listOf(FolderDef("f", "Trip", "all", apps.take(4).map { it.key() })))
        open(); shoot("drawer"); tap("Trip"); shoot("folder-open"); ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; settle(); tapIcon("More"); tap("Settings"); shoot("settings")
        page("Icons"); shoot("icons"); tapIcon("Back")
        page("Colours"); tap("Accent"); shoot("colours-fixed"); tap("Wallpaper"); shoot("colours-wallpaper"); tap("Custom"); shoot("colours-custom"); tapIcon("Back")
        page("Folders"); shoot("folders"); tapIcon("Back"); page("Opening apps"); shoot("opening"); tapIcon("Back"); page("Pages"); shoot("swipes"); tapIcon("Back"); page("Orientation"); shoot("outlines-orientation"); tapIcon("Back"); page("Layout"); shoot("layout"); tapIcon("Back"); page("Panel & background"); config = config.copy(marginsLandscape = dev.an_dr.theapps.data.Margins(60, 16, 8), dash = listOf(dev.an_dr.theapps.data.DashItem("w", "all", widgetId = 9, w = 4), dev.an_dr.theapps.data.DashItem("a", "all", appKey = apps[0].key(), y = 1)), widgetsPinned = true); settle(900); topText("Side margin in landscape").performScrollTo(); shoot("panel")
    }

    @Test fun homeScreen() = home("home")
    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun homeScreenTurnedLeft() { Phone.turn(1); home("left") }
    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun homeScreenTurnedRight() { Phone.turn(3); home("right") }

    private fun home(shot: String) {
        val all = labels.mapIndexed { i, n -> app(i, n) }
        val keys = all.map { it.key() }
        fun a(n: String, x: Int, y: Int, w: Int = 1, h: Int = 1, s: TileShape? = null, page: Int = 0) = HomeItem(n, page, x, y, w, h, appKey = "com.${n.lowercase()}/com.${n.lowercase()}.Main", shape = s)
        val layout = HomeLayout(items = listOf(
            a("Maps", 0, 0, 2, 2), HomeItem("f1", x = 2, w = 2, h = 2, folderName = "Trip", folderApps = keys, shape = TileShape.CIRCLE),
            a("Notes", 0, 2, 2, 1, TileShape.CIRCLE), HomeItem("f2", x = 2, y = 2, w = 2, h = 1, folderName = "Daily", folderApps = keys.take(3)),
            a("Radio", 0, 3, 2, 2, TileShape.CIRCLE), a("Bank", 2, 3, 1, 2, TileShape.ROUNDED), a("Mail", 3, 3), a("Photos", 3, 4, s = TileShape.SQUARE),
            a("Clock", 0, 5), HomeItem("f3", x = 1, y = 5, folderName = "Small", folderApps = keys.take(4)),
            a("Music", 0, 0, page = HomeLayout.DOCK), a("Chess", 1, 0, page = HomeLayout.DOCK)
        ))
        val slide = DrawerSlide()
        ui.setContent {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF35506B), androidx.compose.ui.graphics.Color(0xFF7A4B63))))) {
                HomeScreen(all, config.copy(iconSize = 52), layout, {}, 0, 1, slide, { _, _ -> }, {}, {}, { _, _, _ -> })
            }
        }
        settle(1500); byHand(); shoot(shot)
        press(icon("Maps")); shoot("$shot-menu")
        topText("Resize").performClick(); settle(900); shoot("$shot-resize")
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun turnedDrawer() {
        apps = labels.mapIndexed { i, n -> app(i, n) }
        config = config.copy(marginV = 60, marginH = 12, tabPosition = TabPosition.BOTTOM); Phone.turn(3); open()
        settle(1500); shoot("turned-drawer"); tapIcon("More"); assertShows("Settings"); shoot("turned-drawer-menu")
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun turnedDrawerWithWidgets() {
        apps = (labels + listOf("Paint", "Files", "Weather", "Books", "Games", "Tasks")).mapIndexed { i, n -> app(i, n) }
        Phone.placeWidget(5, Phone.widget("com.maps", "W")); fun d(n: String, x: Int, y: Int) = dev.an_dr.theapps.data.DashItem(n, "all", appKey = key(n), x = x, y = y)
        val dash = listOf(dev.an_dr.theapps.data.DashItem("w", "all", widgetId = 5, w = 4), d("Bank", 0, 1), d("Clock", 1, 1), d("Mail", 3, 1))
        config = config.copy(marginV = 8, marginH = 8, tabPosition = TabPosition.BOTTOM, dash = dash, widgetsPinned = true, dashStyle = dev.an_dr.theapps.data.DashStyle.BAND)
        Phone.turn(3); open(); shoot("side-band"); config = config.copy(dashStyle = dev.an_dr.theapps.data.DashStyle.CARD, dashAtBottom = true); settle(900); shoot("side-card")
        tapIcon("More"); tap("Edit mode: Off"); settle(900); shoot("side-edit")
    }

    /** Icons and folders over several cells next to ordinary ones, all on see-through plates. */
    @Test fun resizedIcons() {
        val all = labels.mapIndexed { i, n -> app(i, n) }; val keys = all.map { it.key() }
        fun a(i: Int, x: Int, y: Int, w: Int = 1, h: Int = 1, s: TileShape? = null) = HomeItem("$i", x = x, y = y, w = w, h = h, appKey = keys[i], shape = s)
        val layout = HomeLayout(showLabels = false, items = listOf(a(0, 0, 0), a(1, 1, 0, w = 2), a(2, 3, 0), a(3, 0, 1, h = 2, s = TileShape.CIRCLE), a(4, 1, 1, 2, 2), a(5, 3, 1), a(6, 3, 2),
            HomeItem("f", y = 3, w = 2, folderName = "Trip", folderApps = keys.take(2)), HomeItem("g", x = 2, y = 3, w = 2, folderName = "All", folderApps = keys, shape = TileShape.CIRCLE), a(7, 0, 4), a(0, 1, 4).copy(id = "n"), HomeItem("h", x = 2, y = 4, w = 2, h = 2, folderName = "Large", folderApps = keys)))
        var shown by androidx.compose.runtime.mutableStateOf(layout)
        val look = config.copy(iconSize = 64, plateType = dev.an_dr.theapps.data.PlateType.FILL, plateOpacity = 0.5f, iconShape = dev.an_dr.theapps.data.IconShape.CIRCLE, iconContent = dev.an_dr.theapps.data.IconContent.GLYPH)
        ui.setContent { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35706B))) { HomeScreen(all, look, shown, {}, 0, 1, DrawerSlide(), { _, _ -> }, {}, {}, { _, _, _ -> }) } }
        settle(1500); byHand(); shoot("resized")
        val w = dev.an_dr.theapps.data.StyleStore.add(Phone.ctx, dev.an_dr.theapps.data.OwnKind.DATE); val v = dev.an_dr.theapps.data.StyleStore.add(Phone.ctx, dev.an_dr.theapps.data.OwnKind.BATTERY)
        shown = HomeLayout(items = listOf(HomeItem("w", w = 2, widgetId = w), HomeItem("v", x = 2, w = 2, widgetId = v), a(0, 0, 1), a(1, 1, 1), a(2, 2, 1), a(3, 3, 1), a(4, 0, 2, w = 2), a(5, 2, 2, w = 2)) + (0..4).map { a(it, it, 0).copy(id = "d$it", page = HomeLayout.DOCK) }, dockSlots = 5, cols = 4)
        settle(1200); shoot("aligned")
        shown = HomeLayout(items = listOf(HomeItem("w", y = 1, w = 4, h = 2, widgetId = w, stack = listOf(w, v))) + listOf(a(4, 0, 4, w = 2), a(5, 2, 4, w = 2))); settle(1200); shoot("stack")
        val root = ui.onAllNodes(androidx.compose.ui.test.isRoot())[0]; val on = androidx.compose.ui.geometry.Offset(600f, 600f)
        root.performTouchInput { down(on); glide(on, on - androidx.compose.ui.geometry.Offset(330f, 0f)) }; settle(100); shoot("stack-turning"); root.performTouchInput { up() }; settle(900)
    }

    @Test @org.robolectric.annotation.Config(qualifiers = LAND) fun turnedPages() {
        val all = labels.mapIndexed { i, n -> app(i, n) }; Phone.turn(1)
        val layout = HomeLayout(dockSlots = 5, items = (0..1).flatMap { p -> (0..19).map { HomeItem("$p$it", page = p, x = it % 4, y = it / 4, appKey = all[it % 8].key()) } } + (0..4).map { HomeItem("d$it", page = HomeLayout.DOCK, x = it, appKey = all[it].key()) })
        ui.setContent { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35506B))) { HomeScreen(all, config.copy(iconSize = 56), layout, {}, 0, 1, DrawerSlide(), { _, _ -> }, {}, {}, { _, _, _ -> }) } }
        settle(1500); byHand(); ui.runOnUiThread { ui.activity.findViewById<android.view.View>(android.R.id.content).dispatchApplyWindowInsets(android.view.WindowInsets.Builder().setInsets(android.view.WindowInsets.Type.statusBars(), android.graphics.Insets.of(0, 76, 0, 0)).build()) }; settle(900); shoot("land")
        val from = androidx.compose.ui.geometry.Offset(1200f, 400f); ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(from); glide(from, from - androidx.compose.ui.geometry.Offset(600f, 0f)) }; settle(100); shoot("land-swipe")
    }

    @Test fun widgetTaps() {
        val all = listOf("Calendar", "Clock", "Mail", "Maps", "Music", "Notes", "Weather").mapIndexed { i, n -> app(i, n) }
        dev.an_dr.theapps.data.StyleStore.set(Phone.ctx, dev.an_dr.theapps.data.StyleBook(uses = dev.an_dr.theapps.data.StyleUse.entries.associateWith { "original" }, opens = mapOf(dev.an_dr.theapps.data.TapGroup.CALENDAR to all[0].key(), dev.an_dr.theapps.data.TapGroup.CLOCK to "")))
        val id = dev.an_dr.theapps.data.StyleStore.add(Phone.ctx, dev.an_dr.theapps.data.OwnKind.DATE)
        ui.setContent { OwnWidgetEditor(id, dev.an_dr.theapps.data.StyleUse.HOME_WIDGETS, all) {} }; settle(900); shoot("taps-one")
        tap("All calendar widgets"); settle(600); shoot("taps-pick")
    }

    @Test fun pictureBlur() {
        val art = android.graphics.Bitmap.createBitmap(400, 900, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas(art).apply { drawColor(0xFF35706B.toInt()); val p = android.graphics.Paint(1); p.color = 0xFFDCA94A.toInt(); drawCircle(60f, 500f, 170f, p); p.color = 0xFFCF7655.toInt(); drawCircle(330f, 120f, 160f, p) }
        dev.an_dr.theapps.PictureBlur.readers = listOf(object : dev.an_dr.theapps.WallpaperReader {
            override val title = "Shizuku"; override fun allowed(ctx: android.content.Context) = true
            override fun read(ctx: android.content.Context, to: java.io.File, sizes: List<android.graphics.Point>): List<android.graphics.Rect?> { to.outputStream().use { art.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; return listOf(null, null) }
        })
        dev.an_dr.theapps.PictureBlur.refresh(Phone.ctx)
        var align by androidx.compose.runtime.mutableStateOf(false)
        ui.setContent { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF1C1C1E))) { if (align) PictureAlignment(null) else androidx.compose.foundation.layout.Column { PictureBlurPage {}; Box(Modifier.frosted(60, 0.3f, { androidx.compose.ui.geometry.Rect(androidx.compose.ui.geometry.Offset.Zero, it) }) { 1f }.fillMaxSize()) } } }
        settle(1500); shoot("picture-page"); settle(500); shoot("picture-page"); align = true; settle(900); shoot("picture-align")
        ui.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress))[1].performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(0.1f) }; settle(300)
        org.junit.Assert.assertEquals(0.1f, dev.an_dr.theapps.data.HomeStore.layout.pictureFit.x, 0.001f); tap("Reset"); org.junit.Assert.assertEquals(0f, dev.an_dr.theapps.data.HomeStore.layout.pictureFit.x, 0f); tap("Done")
    }

    /** Outlines: around widgets of any shape, icons with a shape of their own, and next to them an open folder on the wallpaper. */
    @Test fun outlines() {
        val draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
            val s = size.minDimension; drawCircle(androidx.compose.ui.graphics.Color(0x992F2F33), s * 0.48f, androidx.compose.ui.geometry.Offset(s / 2, s / 2))
            drawRoundRect(androidx.compose.ui.graphics.Color(0xFFBDBDBD), androidx.compose.ui.geometry.Offset(s * 0.64f, s * 0.05f), androidx.compose.ui.geometry.Size(s * 0.32f, s * 0.32f), androidx.compose.ui.geometry.CornerRadius(s * 0.09f))
        }
        val b = pictureOf(androidx.compose.ui.geometry.Size(400f, 400f), androidx.compose.ui.unit.Density(2f), draw)
        WidgetPlates.found[5] = shapeOf(400, 400, IntArray(160_000).also { b.getPixels(it, 0, 400, 0, 0, 400, 400) })
        val cfg = dev.an_dr.theapps.data.BuiltInStyles.first { it.id == "glass" }.icons(DrawerConfig()).copy(themedOutline = 1.5f, themedOutlineColor = 0xFF202020); val a = app(0, labels[0])
        ui.setContent { androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().finePattern().padding(16.dp)) {
            Box(Modifier.size(200.dp)) { BlurredWidget(5, dev.an_dr.theapps.data.WidgetBlur(outline = 2f, outlineColour = 0xFF202020), false, { null }, { false }, { Seen(null, null) }, { 1f }) { androidx.compose.foundation.Canvas(Modifier.fillMaxSize(), draw) } }
            androidx.compose.foundation.layout.Row { listOf(dev.an_dr.theapps.data.TileShape.CIRCLE, dev.an_dr.theapps.data.TileShape.ROUNDED, null).forEach { s -> Box(Modifier.padding(8.dp).size(if (s == null) 160.dp else 64.dp, 64.dp)) { AppTile(a, s, cfg, a.icon) } } }
            FolderPreview(dev.an_dr.theapps.data.BuiltInStyles.first { it.id == "glass" }.folders(cfg), dev.an_dr.theapps.ui.PreviewGroup("x", emptyList()), labels.mapIndexed { i, n -> app(i, n) }, wallpaperBlur = 24)
        } }
        for (i in 1..20) { settle(200); Thread.sleep(10) }; shoot("outlines"); WidgetPlates.found.clear(); WidgetPlates.edges.clear()
    }

    @Test fun widgetBlurPanel() {
        ui.setContent { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35706B))) { WidgetBlurPanel(5, "Tasks", dev.an_dr.theapps.data.WidgetBlur(24, dev.an_dr.theapps.data.BlurArea.ALL, outline = 1f), dev.an_dr.theapps.data.BuiltInStyles[0], false, null, {}, {}) } }
        settle(900); shoot("blur-panel"); tap("Behind all of it")
    }

    /** What flies along with a closing app takes the place of the real icon, so where it lands nothing may change. */
    @Test fun flyingIconsLookLikeTheRealOnes() {
        val all = labels.mapIndexed { i, n -> app(i, n) }; val keys = all.map { it.key() }; val icons = HomeIcons()
        val plain = HomeItem("x", x = 1, y = 1, appKey = keys[0]); val folder = HomeItem("x", x = 1, y = 1, folderName = "Trip", folderApps = keys)
        var item by androidx.compose.runtime.mutableStateOf(plain); var c by androidx.compose.runtime.mutableStateOf(config.copy(iconSize = 60))
        ui.setContent {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35506B))) { HomeScreen(all, c, HomeLayout(items = listOf(item)), {}, 0, 1, DrawerSlide(), { _, _ -> }, {}, {}, { _, _, _ -> }, icons) }
        }
        settle(1500); byHand()
        val looks = listOf(c, IconPresets.first { it.name == "Pastel" || it.name == "Monochrome" }.apply(c).copy(folderStyle = dev.an_dr.theapps.data.FolderStyle.GRID9), c.copy(folderStyle = dev.an_dr.theapps.data.FolderStyle.STACK), c.copy(folderStyle = dev.an_dr.theapps.data.FolderStyle.FIRST, iconShape = dev.an_dr.theapps.data.IconShape.CIRCLE))
        val shapes = listOf(null) + TileShape.entries; val problems = mutableListOf<String>()
        for ((n, look) in looks.withIndex()) for (base in listOf(plain, folder)) for (s in shapes) for ((w, h) in listOf(1 to 1, 2 to 2, 2 to 1)) {
            item = base.copy(id = "$n${base.isFolder}$s$w$h", shape = s, w = w, h = h); c = look; settle(1500)
            val before = ui.runOnUiThread { capture() }
            val l = ui.runOnUiThread<dev.an_dr.theapps.Landing?> { icons.closing(android.content.ComponentName("com.maps", "com.maps.Main"), android.os.Process.myUserHandle()) }!!
            settle(100)
            val after = ui.runOnUiThread { capture() }; val hidden = after.copy(after.config!!, true)
            Canvas(after).drawBitmap(l.picture, null, android.graphics.RectF(l.at.left, l.at.top, l.at.right, l.at.bottom), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            var wrong = 0; var gone = 0; var total = 0
            fun differ(a: Int, b: Int) = listOf(0, 8, 16).sumOf { kotlin.math.abs((a shr it and 255) - (b shr it and 255)) } > 90
            for (y in (l.at.top.toInt() - 6)..(l.at.bottom.toInt() + 6)) for (x in (l.at.left.toInt() - 6)..(l.at.right.toInt() + 6)) {
                total++; if (differ(before.getPixel(x, y), after.getPixel(x, y))) wrong++; if (differ(before.getPixel(x, y), hidden.getPixel(x, y))) gone++
            }
            if (wrong > total * 0.03f || gone < total * 0.005f) problems += "look $n ${if (base.isFolder) "folder" else "app"} $s ${w}x$h: ${wrong * 100 / total}% wrong, ${gone * 100 / total}% hidden"
            ui.runOnUiThread { icons.landed() }; settle(100)
        }
        org.junit.Assert.assertEquals(emptyList<String>(), problems)
    }

    /** An app growing out of its icon. */
    @Test fun openingSheet() {
        val all = labels.mapIndexed { i, n -> app(i, n) }; val o = dev.an_dr.theapps.AppOpener(); var style = dev.an_dr.theapps.data.AppOpening.GROW
        val layout = HomeLayout(items = all.take(8).mapIndexed { i, a -> HomeItem("$i", x = i % 4, y = i / 4 * 2, appKey = a.key()) })
        ui.setContent {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35506B))) { HomeScreen(all, config, layout, {}, 0, 1, DrawerSlide(), { a, r -> o.open(a, r!!, config, style) }, {}, {}, { _, _, _ -> }); OpeningLayer(o, all) }
        }
        settle(1500); byHand(); val at = centre(icon("Photos"))
        ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(at); up() }
        repeat(4) { settle(35); shoot("sheet-$it") }
        for (s in dev.an_dr.theapps.data.AppOpening.entries.filter { it.drawn && it != dev.an_dr.theapps.data.AppOpening.GROW }) {
            settle(2500); style = s; ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(at); up() }; settle(60); shoot("sheet-${s.name.lowercase()}")
        }
    }

    @Test fun privatePage() {
        val all = labels.take(6).mapIndexed { i, n -> app(i, n) }
        ui.setContent { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF17191D))) { PrivateScreen(all.map { it.copy(work = android.os.UserHandle.getUserHandleForUid(1_100_000), private = true) }, config, rememberIconProvider(config), null, { _, _ -> }, { _, _ -> }, {}, {}, {}) } }
        settle(900); shoot("tile-sheet-private")
    }

    /** Out of icons with a shape of their own. */
    @Test fun openingTiles() {
        val all = labels.mapIndexed { i, n -> app(i, n) }; val o = dev.an_dr.theapps.AppOpener(); val icons = HomeIcons()
        var c by androidx.compose.runtime.mutableStateOf(dev.an_dr.theapps.data.BuiltInStyles.first { it.id == "glass" }.icons(config))
        val layout = HomeLayout(items = listOf(HomeItem("a", x = 0, y = 4, w = 4, h = 1, appKey = all[0].key()), HomeItem("b", x = 0, y = 1, w = 2, h = 2, shape = dev.an_dr.theapps.data.TileShape.CIRCLE, appKey = all[1].key())))
        ui.setContent { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35506B))) { HomeScreen(all, c, layout, {}, 0, 1, DrawerSlide(), { a, r -> o.open(a, r!!, c, dev.an_dr.theapps.data.AppOpening.GROW, icons.start) }, {}, {}, { _, _, _ -> }, icons = icons); OpeningLayer(o, all) } }
        settle(1500); byHand()
        for ((k, n) in listOf(0, 1).withIndex()) { val at = centre(icon(labels[n])); ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(at); up() }; repeat(3) { settle(30); shoot("tile-sheet-$k$it") }; settle(3000) }
        c = config.copy(plateType = dev.an_dr.theapps.data.PlateType.NONE, iconContent = dev.an_dr.theapps.data.IconContent.FULL); settle(1500)
        val at = centre(icon(labels[0])); ui.onAllNodes(androidx.compose.ui.test.isRoot())[0].performTouchInput { down(at); up() }; repeat(3) { settle(30); shoot("tile-sheet-2$it") }
    }

    @Test fun pageIndicators() {
        val all = labels.mapIndexed { i, n -> app(i, n) }; var c by androidx.compose.runtime.mutableStateOf(config.copy(iconSize = 60))
        val layout = HomeLayout(pageNames = listOf("Home", "Music", "Work"), items = (0..3).flatMap { p -> all.take(4).mapIndexed { i, a -> HomeItem("$p$i", page = p, x = i, y = 4, appKey = a.key()) } } + all.take(5).mapIndexed { i, a -> HomeItem("d$i", page = HomeLayout.DOCK, x = i, appKey = a.key()) })
        ui.setContent { Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35506B))) { HomeScreen(all, c, layout, {}, 0, 1, DrawerSlide(), { _, _ -> }, {}, {}, { _, _, _ -> }) } }
        settle(1500); byHand(); val root = ui.onAllNodes(androidx.compose.ui.test.isRoot())[0]; val b = icon("Pages").fetchSemanticsNode().boundsInRoot
        for (l in dev.an_dr.theapps.data.PageLook.entries) { ui.runOnUiThread { c = c.copy(pageLook = l) }; settle(600); shoot("outlines-pages-$l") }
        for (l in dev.an_dr.theapps.data.PageNameLook.entries.take(4)) { ui.runOnUiThread { c = c.copy(pageNameLook = l) }; settle(600)
            root.performTouchInput { down(androidx.compose.ui.geometry.Offset(600f, 900f)); for (i in 1..10) { moveBy(androidx.compose.ui.geometry.Offset(-27f, 0f)) } }; settle(600); shoot("outlines-names-$l"); root.performTouchInput { for (i in 1..10) { moveBy(androidx.compose.ui.geometry.Offset(27f, 0f)) }; advanceEventTime(300); up() }; settle(2500) }
        root.performTouchInput { down(b.center); advanceEventTime(700); move() }; settle(900); shoot("outlines-pages-held"); root.performTouchInput { up() }; settle(1500)
        val m = androidx.compose.ui.geometry.Offset(400f, 900f); val x = androidx.compose.ui.geometry.Offset(1f, 0f)
        if (shows("Cancel")) { pressInDialog("Cancel"); settle(900) }
        root.performTouchInput { down(0, m - x * 330f); down(1, m + x * 330f); for (i in 1..12) { updatePointerTo(0, m - x * (330f - i * 17f)); updatePointerTo(1, m + x * (330f - i * 17f)); move() }; up(0); up(1) }; settle(1500); shoot("outlines-overview")
        icon("Delete Music").performClick(); settle(600); shoot("outlines-delete")
    }

    /** Halfway between two pages, in each style. */
    @Test fun pageSwipes() {
        val all = labels.mapIndexed { i, n -> app(i, n) }
        var c by androidx.compose.runtime.mutableStateOf(config.copy(iconSize = 60))
        val layout = HomeLayout(items = (0..1).flatMap { p -> all.take(8).mapIndexed { i, a -> HomeItem("$p$i", page = p, x = i % 4, y = i / 4 * 2, appKey = a.key()) } })
        ui.setContent {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35506B))) { HomeScreen(all, c, layout, {}, 0, 1, DrawerSlide(), { _, _ -> }, {}, {}, { _, _, _ -> }) }
        }
        settle(1500); byHand(); val root = ui.onAllNodes(androidx.compose.ui.test.isRoot())[0]; val from = androidx.compose.ui.geometry.Offset(700f, 1100f)
        for (s in listOf(dev.an_dr.theapps.data.PageTransition.FADE, dev.an_dr.theapps.data.PageTransition.STACK, dev.an_dr.theapps.data.PageTransition.CUBE, dev.an_dr.theapps.data.PageTransition.CAROUSEL)) {
            c = c.copy(pageTransition = s); settle(100)
            root.performTouchInput { down(from); glide(from, from - androidx.compose.ui.geometry.Offset(290f, 0f)) }; settle(100); shoot("swipe-${s.name.lowercase()}")
            root.performTouchInput { glide(from - androidx.compose.ui.geometry.Offset(290f, 0f), from); up() }; settle(900)
        }
    }

    /** Pictures from the middle of a folder being made and coming apart. */
    @Test fun folderAnimation() {
        val all = labels.mapIndexed { i, n -> app(i, n) }
        var layout by androidx.compose.runtime.mutableStateOf(HomeLayout(items = all.take(2).mapIndexed { i, a -> HomeItem("i$i", x = i, y = 1, appKey = a.key()) }))
        Phone.install("com.maps", "Maps"); for ((n, w) in listOf("Traffic" to 110, "Nearby" to 110, "Route" to 250)) Phone.offerWidget(Phone.widget("com.maps", n, w))
        ui.setContent {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35506B))) {
                HomeScreen(all, config.copy(iconSize = 60), layout, { layout = it }, 0, 1, DrawerSlide(), { _, _ -> }, {}, {}, { _, _, _ -> })
            }
        }
        settle(1500); byHand()
        val from = centre(icon("Maps")); val to = centre(icon("Notes")); val root = ui.onAllNodes(androidx.compose.ui.test.isRoot())[0]
        root.performTouchInput { down(from); advanceEventTime(700); move() }; settle(100); root.performTouchInput { glide(from, to) }; settle(400); shoot("folder-1")
        root.performTouchInput { up() }; settle(100); shoot("folder-2"); settle(1500); shoot("folder-3")
        layout = layout.takeOut("i1", all[0].key(), "new"); settle(100); shoot("folder-4"); settle(1500)
        press(icon("Maps")); topText("Add widget to home screen").performClick(); settle(900); shoot("app-widgets")
    }

    @Test fun homeScreenThemed() {
        val all = labels.mapIndexed { i, n -> app(i, n) }
        val layout = HomeLayout(items = listOf(
            HomeItem("a", w = 2, h = 2, appKey = all[0].key()), HomeItem("b", x = 2, w = 2, h = 1, appKey = all[1].key(), shape = TileShape.ROUNDED),
            HomeItem("c", x = 2, y = 1, w = 2, h = 1, folderName = "Trip", folderApps = all.map { it.key() }, shape = TileShape.CIRCLE),
            HomeItem("d", y = 2, w = 4, h = 2, folderName = "All", folderApps = all.map { it.key() }), HomeItem("e", y = 4, w = 2, h = 2, appKey = all[4].key(), shape = TileShape.SQUARE)
        ))
        WallpaperColours.load(Phone.ctx)
        ui.setContent {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF35506B))) {
                HomeScreen(all, IconPresets.first { it.name == "Wallpaper" }.apply(config).copy(iconSize = 52), layout, {}, 0, 1, DrawerSlide(), { _, _ -> }, {}, {}, { _, _, _ -> })
            }
        }
        settle(1500); byHand(); shoot("home-themed")
    }
}
