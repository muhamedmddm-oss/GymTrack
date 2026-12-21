package com.example.gymtrack
import com.example.gymtrack.navigation.AppNavHost
import com.example.gymtrack.navigation.ExternalDestination
import com.example.gymtrack.navigation.ExternalLinks
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import android.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.gymtrack.ui.theme.GymTrackTheme

class MainActivity : ComponentActivity() {

    /** Screen requested by the Flutter app (gymtrack://open/...), consumed by AppNavHost. */
    private val externalDestination = MutableStateFlow<ExternalDestination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only a fresh launch carries a new request; after a rotation the same intent must not re-navigate.
        if (savedInstanceState == null) {
            externalDestination.value = ExternalLinks.fromIntent(intent)
        }
        // Dark system bars: the whole app (HomeScreen + workout screens) has a dark background.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            GymTrackTheme {
                val destination by externalDestination.collectAsStateWithLifecycle()
                AppNavHost(
                    externalDestination = destination,
                    onExternalDestinationHandled = { externalDestination.value = null }
                )
            }

        }
    }

    /** launchMode="singleTask": when GymTrack is already running, new links arrive here (no duplicate app). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ExternalLinks.fromIntent(intent)?.let { externalDestination.value = it }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    GymTrackTheme {
        Greeting("Android")
    }
}