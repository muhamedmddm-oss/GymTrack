
package com.example.gymtrack.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.gymtrack.GymSetupApp
import com.example.gymtrack.agent.ui.AgentRoute
import com.example.gymtrack.activeworkout.ActiveWorkoutRoutes
import com.example.gymtrack.activeworkout.activeWorkoutNavGraph
import com.example.gymtrack.home.BottomNavigationBar
import com.example.gymtrack.home.HomeScreen
import com.example.gymtrack.statistics.WorkoutStatisticsRoute
import com.example.gymtrack.workout.DayExercisesSection
import com.example.gymtrack.workout.WorkoutRoutes
import com.example.gymtrack.workout.workoutNavGraph

object AppRoutes {
    const val SETUP = "setup"
    const val HOME = "home"
    const val STATISTICS = "statistics"
    const val PROFILE = "profile"
    const val COACH = "coach"
}

/**
 * The single shared Bottom Navigation Bar for GymTrack.
 * HomeScreen only displays its content.
 */
@Composable
fun AppNavHost(
    externalDestination: ExternalDestination? = null,
    onExternalDestinationHandled: () -> Unit = {}
) {

    val navController = rememberNavController()

    val backStackEntry = navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry.value?.destination?.route

    // A screen requested by the Flutter app. It is opened only after the setup flow
    // (a new user still sees onboarding first), on top of Home, so Back returns to Home.
    LaunchedEffect(externalDestination, currentRoute) {
        if (externalDestination != null && currentRoute != null && currentRoute != AppRoutes.SETUP) {
            navController.openExternal(externalDestination)
            onExternalDestinationHandled()
        }
    }

    // No bottom bar during onboarding, or while a workout or its summary is on screen
    // (leaving the timer by a tab tap would lose the running session).
    val showBottomBar = currentRoute != null && currentRoute !in setOf(
        AppRoutes.SETUP,
        ActiveWorkoutRoutes.ACTIVE_WORKOUT,
        ActiveWorkoutRoutes.WORKOUT_SUMMARY
    )

    val selectedTab = when (currentRoute) {
        AppRoutes.HOME, AppRoutes.COACH -> 0
        AppRoutes.STATISTICS -> 2
        AppRoutes.PROFILE -> 3
        else -> 1
    }

    Scaffold(
        containerColor = Color(0xFF101010),
        bottomBar = {
            if (showBottomBar) {
                BottomNavigationBar(
                    selectedTab = selectedTab,
                    onTabSelected = { tab ->

                        val destination = when (tab) {
                            0 -> AppRoutes.HOME
                            1 -> WorkoutRoutes.PLANS
                            2 -> AppRoutes.STATISTICS
                            else -> AppRoutes.PROFILE
                        }

                        if (currentRoute != destination) {
                            navController.navigate(destination) {
                                launchSingleTop = true
                                restoreState = true

                                popUpTo(AppRoutes.HOME) {
                                    saveState = true
                                }
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->

        NavHost(
            navController = navController,
            startDestination = AppRoutes.SETUP,
            modifier = Modifier
                .padding(innerPadding)
        ) {

            // Person 1 – Setup and Profile
            composable(AppRoutes.SETUP) {
                GymSetupApp(
                    onFinished = {
                        navController.navigate(AppRoutes.HOME) {
                            popUpTo(AppRoutes.SETUP) {
                                inclusive = true
                            }
                        }
                    }
                )
            }

            // Home Page
            composable(AppRoutes.HOME) {
                HomeScreen(
                    onOpenCoach = { navController.navigate(AppRoutes.COACH) },
                    onOpenWorkouts = {
                        navController.navigate(WorkoutRoutes.PLANS) {
                            launchSingleTop = true
                            restoreState = true
                            popUpTo(AppRoutes.HOME) { saveState = true }
                        }
                    },
                    onOpenDay = { dayId -> navController.navigate(WorkoutRoutes.dayDetails(dayId)) },
                    onOpenSession = { sessionId ->
                        navController.navigate(ActiveWorkoutRoutes.workoutSummary(sessionId))
                    }
                )
            }

            // AI Agent – "GymTrack Coach". Its open_active_workout tool only emits an event; navigation stays here.
            composable(AppRoutes.COACH) {
                AgentRoute(
                    onOpenWorkout = { dayId ->
                        navController.navigate(ActiveWorkoutRoutes.activeWorkout(dayId))
                    }
                )
            }

            // Person 6 – live statistics calculated from completed Room sessions.
            composable(AppRoutes.STATISTICS) {
                WorkoutStatisticsRoute()
            }

            // Profile data is already persisted by the shared Person 7 database.
            composable(AppRoutes.PROFILE) {
                com.example.gymtrack.home.ProfileScreen()
            }

            // Person 2 – Workout Schedule Management
            workoutNavGraph(
                navController = navController,
                // Planned exercises of a day: list, add and delete on the Day Details screen.
                exerciseContent = { dayId -> DayExercisesSection(dayId) },
                onStartWorkout = { dayId ->
                    navController.navigate(
                        ActiveWorkoutRoutes.activeWorkout(dayId)
                    )
                }
            )

            // Person 4 – Active Workout and Timer
            activeWorkoutNavGraph(
                navController = navController,
                onSummaryDone = {
                    navController.popBackStack(
                        AppRoutes.HOME,
                        inclusive = false
                    )
                }
            )
        }
    }
}

/**
 * Opens a screen requested by another app. Everything above Home is cleared first, so repeated
 * requests never pile up copies of the same screen (Back always leads to Home).
 * An unfinished workout is not lost: its session stays in Room and is resumed when reopened.
 */
private fun NavController.openExternal(destination: ExternalDestination) {
    val route = when (destination) {
        ExternalDestination.Coach -> AppRoutes.COACH
        is ExternalDestination.Workout ->
            destination.dayId?.let { ActiveWorkoutRoutes.activeWorkout(it) } ?: WorkoutRoutes.PLANS
    }
    navigate(route) {
        popUpTo(AppRoutes.HOME) { inclusive = false }
        launchSingleTop = true
    }
}
