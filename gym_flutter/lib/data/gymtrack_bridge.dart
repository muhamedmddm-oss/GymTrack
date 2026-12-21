import 'dart:convert';

import 'package:flutter/services.dart';

/// A request the GymTrack app refused or could not do. [message] is safe to show to the user.
class GymTrackException implements Exception {
  /// NOT_INSTALLED, PERMISSION_DENIED, GYMTRACK_ERROR or BAD_REQUEST.
  final String code;
  final String message;

  const GymTrackException(this.code, this.message);

  bool get notInstalled => code == 'NOT_INSTALLED';

  @override
  String toString() => message;
}

/// Screens of the GymTrack (Kotlin) app this app can open.
enum GymTrackScreen { coach, workout }

/// Thin wrapper over the platform channels of GymTrackBridge.kt (Android side).
///
/// Data: every call goes to the GymTrack app's ContentProvider, which owns the ONE Room database.
/// Navigation: [open] launches the GymTrack app on a given screen.
class GymTrackBridge {
  static const MethodChannel _channel = MethodChannel('com.example.gym/gymtrack');
  static const EventChannel _changes = EventChannel('com.example.gym/gymtrack_changes');

  const GymTrackBridge();

  /// Emits whenever the shared database changes (from this app OR from the GymTrack app).
  Stream<void> get changes => _changes.receiveBroadcastStream().map((_) {});

  Future<bool> isInstalled() async => await _channel.invokeMethod<bool>('isInstalled') ?? false;

  /// Calls one operation of SharedDataProvider (see SharedDataContract.kt) and returns its JSON result.
  Future<Map<String, dynamic>> call(String method, [Map<String, dynamic> args = const {}]) async {
    try {
      final result = await _channel.invokeMethod<String>('call', {
        'method': method,
        'json': jsonEncode(args),
      });
      final decoded = jsonDecode(result ?? '{}');
      return decoded is Map ? decoded.cast<String, dynamic>() : <String, dynamic>{};
    } on PlatformException catch (e) {
      throw GymTrackException(e.code, e.message ?? 'GymTrack did not answer');
    } on MissingPluginException {
      // Not running on Android (e.g. tests or desktop): behave like "not installed".
      throw const GymTrackException('NOT_INSTALLED', 'GymTrack is only available on Android');
    }
  }

  /// Opens the GymTrack app on [screen]. For [GymTrackScreen.workout] a [dayId] starts that day's
  /// workout; without it the Workout plans screen opens.
  Future<void> open(GymTrackScreen screen, {int? dayId}) async {
    try {
      await _channel.invokeMethod<bool>('open', {
        'destination': screen.name,
        'dayId': dayId,
      });
    } on PlatformException catch (e) {
      throw GymTrackException(e.code, e.message ?? 'Could not open GymTrack');
    } on MissingPluginException {
      throw const GymTrackException('NOT_INSTALLED', 'GymTrack is only available on Android');
    }
  }
}
