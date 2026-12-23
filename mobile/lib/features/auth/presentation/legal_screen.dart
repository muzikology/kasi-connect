import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/states.dart';
import '../data/auth_repository.dart';

class LegalScreen extends ConsumerWidget {
  const LegalScreen({super.key, required this.privacy});

  final bool privacy;

  @override
  Widget build(BuildContext context, WidgetRef ref) => Scaffold(
    appBar: AppBar(
      title: Text(privacy ? context.l10n.privacy : context.l10n.terms),
    ),
    body: ref
        .watch(legalProvider)
        .when(
          loading: () => const Loading(),
          error: (error, _) => ErrorState(
            error: error,
            onRetry: () => ref.invalidate(legalProvider),
          ),
          data: (legal) => Narrow(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: Text(privacy ? legal.privacy : legal.terms),
            ),
          ),
        ),
  );
}
