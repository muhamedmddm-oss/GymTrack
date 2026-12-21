
package com.example.gymtrack.workout.presentation

import com.example.gymtrack.workout.WorkoutDayDetailsViewModel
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
class WorkoutDayDetailsViewModelMockitoTest {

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
    fun init_observesDayFromRepository() = runTest {
        whenever(repository.observeDay(10L)).thenReturn(flowOf(null))

        val viewModel = WorkoutDayDetailsViewModel(repository, 10L)

        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.details)
        assertNull(viewModel.uiState.value.errorMessage)

        verify(repository).observeDay(10L)
    }

    @Test
    fun observeDayFailure_updatesErrorMessage() = runTest {
        whenever(repository.observeDay(10L)).thenReturn(
            flow {
                throw IllegalStateException("Database error")
            }
        )

        val viewModel = WorkoutDayDetailsViewModel(repository, 10L)

        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)

        assertEquals(
            "Could not load this workout day",
            viewModel.uiState.value.errorMessage
        )

        verify(repository).observeDay(10L)
    }
}
