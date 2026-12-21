package com.example.gymtrack.shared

import com.example.gymtrack.data.entity.WorkoutSessionEntity
import com.example.gymtrack.data.repository.ExerciseRepository
import com.example.gymtrack.data.repository.UserProfileRepository
import com.example.gymtrack.data.repository.WorkoutSessionRepository
import com.example.gymtrack.home.HomeStats
import com.example.gymtrack.workout.DayFormInput
import com.example.gymtrack.workout.ExerciseFormValidator
import com.example.gymtrack.workout.Weekday
import com.example.gymtrack.workout.WorkoutDayInput
import com.example.gymtrack.workout.WorkoutPlanValidator
import com.example.gymtrack.workout.WorkoutRepository
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/** A request that cannot be done; [message] is shown to the user of the other app. */
class SharedDataException(message: String) : Exception(message)

/** The 3 session numbers the other app shows. Small interface so tests can fake it. */
interface SessionStatsSource {
    suspend fun finishedCount(): Int
    suspend fun finishedBetween(from: Long, to: Long): Int
    suspend fun lastFinished(): WorkoutSessionEntity?
}

fun WorkoutSessionRepository.asStatsSource(): SessionStatsSource = object : SessionStatsSource {
    override suspend fun finishedCount() = observeFinishedSessionCount().first()
    override suspend fun finishedBetween(from: Long, to: Long) = observeFinishedSessionsBetween(from, to).first().size
    override suspend fun lastFinished() = observeLastFinishedSession().first()
}

/**
 * Every operation another app may do on the shared GymTrack data, as JSON in / JSON out.
 *
 * It owns NO data of its own: it only calls the same repositories and validators that the Compose
 * screens use, so a plan made in the Flutter app follows exactly the rules of one made here, and
 * deleting a plan that has workout history archives it instead of wiping that history.
 *
 * [inTransaction] runs a multi-step write atomically (Room's withTransaction in the app).
 */
