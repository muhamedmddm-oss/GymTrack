package com.example.gymtrack.shared

import com.example.gymtrack.data.dao.DayExerciseCount
import com.example.gymtrack.data.dao.ExerciseDao
import com.example.gymtrack.data.dao.UserProfileDao
import com.example.gymtrack.data.entity.ExerciseEntity
import com.example.gymtrack.data.entity.UserProfileEntity
import com.example.gymtrack.data.entity.WorkoutSessionEntity
import com.example.gymtrack.data.repository.ExerciseRepository
import com.example.gymtrack.data.repository.UserProfileRepository
import com.example.gymtrack.workout.Weekday
import com.example.gymtrack.workout.WorkoutDay
import com.example.gymtrack.workout.WorkoutDayDetails
import com.example.gymtrack.workout.WorkoutDayInput
import com.example.gymtrack.workout.WorkoutPlan
import com.example.gymtrack.workout.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The JSON operations the Flutter app calls through SharedDataProvider, run against in-memory
 * versions of the real repositories (same validators, same rules as the Compose screens).
 */
class SharedDataServiceTest {

    // ---------------------------------------------------------------- fakes

    private class MemoryProfileDao : UserProfileDao {
        val rows = MutableStateFlow<List<UserProfileEntity>>(emptyList())
        override suspend fun insert(profile: UserProfileEntity): Long {
            val id = (rows.value.maxOfOrNull { it.id } ?: 0) + 1
            rows.value = rows.value + profile.copy(id = id); return id
        }
        override suspend fun update(profile: UserProfileEntity) {
            rows.value = rows.value.map { if (it.id == profile.id) profile else it }
        }
        override suspend fun delete(profile: UserProfileEntity) { rows.value = rows.value - profile }
        override suspend fun getById(id: Long) = rows.value.firstOrNull { it.id == id }
        override fun observeById(id: Long) = rows.map { list -> list.firstOrNull { it.id == id } }
        override suspend fun getCurrent() = rows.value.firstOrNull()
        override fun observeCurrent() = rows.map { it.firstOrNull() }
        override fun observeAll(): Flow<List<UserProfileEntity>> = rows
        override suspend fun count() = rows.value.size
    }

    private class MemoryExerciseDao : ExerciseDao {
        val rows = MutableStateFlow<List<ExerciseEntity>>(emptyList())
        override suspend fun insert(exercise: ExerciseEntity): Long {
            val id = (rows.value.maxOfOrNull { it.id } ?: 0) + 1
            rows.value = rows.value + exercise.copy(id = id); return id
        }
        override suspend fun insertAll(exercises: List<ExerciseEntity>) { exercises.forEach { insert(it) } }
        override suspend fun update(exercise: ExerciseEntity) {
            rows.value = rows.value.map { if (it.id == exercise.id) exercise else it }
        }
        override suspend fun delete(exercise: ExerciseEntity) = deleteById(exercise.id)
        override suspend fun deleteById(exerciseId: Long) { rows.value = rows.value.filterNot { it.id == exerciseId } }
        override suspend fun getById(exerciseId: Long) = rows.value.firstOrNull { it.id == exerciseId }
        override fun observeAll(): Flow<List<ExerciseEntity>> = rows
        override suspend fun getForDay(dayId: Long) = rows.value.filter { it.workoutDayId == dayId }
        override fun observeForDay(dayId: Long) = rows.map { l -> l.filter { it.workoutDayId == dayId } }
        override suspend fun countForDay(dayId: Long) = getForDay(dayId).size
        override fun observeCountsPerDay() =
            rows.map { l -> l.groupBy { it.workoutDayId }.map { (d, e) -> DayExerciseCount(d, e.size) } }
        override suspend fun maxOrderIndex(dayId: Long) = getForDay(dayId).maxOfOrNull { it.orderIndex } ?: -1
    }

    /** Plans with real day ids; plans with [usedPlanIds] are "archived" on delete like the real one. */
    private class MemoryWorkoutRepository : WorkoutRepository {
        val plans = MutableStateFlow<List<WorkoutPlan>>(emptyList())
        val archivedPlanIds = mutableListOf<Long>()
        val usedPlanIds = mutableSetOf<Long>()
        private var nextDay = 100L

