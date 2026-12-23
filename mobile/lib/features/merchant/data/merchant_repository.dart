import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:http_parser/http_parser.dart';

import '../../../core/network/api_client.dart';
import '../../discovery/domain/models.dart';

/// The owner's view of a listing.
class ManagedBusiness {
  ManagedBusiness.fromJson(this.json)
    : id = json['id'] as String,
      name = json['name'] as String,
      status = json['status'] as String,
      statusReason = json['statusReason'] as String?,
      hasPendingChanges = json['hasPendingChanges'] as bool,
      confirmationDue = json['confirmationDue'] as bool,
      missing = (json['missingToSubmit'] as List).cast<String>(),
      items = [
        for (final i in json['items'] as List)
          CatalogueItem.fromJson(i as Map<String, dynamic>),
      ],
      hours = [
        for (final h in json['hours'] as List)
          OpeningPeriod.fromJson(h as Map<String, dynamic>),
      ],
      photos = [
        for (final p in json['photos'] as List)
          (id: p['id'] as String, pending: p['pending'] as bool),
      ];

  /// Kept to fill the edit form.
  final Map<String, dynamic> json;
  final String id;
  final String name;
  final String status;
  final String? statusReason;
  final bool hasPendingChanges;
  final bool confirmationDue;
  final List<String> missing;
  final List<CatalogueItem> items;
  final List<OpeningPeriod> hours;
  final List<({String id, bool pending})> photos;
}

class MerchantRepository {
  MerchantRepository(this._api);

  final ApiClient _api;

  static ManagedBusiness _parse(dynamic data) =>
      ManagedBusiness.fromJson(data as Map<String, dynamic>);

  Future<List<ManagedBusiness>> mine() async => [
    for (final b in await _api.get('/my/businesses') as List) _parse(b),
  ];

  Future<ManagedBusiness> get(String id) async =>
      _parse(await _api.get('/my/businesses/$id'));

  Future<ManagedBusiness> create(
    Map<String, dynamic> business, {
    String? ownerPhone,
  }) async => _parse(
    ownerPhone == null
        ? await _api.post('/my/businesses', business)
        : await _api.post('/agent/businesses', {
            'ownerPhone': ownerPhone,
            'business': business,
          }),
  );

  Future<void> update(String id, Map<String, dynamic> business) =>
      _api.put('/my/businesses/$id', business);

  Future<void> delete(String id) => _api.delete('/my/businesses/$id');

  Future<void> saveItem(
    String businessId,
    Map<String, dynamic> item, {
    String? itemId,
  }) => itemId == null
      ? _api.post('/my/businesses/$businessId/items', item)
      : _api.put('/my/businesses/$businessId/items/$itemId', item);

  Future<void> removeItem(String businessId, String itemId) =>
      _api.delete('/my/businesses/$businessId/items/$itemId');

  Future<void> setHours(String id, List<OpeningPeriod> hours) =>
      _api.put('/my/businesses/$id/hours', {
        'hours': [for (final h in hours) h.toJson()],
      });

  Future<void> addPhoto(String id, List<int> bytes, String filename) {
    final png = filename.toLowerCase().endsWith('.png');
    return _api.post(
      '/my/businesses/$id/photos',
      FormData.fromMap({
        'file': MultipartFile.fromBytes(
          bytes,
          filename: png ? 'photo.png' : 'photo.jpg',
          contentType: MediaType('image', png ? 'png' : 'jpeg'),
        ),
      }),
    );
  }

  Future<void> removePhoto(String id, String photoId) =>
      _api.delete('/my/businesses/$id/photos/$photoId');

  Future<void> submit(String id) => _api.post('/my/businesses/$id/submit');

  Future<void> confirm(String id) => _api.post('/my/businesses/$id/confirm');
}

final merchantRepositoryProvider = Provider(
  (ref) => MerchantRepository(ref.watch(apiProvider)),
);

final myBusinessesProvider = FutureProvider.autoDispose(
  (ref) => ref.watch(merchantRepositoryProvider).mine(),
);

final managedBusinessProvider = FutureProvider.autoDispose.family(
  (ref, String id) => ref.watch(merchantRepositoryProvider).get(id),
);
