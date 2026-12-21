package com.example.gymtrack.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.gymtrack.ui.theme.GymTrackTheme
import com.example.gymtrack.workout.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The plans list: empty state, displayed data, buttons and the delete dialog. */
@RunWith(AndroidJUnit4::class)
class WorkoutPlansUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val plan = WorkoutPlan(
        id = 1, name = "My PPL", createdAt = 0,
        days = listOf(WorkoutDay(id = 1, planId = 1, name = "Push", weekday = Weekday.SATURDAY, orderIndex = 0))
    )
    private var addClicks = 0
    private var confirmClicks = 0

    private fun show(state: WorkoutPlansUiState) {
        compose.setContent {
            GymTrackTheme {
                WorkoutPlansScreen(
                    state = state,
                    onBack = {},
                    onAddPlan = { addClicks++ },
                    onEditPlan = {},
                    onOpenDay = {},
                    onDeletePlanClick = {},
                    onDeletePlanConfirm = { confirmClicks++ },
                    onDeletePlanDismiss = {},
                    onDeleteDayClick = {},
                    onDeleteDayConfirm = {},
                    onDeleteDayDismiss = {},
                    onErrorShown = {}
                )
            }
        }
    }

    @Test
    fun noPlans_showsEmptyState_andAddButtonWorks() {
        show(WorkoutPlansUiState(isLoading = false))
        compose.onNodeWithText("No workout plans yet").assertIsDisplayed()
        compose.onNodeWithText("Add Workout Plan", useUnmergedTree = true).performClick()
        compose.runOnIdle { assertEquals(1, addClicks) }
    }

    @Test
    fun savedPlan_showsItsNameAndDay() {
        show(WorkoutPlansUiState(isLoading = false, plans = listOf(plan)))
        compose.onNodeWithText("My PPL").assertIsDisplayed()
        compose.onNodeWithText("Push").assertIsDisplayed()
    }

    @Test
    fun pendingDelete_showsDialog_andConfirmWorks() {
        show(WorkoutPlansUiState(isLoading = false, plans = listOf(plan), planPendingDelete = plan))
        compose.onNodeWithText("Delete plan?").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()
        compose.runOnIdle { assertEquals(1, confirmClicks) }
    }
}
