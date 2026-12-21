
package com.example.gymtrack.workout.presentation

import com.example.gymtrack.workout.Weekday
import com.example.gymtrack.workout.WorkoutDay
import com.example.gymtrack.workout.WorkoutPlan
import com.example.gymtrack.workout.WorkoutPlanViewModel
import com.example.gymtrack.workout.WorkoutRepository
import com.example.gymtrack.workout.testutil.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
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
class WorkoutPlanViewModelMockitoTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Mock
    private lateinit var repository: WorkoutRepository

    private lateinit var closeable: AutoCloseable

    private lateinit var viewModel: WorkoutPlanViewModel

    private val sampleDay = WorkoutDay(
        id = 10L,
        planId = 1L,
        name = "Push",
        weekday = Weekday.MONDAY,
        orderIndex = 0
    )

    private val secondDay = WorkoutDay(
        id = 11L,
        planId = 1L,
        name = "Pull",
        weekday = Weekday.TUESDAY,
        orderIndex = 1
    )

    private val samplePlan = WorkoutPlan(
        id = 1L,
        name = "My Plan",
        createdAt = 100L,
        days = listOf(sampleDay, secondDay)
    )

    @Before
    fun setUp() {
        closeable = MockitoAnnotations.openMocks(this)
    }

    @After
    fun tearDown() {
        closeable.close()
    }

    private fun createViewModel() {
        whenever(repository.observePlans())
            .thenReturn(flowOf(listOf(samplePlan)))

        viewModel = WorkoutPlanViewModel(repository)
    }

    @Test
    fun init_observesPlansFromRepository() = runTest {
        createViewModel()

        advanceUntilIdle()

        assertEquals(
            listOf(samplePlan),
            viewModel.uiState.value.plans
        )

        assertFalse(viewModel.uiState.value.isLoading)

        verify(repository).observePlans()
    }

    @Test
    fun confirmDeletePlan_callsRepositoryWithCorrectId() = runTest {
        createViewModel()

        viewModel.onDeletePlanClick(samplePlan)
        viewModel.onDeletePlanConfirm()

        advanceUntilIdle()

        verify(repository).deletePlan(1L)

        assertNull(viewModel.uiState.value.planPendingDelete)
    }

    @Test
    fun confirmDeleteDay_callsRepositoryWithCorrectId() = runTest {
        createViewModel()

        viewModel.onDeleteDayClick(sampleDay)
        viewModel.onDeleteDayConfirm()

        advanceUntilIdle()

        verify(repository).deleteDay(10L)

        assertNull(viewModel.uiState.value.dayPendingDelete)
    }

    @Test
    fun dismissDeletePlan_doesNotCallRepository() = runTest {
        createViewModel()

        viewModel.onDeletePlanClick(samplePlan)
        viewModel.onDeletePlanDismiss()
        viewModel.onDeletePlanConfirm()

        advanceUntilIdle()

        verify(repository, never()).deletePlan(any())

        assertNull(viewModel.uiState.value.planPendingDelete)
    }

    @Test
    fun deletePlanFailure_updatesErrorMessage() = runTest {
        whenever(repository.observePlans())
            .thenReturn(flowOf(listOf(samplePlan)))

        whenever(repository.deletePlan(any()))
            .thenThrow(IllegalStateException("Database error"))

        viewModel = WorkoutPlanViewModel(repository)

        advanceUntilIdle()

        viewModel.onDeletePlanClick(samplePlan)
        viewModel.onDeletePlanConfirm()

        advanceUntilIdle()

        assertEquals(
            "Could not delete the plan. Please try again.",
            viewModel.uiState.value.errorMessage
        )
    }

    @Test
    fun observePlansFailure_updatesErrorMessage() = runTest {
        whenever(repository.observePlans()).thenReturn(
            flow {
                throw IllegalStateException("Database error")
            }
        )

        viewModel = WorkoutPlanViewModel(repository)

        advanceUntilIdle()

        assertEquals(
            "Could not load your plans",
            viewModel.uiState.value.errorMessage
        )

        assertFalse(viewModel.uiState.value.isLoading)
    }
}
