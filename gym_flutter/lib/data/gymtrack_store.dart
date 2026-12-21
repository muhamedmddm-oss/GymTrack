import 'dart:async';

import 'package:flutter/material.dart';

import 'gymtrack_bridge.dart';
import 'gymtrack_models.dart';

/// One exercise to save, as typed in the Flutter forms.
class ExerciseInput {
  final String name;
  final int sets;
  final int reps;
  final double? weightKg;

  const ExerciseInput({required this.name, required this.sets, required this.reps, this.weightKg});

  Map<String, dynamic> toJson() => {
        'name': name,
        'sets': sets,
        'reps': reps,
        if (weightKg != null) 'weightKg': weightKg,
      };
}

/// One day of a new plan. [weekday] is "Sat" … "Fri".
class DayInput {
  final String name;
  final String weekday;
  final List<ExerciseInput> exercises;

  const DayInput({required this.name, required this.weekday, required this.exercises});

  Map<String, dynamic> toJson() => {
        'name': name,
        'weekday': weekday,
        'exercises': [for (final e in exercises) e.toJson()],
      };
}

/// A day the GymTrack app created for a saved plan.
class SavedDay {
  final int id;
  final String name;

  /// "SATURDAY" … "FRIDAY".
  final String weekday;

  const SavedDay(this.id, this.name, this.weekday);
}

/// What every Flutter screen reads and writes.
///
/// It holds NO database of its own: [snapshot] is the latest copy read from the GymTrack app's
/// Room database, and every write goes straight to that database through [GymTrackBridge].
/// It reloads when the database changes (in either app) and when this app comes back to the front.
class GymTrackStore extends ChangeNotifier with WidgetsBindingObserver {
  GymTrackStore({GymTrackBridge bridge = const GymTrackBridge()}) : _bridge = bridge;

  final GymTrackBridge _bridge;
  StreamSubscription<void>? _changes;
  bool _started = false;
  int _loadId = 0;

  GymSnapshot snapshot = GymSnapshot.empty;

  /// True until the first read finished (successfully or not).
  bool loading = true;

  /// Set when the last read failed, e.g. GymTrack is not installed.
  GymTrackException? error;

  /// Starts listening for changes and loads the data once. Safe to call more than once.
  Future<void> start() {
    if (!_started) {
      _started = true;
      WidgetsBinding.instance.addObserver(this);
      _changes = _bridge.changes.listen((_) => refresh(), onError: (_) {});
    }
    return refresh();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    // Catch changes made in GymTrack while this app was in the background.
    if (state == AppLifecycleState.resumed) refresh();
  }

  Future<void> refresh() async {
    final id = ++_loadId;
    try {
      final json = await _bridge.call('getSnapshot');
      if (id != _loadId) return; // a newer load already started
      snapshot = GymSnapshot.fromJson(json);
      error = null;
    } on GymTrackException catch (e) {
      if (id != _loadId) return;
      error = e;
    }
    loading = false;
    notifyListeners();
  }

  // ------------------------------------------------------------------ writes
  // Each write throws GymTrackException with a message the screen can show, then reloads.

  Future<void> saveProfile({
    required String name,
    required int age,
    required double heightCm,
    required double weightKg,
  }) =>
      _write('saveProfile', {'name': name, 'age': age, 'heightCm': heightCm, 'weightKg': weightKg});

  /// Creates a plan with its days and exercises in one transaction and returns the new days.
  Future<List<SavedDay>> createPlan(String name, List<DayInput> days) async {
    final result = await _write('createPlan', {
      'name': name,
      'days': [for (final d in days) d.toJson()],
    });
    final list = result['days'];
    return [
      if (list is List)
        for (final d in list.whereType<Map>())
          SavedDay((d['id'] as num).toInt(), '${d['name']}', '${d['weekday']}'),
    ];
  }

  Future<void> renamePlan(int planId, String name) => _write('renamePlan', {'planId': planId, 'name': name});

  Future<void> deletePlan(int planId) => _write('deletePlan', {'planId': planId});

  Future<void> addExercise(int dayId, ExerciseInput e) => _write('addExercise', {'dayId': dayId, ...e.toJson()});

  Future<void> updateExercise(int exerciseId, ExerciseInput e) =>
      _write('updateExercise', {'exerciseId': exerciseId, ...e.toJson()});

  Future<void> deleteExercise(int exerciseId) => _write('deleteExercise', {'exerciseId': exerciseId});

  Future<Map<String, dynamic>> _write(String method, Map<String, dynamic> args) async {
    final result = await _bridge.call(method, args);
    await refresh(); // the change event will also arrive; this makes the screen update at once
    return result;
  }

  // ------------------------------------------------------------------ navigation

  /// Opens the AI Coach screen of the GymTrack app.
  Future<void> openCoach() => _bridge.open(GymTrackScreen.coach);

  /// Opens the GymTrack app on the workout of [dayId], or on its Workout screen when null.
  Future<void> openWorkout(int? dayId) => _bridge.open(GymTrackScreen.workout, dayId: dayId);

  /// The day "Go To Start" should open from a just-saved plan: today's day, else the first one.
  SavedDay? pickStartDay(List<SavedDay> days) {
    if (days.isEmpty) return null;
    for (final d in days) {
      if (d.weekday == snapshot.today) return d;
    }
    return days.first;
  }

  @override
  void dispose() {
    _changes?.cancel();
    if (_started) WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }
}

/// Gives every screen below it access to the store: `GymTrackScope.of(context)`.
/// Screens that call `of` rebuild whenever the store changes.
class GymTrackScope extends InheritedNotifier<GymTrackStore> {
  const GymTrackScope({super.key, required GymTrackStore store, required super.child})
      : super(notifier: store);

  static GymTrackStore of(BuildContext context) {
    final scope = context.dependOnInheritedWidgetOfExactType<GymTrackScope>();
    assert(scope != null, 'GymTrackScope is missing above this widget');
    return scope!.notifier!;
  }

  /// Same store, without rebuilding when it changes (for button handlers).
  static GymTrackStore read(BuildContext context) =>
      context.getInheritedWidgetOfExactType<GymTrackScope>()!.notifier!;
}

/// Shows a GymTrack error as a SnackBar.
void showGymTrackError(BuildContext context, Object error) {
  final text = error is GymTrackException ? error.message : 'Something went wrong';
  ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(text)));
}
