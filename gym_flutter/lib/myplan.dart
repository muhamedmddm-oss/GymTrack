import 'package:flutter/material.dart';
import 'package:gym/data/gymtrack_models.dart';
import 'package:gym/data/gymtrack_store.dart';
import 'package:gym/themes/color.dart';

/// Plans saved in the shared database (made here or in the GymTrack app).
class MyPlanPage extends StatelessWidget {
  const MyPlanPage({super.key});

  Future<void> _run(BuildContext context, Future<void> Function() action) async {
    try {
      await action();
    } catch (e) {
      if (context.mounted) showGymTrackError(context, e);
    }
  }

  Future<void> _confirmDeletePlan(BuildContext context, PlanInfo plan) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (c) => AlertDialog(
        title: Text('Delete "${plan.name}"?'),
        content: const Text('It will be removed from both apps. Workout history is kept.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(c, false), child: const Text('Cancel')),
          TextButton(
            onPressed: () => Navigator.pop(c, true),
            child: const Text('Delete', style: TextStyle(color: AppColors.danger)),
          ),
        ],
      ),
    );
    if (ok == true && context.mounted) {
      await _run(context, () => GymTrackScope.read(context).deletePlan(plan.id));
    }
  }

  Future<void> _editExercise(BuildContext context, ExerciseInfo e) async {
    final input = await showDialog<ExerciseInput>(
      context: context,
      builder: (_) => _ExerciseDialog(exercise: e),
    );
    if (input != null && context.mounted) {
      await _run(context, () => GymTrackScope.read(context).updateExercise(e.id, input));
    }
  }

  @override
  Widget build(BuildContext context) {
    final store = GymTrackScope.of(context);
    final plans = store.snapshot.plans;

    return Scaffold(
      backgroundColor: AppColors.background,
      appBar: AppBar(
        backgroundColor: AppColors.background,
        foregroundColor: AppColors.textPrimary,
        title: const Text('My Plan'),
      ),
      body: RefreshIndicator(
        onRefresh: store.refresh,
        child: ListView(
          padding: const EdgeInsets.all(20),
          children: [
            if (plans.isEmpty)
              Text(
                store.loading ? 'Loading…' : 'No plans yet. Create one in "Work out plan".',
                style: const TextStyle(color: AppColors.textSecondary),
              ),
            for (final plan in plans) ...[
              // اسم الجدول
              Row(
                children: [
                  Expanded(
                    child: Text(
                      plan.name,
                      style: const TextStyle(
                        color: AppColors.primary,
                        fontSize: 24,
                        fontWeight: FontWeight.bold,
                      ),
                    ),
                  ),
                  IconButton(
                    tooltip: 'Delete plan',
                    onPressed: () => _confirmDeletePlan(context, plan),
                    icon: const Icon(Icons.delete_outline, color: AppColors.danger),
                  ),
                ],
              ),
              const SizedBox(height: 16),

              // كل يوم
              for (final day in plan.days)
                Container(
                  margin: const EdgeInsets.only(bottom: 14),
                  padding: const EdgeInsets.all(14),
                  decoration: BoxDecoration(
                    color: AppColors.card,
                    borderRadius: BorderRadius.circular(14),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '${day.name} (${day.weekdayShort})',
                        style: const TextStyle(
                          color: AppColors.textPrimary,
                          fontSize: 18,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                      const SizedBox(height: 8),

                      // التمارين
                      for (final e in day.exercises)
                        Row(
                          children: [
                            Expanded(
                              child: Text(
                                '${e.name}  -  ${e.sets} x ${e.reps}',
                                style: const TextStyle(color: AppColors.textSecondary),
                              ),
                            ),
                            IconButton(
                              tooltip: 'Edit exercise',
                              visualDensity: VisualDensity.compact,
                              onPressed: () => _editExercise(context, e),
                              icon: const Icon(Icons.edit_outlined, color: AppColors.textSecondary, size: 20),
                            ),
                            IconButton(
                              tooltip: 'Delete exercise',
                              visualDensity: VisualDensity.compact,
                              onPressed: () => _run(
                                context,
                                () => GymTrackScope.read(context).deleteExercise(e.id),
                              ),
                              icon: const Icon(Icons.delete_outline, color: AppColors.danger, size: 20),
                            ),
                          ],
                        ),
                    ],
                  ),
                ),
              const SizedBox(height: 10),
            ],
          ],
        ),
      ),
    );
  }
}

class _ExerciseDialog extends StatefulWidget {
  final ExerciseInfo exercise;

  const _ExerciseDialog({required this.exercise});

  @override
  State<_ExerciseDialog> createState() => _ExerciseDialogState();
}

class _ExerciseDialogState extends State<_ExerciseDialog> {
  late final _name = TextEditingController(text: widget.exercise.name);
  late final _sets = TextEditingController(text: '${widget.exercise.sets}');
  late final _reps = TextEditingController(text: '${widget.exercise.reps}');

  @override
  void dispose() {
    _name.dispose();
    _sets.dispose();
    _reps.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('Edit exercise'),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          TextField(controller: _name, decoration: const InputDecoration(labelText: 'Name')),
          TextField(
            controller: _sets,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(labelText: 'Sets'),
          ),
          TextField(
            controller: _reps,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(labelText: 'Reps'),
          ),
        ],
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('Cancel')),
        TextButton(
          onPressed: () => Navigator.pop(
            context,
            // GymTrack validates the values and explains any problem.
            ExerciseInput(
              name: _name.text.trim(),
              sets: int.tryParse(_sets.text.trim()) ?? 0,
              reps: int.tryParse(_reps.text.trim()) ?? 0,
              weightKg: widget.exercise.weightKg, // keep the weight set in GymTrack
            ),
          ),
          child: const Text('Save'),
        ),
      ],
    );
  }
}
