package com.example.gymtrack.ui

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.gymtrack.MainActivity
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opening screens and moving between them in the real app. */
@RunWith(AndroidJUnit4::class)
class NavigationUiTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("GymMemberData", Context.MODE_PRIVATE)
    private var createdProfile = false
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun openApp() {
        // A saved profile makes the app skip onboarding. An existing one is left as it is.
        if (!prefs.getBoolean("profile_saved", false)) {
            createdProfile = true
            prefs.edit()
                .putString("name", "Test User")
                .putString("age", "22")
                .putString("weight", "75")
                .putString("height", "175")
                .putString("days", "Saturday")
                .putBoolean("profile_saved", true)
                .commit()
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor(tab("Workouts"))
    }

    @After
    fun closeApp() {
        scenario.close()
        if (createdProfile) prefs.edit().clear().commit()
    }

    private fun tab(name: String) = hasText(name) and isSelectable()

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(10_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun workoutsTab_opensPlansScreen() {
        compose.onNode(tab("Workouts")).performClick()
        waitFor(hasText("My Workout Plans"))
        compose.onNodeWithText("My Workout Plans").assertIsDisplayed()
    }

    @Test
    fun progressTab_opensStatisticsScreen() {
        compose.onNode(tab("Progress")).performClick()
        waitFor(hasText("Your Progress"))
        compose.onNodeWithText("Your Progress").assertIsDisplayed()
    }

    @Test
    fun profileTab_opensProfileScreen() {
        compose.onNode(tab("Profile")).performClick()
        waitFor(hasText("Your Profile"))
        compose.onNodeWithText("Your Profile").assertIsDisplayed()
    }

    @Test
    fun addPlan_thenSystemBack_returnsToPlans() {
        compose.onNode(tab("Workouts")).performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Add Workout Plan", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Add Workout Plan", useUnmergedTree = true).performClick()
        waitFor(hasText("Create Workout Plan"))

        Espresso.pressBack()

        waitFor(hasText("My Workout Plans"))
        compose.onNodeWithText("My Workout Plans").assertIsDisplayed()
    }
}
