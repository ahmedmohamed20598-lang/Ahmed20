package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `main activity launches and navigates across all tabs`() {
    composeTestRule.onNodeWithTag("hero_kpi_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("topbar_export_pdf").assertIsDisplayed()
    composeTestRule.onNodeWithTag("topbar_export_excel").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tables").performClick()
    composeTestRule.onNodeWithTag("tables_search_input").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_import").performClick()
    composeTestRule.onNodeWithTag("file_drop_zone").assertIsDisplayed()
  }
}
