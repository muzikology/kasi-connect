import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/states.dart';

class ListingChoiceScreen extends ConsumerWidget {
  const ListingChoiceScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final s = context.l10n;
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(s.addLocalBusiness)),
      body: Narrow(
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Text(s.addLocalBusinessBody, style: theme.textTheme.bodyLarge),
            const SizedBox(height: 16),
            _ChoiceCard(
              icon: Icons.storefront_outlined,
              title: s.ownOrManageBusiness,
              description: s.ownOrManageBusinessBody,
              action: s.registerMyBusiness,
              color: AppTheme.forestGreen,
              onTap: () => context.push('/my-businesses/new'),
            ),
            const SizedBox(height: 12),
            _ChoiceCard(
              icon: Icons.volunteer_activism_outlined,
              title: s.recommendLocalBusiness,
              description: s.recommendLocalBusinessBody,
              action: s.recommendBusiness,
              color: theme.colorScheme.secondary,
              onTap: () => context.push('/recommendations/new'),
            ),
            const SizedBox(height: 12),
            OutlinedButton.icon(
              onPressed: () => context.push('/recommendations/claim'),
              icon: const Icon(Icons.verified_outlined),
              label: Text(s.haveBusinessInvitation),
            ),
          ],
        ),
      ),
    );
  }
}

class _ChoiceCard extends StatelessWidget {
  const _ChoiceCard({
    required this.icon,
    required this.title,
    required this.description,
    required this.action,
    required this.color,
    required this.onTap,
  });

  final IconData icon;
  final String title;
  final String description;
  final String action;
  final Color color;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => Card(
    clipBehavior: Clip.antiAlias,
    child: InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            CircleAvatar(
              backgroundColor: color.withValues(alpha: 0.12),
              foregroundColor: color,
              child: Icon(icon),
            ),
            const SizedBox(height: 12),
            Text(
              title,
              style: Theme.of(context).textTheme.titleMedium
                  ?.copyWith(fontWeight: FontWeight.w800),
            ),
            const SizedBox(height: 4),
            Text(description),
            const SizedBox(height: 12),
            Align(
              alignment: Alignment.centerRight,
              child: TextButton.icon(
                onPressed: onTap,
                icon: const Icon(Icons.arrow_forward),
                label: Text(action),
              ),
            ),
          ],
        ),
      ),
    ),
  );
}