        override fun observePlans(): Flow<List<WorkoutPlan>> = plans
        override fun observeDay(dayId: Long) = plans.map { list ->
            list.firstNotNullOfOrNull { p -> p.days.firstOrNull { it.id == dayId }?.let { WorkoutDayDetails(it, p.name) } }
        }
        override suspend fun getPlan(planId: Long) = plans.value.firstOrNull { it.id == planId }
        override suspend fun createPlan(name: String, days: List<WorkoutDayInput>): Long {
            require(days.map { it.weekday }.toSet().size == days.size) { "Weekdays must be unique within a plan" }
            val id = (plans.value.maxOfOrNull { it.id } ?: 0) + 1
            val planDays = days.mapIndexed { i, d -> WorkoutDay(nextDay++, id, d.name, d.weekday, i) }
            plans.value = plans.value + WorkoutPlan(id, name, 0, planDays)
            return id
        }
        override suspend fun updatePlan(planId: Long, name: String, days: List<WorkoutDayInput>) {
            plans.value = plans.value.map { if (it.id == planId) it.copy(name = name) else it }
        }
        override suspend fun deletePlan(planId: Long) {
            if (planId in usedPlanIds) archivedPlanIds += planId
            plans.value = plans.value.filterNot { it.id == planId }
        }
        override suspend fun addDay(planId: Long, day: WorkoutDayInput) = error("not used")
        override suspend fun updateDay(dayId: Long, name: String, weekday: Weekday) = error("not used")
        override suspend fun deleteDay(dayId: Long) = error("not used")
    }

    private class FixedStats(
        var count: Int = 0,
        var weekly: Int = 0,
        var last: WorkoutSessionEntity? = null
    ) : SessionStatsSource {
        override suspend fun finishedCount() = count
        override suspend fun finishedBetween(from: Long, to: Long) = weekly
        override suspend fun lastFinished() = last
    }

    private val profileDao = MemoryProfileDao()
    private val exerciseDao = MemoryExerciseDao()
    private val workouts = MemoryWorkoutRepository()
    private val stats = FixedStats()
    private var transactions = 0

    private val service = SharedDataService(
        profiles = UserProfileRepository(profileDao) { 1_000L },
        workouts = workouts,
        exercises = ExerciseRepository(exerciseDao),
        sessions = stats,
        inTransaction = { block -> transactions++; block() },
        clock = { 1_766_300_000_000L } // Sun 21 Dec 2025
    )

    private suspend fun call(method: String, json: JSONObject = JSONObject()) = service.handle(method, json.toString())

    private suspend fun expectError(method: String, json: JSONObject, contains: String) {
        try {
            call(method, json)
            fail("Expected an error containing '$contains'")
        } catch (e: SharedDataException) {
            assertTrue("'${e.message}' should contain '$contains'", e.message!!.contains(contains))
        }
    }

    private fun ex(name: String, sets: Any = 3, reps: Any = 10, weight: Any? = null) =
        JSONObject().put("name", name).put("sets", sets).put("reps", reps).put("weightKg", weight ?: JSONObject.NULL)

    private fun day(name: String, weekday: String, vararg exercises: JSONObject) =
        JSONObject().put("name", name).put("weekday", weekday).put("exercises", JSONArray(exercises.toList()))

    private fun plan(name: String, vararg days: JSONObject) =
        JSONObject().put("name", name).put("days", JSONArray(days.toList()))

    // ---------------------------------------------------------------- snapshot

    @Test
    fun snapshot_ofEmptyDatabase_hasNoProfileAndNoPlans() = runTest {
        val s = call(SharedDataContract.GET_SNAPSHOT)
        assertTrue(s.isNull("profile"))
        assertEquals(0, s.getJSONArray("plans").length())
        assertEquals(0, s.getJSONObject("stats").getInt("totalSessions"))
        assertTrue(s.getJSONObject("stats").isNull("lastWorkout"))
        assertEquals("SUNDAY", s.getString("today"))
    }

