import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/location/place.dart';
import '../../../core/widgets/states.dart';
import '../../discovery/data/discovery_repository.dart';
import '../../discovery/presentation/business_card.dart';
import '../../discovery/presentation/place_picker.dart';

class ExploreScreen extends ConsumerStatefulWidget {
  const ExploreScreen({super.key});

  @override
  ConsumerState<ExploreScreen> createState() => _ExploreScreenState();
}

class _ExploreScreenState extends ConsumerState<ExploreScreen> {
  late final _query = TextEditingController(
    text: ref.read(filtersProvider).query,
  );
  Timer? _debounce;

  @override
  void dispose() {
    _debounce?.cancel();
    _query.dispose();
    super.dispose();
  }

  void _apply(SearchFilters filters) =>
      ref.read(filtersProvider.notifier).apply(filters);

  /// Waits for a pause in typing to save data.
  void _typed(String text) {
    _debounce?.cancel();
    _debounce = Timer(
      const Duration(milliseconds: 500),
      () => _apply(ref.read(filtersProvider).copyWith(query: text)),
    );
  }

  Future<T?> _pick<T>(List<(T?, String)> options) async {
    final chosen = await showModalBottomSheet<(T?,)>(
      context: context,
      showDragHandle: true,
      builder: (context) => SafeArea(
        child: ListView(
          shrinkWrap: true,
          children: [
            for (final (value, label) in options)
              ListTile(
                title: Text(label),
                onTap: () => Navigator.pop(context, (value,)),
              ),
          ],
        ),
      ),
    );
    return chosen?.$1;
  }

  @override
  Widget build(BuildContext context) {
    final filters = ref.watch(filtersProvider);
    final results = ref.watch(resultsProvider);
    final place = ref.watch(placeProvider);
    final categories = ref.watch(categoriesProvider).value ?? const [];
    // Home can change the search while this tab is off screen.
    ref.listen(filtersProvider, (_, next) {
      if (next.query != _query.text) _query.text = next.query;
    });
    final categoryName = categories
        .where((c) => c.id == filters.categoryId)
        .map((c) => c.name)
        .firstOrNull;

    return Scaffold(
      appBar: AppBar(title: Text(context.l10n.navExplore)),
      body: Narrow(
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 16),
              child: TextField(
                controller: _query,
                onChanged: _typed,
                textInputAction: TextInputAction.search,
                decoration: InputDecoration(
                  hintText: context.l10n.searchHint,
                  prefixIcon: const Icon(Icons.search),
                  suffixIcon: ValueListenableBuilder(
                    valueListenable: _query,
                    builder: (context, value, _) => value.text.isEmpty
                        ? const SizedBox.shrink()
                        : IconButton(
                            tooltip: context.l10n.close,
                            icon: const Icon(Icons.clear),
                            onPressed: () {
                              _query.clear();
                              _apply(filters.copyWith(query: ''));
                            },
                          ),
                  ),
                ),
              ),
            ),
            SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
              child: Row(
                spacing: 8,
                children: [
                  ActionChip(
                    avatar: const Icon(Icons.place, size: 18),
                    label: Text(placeLabel(context, place)),
                    onPressed: () => showPlacePicker(context),
                  ),
                  FilterChip(
                    label: Text(context.l10n.openNow),
                    selected: filters.openNow,
                    onSelected: (v) => _apply(filters.copyWith(openNow: v)),
                  ),
                  ActionChip(
                    avatar: const Icon(Icons.category_outlined, size: 18),
                    label: Text(categoryName ?? context.l10n.allCategories),
                    onPressed: () async {
                      final id = await _pick<String>([
                        ('', context.l10n.allCategories),
                        for (final c in categories)
                          (c.id, c.parentId == null ? c.name : '    ${c.name}'),
                      ]);
                      if (id != null) {
                        _apply(
                          filters.copyWith(
                            categoryId: () => id.isEmpty ? null : id,
                          ),
                        );
                      }
                    },
                  ),
                  if (place != null)
                    ActionChip(
                      avatar: const Icon(Icons.straighten, size: 18),
                      label: Text(
                        filters.radiusKm == null
                            ? context.l10n.anyDistance
                            : context.l10n.withinKm(filters.radiusKm!),
                      ),
                      onPressed: () async {
                        final km = await _pick<int>([
                          (0, context.l10n.anyDistance),
                          for (final km in const [2, 5, 10, 25])
                            (km, context.l10n.withinKm(km)),
                        ]);
                        if (km != null) {
                          _apply(
                            filters.copyWith(
                              radiusKm: () => km == 0 ? null : km,
                            ),
                          );
                        }
                      },
                    ),
                  FilterChip(
                    label: Text(context.l10n.delivery),
                    selected: filters.delivery,
                    onSelected: (v) => _apply(filters.copyWith(delivery: v)),
                  ),
                  FilterChip(
                    label: Text(context.l10n.collection),
                    selected: filters.collection,
                    onSelected: (v) => _apply(filters.copyWith(collection: v)),
                  ),
                ],
              ),
            ),
            Expanded(
              child: results.when(
                skipLoadingOnReload: false,
                loading: () => ListView(
                  padding: const EdgeInsets.all(16),
                  children: const [
                    Padding(
                      padding: EdgeInsets.only(bottom: 16),
                      child: BusinessCardSkeleton(),
                    ),
                    Padding(
                      padding: EdgeInsets.only(bottom: 16),
                      child: BusinessCardSkeleton(),
                    ),
                  ],
                ),
                error: (error, _) => ErrorState(
                  error: error,
                  onRetry: () => ref.invalidate(resultsProvider),
                ),
                data: (data) => data.value.items.isEmpty
                    ? MessageState(
                        icon: Icons.search_off,
                        title: context.l10n.noResultsTitle,
                        body: context.l10n.noResultsBody,
                      )
                    : ListView(
                        padding: const EdgeInsets.all(16),
                        children: [
                          if (data.stale) const OfflineBanner(),
                          for (final business in data.value.items)
                            Padding(
                              padding: const EdgeInsets.only(bottom: 16),
                              child: BusinessCard(business: business),
                            ),
                          if (data.value.hasMore)
                            OutlinedButton(
                              onPressed: () =>
                                  ref.read(resultsProvider.notifier).loadMore(),
                              child: Text(context.l10n.loadMore),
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
