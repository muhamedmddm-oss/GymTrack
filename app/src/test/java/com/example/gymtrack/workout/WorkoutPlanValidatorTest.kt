
package com.example.gymtrack.workout

import org.junit.Test
import org.junit.Assert.*

class WorkoutPlanValidatorTest {

    @Test
    fun emptyPlanName_shouldBeInvalid() {
        val result = WorkoutPlanValidator.validate(
            "",
            listOf(DayFormInput("Chest", Weekday.MONDAY))
        )
        assertFalse(result.isValid)
        assertNotNull(result.planNameError)
    }

    @Test
    fun noTrainingDays_shouldBeInvalid() {
        val result = WorkoutPlanValidator.validate("My Plan", emptyList())
        assertFalse(result.isValid)
        assertNotNull(result.daysError)
    }

    @Test
    fun duplicateWeekdays_shouldBeInvalid() {
        val result = WorkoutPlanValidator.validate(
            "My Plan",
            listOf(
                DayFormInput("Chest", Weekday.MONDAY),
                DayFormInput("Back", Weekday.MONDAY)
            )
        )
        assertFalse(result.isValid)
        assertNotNull(result.dayErrors[1].weekdayError)
    }

    @Test
    fun validPlan_shouldBeValid() {
        val result = WorkoutPlanValidator.validate(
            "My Plan",
            listOf(
                DayFormInput("Chest", Weekday.MONDAY),
                DayFormInput("Back", Weekday.TUESDAY)
            )
        )
        assertTrue(result.isValid)
    }

    @Test
    fun longPlanName_shouldBeInvalid() {
        val result = WorkoutPlanValidator.validate(
            "A".repeat(41),
            listOf(DayFormInput("Chest", Weekday.MONDAY))
        )
        assertFalse(result.isValid)
        assertNotNull(result.planNameError)
    }

    @Test
    fun emptyDayName_shouldBeInvalid() {
        val result = WorkoutPlanValidator.validate(
            "My Plan",
            listOf(DayFormInput("", Weekday.MONDAY))
        )
        assertFalse(result.isValid)
        assertNotNull(result.dayErrors[0].nameError)
    }

    @Test
    fun longDayName_shouldBeInvalid() {
        val result = WorkoutPlanValidator.validate(
            "My Plan",
            listOf(DayFormInput("A".repeat(31), Weekday.MONDAY))
        )
        assertFalse(result.isValid)
        assertNotNull(result.dayErrors[0].nameError)
    }

    @Test
    fun nullWeekday_shouldBeInvalid() {
        val result = WorkoutPlanValidator.validate(
            "My Plan",
            listOf(DayFormInput("Chest", null))
        )
        assertFalse(result.isValid)
        assertNotNull(result.dayErrors[0].weekdayError)
    }

    @Test
    fun moreThanSevenDays_shouldBeInvalid() {
        val result = WorkoutPlanValidator.validate(
            "My Plan",
            listOf(
                DayFormInput("Day 1", Weekday.SATURDAY),
                DayFormInput("Day 2", Weekday.SUNDAY),
                DayFormInput("Day 3", Weekday.MONDAY),
                DayFormInput("Day 4", Weekday.TUESDAY),
                DayFormInput("Day 5", Weekday.WEDNESDAY),
                DayFormInput("Day 6", Weekday.THURSDAY),
                DayFormInput("Day 7", Weekday.FRIDAY),
                DayFormInput("Day 8", Weekday.SATURDAY)
            )
        )
        assertFalse(result.isValid)
        assertNotNull(result.daysError)
    }
}
