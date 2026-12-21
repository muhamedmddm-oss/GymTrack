package com.example.gym

import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine

class MainActivity : FlutterActivity() {
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        // Shared data + navigation with the GymTrack Kotlin app (see GymTrackBridge.kt).
        GymTrackBridge(applicationContext).register(flutterEngine.dartExecutor.binaryMessenger)
    }
}
