import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gym/data/gymtrack_bridge.dart';
import 'package:gym/data/gymtrack_models.dart';
import 'package:gym/data/gymtrack_store.dart';
import 'package:gym/homepage.dart';
import 'package:gym/main.dart';
import 'package:gym/mainpage.dart';
import 'package:gym/workoutplan.dart';

/// Stands in for the GymTrack app: records calls and answers like SharedDataProvider.
class FakeBridge implements GymTrackBridge {
  Map<String, dynamic> snapshot;
  bool installed;
  final calls = <String, Map<String, dynamic>>{};
  final opened = <String>[];
  final changeEvents = StreamController<void>.broadcast();

  FakeBridge(this.snapshot, {this.installed = true});

  @override
  Stream<void> get changes => changeEvents.stream;

  @override
  Future<bool> isInstalled() async => installed;

  @override
  Future<Map<String, dynamic>> call(String method, [Map<String, dynamic> args = const {}]) async {
    if (!installed) throw const GymTrackException('NOT_INSTALLED', 'GymTrack is not installed');
    calls[method] = args;
    switch (method) {
      case 'getSnapshot':
        return snapshot;
      case 'createPlan':
        return {
          'planId': 9,
          'days': [
            {'id': 91, 'name': 'Push', 'weekday': 'SATURDAY'},
            {'id': 92, 'name': 'Pull', 'weekday': 'SUNDAY'},
          ],
        };
      default:
        return {};
    }
  }

  @override
  Future<void> open(GymTrackScreen screen, {int? dayId}) async {
    opened.add(dayId == null ? screen.name : '${screen.name}:$dayId');
  }
}

Map<String, dynamic> sampleSnapshot({String today = 'SUNDAY'}) => {
      'profile': {'id': 1, 'name': 'Youssef', 'age': 21, 'heightCm': 178, 'weightKg': 74.5, 'trainingDaysPerWeek': 3},
      'plans': [
        {
          'id': 3,
          'name': 'PPL',
          'days': [
            {
              'id': 31,
              'name': 'Push',
              'weekday': 'SATURDAY',
              'weekdayShort': 'Sat',
              'exercises': [
                {'id': 311, 'name': 'Bench Press', 'sets': 4, 'reps': 10, 'weightKg': 60},
              ],
            },
            {'id': 32, 'name': 'Legs', 'weekday': 'MONDAY', 'weekdayShort': 'Mon', 'exercises': []},
          ],
        },
      ],
      'stats': {
        'totalSessions': 12,
        'weeklySessions': 2,
        'lastWorkout': {'sessionId': 5, 'dayName': 'Push', 'planName': 'PPL', 'durationMinutes': 47, 'endTime': 1},
      },
      'today': today,
    };

Future<GymTrackStore> pumpMain(WidgetTester tester, FakeBridge bridge) async {
  useBigScreen(tester);
  final store = GymTrackStore(bridge: bridge);
  await store.start();
  await tester.pumpWidget(
    GymTrackScope(store: store, child: const MaterialApp(home: Mainpage())),
  );
  await tester.pump();
  return store;
}

/// A tall, wide window: the test font draws every letter as a wide square, and
/// lazy lists only build what is on screen.
void useBigScreen(WidgetTester tester) {
  tester.view.devicePixelRatio = 1;
  tester.view.physicalSize = const Size(700, 2400);
  addTearDown(tester.view.reset);
}

