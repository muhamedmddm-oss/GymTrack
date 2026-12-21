package com.example.gymtrack.navigation

import android.content.Intent
import com.example.gymtrack.shared.SharedDataContract

/** A screen another app (the GymTrack Flutter app) asked us to open. */
sealed interface ExternalDestination {
    /** The AI Coach screen. */
    data object Coach : ExternalDestination

    /** [dayId] given: Active Workout (start or resume) for that day. Null: the Workout plans screen. */
    data class Workout(val dayId: Long?) : ExternalDestination
}

object ExternalLinks {

    /** Reads gymtrack://open/coach or gymtrack://open/workout?dayId=N from an Intent; null for anything else. */
    fun fromIntent(intent: Intent?): ExternalDestination? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        val uri = intent.data ?: return null
        return parse(
            scheme = uri.scheme,
            host = uri.host,
            path = uri.pathSegments.firstOrNull(),
            dayId = uri.getQueryParameter(SharedDataContract.PARAM_DAY_ID)
        )
    }

    /** Pure parsing, unit-tested in ExternalLinksTest. Unknown or malformed links are ignored. */
    fun parse(scheme: String?, host: String?, path: String?, dayId: String?): ExternalDestination? {
        if (!scheme.equals(SharedDataContract.SCHEME, ignoreCase = true)) return null
        if (!host.equals(SharedDataContract.HOST, ignoreCase = true)) return null
        return when (path?.lowercase()) {
            SharedDataContract.DEST_COACH -> ExternalDestination.Coach
            SharedDataContract.DEST_WORKOUT -> ExternalDestination.Workout(dayId?.trim()?.toLongOrNull()?.takeIf { it > 0 })
            else -> null
        }
    }
}
