import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/network/api_client.dart';
import '../../../core/storage/token_store.dart';
import '../../discovery/domain/models.dart';

class FavouritesRepository {
  FavouritesRepository(this._api);

  final ApiClient _api;

  Future<List<BusinessCardData>> list() async => [
    for (final business in await _api.get('/my/favourites') as List)
      BusinessCardData.fromJson(business as Map<String, dynamic>),
  ];

  Future<bool> isSaved(String businessId) async =>
      await _api.get('/my/favourites/$businessId') as bool;

  Future<void> save(String businessId) async =>
      _api.put('/my/favourites/$businessId');

  Future<void> remove(String businessId) async =>
      _api.delete('/my/favourites/$businessId');
}

final favouritesRepositoryProvider = Provider(
  (ref) => FavouritesRepository(ref.watch(apiProvider)),
);

final favouritesProvider = FutureProvider.autoDispose(
  (ref) => ref.watch(favouritesRepositoryProvider).list(),
);

final favouriteStatusProvider = FutureProvider.autoDispose.family<bool, String>(
  (ref, businessId) async {
    final tokens = await ref.watch(tokenStoreProvider).read();
    if (tokens == null) return false;
    return ref.watch(favouritesRepositoryProvider).isSaved(businessId);
  },
);
