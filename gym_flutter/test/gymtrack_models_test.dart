
import 'package:flutter_test/flutter_test.dart';
import 'package:gym/data/gymtrack_models.dart';void main() {
  test('plannedWeekdays returns unique days in week order', () {
    final snapshot = GymSnapshot(
      plans: [
        PlanInfo(
          id: 1,
          name: 'PPL',
          days: [
            DayInfo(
              id: 1,
              name: 'Legs',
              weekday: 'FRIDAY',
              weekdayShort: 'Fri',
            ),
            DayInfo(
              id: 2,
              name: 'Push',
              weekday: 'SATURDAY',
              weekdayShort: 'Sat',
            ),
          ],
        ),
        PlanInfo(
          id: 2,
          name: 'Upper',
          days: [
            DayInfo(
              id: 3,
              name: 'Pull',
              weekday: 'MONDAY',
              weekdayShort: 'Mon',
            ),
            DayInfo(
              id: 4,
              name: 'Push',
              weekday: 'SATURDAY',
              weekdayShort: 'Sat',
            ),
          ],
        ),
      ],
    );

    expect(snapshot.plannedWeekdays, ['Sat', 'Mon', 'Fri']);
  });
}
