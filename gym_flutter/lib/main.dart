import 'package:flutter/material.dart';
import 'package:gym/homepage.dart';
import 'package:gym/profile.dart';
import 'package:gym/profileSetup.dart';
import 'package:gym/splashscreen.dart';
import 'package:gym/themes/color.dart';
import 'package:gym/workoutplan.dart';
import 'package:smooth_page_indicator/smooth_page_indicator.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatefulWidget {
  const MyApp({super.key});

  @override
  State<MyApp> createState() => _MyAppState();
}

class _MyAppState extends State<MyApp> {
  final PageController controller = PageController();

  int currentIndex = 0;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      home: SafeArea(
        child: Scaffold(
          backgroundColor: AppColors.background,
          body: 
         Column(
            children: [
              Expanded(
                child: PageView.builder(
                  controller: controller,
                  itemCount: pages.length,
                  onPageChanged: (index) {
                    setState(() {
                      currentIndex = index;
                    });
                  },
                  itemBuilder: (context, index) {
                    return splashscreens(
                      pages[index]["icon"]!,
                      pages[index]["text1"]!,
                      pages[index]["text2"]!,
                    );
                  },
                ),
              ),

              SmoothPageIndicator(
                controller: controller,
                count: pages.length,
                effect: ExpandingDotsEffect(
                  dotHeight: 10,
                  dotWidth: 10,
                  spacing: 8,
                  activeDotColor: AppColors.setupPrimary,
                  dotColor: AppColors.textSecondary,
                ),
              ),

              const SizedBox(height: 20),

              if (currentIndex == pages.length - 1)
                Builder(
                  builder: (context) {
                    return MaterialButton(
                      onPressed: () {
                        Navigator.push(
                          context,
                          MaterialPageRoute(
                            builder: (context) => ProfileSetupPage(),
                          ),
                        );
                      },
                      child: Container(
                        width: 150,
                        decoration: BoxDecoration(
                          color: AppColors.primary,
                          borderRadius: BorderRadius.circular(16),
                        ),
                        child: ListTile(
                          title: Text("Start"),
                          trailing: Icon(Icons.arrow_forward_ios),
                        ),
                      ),
                    );
                  },
                ),

              const SizedBox(height: 40),
            ],
          ),
        ),
      ),
    );
  }
}