class SharedDataService(
    private val profiles: UserProfileRepository,
    private val workouts: WorkoutRepository,
    private val exercises: ExerciseRepository,
    private val sessions: SessionStatsSource,
    private val inTransaction: suspend (suspend () -> Unit) -> Unit = { it() },
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    /** Dispatches a ContentProvider call. Throws [SharedDataException] for bad input. */
    suspend fun handle(method: String, json: String?): JSONObject {
        val input = parse(json)
        return when (method) {
            SharedDataContract.GET_SNAPSHOT -> snapshot()
            SharedDataContract.SAVE_PROFILE -> saveProfile(input)
            SharedDataContract.CREATE_PLAN -> createPlan(input)
            SharedDataContract.RENAME_PLAN -> renamePlan(input)
            SharedDataContract.DELETE_PLAN -> deletePlan(input)
            SharedDataContract.ADD_EXERCISE -> addExercise(input)
            SharedDataContract.UPDATE_EXERCISE -> updateExercise(input)
            SharedDataContract.DELETE_EXERCISE -> deleteExercise(input)
            else -> throw SharedDataException("Unknown operation: $method")
        }
    }

    // ---------------------------------------------------------------- read

    /** Everything the other app shows, read in one call so it is consistent. */
    suspend fun snapshot(): JSONObject {
        val now = clock()
        val weekStart = HomeStats.startOfWeekMillis(now)

        val profile = profiles.getProfile()?.let { p ->
            JSONObject()
                .put("id", p.id)
                .put("name", p.name)
                .put("age", p.age ?: JSONObject.NULL)
                .put("heightCm", p.heightCm ?: JSONObject.NULL)
                .put("weightKg", p.weightKg ?: JSONObject.NULL)
                .put("trainingDaysPerWeek", p.trainingDaysPerWeek)
        }

        val plans = JSONArray()
        workouts.observePlans().first().forEach { plan ->
            val days = JSONArray()
            plan.days.sortedBy { it.orderIndex }.forEach { day ->
                val list = JSONArray()
                exercises.getExercises(day.id).sortedBy { it.orderIndex }.forEach { e ->
                    list.put(
                        JSONObject()
                            .put("id", e.id)
                            .put("name", e.name)
                            .put("sets", e.sets)
                            .put("reps", e.reps)
                            .put("weightKg", e.weightKg ?: JSONObject.NULL)
                    )
                }
                days.put(
                    JSONObject()
                        .put("id", day.id)
                        .put("name", day.name)
                        .put("weekday", day.weekday.name)
                        .put("weekdayShort", day.weekday.shortName)
                        .put("exercises", list)
                )
            }
            plans.put(JSONObject().put("id", plan.id).put("name", plan.name).put("days", days))
        }

        val last = sessions.lastFinished()?.let { s ->
            JSONObject()
                .put("sessionId", s.id)
                .put("dayName", s.dayName)
                .put("planName", s.planName)
                .put("durationMinutes", s.durationSeconds / 60)
                .put("endTime", s.endTime ?: JSONObject.NULL)
        }

        val stats = JSONObject()
            .put("totalSessions", sessions.finishedCount())
            .put("weeklySessions", sessions.finishedBetween(weekStart, HomeStats.endOfWeekMillis(weekStart)))
            .put("lastWorkout", last ?: JSONObject.NULL)

        return JSONObject()
            .put("profile", profile ?: JSONObject.NULL)
            .put("plans", plans)
            .put("stats", stats)
            .put("today", HomeStats.todayOf(now).name)
            .put("generatedAt", now)
    }

    // ---------------------------------------------------------------- profile

    suspend fun saveProfile(input: JSONObject): JSONObject {
        val name = input.optString("name").trim()
        if (name.isEmpty()) throw SharedDataException("Enter your name")
        if (name.length > 50) throw SharedDataException("Name: at most 50 characters")

        // Same limits as the Kotlin onboarding form (GymProfile.kt).
        val age = optInt(input, "age")
        if (age != null && age !in 1..120) throw SharedDataException("Please enter a valid age.")
        val height = optDouble(input, "heightCm")
        if (height != null && height <= 0.0) throw SharedDataException("Please enter a valid height.")
        val weight = optDouble(input, "weightKg")
        if (weight != null && weight <= 0.0) throw SharedDataException("Please enter a valid weight.")

        // Not sent -> keep what is saved (the Flutter setup form has no training-days field).
        val days = optInt(input, "trainingDaysPerWeek")
            ?: profiles.getProfile()?.trainingDaysPerWeek
            ?: 0
        if (days !in 0..7) throw SharedDataException("Training days must be between 0 and 7")

        val id = profiles.saveProfile(name, height, weight, days, age)
        return JSONObject().put("profileId", id)
    }

    // ---------------------------------------------------------------- plans

    /**
     * Creates a plan with its days AND their exercises atomically:
     * {"name":"PPL","days":[{"name":"Push","weekday":"Sat","exercises":[{"name":"Bench","sets":4,"reps":10}]}]}
     * Weekdays may be "SATURDAY" or "Sat". Returns the new ids so the caller can open a day.
     */
    suspend fun createPlan(input: JSONObject): JSONObject {
        val name = input.optString("name").trim()
        val dayArray = input.optJSONArray("days") ?: JSONArray()

        val dayForms = (0 until dayArray.length()).map { i ->
            val day = dayArray.optJSONObject(i) ?: JSONObject()
            DayFormInput(day.optString("name").trim(), parseWeekday(day.optString("weekday")))
        }
        val validation = WorkoutPlanValidator.validate(name, dayForms)
        if (!validation.isValid) {
            val firstDayError = validation.dayErrors.withIndex()
                .firstOrNull { !it.value.isValid }
                ?.let { (i, d) -> "Day ${i + 1}: ${d.nameError ?: d.weekdayError}" }
            throw SharedDataException(validation.planNameError ?: validation.daysError ?: firstDayError ?: "Invalid plan")
        }

        // Validate every exercise BEFORE writing anything.
        val drafts = (0 until dayArray.length()).map { i ->
            val list = dayArray.optJSONObject(i)?.optJSONArray("exercises") ?: JSONArray()
            (0 until list.length()).map { j -> exerciseDraft(list.optJSONObject(j) ?: JSONObject(), "Day ${i + 1}: ") }
        }

        var planId = 0L
        val createdDays = JSONArray()
        inTransaction {
            planId = workouts.createPlan(name, dayForms.map { WorkoutDayInput(name = it.name, weekday = it.weekday!!) })
            val savedDays = workouts.getPlan(planId)?.days.orEmpty().sortedBy { it.orderIndex }
            savedDays.forEachIndexed { index, day ->
                drafts.getOrNull(index).orEmpty().forEach { d ->
                    exercises.addExercise(day.id, d.name, d.sets, d.reps, d.weightKg)
                }
                createdDays.put(JSONObject().put("id", day.id).put("name", day.name).put("weekday", day.weekday.name))
            }
        }
        return JSONObject().put("planId", planId).put("days", createdDays)
    }

    suspend fun renamePlan(input: JSONObject): JSONObject {
        val planId = requireId(input, "planId")
        val name = input.optString("name").trim()
        val plan = workouts.getPlan(planId) ?: throw SharedDataException("This plan no longer exists")

        val forms = plan.days.map { DayFormInput(it.name, it.weekday) }
        val validation = WorkoutPlanValidator.validate(name, forms)
        validation.planNameError?.let { throw SharedDataException(it) }

        workouts.updatePlan(
            planId,
            name,
            plan.days.sortedBy { it.orderIndex }.map { WorkoutDayInput(it.id, it.name, it.weekday) }
        )
        return JSONObject().put("planId", planId)
    }

    /** Same rule as the Compose screens: a plan with workout history is archived, not erased. */
    suspend fun deletePlan(input: JSONObject): JSONObject {
        val planId = requireId(input, "planId")
        workouts.getPlan(planId) ?: throw SharedDataException("This plan no longer exists")
        workouts.deletePlan(planId)
        return JSONObject().put("deleted", true)
    }

    // ---------------------------------------------------------------- exercises

    suspend fun addExercise(input: JSONObject): JSONObject {
        val dayId = requireId(input, "dayId")
        workouts.observeDay(dayId).first() ?: throw SharedDataException("This workout day no longer exists")
        val d = exerciseDraft(input)
        val id = exercises.addExercise(dayId, d.name, d.sets, d.reps, d.weightKg)
        return JSONObject().put("exerciseId", id)
    }

    suspend fun updateExercise(input: JSONObject): JSONObject {
        val id = requireId(input, "exerciseId")
        val current = exercises.getExercise(id) ?: throw SharedDataException("This exercise no longer exists")
        val d = exerciseDraft(input)
        exercises.updateExercise(current.copy(name = d.name, sets = d.sets, reps = d.reps, weightKg = d.weightKg))
        return JSONObject().put("exerciseId", id)
    }

    /** Past sessions keep their own copy of the exercise name, so history is not changed. */
    suspend fun deleteExercise(input: JSONObject): JSONObject {
        val id = requireId(input, "exerciseId")
        exercises.getExercise(id) ?: throw SharedDataException("This exercise no longer exists")
        exercises.deleteExercise(id)
        return JSONObject().put("deleted", true)
    }

    // ---------------------------------------------------------------- helpers

    private data class Draft(val name: String, val sets: Int, val reps: Int, val weightKg: Double?)

    /** Same validator as the "Add exercise" form of the Compose app. */
    private fun exerciseDraft(e: JSONObject, prefix: String = ""): Draft {
        val result = ExerciseFormValidator.validate(
            name = e.optString("name"),
            sets = e.opt("sets")?.toString().orEmpty(),
            reps = e.opt("reps")?.toString().orEmpty(),
            weight = e.opt("weightKg")?.takeUnless { it == JSONObject.NULL }?.toString().orEmpty()
        )
        val draft = result.draft
        if (draft == null) {
            val err = result.errors
            val message = err.name ?: err.sets ?: err.reps ?: err.weight ?: "Invalid exercise"
            val label = e.optString("name").trim().ifEmpty { "Exercise" }
            throw SharedDataException("$prefix$label: $message")
        }
        return Draft(draft.name, draft.sets, draft.reps, draft.weightKg)
    }

    private fun parse(json: String?): JSONObject = try {
        if (json.isNullOrBlank()) JSONObject() else JSONObject(json)
    } catch (e: Exception) {
        throw SharedDataException("Invalid request")
    }

    private fun requireId(input: JSONObject, key: String): Long =
        optLong(input, key)?.takeIf { it > 0 } ?: throw SharedDataException("Missing $key")

    private fun optLong(o: JSONObject, key: String): Long? = when (val v = o.opt(key)) {
        is Number -> v.toLong()
        is String -> v.trim().toLongOrNull()
        else -> null
    }

    private fun optInt(o: JSONObject, key: String): Int? = when (val v = o.opt(key)) {
        is Number -> v.toInt()
        is String -> v.trim().toDoubleOrNull()?.toInt()
        else -> null
    }

    private fun optDouble(o: JSONObject, key: String): Double? = when (val v = o.opt(key)) {
        is Number -> v.toDouble()
        is String -> v.trim().replace(',', '.').toDoubleOrNull()
        else -> null
    }

    companion object {
        /** "SATURDAY", "saturday" or "Sat" -> [Weekday.SATURDAY]; anything else -> null. */
        fun parseWeekday(text: String?): Weekday? {
            val t = text?.trim().orEmpty()
            return Weekday.entries.firstOrNull { it.name.equals(t, true) || it.shortName.equals(t, true) }
        }
    }
}
