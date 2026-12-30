import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/network/api_client.dart';
import '../domain/enquiry.dart';

class EnquiriesRepository {
  EnquiriesRepository(this._api);

  final ApiClient _api;

  Future<EnquiryRecord> create(String businessId, String message) async =>
      _parse(
        await _api.post('/my/enquiries', {
          'businessId': businessId,
          'message': message,
        }),
      );

  Future<List<EnquiryRecord>> mine() async => [
    for (final item in await _api.get('/my/enquiries') as List) _parse(item),
  ];

  Future<List<EnquiryRecord>> forMyBusinesses() async => [
    for (final item in await _api.get('/my/business-enquiries') as List)
      _parse(item),
  ];

  Future<EnquiryRecord> getMine(String id) async =>
      _parse(await _api.get('/my/enquiries/$id'));

  Future<EnquiryRecord> getForMyBusiness(String id) async =>
      _parse(await _api.get('/my/business-enquiries/$id'));

  Future<EnquiryRecord> markHandled(String id) async =>
      _parse(await _api.post('/my/business-enquiries/$id/handled'));

  static EnquiryRecord _parse(dynamic data) =>
      EnquiryRecord.fromJson(data as Map<String, dynamic>);
}

final enquiriesRepositoryProvider = Provider(
  (ref) => EnquiriesRepository(ref.watch(apiProvider)),
);

final myEnquiriesProvider = FutureProvider.autoDispose(
  (ref) => ref.watch(enquiriesRepositoryProvider).mine(),
);

final businessEnquiriesProvider = FutureProvider.autoDispose(
  (ref) => ref.watch(enquiriesRepositoryProvider).forMyBusinesses(),
);

final myEnquiryProvider = FutureProvider.autoDispose.family(
  (ref, String id) => ref.watch(enquiriesRepositoryProvider).getMine(id),
);

final businessEnquiryProvider = FutureProvider.autoDispose.family(
  (ref, String id) =>
      ref.watch(enquiriesRepositoryProvider).getForMyBusiness(id),
);