    @Test
    fun snapshot_containsPlansDaysExercisesAndStats() = runTest {
        call(SharedDataContract.CREATE_PLAN, plan("PPL", day("Push", "Sat", ex("Bench", 4, 8, 60.0)), day("Pull", "MONDAY")))
        stats.count = 5; stats.weekly = 2
        stats.last = WorkoutSessionEntity(id = 9, workoutDayId = 100, dayName = "Push", planName = "PPL",
            startTime = 0, endTime = 3_000_000, durationSeconds = 2_700)

        val s = call(SharedDataContract.GET_SNAPSHOT)
        val p = s.getJSONArray("plans").getJSONObject(0)
        assertEquals("PPL", p.getString("name"))
        val push = p.getJSONArray("days").getJSONObject(0)
        assertEquals("SATURDAY", push.getString("weekday"))
        assertEquals("Sat", push.getString("weekdayShort"))
        val bench = push.getJSONArray("exercises").getJSONObject(0)
        assertEquals("Bench", bench.getString("name"))
        assertEquals(4, bench.getInt("sets"))
        assertEquals(60.0, bench.getDouble("weightKg"), 0.0)
        assertEquals(5, s.getJSONObject("stats").getInt("totalSessions"))
        assertEquals(2, s.getJSONObject("stats").getInt("weeklySessions"))
        assertEquals(45, s.getJSONObject("stats").getJSONObject("lastWorkout").getInt("durationMinutes"))
    }

    // ---------------------------------------------------------------- profile

    @Test
    fun saveProfile_insertsThenUpdatesTheSameRow() = runTest {
        call(SharedDataContract.SAVE_PROFILE, JSONObject().put("name", "Mostafa").put("age", 20).put("heightCm", 180).put("weightKg", 80))
        call(SharedDataContract.SAVE_PROFILE, JSONObject().put("name", "Mostafa A").put("age", 21).put("trainingDaysPerWeek", 4))

        assertEquals(1, profileDao.rows.value.size)
        val p = profileDao.rows.value.single()
        assertEquals("Mostafa A", p.name)
        assertEquals(21, p.age)
        assertEquals(4, p.trainingDaysPerWeek)
    }

    @Test
    fun saveProfile_withoutTrainingDays_keepsTheSavedValue() = runTest {
        call(SharedDataContract.SAVE_PROFILE, JSONObject().put("name", "A").put("trainingDaysPerWeek", 3))
        call(SharedDataContract.SAVE_PROFILE, JSONObject().put("name", "B"))
        assertEquals(3, profileDao.rows.value.single().trainingDaysPerWeek)
    }

    @Test
    fun saveProfile_rejectsBadValues_withTheOnboardingMessages() = runTest {
        expectError(SharedDataContract.SAVE_PROFILE, JSONObject().put("name", " "), "name")
        expectError(SharedDataContract.SAVE_PROFILE, JSONObject().put("name", "A").put("age", 0), "valid age")
        expectError(SharedDataContract.SAVE_PROFILE, JSONObject().put("name", "A").put("weightKg", -5), "valid weight")
        assertTrue(profileDao.rows.value.isEmpty())
    }

    // ---------------------------------------------------------------- plans

    @Test
    fun createPlan_savesDaysAndExercises_inOneTransaction_andReturnsIds() = runTest {
        val result = call(
            SharedDataContract.CREATE_PLAN,
            plan("PPL", day("Push", "Sat", ex("Bench"), ex("Dips")), day("Legs", "Wed", ex("Squat", "5", "5")))
        )
        assertEquals(1, transactions)
        val days = result.getJSONArray("days")
        assertEquals(2, days.length())
        val pushId = days.getJSONObject(0).getLong("id")
        assertEquals(listOf("Bench", "Dips"), exerciseDao.rows.value.filter { it.workoutDayId == pushId }.map { it.name })
        assertEquals(5, exerciseDao.rows.value.single { it.name == "Squat" }.sets)
    }

