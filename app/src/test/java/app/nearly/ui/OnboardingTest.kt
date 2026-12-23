package app.nearly.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.nearly.data.Settings
import app.nearly.data.TravelMode
import app.nearly.ui.screens.OnboardingScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Walks through the first run the way a new user would. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class OnboardingTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private var settings by mutableStateOf(Settings())

    @Before fun open() {
        // The stars and the drifting picture never stop moving, so time is moved by hand.
        rule.mainClock.autoAdvance = false
        rule.setContent { OnboardingScreen(settings, started = true, onChange = { settings = it(settings) }, onDone = {}) }
        settle()
    }

    private fun settle() { rule.mainClock.advanceTimeBy(1_500); rule.waitForIdle() }
    private fun tap(text: String) { rule.onNodeWithText(text).performClick(); settle() }

    @Test fun nameAndTravelAnswersAreSaved() {
        tap("Get started")
        rule.onNodeWithText("Continue").assertIsNotEnabled()
        rule.onNodeWithText("Your name").performTextInput("  Ruchira ")
        settle()
        tap("Continue")
        assertEquals("Ruchira", settings.name)
        rule.onNodeWithText("Hi Ruchira, how do you usually travel?").assertExists()
        tap("Bus")
        rule.onNodeWithText("Bus").assertIsSelected()
        rule.onNodeWithText("3 km").performScrollTo()
        tap("3 km")
        assertEquals(TravelMode.BUS, settings.defaultMode)
        assertEquals(3000, settings.defaults.radiusMeters)
        tap("Continue")
        rule.onNodeWithText("Before your first trip").assertExists()
    }

    @Test fun theNameCanBeSkipped() {
        tap("Get started")
        tap("Skip")
        assertEquals("", settings.name)
        rule.onNodeWithText("How do you usually travel?").assertExists()
    }

    @Test fun backReturnsToTheQuestionBeforeWithTheAnswerKept() {
        tap("Get started")
        rule.onNodeWithText("Your name").performTextInput("Ruchira")
        settle()
        tap("Continue")
        rule.onNodeWithContentDescription("Back").performClick()
        settle()
        rule.onNodeWithText("Ruchira").assertExists()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        settle()
        rule.onNodeWithText("Get started").assertExists()
    }
}
