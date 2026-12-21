import 'package:flutter/material.dart';
import 'package:gym/data/gymtrack_store.dart';
import 'package:gym/mainpage.dart';
import 'package:gym/profileSetup.dart';
import 'package:gym/splashscreen.dart';
import 'package:gym/themes/color.dart';
import 'package:smooth_page_indicator/smooth_page_indicator.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatefulWidget {
  /// Lets tests pass a store with a fake bridge.
  final GymTrackStore? store;

  const MyApp({super.key, this.store});

  @override
  State<MyApp> createState() => _MyAppState();
}

class _MyAppState extends State<MyApp> {
  final PageController controller = PageController();

  int currentIndex = 0;

  // The data shared with the GymTrack app (its Room database), for every screen.
  late final GymTrackStore store = widget.store ?? GymTrackStore();

  @override
  void initState() {
    super.initState();
    store.start();
  }

  @override
  void dispose() {
    controller.dispose();
    if (widget.store == null) store.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return GymTrackScope(
      store: store,
      child: MaterialApp(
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
                        // A profile already saved (here or in the GymTrack app) skips setup.
                        final hasProfile = store.snapshot.profile != null;
                        Navigator.push(
                          context,
                          MaterialPageRoute(
                            builder: (context) => hasProfile
                                ? const Mainpage()
                                : const ProfileSetupPage(),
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
      ),
    );
  }
}
