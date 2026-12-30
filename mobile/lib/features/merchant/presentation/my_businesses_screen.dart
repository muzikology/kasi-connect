import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/states.dart';
import '../data/merchant_repository.dart';

String statusText(BuildContext context, String status) => switch (status) {
  'PENDING_REVIEW' => context.l10n.statusPending,
  'PUBLISHED' => context.l10n.statusPublished,
  'REJECTED' => context.l10n.statusRejected,
  'SUSPENDED' => context.l10n.statusSuspended,
  _ => context.l10n.statusDraft,
};

class MyBusinessesScreen extends ConsumerWidget {
  const MyBusinessesScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final s = context.l10n;
    return Scaffold(
      appBar: AppBar(title: Text(s.myBusinesses)),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () async {
          await context.push('/add-business');
          ref.invalidate(myBusinessesProvider);
        },
        icon: const Icon(Icons.add_business),
        label: Text(s.addBusiness),
      ),
      body: Column(
        children: [
          Card(
            margin: const EdgeInsets.fromLTRB(16, 12, 16, 0),
            child: ListTile(
              leading: const Icon(Icons.volunteer_activism_outlined),
              title: Text(s.myRecommendations),
              trailing: const Icon(Icons.chevron_right),
              onTap: () => context.push('/my-recommendations'),
            ),
          ),
          Expanded(
            child: ref
                .watch(myBusinessesProvider)
                .when(
                  loading: () => const Loading(),
                  error: (error, _) => ErrorState(
                    error: error,
                    onRetry: () => ref.invalidate(myBusinessesProvider),
                  ),
                  data: (businesses) => businesses.isEmpty
                      ? MessageState(
                          icon: Icons.storefront,
                          title: s.noBusinessTitle,
                          body: s.noBusinessBody,
                        )
                      : Narrow(
                          child: ListView(
                            padding: const EdgeInsets.fromLTRB(16, 16, 16, 96),
                            children: [
                              for (final business in businesses)
                                Padding(
                                  padding: const EdgeInsets.only(bottom: 12),
                                  child: Card(
                                    child: ListTile(
                                      title: Text(business.name),
                                      subtitle: Text(
                                        [
                                          statusText(context, business.status),
                                          if (business.confirmationDue)
                                            s.confirmDue,
                                        ].join('\n'),
                                      ),
                                      trailing: const Icon(Icons.chevron_right),
                                      onTap: () async {
                                        await context.push(
                                          '/my-businesses/${business.id}',
                                        );
                                        ref.invalidate(myBusinessesProvider);
                                      },
                                    ),
                                  ),
                                ),
                            ],
                          ),
                        ),
                ),
          ),
        ],
      ),
    );
  }
}
