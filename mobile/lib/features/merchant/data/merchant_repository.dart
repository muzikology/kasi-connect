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

class MerchantAnalytics {
  MerchantAnalytics.fromJson(Map<String, dynamic> json)
    : periodDays = json['periodDays'] as int,
      enquiryTotal = json['enquiryTotal'] as int,
      enquiryOpen = json['enquiryOpen'] as int,
      enquiryHandled = json['enquiryHandled'] as int,
      orders = OrderAnalytics.fromJson(json['orders'] as Map<String, dynamic>),
      totalSavedFavourites = json['totalSavedFavourites'] as int,
      allTimeApprovedReviewAverage =
          (json['allTimeApprovedReviewAverage'] as num?)?.toDouble(),
      allTimeApprovedReviewCount = json['allTimeApprovedReviewCount'] as int;

  final int periodDays;
  final int enquiryTotal;
  final int enquiryOpen;
  final int enquiryHandled;
  final OrderAnalytics orders;
  final int totalSavedFavourites;
  final double? allTimeApprovedReviewAverage;
  final int allTimeApprovedReviewCount;
}

class OrderAnalytics {
  OrderAnalytics.fromJson(Map<String, dynamic> json)
    : submitted = json['submitted'] as int,
      accepted = json['accepted'] as int,
      rejected = json['rejected'] as int,
      cancelled = json['cancelled'] as int,
      expired = json['expired'] as int,
      ready = json['ready'] as int,
      completed = json['completed'] as int;

  final int submitted;
  final int accepted;
  final int rejected;
  final int cancelled;
  final int expired;
  final int ready;
  final int completed;

  int get total =>
      submitted + accepted + rejected + cancelled + expired + ready + completed;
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

  Future<List<BusinessPromotion>> promotions(String businessId) async => [
    for (final item
        in await _api.get('/my/businesses/$businessId/promotions') as List)
      BusinessPromotion.fromJson(item as Map<String, dynamic>),
  ];

  Future<void> savePromotion(
    String businessId,
    String title,
    String? description,
    DateTime endsAt, {
    String? promotionId,
  }) {
    final request = {
      'title': title,
      'description': description,
      'endsAt': endsAt.toUtc().toIso8601String(),
    };
    return promotionId == null
        ? _api.post('/my/businesses/$businessId/promotions', request)
        : _api.put(
            '/my/businesses/$businessId/promotions/$promotionId',
            request,
          );
  }

  Future<void> endPromotion(String businessId, String promotionId) =>
      _api.post('/my/businesses/$businessId/promotions/$promotionId/end');

  Future<MerchantAnalytics> analytics(
    String businessId,
    int periodDays,
  ) async => MerchantAnalytics.fromJson(
    await _api.get(
      '/my/businesses/$businessId/analytics',
      query: {'periodDays': periodDays},
    ) as Map<String, dynamic>,
  );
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

final businessPromotionsProvider = FutureProvider.autoDispose.family(
  (ref, String id) => ref.watch(merchantRepositoryProvider).promotions(id),
);

final businessAnalyticsProvider = FutureProvider.autoDispose
    .family<MerchantAnalytics, ({String businessId, int periodDays})>(
      (ref, query) => ref
          .watch(merchantRepositoryProvider)
          .analytics(query.businessId, query.periodDays),
    );
