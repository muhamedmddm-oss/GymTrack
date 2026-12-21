import 'package:flutter/material.dart';
import 'package:gym/data/gymtrack_store.dart';
import 'package:gym/homepage.dart';
import 'package:gym/myplan.dart';
import 'package:gym/profile.dart';
import 'package:gym/profileSetup.dart';
import 'package:gym/themes/color.dart';
import 'package:gym/workoutplan.dart';

class Mainpage extends StatefulWidget {
  const Mainpage({super.key});

  @override
  State<Mainpage> createState() => _MainpageState();
}

class _MainpageState extends State<Mainpage> {
  int selectedIndex = 0;

  // The tabs read the data shared with the GymTrack app (no hard-coded values any more).
  Widget _page(GymTrackStore store) {
    final data = store.snapshot;
    final profile = data.profile;
    switch (selectedIndex) {
      case 0:
        return HomePage(
          userName: profile?.name ?? '',
          weightKg: profile?.weightKg ?? 0,
          heightCm: profile?.heightCm ?? 0,
          weeklyWorkouts: data.weeklySessions,
          totalSessions: data.totalSessions,
          lastWorkout: data.lastWorkout?.summary,
          onTabSelected: (i) => setState(() => selectedIndex = i),
          onOpenCoach: () => _open(store.openCoach),
        );
      case 1:
        return const WorkoutPlanPage();
      case 2:
        return const MyPlanPage();
      default:
        return ProfilePage(
          name: profile?.name ?? '',
          age: profile?.age ?? 0,
          weightKg: profile?.weightKg ?? 0,
          heightCm: profile?.heightCm ?? 0,
          trainingDays: data.plannedWeekdays,
          onEdit: () => Navigator.push(
            context,
            MaterialPageRoute(
              builder: (_) => ProfileSetupPage(initial: profile, closeOnSave: true),
            ),
          ),
        );
    }
  }

  Future<void> _open(Future<void> Function() open) async {
    try {
      await open();
    } catch (e) {
      if (mounted) showGymTrackError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final store = GymTrackScope.of(context);
    return Scaffold(
      body: Column(
        children: [
          if (store.error != null) _ErrorBanner(store: store),
          Expanded(child: _page(store)),
        ],
      ),

      bottomNavigationBar: BottomNavigationBar(
        currentIndex: selectedIndex,
        selectedItemColor: AppColors.primary,
        backgroundColor: AppColors.background,
        unselectedItemColor: AppColors.textPrimary,

        onTap: (index) {
          setState(() {
            selectedIndex = index;
          });
        },

        items: const [
          BottomNavigationBarItem(icon: Icon(Icons.home), label: 'Home'),
          BottomNavigationBarItem(
            icon: Icon(Icons.search),
            label: 'Work out plan',
          ),
          BottomNavigationBarItem(icon: Icon(Icons.sports_martial_arts), label: 'Plan'),
          BottomNavigationBarItem(icon: Icon(Icons.person), label: 'Profile'),
        ],
      ),
    );
  }
}

/// Shown when the GymTrack app (which holds the shared data) cannot be reached.
class _ErrorBanner extends StatelessWidget {
  final GymTrackStore store;

  const _ErrorBanner({required this.store});

  @override
  Widget build(BuildContext context) {
    return Material(
      color: AppColors.danger,
      child: SafeArea(
        bottom: false,
        child: ListTile(
          dense: true,
          leading: const Icon(Icons.sync_problem, color: Colors.white),
          title: Text(
            store.error!.notInstalled
                ? 'Install the GymTrack app to save and load your data.'
                : store.error!.message,
            style: const TextStyle(color: Colors.white),
          ),
          trailing: TextButton(
            onPressed: store.refresh,
            child: const Text('Retry', style: TextStyle(color: Colors.white)),
          ),
        ),
      ),
    );
  }
}
