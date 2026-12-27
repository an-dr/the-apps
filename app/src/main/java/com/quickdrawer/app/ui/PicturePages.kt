package com.quickdrawer.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.quickdrawer.app.FilesReader
import com.quickdrawer.app.HomeActivity
import com.quickdrawer.app.PictureBlur
import com.quickdrawer.app.ShizukuReader
import com.quickdrawer.app.data.HomeStore
import com.quickdrawer.app.data.PictureFit
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun PictureBlurPage(onAlign: () -> Unit) {
    val ctx = LocalContext.current; val home = HomeStore.layout
    Card("Who blurs the wallpaper") {
        Segments(listOf("Android", "The Apps"), if (home.pictureBlur) 1 else 0) { HomeStore.set(ctx, home.copy(pictureBlur = it == 1)); PictureBlur.refresh(ctx) }
        Hint(
            if (home.pictureBlur) "The Apps reads your wallpaper, blurs it once and shows that behind things. As many as you like, but not with live wallpapers."
            else "Works with every wallpaper, without any access. But Android blurs at most ${BlurShare.ANDROID} things at once, so some may have to go without."
        )
    }
    if (!home.pictureBlur) return
    var shizuku by remember { mutableStateOf(ShizukuReader.allowed(ctx)) }; var running by remember { mutableStateOf(ShizukuReader.running()) }
    var files by remember { mutableStateOf(FilesReader.allowed(ctx)) }
    LaunchedEffect(Unit) {
        while (true) {
            val had = shizuku || files
            shizuku = ShizukuReader.allowed(ctx); running = ShizukuReader.running(); files = FilesReader.allowed(ctx)
            if (!had && (shizuku || files)) PictureBlur.refresh(ctx)
            delay(1000)
        }
    }
    Card("Your wallpaper") {
        Text(
            when (PictureBlur.state) {
                PictureBlur.State.READY -> "✓ In use, read with ${PictureBlur.about}"
                PictureBlur.State.READING, PictureBlur.State.OFF -> "Reading it…"
                PictureBlur.State.LIVE -> "A live wallpaper: ${PictureBlur.about}"
                PictureBlur.State.NO_ACCESS -> "The Apps may not read it yet"
                PictureBlur.State.FAILED -> "Couldn't read it: ${PictureBlur.about}"
            }, color = if (PictureBlur.on) Accent else TextPrimary, fontSize = 14.sp
        )
        if (!PictureBlur.on) Hint("Until then, Android blurs it.")
        Row {
            TextButton(onClick = { PictureBlur.refresh(ctx, again = true) }) { Text("Read it again", color = Accent) }
            if (PictureBlur.on && HomeActivity.visible) TextButton(onClick = { PictureBlur.aligning = true; onAlign() }) { Text("Line it up", color = Accent) }
        }
    }
    Card("Access: one is enough") {
        Access("Shizuku", shizuku, if (running) "Allow" else if (ShizukuReader.installed(ctx)) "Start it" else null, if (running || ShizukuReader.installed(ctx)) "not allowed" else "not installed") {
            if (running) ShizukuReader.ask() else ctx.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        Hint("Preferred: it also tells exactly how the wallpaper is placed, and your files stay closed to The Apps. It has to be running whenever you change the wallpaper.")
        if (Build.VERSION.SDK_INT >= 30) {
            Access("All files access", files, "Open settings", "not allowed") {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            Hint("Lets The Apps read all your files. It uses that for the wallpaper only. The place of the wallpaper is a guess then, so you may have to line it up.")
        }
    }
}

@Composable
private fun Access(name: String, granted: Boolean, button: String?, without: String, onClick: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
    Text(if (granted) "✓ $name allowed" else "$name $without", color = if (granted) Accent else TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
    if (!granted && button != null) TextButton(onClick = onClick) { Text(button, color = Accent) }
}

/** Over the home screen: the sharp picture in circles, to be moved until it goes on where the real wallpaper stops. */
@Composable
internal fun PictureAlignment(border: BorderStroke?) {
    val ctx = LocalContext.current; val p = PictureBlur.picture ?: return; val fit = HomeStore.layout.pictureFit
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val r = w / 9; val m = p.onScreen(size.width.roundToInt(), size.height.roundToInt(), fit)
        for (y in 0..2) for (x in 0..2) {
            val c = Offset(w * (0.18f + 0.32f * x), size.height * (0.13f + 0.17f * y))
            drawIntoCanvas {
                val n = it.nativeCanvas; val s = n.save()
                n.clipPath(android.graphics.Path().apply { addCircle(c.x, c.y, r, android.graphics.Path.Direction.CW) })
                n.drawBitmap(p.image, m, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)); n.restoreToCount(s)
            }
            drawCircle(Color.White.copy(alpha = 0.8f), r, c, style = Stroke(1.dp.toPx()))
        }
    }
    val done = { PictureBlur.aligning = false }
    Popup(alignment = Alignment.BottomCenter, onDismissRequest = done, properties = PopupProperties(focusable = true)) {
        val shape = RoundedCornerShape(24.dp); fun set(f: PictureFit) = HomeStore.set(ctx, HomeStore.layout.copy(pictureFit = f))
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp).widthIn(max = 460.dp).fillMaxWidth()
                .then(if (border != null) Modifier.border(border, shape) else Modifier).clip(shape).background(DialogBg).padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Line up the picture", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { set(PictureFit()) }) { Text("Reset", color = Accent) }
                TextButton(onClick = done) { Text("Done", color = Accent) }
            }
            Hint("In the circles, the wallpaper should go on without a step.")
            LabeledSlider("Size", "%.1f%%".format(fit.zoom * 100), fit.zoom, 0.8f..1.25f) { set(fit.copy(zoom = it)) }
            LabeledSlider("Left or right", "%.1f%%".format(fit.x * 100), fit.x, -0.25f..0.25f) { set(fit.copy(x = it)) }
            LabeledSlider("Up or down", "%.1f%%".format(fit.y * 100), fit.y, -0.15f..0.15f) { set(fit.copy(y = it)) }
        }
    }
}
