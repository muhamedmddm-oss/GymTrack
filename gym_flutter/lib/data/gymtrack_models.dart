// Data read from the GymTrack app's shared Room database (JSON from SharedDataProvider).
// These classes only describe the data: the GymTrack app stays its single owner.

class ProfileInfo {
  final int id;
  final String name;
  final int? age;
  final double? heightCm;
  final double? weightKg;
  final int trainingDaysPerWeek;

  const ProfileInfo({
    required this.id,
    required this.name,
    this.age,
    this.heightCm,
    this.weightKg,
    this.trainingDaysPerWeek = 0,
  });

  factory ProfileInfo.fromJson(Map<String, dynamic> j) => ProfileInfo(
        id: _int(j['id']) ?? 0,
        name: j['name'] as String? ?? '',
        age: _int(j['age']),
        heightCm: _double(j['heightCm']),
        weightKg: _double(j['weightKg']),
        trainingDaysPerWeek: _int(j['trainingDaysPerWeek']) ?? 0,
      );
}

class ExerciseInfo {
  final int id;
  final String name;
  final int sets;
  final int reps;
  final double? weightKg;

  const ExerciseInfo({
    required this.id,
    required this.name,
    required this.sets,
    required this.reps,
    this.weightKg,
  });

  factory ExerciseInfo.fromJson(Map<String, dynamic> j) => ExerciseInfo(
        id: _int(j['id']) ?? 0,
        name: j['name'] as String? ?? '',
        sets: _int(j['sets']) ?? 0,
        reps: _int(j['reps']) ?? 0,
        weightKg: _double(j['weightKg']),
      );
}

class DayInfo {
  final int id;
  final String name;

  /// "SATURDAY" … "FRIDAY" (the Kotlin app's Weekday enum).
  final String weekday;

  /// "Sat" … "Fri".
  final String weekdayShort;
  final List<ExerciseInfo> exercises;

  const DayInfo({
    required this.id,
    required this.name,
    required this.weekday,
    required this.weekdayShort,
    this.exercises = const [],
  });

  factory DayInfo.fromJson(Map<String, dynamic> j) => DayInfo(
        id: _int(j['id']) ?? 0,
        name: j['name'] as String? ?? '',
        weekday: j['weekday'] as String? ?? '',
        weekdayShort: j['weekdayShort'] as String? ?? '',
        exercises: _list(j['exercises']).map(ExerciseInfo.fromJson).toList(),
      );
}

class PlanInfo {
  final int id;
  final String name;
  final List<DayInfo> days;

  const PlanInfo({required this.id, required this.name, this.days = const []});

  factory PlanInfo.fromJson(Map<String, dynamic> j) => PlanInfo(
        id: _int(j['id']) ?? 0,
        name: j['name'] as String? ?? '',
        days: _list(j['days']).map(DayInfo.fromJson).toList(),
      );
}

class LastWorkoutInfo {
  final int sessionId;
  final String dayName;
  final String planName;
  final int durationMinutes;

  const LastWorkoutInfo({
    required this.sessionId,
    required this.dayName,
    required this.planName,
    required this.durationMinutes,
  });

  factory LastWorkoutInfo.fromJson(Map<String, dynamic> j) => LastWorkoutInfo(
        sessionId: _int(j['sessionId']) ?? 0,
        dayName: j['dayName'] as String? ?? '',
        planName: j['planName'] as String? ?? '',
        durationMinutes: _int(j['durationMinutes']) ?? 0,
      );

  /// "Push · 45 min · PPL", the text shown on the Home screen.
  String get summary => '$dayName · $durationMinutes min · $planName';
}

/// Everything the Flutter screens show, read in one consistent call.
class GymSnapshot {
  final ProfileInfo? profile;
  final List<PlanInfo> plans;
  final int totalSessions;
  final int weeklySessions;
  final LastWorkoutInfo? lastWorkout;

  /// Today's weekday as the Kotlin app sees it ("SATURDAY" …).
  final String today;

  const GymSnapshot({
    this.profile,
    this.plans = const [],
    this.totalSessions = 0,
    this.weeklySessions = 0,
    this.lastWorkout,
    this.today = '',
  });

  static const empty = GymSnapshot();

  factory GymSnapshot.fromJson(Map<String, dynamic> j) {
    final stats = (j['stats'] as Map?)?.cast<String, dynamic>() ?? const {};
    final profile = j['profile'];
    final last = stats['lastWorkout'];
    return GymSnapshot(
      profile: profile is Map ? ProfileInfo.fromJson(profile.cast<String, dynamic>()) : null,
      plans: _list(j['plans']).map(PlanInfo.fromJson).toList(),
      totalSessions: _int(stats['totalSessions']) ?? 0,
      weeklySessions: _int(stats['weeklySessions']) ?? 0,
      lastWorkout: last is Map ? LastWorkoutInfo.fromJson(last.cast<String, dynamic>()) : null,
      today: j['today'] as String? ?? '',
    );
  }

  /// All planned days, today's first: the day "Go To Start" opens when no new plan is given.
  DayInfo? get todayOrNextDay {
    final days = [for (final p in plans) ...p.days];
    if (days.isEmpty) return null;
    for (final d in days) {
      if (d.weekday == today) return d;
    }
    return days.first;
  }

  /// Weekdays of all planned days, in week order (Sat … Fri), without duplicates.
  List<String> get plannedWeekdays {
    const order = ['Sat', 'Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri'];
    final set = {for (final p in plans) for (final d in p.days) d.weekdayShort};
    return order.where(set.contains).toList();
  }
}

int? _int(Object? v) => v is num ? v.toInt() : (v is String ? int.tryParse(v) : null);

double? _double(Object? v) => v is num ? v.toDouble() : (v is String ? double.tryParse(v) : null);

List<Map<String, dynamic>> _list(Object? v) =>
    v is List ? v.whereType<Map>().map((e) => e.cast<String, dynamic>()).toList() : const [];
