import 'package:flutter/material.dart';
import 'package:gym/data/gymtrack_models.dart';
import 'package:gym/data/gymtrack_store.dart';
import 'package:gym/mainpage.dart';
import 'package:gym/themes/color.dart';

class ProfileData {
  final String name;
  final int age;
  final double weightKg;
  final double heightCm;

  const ProfileData({
    required this.name,
    required this.age,
    required this.weightKg,
    required this.heightCm,
  });
}

class ProfileSetupPage extends StatefulWidget {
  final void Function(ProfileData data)? onSaved;

  /// Saved profile to edit (from the shared database); null for a new user.
  final ProfileInfo? initial;

  /// true: go back after saving (Edit Profile). false: continue to the main page (first setup).
  final bool closeOnSave;

  const ProfileSetupPage({super.key, this.onSaved, this.initial, this.closeOnSave = false});

  @override
  State<ProfileSetupPage> createState() => _ProfileSetupPageState();
}

class _ProfileSetupPageState extends State<ProfileSetupPage> {
  final _formKey = GlobalKey<FormState>();
  final _name = TextEditingController();
  final _age = TextEditingController();
  final _weight = TextEditingController();
  final _height = TextEditingController();
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    final p = widget.initial;
    if (p != null) {
      _name.text = p.name;
      if (p.age != null) _age.text = '${p.age}';
      if (p.weightKg != null) _weight.text = _fmt(p.weightKg!);
      if (p.heightCm != null) _height.text = _fmt(p.heightCm!);
    }
  }

  String _fmt(double v) => v.toStringAsFixed(v % 1 == 0 ? 0 : 1);

  // Saves into the GymTrack app's database, so both apps see the same profile.
  Future<void> _save() async {
    if (_saving || !_formKey.currentState!.validate()) return;
    final data = ProfileData(
      name: _name.text.trim(),
      age: double.parse(_age.text).round(),
      weightKg: double.parse(_weight.text),
      heightCm: double.parse(_height.text),
    );
    setState(() => _saving = true);
    try {
      await GymTrackScope.read(context).saveProfile(
        name: data.name,
        age: data.age,
        heightCm: data.heightCm,
        weightKg: data.weightKg,
      );
    } catch (e) {
      if (mounted) {
        setState(() => _saving = false);
        showGymTrackError(context, e);
      }
      return;
    }
    if (!mounted) return;
    setState(() => _saving = false);
    widget.onSaved?.call(data);
    if (widget.closeOnSave) {
      Navigator.pop(context);
    } else {
      Navigator.pushReplacement(context, MaterialPageRoute(builder: (context) => const Mainpage()));
    }
  }

  @override
  void dispose() {
    _name.dispose();
    _age.dispose();
    _weight.dispose();
    _height.dispose();
    super.dispose();
  }

  // حقل واحد بيتكرر 4 مرات
  Widget _field(
    String label,
    TextEditingController ctrl,
    String hint, {
    bool number = false,
  }) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            label,
            style: const TextStyle(
              color: AppColors.textPrimary,
              fontWeight: FontWeight.w600,
            ),
          ),
          const SizedBox(height: 8),
          TextFormField(
            controller: ctrl,
            keyboardType: number ? TextInputType.number : TextInputType.name,
            style: const TextStyle(color: AppColors.textPrimary),
            cursorColor: AppColors.setupPrimary,
            validator: (v) {
              if (v == null || v.trim().isEmpty) return 'Required';
              if (number && double.tryParse(v) == null) return 'Enter a number';
              return null;
            },
            decoration: InputDecoration(
              hintText: hint,
              hintStyle: const TextStyle(color: AppColors.textSecondary),
              filled: true,
              fillColor: AppColors.setupField,
              border: OutlineInputBorder(
                borderRadius: BorderRadius.circular(14),
                borderSide: BorderSide.none,
              ),
              focusedBorder: OutlineInputBorder(
                borderRadius: BorderRadius.circular(14),
                borderSide: const BorderSide(color: AppColors.setupPrimary),
              ),
            ),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: AppColors.setupBackground,
      body: SafeArea(
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(24),
          child: Form(
            key: _formKey,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text(
                  "Let's Get To Know You",
                  style: TextStyle(
                    color: AppColors.textPrimary,
                    fontSize: 28,
                    fontWeight: FontWeight.bold,
                  ),
                ),
                const SizedBox(height: 6),
                const Text(
                  'Enter your information to personalize your journey.',
                  style: TextStyle(color: AppColors.textSecondary),
                ),
                const SizedBox(height: 24),
                _field('Full Name', _name, 'Enter your full name'),
                _field('Age', _age, 'Enter your age', number: true),
                _field('Weight (kg)', _weight, 'Example: 75', number: true),
                _field('Height (cm)', _height, 'Example: 175', number: true),
                const SizedBox(height: 8),

                const SizedBox(height: 12),

                const SizedBox(height: 24),
                SizedBox(
                  width: double.infinity,
                  height: 52,
                  child: ElevatedButton(
                    onPressed: _saving ? null : _save,
                    style: ElevatedButton.styleFrom(
                      backgroundColor: AppColors.setupPrimary,
                      foregroundColor: Colors.black,
                      shape: RoundedRectangleBorder(
                        borderRadius: BorderRadius.circular(26),
                      ),
                    ),
                    child: const Text(
                      'Save My Profile',
                      style: TextStyle(
                        fontSize: 16,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
