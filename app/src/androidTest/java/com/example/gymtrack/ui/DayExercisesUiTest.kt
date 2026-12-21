package com.example.gymtrack.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.gymtrack.data.entity.ExerciseEntity
import com.example.gymtrack.ui.theme.GymTrackTheme
import com.example.gymtrack.workout.DayExercisesContent
import com.example.gymtrack.workout.DayExercisesUiState
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Adding and deleting exercises. State is kept in memory, so the database is not touched. */
@RunWith(AndroidJUnit4::class)
class DayExercisesUiTest {

    @get:Rule
    val compose = createComposeRule()

    private var state by mutableStateOf(DayExercisesUiState(isLoading = false))

    @Before
    fun showSection() {
        compose.setContent {
            GymTrackTheme {
                DayExercisesContent(
                    state = state,
                    onAdd = { draft ->
                        val exercise = ExerciseEntity(
                            id = 1, workoutDayId = 1, name = draft.name,
                            sets = draft.sets, reps = draft.reps, weightKg = draft.weightKg
                        )
                        state = state.copy(exercises = state.exercises + exercise)
                        null
                    },
                    onDelete = { id -> state = state.copy(exercises = state.exercises.filter { it.id != id }) },
                    onDismissMessage = {}
                )
            }
        }
    }

    private fun addBenchPress() {
        compose.onNodeWithText("Add Exercise").performClick()
        compose.onNodeWithText("Exercise name").performTextInput("Bench Press")
        Espresso.closeSoftKeyboard()
        compose.onNodeWithText("Add").performClick()
    }

    @Test
    fun emptyName_showsErrorInDialog() {
        compose.onNodeWithText("Add Exercise").performClick()
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText("Enter an exercise name", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun addedExercise_appearsInList() {
        addBenchPress()
        compose.onNodeWithText("Bench Press").assertIsDisplayed()
        compose.onNodeWithText("3 sets x 10 reps").assertIsDisplayed()
    }

    @Test
    fun deleteExercise_asksForConfirmation_thenRemovesIt() {
        addBenchPress()
        compose.onNodeWithContentDescription("Delete Bench Press").performClick()
        compose.onNodeWithText("Delete exercise?").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Bench Press").assertDoesNotExist()
    }
}
