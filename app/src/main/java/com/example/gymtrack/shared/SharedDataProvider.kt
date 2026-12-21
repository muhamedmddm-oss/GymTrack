package com.example.gymtrack.shared

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import android.util.Log
import androidx.room.withTransaction
import com.example.gymtrack.data.GymTrackData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Shares GymTrack's ONE Room database with the GymTrack Flutter app (see [SharedDataContract]).
 *
 * Why a ContentProvider:
 *  - Each Android app has its own private storage, so the Flutter app cannot open gymtrack.db itself.
 *    Copying the database would create a second, diverging copy. The provider keeps a single owner.
 *  - It runs inside this app's process, so it uses the same Room instance as the Compose screens:
 *    writes from either app are serialized by Room, and the Compose screens' Flows update immediately.
 *  - Android starts this app's process on demand, so it also works when GymTrack is closed, offline.
 *  - It is protected by a signature permission: only apps signed with the same certificate may call it.
 *
 * Only call() is supported (JSON in / JSON out). query/insert/update/delete are not exposed, so no
 * caller can bypass the repositories' rules with raw SQL.
 */
class SharedDataProvider : ContentProvider() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val service: SharedDataService by lazy {
        val app = requireNotNull(context).applicationContext
        val db = GymTrackData.database(app)
        SharedDataService(
            profiles = GymTrackData.profiles(app),
            workouts = GymTrackData.workouts(app),
            exercises = GymTrackData.exercises(app),
            sessions = GymTrackData.sessions(app).asStatsSource(),
            inTransaction = { block -> db.withTransaction { block() } }
        )
    }

    override fun onCreate(): Boolean {
        val app = context?.applicationContext ?: return false
        // Tell observers (the Flutter app) whenever ANY table changes, whichever app made the change.
        // Room's invalidation tracker sees writes from the Compose screens and from this provider alike.
        scope.launch {
            try {
                GymTrackData.database(app).invalidationTracker
                    .createFlow(*SHARED_TABLES, emitInitialState = false)
                    .collect { app.contentResolver.notifyChange(SharedDataContract.CONTENT_URI, null) }
            } catch (e: Exception) {
                Log.e(TAG, "Change notifications stopped", e)
            }
        }
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        // call() is NOT protected by android:permission automatically: check the caller ourselves.
        val callerIsThisApp = Binder.getCallingUid() == Process.myUid()
        val granted = callerIsThisApp ||
            context?.checkCallingPermission(SharedDataContract.PERMISSION) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            throw SecurityException("Caller needs ${SharedDataContract.PERMISSION}")
        }

        val json = extras?.getString(SharedDataContract.KEY_JSON)
        return try {
            // Binder thread: blocking here never touches the UI thread of either app.
            val result = runBlocking(Dispatchers.IO) { service.handle(method, json) }
            Bundle().apply { putString(SharedDataContract.KEY_RESULT, result.toString()) }
        } catch (e: SharedDataException) {
            Bundle().apply { putString(SharedDataContract.KEY_ERROR, e.message) }
        } catch (e: IllegalArgumentException) {
            // Repository rules (require(...)), e.g. "Saturday is already used".
            Bundle().apply { putString(SharedDataContract.KEY_ERROR, e.message ?: "Invalid request") }
        } catch (e: Exception) {
            Log.e(TAG, "Shared data call $method failed", e)
            Bundle().apply { putString(SharedDataContract.KEY_ERROR, "GymTrack could not complete the request") }
        }
    }

    // Raw table access is deliberately not offered (see the class comment).
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("Use call()")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Use call()")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Use call()")

    private companion object {
        const val TAG = "SharedDataProvider"
        val SHARED_TABLES = arrayOf(
            "user_profile", "workout_plans", "workout_days", "exercises",
            "workout_sessions", "session_exercises", "session_sets"
        )
    }
}
