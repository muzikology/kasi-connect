import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/location/place.dart';
import '../../../core/theme/app_theme.dart';
import '../../../core/widgets/states.dart';
import '../../discovery/data/discovery_repository.dart';
import '../../discovery/presentation/business_card.dart';
import '../../discovery/presentation/place_picker.dart';

const _categoryIcons = {
  'food': Icons.restaurant,
  'groceries': Icons.local_grocery_store,
  'beauty': Icons.content_cut,
  'clothing': Icons.checkroom,
  'home-services': Icons.handyman,
  'motor': Icons.local_car_wash,
  'tech': Icons.phone_android,
  'other': Icons.more_horiz,
};

class HomeScreen extends ConsumerWidget {
  const HomeScreen({super.key});

  void _explore(BuildContext context, WidgetRef ref, {String? categoryId}) {
    ref
        .read(filtersProvider.notifier)
        .apply(SearchFilters(categoryId: categoryId));
    context.go('/explore');
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final feed = ref.watch(homeFeedProvider);
    final categories = ref.watch(categoriesProvider).value ?? const [];
    final place = ref.watch(placeProvider);
    final theme = Theme.of(context);

    return Scaffold(
      body: RefreshIndicator(
        onRefresh: () async {
          ref.invalidate(categoriesProvider);
          ref.invalidate(homeFeedProvider);
        },
        child: ListView(
          padding: EdgeInsets.zero,
          children: [
            _Hero(
              placeLabel: placeLabel(context, place),
              onPlace: () => showPlacePicker(context),
              onSearch: () => _explore(context, ref),
            ),
            Narrow(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    if (categories.isNotEmpty)
                      SizedBox(
                        height: 104,
                        child: ListView(
                          scrollDirection: Axis.horizontal,
                          children: [
                            for (final c in categories.where(
                              (c) => c.parentId == null,
                            ))
                              _CategoryTile(
                                icon: _categoryIcons[c.slug] ?? Icons.store,
                                label: c.name,
                                onTap: () =>
                                    _explore(context, ref, categoryId: c.id),
                              ),
                          ],
                        ),
                      ),
                    Padding(
                      padding: const EdgeInsets.symmetric(vertical: 8),
                      child: Row(
                        children: [
                          Expanded(
                            child: Text(
                              place == null
                                  ? context.l10n.newOnKasiConnect
                                  : context.l10n.nearYou,
                              style: theme.textTheme.titleLarge?.copyWith(
                                fontWeight: FontWeight.w800,
                              ),
                            ),
                          ),
                          TextButton(
                            onPressed: () => _explore(context, ref),
                            child: Text(context.l10n.seeAll),
                          ),
                        ],
                      ),
                    ),
                    ...feed.when(
                      loading: () => const [Loading()],
                      error: (error, _) => [
                        ErrorState(
                          error: error,
                          onRetry: () => ref.invalidate(homeFeedProvider),
                        ),
                      ],
                      data: (data) => [
                        if (data.stale) const OfflineBanner(),
                        if (data.value.items.isEmpty)
                          MessageState(
                            icon: Icons.storefront,
                            title: context.l10n.noResultsTitle,
                            body: context.l10n.noResultsBody,
                          ),
                        for (final business in data.value.items)
                          Padding(
                            padding: const EdgeInsets.only(bottom: 16),
                            child: BusinessCard(business: business),
                          ),
                      ],
                    ),
                    Card(
                      color: theme.colorScheme.secondaryContainer,
                      child: Padding(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 24,
                          vertical: 22,
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.center,
                          children: [
                            Text(
                              context.l10n.listBannerTitle,
                              style: theme.textTheme.titleMedium?.copyWith(
                                fontWeight: FontWeight.w800,
                              ),
                              textAlign: TextAlign.center,
                            ),
                            const SizedBox(height: 4),
                            Text(
                              context.l10n.listBannerBody,
                              textAlign: TextAlign.center,
                            ),
                            const SizedBox(height: 12),
                            FilledButton(
                              onPressed: () => context.push('/my-businesses'),
                              child: Text(context.l10n.listBannerAction),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Hero extends StatelessWidget {
  const _Hero({
    required this.placeLabel,
    required this.onPlace,
    required this.onSearch,
  });

  final String placeLabel;
  final VoidCallback onPlace;
  final VoidCallback onSearch;

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          colors: [AppTheme.forestGreen, AppTheme.deepGreen],
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
        ),
        borderRadius: BorderRadius.vertical(bottom: Radius.circular(32)),
      ),
      padding: EdgeInsets.fromLTRB(
        20,
        MediaQuery.paddingOf(context).top + 12,
        20,
        24,
      ),
      child: Narrow(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Padding(
              padding: const EdgeInsets.only(bottom: 12),
              child: Wrap(
                spacing: 12,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  ClipRRect(
                    borderRadius: BorderRadius.circular(16),
                    child: Image.asset(
                      'assets/icon/icon.png',
                      width: 58,
                      height: 58,
                      semanticLabel: context.l10n.appTitle,
                    ),
                  ),
                  const Text(
                    'KasiConnect',
                    style: TextStyle(
                      color: Colors.white,
                      fontSize: 20,
                      fontWeight: FontWeight.w800,
                    ),
                  ),
                ],
              ),
            ),
            ActionChip(
              avatar: const Icon(Icons.place, color: AppTheme.ink, size: 18),
              label: Text(placeLabel),
              backgroundColor: AppTheme.amber,
              labelStyle: const TextStyle(
                color: AppTheme.ink,
                fontWeight: FontWeight.w700,
              ),
              side: BorderSide.none,
              onPressed: onPlace,
            ),
            const SizedBox(height: 16),
            Text(
              context.l10n.heroTitle,
              style: const TextStyle(
                color: Colors.white,
                fontSize: 30,
                height: 1.15,
                fontWeight: FontWeight.w800,
              ),
            ),
            const SizedBox(height: 6),
            Text(
              context.l10n.heroSubtitle,
              style: const TextStyle(color: Color(0xFFD8E8DD), fontSize: 15),
            ),
            const SizedBox(height: 18),
            Material(
              color: Colors.white,
              borderRadius: BorderRadius.circular(16),
              child: InkWell(
                borderRadius: BorderRadius.circular(16),
                onTap: onSearch,
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Row(
                    children: [
                      const Icon(Icons.search, color: AppTheme.forestGreen),
                      const SizedBox(width: 12),
                      Expanded(child: Text(context.l10n.searchHint)),
                    ],
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _CategoryTile extends StatelessWidget {
  const _CategoryTile({
    required this.icon,
    required this.label,
    required this.onTap,
  });

  final IconData icon;
  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => SizedBox(
    width: 88,
    child: InkWell(
      borderRadius: BorderRadius.circular(16),
      onTap: onTap,
      child: Column(
        children: [
          const SizedBox(height: 4),
          CircleAvatar(
            radius: 27,
            backgroundColor: Theme.of(context).colorScheme.secondaryContainer,
            child: Icon(icon, color: AppTheme.deepGreen),
          ),
          const SizedBox(height: 6),
          Text(
            label,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
            textAlign: TextAlign.center,
            style: Theme.of(context).textTheme.labelSmall,
          ),
        ],
      ),
    ),
  );
}
