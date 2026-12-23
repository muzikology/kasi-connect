import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/states.dart';
import '../../discovery/domain/models.dart';
import '../../discovery/presentation/business_screen.dart';

/// One period per day; returns the new week, or null if cancelled.
Future<List<OpeningPeriod>?> showHoursEditor(
  BuildContext context,
  List<OpeningPeriod> current,
) => Navigator.of(context).push(
  MaterialPageRoute<List<OpeningPeriod>>(
    builder: (_) => _HoursEditor(current: current),
  ),
);

class _HoursEditor extends StatefulWidget {
  const _HoursEditor({required this.current});

  final List<OpeningPeriod> current;

  @override
  State<_HoursEditor> createState() => _HoursEditorState();
}

class _HoursEditorState extends State<_HoursEditor> {
  late final Map<int, (String, String)> _week = {
    for (final p in widget.current) p.day: (p.opens, p.closes),
  };

  Future<void> _pick(int day, {required bool opening}) async {
    final (opens, closes) = _week[day]!;
    final parts = (opening ? opens : closes).split(':');
    final picked = await showTimePicker(
      context: context,
      initialTime: TimeOfDay(
        hour: int.parse(parts[0]),
        minute: int.parse(parts[1]),
      ),
    );
    if (picked == null) return;
    final time =
        '${picked.hour.toString().padLeft(2, '0')}:${picked.minute.toString().padLeft(2, '0')}';
    setState(() => _week[day] = opening ? (time, closes) : (opens, time));
  }

  @override
  Widget build(BuildContext context) {
    final s = context.l10n;
    return Scaffold(
      appBar: AppBar(title: Text(s.editHours)),
      bottomNavigationBar: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: FilledButton(
            onPressed: () => Navigator.pop(context, [
              for (var day = 1; day <= 7; day++)
                if (_week[day] case (final opens, final closes))
                  OpeningPeriod(day, opens, closes),
            ]),
            child: Text(s.save),
          ),
        ),
      ),
      body: Narrow(
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Notice(text: s.overnightHelp),
            for (var day = 1; day <= 7; day++) ...[
              SwitchListTile(
                title: Text(dayName(context, day)),
                value: _week.containsKey(day),
                onChanged: (open) => setState(() {
                  if (open) {
                    _week[day] = ('08:00', '17:00');
                  } else {
                    _week.remove(day);
                  }
                }),
              ),
              if (_week[day] case (final opens, final closes))
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 16),
                  child: Row(
                    spacing: 12,
                    children: [
                      Expanded(
                        child: OutlinedButton(
                          onPressed: () => _pick(day, opening: true),
                          child: Text('${s.opens} $opens'),
                        ),
                      ),
                      Expanded(
                        child: OutlinedButton(
                          onPressed: () => _pick(day, opening: false),
                          child: Text('${s.closes} $closes'),
                        ),
                      ),
                    ],
                  ),
                ),
            ],
          ],
        ),
      ),
    );
  }
}
