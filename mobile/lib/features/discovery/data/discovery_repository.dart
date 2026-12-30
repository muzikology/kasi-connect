import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/location/place.dart';
import '../../../core/network/api_client.dart';
import '../../../core/network/api_error.dart';
import '../../../core/storage/local_store.dart';
import '../domain/models.dart';

/// A value, and whether it came from the offline cache.
class Fetched<T> {
  const Fetched(this.value, {this.stale = false});

  final T value;
  final bool stale;
}

class SearchFilters {
  const SearchFilters({
    this.query = '',
    this.categoryId,
    this.radiusKm,
    this.openNow = false,
    this.delivery = false,
    this.collection = false,
  });

  final String query;
  final String? categoryId;
  final int? radiusKm;
  final bool openNow;
  final bool delivery;
  final bool collection;

  SearchFilters copyWith({
    String? query,
    String? Function()? categoryId,
    int? Function()? radiusKm,
    bool? openNow,
    bool? delivery,
    bool? collection,
  }) => SearchFilters(
    query: query ?? this.query,
    categoryId: categoryId == null ? this.categoryId : categoryId(),
    radiusKm: radiusKm == null ? this.radiusKm : radiusKm(),
    openNow: openNow ?? this.openNow,
    delivery: delivery ?? this.delivery,
    collection: collection ?? this.collection,
  );

  Map<String, dynamic> toQuery(Place? place) => {
    if (query.trim().isNotEmpty) 'q': query.trim(),
    'categoryId': ?categoryId,
    if (openNow) 'openNow': true,
    if (delivery) 'delivery': true,
    if (collection) 'collection': true,
    if (place != null) ...{'lat': place.latitude, 'lng': place.longitude},
    if (place != null) 'radiusKm': ?radiusKm,
  };
}

class ResultPage {
  const ResultPage(this.items, this.page, this.totalPages);

  final List<BusinessCardData> items;
  final int page;
  final int totalPages;

  bool get hasMore => page + 1 < totalPages;
}

class DiscoveryRepository {
  DiscoveryRepository(this._api, this._store);

  final ApiClient _api;
  final LocalStore _store;

  Future<Fetched<List<Category>>> categories() => _cached(
    'cache.categories',
    () => _api.get('/categories'),
    (data) => [
      for (final c in data as List)
        Category.fromJson(c as Map<String, dynamic>),
    ],
  );

  Future<Fetched<List<Area>>> areas() => _cached(
    'cache.areas',
    () => _api.get('/areas'),
    (data) => [
      for (final a in data as List) Area.fromJson(a as Map<String, dynamic>),
    ],
  );

  Future<List<LocationSearchResult>> searchLocations(String query) async {
    final data = await _api.post('/geocoding/search', {'query': query.trim()});
    return [
      for (final result in data as List)
        LocationSearchResult.fromJson(result as Map<String, dynamic>),
    ];
  }

  Future<Fetched<ResultPage>> search(
    SearchFilters filters,
    Place? place, {
    int page = 0,
    int size = 20,
  }) {
    final query = filters.toQuery(place);
    // The phone's exact position is kept out of the cache key.
    final key = Map.of(query)
      ..remove('lat')
      ..remove('lng');
    return _cached(
      'cache.search.${place?.area}.$key.$page.$size',
      () => _api.get(
        '/search/businesses',
        query: {...query, 'page': page, 'size': size},
      ),
      (data) => ResultPage(
        [
          for (final b in data['items'] as List)
            BusinessCardData.fromJson(b as Map<String, dynamic>),
        ],
        data['page'] as int,
        data['totalPages'] as int,
      ),
    );
  }

  Future<Fetched<BusinessProfile>> profile(String id, Place? place) => _cached(
    'cache.business.$id',
    () => _api.get(
      '/businesses/$id',
      query: place == null
          ? null
          : {'lat': place.latitude, 'lng': place.longitude},
    ),
    (data) => BusinessProfile.fromJson(data as Map<String, dynamic>),
  );

  Future<void> report(String id, String reason, String details) => _api.post(
    '/businesses/$id/reports',
    {'reason': reason, if (details.isNotEmpty) 'details': details},
  );

  Future<Fetched<T>> _cached<T>(
    String key,
    Future<dynamic> Function() load,
    T Function(dynamic) parse,
  ) async {
    try {
      final data = await load();
      await _store.cache(key, data as Object);
      return Fetched(parse(data));
    } on ApiError catch (error) {
      final saved = error.isOffline ? _store.read(key) : null;
      if (saved == null) rethrow;
      return Fetched(parse(saved), stale: true);
    }
  }
}

final discoveryRepositoryProvider = Provider(
  (ref) => DiscoveryRepository(
    ref.watch(apiProvider),
    ref.watch(localStoreProvider),
  ),
);

final categoriesProvider = FutureProvider(
  (ref) async =>
      (await ref.watch(discoveryRepositoryProvider).categories()).value,
);

final areasProvider = FutureProvider(
  (ref) async => (await ref.watch(discoveryRepositoryProvider).areas()).value,
);

final homeFeedProvider = FutureProvider(
  (ref) => ref
      .watch(discoveryRepositoryProvider)
      .search(const SearchFilters(), ref.watch(placeProvider), size: 10),
);

final profileProvider = FutureProvider.autoDispose.family(
  (ref, String id) => ref
      .watch(discoveryRepositoryProvider)
      .profile(id, ref.watch(placeProvider)),
);

class Filters extends Notifier<SearchFilters> {
  @override
  SearchFilters build() => const SearchFilters();

  void apply(SearchFilters filters) => state = filters;
}

final filtersProvider = NotifierProvider<Filters, SearchFilters>(Filters.new);

/// Search results, growing a page at a time.
class Results extends AsyncNotifier<Fetched<ResultPage>> {
  bool _loadingMore = false;

  @override
  Future<Fetched<ResultPage>> build() => ref
      .watch(discoveryRepositoryProvider)
      .search(ref.watch(filtersProvider), ref.watch(placeProvider));

  Future<void> loadMore() async {
    final current = state.value;
    if (current == null || !current.value.hasMore || _loadingMore) return;
    _loadingMore = true;
    final filters = ref.read(filtersProvider);
    try {
      final next = await ref
          .read(discoveryRepositoryProvider)
          .search(
            filters,
            ref.read(placeProvider),
            page: current.value.page + 1,
          );
      // Ignore a page that arrives after the search has changed.
      if (filters == ref.read(filtersProvider)) {
        state = AsyncData(
          Fetched(
            ResultPage(
              [...current.value.items, ...next.value.items],
              next.value.page,
              next.value.totalPages,
            ),
            stale: next.stale,
          ),
        );
      }
    } on ApiError {
      // The button stays, so the person can try again.
    } finally {
      _loadingMore = false;
    }
  }
}

final resultsProvider = AsyncNotifierProvider<Results, Fetched<ResultPage>>(
  Results.new,
);
