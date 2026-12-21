package com.example.gymtrack.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.gymtrack.MemberProfile
import com.example.gymtrack.ProfileSetupScreen
import com.example.gymtrack.ui.theme.GymTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Typing into fields, validation messages and the save button. */
@RunWith(AndroidJUnit4::class)
class ProfileSetupUiTest {

    @get:Rule
    val compose = createComposeRule()

    private var saved: MemberProfile? = null

    @Before
    fun showScreen() {
        compose.setContent { GymTrackTheme { ProfileSetupScreen(onSave = { saved = it }) } }
    }

    private fun type(hint: String, value: String) {
        compose.onNodeWithText(hint).performScrollTo().performTextInput(value)
        Espresso.closeSoftKeyboard()
    }

    private fun save() {
        compose.onNodeWithText("Save My Profile").performScrollTo().performClick()
    }

    @Test
    fun emptyForm_showsNameError() {
        save()
        compose.onNodeWithText("Please enter your name.").performScrollTo().assertIsDisplayed()
        assertNull(saved)
    }

    @Test
    fun invalidAge_showsAgeError() {
        type("Enter your full name", "Test User")
        type("Enter your age", "200")
        save()
        compose.onNodeWithText("Please enter a valid age.").performScrollTo().assertIsDisplayed()
        assertNull(saved)
    }

    @Test
    fun validForm_savesEnteredData() {
        type("Enter your full name", "Test User")
        type("Enter your age", "22")
        type("Example: 75", "75")
        type("Example: 175", "175")
        compose.onNodeWithText("Sat").performScrollTo().performClick()
        compose.onNodeWithText("Selected: 1 training days").performScrollTo().assertIsDisplayed()
        save()
        compose.runOnIdle {
            assertEquals(MemberProfile("Test User", "22", "75", "175", listOf("Saturday")), saved)
        }
    }
}
