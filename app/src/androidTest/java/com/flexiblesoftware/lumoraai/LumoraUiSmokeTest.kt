package com.flexiblesoftware.lumoraai

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

class LumoraUiSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesWithoutCrashAndShowsBrand() {
        composeRule.onNodeWithText("Lumora AI", substring = true).assertExists()
    }
}
