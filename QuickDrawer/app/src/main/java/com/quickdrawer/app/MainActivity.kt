package com.quickdrawer.app

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.quickdrawer.app.data.AppEntry
import com.quickdrawer.app.data.AppRepository
import com.quickdrawer.app.data.CategoryStore
import com.quickdrawer.app.ui.DrawerScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val store = CategoryStore(applicationContext)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val scope = rememberCoroutineScope()
                var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
                var isLoading by remember { mutableStateOf(true) }
                var config by remember { mutableStateOf(store.load()) }

                LaunchedEffect(Unit) {
                    apps = AppRepository.getApps(applicationContext)
                    isLoading = false
                }

                DrawerScreen(
                    apps = apps,
                    isLoading = isLoading,
                    config = config,
                    onConfigChange = { updated ->
                        config = updated
                        store.save(updated)
                    },
                    onLaunchApp = { entry ->
                        launchApp(entry)
                    },
                    onOpenAppInfo = { entry ->
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", entry.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(intent)
                        finish()
                    },
                    onRefresh = {
                        scope.launch {
                            isLoading = true
                            apps = AppRepository.getApps(applicationContext, forceRefresh = true)
                            isLoading = false
                        }
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun launchApp(entry: AppEntry) {
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(entry.packageName, entry.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            startActivity(intent)
        } catch (_: Exception) {
            packageManager.getLaunchIntentForPackage(entry.packageName)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(it)
            }
        }
        finish()
    }
}
