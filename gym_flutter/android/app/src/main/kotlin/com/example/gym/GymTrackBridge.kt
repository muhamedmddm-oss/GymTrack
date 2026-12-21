package com.example.gym

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.util.concurrent.Executors

/**
 * Native side of the link between this Flutter app and the GymTrack Kotlin app (com.example.gymtrack).
 *
 *  - Data:       ContentResolver.call() on GymTrack's SharedDataProvider. The Kotlin app owns the ONE
 *                Room database; this app never keeps a copy, it reads and writes through the provider.
 *  - Changes:    a ContentObserver on the provider's URI, forwarded to Dart as an event stream.
 *  - Navigation: an explicit Intent (package com.example.gymtrack) with gymtrack://open/... data.
 *
 * The strings below must match com.example.gymtrack.shared.SharedDataContract in the Kotlin app.
 */
class GymTrackBridge(private val context: Context) {

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var observer: ContentObserver? = null

    fun register(messenger: BinaryMessenger) {
        MethodChannel(messenger, METHOD_CHANNEL).setMethodCallHandler(::onMethodCall)
        EventChannel(messenger, EVENT_CHANNEL).setStreamHandler(object : EventChannel.StreamHandler {
            override fun onListen(arguments: Any?, events: EventChannel.EventSink) = startObserving(events)
            override fun onCancel(arguments: Any?) = stopObserving()
        })
    }

    private fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "isInstalled" -> result.success(isGymTrackInstalled())
            "call" -> callProvider(call.argument<String>("method"), call.argument<String>("json"), result)
            "open" -> open(call.argument<String>("destination"), call.argument<Number>("dayId")?.toLong(), result)
            else -> result.notImplemented()
        }
    }

    // ---------------------------------------------------------------- data

    private fun callProvider(method: String?, json: String?, result: MethodChannel.Result) {
        if (method == null) {
            result.error("BAD_REQUEST", "Missing method", null)
            return
        }
        // Binder calls can block (the provider may start GymTrack's process): never on the UI thread.
        io.execute {
            try {
                val extras = Bundle().apply { putString(KEY_JSON, json ?: "{}") }
                val answer = context.contentResolver.call(CONTENT_URI, method, null, extras)
                val error = answer?.getString(KEY_ERROR)
                val value = answer?.getString(KEY_RESULT)
                main.post {
                    when {
                        answer == null -> result.error(NOT_INSTALLED, "GymTrack is not installed", null)
                        error != null -> result.error("GYMTRACK_ERROR", error, null)
                        else -> result.success(value ?: "{}")
                    }
                }
            } catch (e: SecurityException) {
                main.post { result.error(PERMISSION_DENIED, PERMISSION_MESSAGE, null) }
            } catch (e: IllegalArgumentException) {
                // "Unknown authority": the GymTrack app is not installed.
                main.post { result.error(NOT_INSTALLED, "GymTrack is not installed", null) }
            } catch (e: Exception) {
                main.post { result.error("GYMTRACK_ERROR", e.message ?: "GymTrack did not answer", null) }
            }
        }
    }

    private fun startObserving(events: EventChannel.EventSink) {
        stopObserving()
        val o = object : ContentObserver(main) {
            override fun onChange(selfChange: Boolean) {
                events.success("changed")
            }
        }
        try {
            context.contentResolver.registerContentObserver(CONTENT_URI, true, o)
            observer = o
        } catch (e: SecurityException) {
            // GymTrack not installed (or permission missing): Dart still reloads when the app resumes.
            events.error(NOT_INSTALLED, e.message, null)
        }
    }

    private fun stopObserving() {
        observer?.let { context.contentResolver.unregisterContentObserver(it) }
        observer = null
    }

    // ---------------------------------------------------------------- navigation

    private fun open(destination: String?, dayId: Long?, result: MethodChannel.Result) {
        if (destination != DEST_COACH && destination != DEST_WORKOUT) {
            result.error("BAD_REQUEST", "Unknown destination: $destination", null)
            return
        }
        val uri = Uri.Builder().scheme(SCHEME).authority(HOST).appendPath(destination).apply {
            if (dayId != null && dayId > 0) appendQueryParameter(PARAM_DAY_ID, dayId.toString())
        }.build()

        // Explicit (setPackage): only the GymTrack app can receive it.
        // NEW_TASK: GymTrack opens in its own task; its MainActivity is singleTask, so a running
        // GymTrack is brought to the front and receives the link in onNewIntent (no duplicate).
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .setPackage(GYMTRACK_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            result.success(true)
        } catch (e: ActivityNotFoundException) {
            result.error(NOT_INSTALLED, "GymTrack is not installed", null)
        }
    }

    private fun isGymTrackInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(GYMTRACK_PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    private companion object {
        const val METHOD_CHANNEL = "com.example.gym/gymtrack"
        const val EVENT_CHANNEL = "com.example.gym/gymtrack_changes"

        // ---- must match SharedDataContract in the GymTrack Kotlin app
        const val GYMTRACK_PACKAGE = "com.example.gymtrack"
        val CONTENT_URI: Uri = Uri.parse("content://com.example.gymtrack.shared/data")
        const val KEY_JSON = "json"
        const val KEY_RESULT = "result"
        const val KEY_ERROR = "error"
        const val SCHEME = "gymtrack"
        const val HOST = "open"
        const val DEST_COACH = "coach"
        const val DEST_WORKOUT = "workout"
        const val PARAM_DAY_ID = "dayId"

        const val NOT_INSTALLED = "NOT_INSTALLED"
        const val PERMISSION_DENIED = "PERMISSION_DENIED"
        const val PERMISSION_MESSAGE =
            "No access to GymTrack data. Install GymTrack first, then reinstall this app (both must be signed with the same key)."
    }
}
