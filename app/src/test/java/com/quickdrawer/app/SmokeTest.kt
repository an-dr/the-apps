package com.quickdrawer.app

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog

@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun drawerOpens() {
        ShadowLog.stream = System.out
        Phone.installSome()
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.mainClock.advanceTimeBy(3000)
            ui.onRoot().printToLog("TREE")
        }
    }
}
