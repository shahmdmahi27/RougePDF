package com.shahmdmahi.rougepdf

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RougeAppInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeShowsCoreToolsAndNavigatesToSettings() {
        composeRule.onNodeWithText("RougePDF").assertIsDisplayed()
        composeRule.onNodeWithText("Open PDF").assertIsDisplayed()
        composeRule.onNodeWithText("Merge PDF").assertIsDisplayed()

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithText("Open-source licenses").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun toolScreensOpenAndNavigateBack() {
        composeRule.onNodeWithText("Merge PDF").performClick()
        composeRule.onNodeWithText("Add PDFs").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Split PDF").performClick()
        composeRule.onNodeWithText("Choose PDF").assertIsDisplayed()
    }
}