    @Test
    fun createPlan_withInvalidExercise_writesNothing() = runTest {
        expectError(SharedDataContract.CREATE_PLAN, plan("PPL", day("Push", "Sat", ex("Bench", sets = 0))), "Day 1: Bench")
        assertTrue(workouts.plans.value.isEmpty())
        assertTrue(exerciseDao.rows.value.isEmpty())
    }

    @Test
    fun createPlan_validatesNameDaysAndWeekdays() = runTest {
        expectError(SharedDataContract.CREATE_PLAN, plan("", day("Push", "Sat")), "plan name")
        expectError(SharedDataContract.CREATE_PLAN, plan("PPL"), "at least")
        expectError(SharedDataContract.CREATE_PLAN, plan("PPL", day("Push", "Funday")), "Day 1")
    }

    @Test
    fun renamePlan_changesOnlyTheName() = runTest {
        val id = call(SharedDataContract.CREATE_PLAN, plan("Old", day("Push", "Sat"))).getLong("planId")
        call(SharedDataContract.RENAME_PLAN, JSONObject().put("planId", id).put("name", "New"))
        assertEquals("New", workouts.plans.value.single().name)
        assertEquals("Push", workouts.plans.value.single().days.single().name)
    }

    @Test
    fun deletePlan_usesTheRepositoryRule_andUnknownPlanIsAnError() = runTest {
        val id = call(SharedDataContract.CREATE_PLAN, plan("PPL", day("Push", "Sat"))).getLong("planId")
        workouts.usedPlanIds += id
        call(SharedDataContract.DELETE_PLAN, JSONObject().put("planId", id))
        assertEquals(listOf(id), workouts.archivedPlanIds)
        expectError(SharedDataContract.DELETE_PLAN, JSONObject().put("planId", id), "no longer exists")
    }

    // ---------------------------------------------------------------- exercises

    @Test
    fun exercises_canBeAddedUpdatedAndDeleted() = runTest {
        val dayId = call(SharedDataContract.CREATE_PLAN, plan("PPL", day("Push", "Sat")))
            .getJSONArray("days").getJSONObject(0).getLong("id")

        val exId = call(SharedDataContract.ADD_EXERCISE, ex("Bench", 4, 8).put("dayId", dayId)).getLong("exerciseId")
        call(SharedDataContract.UPDATE_EXERCISE, ex("Incline Bench", 3, 12, "42,5").put("exerciseId", exId))
        val updated = exerciseDao.rows.value.single()
        assertEquals("Incline Bench", updated.name)
        assertEquals(12, updated.reps)
        assertEquals(42.5, updated.weightKg!!, 0.0)
        assertEquals(dayId, updated.workoutDayId)

        call(SharedDataContract.DELETE_EXERCISE, JSONObject().put("exerciseId", exId))
        assertTrue(exerciseDao.rows.value.isEmpty())
    }

    @Test
    fun addExercise_toMissingDay_orWithBadReps_isRejected() = runTest {
        expectError(SharedDataContract.ADD_EXERCISE, ex("Bench").put("dayId", 999), "no longer exists")
        val dayId = call(SharedDataContract.CREATE_PLAN, plan("PPL", day("Push", "Sat")))
            .getJSONArray("days").getJSONObject(0).getLong("id")
        expectError(SharedDataContract.ADD_EXERCISE, ex("Bench", reps = "abc").put("dayId", dayId), "reps")
        assertFalse(exerciseDao.rows.value.any())
    }

    // ---------------------------------------------------------------- misc

    @Test
    fun unknownMethod_andBrokenJson_areErrors() = runTest {
        try { service.handle("dropTables", null); fail() } catch (e: SharedDataException) { }
        try { service.handle(SharedDataContract.ADD_EXERCISE, "{not json"); fail() } catch (e: SharedDataException) { }
    }

    @Test
    fun parseWeekday_acceptsFullAndShortNames() {
        assertEquals(Weekday.SATURDAY, SharedDataService.parseWeekday("Sat"))
        assertEquals(Weekday.MONDAY, SharedDataService.parseWeekday("monday"))
        assertNull(SharedDataService.parseWeekday("Mo"))
        assertNull(SharedDataService.parseWeekday(null))
    }
}
