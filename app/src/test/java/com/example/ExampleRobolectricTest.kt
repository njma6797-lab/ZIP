package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.FirebaseAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
  fun appName_and_firebaseFallback_areSafeWithoutGoogleServices() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("NEGM Builder", appName)

    val fbStatus = FirebaseAvailability.inspect(context)
    assertFalse(fbStatus.isConfigured)
  }

  @Test
  fun navigationTabs_switchScreens_withoutCrash() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("upload_zip_button").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_monitor").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_history").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("server_url_input").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("save_settings_button")
      .performScrollTo()
      .assertIsDisplayed()
  }
}
