
package com.example.gymtrack.workout.presentation

import com.example.gymtrack.workout.*
import com.example.gymtrack.workout.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.*

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutPlanEditorViewModelMockitoTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Mock
    private lateinit var repository: WorkoutRepository

    private lateinit var closeable: AutoCloseable

    @Before
    fun setUp() {
        closeable = MockitoAnnotations.openMocks(this)
    }

    @After
    fun tearDown() {
        closeable.close()
    }

    @Test
    fun createPlan_validInput_callsRepository() = runTest {
        whenever(repository.createPlan(any(), any())).thenReturn(5L)

        val viewModel = WorkoutPlanEditorViewModel(repository, null)

        viewModel.onTrainingDaysSelected(1)
        viewModel.onPlanNameChange("My Plan")
        viewModel.onDayNameChange(1L, "Push")
        viewModel.onWeekdaySelected(1L, Weekday.MONDAY)

        viewModel.onSave()
        advanceUntilIdle()

        verify(repository).createPlan(
            eq("My Plan"),
            argThat {
                size == 1 &&
                        first().name == "Push" &&
                        first().weekday == Weekday.MONDAY
            }
        )

        assertFalse(viewModel.uiState.value.isSaving)
        assertFalse(viewModel.uiState.value.hasChanges)
    }

    @Test
    fun createPlan_failure_updatesSaveError() = runTest {
        whenever(repository.createPlan(any(), any())).thenThrow(
            IllegalStateException("Database error")
        )

        val viewModel = WorkoutPlanEditorViewModel(repository, null)

        viewModel.onTrainingDaysSelected(1)
        viewModel.onPlanNameChange("My Plan")
        viewModel.onDayNameChange(1L, "Push")
        viewModel.onWeekdaySelected(1L, Weekday.MONDAY)

        viewModel.onSave()
        advanceUntilIdle()

        assertEquals(
            "Could not save the plan. Please try again.",
            viewModel.uiState.value.saveError
        )

        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun createPlan_invalidInput_doesNotCallRepository() = runTest {
        val viewModel = WorkoutPlanEditorViewModel(repository, null)

        viewModel.onSave()
        advanceUntilIdle()

        verify(repository, never()).createPlan(any(), any())

        assertTrue(viewModel.uiState.value.showErrors)
    }

    @Test
    fun loadPlan_existingPlan_updatesUiState() = runTest {
        val day = WorkoutDay(
            id = 10L,
            planId = 1L,
            name = "Push",
            weekday = Weekday.MONDAY,
            orderIndex = 0
        )

        val plan = WorkoutPlan(
            id = 1L,
            name = "My Plan",
            createdAt = 100L,
            days = listOf(day)
        )

        whenever(repository.getPlan(1L)).thenReturn(plan)

        val viewModel = WorkoutPlanEditorViewModel(repository, 1L)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("My Plan", viewModel.uiState.value.planName)
        assertEquals(1, viewModel.uiState.value.days.size)
        assertEquals("Push", viewModel.uiState.value.days.first().name)

        verify(repository).getPlan(1L)
    }

    @Test
    fun loadPlan_notFound_updatesLoadError() = runTest {
        whenever(repository.getPlan(1L)).thenReturn(null)

        val viewModel = WorkoutPlanEditorViewModel(repository, 1L)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)

        assertEquals(
            "This workout plan no longer exists.",
            viewModel.uiState.value.loadError
        )
    }

    @Test
    fun updatePlan_validInput_callsRepository() = runTest {
        val day = WorkoutDay(
            id = 10L,
            planId = 1L,
            name = "Push",
            weekday = Weekday.MONDAY,
            orderIndex = 0
        )

        val plan = WorkoutPlan(
            id = 1L,
            name = "My Plan",
            createdAt = 100L,
            days = listOf(day)
        )

        whenever(repository.getPlan(1L)).thenReturn(plan)
        whenever(repository.updatePlan(any(), any(), any())).thenReturn(Unit)

        val viewModel = WorkoutPlanEditorViewModel(repository, 1L)
        advanceUntilIdle()

        viewModel.onPlanNameChange("Updated Plan")
        viewModel.onSave()
        advanceUntilIdle()

        verify(repository).updatePlan(
            eq(1L),
            eq("Updated Plan"),
            argThat {
                size == 1 &&
                        first().id == 10L &&
                        first().name == "Push"
            }
        )

        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun updatePlan_failure_updatesSaveError() = runTest {
        val day = WorkoutDay(
            id = 10L,
            planId = 1L,
            name = "Push",
            weekday = Weekday.MONDAY,
            orderIndex = 0
        )

        val plan = WorkoutPlan(
            id = 1L,
            name = "My Plan",
            createdAt = 100L,
            days = listOf(day)
        )

        whenever(repository.getPlan(1L)).thenReturn(plan)

        whenever(repository.updatePlan(any(), any(), any())).thenThrow(
            IllegalStateException("Database error")
        )

        val viewModel = WorkoutPlanEditorViewModel(repository, 1L)
        advanceUntilIdle()

        viewModel.onPlanNameChange("Updated Plan")
        viewModel.onSave()
        advanceUntilIdle()

        assertEquals(
            "Could not save the plan. Please try again.",
            viewModel.uiState.value.saveError
        )

        assertFalse(viewModel.uiState.value.isSaving)
    }
}