void main() {
  test('snapshot JSON from GymTrack is read correctly', () {
    final s = GymSnapshot.fromJson(sampleSnapshot());
    expect(s.profile!.name, 'Youssef');
    expect(s.profile!.weightKg, 74.5);
    expect(s.plans.single.days.first.exercises.single.name, 'Bench Press');
    expect(s.totalSessions, 12);
    expect(s.weeklySessions, 2);
    expect(s.lastWorkout!.summary, 'Push · 47 min · PPL');
    expect(s.plannedWeekdays, ['Sat', 'Mon']);
    expect(GymSnapshot.fromJson(const {}).profile, isNull);
  });

  testWidgets('Home shows the shared data and the Coach button opens GymTrack Coach', (tester) async {
    final bridge = FakeBridge(sampleSnapshot());
    await pumpMain(tester, bridge);

    expect(find.text('Welcome back, Youssef'), findsOneWidget);
    expect(find.text('74.5 kg'), findsOneWidget);
    expect(find.text('12'), findsOneWidget);
    expect(find.text('Push · 47 min · PPL'), findsOneWidget);

    await tester.tap(find.text('GYM Track Coach'));
    await tester.pump();
    expect(bridge.opened, ['coach']);
  });

  testWidgets('a change in the database (from either app) refreshes the screen', (tester) async {
    final bridge = FakeBridge(sampleSnapshot());
    await pumpMain(tester, bridge);

    bridge.snapshot = sampleSnapshot()..['profile'] = {'id': 1, 'name': 'Omar', 'age': 21, 'heightCm': 178, 'weightKg': 70};
    bridge.changeEvents.add(null);
    await tester.pump();
    await tester.pump();

    expect(find.text('Welcome back, Omar'), findsOneWidget);
  });

  testWidgets('Go To Start saves the plan once and opens the workout of today', (tester) async {
    useBigScreen(tester);
    final bridge = FakeBridge(sampleSnapshot(today: 'SUNDAY'));
    final store = GymTrackStore(bridge: bridge);
    await store.start();
    await tester.pumpWidget(
      GymTrackScope(store: store, child: const MaterialApp(home: WorkoutPlanPage())),
    );

    // Fill: plan name, 2 days, names, weekdays, one exercise each.
    await tester.enterText(find.byType(TextField).first, 'My PPL');
    await tester.tap(find.text('2').first);
    await tester.pump();
    final dayNames = find.widgetWithText(TextFormField, 'Day name (Push, Pull, Legs...)');
    await tester.enterText(dayNames.at(0), 'Push');
    await tester.enterText(dayNames.at(1), 'Pull');
    await tester.tap(find.text('Sat').at(0));
    await tester.tap(find.text('Sun').at(1));
    final exNames = find.widgetWithText(TextFormField, 'Exercise name');
    await tester.enterText(exNames.at(0), 'Bench');
    await tester.enterText(exNames.at(1), 'Row');
    await tester.pump();

    await tester.tap(find.text('Save Plan'));
    await tester.pumpAndSettle();
    final args = bridge.calls['createPlan']!;
    expect(args['name'], 'My PPL');
    expect((args['days'] as List).map((d) => d['weekday']), ['Sat', 'Sun']);
    expect(((args['days'] as List).first['exercises'] as List).single['name'], 'Bench');

    bridge.calls.clear();
    await tester.tap(find.text('Go To Start'));
    await tester.pumpAndSettle();
    expect(bridge.calls.containsKey('createPlan'), isFalse, reason: 'unchanged plan is not saved twice');
    expect(bridge.opened, ['workout:92'], reason: "today is Sunday → the Sunday day");
  });

  testWidgets('without GymTrack installed the app still runs and says what is missing', (tester) async {
    final bridge = FakeBridge(sampleSnapshot(), installed: false);
    await pumpMain(tester, bridge);
    expect(find.text('Install the GymTrack app to save and load your data.'), findsOneWidget);
    expect(find.byType(HomePage), findsOneWidget);
  });

  testWidgets('splash Start skips setup when a profile is already saved', (tester) async {
    useBigScreen(tester);
    final store = GymTrackStore(bridge: FakeBridge(sampleSnapshot()));
    await tester.pumpWidget(MyApp(store: store));
    await tester.pump();
    // Go to the last splash page, then Start.
    for (var i = 0; i < 5; i++) {
      await tester.drag(find.byType(PageView), const Offset(-500, 0));
      await tester.pumpAndSettle();
    }
    await tester.tap(find.text('Start'));
    await tester.pumpAndSettle();
    expect(find.byType(Mainpage), findsOneWidget);
  });
}
