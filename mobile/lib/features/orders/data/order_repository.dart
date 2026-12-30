import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:uuid/uuid.dart';

import '../../../core/network/api_client.dart';
import '../domain/order.dart';

class OrderRepository {
  OrderRepository(this._api);

  final ApiClient _api;

  Future<OrderRecord> create(
    String businessId,
    String fulfillment,
    Map<String, int> quantities,
  ) async => _parse(
    await _api.post('/my/orders', {
      'id': const Uuid().v4(),
      'businessId': businessId,
      'fulfillment': fulfillment,
      'items': [
        for (final entry in quantities.entries)
          {'itemId': entry.key, 'quantity': entry.value},
      ],
    }),
  );

  Future<List<OrderRecord>> mine() async => [
    for (final order in await _api.get('/my/orders') as List) _parse(order),
  ];

  Future<List<OrderRecord>> forMyBusinesses() async => [
    for (final order in await _api.get('/my/business-orders') as List)
      _parse(order),
  ];

  Future<OrderRecord> getMine(String id) async =>
      _parse(await _api.get('/my/orders/$id'));

  Future<OrderRecord> getForMyBusiness(String id) async =>
      _parse(await _api.get('/my/business-orders/$id'));

  Future<OrderRecord> act(String id, String action, {String? reason}) async =>
      _parse(
        await _api.post('/my/orders/$id/actions', {
          'action': action,
          'reason': ?reason,
        }),
      );

  static OrderRecord _parse(dynamic data) =>
      OrderRecord.fromJson(data as Map<String, dynamic>);
}

final orderRepositoryProvider = Provider(
  (ref) => OrderRepository(ref.watch(apiProvider)),
);

final myOrdersProvider = FutureProvider.autoDispose(
  (ref) => ref.watch(orderRepositoryProvider).mine(),
);

final businessOrdersProvider = FutureProvider.autoDispose(
  (ref) => ref.watch(orderRepositoryProvider).forMyBusinesses(),
);

final myOrderProvider = FutureProvider.autoDispose.family(
  (ref, String id) => ref.watch(orderRepositoryProvider).getMine(id),
);

final businessOrderProvider = FutureProvider.autoDispose.family(
  (ref, String id) => ref.watch(orderRepositoryProvider).getForMyBusiness(id),
);
