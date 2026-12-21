package com.example.gymtrack.shared

import android.net.Uri

/**
 * The public contract between GymTrack (this Kotlin app) and other apps of the same developer,
 * such as the GymTrack Flutter app (package com.example.gym).
 *
 * 1. DATA: the ONE Room database of this app is shared through [SharedDataProvider].
 *    - Access requires [PERMISSION], a *signature* permission: only apps signed with the same key can use it.
 *    - Every operation is a ContentProvider.call(method, null, extras) with a JSON string in [KEY_JSON];
 *      the answer is a Bundle with [KEY_RESULT] (JSON) or [KEY_ERROR] (a message for the user).
 *    - Writes go through the SAME repositories and validators as the Compose screens, so both apps follow
 *      the same rules (plan limits, archiving of used days, exercise limits).
 *    - After every change in the database (from either app) the provider calls notifyChange([CONTENT_URI]).
 *
 * 2. NAVIGATION: other apps open a screen of this app with an explicit Intent (ACTION_VIEW) whose data is
 *      gymtrack://open/coach
 *      gymtrack://open/workout              -> Workout plans
 *      gymtrack://open/workout?dayId=12     -> Active Workout (start / resume) for day 12
 *
 * The Flutter app keeps a copy of these strings in gym_flutter/android/.../GymTrackBridge.kt.
 */
object SharedDataContract {

    const val AUTHORITY = "com.example.gymtrack.shared"
    const val PERMISSION = "com.example.gymtrack.permission.SHARED_DATA"
    val CONTENT_URI: Uri = Uri.parse("content://$AUTHORITY/data")

    // ---- call() methods
    const val GET_SNAPSHOT = "getSnapshot"
    const val SAVE_PROFILE = "saveProfile"
    const val CREATE_PLAN = "createPlan"
    const val RENAME_PLAN = "renamePlan"
    const val DELETE_PLAN = "deletePlan"
    const val ADD_EXERCISE = "addExercise"
    const val UPDATE_EXERCISE = "updateExercise"
    const val DELETE_EXERCISE = "deleteExercise"

    // ---- Bundle keys
    const val KEY_JSON = "json"
    const val KEY_RESULT = "result"
    const val KEY_ERROR = "error"

    // ---- deep links
    const val SCHEME = "gymtrack"
    const val HOST = "open"
    const val DEST_COACH = "coach"
    const val DEST_WORKOUT = "workout"
    const val PARAM_DAY_ID = "dayId"
}
