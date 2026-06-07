package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.ConsumableItem
import com.example.ui.PredictionResult
import com.example.ui.Urgency
import com.example.ui.screens.ConsumableItemCard
import com.example.ui.theme.MyApplicationTheme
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
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    val mockItem = ConsumableItem(
        id = "123456789",
        name = "Café Arabica",
        category = "Alimentation",
        currentQuantity = 4,
        minThreshold = 2,
        purchaseFrequencyDays = 30
    )
    val mockPrediction = PredictionResult(
        statusText = "Stock suffisant. Estimé valide encore environ 20 jours.",
        textColorHex = "388E3C",
        urgency = Urgency.NORMAL
    )

    composeTestRule.setContent {
        MyApplicationTheme {
            ConsumableItemCard(
                item = mockItem,
                prediction = mockPrediction,
                onIncrement = {},
                onDecrement = {},
                onReplenish = {},
                onEdit = {},
                onDelete = {}
            )
        }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
