package com.quickdrawer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quickdrawer.app.BlurLog

@Composable
internal fun BlurLogPage() {
    val ctx = LocalContext.current
    Card("Finding out why blur disappears") {
        ToggleRow("Record", "Shows a button on the home screen: tap it as soon as the blur is gone", BlurLog.on) { BlurLog.turn(ctx, it) }
        Row {
            TextButton(onClick = { BlurLog.copy(ctx) }) { Text("Copy", color = Accent) }
            TextButton(onClick = BlurLog::clear) { Text("Clear", color = Accent) }
        }
        Hint("The button copies the log too. It holds times, sizes and what the system did with the blur, not what is in your widgets. It leaves the phone only if you paste it somewhere.")
    }
    Card("Log, newest first") {
        val lines = remember(BlurLog.changes) { BlurLog.text(newestFirst = true) }
        Text(lines.ifEmpty { "Nothing yet" }, color = TextSecondary, fontSize = 10.sp, lineHeight = 14.sp, fontFamily = FontFamily.Monospace)
    }
}

/** On the home screen while recording. */
@Composable
internal fun BlurGoneButton(onClick: () -> Unit) = Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
    Text("Blur is gone", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp).clip(CircleShape).background(Color(0xCC8A1C1C)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp))
}
