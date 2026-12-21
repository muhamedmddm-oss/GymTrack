package com.example.gymtrack.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Links the Flutter app sends: gymtrack://open/coach and gymtrack://open/workout?dayId=N. */
class ExternalLinksTest {

    @Test
    fun coachLink_opensCoach() {
        assertEquals(ExternalDestination.Coach, ExternalLinks.parse("gymtrack", "open", "coach", null))
    }

    @Test
    fun workoutLink_withDayId_opensThatDay() {
        assertEquals(ExternalDestination.Workout(12), ExternalLinks.parse("gymtrack", "open", "workout", "12"))
    }

    @Test
    fun workoutLink_withoutOrWithBadDayId_opensThePlansScreen() {
        assertEquals(ExternalDestination.Workout(null), ExternalLinks.parse("gymtrack", "open", "workout", null))
        assertEquals(ExternalDestination.Workout(null), ExternalLinks.parse("gymtrack", "open", "workout", "abc"))
        assertEquals(ExternalDestination.Workout(null), ExternalLinks.parse("gymtrack", "open", "workout", "-3"))
    }

    @Test
    fun otherLinks_areIgnored() {
        assertNull(ExternalLinks.parse("https", "open", "coach", null))
        assertNull(ExternalLinks.parse("gymtrack", "other", "coach", null))
        assertNull(ExternalLinks.parse("gymtrack", "open", "settings", null))
        assertNull(ExternalLinks.parse("gymtrack", "open", null, null))
    }
}
