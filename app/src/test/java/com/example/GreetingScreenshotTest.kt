package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.viewmodel.MusicViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun testMainAppContent() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
    val viewModel = MusicViewModel(context)
    composeTestRule.setContent {
      com.example.ui.theme.MyApplicationTheme(accentColor = androidx.compose.ui.graphics.Color(0xFF4D77FF)) {
        MainAppContent(viewModel = viewModel)
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/main_app_render.png")
  }
}
