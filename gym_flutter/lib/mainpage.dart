import 'package:flutter/material.dart';
import 'package:gym/homepage.dart';
import 'package:gym/myplan.dart';
import 'package:gym/profile.dart';
import 'package:gym/themes/color.dart';
import 'package:gym/workoutplan.dart';

class Mainpage extends StatefulWidget {
  const Mainpage({super.key});

  @override
  State<Mainpage> createState() => _MainpageState();
}

class _MainpageState extends State<Mainpage> {
  int selectedIndex = 0;
  final List<Widget> pages = [
    const HomePage(userName: "mostafa", weightKg: 80, heightCm: 180),
    const WorkoutPlanPage(),
    MyPlanPage(
      planName: "Push Pull Legs",
      days: [
        {
          'name': 'Push',
          'weekday': 'Sat',
          'exercises': [
            {'name': 'Bench Press', 'sets': 4, 'reps': 10},
            {'name': 'Shoulder Press', 'sets': 3, 'reps': 12},
            {'name': 'Triceps Pushdown', 'sets': 3, 'reps': 15},
          ],
        },
        {
          'name': 'Pull',
          'weekday': 'Mon',
          'exercises': [
            {'name': 'Lat Pulldown', 'sets': 4, 'reps': 10},
            {'name': 'Barbell Row', 'sets': 4, 'reps': 8},
            {'name': 'Biceps Curl', 'sets': 3, 'reps': 12},
          ],
        },
        {
          'name': 'Legs',
          'weekday': 'Wed',
          'exercises': [
            {'name': 'Squat', 'sets': 4, 'reps': 8},
            {'name': 'Leg Press', 'sets': 3, 'reps': 12},
            {'name': 'Calf Raise', 'sets': 4, 'reps': 15},
          ],
        },
      ],
    ),
    const ProfilePage(
      name: "mostafa",
      age: 20,
      weightKg: 80,
      heightCm: 180,
      trainingDays: ['P', 'P', 'L'],
    ),
  ];
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: pages[selectedIndex],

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
